/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

// Adapted for Velora on 2026-12-04 for Media3 metadata and the independent device library.
package dev.velora

import androidx.compose.animation.*
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController

@Composable
private fun RowScope.MiniPlayerInfo(
    mediaMetadata: MediaMetadata,
) {
    Column(
        modifier =
            Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedContent(
            targetState = mediaMetadata.title,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "title",
        ) { title ->
            Text(
                text = title?.toString().orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
        }

        AnimatedContent(
            targetState = mediaMetadata.artist,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "artist",
        ) { artists ->
            Text(
                text = artists?.toString().orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
        }
    }
}

@Composable
internal fun MiniPlayer(player: MediaController, metadata: MediaMetadata, playing: Boolean, ended: Boolean, canSkip: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MiniPlayerInfo(metadata)
        IconButton(onClick = { player.seekToPrevious() }) {
            Icon(painterResource(R.drawable.skip_previous), "Previous")
        }
        FilledIconButton(onClick = {
            if (playing) player.pause() else {
                if (ended) player.seekTo(0, 0)
                player.prepare()
                player.play()
            }
        }) {
            val icon = when {
                ended -> R.drawable.replay
                playing -> R.drawable.pause
                else -> R.drawable.play
            }
            Icon(painterResource(icon), if (playing) "Pause" else "Play")
        }
        IconButton(enabled = canSkip, onClick = { player.seekToNextMediaItem() }) {
            Icon(painterResource(R.drawable.skip_next), "Next")
        }
    }
}
