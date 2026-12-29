package com.example.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import com.example.ui.model.DayPhase
import com.example.ui.model.DeviceSnapshot
import com.example.ui.model.PendingDeviceAction
import com.example.ui.model.SupportedAppInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface LocalCommandResult {
    data class InstantReply(val message: String) : LocalCommandResult
    data class NeedsConfirmation(val action: PendingDeviceAction, val previewMessage: String) : LocalCommandResult
    data class ActionExecuted(val message: String) : LocalCommandResult
}

class DeviceController(private val context: Context) {

    private val knownApps = listOf(
        SupportedAppInfo("youtube", "YouTube", listOf("com.google.android.youtube")),
        SupportedAppInfo("whatsapp", "WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b")),
        SupportedAppInfo("camera", "Camera", listOf("com.oplus.camera", "com.oppo.camera", "com.android.camera2", "com.google.android.GoogleCamera")),
        SupportedAppInfo("chrome", "Chrome", listOf("com.android.chrome")),
        SupportedAppInfo("maps", "Maps", listOf("com.google.android.apps.maps")),
        SupportedAppInfo("clock", "Clock", listOf("com.coloros.alarmclock", "com.google.android.deskclock", "com.android.deskclock")),
        SupportedAppInfo("calculator", "Calculator", listOf("com.coloros.calculator", "com.google.android.calculator", "com.android.calculator2")),
        SupportedAppInfo("spotify", "Spotify", listOf("com.spotify.music")),
        SupportedAppInfo("files", "Files", listOf("com.google.android.apps.nbu.files", "com.coloros.filemanager")),
        SupportedAppInfo("settings", "Settings", listOf("com.android.settings"), fallbackAction = Settings.ACTION_SETTINGS)
    )

    fun observeNetworkStatus(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        trySend(isCurrentlyOnline(cm))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyOnline(cm))
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                trySend(hasInternet)
            }
        }

        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            trySend(isCurrentlyOnline(cm))
        }

        awaitClose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // ignore if already unregistered
            }
        }
    }.distinctUntilChanged()

    private fun isCurrentlyOnline(cm: ConnectivityManager?): Boolean {
        val network = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getDeviceSnapshot(): DeviceSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val cal = Calendar.getInstance()
        val now = cal.time
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayPhase = DayPhase.fromHour(hour)
        val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateText = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(now)
        val weekdayText = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
        val deviceLabel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        return DeviceSnapshot(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            batteryTempC = tempTenths / 10f,
            timeText = timeText,
            dateText = dateText,
            weekdayText = weekdayText,
            hourOfDay = hour,
            dayPhase = dayPhase,
            deviceLabel = deviceLabel
        )
    }

    fun getInstalledSupportedApps(): List<SupportedAppInfo> {
        val pm = context.packageManager
        return knownApps.filter { app ->
            app.fallbackAction != null || app.packageNames.any { pkg ->
                try {
                    pm.getLaunchIntentForPackage(pkg) != null
                } catch (_: Exception) {
                    false
                }
            }
        }
    }

    fun launchApp(app: SupportedAppInfo): Boolean {
        val pm = context.packageManager
        for (pkg in app.packageNames) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                return startIntentSafely(intent)
            }
        }
        return app.fallbackAction?.let { openSettingsScreen(it) } ?: false
    }

    fun openSettingsScreen(action: String): Boolean {
        val intent = Intent(action)
        return startIntentSafely(intent)
    }

    fun openAppPermissionSettings(): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        return startIntentSafely(intent)
    }

    fun executeConfirmedAction(action: PendingDeviceAction): String {
        return when (action) {
            is PendingDeviceAction.OpenDialer -> {
                val safeNumber = action.number.filter { it.isDigit() || it == '+' }
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$safeNumber"))
                if (startIntentSafely(intent)) {
                    "Dialer khol diya hai ($safeNumber). Call dabane se pehle aap khud confirm kar sakte hain."
                } else {
                    "Is device par Phone Dialer nahi mila."
                }
            }
            is PendingDeviceAction.ComposeSms -> {
                val uri = Uri.parse("smsto:${action.recipient}")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", action.body)
                }
                if (startIntentSafely(intent)) {
                    "SMS app khol diya hai. Message bhejne se pehle aap ek baar dekh kar Send karein."
                } else {
                    "Is device par SMS app nahi mila."
                }
            }
            is PendingDeviceAction.SetAlarm -> {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                if (startIntentSafely(intent)) {
                    val formatted = String.format(Locale.getDefault(), "%02d:%02d", action.hour, action.minute)
                    "Clock app me $formatted ka alarm set karne ke liye khol diya hai."
                } else {
                    "Alarm set karne ke liye Clock app उपलब्ध nahi mila."
                }
            }
            is PendingDeviceAction.SetTimer -> {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                if (startIntentSafely(intent)) {
                    val mins = (action.seconds / 60).coerceAtLeast(1)
                    "$mins minute ka timer Clock app me khol diya hai."
                } else {
                    "Timer ke liye Clock app उपलब्ध nahi mila."
                }
            }
            is PendingDeviceAction.CreateReminder -> {
                val startMillis = System.currentTimeMillis() + action.delayMinutes * 60_000L
                val endMillis = startMillis + 30 * 60_000L
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, action.title)
                    putExtra(CalendarContract.Events.DESCRIPTION, action.note)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                }
                if (startIntentSafely(intent)) {
                    "Calendar reminder form khol diya hai: \"${action.title}\". Save button dabakar confirm karein."
                } else {
                    "Calendar app उपलब्ध nahi mila."
                }
            }
            is PendingDeviceAction.ClearAllHistory -> "Cleared"
        }
    }

    /**
     * Checks whether the user's message is a direct, safe local Android command
     * (works even offline without calling the cloud AI model).
     */
    fun tryParseLocalCommand(rawText: String): LocalCommandResult? {
        val text = rawText.trim()
        val lower = text.lowercase()
        val snapshot = getDeviceSnapshot()

        // Only match short direct device queries / actions
        if (lower in listOf("battery", "battery kitni hai", "battery batao", "बैटरी बताओ", "battery status", "charge kitna hai")) {
            val chargingStr = if (snapshot.isCharging) "charge ho rahi hai" else "discharging hai"
            return LocalCommandResult.InstantReply(
                "Abhi aapke ${snapshot.deviceLabel} ki battery ${snapshot.batteryPercent}% hai aur $chargingStr (Temp: ${String.format(Locale.getDefault(), "%.1f", snapshot.batteryTempC)}°C)."
            )
        }

        val dayNightText = if (snapshot.dayPhase.isNight) "Raat (Night)" else "Din (Day)"
        val careHint = when (snapshot.dayPhase) {
            DayPhase.EARLY_MORNING -> "Nayi subah shuru ho rahi hai, din shubh rahe!"
            DayPhase.MORNING -> "Suprabhat! Umeed hai aapka din shandaar jaaye."
            DayPhase.AFTERNOON -> "Dopahar ka samay hai, thoda paani zaroor pee lein."
            DayPhase.EVENING -> "Shaam ka waqt hai, thoda relax karne ka achha samay hai."
            DayPhase.NIGHT -> "Raat ka samay hai, aaram se baat kariye."
            DayPhase.LATE_NIGHT -> "Der raat ho chuki hai, agar thak gaye hon to thoda aaram kar lein."
        }

        val isDayNightQuery = listOf(
            "din hai ya raat", "raat hai ya din", "day or night", "night or day",
            "day night", "night day", "subah hai ya shaam", "shaam hai ya subah",
            "din hai kya", "raat hai kya", "kya waqt", "कौन सा समय", "दिन है या रात",
            "रात है या दिन", "सुबह है या शाम", "अभी दिन", "अभी रात"
        ).any { lower.contains(it) }

        if (isDayNightQuery) {
            return LocalCommandResult.InstantReply(
                "Abhi ${snapshot.dayPhase.labelHinglish} hai — yaani abhi $dayNightText ka samay chal raha hai. " +
                    "Ghadi mein ${snapshot.timeText} baj rahe hain (${snapshot.weekdayText}, ${snapshot.dateText}). $careHint"
            )
        }

        if (lower in listOf(
                "time", "samay", "time kya hua hai", "समय बताओ", "what time is it",
                "date", "tarikh", "aaj ki tarikh", "आज की तारीख", "aaj kya din hai",
                "kitna baje", "kitne baje", "what day is it", "आज कौन सा दिन है"
            )
        ) {
            return LocalCommandResult.InstantReply(
                "Ji Nitish! Abhi ${snapshot.dayPhase.labelHinglish} ($dayNightText) ke ${snapshot.timeText} ho rahe hain. " +
                    "Aaj ${snapshot.weekdayText}, ${snapshot.dateText} hai. $careHint"
            )
        }

        val isMadamGreeting = listOf(
            "hi madam", "hai madam", "hey madam", "hello madam", "helo madam",
            "hii madam", "sun madam", "suno madam", "madam ji", "madam",
            "हाय मैडम", "हैलो मैडम", "हेलो मैडम", "सुनो मैडम", "मैडम जी"
        ).any { lower == it || lower == "$it!" || lower == "$it." }

        if (isMadamGreeting) {
            return LocalCommandResult.InstantReply(
                "Ji Nitish! ${snapshot.dayPhase.greetingHinglish}. Boliye na, main dhyan se sun rahi hoon. Abhi ${snapshot.dayPhase.labelHinglish} ($dayNightText) ke ${snapshot.timeText} ho rahe hain — aaj aapka mann kaisa hai?"
            )
        }

        if (lower.contains("open settings") || lower.contains("settings kholo") || lower.contains("सेटिंग्स खोलो")) {
            return if (openSettingsScreen(Settings.ACTION_SETTINGS)) {
                LocalCommandResult.ActionExecuted("Phone Settings screen khol di hai.")
            } else {
                LocalCommandResult.InstantReply("Settings screen open nahi ho saki.")
            }
        }

        if (lower.contains("wifi settings") || lower.contains("wifi kholo") || lower.contains("वाईफाई खोलो")) {
            openSettingsScreen(Settings.ACTION_WIFI_SETTINGS)
            return LocalCommandResult.ActionExecuted("Wi-Fi Settings khol di hain.")
        }

        if (lower.contains("bluetooth settings") || lower.contains("bluetooth kholo")) {
            openSettingsScreen(Settings.ACTION_BLUETOOTH_SETTINGS)
            return LocalCommandResult.ActionExecuted("Bluetooth Settings khol di hain.")
        }

        // Sensitive: Call request -> always ask explicit confirmation!
        if (lower.startsWith("call ") || lower.contains("call karo") || lower.contains("कॉल करो")) {
            val digits = text.filter { it.isDigit() || it == '+' }
            val action = PendingDeviceAction.OpenDialer(
                number = digits,
                reason = "Aapki request par Phone Dialer kholna chahte hain. Call karne se pehle please confirm karein."
            )
            return LocalCommandResult.NeedsConfirmation(
                action = action,
                previewMessage = "Kisi ko call karne se pehle main aapki permission leta hoon. Kya main Phone Dialer khol doon?"
            )
        }

        // Sensitive: SMS request -> always ask explicit confirmation!
        if (lower.startsWith("sms ") || lower.contains("message bhejo") || lower.contains("संदेश भेजो")) {
            val action = PendingDeviceAction.ComposeSms(recipient = "", body = text)
            return LocalCommandResult.NeedsConfirmation(
                action = action,
                previewMessage = "SMS bhejne se pehle main aapki pushti (confirmation) leta hoon. Kya main SMS app kholoon?"
            )
        }

        // Alarm parsing
        if (lower.contains("alarm") || lower.contains("अलार्म")) {
            val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower)
            val cal = Calendar.getInstance()
            val hour: Int
            val minute: Int
            if (match != null) {
                var h = match.groupValues[1].toIntOrNull() ?: cal.get(Calendar.HOUR_OF_DAY)
                val m = match.groupValues[2].toIntOrNull() ?: 0
                val ampm = match.groupValues[3]
                if (ampm == "pm" && h < 12) h += 12
                if (ampm == "am" && h == 12) h = 0
                hour = h.coerceIn(0, 23)
                minute = m.coerceIn(0, 59)
            } else {
                cal.add(Calendar.HOUR_OF_DAY, 1)
                hour = cal.get(Calendar.HOUR_OF_DAY)
                minute = 0
            }
            val action = PendingDeviceAction.SetAlarm(hour, minute, "My Wife Alarm")
            return LocalCommandResult.NeedsConfirmation(
                action = action,
                previewMessage = "Main ${String.format(Locale.getDefault(), "%02d:%02d", hour, minute)} ka alarm set karne ke liye Clock app khol doon?"
            )
        }

        // Reminder parsing
        if (lower.contains("reminder") || lower.contains("yaad dilana") || lower.contains("रिमाइंडर")) {
            val action = PendingDeviceAction.CreateReminder(
                title = text.take(50),
                note = "Created via My Wife",
                delayMinutes = 60
            )
            return LocalCommandResult.NeedsConfirmation(
                action = action,
                previewMessage = "Kya main Calendar me ek reminder create karne ka form khol doon?"
            )
        }

        // Direct open app requests
        if (lower.startsWith("open ") || lower.endsWith("kholo") || lower.endsWith("खोलो")) {
            val matched = getInstalledSupportedApps().firstOrNull { app ->
                lower.contains(app.id) || lower.contains(app.label.lowercase())
            }
            if (matched != null) {
                val ok = launchApp(matched)
                return if (ok) {
                    LocalCommandResult.ActionExecuted("${matched.label} khol diya hai!")
                } else {
                    LocalCommandResult.InstantReply("${matched.label} is phone par open nahi ho saka.")
                }
            }
        }

        return null
    }

    private fun startIntentSafely(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
