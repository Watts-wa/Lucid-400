package com.example.lucid400.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Iso
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.camera.DeviceCapabilities
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.model.ShutterColor
import com.example.lucid400.model.SettingsState
import com.example.lucid400.model.WatermarkInk
import com.example.lucid400.model.WatermarkStyle
import com.example.lucid400.ui.components.FilmCanisterIcon
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.ConsolasStyle
import com.example.lucid400.ui.theme.ErrorRed
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.InkLine
import com.example.lucid400.ui.theme.InkRaised
import com.example.lucid400.ui.theme.Moss
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import com.example.lucid400.ui.theme.Warning
import java.util.Locale

private enum class SettingsDialogKind { ASPECT, SHUTTER_COLOR, WATERMARK, WATERMARK_INK, SIGNATURE_NAME }

private data class ChoiceOption(
    val key: String,
    val label: String,
    val note: String? = null,
    val swatch: List<Color>? = null,
)

@Composable
fun SettingsScreen(
    state: SettingsState,
    capabilities: DeviceCapabilities?,
    frontCameraAvailable: Boolean,
    onBack: () -> Unit,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onOpenEffects: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialog by remember { mutableStateOf<SettingsDialogKind?>(null) }
    val watermarkInkSubtitle = if (state.watermark == WatermarkStyle.NONE) {
        "当前为无水印；选择 Lucid 签名或胶片边框后会使用这个颜色"
    } else {
        "白色或橙色用于签名和片边字；纯日期固定为橙红色发光日期戳"
    }
    val isoSubtitle = when {
        !state.fixedIso -> "开启后照片 ISO 跟随所选胶卷，由快门时间负责曝光"
        capabilities != null && !capabilities.manualSensorSupported ->
            "当前镜头不支持手动 ISO / 快门控制，固定 ISO 无法生效"
        else -> {
            val requested = state.film.iso
            val min = capabilities?.isoMin?.takeIf { it > 0 }
            val max = capabilities?.isoMax?.takeIf { it > 0 }
            val applied = if (min != null && max != null && max >= min) requested.coerceIn(min, max) else requested
            if (applied != requested) {
                "胶卷 ISO $requested 超出镜头范围（${capabilities?.isoRange ?: "未知"}），固定 ISO 取最接近的 $applied"
            } else if (state.proMode) {
                "专业模式中 ISO 锁定为胶卷 ISO $requested；快门仍可自动或手动，ISO 不可手动调节"
            } else {
                "已固定为胶卷 ISO $requested，仅靠快门时间调整曝光"
            }
        }
    }
    val saveRawSubtitle = when {
        !state.saveRawDng -> "已关闭：只保存冲洗成片，不写入 DNG"
        capabilities == null -> "已开启：有 RAW 输入时保留原始 DNG；当前尚未检测到相机"
        capabilities.pipeline != CameraPipeline.RAW_DNG ->
            "已开启：当前为 JPG 兼容模式，无法生成 DNG；切到 RAW 镜头后生效"
        else -> "已开启：原始 RAW 归档为 DNG（Pictures/Lucid400/DNG/）"
    }
    val tapFocusSubtitle = when {
        !state.tapFocusEnabled -> "已关闭：仅使用相机自动对焦"
        capabilities != null && !capabilities.afRegionsSupported -> "已开启：当前镜头不支持点按对焦"
        else -> "已开启：点按取景画面选择对焦位置，随后继续自动对焦"
    }
    val mirrorFrontSubtitle = if (state.mirrorFrontCamera) {
        "已开启：仅前置镜头的取景与成片左右镜像，后置镜头保持原样"
    } else {
        "已关闭：仅前置镜头可用；开启后取景与成片左右镜像，后置镜头不受影响"
    }
    val proModeSubtitle = when {
        !state.proMode -> "开启后在取景器下方手动调整曝光补偿、快门与 ISO"
        capabilities != null && !capabilities.manualSensorSupported ->
            "已开启；当前镜头不支持手动 ISO / 快门，仅曝光补偿可用"
        else -> "已开启；取景器下方可调曝光补偿、快门与 ISO，固定 ISO 开启时 ISO 锁定"
    }
    val cropLensSubtitle = if (!state.cropLensesEnabled) {
        "关闭：焦段列表只显示镜头的原生焦段"
    } else {
        "开启：加入 35mm、50mm 裁切，有 70–90mm 长焦时再加入 100mm 裁切；成片分辨率降低，DNG 保留完整传感器画面"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = "设置", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 28.dp),
        ) {
            SectionLabel("专业")
            SettingsGroup {
                SettingToggleRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = "专业模式",
                    subtitle = proModeSubtitle,
                    checked = state.proMode,
                    onCheckedChange = { value -> onUpdate { it.copy(proMode = value) } },
                )
            }

            SectionLabel("拍摄")
            SettingsGroup {
                SettingValueRow(
                    icon = Icons.Rounded.AspectRatio,
                    title = "画幅比例",
                    subtitle = "成片会从传感器画面中央按此比例裁切",
                    value = state.aspect.label,
                    onClick = { dialog = SettingsDialogKind.ASPECT },
                )
                RowDivider(icon = true)
                SettingToggleRow(
                    icon = Icons.Rounded.Crop,
                    title = "允许降低画质换取更多焦段",
                    subtitle = cropLensSubtitle,
                    checked = state.cropLensesEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(cropLensesEnabled = value) } },
                )
                RowDivider(icon = true)
                SettingToggleRow(
                    icon = Icons.Rounded.Iso,
                    title = "固定 ISO",
                    subtitle = isoSubtitle,
                    checked = state.fixedIso,
                    onCheckedChange = { value -> onUpdate { it.copy(fixedIso = value) } },
                )
                RowDivider(icon = true)
                SettingToggleRow(
                    icon = Icons.Rounded.FilterCenterFocus,
                    title = "点按对焦",
                    subtitle = tapFocusSubtitle,
                    checked = state.tapFocusEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(tapFocusEnabled = value) } },
                )
                if (frontCameraAvailable) {
                    RowDivider(icon = true)
                    SettingToggleRow(
                        icon = Icons.Rounded.Flip,
                        title = "前置镜头镜像",
                        subtitle = mirrorFrontSubtitle,
                        checked = state.mirrorFrontCamera,
                        onCheckedChange = { value -> onUpdate { it.copy(mirrorFrontCamera = value) } },
                    )
                }
                RowDivider(icon = true)
                SettingToggleRow(
                    icon = Icons.Rounded.Save,
                    title = "保存原始 RAW (DNG)",
                    subtitle = saveRawSubtitle,
                    checked = state.saveRawDng,
                    onCheckedChange = { value -> onUpdate { it.copy(saveRawDng = value) } },
                )
                RowDivider(icon = true)
                SettingToggleRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "快门声音",
                    subtitle = "手指按下快门的一瞬间播放的机械声",
                    checked = state.shutterSound,
                    onCheckedChange = { value -> onUpdate { it.copy(shutterSound = value) } },
                )
                RowDivider(icon = true)
                SettingValueRow(
                    icon = Icons.Rounded.Palette,
                    title = "快门颜色",
                    subtitle = "简洁金属快门按键的阳极氧化配色",
                    value = state.shutterColor.label,
                    onClick = { dialog = SettingsDialogKind.SHUTTER_COLOR },
                )
                RowDivider(icon = true)
                SettingValueRow(
                    icon = Icons.Rounded.BrandingWatermark,
                    title = "水印选择",
                    subtitle = state.watermark.note,
                    value = state.watermark.label,
                    onClick = { dialog = SettingsDialogKind.WATERMARK },
                )
                RowDivider(icon = true)
                SettingValueRow(
                    icon = Icons.Rounded.FormatColorText,
                    title = "水印文字颜色",
                    subtitle = watermarkInkSubtitle,
                    value = state.watermarkInk.label,
                    onClick = { dialog = SettingsDialogKind.WATERMARK_INK },
                )
                if (state.watermark == WatermarkStyle.SIGNATURE || state.watermark == WatermarkStyle.SIGNATURE_DATE) {
                    RowDivider(icon = true)
                    SettingValueRow(
                        icon = Icons.Rounded.Edit,
                        title = "签名名字",
                        subtitle = "显示在签名里；留空会回退到 LUCID 400，最多 24 个字符",
                        value = state.signatureName.ifBlank { "LUCID 400" },
                        onClick = { dialog = SettingsDialogKind.SIGNATURE_NAME },
                    )
                }
            }

            SectionLabel("胶片与物理效果")
            SettingsGroup {
                SettingValueRow(
                    icon = Icons.Rounded.Tune,
                    title = "物理效果",
                    subtitle = "Halation、暗角、边缘柔化、色差、片门抖动、闪烁、灰尘、划痕的独立开关",
                    value = "管理",
                    onClick = onOpenEffects,
                )
            }

            SectionLabel("设备与成像管线")
            SettingsGroup {
                if (capabilities == null) {
                    Text(
                        text = "相机权限授予并打开取景器后，会在这里显示本机的 RAW 能力检测结果。",
                        color = Muted,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    PipelineInfoRows(capabilities)
                }
            }

            SectionLabel("其他")
            SettingsGroup {
                SettingValueRow(
                    icon = Icons.Rounded.Info,
                    title = "关于相机",
                    subtitle = "Lucid 400 是什么、它如何冲洗一张照片，以及它的边界与开源许可",
                    value = null,
                    onClick = onOpenAbout,
                )
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = "Lucid 400  1.2.4  ·  开源软件（GPL-3.0-or-later）·  by Watts\n独立项目，与任何胶卷厂商无关联、未获授权或赞助。",
                color = Muted.copy(alpha = 0.78f),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    when (dialog) {
        SettingsDialogKind.ASPECT -> ChoiceDialog(
            title = "画幅比例",
            options = FilmAspect.entries.map { aspect ->
                ChoiceOption(aspect.name, aspect.label, aspect.note)
            },
            selectedKey = state.aspect.name,
            onSelect = { key ->
                onUpdate { it.copy(aspect = FilmAspect.valueOf(key)) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialogKind.SHUTTER_COLOR -> ChoiceDialog(
            title = "快门颜色",
            options = ShutterColor.entries.map { color ->
                ChoiceOption(
                    key = color.name,
                    label = color.label,
                    note = null,
                    swatch = listOf(Color(color.highlight), Color(color.base), Color(color.shade)),
                )
            },
            selectedKey = state.shutterColor.name,
            onSelect = { key ->
                onUpdate { it.copy(shutterColor = ShutterColor.valueOf(key)) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialogKind.WATERMARK -> ChoiceDialog(
            title = "水印选择",
            options = WatermarkStyle.entries.map { style ->
                ChoiceOption(style.name, style.label, style.note)
            },
            selectedKey = state.watermark.name,
            onSelect = { key ->
                onUpdate { it.copy(watermark = WatermarkStyle.valueOf(key)) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialogKind.WATERMARK_INK -> ChoiceDialog(
            title = "水印文字颜色",
            options = WatermarkInk.entries.map { ink ->
                ChoiceOption(
                    key = ink.name,
                    label = ink.label,
                    note = ink.note,
                    swatch = listOf(Color(ink.argb)),
                )
            },
            selectedKey = state.watermarkInk.name,
            onSelect = { key ->
                onUpdate { it.copy(watermarkInk = WatermarkInk.valueOf(key)) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialogKind.SIGNATURE_NAME -> SignatureNameDialog(
            initial = state.signatureName,
            onConfirm = { name ->
                onUpdate { it.copy(signatureName = name.trim().take(24)) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun PipelineInfoRows(caps: DeviceCapabilities) {
    val raw = caps.pipeline == CameraPipeline.RAW_DNG
    InfoRow(
        label = "设备",
        value = "${caps.manufacturer} ${caps.model}".trim(),
        valueColor = Paper,
    )
    RowDivider(icon = false)
    InfoRow(
        label = "当前镜头",
        value = caps.lensLabel,
        valueColor = Paper,
        note = "冷启动默认选择按 35mm 等效焦段识别的主摄；同焦距的重复 Camera2 条目会先去重。手动切换只在本次运行内保留，重启后回到主摄。",
    )
    RowDivider(icon = false)
    InfoRow(
        label = "成像管线",
        value = caps.pipeline.label,
        valueColor = if (raw) Moss else Warning,
        note = if (raw) "Camera2 RAW → DngCreator → 16-bit float 胶片显影。"
        else "明确降级：输入为 ISP 处理后的 JPG；不会把它冒充为 RAW/DNG 成片。",
    )
    RowDivider(icon = false)
    InfoRow(
        label = "RAW 能力检测",
        value = if (caps.rawSupported) caps.rawLongLabel else "未检测到可用 RAW",
        valueColor = if (caps.rawSupported) Paper else Warning,
        note = buildString {
            append("RAW capability flag: ${caps.rawCapabilityFlag} · ")
            append("输出格式: ${caps.rawFormatsAvailable.joinToString().ifEmpty { "无" }}\n")
            append("传感器约 ${caps.sensorBits}-bit · CFA ${cameraCfaName(caps.cfaArrangement)} · ")
            append("硬件级别 ${caps.hardwareLevel} · ISO ${caps.isoRange}\n")
            append("预览 ${caps.previewWidth}×${caps.previewHeight} · JPG 输出 ${caps.jpegWidth}×${caps.jpegHeight}")
        },
    )
    RowDivider(icon = false)
    InfoRow(
        label = "DNG 与元数据",
        value = if (caps.dngCreatorAvailable) "DngCreator 可用" else "DngCreator 不可用",
        valueColor = if (caps.dngCreatorAvailable) Paper else Warning,
        note = "拍摄时尽力读取：曝光时间、ISO、黑/白电平、白平衡增益、CCM、镜头阴影、坏点图、噪声模型；不可用的项目会在成片元数据中注明。原始 DNG 是否写入由「保存原始 RAW (DNG)」决定。",
    )
}

private fun cameraCfaName(cfa: Int): String = when (cfa) {
    0 -> "RGGB"
    1 -> "GRBG"
    2 -> "GBRG"
    3 -> "BGGR"
    else -> "未知"
}

@Composable
fun EffectsScreen(
    state: SettingsState,
    onBack: () -> Unit,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val film = state.film
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = "物理效果", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 28.dp),
        ) {
            // Current stock read-out.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(InkRaised)
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilmCanisterIcon(
                    film = film,
                    modifier = Modifier.width(52.dp).height(52.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "当前胶卷 · ${film.label}",
                        color = Paper,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "下列开关是全局主开关；具体强度来自每款胶卷的预设，所有缺陷默认克制。",
                        color = Muted,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            SectionLabel("光学效应（在线性光 / 显影前生效）")
            SettingsGroup {
                EffectToggleRow(
                    title = "Halation · 片基光晕",
                    subtitle = "只取高光边缘的暖橙红反射，再作为胶片额外曝光叠加；不是 Bloom / 高光柔化。",
                    checked = state.halationEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(halationEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "暗角",
                    subtitle = "画面边缘的自然失光，强度与衰减曲线由胶卷预设决定。",
                    checked = state.vignetteEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(vignetteEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "边缘柔化",
                    subtitle = "画面四角轻微场曲柔化，中心保持清晰；不是整幅高斯模糊。",
                    checked = state.edgeSofteningEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(edgeSofteningEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "横向色差",
                    subtitle = "红/蓝通道绕画面中心做极小的径向错位，边缘会产生轻微彩边。",
                    checked = state.chromaticAberrationEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(chromaticAberrationEnabled = value) } },
                )
            }

            SectionLabel("机械 / 物理缺陷（输出映射后生效）")
            SettingsGroup {
                EffectToggleRow(
                    title = "片门抖动",
                    subtitle = "整帧微小平移与旋转，带一点片门与机身机构的松动感。",
                    checked = state.frameJitterEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(frameJitterEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "曝光闪烁",
                    subtitle = "每一张有轻微的曝光波动，像老片门与放映机的呼吸。",
                    checked = state.flickerEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(flickerEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "灰尘",
                    subtitle = "随机的细小灰尘斑点，数量、大小与透明感跟随胶卷预设。",
                    checked = state.dustEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(dustEnabled = value) } },
                )
                RowDivider(icon = false)
                EffectToggleRow(
                    title = "划痕",
                    subtitle = "少量纵向发丝划痕，始终克制；可随时完全关闭。",
                    checked = state.scratchesEnabled,
                    onCheckedChange = { value -> onUpdate { it.copy(scratchesEnabled = value) } },
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "当前预设强度",
                color = PaperDim,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                modifier = Modifier.padding(start = 6.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append("Halation ${fmt(film.halation.strength)} · 色差 ${fmt(film.lens.chromaticAberration)} · 暗角 ${fmt(film.lens.vignetteStrength)}\n")
                    append("片门抖动 ${fmt(film.defects.frameJitter)} · 闪烁 ${fmt(film.defects.flicker)} · 灰尘 ${fmt(film.defects.dust)} · 划痕 ${fmt(film.defects.scratches)}")
                },
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "机械与物理缺陷是最后一步才加入的风格化选项；它们不会每张都强烈出现，也不会伪装成光学真实。颗粒与色调曲线始终来自胶卷预设本身，不在此处关闭。",
                color = Muted.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

private fun fmt(value: Float): String = String.format(Locale.US, "%.2f", value)

@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = "关于相机", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 8.dp, bottom = 32.dp),
        ) {
            // Hero.
            Text(
                text = "OPEN-SOURCE FILM SIMULATION CAMERA",
                color = Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Lucid",
                    color = Paper,
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    letterSpacing = (-1.0).sp,
                )
                Text(
                    text = "-400",
                    color = Amber,
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.Normal,
                    fontSize = 40.sp,
                    letterSpacing = (-0.8).sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "一台直接读取 RAW 的开源胶片模拟相机。",
                color = PaperDim,
                fontFamily = FontFamily.Serif,
                fontSize = 17.sp,
                lineHeight = 25.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                CompactPill("v1.2.4")
                CompactPill("19 款胶卷")
                CompactPill("GPL-3.0")
                CompactPill("by Watts")
            }
            ProjectLinkCard(
                onClick = {
                    runCatching { uriHandler.openUri("https://github.com/Watts-wa/Lucid-400") }
                },
            )

            AboutSection("软件")
            AboutParagraph(
                "Lucid 400 是一台开源的胶片模拟相机。支持 Camera2 RAW 的设备会直接读取 RAW_SENSOR / RAW10 / RAW12，在至少 16-bit 浮点的线性光空间中完成显影；没有可用 RAW 时使用 JPG 兼容模式。"
            )
            AboutParagraph(
                "成片与 DNG 保存在 Pictures/Lucid400/；「保存原始 RAW (DNG)」默认关闭。实时取景来自相机 YUV 流，保存的成片由独立的 RAW 显影流程生成。"
            )

            AboutSection("显影流程")
            ProcessStep("01", "RAW 校正", "解包 RAW，处理黑/白电平、坏点、镜头阴影、白平衡与色彩矩阵，再完成去马赛克。")
            ProcessStep("02", "曝光与光学", "在浮点线性光中保留高光，加入色差、暗角、边缘柔化与 Halation。")
            ProcessStep("03", "胶片与颗粒", "每款胶卷使用独立的 H&D 密度曲线、色彩响应与密度域颗粒；黑白卷以 B&W Mix 近似光谱响应。")
            ProcessStep("04", "输出", "映射到 sRGB，裁切、按手机方向旋转、添加水印并编码为 JPEG。")

            AboutSection("拍摄功能")
            AboutParagraph(
                "点按对焦默认关闭。开启后点按取景画面选择对焦位置，约 3 秒后自动恢复连续对焦；关闭时仅使用相机自动对焦。"
            )
            AboutParagraph(
                "专业模式在取景器下方提供曝光补偿、快门与 ISO 三个控制：可以用滑轨调整曝光补偿，用刻度拨盘选择快门速度和 ISO；固定 ISO 开启时 ISO 锁定，不能手动调节。"
            )
            AboutParagraph(
                "固定 ISO 把传感器灵敏度锁定到当前胶卷的 ISO，只通过快门时间调整曝光。原生焦段切换只列出满足 RAW 与 800 万像素要求的镜头，按 35 mm 等效焦段显示，冷启动默认主摄。"
            )
            AboutParagraph(
                "「允许降低画质换取更多焦段」开启后，会以主摄增加 35mm、50mm 裁切；当存在 70–90mm 长焦且没有原生 100mm 时，再加入 100mm 裁切。裁切同时作用于取景画面与成片 JPEG，分辨率相应降低；保存的 DNG 仍是未经裁切的完整传感器画面。"
            )
            AboutParagraph(
                "镜头下方保留一个小而轻的闪光开关，支持关闭、自动、开启三档，默认关闭。固定 ISO 或手动曝光开启时无法使用闪光灯；设备不支持闪光灯时开关会禁用。"
            )
            AboutParagraph(
                "异步暗房最多容纳 4 张照片：1 张冲洗中、3 张等待。相册可以查看冲洗进度；总览的已冲洗卡片可以横向翻看照片，胶片集按最新在前列出全部照片并支持多选删除。底片册支持收藏、删除、缩放与拖动，单击画面可隐藏或显示全部界面。"
            )
            AboutParagraph(
                "相册总览、胶片集与底片册会在显示期间定时重新读取 MediaStore，系统相册中删除的照片也会自动消失；删除前会先请求确认。"
            )
            AboutParagraph(
                "水印可选 Lucid 签名、签名 + 日期、纯日期日期戳与胶片边框；文字有白色、橙色，签名名字默认 LUCID 400。"
            )

            AboutSection("19 款胶卷")
            AboutParagraph(
                "Portra 400、Gold 200、Ektar 100、UltraMax 400 / 全能 400、Superia X-Tra 400、Pro 400H、Velvia 50、Provia 100F、Ektachrome E100、Tri-X 400、HP5 Plus 400、Acros 100 II、CineStill 800T、Delta 100、LomoChrome Purple、乐凯 C400、乐凯 C200、乐凯 SHD 100、乐凯 SHD 400。"
            )
            AboutParagraph(
                "每款胶卷都有独立的影调、色彩、颗粒、Halation 与光学参数，并配有单独的暗盒图标。"
            )

            AboutSection("兼容与边界")
            HonestBlock("JPG 兼容模式", "设备或当前镜头没有可用 RAW 时进入该模式，界面、成片元数据与片边标记都会注明。")
            HonestBlock("风格化模拟", "成片是胶片风格模拟，不是胶卷厂商的官方 LUT，也不是物理级光谱还原。")
            HonestBlock("设备支持", "RAW / DNG、固定 ISO、专业模式的手动 ISO / 快门、闪光灯、点按对焦与焦段列表由设备的 Camera2 能力决定；当前为单帧 RAW 显影，不含多帧 HDR 融合。")

            AboutSection("开源许可")
            AboutParagraph(
                "Lucid 400 以 GNU General Public License v3.0 or later 发布，源码与许可文本随工程提供。Inconsolata 字体使用 SIL OFL 1.1。"
            )
            AboutParagraph(
                "Lucid 400 是独立开源项目，与任何胶卷厂商无关联，未获授权、合作或赞助。胶卷名称与商标归各自权利人所有。"
            )

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
            Spacer(Modifier.height(14.dp))
            Text(
                text = "LUCID 400  ·  v1.2.4  ·  19 STOCKS",
                color = Muted.copy(alpha = 0.8f),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Shared settings UI
// -------------------------------------------------------------------------------------------------

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = Paper,
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = title,
            color = Paper,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Muted,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 7.dp),
    )
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(InkRaised)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape),
        content = content,
    )
}

@Composable
private fun RowDivider(icon: Boolean) {
    HorizontalDivider(
        modifier = Modifier.padding(start = if (icon) 62.dp else 16.dp, end = 16.dp),
        thickness = 1.dp,
        color = Color.White.copy(alpha = 0.055f),
    )
}

@Composable
private fun SettingIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.055f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PaperDim,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun SettingValueRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    value: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Muted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.5.sp,
                )
            }
        }
        // Fixed-width trailing slot: every value and chevron share the same right-aligned column.
        Row(
            modifier = Modifier.width(96.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (value != null) {
                Text(
                    text = value,
                    color = Amber.copy(alpha = 0.92f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(2.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Muted.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 66.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Muted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.5.sp,
                )
            }
        }
        Box(
            modifier = Modifier.width(96.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = LucidSwitchColors(),
            )
        }
    }
}

@Composable
private fun EffectToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 66.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = Muted,
                fontSize = 11.5.sp,
                lineHeight = 16.5.sp,
            )
        }
        Box(
            modifier = Modifier.width(96.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = LucidSwitchColors(),
            )
        }
    }
}

@Composable
private fun LucidSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Ink,
    checkedTrackColor = Amber,
    uncheckedThumbColor = PaperDim,
    uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
)

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color,
    note: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = label,
                color = Muted,
                fontSize = 11.5.sp,
                modifier = Modifier.width(92.dp).padding(top = 2.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 19.sp,
                modifier = Modifier.weight(1f),
            )
        }
        if (!note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = note,
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 102.dp),
            )
        }
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<ChoiceOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1A17),
        titleContentColor = Paper,
        textContentColor = PaperDim,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEach { option ->
                    val selected = option.key == selectedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(option.key) }
                            .background(if (selected) Amber.copy(alpha = 0.08f) else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (option.swatch != null) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (option.swatch.size >= 2) Brush.verticalGradient(option.swatch)
                                        else SolidColor(option.swatch.first())
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                color = if (selected) Paper else PaperDim,
                                fontSize = 14.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (!option.note.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = option.note,
                                    color = Muted,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Amber),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "已选择",
                                    tint = Ink,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .border(1.2.dp, Muted.copy(alpha = 0.45f), CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = PaperDim, fontSize = 14.sp)
            }
        },
    )
}

@Composable
private fun SignatureNameDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1A17),
        titleContentColor = Paper,
        textContentColor = PaperDim,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "签名名字",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "手写签名会显示在照片右下角。输入自己的名字、工作室名或想留的称呼；留空不会写入个人姓名。",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("名字或签名") },
                    placeholder = { Text("LUCID 400") },
                    supportingText = { Text("${text.length}/24 · 留空时回退到 LUCID 400") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(text.trim()) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Paper,
                        unfocusedTextColor = Paper,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Amber,
                        unfocusedBorderColor = Paper.copy(alpha = 0.24f),
                        cursorColor = Amber,
                        focusedLabelColor = Amber,
                        unfocusedLabelColor = Muted,
                        focusedPlaceholderColor = Muted.copy(alpha = 0.7f),
                        unfocusedPlaceholderColor = Muted.copy(alpha = 0.7f),
                        focusedSupportingTextColor = Muted,
                        unfocusedSupportingTextColor = Muted,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }) {
                Text("确定", color = Amber, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = PaperDim, fontSize = 14.sp)
            }
        },
    )
}

