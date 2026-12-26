package com.hublauncher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val Accent = Color(0xFF4ADE9A)

@Composable
fun SettingsDialog(
    settings: LauncherSettings,
    isDefault: Boolean,
    onChange: (LauncherSettings) -> Unit,
    onReplay: () -> Unit,
    onMakeDefault: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF1E1F24))
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("إعدادات Hub Launcher", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("أنيماسيو سقوط الأيقونات", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.animEnabled,
                        onCheckedChange = { onChange(settings.copy(animEnabled = it)) },
                    )
                }

                if (settings.animEnabled) {
                    Text("النوع", color = Color(0xB3FFFFFF), fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Choice("نطة (Bounce)", settings.style == 0, Modifier.weight(1f)) {
                            onChange(settings.copy(style = 0))
                        }
                        Choice("ناعمة (Fade)", settings.style == 1, Modifier.weight(1f)) {
                            onChange(settings.copy(style = 1))
                        }
                    }

                    Text(
                        "السرعة بين السطور: ${settings.rowDelayMs} ms (أقل = أسرع)",
                        color = Color(0xB3FFFFFF),
                        fontSize = 13.sp,
                    )
                    Slider(
                        value = settings.rowDelayMs.toFloat(),
                        onValueChange = { onChange(settings.copy(rowDelayMs = it.toInt())) },
                        valueRange = 30f..200f,
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "عاود الأنيماسيو كل مرة نرجع للشاشة",
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.replayOnResume,
                            onCheckedChange = { onChange(settings.copy(replayOnResume = it)) },
                        )
                    }

                    OutlinedButton(onClick = onReplay, modifier = Modifier.fillMaxWidth()) {
                        Text("شوف الأنيماسيو دابا")
                    }
                }

                if (!isDefault) {
                    Button(onClick = onMakeDefault, modifier = Modifier.fillMaxWidth()) {
                        Text("خدمو كشاشة رئيسية افتراضية")
                    }
                } else {
                    Text("✓ Hub Launcher هو الشاشة الرئيسية دابا", color = Accent, fontSize = 13.sp)
                }

                TextButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("رجّع ترتيب التطبيقات للأصل", color = Color(0xFFFF8A80))
                }

                Spacer(Modifier.height(2.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("سدّ", color = Color.White)
                }
            }
        }
    }

    if (confirmReset) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AlertDialog(
                onDismissRequest = { confirmReset = false },
                title = { Text("ترجيع الترتيب؟") },
                text = { Text("غادي يرجع ترتيب التطبيقات كيما كان فالبداية.") },
                confirmButton = {
                    TextButton(onClick = { confirmReset = false; onReset() }) { Text("ايه، رجّع") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmReset = false }) { Text("لا") }
                },
            )
        }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Accent else Color(0xFF2C2D33))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFF0B1F15) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
