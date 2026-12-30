package com.example.lucid400.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.lucid400.model.FilmCatalog
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Result of a gallery scan. [ok] separates a genuinely empty gallery from a failed MediaStore query. */
data class GalleryScan(
    val photos: List<PhotoRecord>,
    val ok: Boolean,
    val error: String? = null,
)

/** Result of deleting one or more photos. A pending system confirmation may still cover some URIs. */
data class PhotoDeleteOutcome(
    val deletedCount: Int = 0,
    val pendingCount: Int = 0,
    val pendingIntentSender: IntentSender? = null,
    val error: String? = null,
)

/**
 * MediaStore integration for Lucid 400's own gallery.
 *
 * Processed JPEGs live in Pictures/Lucid400; the original DNG (when the RAW path ran) is archived
 * beside them in Pictures/Lucid400/DNG. JPEGs are self-describing: the PhotoRecord JSON is embedded
 * in EXIF ImageDescription and mirrored in preferences for fast lookup.
 */
class MediaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun scanPhotos(): GalleryScan {
        val result = ArrayList<PhotoRecord>()
        val favorites = favoriteUris()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
        )
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.Images.Media.MIME_TYPE} = ? AND ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
        val args = arrayOf(
            "${Environment.DIRECTORY_PICTURES}/Lucid400/%",
            "image/jpeg",
            "LUCID400_%.jpg",
        )
        val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"
        try {
            resolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, args, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                val widthIdx = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
                val heightIdx = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val name = cursor.getString(nameIdx) ?: continue
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val added = cursor.getLong(addedIdx) * 1000L
                    val taken = if (takenIdx >= 0 && !cursor.isNull(takenIdx)) cursor.getLong(takenIdx) else added
                    val width = if (widthIdx >= 0 && !cursor.isNull(widthIdx)) cursor.getInt(widthIdx) else 0
                    val height = if (heightIdx >= 0 && !cursor.isNull(heightIdx)) cursor.getInt(heightIdx) else 0
                    val fromPrefs = readPrefs(uri)
                    val record = (fromPrefs ?: readExifDescription(uri))?.copy(
                        uri = uri,
                        displayName = name,
                        capturedAt = taken.takeIf { it > 0 } ?: added,
                        width = width.takeIf { it > 0 } ?: fromPrefs?.width ?: 0,
                        height = height.takeIf { it > 0 } ?: fromPrefs?.height ?: 0,
                        favorite = favorites.contains(uri.toString()),
                    ) ?: PhotoRecord(
                        uri = uri,
                        displayName = name,
                        filmId = FilmCatalog.DEFAULT_FILM_ID,
                        filmName = "Lucid 400",
                        capturedAt = taken.takeIf { it > 0 } ?: added,
                        width = width,
                        height = height,
                        pipeline = "UNKNOWN",
                        favorite = favorites.contains(uri.toString()),
                    )
                    result.add(record)
                }
            }
        } catch (t: Throwable) {
            // Gallery must never crash the camera; return whatever could be read.
            return GalleryScan(result, ok = false, error = t.message ?: t.javaClass.simpleName)
        }
        return GalleryScan(result, ok = true)
    }

    fun listPhotos(): List<PhotoRecord> = scanPhotos().photos

    /**
     * Persist a processed JPEG and (if present) the original DNG. The temp DNG cache file is always
     * deleted when this call finishes.
     */
    @Throws(IOException::class)
    fun savePhoto(jpegBytes: ByteArray, dngTempFile: File?, draft: PhotoRecord): PhotoRecord {
        if (jpegBytes.isEmpty()) throw IOException("JPEG 成片为空")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(draft.capturedAt))
        val baseName = "LUCID400_${stamp}_${draft.filmId}"
        val jpegName = "$baseName.jpg"
        val dngName = "${baseName}_RAW.dng"
        var jpegInserted = false
        var jpegUri: Uri? = null
        val addedWarnings = ArrayList(draft.warnings)
        try {
            val draftWithName = draft.copy(displayName = jpegName, dngDisplayName = if (dngTempFile != null) dngName else null)
            // EXIF ImageDescription is an ASCII field; escape non-ASCII characters so Chinese lens
            // labels and metadata notes survive EXIF fallback without turning into '?'.
            val preExifJson = asciiJson(draftWithName.toJson().toString())
            val bytesWithExif = try {
                attachExif(jpegBytes, preExifJson, draft.capturedAt)
            } catch (t: Throwable) {
                addedWarnings.add("EXIF 元数据写入失败，保留原始 JPEG：${t.message ?: t.javaClass.simpleName}")
                jpegBytes
            }
            val uri = insertJpeg(bytesWithExif, jpegName, draft.capturedAt)
            jpegInserted = true
            jpegUri = uri

            var dngUri: Uri? = null
            if (dngTempFile != null && dngTempFile.exists()) {
                try {
                    dngUri = insertDng(dngTempFile, dngName, draft.capturedAt)
                } catch (t: Throwable) {
                    addedWarnings.add("DNG 写入媒体库失败，成片 JPEG 已保存：${t.message ?: t.javaClass.simpleName}")
                }
            }
            val record = draftWithName.copy(
                uri = uri,
                warnings = addedWarnings,
                dngUri = dngUri,
                dngDisplayName = if (dngUri != null) dngName else null,
            )
            prefs.edit().putString(prefKey(uri), record.toJson().toString()).commit()
            return record
        } catch (t: Throwable) {
            if (jpegInserted && jpegUri != null) runCatching { resolver.delete(jpegUri, null, null) }
            if (t is IOException) throw t
            throw IOException("保存照片失败：${t.message ?: t.javaClass.simpleName}", t)
        } finally {
            runCatching { dngTempFile?.delete() }
        }
    }

    /** Persist the favourite flag for a MediaStore URI. Returns false only if the write failed. */
    fun setFavorite(uri: Uri, favorite: Boolean): Boolean {
        if (uri == Uri.EMPTY) return false
        val favorites = favoriteUris().toMutableSet()
        val key = uri.toString()
        val changed = if (favorite) favorites.add(key) else favorites.remove(key)
        if (!changed) return true
        return prefs.edit().putStringSet(KEY_FAVORITES, favorites).commit()
    }

    /**
     * Delete JPEGs and their associated DNG originals. App-owned MediaStore entries can usually be
     * deleted directly; if the OS refuses, a system delete request is returned for the Activity to
     * launch. That fallback is important on OEM versions with stricter owner checks.
     */
    fun deletePhotos(photos: List<PhotoRecord>): PhotoDeleteOutcome {
        val uris = LinkedHashSet<Uri>()
        for (photo in photos) {
            if (photo.uri != Uri.EMPTY) uris += photo.uri
            photo.dngUri?.let { uris += it } ?: findDngFor(photo)?.let { uris += it }
        }
        if (uris.isEmpty()) return PhotoDeleteOutcome(deletedCount = 0)

        var deleted = 0
        var pendingCount = 0
        var firstRecoverableSender: IntentSender? = null
        val pendingUris = LinkedHashSet<Uri>()
        var firstError: String? = null
        for (uri in uris) {
            try {
                resolver.delete(uri, null, null)
                deleted++
                cleanupMetadata(uri)
            } catch (e: RecoverableSecurityException) {
                pendingUris += uri
                pendingCount++
                if (firstRecoverableSender == null) firstRecoverableSender = e.userAction.actionIntent.intentSender
            } catch (e: SecurityException) {
                pendingUris += uri
                pendingCount++
                if (firstError == null) firstError = e.message ?: "系统拒绝删除"
            } catch (t: Throwable) {
                if (firstError == null) firstError = t.message ?: t.javaClass.simpleName
            }
        }

        if (pendingUris.isEmpty()) {
            return PhotoDeleteOutcome(deletedCount = deleted, error = firstError)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return try {
                val sender = MediaStore.createDeleteRequest(resolver, pendingUris.toList()).intentSender
                PhotoDeleteOutcome(
                    deletedCount = deleted,
                    pendingCount = pendingUris.size,
                    pendingIntentSender = sender,
                    error = if (deleted == 0) firstError else null,
                )
            } catch (t: Throwable) {
                PhotoDeleteOutcome(
                    deletedCount = deleted,
                    pendingCount = pendingUris.size,
                    error = t.message ?: firstError ?: "无法发起系统删除确认",
                )
            }
        }
        // Android 10: RecoverableSecurityException carries one IntentSender at a time.
        return PhotoDeleteOutcome(
            deletedCount = deleted,
            pendingCount = pendingUris.size,
            pendingIntentSender = firstRecoverableSender,
            error = if (firstRecoverableSender == null) firstError ?: "系统拒绝删除" else null,
        )
    }

    /** Resolve the DNG sitting beside a JPEG when the saved metadata did not record its URI. */
    private fun findDngFor(photo: PhotoRecord): Uri? {
        val jpegName = photo.displayName.ifBlank { return null }
        val base = if (jpegName.endsWith(".jpg", ignoreCase = true)) jpegName.dropLast(4) else jpegName
        val dngName = photo.dngDisplayName ?: "${base}_RAW.dng"
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.Images.Media.DISPLAY_NAME} = ?"
        val args = arrayOf(
            "${Environment.DIRECTORY_PICTURES}/Lucid400/DNG/%",
            dngName,
        )
        return try {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                selection,
                args,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val id = cursor.getLong(0)
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
        } catch (t: Throwable) {
            null
        }
    }

    private fun favoriteUris(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    private fun cleanupMetadata(uri: Uri) {
        val favorites = favoriteUris().toMutableSet()
        val removed = favorites.remove(uri.toString())
        val editor = prefs.edit().remove(prefKey(uri))
        if (removed) editor.putStringSet(KEY_FAVORITES, favorites)
        editor.apply()
    }

    private fun readPrefs(uri: Uri): PhotoRecord? {
        val raw = prefs.getString(prefKey(uri), null) ?: return null
        return runCatching { PhotoRecord.fromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun readExifDescription(uri: Uri): PhotoRecord? {
        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                val json = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION) ?: return@use null
                PhotoRecord.fromJson(JSONObject(json))
            }
        }.getOrNull()
    }

    private fun attachExif(jpegBytes: ByteArray, metadataJson: String, capturedAt: Long): ByteArray {
        val temp = File(appContext.cacheDir, "lucid_exif_${System.nanoTime()}.jpg")
        try {
            temp.writeBytes(jpegBytes)
            val exif = ExifInterface(temp.absolutePath)
            val time = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date(capturedAt))
            exif.setAttribute(ExifInterface.TAG_MAKE, "Lucid")
            exif.setAttribute(ExifInterface.TAG_MODEL, "Lucid 400")
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "Lucid 400 1.2.4")
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, metadataJson)
            exif.setAttribute(ExifInterface.TAG_ARTIST, "Lucid 400 open-source project")
            exif.setAttribute(ExifInterface.TAG_DATETIME, time)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, time)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, "Lucid 400 film simulation - not affiliated with any film manufacturer")
            exif.saveAttributes()
            return temp.readBytes()
        } finally {
            runCatching { temp.delete() }
        }
    }

    private fun insertJpeg(bytes: ByteArray, name: String, capturedAt: Long): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lucid400/")
            put(MediaStore.Images.Media.DATE_TAKEN, capturedAt)
            put(MediaStore.Images.Media.DATE_ADDED, capturedAt / 1000L)
            put(MediaStore.Images.Media.DATE_MODIFIED, capturedAt / 1000L)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法在系统媒体库创建照片条目")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IOException("无法打开照片输出流")
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private fun insertDng(file: File, name: String, capturedAt: Long): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lucid400/DNG/")
            put(MediaStore.Images.Media.DATE_TAKEN, capturedAt)
            put(MediaStore.Images.Media.DATE_ADDED, capturedAt / 1000L)
            put(MediaStore.Images.Media.DATE_MODIFIED, capturedAt / 1000L)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法在系统媒体库创建 DNG 条目")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out, 1 shl 16) }
                out.flush()
            } ?: throw IOException("无法打开 DNG 输出流")
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    companion object {
        private const val PREFS_NAME = "lucid_photo_metadata"
        private const val KEY_FAVORITES = "favorite_uris"
        private fun prefKey(uri: Uri): String = "photo_${uri}"

        /** Intent that hands one photo to the phone's own gallery/photo viewer. */
        fun systemGalleryIntent(uri: Uri): Intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/jpeg")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }

    private fun asciiJson(json: String): String {
        val sb = StringBuilder(json.length + 64)
        for (ch in json) {
            if (ch.code <= 0x7F) {
                sb.append(ch)
            } else {
                sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
            }
        }
        return sb.toString()
    }
}
