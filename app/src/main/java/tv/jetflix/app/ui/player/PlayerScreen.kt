package tv.jetflix.app.ui.player

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import tv.jetflix.app.data.ticksToMs
import tv.jetflix.app.data.BaseItemDto
import tv.jetflix.app.data.JellyfinRepository
import tv.jetflix.app.data.PlaybackProgressInfo
import tv.jetflix.app.data.PlaybackStartInfo
import tv.jetflix.app.data.PlaybackStopInfo
import tv.jetflix.app.data.SessionManager
import tv.jetflix.app.data.ticksToHms
import tv.jetflix.app.ui.theme.JetflixColors
import tv.jetflix.app.ui.theme.JetflixType

private const val TICKS_PER_SECOND = 10_000_000L
private const val SEEK_STEP_TICKS = 10 * TICKS_PER_SECOND

/** Two vertical bars — the pause glyph (material-icons-core has no Pause). */
val PauseIcon: ImageVector
    get() = androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "Pause",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString("M6,19h4L10,5L6,5v14zM14,5v14h4L18,5h-4z").toNodes(),
            fill = androidx.compose.ui.graphics.SolidColor(Color.White),
        )
    }.build()

@Composable
fun PlayerScreen(
    item: BaseItemDto,
    repo: JellyfinRepository,
    onFinished: () -> Unit,
    onPlayNext: (BaseItemDto) -> Unit = {},
    /** Episode ended with autoplay off and a next episode exists: open that episode's page. */
    onOpenNext: (BaseItemDto) -> Unit = {},
    onOpenActor: (personId: String, name: String) -> Unit = { _, _ -> },
    /** False while the actor page is over the player: playback stays paused where it was, keys go to the page. */
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val session = SessionManager.session.value ?: return
    val api = remember { repo.apiFor(session.serverUrl) }

    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isPlaying by remember { mutableStateOf(true) }
    // Stop the TV screensaver while a video is playing or buffering; release it on pause, end and when leaving.
    var keepAwake by remember { mutableStateOf(true) }
    val hostView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect { hostView.keepScreenOn = keepAwake }
    androidx.compose.runtime.DisposableEffect(hostView) { onDispose { hostView.keepScreenOn = false } }
    // Cast strip while paused: people are fetched once when playback starts (one lookup chain per
    // item, only while the setting is on), so the first pause isn't waiting on the network. Pause
    // before the lookup returns simply shows the strip when the data lands.
    val pauseCastOn by tv.jetflix.app.data.AppSettings.pauseCast.collectAsState()
    val pauseInfoOn by tv.jetflix.app.data.AppSettings.pauseInfo.collectAsState()
    val pauseBwOn by tv.jetflix.app.data.AppSettings.pauseBw.collectAsState()
    val pauseBlurOn by tv.jetflix.app.data.AppSettings.pauseBlur.collectAsState()
    val pauseFx = remember(pauseBwOn, pauseBlurOn) { PauseEffects.state(pauseBwOn, pauseBlurOn, android.os.Build.VERSION.SDK_INT) }
    val isPausedNow by tv.jetflix.app.ui.components.PlaybackPause.paused.collectAsState()
    var cast by remember { mutableStateOf(emptyList<tv.jetflix.app.data.BaseItemPerson>()) }
    var castFetched by remember { mutableStateOf(false) }
    var castIndex by remember { mutableStateOf<Int?>(null) }
    // OK on a cast person opens the actor on key release, never on the press (see CastKeySession).
    val castKeys = remember { PlayerKeys.CastKeySession() }
    LaunchedEffect(item.Id, pauseCastOn) {
        castFetched = false
        cast = emptyList()
        castIndex = null
        castKeys.reset()
        if (pauseCastOn) {
            castFetched = true
            cast = tv.jetflix.app.data.loadPauseCast(api, session.userId, item, tv.jetflix.app.data.TvmazeCastResolver.resolver())
        }
    }
    // A display-only (TVMaze-enriched, no Jellyfin id) cast person whose guest panel is open.
    var guestPanel by remember { mutableStateOf<tv.jetflix.app.data.BaseItemPerson?>(null) }
    // The open guest's biography, when Wikidata's TV Maze person ID statement proves one (see GuestBio.kt).
    var guestBio by remember { mutableStateOf<String?>(null) }
    // The panel's scroll position, hoisted so the remote can scroll it (KeyCaptureBox owns the keys).
    val guestScroll = rememberScrollState()
    val guestScope = rememberCoroutineScope()
    LaunchedEffect(guestPanel) {
        guestBio = null
        guestScroll.scrollTo(0)
        val g = guestPanel ?: return@LaunchedEffect
        val tvmazeId = g.ProviderIds?.get("Tvmaze") ?: return@LaunchedEffect
        // Switching person cancels this lookup; a cancelled lookup is never cached (see GuestBio.kt).
        guestBio = tv.jetflix.app.data.GuestBioResolver.resolver().bioFor(tvmazeId)
    }
    LaunchedEffect(isPausedNow, pauseCastOn) { if (!isPausedNow || !pauseCastOn) { castIndex = null; castKeys.reset(); guestPanel = null } }
    // "Up next" line while paused: the next episode is looked up once, the first time the video is paused
    // (the same server-order lookup the end-of-episode card uses, just earlier).
    var nextEp by remember { mutableStateOf<BaseItemDto?>(null) }
    var nextFetched by remember { mutableStateOf(false) }
    LaunchedEffect(isPausedNow) {
        if (isPausedNow && pauseInfoOn && !nextFetched) {
            nextFetched = true
            val seriesId = item.SeriesId
            if (item.isEpisode && seriesId != null) {
                (lookupUpNext(api, seriesId, session.userId, item.Id) as? UpNextLookup.Found)?.let { nextEp = it.next }
            }
        }
    }
    var introSegments by remember { mutableStateOf(emptyList<tv.jetflix.app.data.MediaSegmentDto>()) }
    val skipIntroEnabled by tv.jetflix.app.data.AppSettings.skipIntro.collectAsState()
    var positionTicks by remember { mutableLongStateOf(item.UserData?.PlaybackPositionTicks ?: 0L) }
    var durationTicks by remember { mutableLongStateOf(item.RunTimeTicks ?: 0L) }
    var bufferedTicks by remember { mutableLongStateOf(0L) }
    var playSessionId by remember { mutableStateOf<String?>(null) }
    var mediaSourceId by remember { mutableStateOf<String?>(null) }

    val player = remember {
        val httpClient = SessionManager.authenticatedClientBuilder()
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(httpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            // Media audio that yields focus: when a cast session (or Assistant, or another video app)
            // takes the TV's audio, ExoPlayer pauses in place instead of playing over it, and Play
            // resumes from the same spot.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .build()
            .also { it.trackSelectionParameters = TrackPrefs(tv.jetflix.app.data.AppSettings.audioLanguage, tv.jetflix.app.data.AppSettings.subtitleLanguage).apply(it.trackSelectionParameters) }
    }

    // Home or another app backgrounds the activity without disposing this composable, and nothing
    // else pauses the player, so audio kept playing off-screen. ON_STOP is real background only:
    // the actor page, track panel and dialogs keep the activity visible, and ON_PAUSE also fires
    // for transient overlays. Pause in place and save the position; the 10s reporter keeps the
    // place fresh while backgrounded, and the existing resume path (controls + OK) picks back up.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val backgroundScope = rememberCoroutineScope()
    // The view the player renders into, tracked so backgrounding can release the video surface
    // before it dies (see below).
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    DisposableEffect(lifecycleOwner, player) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (pausesForBackground(event)) {
                // Home destroys the SurfaceView's surface behind our back. If the player stays attached,
                // the decoder can keep outputting to the dead surface after return: audio plays, video
                // frozen. Detach now (while the surface is still valid) so the renderer releases it
                // cleanly; ON_START reattaches and binds the fresh surface.
                playerViewRef?.player = null
                player.pause()
                controlsVisible = true
                lastInteraction = System.currentTimeMillis()
                backgroundScope.launch {
                    try {
                        api.reportPlaybackProgress(
                            PlaybackProgressInfo(
                                ItemId = item.Id,
                                MediaSourceId = mediaSourceId,
                                PlaySessionId = playSessionId,
                                PositionTicks = player.currentPosition.coerceAtLeast(0L) * 10_000,
                                IsPaused = true,
                            ),
                        )
                    } catch (_: Exception) { }
                }
            } else if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
                // Back from background: reattach the player so it binds the surface that was
                // recreated while we were gone (see the detach above).
                playerViewRef?.player = player
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var playbackError by remember { mutableStateOf<String?>(null) }
    // If a direct stream fails on this TV (decoder/format error), ask the server to transcode once and resume in place.
    var transcodeRetry by remember { mutableStateOf(false) }
    var retryResumeMs by remember { mutableStateOf(0L) }
    var playingDirect by remember { mutableStateOf(false) }
    // Auto quality: sustained buffering walks the shared ladder down, re-negotiating at a lower cap
    // and resuming in place. A manual Quality pins the cap (read once per playback; a change applies to
    // the next playback). streamBaseTicks converts the player's relative timeline to the file's:
    // a transcode starts its stream at StartTimeTicks, so positions after the offset need the base.
    var qualityCap by remember(item.Id) { mutableStateOf(tv.jetflix.app.data.AppSettings.quality.value.capBps) }
    val qualityIsAuto = remember(item.Id) { tv.jetflix.app.data.AppSettings.quality.value.capBps == null }
    val autoQuality = remember(item.Id) { tv.jetflix.app.data.AutoQuality() }
    var qualityResumeMs by remember(item.Id) { mutableLongStateOf(-1L) }
    var streamBaseTicks by remember(item.Id) { mutableLongStateOf(0L) }
    var serverVersion by remember { mutableStateOf<String?>(null) }
    var trackToast by remember { mutableStateOf<String?>(null) }
    var panelOpen by remember { mutableStateOf(false) }
    var panelOptions by remember { mutableStateOf(emptyList<TrackCycler.Option>()) }
    var panelIndex by remember { mutableStateOf(0) }
    var ended by remember { mutableStateOf(false) }
    var upNext by remember { mutableStateOf<BaseItemDto?>(null) }
    // Milliseconds left on the up-next countdown; the card's seconds and drain bar both read this one clock.
    var countdownMs by remember { mutableStateOf(UP_NEXT_COUNTDOWN_MS) }

    // Early next-up card: from the 96% watched mark the next episode is offered while this one
    // plays out - OK jumps straight to it, Back dismisses the card for this episode. One lookup
    // per episode; the natural-end behavior (autoplay countdown, or the next episode's page when
    // autoplay is off) is untouched.
    var earlyNext by remember { mutableStateOf<BaseItemDto?>(null) }
    var earlyFetched by remember { mutableStateOf(false) }
    var earlyDismissed by remember { mutableStateOf(false) }
    val pastNinety = durationTicks > 0 && positionTicks >= durationTicks * 96 / 100
    LaunchedEffect(pastNinety) {
        if (!pastNinety || earlyFetched) return@LaunchedEffect
        val seriesId = item.SeriesId
        if (!item.isEpisode || seriesId == null) return@LaunchedEffect
        earlyFetched = true
        (lookupUpNext(api, seriesId, session.userId, item.Id) as? UpNextLookup.Found)?.let { earlyNext = it.next }
    }
    val earlyCardNext = if (pastNinety && !earlyDismissed && upNext == null && !ended) earlyNext else null

    // When playback ends: for episodes with autoplay on, look up the next episode in server order.
    // While an actor page covers the player (not interactive), the finish waits: the actor page stays until
    // the user leaves it with Back, and the ended player finishes then.
    LaunchedEffect(ended, interactive) {
        if (!shouldAutoFinish(ended, interactive)) return@LaunchedEffect
        val seriesId = item.SeriesId
        if (!item.isEpisode || seriesId == null) {
            // A movie that reaches its natural end is watched: the stop report and the played mark land
            // before the page behind reloads, so it shows Play and the red check, never Resume.
            reportFinishThenNavigate(api, item, session.userId, mediaSourceId, playSessionId, player.currentPosition.coerceAtLeast(0L) * 10_000) { onFinished() }
            return@LaunchedEffect
        }
        // Autoplay off: when an episode ends and there is a next one, open the next episode's
        // page instead of dropping back to where playback started. Navigation only - nothing plays.
        // Back-cancel of the countdown below is untouched: canceling stays canceling.
        if (!tv.jetflix.app.data.AppSettings.autoplayNext.value) {
            when (val outcome = lookupUpNext(api, seriesId, session.userId, item.Id)) {
                is UpNextLookup.Found -> reportStopThenOpenNext(api, item, session.userId, mediaSourceId, playSessionId, player.currentPosition.coerceAtLeast(0L) * 10_000) { onOpenNext(outcome.next) }
                else -> reportFinishThenNavigate(api, item, session.userId, mediaSourceId, playSessionId, player.currentPosition.coerceAtLeast(0L) * 10_000) { onFinished() }
            }
            return@LaunchedEffect
        }
        when (val outcome = lookupUpNext(api, seriesId, session.userId, item.Id)) {
            // The server answered and there is no next episode: leave the player as before.
            UpNextLookup.None -> { reportFinishThenNavigate(api, item, session.userId, mediaSourceId, playSessionId, player.currentPosition.coerceAtLeast(0L) * 10_000) { onFinished() }; return@LaunchedEffect }
            // The lookup itself failed: say so instead of ending playback silently (Todd row 86). Back returns.
            // The watched mark still goes out, so Back leaves a checked episode, not a resumable one.
            UpNextLookup.Failed -> { apiMarkPlayed(api, item, session.userId); playbackError = "Couldn't load the next episode."; return@LaunchedEffect }
            is UpNextLookup.Found -> {
                // The 5s countdown gives this fire-and-forget watched mark time to land before the next
                // episode's player replaces this one.
                apiMarkPlayed(api, item, session.userId)
                upNext = outcome.next
                val startedAt = System.nanoTime()
                countdownMs = UP_NEXT_COUNTDOWN_MS
                // Back during the countdown cancels the card (upNext goes null) and stops the auto-play.
                while (countdownMs > 0L && upNext != null) {
                    delay(16)
                    countdownMs = (UP_NEXT_COUNTDOWN_MS - (System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L)
                }
                if (upNext != null) onPlayNext(outcome.next)
            }
        }
    }

    LaunchedEffect(item.Id, transcodeRetry, qualityCap) {
        val startTicks = when {
            transcodeRetry -> retryResumeMs * 10_000
            qualityResumeMs >= 0L -> qualityResumeMs * 10_000
            else -> item.UserData?.PlaybackPositionTicks ?: 0L
        }
        serverVersion = tv.jetflix.app.data.ServerInfo.version(api)
        var chosenBitrate: Int? = null
        val choice = try {
            val caps = tv.jetflix.app.data.CodecSupport.detect()
            val audioLang = tv.jetflix.app.data.AppSettings.audioLanguage
            val subsOff = tv.jetflix.app.data.AppSettings.subtitleLanguage == null
            var resp = api.getPlaybackInfo(
                item.Id,
                session.userId,
                tv.jetflix.app.data.PlaybackNegotiator.playbackInfoBody(session.userId, startTicks, caps, forceTranscode = transcodeRetry, subtitlesOff = subsOff, maxBitrate = qualityCap ?: tv.jetflix.app.data.PlaybackNegotiator.MAX_STREAMING_BITRATE),
            )
            // A server transcode carries one audio stream: if it picked another language, ask again for the saved one.
            tv.jetflix.app.data.PlaybackNegotiator.audioRetry(resp.body(), audioLang)?.let { (sourceId, index) ->
                try {
                    val again = api.getPlaybackInfo(
                        item.Id,
                        session.userId,
                        tv.jetflix.app.data.PlaybackNegotiator.playbackInfoBody(session.userId, startTicks, caps, forceTranscode = transcodeRetry, audioStreamIndex = index, mediaSourceId = sourceId, subtitlesOff = subsOff, maxBitrate = qualityCap ?: tv.jetflix.app.data.PlaybackNegotiator.MAX_STREAMING_BITRATE),
                    )
                    if (again.isSuccessful) resp = again
                } catch (_: Exception) { }
            }
            if (!resp.isSuccessful) {
                tv.jetflix.app.data.PlaybackChoice.Unplayable("The server refused playback (HTTP ${resp.code()}).")
            } else {
                playSessionId = resp.body()?.PlaySessionId
                chosenBitrate = resp.body()?.MediaSources?.firstOrNull {
                    it.SupportsDirectPlay == true || it.SupportsDirectStream == true || it.SupportsTranscoding == true
                }?.Bitrate
                tv.jetflix.app.data.PlaybackNegotiator.choose(resp.body(), session.serverUrl, item.Id)
            }
        } catch (e: Exception) {
            tv.jetflix.app.data.PlaybackChoice.Unplayable("Couldn't reach the server to start playback.")
        }
        // Fresh playback (not a transcode retry or a quality step): reset the ladder below the file's own bitrate.
        if (qualityResumeMs < 0L && !transcodeRetry) autoQuality.start(chosenBitrate)
        when (choice) {
            is tv.jetflix.app.data.PlaybackChoice.Direct -> {
                playingDirect = true
                streamBaseTicks = 0L
                mediaSourceId = choice.mediaSourceId
                player.setMediaItem(mediaItemFor(choice.url, choice.subtitles), startTicks.ticksToMs())
            }
            is tv.jetflix.app.data.PlaybackChoice.Hls -> {
                playingDirect = false
                mediaSourceId = choice.mediaSourceId
                // Jellyfin 12+ transcode URLs drop StartTimeTicks and serve the whole file's playlist,
                // so the player seeks to the resume point itself and positions are already absolute.
                // Older servers start the stream at the offset (timeline zero = resume point). On servers
                // with adaptive HLS the URL gains lower-bitrate variants, so later dips need no restart.
                val serverSeeks = tv.jetflix.app.data.PlaybackNegotiator.serverSideStart(choice.url)
                streamBaseTicks = if (serverSeeks) startTicks else 0L
                player.setMediaItem(mediaItemFor(tv.jetflix.app.data.PlaybackNegotiator.withAdaptiveBitrate(choice.url, serverVersion), choice.subtitles), if (serverSeeks) 0L else startTicks.ticksToMs())
            }
            is tv.jetflix.app.data.PlaybackChoice.Unplayable -> {
                playbackError = choice.reason
                return@LaunchedEffect
            }
        }
        player.prepare()
        player.playWhenReady = true
        try {
            api.reportPlaybackStart(
                PlaybackStartInfo(
                    ItemId = item.Id,
                    MediaSourceId = mediaSourceId,
                    PlaySessionId = playSessionId,
                    PositionTicks = item.UserData?.PlaybackPositionTicks ?: 0L,
                ),
            )
        } catch (_: Exception) { }
    }

    // Intro spans the server knows about (Jellyfin 10.10+ Media Segments). A server without them returns none.
    LaunchedEffect(item.Id) {
        introSegments = try { api.getMediaSegments(item.Id).body()?.Items.orEmpty() } catch (_: Exception) { emptyList() }
    }
    // The prompt follows the live playhead (4x a second), not the once-a-second progress poll, so it shows and works at the segment start.
    var livePositionMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(introSegments) {
        if (introSegments.isEmpty()) return@LaunchedEffect
        while (isActive) {
            livePositionMs = player.currentPosition
            delay(250L)
        }
    }
    val skipSegment = tv.jetflix.app.data.SkipIntro.available(skipIntroEnabled, upNext != null || panelOpen, introSegments, livePositionMs)

    // Poll player state + report progress every 10s.
    LaunchedEffect(Unit) {
        while (isActive) {
            positionTicks = player.currentPosition * 10_000
            durationTicks = player.duration.takeIf { it > 0 }?.times(10_000) ?: durationTicks
            bufferedTicks = player.bufferedPosition.takeIf { it > 0 }?.times(10_000) ?: bufferedTicks
            isPlaying = player.isPlaying
            keepAwake = shouldKeepScreenOn(player.playWhenReady, player.playbackState)
            tv.jetflix.app.ui.components.PlaybackPause.paused.value = !player.playWhenReady && player.playbackState == androidx.media3.common.Player.STATE_READY
            delay(1_000)
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { tv.jetflix.app.ui.components.PlaybackPause.paused.value = false } }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10_000)
            try {
                api.reportPlaybackProgress(
                    PlaybackProgressInfo(
                        ItemId = item.Id,
                        MediaSourceId = mediaSourceId,
                        PlaySessionId = playSessionId,
                        PositionTicks = positionTicks,
                        IsPaused = !isPlaying,
                    ),
                )
            } catch (_: Exception) { }
        }
    }

    // Auto-hide controls after 5 idle seconds while playing.
    LaunchedEffect(controlsVisible, lastInteraction, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(5_000)
            if (System.currentTimeMillis() - lastInteraction >= 5_000) controlsVisible = false
        }
    }

    DisposableEffect(Unit) {
        // Immediate pause/play sync on player events (the 1s poll below stays as reconciliation).
        val stateSync = PlaybackStateSync.listener(player) { playing, awake, paused ->
            isPlaying = playing
            keepAwake = awake
            tv.jetflix.app.ui.components.PlaybackPause.paused.value = paused
        }
        // Buffer underrun = READY dropping to BUFFERING while playing. Startup (IDLE) and the seconds
        // right after a seek don't count, and a manual Quality never steps. Two underruns inside the
        // window move one rung down; the LaunchedEffect above re-negotiates and resumes in place.
        var wasReady = false
        var lastSeekAtMs = 0L
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) ended = true
                if (playbackState == Player.STATE_BUFFERING && wasReady && player.playWhenReady && qualityIsAuto &&
                    System.currentTimeMillis() - lastSeekAtMs > 3_000
                ) {
                    autoQuality.onUnderrun(System.currentTimeMillis())?.let { cap ->
                        qualityResumeMs = streamBaseTicks / 10_000 + player.currentPosition.coerceAtLeast(0L)
                        qualityCap = cap
                    }
                }
                wasReady = playbackState == Player.STATE_READY
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) lastSeekAtMs = System.currentTimeMillis()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (playingDirect && !transcodeRetry) {
                    retryResumeMs = player.currentPosition.coerceAtLeast(0L)
                    playingDirect = false
                    player.stop()
                    transcodeRetry = true
                } else {
                    playbackError = "Playback failed (${error.errorCodeName}). This file may use a format this TV can't play."
                }
            }
        }
        player.addListener(listener)
        player.addListener(stateSync)
        onDispose {
            player.removeListener(listener)
            player.removeListener(stateSync)
            try {
                val pos = player.currentPosition * 10_000
                player.stop()
                player.release()
                apiReportStopped(api, item.Id, mediaSourceId, playSessionId, pos)
            } catch (_: Exception) { }
        }
    }

    KeyCaptureBox(
        enabled = interactive,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        onKey = { nativeEvent ->
            run {
                if (nativeEvent.action == KeyEvent.ACTION_UP) {
                    // A release the cast strip started: an armed OK opens the actor here (one press, one page).
                    // OK/Enter releases are always swallowed (see PlayerKeys.swallowRelease): the press was
                    // handled in this box, and a release left to bubble can click a focused element elsewhere.
                    val step = castKeys.onRelease(nativeEvent.keyCode)
                    if (step == PlayerKeys.CastStep.Open) {
                        castIndex?.let { idx -> cast.getOrNull(idx)?.let { p ->
                            if (p.Id != null) onOpenActor(p.Id, p.Name.orEmpty()) else guestPanel = p
                        } }
                    }
                    return@run PlayerKeys.swallowRelease(nativeEvent.keyCode, step)
                }
                if (nativeEvent.action != KeyEvent.ACTION_DOWN) return@run false
                lastInteraction = System.currentTimeMillis()
                upNext?.let { n ->
                    when (nativeEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> onPlayNext(n)
                        // Back cancels the card, exactly what the card's own hint says; it must not exit the player (Todd row 86).
                        KeyEvent.KEYCODE_BACK -> upNext = null
                        else -> return@run false
                    }
                    return@run true
                }
                earlyCardNext?.let { n ->
                    when (nativeEvent.keyCode) {
                        // OK jumps to the next episode now; Back dismisses the card and keeps watching (it must not exit the player).
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> { onPlayNext(n); return@run true }
                        KeyEvent.KEYCODE_BACK -> { earlyDismissed = true; return@run true }
                    }
                }
                if (guestPanel != null) {
                    // The guest panel mirrors the full biography overlay: Up/Down scroll, OK/Back close.
                    // Media keys keep their normal job (they are never swallowed): unpausing closes
                    // the panel through the pause-state reset above.
                    when (PlayerKeys.guestPanelKey(nativeEvent.keyCode)) {
                        PlayerKeys.GuestPanelKey.ScrollDown -> { guestScope.launch { guestScroll.scrollBy(160f) }; return@run true }
                        PlayerKeys.GuestPanelKey.ScrollUp -> { guestScope.launch { guestScroll.scrollBy(-160f) }; return@run true }
                        PlayerKeys.GuestPanelKey.Close -> { guestPanel = null; return@run true }
                        PlayerKeys.GuestPanelKey.Swallow -> return@run true
                        PlayerKeys.GuestPanelKey.PassThrough -> {
                            when (nativeEvent.keyCode) {
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> PlayerKeys.togglePlayback(player)
                                KeyEvent.KEYCODE_MEDIA_PLAY -> player.play()
                                KeyEvent.KEYCODE_MEDIA_PAUSE -> player.pause()
                            }
                            return@run true
                        }
                    }
                }
                // The remote's subtitle button leaves the cast row and falls through to open the menu below.
                if (nativeEvent.keyCode == KeyEvent.KEYCODE_CAPTIONS) castIndex = null
                castIndex?.let { idx ->
                    when (val step = castKeys.onPress(nativeEvent.keyCode, idx, cast.size)) {
                        is PlayerKeys.CastStep.Move -> castIndex = step.index
                        PlayerKeys.CastStep.Exit -> castIndex = null
                        else -> Unit
                    }
                    return@run true
                }
                if (panelOpen) {
                    when (nativeEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> panelIndex = (panelIndex - 1).coerceAtLeast(0)
                        KeyEvent.KEYCODE_DPAD_DOWN -> panelIndex = (panelIndex + 1).coerceAtMost((panelOptions.size - 1).coerceAtLeast(0))
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            panelOptions.getOrNull(panelIndex)?.let { chosen ->
                                TrackCycler.apply(player, chosen)
                                val saved = TrackPrefs(tv.jetflix.app.data.AppSettings.audioLanguage, tv.jetflix.app.data.AppSettings.subtitleLanguage).after(chosen, TrackCycler::languageOf)
                                tv.jetflix.app.data.AppSettings.audioLanguage = saved.audioLanguage
                                tv.jetflix.app.data.AppSettings.subtitleLanguage = saved.subtitleLanguage
                                // The check lands on OK, not on reopening the panel: currentTracks refreshes
                                // asynchronously after apply, so re-mark the chosen row optimistically.
                                panelOptions = TrackCycler.markSelected(TrackCycler.options(player), chosen)
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BACK -> panelOpen = false
                    }
                    return@run true
                }
                when (nativeEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        when (PlayerKeys.pressOk(player, introSegments, skipIntroEnabled, upNext != null || panelOpen, nativeEvent.repeatCount)) {
                            PlayerKeys.CenterAction.SkipIntro -> livePositionMs = player.currentPosition
                            PlayerKeys.CenterAction.TogglePlayback -> controlsVisible = true
                            PlayerKeys.CenterAction.Ignore -> Unit
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        PlayerKeys.togglePlayback(player); true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); true }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); true }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        controlsVisible = true
                        player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        controlsVisible = true
                        player.seekTo(player.currentPosition + 10_000)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        // First Down only brings up the progress bar and title; a second press opens audio and subtitles.
                        when (PlayerKeys.downAction(controlsVisible, nativeEvent.repeatCount, PlayerKeys.castReady(isPausedNow, controlsVisible, pauseCastOn, cast.size))) {
                            PlayerKeys.DownAction.RevealControls -> controlsVisible = true
                            PlayerKeys.DownAction.Ignore -> Unit
                            PlayerKeys.DownAction.OpenCast -> castIndex = 0
                            PlayerKeys.DownAction.OpenPanel -> {
                                panelOptions = TrackCycler.options(player)
                                panelIndex = panelOptions.indexOfFirst { it.selected }.coerceAtLeast(0)
                                panelOpen = true
                            }
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_CAPTIONS -> {
                        controlsVisible = true
                        panelOptions = TrackCycler.options(player)
                        panelIndex = panelOptions.indexOfFirst { it.selected }.coerceAtLeast(0)
                        panelOpen = true
                        true
                    }
                    KeyEvent.KEYCODE_BACK -> false
                    else -> {
                        controlsVisible = true
                        false
                    }
                }
            }
        },
    ) {
        // The video goes first so everything below (errors, up-next, the overlay, the menus) draws in front of it.
        // Keyed on the surface kind: pause effects need a TextureView (see PauseEffects), which is a
        // different PlayerView instance, so toggling an effect recreates the surface once.
        key(pauseFx.textureSurface) {
            AndroidView(
                factory = { ctx ->
                    (if (pauseFx.textureSurface) {
                        android.view.LayoutInflater.from(ctx).inflate(tv.jetflix.app.R.layout.player_texture, null) as PlayerView
                    } else {
                        PlayerView(ctx)
                    }).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        this.player = player
                        playerViewRef = this
                    }
                },
                // The lifecycle observer above writes to this view on background/return; once the view
                // is gone (effect toggle, leaving the player) it must stop being that target.
                onRelease = { view -> if (playerViewRef === view) playerViewRef = null },
                // Pause effects key off the SETTLED pause state (playWhenReady off + READY), not
                // !isPlaying: a seek or buffering dip while playing is not a pause and must not
                // flash black-and-white/blur for a split second (user report on skip-back, build 52).
                // Real pauses stay instant - the event listener writes this state on the pause event.
                update = { view -> PauseEffects.applyTo(view, isPausedNow, pauseFx) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        playbackError?.let { msg -> PlayerErrorOverlay(msg, Modifier.align(androidx.compose.ui.Alignment.Center)) }
        if (skipSegment != null) {
            SkipIntroPrompt(Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 48.dp, bottom = 120.dp))
        }
        upNext?.let { n ->
            // The seconds and the drain bar read the same countdown clock, so they cannot drift apart.
            UpNextCard(
                title = listOfNotNull(n.episodeLabel(), n.Name).joinToString(" \u00B7 "),
                seconds = ((countdownMs + 999L) / 1_000L).toInt(),
                progress = (countdownMs / UP_NEXT_COUNTDOWN_MS.toFloat()).coerceIn(0f, 1f),
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 48.dp, bottom = 120.dp),
            )
        }
        earlyCardNext?.let { n ->
            // The countdown is the time left in the current episode and the drain bar covers its
            // last 4%, so both reach zero at the natural end, where the existing end-of-episode
            // behavior takes over. Autoplay off: a static prompt, no countdown.
            val remainingTicks = (durationTicks - positionTicks).coerceAtLeast(0L)
            val tailSpan = (durationTicks - durationTicks * 96 / 100).coerceAtLeast(1L)
            UpNextCard(
                title = listOfNotNull(n.episodeLabel(), n.Name).joinToString(" \u00B7 "),
                seconds = (remainingTicks / 10_000_000L).toInt(),
                progress = (remainingTicks / tailSpan.toFloat()).coerceIn(0f, 1f),
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 48.dp, bottom = 120.dp),
                imageUrl = repo.thumbUrl(n, 320),
                showCountdown = tv.jetflix.app.data.AppSettings.autoplayNext.value,
            )
        }
        trackToast?.let { msg ->
            LaunchedEffect(msg) { delay(2_500); if (trackToast == msg) trackToast = null }
            androidx.tv.material3.Text(
                text = msg,
                color = Color.White,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.TopEnd)
                    .padding(top = 96.dp, end = 48.dp)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        // Same settled pause state as the effects above: the pause icon, dim and paused info must
        // not flash during a seek or buffering dip. The param stays named isPlaying (see below).
        PlayerOverlay(
            visible = controlsVisible, item = item, isPlaying = !isPausedNow,
            positionTicks = positionTicks, bufferedTicks = bufferedTicks, durationTicks = durationTicks,
            nextEpisode = nextEp,
            infoVisible = pauseInfoOn,
            // The open audio/subtitle menu takes the cast row's place.
            castVisible = !panelOpen && PlayerKeys.castReady(isPausedNow, true, pauseCastOn, cast.size),
            // TVMaze fallback people have no Jellyfin image; theirs comes from TVMaze directly.
            cast = cast, castSelected = castIndex, personImageUrl = { p -> p.RemoteImageUrl ?: repo.personImageUrl(p) },
        )
        // Menus come after the overlay so its pause dim and gradients can't paint over them.
        if (panelOpen) {
            AudioSubtitlePanel(panelOptions, panelIndex, Modifier.align(androidx.compose.ui.Alignment.CenterEnd).padding(end = 48.dp))
        }
        guestPanel?.let { g ->
            GuestPersonPanel(
                person = g,
                episodeLabel = listOfNotNull(item.episodeLabel(), item.Name).joinToString(" \u00b7 "),
                imageUrl = g.RemoteImageUrl ?: repo.personImageUrl(g),
                bio = guestBio,
                scroll = guestScroll,
            )
        }
    }
}

