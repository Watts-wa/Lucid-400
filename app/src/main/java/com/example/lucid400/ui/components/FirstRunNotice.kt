package com.example.lucid400.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.example.lucid400.ui.theme.ConsolasStyle
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim

/**
 * Shown once after a fresh launch/enable. It teaches the only non-obvious gesture in the camera
 * (long-press the top-left wordmark to reach Settings) and carries the short independence notice.
 */
@Composable
fun FirstRunNotice(onDismiss: () -> Unit) {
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
                    text = "FIRST RUN  ·  WELCOME",
                    color = Amber,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.size(height = 7.dp, width = 1.dp))
                Text(
                    text = "第一次使用",
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Amber.copy(alpha = 0.13f))
                            .border(1.dp, Amber.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "Lucid",
                                color = Paper,
                                fontFamily = ConsolasStyle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                lineHeight = 25.sp,
                            )
                            Text(
                                text = "-400",
                                color = Amber,
                                fontFamily = ConsolasStyle,
                                fontWeight = FontWeight.Normal,
                                fontSize = 21.sp,
                                lineHeight = 25.sp,
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "长按进入设置",
                                color = Amber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                        Spacer(Modifier.size(height = 2.dp, width = 1.dp))
                        Text(
                            text = "左上角的标志就是设置入口",
                            color = PaperDim,
                            fontSize = 11.5.sp,
                        )
                    }
                }
                Spacer(Modifier.size(height = 12.dp, width = 1.dp))
                Text(
                    text = "长按左上角的 Lucid-400，可以换胶卷、设置固定 ISO、选择是否保存原始 RAW (DNG)、调整水印与物理效果。",
                    color = PaperDim,
                    fontSize = 12.sp,
                    lineHeight = 18.5.sp,
                )
                Spacer(Modifier.size(height = 12.dp, width = 1.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.035f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(15.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "独立项目 · 非官方模拟",
                        color = Amber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.7.sp,
                    )
                    Spacer(Modifier.size(height = 4.dp, width = 1.dp))
                    Text(
                        text = "Lucid 400 是独立开源项目，与任何胶卷厂商无关联，未获授权、合作或赞助。成片是胶片风格模拟，不是官方 LUT，也不是物理级光谱还原；RAW / DNG 的保存能力取决于设备支持。",
                        color = Muted,
                        fontSize = 10.sp,
                        lineHeight = 15.5.sp,
                    )
                }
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
                    text = "知道了，开始拍摄",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        },
    )
}
