package dev.aicon.studio.ui.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.aicon.studio.R
import kotlinx.coroutines.delay

/**
 * One screen that shows the buddy in every state and every waiting stage, in
 * both tints and in calm motion. It exists so the states can be judged
 * together instead of one at a time on a phone, and so nothing about the
 * buddy is a hidden decision.
 *
 * The demo tick only drives the preview: in the app the same counter comes
 * from real tokens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuddyGalleryScreen(onBack: () -> Unit) {
    var calm by remember { mutableStateOf(false) }
    var demo by remember { mutableIntStateOf(0) }

    // Preview harness only: a steady beat so the writing state visibly moves.
    LaunchedEffect(Unit) {
        while (true) {
            delay(420)
            demo++
        }
    }

    val tint: Color = Studio.Accent
    val appStates = listOf(
        BuddyState.Idle,
        BuddyState.Listening,
        BuddyState.Thinking,
        BuddyState.Writing,
        BuddyState.Done,
        BuddyState.Error,
        BuddyState.Offline,
    )
    val feelings = listOf(
        BuddyState.Happy,
        BuddyState.Curious,
        BuddyState.Surprised,
        BuddyState.Wink,
        BuddyState.Love,
        BuddyState.Sleepy,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.buddy_preview_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Studio.Edge),
        ) {
            Spacer(Modifier.height(8.dp))

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.buddy_preview_calm),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = calm,
                    onCheckedChange = { calm = it },
                    // Ember, not the accent: the accent is for the one action on
                    // a screen, and a second purple would make the sheet read
                    // as two competing brands.
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = dev.aicon.studio.ui.theme.Ember,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.buddy_preview_states))

            // Two per row keeps every label on one line at 360dp.
            StateGrid(appStates, calm, demo)

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.buddy_preview_feelings))
            StateGrid(feelings, calm, demo)

            Spacer(Modifier.height(20.dp))
            SectionTitle("All ${BuddyFaces.all.size} faces")
            FaceGrid()

            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.buddy_preview_waits))

            val waits = listOf(
                WaitSnapshot(WaitStage.LoadingModel),
                WaitSnapshot(WaitStage.ReadingPrompt, prefillPerSec = 42.0),
                WaitSnapshot(WaitStage.WritingReply, tokens = 128, tokPerSec = 7.4),
                WaitSnapshot(WaitStage.Done, tokens = 214, tokPerSec = 7.1),
                WaitSnapshot(WaitStage.Stopped, tokens = 64),
                WaitSnapshot(WaitStage.Failed, detail = "Not enough free memory"),
            )
            waits.forEach { snapshot ->
                WaitStrip(
                    snapshot = snapshot,
                    tint = tint,
                    modifier = Modifier.padding(vertical = 8.dp),
                    onStop = if (snapshot.stage == WaitStage.WritingReply) ({}) else null,
                )
            }

            // The one case where a real percentage exists: a measured download.
            Spacer(Modifier.height(4.dp))
            WaitStrip(
                snapshot = WaitSnapshot(
                    stage = WaitStage.Downloading,
                    progress = 0.42f,
                    detail = "2.1 of 5.0 GB",
                ),
                tint = tint,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.buddy_preview_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** Every cut face, named, so the whole set can be judged at once. */
@Composable
private fun FaceGrid() {
    BuddyFaces.all.chunked(3).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            row.forEach { (name, drawable) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(studioRaised(), RoundedCornerShape(Studio.CornerTight))
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(drawable),
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun StateGrid(states: List<BuddyState>, calm: Boolean, pulse: Int) {
    states.chunked(2).forEach { pair ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            pair.forEach { state ->
                StateTile(state = state, calm = calm, pulse = pulse, modifier = Modifier.weight(1f))
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun StateTile(
    state: BuddyState,
    calm: Boolean,
    pulse: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(studioRaised(), RoundedCornerShape(Studio.CornerCard))
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BuddyAvatar(
            state = state,
            diameter = 56.dp,
            pulse = pulse,
            calm = calm,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = state.label(),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}