/** Title, pause icon, progress bar and (while paused) the summary, "Up next" line and cast strip.
 *  Public so renders show the real overlay. */
@Composable
fun PlayerOverlay(
    visible: Boolean,
    item: BaseItemDto,
    // Settled playing state from the call site: false only when actually paused (playWhenReady
    // off + READY), so seek/buffering dips never draw the paused visuals.
    isPlaying: Boolean,
    positionTicks: Long,
    bufferedTicks: Long,
    durationTicks: Long,
    nextEpisode: BaseItemDto? = null,
    infoVisible: Boolean = true,
    castVisible: Boolean,
    cast: List<tv.jetflix.app.data.BaseItemPerson>,
    castSelected: Int?,
    personImageUrl: (tv.jetflix.app.data.BaseItemPerson) -> String?,
) {
AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize()) {
            // Paused only: light, even dim across the whole frame (design pick). Uniform, no
            // gradient, so text and controls stay readable without a visible box; the video's
            // color shows through. Same drawing approach as the existing scrims, no blur.
            if (!isPlaying) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
            }
            // Top: title
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent),
                        ),
                    )
                    .padding(horizontal = 48.dp, vertical = 24.dp),
            ) {
                Text(
                    text = if (item.isEpisode) item.SeriesName ?: item.displayTitle() else item.displayTitle(),
                    style = JetflixType.sectionTitle,
                    color = Color.White,
                )
                if (item.isEpisode) {
                    Text(
                        text = item.pauseEpisodeLine(),
                        style = JetflixType.body,
                        color = JetflixColors.TextSecondary,
                    )
                }
                // Paused only: the item's own summary (already loaded, no fetch) and the next episode's
                // name, over the whole-frame dim above (readability-reviewed design).
                if (!isPlaying && infoVisible) {
                    Column(Modifier.padding(top = 10.dp)) {
                        item.Overview?.takeIf { it.isNotBlank() }?.let { overview ->
                            Text(
                                // Wrap at about half the screen so the paused description turns
                                // down a line instead of running across the whole frame.
                                text = overview,
                                style = JetflixType.caption,
                                color = JetflixColors.TextSecondary,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(0.5f),
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                        upNextLine(nextEpisode)?.let { line ->
                            Text(
                                text = line,
                                style = JetflixType.caption,
                                color = JetflixColors.TextSecondary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }

            // Center: big pause indicator
            if (!isPlaying) {
                Icon(
                    PauseIcon,
                    contentDescription = "Paused",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp),
                )
            }

            if (castVisible) {
                // Dark bottom-up fade behind the cast strip so photos and names stay readable on bright frames.
                // A gradient, not another live blur: blur is one of the suspects in the TV scroll-stutter investigation.
                // Drawn BEFORE the bottom bar: over it, this scrim dimmed the times and seek bar to near-invisible.
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(340.dp).background(PauseCastScrim),
                )
            }
            PlayerBottomBar(
                positionTicks, bufferedTicks, durationTicks,
                Modifier.align(Alignment.BottomCenter),
            )
            if (castVisible) {
                PauseCastStrip(
                    cast = cast, selected = castSelected, imageUrlFor = personImageUrl,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp),
                )
            }
        }
    }
}

