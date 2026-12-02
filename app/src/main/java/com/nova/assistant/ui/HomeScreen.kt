package com.nova.assistant.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.assistant.NovaApp
import com.nova.assistant.core.RobotStateManager
import com.nova.assistant.data.NovaSettings

@Composable
fun HomeScreen(
    settings: NovaSettings,
    micGranted: Boolean,
    serviceRunning: Boolean,
    onToggleListening: () -> Unit,
    onSettings: () -> Unit,
    onPhone: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as NovaApp
    val face by RobotStateManager.face.collectAsState()
    val status by RobotStateManager.status.collectAsState()
    val level by RobotStateManager.level.collectAsState()
    val mic by RobotStateManager.micOn.collectAsState()
    val transcript by app.brain.transcript.collectAsState()

    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(NovaColors.Navy2, NovaColors.DarkNavy, NovaColors.DeepBlack)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { app.brain.manualWake() }
    ) {
        NovaFace(face, level, eyeColorOf(settings.eyeColor), settings.animIntensity)

        // Top: current activity + quick access
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(status, Modifier.weight(1f), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "status") { s ->
                Text(s.ifBlank { tr("سلام! آماده‌ام.", "Hi! I'm ready.") }, color = NovaColors.NeonCyan.copy(alpha = 0.9f), fontSize = 14.sp)
            }
            Text("☎", fontSize = 22.sp, color = NovaColors.Muted, modifier = Modifier.clickable { onPhone() }.padding(10.dp))
            Text("⚙", fontSize = 22.sp, color = NovaColors.Muted, modifier = Modifier.clickable { onSettings() }.padding(10.dp))
        }

        // Bottom: transcript + mic chip
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            transcript.takeLast(2).forEach {
                Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    !micGranted -> tr("میکروفون: بدون مجوز", "Mic: no permission")
                    serviceRunning && mic -> tr("● شنود فعال — برای توقف لمس کن", "● Listening — tap to stop")
                    serviceRunning -> tr("● شنود فعال", "● Listening")
                    else -> tr("○ شنود خاموش — برای فعال‌سازی لمس کن", "○ Listening off — tap to enable")
                },
                color = if (serviceRunning) NovaColors.NeonCyan else NovaColors.Muted,
                fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f))
                    .clickable { onToggleListening() }.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}
