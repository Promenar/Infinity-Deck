package com.promenar.infinity.ui.chat

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.promenar.infinity.R
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.media.MediaPlaybackCoordinator
import java.io.File
import kotlinx.coroutines.CoroutineScope

private class AndroidExoReadAloudEngine(
    private val playerFactory: () -> ExoPlayer,
) : ReadAloudAudioEngine {
    private var player: ExoPlayer? = null
    private var listener: Player.Listener? = null
    private var onStartedCb: () -> Unit = {}
    private var onEndedCb: () -> Unit = {}
    private var onErrorCb: (String) -> Unit = {}

    private fun ensurePlayer(): ExoPlayer = player ?: playerFactory().also { created ->
        created.setAudioAttributes(AudioAttributes.DEFAULT, true)
        created.setHandleAudioBecomingNoisy(true)
        val attached = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    onStartedCb()
                } else {
                    val p = player
                    if (p == null || p.playbackState == Player.STATE_ENDED || p.playbackState == Player.STATE_IDLE || !p.playWhenReady) {
                        onEndedCb()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onEndedCb()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: error.errorCodeName
                onErrorCb(detail)
            }
        }
        created.addListener(attached)
        listener = attached
        player = created
    }

    override fun play(
        file: File,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (String) -> Unit,
    ) {
        onStartedCb = onStarted
        onEndedCb = onEnded
        onErrorCb = onError
        val current = ensurePlayer()
        current.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        current.prepare()
        current.playWhenReady = true
    }

    override fun stop() {
        player?.let { current ->
            runCatching { current.stop() }
            runCatching { current.clearMediaItems() }
        }
    }

    override fun release() {
        stop()
        player?.let { current ->
            listener?.let { current.removeListener(it) }
            current.release()
        }
        listener = null
        player = null
    }
}

/** Android 兼容构造：保留旧签名与自定义 [playerFactory] 供既有单测无感运行。 */
internal fun ChatReadAloudController(
    context: Context,
    scope: CoroutineScope,
    providerManager: ProviderManager,
    cloudModels: CloudMediaModelSource,
    backend: () -> GeminiMediaGenerationBackend,
    noticeController: () -> InfinityNoticeController?,
    onOpenDefaultModels: () -> Unit,
    coordinator: MediaPlaybackCoordinator = MediaPlaybackCoordinator.Shared,
    playerFactory: () -> ExoPlayer = { ExoPlayer.Builder(context.applicationContext).build() },
): ChatReadAloudController = ChatReadAloudController(
    cacheDir = File(context.cacheDir, "chat_read_aloud"),
    scope = scope,
    providerManager = providerManager,
    cloudModels = cloudModels,
    backend = backend,
    noticeController = noticeController,
    onOpenDefaultModels = onOpenDefaultModels,
    strings = ReadAloudStrings(
        emptyBody = { context.getString(R.string.chat_read_aloud_empty_body) },
        noModel = { context.getString(R.string.chat_read_aloud_no_model) },
        goSettings = { context.getString(R.string.chat_read_aloud_go_settings) },
        failed = { detail -> context.getString(R.string.chat_read_aloud_failed, detail) },
        playbackFailed = { detail -> context.getString(R.string.chat_read_aloud_playback_failed, detail) },
    ),
    engineFactory = { AndroidExoReadAloudEngine(playerFactory) },
    coordinator = coordinator,
)

@Composable
internal actual fun rememberPlatformReadAloudHost(): PlatformReadAloudHost {
    val appContext = LocalContext.current.applicationContext
    return remember(appContext) {
        PlatformReadAloudHost(
            cacheDir = File(appContext.cacheDir, "chat_read_aloud"),
            engineFactory = { AndroidExoReadAloudEngine { ExoPlayer.Builder(appContext).build() } },
        )
    }
}
