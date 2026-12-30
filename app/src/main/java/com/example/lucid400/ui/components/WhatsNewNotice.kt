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
                    text = "WHAT'S NEW  ·  v${versionName.ifBlank { "1.2.3" }}",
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
                UpdateLine("01", "暗盒图标更新", "19 款胶卷全部换上新的透明立体暗盒插画。")
                UpdateLine("02", "镜头图标重绘", "镜头朝右，遮光罩更贴近镜身；超广角更短、主摄适中、长焦最长，并补充对焦环、距离窗等镜身细节。")
                UpdateLine("03", "点按对焦与自动对焦融合", "开启「点按对焦」后，点按取景画面选择对焦点，约 3 秒后自动恢复连续对焦。默认关闭。")
                UpdateLine("04", "闪光灯回归", "闪光灯位于镜头下方，支持关闭、自动、开启，默认关闭；固定 ISO 开启时不可用。")
                UpdateLine("05", "相册全屏看图", "底片册单击画面可隐藏或显示全部界面，方便全屏看图；「冲洗中」缩略图改为铺满。")
                UpdateLine("06", "GitHub 项目入口", "关于相机页面加入项目地址，可以直接打开 GitHub 仓库。")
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
