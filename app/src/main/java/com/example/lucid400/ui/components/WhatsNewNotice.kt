package com.example.lucid400.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim

/**
 * One-time "what's new" window, shown once for each new version code. It is deliberately ordered
 * below FirstRunNotice: a brand-new install sees the introduction first, then this update list.
 */
@Composable
fun WhatsNewNotice(
    versionName: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        containerColor = Color(0xFF1B1814),
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(
                    text = "WHAT'S NEW  ·  v${versionName.ifBlank { "1.2.4" }}",
                    color = Amber,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.size(height = 7.dp, width = 1.dp))
                Text(
                    text = "本次更新",
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                UpdateLine(
                    "01",
                    "专业模式",
                    "设置页顶部开启后，取景器下方显示曝光补偿、快门与 ISO 三个控制。曝光补偿是圆形按钮，自动时显示小太阳与右下角的小 A，调节后中间显示数值；点按后用滑轨调整，快门和 ISO 用刻度拨盘，拖动方向跟随手指，随时可按 Auto 回到自动。打开一个调整面板时，点另一个参数按钮会直接切换。Auto 按钮更小并靠左，滑轨和拨盘在面板中居中。调整范围按当前镜头自动识别，固定 ISO 开启时 ISO 锁定。",
                )
                UpdateLine(
                    "02",
                    "焦段直显与裁切",
                    "镜头图标已移除，右下角直接显示当前焦段，焦段列表也不再使用镜头图标。设置中开启「允许降低画质换取更多焦段」后，可加入 35mm、50mm 裁切；有 70–90mm 长焦时可加入 100mm 裁切。原生已有相同焦段时不重复显示。裁切会同时作用于取景画面与成片，分辨率相应降低；保存的 DNG 仍保留完整传感器画面。",
                )
                UpdateLine(
                    "03",
                    "相册总览",
                    "「已冲洗」去掉整块照片的卡片外框，所有照片统一高度、按原始比例展示，只保留描边与小圆角；第一张与下方信息卡片的左边界完全对齐，左侧仍在该边界裁切，右侧照片继续排到屏幕外，滑动后自动归位。信息卡片上边改为直角、底部保留圆角，仍显示当前照片的胶卷信息。点击照片进入底片册，右侧「胶片集」进入全部照片列表。",
                )
                UpdateLine(
                    "04",
                    "底片册",
                    "参数改为无背景显示，删去右侧重复显示的实际拍摄 ISO 与快门，只保留暗盒、胶片名称、片型与标称 ISO、RAW / DNG 行，以及底部的系统相册、收藏与删除按钮；删除前仍会确认。",
                )
                UpdateLine(
                    "05",
                    "胶片集与批量删除",
                    "胶片集保持两列卡片，缩略图放大裁切填满原照片框，不再留下黑边；按最新在前展示全部照片，右上角可进入选择模式，多选后统一删除。底片册和胶片集删除时都会弹出确认。",
                )
                UpdateLine(
                    "06",
                    "相册自动刷新",
                    "相册总览、胶片集与底片册显示期间会定时同步系统媒体库，在系统相册中删除的照片会自动消失。",
                )
                UpdateLine(
                    "07",
                    "轻量闪光开关",
                    "闪光灯缩成镜头下方的小型开关：关闭时不显示边框，选择自动或开启后才出现淡淡的框。",
                )
                UpdateLine(
                    "08",
                    "前置镜头镜像",
                    "设置 → 拍摄新增前置镜头镜像，仅在设备有可用前置镜头时显示。开启后只有前置镜头的取景与成片会左右镜像，点按对焦位置同步映射；保存 DNG 时通过方向标记保持一致，原始 RAW 像素不改，后置镜头不受影响。",
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "继续拍摄",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        },
    )
}

@Composable
private fun UpdateLine(number: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(25.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Amber.copy(alpha = 0.13f))
                .border(1.dp, Amber.copy(alpha = 0.24f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                color = Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.size(height = 2.dp, width = 1.dp))
            Text(
                text = body,
                color = PaperDim,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }
    }
}
