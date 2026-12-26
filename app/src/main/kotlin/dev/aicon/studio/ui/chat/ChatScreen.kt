package dev.aicon.studio.ui.chat
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemBars

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.luminance
import dev.aicon.studio.ui.theme.NightControl
import dev.aicon.studio.ui.theme.NightGlass
import dev.aicon.studio.ui.theme.NightHairline
import dev.aicon.studio.ui.theme.NightSurfaceHigh
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import dev.aicon.studio.ui.studio.BuddyAvatar
import dev.aicon.studio.ui.studio.BuddyState
import dev.aicon.studio.ui.studio.WaitStage
import dev.aicon.studio.ui.studio.WaitStrip
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import dev.aicon.studio.ui.theme.BrandIris
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.aicon.studio.R
import dev.aicon.studio.savings.Savings
import java.io.File
import java.io.FileOutputStream

private const val MAX_ATTACH_CHARS = 8000

/**
 * The chat screen. Original AiCoN AI Studio design: iris brand accents,
 * rounded bubbles, sessions in the drawer, model management on the Models
 * screen. With a vision model loaded, one photo can ride along per message.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    vm: ChatViewModel = viewModel(),
    onOpenDrawer: () -> Unit = {},
    onOpenModels: () -> Unit = {},
) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val modelPath by vm.modelPath.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val pendingAttachment by vm.pendingAttachment.collectAsStateWithLifecycle()
    val pendingImage by vm.pendingImage.collectAsStateWithLifecycle()
    val visionReady by vm.visionReady.collectAsStateWithLifecycle()
    val exportRequest by vm.exportRequest.collectAsStateWithLifecycle()
    val agentMode by vm.agentMode.collectAsStateWithLifecycle()
    val approval by vm.approval.collectAsStateWithLifecycle()
    val liveSpeed by vm.liveSpeed.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val wait by vm.wait.collectAsStateWithLifecycle()
    val pendingNote by vm.pendingNote.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    val context = LocalContext.current

    // Explicit file pick only: the SAF picker is the consent step.
    val attachPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val name = queryDisplayName(context.contentResolver, uri) ?: "file"
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    val buf = CharArray(MAX_ATTACH_CHARS)
                    var off = 0
                    while (off < buf.size) {
                        val n = reader.read(buf, off, buf.size - off)
                        if (n < 0) break
                        off += n
                    }
                    String(buf, 0, off)
                }
                if (!text.isNullOrEmpty()) vm.setAttachment(name, text)
            }
        }
    }

    // Photo pick: same explicit-pick rule. The image is copied into app
    // storage so the engine reads a real file path.
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "chat-images").apply { mkdirs() }
                val dest = File(dir, "photo-${System.currentTimeMillis()}")
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open the picked photo" }
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                vm.setPendingImage(dest.absolutePath)
            }
        }
    }

    // Video pick: same explicit-pick rule. The video is read in place and
    // reduced to a few small frames; it is never copied or uploaded.
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.attachVideo(uri)
    }

    // Export goes through the system picker, so the user chooses where.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val req = vm.exportRequest.value
        if (uri != null && req != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(req.text.toByteArray()) }
            }
        }
        vm.clearExport()
    }

    LaunchedEffect(exportRequest) {
        exportRequest?.let { exportLauncher.launch(it.suggestedName) }
    }
    LaunchedEffect(error) {
        error?.let {
            snackbar.showSnackbar(it)
            vm.clearError()
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val night = MaterialTheme.colorScheme.background.luminance() < 0.35f
    Scaffold(
        // The window no longer resizes for the keyboard (adjustNothing in the
        // manifest), so the IME inset is applied exactly once, here, on the
        // root column below. A Scaffold that also subtracted the bars was the
        // second half of the double shrink that pushed the composer up.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                    .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Default.Menu, contentDescription = "Menu")
                }
                // The buddy stands in the chat, always, and reports what the
                // engine is actually doing.
                BuddyAvatar(
                    state = when {
                        modelPath == null -> BuddyState.Offline
                        busy -> BuddyState.Writing
                        else -> BuddyState.Idle
                    },
                    diameter = 34.dp,
                    pulse = wait?.tokens ?: 0,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "AiCoN Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (modelPath == null) "No model loaded" else "On this phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { vm.setAgentMode(!agentMode) }) {
                    Text(
                        "Agent",
                        color = if (agentMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .consumeWindowInsets(WindowInsets.ime),
        ) {
            if (modelPath == null) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("No model loaded", modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenModels) { Text("Open Models") }
                    }
                }
            }
            ImpactStrip(context)
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_aicon_mark),
                        contentDescription = null,
                        modifier = Modifier.height(56.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Ask anything.", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Runs fully on this phone. No account, no cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    Bubble(
                        msg,
                        onSave = if (!msg.fromUser && !msg.streaming && msg.text.isNotBlank()) {
                            { vm.requestExport(msg.id) }
                        } else {
                            null
                        },
                    )
                }
            }
            liveSpeed?.let { speed ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        speed,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            approval?.let { pending ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Agent wants to ${pending.detail}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { vm.decideApproval(false) }) { Text("Deny") }
                        TextButton(onClick = { vm.decideApproval(true) }) { Text("Approve") }
                    }
                }
            }
            pendingAttachment?.let { attachment ->
                AssistChip(
                    onClick = { vm.clearAttachment() },
                    label = { Text("Attached: ${attachment.name}") },
                    trailingIcon = {
                        Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            // The buddy waits here while the engine works. Done, failed and
            // stopped hand the space back after a moment.
            wait?.let { snapshot ->
                WaitStrip(
                    snapshot = snapshot,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            LaunchedEffect(wait?.stage) {
                when (wait?.stage) {
                    WaitStage.Done, WaitStage.Stopped, WaitStage.Failed -> {
                        delay(4000)
                        vm.clearWait()
                    }
                    else -> Unit
                }
            }
            status?.let { text ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text, style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            pendingImage?.let {
                AssistChip(
                    onClick = { vm.clearPendingImage() },
                    label = { Text(pendingNote ?: "Photo attached") },
                    trailingIcon = {
                        Icon(Icons.Default.Close, contentDescription = "Remove photo")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            // The composer is a paper pill that floats over the page, so the
            // chat reads as writing on paper rather than as a form.
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(26.dp),
                color = if (night) NightSurfaceHigh else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (night) NightHairline else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                ),
                shadowElevation = if (night) 2.dp else 10.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = { attachPicker.launch(arrayOf("text/*")) }) {
                        Icon(Icons.Default.Add, contentDescription = "Attach a file")
                    }
                    if (visionReady) {
                        TextButton(onClick = { imagePicker.launch("image/*") }) {
                            Text("Photo")
                        }
                        TextButton(onClick = { videoPicker.launch("video/*") }) {
                            Text("Video")
                        }
                    }
                    TextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Ask anything") },
                        maxLines = 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    Button(
                        onClick = {
                            vm.send(draft)
                            draft = ""
                        },
                        enabled = draft.isNotBlank() && !busy,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text("Send")
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(msg: ChatMessage, onSave: (() -> Unit)?) {
    val night = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 7.dp,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start,
        ) {
            if (msg.fromUser) {
                Spacer(modifier = Modifier.weight(0.12f))
            }
            Surface(
                modifier = Modifier.weight(0.88f, fill = false),
                color = if (msg.fromUser) {
                    if (night) NightGlass else MaterialTheme.colorScheme.secondaryContainer
                } else {
                    Color.Transparent
                },
                contentColor = if (msg.fromUser) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurface,
                shape = if (msg.fromUser) shape else RectangleShape,
                border = if (msg.fromUser) {
                    BorderStroke(
                        1.dp,
                        if (night) NightHairline else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    )
                } else null,
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (msg.fromUser) 15.dp else 0.dp,
                        vertical = if (msg.fromUser) 11.dp else 0.dp,
                    ),
                ) {
                    msg.imagePath?.let { path ->
                        val bitmap = remember(path) {
                            BitmapFactory.decodeFile(path)?.asImageBitmap()
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Attached photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .heightIn(max = 180.dp)
                                    .fillMaxWidth(0.7f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .padding(bottom = 6.dp),
                            )
                        }
                    }
                    msg.attachmentName?.let {
                        Text(
                            text = "Attached: $it",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        text = if (msg.streaming && msg.text.isEmpty()) "…" else msg.text,
                    )
                }
            }
            if (!msg.fromUser) {
                Spacer(modifier = Modifier.weight(0.12f))
            }
        }
        if (msg.speedText != null || onSave != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                msg.speedText?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                } ?: Spacer(modifier = Modifier.weight(1f))
                if (onSave != null) {
                    TextButton(onClick = onSave) { Text("Save to file") }
                }
            }
        }
    }
}

@Composable
private fun ImpactStrip(context: android.content.Context) {
    Savings.version // recompose on new tokens
    if (!Savings.enabled || Savings.totalTokens <= 0) return
    var showDetails by remember { mutableStateOf(false) }
    val streak = Savings.streak(context)
    val level = Savings.level()
    val (whLo, whHi) = Savings.savedWh()
    val (mlLo, mlHi) = Savings.savedMl()
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDetails = true },
    ) {
        Text(
            buildString {
                if (streak > 0) append("${streak}-day streak  ·  ")
                append("Level ${level.number} ${level.name}  ·  ")
                append(
                    "Est. saved vs cloud: %.2f-%.1f Wh, %.0f-%.0f mL water".format(
                        whLo, whHi, mlLo, mlHi,
                    ),
                )
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
    var confirmReset by remember { mutableStateOf(false) }
    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            confirmButton = {
                TextButton(onClick = {
                    val text = "On-device AI on my phone with AiCoN AI Studio: " +
                        (if (streak > 0) "$streak-day streak, " else "") +
                        "level ${level.name}. Estimated savings vs cloud AI: " +
                        "%.2f-%.1f Wh and %.0f-%.0f mL water.".format(whLo, whHi, mlLo, mlHi)
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(
                        android.content.Intent.createChooser(intent, "Share your impact"),
                    )
                    showDetails = false
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        if (confirmReset) {
                            Savings.reset(context)
                            showDetails = false
                        } else {
                            confirmReset = true
                        }
                    }) { Text(if (confirmReset) "Tap again to reset" else "Reset") }
                    TextButton(onClick = { showDetails = false }) { Text("Close") }
                }
            },
            title = { Text("Your impact") },
            text = {
                Text(
                    "${Savings.totalTokens} tokens generated on this phone. " +
                        (if (streak > 0) "$streak-day streak. " else "") +
                        "Level ${level.number} ${level.name}" +
                        (level.nextAt?.let { " (next at $it tokens)" } ?: "") + ".\n\n" +
                        "Estimated savings vs running the same tokens on a cloud model: " +
                        "%.2f-%.1f Wh of electricity and %.0f-%.0f mL of water.\n\n".format(
                            whLo, whHi, mlLo, mlHi,
                        ) +
                        "How we estimate: a 2025 Google measurement puts a median Gemini " +
                        "Apps text prompt at about 0.24 Wh and 0.26 mL of water; Li et al. " +
                        "(Making AI Less Thirsty, 2023) estimate several Wh and 7-48 mL per " +
                        "medium GPT-3-class request, varying with datacenter location and " +
                        "efficiency (published PUE 1.09-1.17, water use 0.27-0.94 L/kWh). " +
                        "Scaled to tokens we count 0.8-33 Wh and 0.9-100 mL per 1,000 " +
                        "tokens and show the whole range. These are rough estimates, not " +
                        "measurements. Counting happens fully on your phone and can be " +
                        "turned off in Settings.",
                )
            },
        )
    }
}

private fun queryDisplayName(resolver: android.content.ContentResolver, uri: android.net.Uri): String? =
    runCatching {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
