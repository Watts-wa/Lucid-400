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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Iso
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
                    icon = Icons.Rounded.Iso,
                    title = "固定 ISO",
                    subtitle = isoSubtitle,
                    checked = state.fixedIso,
                    onCheckedChange = { value -> onUpdate { it.copy(fixedIso = value) } },
                )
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
                text = "Lucid 400  1.2.2  ·  开源软件（GPL-3.0-or-later）·  by Watts\n独立项目，与任何胶卷厂商无关联、未获授权或赞助。",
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
                text = "把一卷胶卷的影调、色彩与颗粒，烧录进最原始的传感器数据里。",
                color = PaperDim,
                fontFamily = FontFamily.Serif,
                fontSize = 17.sp,
                lineHeight = 25.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                CompactPill("v1.2.2")
                CompactPill("19 款胶卷")
                CompactPill("GPL-3.0")
                CompactPill("by Watts")
            }

            AboutSection("它是什么")
            AboutParagraph(
                "Lucid 400 是一台开源的胶片模拟相机。它不把预设做成贴在图上的滤镜：在支持 Camera2 RAW 的设备上，默认从 RAW_SENSOR / RAW10 / RAW12 获取传感器原始读数，在至少 16-bit float 的线性光空间里完成整条显影管线。设置中的「保存原始 RAW (DNG)」默认开启时，样张会用 DngCreator 归档原始 DNG；关闭后只保存冲洗成片。"
            )
            AboutParagraph(
                "取景器里的实时画面来自相机 YUV 流，并用一枚轻量色彩矩阵做近似提示；真正保存的成片不会经过这条预览捷径。若设备不提供 RAW，主界面会持续显示醒目的 JPG 兼容模式警告，并如实写入成片与元数据。"
            )

            AboutSection("一张照片如何被冲洗")
            ProcessStep("01", "RAW 与传感器校正", "Camera2 RAW 采集；开启「保存原始 RAW (DNG)」时用 DngCreator 归档原始 DNG。线性化、黑/白电平、坏点校正、镜头阴影、Bayer 域白平衡、色彩矩阵 CCM、Malvar-He-Cutler 去马赛克依次完成。")
            ProcessStep("02", "曝光与光学效应", "曝光归一化在浮点中保留大于 1 的高光。随后横向色差、暗角、四角柔化，以及只取高光边缘、以暖色额外曝光叠加的 Halation。")
            ProcessStep("03", "胶片骨架 · H&D 密度曲线", "每款胶卷都有独立的趾部、中间调斜率与高光肩部。暗部柔和抬升、高光平滑压缩，再由随胶卷变化的扫描密度范围得到对比度，而不是一个对比度滑块。")
            ProcessStep("04", "密度域颗粒与色彩响应", "颗粒在光密度域合成：细胞大小、空间聚集、RGB 相关性与随曝光变化的强度都来自预设，不是逐像素高斯噪声。色彩响应由胶片矩阵、整体/分区饱和度与阴影/中间调/高光色偏组成；黑白卷用 B&W Mix 近似光谱响应。")
            ProcessStep("05", "显示映射与物理缺陷", "扫描/显示映射到 sRGB 后，灰尘、划痕、片门抖动等机械缺陷作为可独立关闭的兜底选项才被加入，然后裁切、按手机物理方向旋转、水印与 JPEG 编码。")

            AboutSection("相机与拍摄")
            AboutParagraph(
                "固定 ISO：开启后相机会锁定到当前胶卷的标称 ISO，只通过快门时间自动调整曝光；切换胶卷时会重新对齐。若胶卷 ISO 超出镜头支持范围，会取最接近的可用值并在界面提示。固定 ISO 依赖 Camera2 手动传感器能力，不支持的镜头会明确提示并保持自动曝光。"
            )
            AboutParagraph(
                "原生镜头切换：右下角的侧面镜头图标上方会弹出一个小窗，只列出 Android Camera2 报告、且满足 RAW 与至少 800 万像素要求的原生镜头；不合格的直接不显示。小窗只写镜头名称（超广角 / 主摄 / 长焦）和 35 mm 等效焦段，点空白处即可关闭。相同焦距的重复上报会先去重，每次冷启动默认调用主摄；同一进程内切换后可在返回应用时保留所选镜头。"
            )
            AboutParagraph(
                "方向与相册：界面始终锁定竖屏、不随旋转改变布局；加速度计识别手机物理朝向，使横拍与竖拍的成片按正确方向保存，保存 DNG 时也使用同一方向。底部相册先打开总览页：上方「已冲洗」显示最新一张成片，点入底片册后可双指缩放、双击放大/还原并拖动；下方「冲洗中」显示当前缩略图、阶段、百分比与排队张数，卡片不响应点击。"
            )
            AboutParagraph(
                "保存原始 RAW (DNG)：设置 → 拍摄 → 「保存原始 RAW (DNG)」默认开启。开启时，每张 RAW 成片会同时在 Pictures/Lucid400/DNG/ 留下原始 DNG；关闭后仍使用 RAW 显影，但只保存 JPEG，不写 DNG。"
            )
            AboutParagraph(
                "异步暗房：按下快门后只等待这张照片完成短促的捕获，显影、保存和缩略图生成由后台串行队列处理（1 张正在冲洗 + 最多 3 张等待）。显影时取景框保持可用，可继续拍下一张；队列满 4 张时快门暂时锁定并在底部提示，直到有一张出片。"
            )
            AboutParagraph(
                "实时预览恢复高分辨率，使用接近 1280×960 的 4:3 YUV 流、轻量色彩矩阵与独立预览线程，便于在取景时判断是否对上焦；原先的「预览近似」小标签已经移除。取景框周围的提示不参与布局，因此拍照前后取景框位置保持固定。"
            )
            AboutParagraph(
                "水印与片边：可单独选择白色或橙色水印文字。签名与签名 + 日期提供「签名名字」输入框（默认 LUCID 400，最多 24 个字符，留空时回退 LUCID 400）；开发者名字不会自动出现在照片里。新增「纯日期」：右下角橙红色发光日期戳，类似胶片相机的石英日期背，格式为「'年 月 日」。胶片边框的齿孔和全部片边字只沿着两条长边排布，短边只保留细黑边；竖幅成片会沿左右长边旋转排字，接近真实 135 胶片把长边作为片边、短边作为裁切边的做法。"
            )

            AboutSection("十九款胶卷")
            AboutParagraph(
                "Portra 400、Gold 200、Ektar 100、UltraMax 400 / 全能 400、Superia X-Tra 400、Pro 400H、Velvia 50、Provia 100F、Ektachrome E100、Tri-X 400、HP5 Plus 400、Acros 100 II、CineStill 800T、Delta 100、LomoChrome Purple、乐凯 C400、乐凯 C200、乐凯 SHD 100、乐凯 SHD 400。"
            )
            AboutParagraph(
                "每款胶卷的预设都是可版本化的数据：影调（趾部、斜率、肩部、扫描密度范围）、色彩（染料串扰矩阵、饱和度、分区色调）、黑白 Mix、颗粒（强度、尺寸、曝光依赖、RGB 相关性、聚集程度）、Halation、镜头与光学、以及缺陷倾向。当前预设目录版本为 ${FilmCatalog.CATALOG_VERSION}。"
            )

            AboutSection("开发者")
            AboutParagraph(
                "Watts：Lucid 400 的设计、开发与维护者。这个项目以 GPL-3.0-or-later 开源，欢迎学习、修改与再分发；署名只用于说明作者，不改变开源许可。"
            )

            AboutSection("边界与诚实声明")
            HonestBlock(
                "JPG 兼容模式是显式降级",
                "当设备或当前镜头未暴露可用的 Camera2 RAW 时，Lucid 400 不会静默用 JPG 冒充高规格管线。相册与设置会持续显示警告，成片边框标记为 JPG COMPAT，元数据 pipeline 字段记为 JPG_FALLBACK。"
            )
            HonestBlock(
                "这是估算模拟，不是光谱测量",
                "手机 RGB 传感器无法严格重建胶片完整光谱。各胶卷特征来自厂商资料与公开实拍观察，所有数值是为移动成像调校的估算参数，不是厂商 LUT，也不是物理级光谱还原。黑白卷的 B&W Mix 与彩色卷色彩敏感描述同样只是近似。"
            )
            HonestBlock(
                "与胶卷厂商无关联",
                "Portra、Gold、Ektar、UltraMax、Superia、Velvia、Provia、Ektachrome、Tri-X、HP5、Acros、CineStill、Delta、LomoChrome、乐凯等名称与商标归各自权利人所有。Lucid 400 是独立开源项目，未获任何胶卷厂商的授权、合作、赞助或认可，也不代表其出品。"
            )
            HonestBlock(
                "设备范围与预览",
                "基于 OPPO Find X9（Android 16）的目标设备开发，并按 Camera2 标准做通用能力检测：冷启动优先使用按等效焦段识别的主摄，主摄不可用时才回退到其它 RAW 镜头或 JPG 兼容路径。镜头列表完全由手机 Camera2 报告的原生摄像头决定；不同 ColorOS 版本若隐藏了某颗物理镜头，本软件无法凭空列出它。实时取景画面是高分辨率风格近似，只有按下快门后生成的成片走完整显影流程。"
            )

            AboutSection("开源许可")
            AboutParagraph(
                "Lucid 400 以 GNU General Public License v3.0 or later 发布。完整源代码、GPL-3.0 许可文本、公开资料出处与开发说明随工程一并提供。界面中的胶卷罐插画、标志与快门音效均由本工程绘制或合成；标题、关于页标志与成片文字使用的 Consolas 风格字体是 SIL OFL 许可的 Inconsolata（Consolas 本身为微软专有字体，不能随开源应用再分发）。没有使用任何胶卷厂商的官方标志、包装设计或第三方 LUT。"
            )
            AboutParagraph(
                "你可以自由学习、修改与再分发；若分发修改后的版本，请遵循 GPL-3.0-or-later 的相同许可条款，并保留独立项目与非官方声明。"
            )

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
            Spacer(Modifier.height(14.dp))
            Text(
                text = "LUCID 400  ·  v1.2.2  ·  CATALOG ${FilmCatalog.CATALOG_VERSION}  ·  19 STOCKS\nDesigned & developed by Watts. Built with care for people who still love the ritual of film.",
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