@Composable
private fun SeekBar(positionTicks: Long, bufferedTicks: Long, durationTicks: Long, modifier: Modifier = Modifier) {
    val duration = durationTicks.coerceAtLeast(1)
    val played = (positionTicks.toFloat() / duration).coerceIn(0f, 1f)
    val buffered = (bufferedTicks.toFloat() / duration).coerceIn(0f, 1f)
    Box(
        modifier
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(JetflixColors.ProgressTrack),
    ) {
        Box(
            Modifier
                .fillMaxWidth(buffered)
                .height(4.dp)
                .background(Color(0xFF7A7A7A)),
        )
        Box(
            Modifier
                .fillMaxWidth(played)
                .height(4.dp)
                .background(JetflixColors.Red),
        )
    }
}

private fun apiReportStopped(
    api: tv.jetflix.app.data.JellyfinApi,
    itemId: String,
    mediaSourceId: String?,
    playSessionId: String?,
    positionTicks: Long,
) {
    // onDispose is not a coroutine scope; fire-and-forget on a daemon thread.
    Thread {
        try {
            kotlinx.coroutines.runBlocking {
                api.reportPlaybackStopped(
                    PlaybackStopInfo(
                        ItemId = itemId,
                        MediaSourceId = mediaSourceId,
                        PlaySessionId = playSessionId,
                        PositionTicks = positionTicks,
                    ),
                )
            }
        } catch (_: Exception) { }
    }.start()
}

