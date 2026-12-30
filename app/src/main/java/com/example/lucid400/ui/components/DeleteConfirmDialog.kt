package com.example.lucid400.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.ui.theme.ErrorRed
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim

/** Confirmation shown before any gallery or film-collection deletion. */
@Composable
fun DeleteConfirmDialog(
    photoCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = if (photoCount <= 1) "删除这张照片？" else "删除选中的 $photoCount 张照片？"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1A17),
        titleContentColor = Paper,
        textContentColor = PaperDim,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                color = Paper,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        },
        text = {
            Text(
                text = "将同时删除关联的原始 DNG（如有）。删除后无法恢复。",
                color = Muted,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("删除", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = PaperDim, fontSize = 14.sp)
            }
        },
    )
}
