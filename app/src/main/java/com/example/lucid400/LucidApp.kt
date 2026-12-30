package com.example.lucid400

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lucid400.data.PhotoRecord
import com.example.lucid400.ui.screens.AlbumOverviewScreen
import com.example.lucid400.ui.screens.AboutScreen
import com.example.lucid400.ui.screens.CameraScreen
import com.example.lucid400.ui.screens.EffectsScreen
import com.example.lucid400.ui.screens.GalleryScreen
import com.example.lucid400.ui.screens.SettingsScreen

private const val ROUTE_CAMERA = "camera"
private const val ROUTE_ALBUM = "album"
private const val ROUTE_GALLERY = "gallery"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_EFFECTS = "effects"
private const val ROUTE_ABOUT = "about"

/**
 * Tiny single-activity navigation graph (rememberSaveable route strings) so the camera screen owns
 * the full immersive viewfinder and settings/gallery are regular dark screens.
 */
@Composable
fun LucidApp(viewModel: LucidViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var route by rememberSaveable { mutableStateOf(ROUTE_CAMERA) }
    var autoRequested by rememberSaveable { mutableStateOf(false) }
    // A frozen copy prevents newly finished frames (inserted at index 0) from moving the page under
    // the user's finger while they are browsing the old contact sheet.
    var gallerySnapshot by remember { mutableStateOf<List<PhotoRecord>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        if (!ui.permissionGranted && !autoRequested) {
            autoRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Host foreground/background.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onHostStart()
                Lifecycle.Event.ON_STOP -> viewModel.onHostStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.onHostStart()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Only keep the camera open while the camera route is actually visible.
    LaunchedEffect(route) {
        viewModel.onCameraScreenVisible(route == ROUTE_CAMERA)
    }

    BackHandler(enabled = route != ROUTE_CAMERA) {
        route = when (route) {
            ROUTE_EFFECTS, ROUTE_ABOUT -> ROUTE_SETTINGS
            ROUTE_GALLERY -> ROUTE_ALBUM
            else -> ROUTE_CAMERA
        }
    }

    when (route) {
        ROUTE_CAMERA -> CameraScreen(
            ui = ui,
            previewFlow = viewModel.preview,
            onShutter = viewModel::onShutterPressed,
            onSwitchLens = viewModel::switchLens,
            onOpenGallery = {
                viewModel.dismissNotice()
                viewModel.refreshGallery()
                route = ROUTE_ALBUM
            },
            onOpenSettings = { route = ROUTE_SETTINGS },
            onUpdateSettings = viewModel::updateSettings,
            onDismissNotice = viewModel::dismissNotice,
            onRetryCamera = viewModel::retryCamera,
            onDismissOnboarding = viewModel::dismissOnboarding,
            onDismissWhatsNew = viewModel::dismissWhatsNew,
            onTapFocus = viewModel::tapToFocus,
            onCycleFlash = viewModel::cycleFlashMode,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenAppSettings = { openAppSettings(context) },
        )
        ROUTE_ALBUM -> AlbumOverviewScreen(
            photos = ui.gallery,
            developing = ui.developing,
            queuedJobs = ui.queuedJobs,
            onBack = { route = ROUTE_CAMERA },
            onOpenDeveloped = {
                gallerySnapshot = ui.gallery
                route = ROUTE_GALLERY
            },
        )
        ROUTE_GALLERY -> GalleryScreen(
            photos = if (gallerySnapshot.isNotEmpty()) gallerySnapshot else ui.gallery,
            onBack = { route = ROUTE_ALBUM },
        )
        ROUTE_SETTINGS -> SettingsScreen(
            state = ui.settings,
            capabilities = ui.capabilities,
            onBack = { route = ROUTE_CAMERA },
            onUpdate = viewModel::updateSettings,
            onOpenEffects = { route = ROUTE_EFFECTS },
            onOpenAbout = { route = ROUTE_ABOUT },
        )
        ROUTE_EFFECTS -> EffectsScreen(
            state = ui.settings,
            onBack = { route = ROUTE_SETTINGS },
            onUpdate = viewModel::updateSettings,
        )
        ROUTE_ABOUT -> AboutScreen(onBack = { route = ROUTE_SETTINGS })
        else -> {
            route = ROUTE_CAMERA
        }
    }
}

private fun openAppSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