// -------------------------------------------------------------------------------------------------
// About screen helpers
// -------------------------------------------------------------------------------------------------

@Composable
private fun CompactPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = PaperDim,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 0.4.sp,
        )
    }
}

@Composable
private fun ProjectLinkCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(shape)
            .background(InkRaised)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .clickable(role = Role.Button, onClickLabel = "打开 GitHub 项目", onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = null,
            tint = Amber,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "GitHub 项目",
                color = Paper,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "github.com/Watts-wa/Lucid-400",
                color = PaperDim,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.Rounded.OpenInNew,
            contentDescription = null,
            tint = Amber,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AboutSection(title: String) {
    Column(modifier = Modifier.padding(top = 26.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(1.5.dp)
                    .background(Amber),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                color = Paper,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.1).sp,
            )
        }
    }
}

@Composable
private fun AboutParagraph(text: String) {
    Text(
        text = text,
        color = PaperDim,
        fontSize = 13.5.sp,
        lineHeight = 22.sp,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun ProcessStep(number: String, title: String, body: String) {
    Row(
        modifier = Modifier.padding(top = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = number,
            color = Amber,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            modifier = Modifier.width(30.dp).padding(top = 2.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = body,
                color = Muted,
                fontSize = 12.5.sp,
                lineHeight = 19.5.sp,
            )
        }
    }
}

@Composable
private fun HonestBlock(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(InkRaised)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = title,
            color = Paper,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
    }
}