@Composable
fun AudioSubtitlePanel(panelOptions: List<TrackCycler.Option>, panelIndex: Int, modifier: Modifier = Modifier) {
            androidx.compose.foundation.layout.Column(
                modifier
                                        .background(Color.Black.copy(alpha = 0.85f))
                    .padding(24.dp)
                    .width(360.dp),
            ) {
                androidx.tv.material3.Text("Audio, Subtitles & Speed", color = Color.White, style = JetflixType.sectionTitle)
                var lastType = -1
                panelOptions.forEachIndexed { i, o ->
                    if (o.type != lastType) {
                        lastType = o.type
                        androidx.tv.material3.Text(
                            when (o.type) { androidx.media3.common.C.TRACK_TYPE_AUDIO -> "Audio"; TrackCycler.TYPE_SPEED -> "Speed"; else -> "Subtitles" },
                            color = JetflixColors.TextSecondary,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    androidx.tv.material3.Text(
                        text = (if (o.selected) "\u2713 " else "    ") + o.label,
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (i == panelIndex) JetflixColors.SurfaceLight else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                if (panelOptions.none { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }) {
                    androidx.tv.material3.Text("No audio tracks reported yet", color = JetflixColors.TextMuted)
                }
                androidx.tv.material3.Text(
                    "Up/Down move, OK selects, Left closes. Text subtitles (SRT, VTT, ASS) only; picture subtitles (PGS, VobSub) are not supported.",
                    color = JetflixColors.TextMuted,
                    style = JetflixType.caption,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
}

private fun mediaItemFor(url: String, subs: List<tv.jetflix.app.data.SubtitleTrack>): MediaItem =
    MediaItem.Builder()
        .setUri(url)
        .setSubtitleConfigurations(
            subs.map {
                MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(it.url))
                    .setMimeType(it.mimeType)
                    .setLanguage(it.language)
                    .setLabel(it.label)
                    .build()
            },
        )
        .build()

/** Seek bar, times, and the remote-control hint along the bottom of the player. */
@Composable
fun PlayerBottomBar(positionTicks: Long, bufferedTicks: Long, durationTicks: Long, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
            .padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(positionTicks.ticksToHms(), style = JetflixType.caption, color = Color.White)
            Spacer(Modifier.width(14.dp))
            SeekBar(
                positionTicks = positionTicks,
                bufferedTicks = bufferedTicks,
                durationTicks = durationTicks,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(14.dp))
            val remaining = (durationTicks - positionTicks).coerceAtLeast(0)
            Text("-${remaining.ticksToHms()}", style = JetflixType.caption, color = JetflixColors.TextSecondary)
        }
        Text(
            "OK pause/play   \u25C0 \u25B6 skip 10s   \u25B2 \u25BC audio & subtitles",
            style = JetflixType.caption,
            color = JetflixColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}


/** Centered player error note; the message always tells the user how to get back. */
@Composable
internal fun PlayerErrorOverlay(msg: String, modifier: Modifier = Modifier) {
    androidx.tv.material3.Text(
        text = msg + "\nPress Back to return.",
        color = Color.White,
        modifier = modifier.padding(48.dp),
    )
}

/** Length of the up-next countdown in milliseconds. */
internal const val UP_NEXT_COUNTDOWN_MS = 5_000L

/** What the server said plays after the current episode. */
internal sealed interface UpNextLookup {
    /** There is a next episode. */
    class Found(val next: BaseItemDto) : UpNextLookup
    /** The server answered and there is no next episode (end of the series). */
    object None : UpNextLookup
    /** The lookup itself failed (timeout, server error). */
    object Failed : UpNextLookup
}

/** The next episode in server order: Found / None / Failed, so a failed lookup is never mistaken for the end of the series. */
internal suspend fun lookupUpNext(api: tv.jetflix.app.data.JellyfinApi, seriesId: String, userId: String, currentId: String): UpNextLookup {
    val resp = try {
        api.getEpisodes(seriesId, userId)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { return UpNextLookup.Failed }
    if (!resp.isSuccessful) return UpNextLookup.Failed
    val next = tv.jetflix.app.data.NextEpisode.pick(resp.body()?.Items ?: emptyList(), currentId)
    return if (next != null) UpNextLookup.Found(next) else UpNextLookup.None
}

/** "Up next: S2:E6 · Back to Town" on the paused overlay; null when there is no next episode or it has no name. */
internal fun upNextLine(next: BaseItemDto?): String? {
    if (next == null) return null
    val label = listOfNotNull(next.episodeLabel(), next.Name).joinToString(" · ")
    return if (label.isBlank()) null else "Up next: $label"
}

/** Only movies and episodes earn the watched check at their natural end; local trailers and other
 *  playable types never show one, so they are never marked. */
internal fun earnsWatchedAtEnd(item: BaseItemDto): Boolean = item.isMovie || item.isEpisode

/** The two writes a natural finish needs: the stop report (clears the resume point) and the watched
 *  mark (the red check). Both are best-effort; a failure leaves the server as it is. */
internal suspend fun reportStopAndMarkPlayed(
    api: tv.jetflix.app.data.JellyfinApi,
    item: BaseItemDto,
    userId: String,
    mediaSourceId: String?,
    playSessionId: String?,
    positionTicks: Long,
) {
    try {
        api.reportPlaybackStopped(
            PlaybackStopInfo(
                ItemId = item.Id,
                MediaSourceId = mediaSourceId,
                PlaySessionId = playSessionId,
                PositionTicks = positionTicks,
            ),
        )
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    if (earnsWatchedAtEnd(item)) {
        try {
            api.markPlayed(item.Id, userId)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }
}

/** Natural-end completion that leaves the player: WAIT for the stop report and the watched mark before
 *  navigating, so the page it lands on (details, Home's Continue Watching) already shows Play and the
 *  red check - the fire-and-forget dispose report alone races that fetch. A failed report or mark still
 *  navigates; the page simply shows the server as it is. The dispose report fires again afterwards with
 *  the same final position, which is harmless. */
internal suspend fun reportFinishThenNavigate(
    api: tv.jetflix.app.data.JellyfinApi,
    item: BaseItemDto,
    userId: String,
    mediaSourceId: String?,
    playSessionId: String?,
    positionTicks: Long,
    navigate: () -> Unit,
) {
    reportStopAndMarkPlayed(api, item, userId, mediaSourceId, playSessionId, positionTicks)
    navigate()
}

/** Watched mark for the finish paths that keep playing (the autoplay countdown) or surface an error:
 *  fire-and-forget on a daemon thread, like apiReportStopped. */
internal fun apiMarkPlayed(api: tv.jetflix.app.data.JellyfinApi, item: BaseItemDto, userId: String) {
    if (!earnsWatchedAtEnd(item)) return
    Thread {
        try {
            kotlinx.coroutines.runBlocking { api.markPlayed(item.Id, userId) }
        } catch (_: Exception) { }
    }.start()
}

/** Autoplay-off completion path: report playback stopped and mark the episode watched, WAITing for the
 *  server before opening the next episode's page, so the fresh page's fetch already carries the
 *  finished episode's red check (the fire-and-forget dispose report alone races that fetch). A failed
 *  report still navigates - nothing is marked locally, the page simply shows the server as it is. The
 *  dispose report fires again afterwards with the same final position, which is harmless. */
internal suspend fun reportStopThenOpenNext(
    api: tv.jetflix.app.data.JellyfinApi,
    item: BaseItemDto,
    userId: String,
    mediaSourceId: String?,
    playSessionId: String?,
    positionTicks: Long,
    onOpenNext: () -> Unit,
) {
    reportStopAndMarkPlayed(api, item, userId, mediaSourceId, playSessionId, positionTicks)
    onOpenNext()
}

/** An ended player finishes itself only while nothing covers it; covered (an actor page is open) it waits. */
internal fun shouldAutoFinish(ended: Boolean, interactive: Boolean): Boolean = ended && interactive

/** True while playback is wanted and the player is buffering or ready, so the screensaver must not start. */
internal fun pausesForBackground(event: androidx.lifecycle.Lifecycle.Event): Boolean =
    event == androidx.lifecycle.Lifecycle.Event.ON_STOP

internal fun shouldKeepScreenOn(playWhenReady: Boolean, playbackState: Int): Boolean =
    playWhenReady && (playbackState == androidx.media3.common.Player.STATE_BUFFERING ||
        playbackState == androidx.media3.common.Player.STATE_READY)

/** The bottom-right prompt. OK is handled by the player's key handler; this only shows what OK will do. */
@Composable
fun SkipIntroPrompt(modifier: Modifier = Modifier) {
    // Same dark translucent surface and white text as the player's other overlays; small enough to sit with the controls.
    androidx.tv.material3.Text(
        text = "Skip Intro",
        style = JetflixType.caption,
        color = Color.White,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.85f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
            .border(1.dp, JetflixColors.TextSecondary, androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** Scrim behind the paused cast strip: fully clear up top, dark enough under the hint line that light-gray keys stay readable. */
internal val PauseCastScrim = androidx.compose.ui.graphics.Brush.verticalGradient(
    0f to Color.Transparent,
    0.45f to Color.Black.copy(alpha = 0.55f),
    1f to Color.Black.copy(alpha = 0.9f),
)

/**
 * The guest panel for a TVMaze-enriched (display-only) cast person: no Jellyfin person page exists
 * for them, and name-matching one would be an unverified identity guess, so OK opens this instead.
 * Only data from the verified episode's guest cast is shown: photo, name, character and the
 * episode being watched, plus a biography when the person's identity is proven by the id chain in
 * GuestBio.kt (never a name match). Up/Down scroll, OK/Back close; media keys keep working.
 */
@Composable
fun GuestPersonPanel(
    person: tv.jetflix.app.data.BaseItemPerson,
    episodeLabel: String,
    imageUrl: String?,
    bio: String? = null,
    scroll: ScrollState = rememberScrollState(),
) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f))) {
        Column(
            Modifier
                .align(Alignment.Center)
                .width(520.dp)
                .fillMaxHeight(0.9f)
                .background(JetflixColors.Surface, RoundedCornerShape(12.dp))
                .padding(28.dp),
        ) {
            // The scroll state is hoisted: the player's remote handler scrolls it (Up/Down), like
            // the full biography overlay on the actor page.
            Column(
                Modifier.verticalScroll(scroll),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                tv.jetflix.app.ui.actor.PersonPhoto(url = imageUrl, name = person.Name.orEmpty(), size = 120.dp)
                Text(person.Name.orEmpty(), style = JetflixType.sectionTitle, color = JetflixColors.TextPrimary, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                person.Role?.takeIf { it.isNotBlank() }?.let {
                    Text("as $it", style = JetflixType.body, color = JetflixColors.TextSecondary, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (episodeLabel.isNotBlank()) {
                    Text("Guest in $episodeLabel", style = JetflixType.body, color = JetflixColors.TextSecondary, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                bio?.let {
                    Text(it, style = JetflixType.body.copy(fontSize = 15.sp, lineHeight = 22.sp), color = JetflixColors.TextSecondary)
                }
                // CC BY-SA credits for the guest-cast data, photo and bio; the app's full notice lives in Settings.
                Text(
                    if (bio != null) "Guest cast and photo: TVMaze (tvmaze.com) \u00b7 Bio: Wikipedia (en.wikipedia.org)"
                    else "Guest cast and photo: TVMaze (tvmaze.com)",
                    style = JetflixType.caption, color = JetflixColors.TextMuted,
                )
                Text("OK or Back closes", style = JetflixType.caption, color = JetflixColors.TextMuted)
            }
        }
    }
}

/** Cast along the bottom while paused. Nothing is selected until Down is pressed, so the controls stay first. */
@Composable
fun PauseCastStrip(
    cast: List<tv.jetflix.app.data.BaseItemPerson>,
    selected: Int?,
    imageUrlFor: (tv.jetflix.app.data.BaseItemPerson) -> String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Display-only people (TVMaze-enriched, no Jellyfin id) open the guest panel on OK; server
        // people open their full actor page. The hint says which "OK" the selected card gets.
        val selectedOpenable = selected?.let { cast.getOrNull(it)?.Id != null } ?: false
        Text(
            if (selected == null) "Cast   \u25BC to browse"
            else if (selectedOpenable) "Cast   \u25C0 \u25B6 choose   OK movies   \u25B2 back"
            else "Cast   \u25C0 \u25B6 choose   OK details   \u25B2 back",
            style = JetflixType.caption, color = Color.White,
        )
        val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = ((selected ?: 0) - 3).coerceAtLeast(0))
        // Keep the chosen actor on screen when the row is longer than the screen.
        LaunchedEffect(selected) { selected?.let { listState.animateScrollToItem((it - 3).coerceAtLeast(0)) } }
        androidx.compose.foundation.lazy.LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            itemsIndexed(cast, key = { i, p -> tv.jetflix.app.data.pauseCastKey(i, p) }) { i, p ->
                val sel = selected == i
                Column(
                    Modifier.width(96.dp)
                        .then(Modifier.border(if (sel) 3.dp else 0.dp, if (sel) Color.White else Color.Transparent, RoundedCornerShape(12.dp)))
                        .background(if (sel) Color(0x55FFFFFF) else Color.Transparent, RoundedCornerShape(12.dp))
                        .padding(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    tv.jetflix.app.ui.actor.PersonPhoto(url = imageUrlFor(p), name = p.Name.orEmpty(), size = 56.dp)
                    Text(p.Name ?: "", style = JetflixType.caption, color = Color.White, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The next-episode countdown card: near-black, faint stroke, soft shadow; the seconds are the hero; a bar drains over the 5 seconds. */
@Composable
fun UpNextCard(title: String, seconds: Int, progress: Float, modifier: Modifier = Modifier, imageUrl: String? = null, showCountdown: Boolean = true) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .width(if (imageUrl != null) 300.dp else 260.dp)
            .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .background(Color(0xF2080808), shape)
            // The early card is itself the focused element while it shows, so it wears the app's
            // white focus outline; the plain end-of-episode card keeps the dimmer border.
            .border(1.dp, if (imageUrl != null) Color(0x99FFFFFF) else Color(0x33FFFFFF), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        androidx.tv.material3.Text("UP NEXT", style = JetflixType.caption, color = JetflixColors.TextSecondary, letterSpacing = 2.sp)
        Spacer(Modifier.height(3.dp))
        if (imageUrl == null) {
            androidx.tv.material3.Text(title, style = JetflixType.body, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                coil.compose.AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp, 54.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(JetflixColors.Surface),
                )
                Spacer(Modifier.width(10.dp))
                androidx.tv.material3.Text(title, style = JetflixType.body, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
            }
        }
        if (showCountdown) {
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                androidx.tv.material3.Text("Playing in ", style = JetflixType.body, color = JetflixColors.TextSecondary, modifier = Modifier.padding(bottom = 4.dp))
                androidx.tv.material3.Text(upNextCountdownText(seconds), color = Color.White, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, lineHeight = 26.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
        androidx.tv.material3.Text("OK plays now  \u00B7  Back cancels", style = JetflixType.caption, color = Color(0xFFD0D0D0))
        if (showCountdown) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(Color.White))
            }
        }
    }
}

/** Countdown label: plain seconds near the end, m:ss over the early card's longer stretch. */
private fun upNextCountdownText(seconds: Int): String =
    if (seconds >= 100) "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" else "$seconds"
