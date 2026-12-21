package dev.aicon.studio.ui.settings

import androidx.compose.ui.res.stringResource
import dev.aicon.studio.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import dev.aicon.studio.ui.theme.Palettes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.aicon.studio.savings.Savings
import dev.aicon.studio.settings.AppSettings

/** Appearance and about. Changes apply immediately and persist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                AppSettings.ThemeMode.entries.forEach { mode ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = AppSettings.themeMode == mode,
                            onClick = { AppSettings.setThemeMode(context, mode) },
                        )
                        Text(
                            when (mode) {
                                AppSettings.ThemeMode.SYSTEM -> "Follow system"
                                AppSettings.ThemeMode.LIGHT -> "Light"
                                AppSettings.ThemeMode.DARK -> "Dark"
                            },
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Accent", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppSettings.accentChoices.forEach { argb ->
                        val selected = AppSettings.accentArgb == argb
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape,
                                )
                                .clickable { AppSettings.setAccent(context, argb) },
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Colour theme", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val none = AppSettings.paletteId.isEmpty()
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (none) 2.dp else 1.dp,
                                color = if (none) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { AppSettings.setPalette(context, "") }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row {
                            AppSettings.accentChoices.take(3).forEach { argb ->
                                Box(Modifier.size(18.dp).background(Color(argb)))
                            }
                        }
                        Text("Default", style = MaterialTheme.typography.bodySmall)
                    }
                    Palettes.all.forEach { p ->
                        val sel = AppSettings.paletteId == p.id
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (sel) 2.dp else 1.dp,
                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { AppSettings.setPalette(context, p.id) }
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row {
                                p.shades.forEach { argb ->
                                    Box(Modifier.size(18.dp).background(Color(argb)))
                                }
                            }
                            Text(p.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                val pal = Palettes.byId(AppSettings.paletteId)
                if (pal != null) {
                    Text("Customize", style = MaterialTheme.typography.bodyMedium)
                    @Composable
                    fun slot(label: String, current: Long, set: (Long) -> Unit) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            pal.shades.forEach { argb ->
                                val on = current == argb
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (on) 3.dp else 1.dp,
                                            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        )
                                        .clickable { set(argb) },
                                )
                            }
                        }
                        var hex by remember(current) {
                            mutableStateOf(if (current == 0L) "" else "%06X".format(current and 0xFFFFFFL))
                        }
                        val bad = hex.isNotEmpty() && hex.length != 6
                        OutlinedTextField(
                            value = hex,
                            onValueChange = { raw ->
                                val v = raw.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                                hex = v
                                if (v.length == 6) set(0xFF000000L or v.toLong(16))
                            },
                            modifier = Modifier.width(190.dp),
                            singleLine = true,
                            label = { Text("Hex colour") },
                            prefix = { Text("#") },
                            isError = bad,
                            supportingText = { if (bad) Text("Use 6 hex digits, like 7C5CFF") },
                        )
                    }
                    slot("Accent", AppSettings.customAccent) { AppSettings.setCustomAccent(context, it) }
                    slot("Background", AppSettings.customBackground) { AppSettings.setCustomBackground(context, it) }
                    slot("Surface", AppSettings.customSurface) { AppSettings.setCustomSurface(context, it) }
                    slot("Text", AppSettings.customText) { AppSettings.setCustomText(context, it) }
                    TextButton(onClick = { AppSettings.resetPalette(context) }) {
                        Text("Reset to palette")
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Display", style = MaterialTheme.typography.titleMedium)
                Text("Layout density", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSettings.densityChoices.forEach { (value, label) ->
                        FilterChip(
                            selected = AppSettings.densityScale == value,
                            onClick = { AppSettings.setDensityScale(context, value) },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Text size", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSettings.textScaleChoices.forEach { (value, label) ->
                        FilterChip(
                            selected = AppSettings.textScale == value,
                            onClick = { AppSettings.setTextScale(context, value) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Speed", style = MaterialTheme.typography.titleMedium)
                Text("Threads", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Auto", 2 to "2", 4 to "4", 6 to "6", 8 to "8").forEach { (value, label) ->
                        FilterChip(
                            selected = AppSettings.perfThreads == value,
                            onClick = { AppSettings.setPerfThreads(context, value) },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Context size", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSettings.contextSizeChoices.forEach { size ->
                        FilterChip(
                            selected = AppSettings.perfContextSize == size,
                            onClick = { AppSettings.setPerfContextSize(context, size) },
                            label = { Text(size.toString()) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.settings_reply_cap),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSettings.maxTokenChoices.forEach { tokens ->
                        FilterChip(
                            selected = AppSettings.perfMaxTokens == tokens,
                            onClick = { AppSettings.setPerfMaxTokens(context, tokens) },
                            label = { Text(tokens.toString()) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.settings_reply_cap_note),
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Quantized KV cache (q8_0)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Faster on long chats, small quality cost",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = AppSettings.perfKvQ8,
                        onCheckedChange = { AppSettings.setPerfKvQ8(context, it) },
                    )
                }
                Text(
                    "Applies the next time a model loads.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Impact tracking", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Count on-device tokens, streaks and estimated savings",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Fully local, estimates only. Off stops counting; totals stay until reset.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = Savings.enabled,
                        onCheckedChange = { Savings.setEnabled(context, it) },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("About", style = MaterialTheme.typography.titleMedium)
                Text("AiCoN AI Studio $version", style = MaterialTheme.typography.bodyMedium)
                Text("Engine: llama.cpp v1.1.0, fully on-device", style = MaterialTheme.typography.bodySmall)
                Text("Open source under Apache-2.0", style = MaterialTheme.typography.bodySmall)
                Text("github.com/aicon-hub/aicon-ai-studio", style = MaterialTheme.typography.bodySmall)
                var showLicenses by remember { mutableStateOf(false) }
                TextButton(onClick = { showLicenses = true }) {
                    Text("Third-party licenses")
                }
                if (showLicenses) {
                    AlertDialog(
                        onDismissRequest = { showLicenses = false },
                        confirmButton = {
                            TextButton(onClick = { showLicenses = false }) { Text("Close") }
                        },
                        title = { Text("Third-party licenses") },
                        text = {
                            Text(
                                "AiCoN AI Studio is open source under the Apache License 2.0. " +
                                    "It builds on:\n\n" +
                                    "- llama.cpp (MIT): the on-device inference engine.\n" +
                                    "- Jetpack Compose and AndroidX (Apache-2.0): the app toolkit.\n" +
                                    "- Kotlin (Apache-2.0): the language and standard library.\n" +
                                    "- Inter (SIL Open Font License 1.1): the app typeface.\n\n" +
                                    "AI models you download carry their own licenses, shown on each " +
                                    "model card (for example Llama Community License, Gemma Terms of " +
                                    "Use, Qwen, Apache-2.0, MIT, and some non-commercial or " +
                                    "research-only terms). Check a model's license before using it.",
                            )
                        },
                    )
                }
            }
        }
    }
}

