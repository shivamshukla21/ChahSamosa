package com.chahsamosa.ui.vendor

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

enum class SoundboxLanguage(
    val langCode: String,
    val regionCode: String,
    val shortLabel: String,
) {
    HINDI("hi", "IN", "हिन्दी (Hindi)"),
    ENGLISH_IN("en", "IN", "English (IN)"),
}

@Stable
class VendorSoundboxController(
    private val tts: TextToSpeech,
    val isReady: () -> Boolean,
) {
    private fun selectBestVoice(locale: Locale) {
        val available = runCatching { tts.voices }.getOrNull().orEmpty()
        if (available.isEmpty()) return
        val matching = available.filter { v ->
            v.locale.language.equals(locale.language, ignoreCase = true) &&
                (locale.country.isBlank() || v.locale.country.equals(locale.country, ignoreCase = true)) &&
                !v.name.contains("espeak", ignoreCase = true)
        }.ifEmpty {
            available.filter { v ->
                v.locale.language.equals(locale.language, ignoreCase = true) &&
                    !v.name.contains("espeak", ignoreCase = true)
            }
        }
        val best = matching.maxWithOrNull(
            compareBy<android.speech.tts.Voice>(
                { !it.isNetworkConnectionRequired },
                {
                    val n = it.name.lowercase()
                    when {
                        n.contains("wavenet") || n.contains("neural") -> 3
                        n.contains("local") || n.contains("x-sfb") || n.contains("hi-in-x") -> 2
                        else -> 1
                    }
                },
                { it.quality },
            ),
        )
        if (best != null) {
            runCatching { tts.voice = best }
        }
    }

    fun announceOrderPayment(
        amountPaise: Int,
        tokenCode: String,
        language: SoundboxLanguage,
    ) {
        if (!isReady()) return
        val spokenToken = tokenCode.trim().uppercase().toCharArray().joinToString(" ")
        val rupees = (amountPaise.coerceAtLeast(0)) / 100
        val paise = (amountPaise.coerceAtLeast(0)) % 100

        runCatching {
            val targetLocale = Locale.Builder()
                .setLanguage(language.langCode)
                .setRegion(language.regionCode)
                .build()
            val langResult = tts.setLanguage(targetLocale)
            val targetAvailable = langResult != TextToSpeech.LANG_MISSING_DATA &&
                langResult != TextToSpeech.LANG_NOT_SUPPORTED

            val textToSpeak = when {
                language == SoundboxLanguage.HINDI && targetAvailable -> {
                    selectBestVoice(targetLocale)
                    tts.setPitch(1.02f)
                    tts.setSpeechRate(0.96f)
                    val amountText = when {
                        amountPaise <= 0 -> "नया प्रीपेड ऑर्डर आया है"
                        paise == 0 -> "$rupees रुपये का नया ऑर्डर प्राप्त हुआ"
                        else -> "$rupees रुपये $paise पैसे का नया ऑर्डर प्राप्त हुआ"
                    }
                    "चाह समोसा पर $amountText। ऑर्डर नंबर, $spokenToken।"
                }
                else -> {
                    val resolvedLocale = if (!targetAvailable) {
                        val enIn = Locale.Builder().setLanguage("en").setRegion("IN").build()
                        val enRes = tts.setLanguage(enIn)
                        if (enRes == TextToSpeech.LANG_MISSING_DATA || enRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts.setLanguage(Locale.US)
                            Locale.US
                        } else {
                            enIn
                        }
                    } else {
                        targetLocale
                    }
                    selectBestVoice(resolvedLocale)
                    tts.setPitch(1.0f)
                    tts.setSpeechRate(0.95f)
                    val amountText = when {
                        amountPaise <= 0 -> "New prepaid order received"
                        paise == 0 -> "New order of $rupees rupees"
                        else -> "New order of $rupees rupees and $paise paise"
                    }
                    "$amountText on ChahSamosa. Order number, $spokenToken."
                }
            }
            tts.speak(textToSpeak, TextToSpeech.QUEUE_ADD, null, "chah_soundbox_${System.currentTimeMillis()}")
        }
    }
}

@Composable
fun rememberVendorSoundboxController(): VendorSoundboxController {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var engineRef: TextToSpeech? = null
        engineRef = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hindiLocale = Locale.Builder().setLanguage("hi").setRegion("IN").build()
                val res = engineRef?.setLanguage(hindiLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val enIn = Locale.Builder().setLanguage("en").setRegion("IN").build()
                    val enRes = engineRef?.setLanguage(enIn)
                    if (enRes == TextToSpeech.LANG_MISSING_DATA || enRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engineRef?.setLanguage(Locale.US)
                    }
                }
                engineRef?.setSpeechRate(0.92f)
                ready = true
            }
        }
        engineRef
    }

    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    return remember(tts) { VendorSoundboxController(tts = tts, isReady = { ready }) }
}

@Composable
fun VendorVoiceSoundboxCard(
    enabled: Boolean,
    language: SoundboxLanguage,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectLanguage: (SoundboxLanguage) -> Unit,
    onTestSoundbox: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vendor_voice_soundbox_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (enabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column {
                        Text(
                            text = "Free Voice Soundbox (₹0/month)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (enabled) {
                                "Announces gross ₹ order total & Order Number aloud automatically"
                            } else {
                                "Soundbox muted — toggle on for hands-free spoken alerts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("vendor_soundbox_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SoundboxLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.shortLabel, maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("soundbox_lang_${lang.name.lowercase()}"),
                    )
                }
            }

            OutlinedButton(
                onClick = onTestSoundbox,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("vendor_test_soundbox_button"),
            ) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Voice Soundbox", maxLines = 1, softWrap = false)
            }
        }
    }
}

