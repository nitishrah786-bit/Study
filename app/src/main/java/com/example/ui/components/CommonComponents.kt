package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.model.DayPhase
import com.example.ui.model.DeviceSnapshot
import com.example.ui.model.MoodTone
import com.example.ui.model.PendingDeviceAction
import com.example.ui.theme.MoodAnxiousColor
import com.example.ui.theme.MoodCalmColor
import com.example.ui.theme.MoodHappyColor
import com.example.ui.theme.MoodSadColor
import com.example.ui.theme.MoodWarmColor
import kotlin.math.sin

@Composable
fun CompanionAvatarOrb(
    size: Dp = 44.dp,
    isPulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPulsing) 1.14f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPulsing) 750 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_assistant_avatar)
    } else {
        null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.primary.copy(
                        alpha = if (isPulsing) 0.24f else 0.12f
                    )
                )
        )
        AsyncImage(
            model = R.drawable.img_assistant_avatar,
            contentDescription = stringResource(R.string.cd_assistant_avatar),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size - 6.dp)
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun VoiceWaveformBars(
    audioLevel: Float,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wave_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.height(24.dp)) {
        val barCount = 7
        val barWidth = size.width / (barCount * 2f)
        val gap = barWidth
        val startX = (size.width - (barCount * barWidth + (barCount - 1) * gap)) / 2f
        val dynamicBoost = (0.35f + audioLevel * 0.65f).coerceIn(0.3f, 1f)

        for (i in 0 until barCount) {
            val wave = (sin(phase + i * 0.8f) + 1f) / 2f
            val h = size.height * (0.24f + wave * 0.76f * dynamicBoost)
            val x = startX + i * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MoodBadgeChip(
    mood: MoodTone,
    modifier: Modifier = Modifier
) {
    val dotColor = when (mood) {
        MoodTone.WARM -> MoodWarmColor
        MoodTone.HAPPY -> MoodHappyColor
        MoodTone.SAD -> MoodSadColor
        MoodTone.STRESSED -> MoodAnxiousColor
        MoodTone.ANGRY -> MoodAnxiousColor
        MoodTone.NEUTRAL -> MoodCalmColor
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = dotColor.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = mood.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CompactDeviceStatusPill(
    snapshot: DeviceSnapshot,
    modifier: Modifier = Modifier
) {
    val phaseIcon = when (snapshot.dayPhase) {
        DayPhase.EARLY_MORNING -> Icons.Rounded.WbTwilight
        DayPhase.MORNING -> Icons.Rounded.WbSunny
        DayPhase.AFTERNOON -> Icons.Rounded.WbSunny
        DayPhase.EVENING -> Icons.Rounded.WbTwilight
        DayPhase.NIGHT -> Icons.Rounded.NightsStay
        DayPhase.LATE_NIGHT -> Icons.Rounded.Bedtime
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = phaseIcon,
                contentDescription = snapshot.dayPhase.labelEnglish,
                tint = if (snapshot.dayPhase.isNight) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "${snapshot.dayPhase.labelEnglish}${if (snapshot.timeText.isNotBlank()) " · ${snapshot.timeText}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (snapshot.isCharging) {
                    Icons.Rounded.BatteryChargingFull
                } else {
                    Icons.Rounded.BatteryStd
                },
                contentDescription = "Battery ${snapshot.batteryPercent} percent",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = "${snapshot.batteryPercent}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ConfirmDeviceActionDialog(
    action: PendingDeviceAction,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val (icon, title, body, confirmLabel, isDestructive) = when (action) {
        is PendingDeviceAction.OpenDialer -> DialogSpec(
            Icons.Rounded.Call,
            "Phone Dialer खोलें?",
            "${action.reason}\nNumber: ${action.number.ifBlank { "Choose in dialer" }}",
            "Dialer खोलें",
            false
        )
        is PendingDeviceAction.ComposeSms -> DialogSpec(
            Icons.Rounded.Sms,
            "SMS App खोलें?",
            "संदेश अपने आप नहीं भेजा जाएगा। SMS app खुलने के बाद आप खुद जाँचकर Send करें।\n\nDraft: ${action.body.take(120)}",
            "SMS खोलें",
            false
        )
        is PendingDeviceAction.SetAlarm -> DialogSpec(
            Icons.Rounded.Alarm,
            "Alarm सेट करें?",
            String.format("%02d:%02d बजे \"%s\" के लिए Clock app खोला जाएगा।", action.hour, action.minute, action.label),
            "Alarm खोलें",
            false
        )
        is PendingDeviceAction.SetTimer -> DialogSpec(
            Icons.Rounded.Timer,
            "Timer शुरू करें?",
            "${(action.seconds / 60).coerceAtLeast(1)} मिनट का timer Clock app में खोला जाएगा।",
            "Timer खोलें",
            false
        )
        is PendingDeviceAction.CreateReminder -> DialogSpec(
            Icons.Rounded.Event,
            "Reminder बनाएँ?",
            "Calendar app में \"${action.title}\" का इवेंट फॉर्म खोला जाएगा ताकि आप समय जाँचकर Save कर सकें।",
            "Calendar खोलें",
            false
        )
        is PendingDeviceAction.ClearAllHistory -> DialogSpec(
            Icons.Rounded.DeleteForever,
            "सारी चैट हिस्ट्री मिटाएँ?",
            "आपके फोन में सेव सभी ${action.count} conversations हमेशा के लिए delete हो जाएँगी।",
            "सब मिटाएँ",
            true
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("रद्द करें")
            }
        }
    )
}

private data class DialogSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val body: String,
    val confirmLabel: String,
    val isDestructive: Boolean
)
