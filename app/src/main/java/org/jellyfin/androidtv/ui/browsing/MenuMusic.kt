package org.jellyfin.androidtv.ui.browsing

import android.media.MediaPlayer
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.AudioNowPlayingFragment
import org.jellyfin.androidtv.ui.playback.CustomPlaybackOverlayFragment
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.playback.nextup.NextUpFragment
import org.jellyfin.androidtv.ui.playback.stillwatching.StillWatchingFragment
import org.jellyfin.androidtv.ui.player.video.VideoPlayerFragment
import kotlin.time.Duration.Companion.milliseconds

/**
 * Musica de fundo dos menus. Cala-se em filmes, series, canais em direto e musica,
 * e quando a app sai do ecra. Volta quando se regressa aos menus.
 */
fun FragmentActivity.attachMenuMusic(mediaManager: MediaManager) {
	val playing = mutableSetOf<Fragment>()
	var player: MediaPlayer? = null

	fun Fragment.isPlayback() = this is CustomPlaybackOverlayFragment ||
		this is VideoPlayerFragment ||
		this is AudioNowPlayingFragment ||
		this is NextUpFragment ||
		this is StillWatchingFragment

	supportFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
		override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
			if (!f.isPlayback()) return
			playing.add(f)
			// Calar de imediato, sem esperar pelo ciclo abaixo
			player?.takeIf { it.isPlaying }?.pause()
		}

		override fun onFragmentStopped(fm: FragmentManager, f: Fragment) {
			playing.remove(f)
		}
	}, true)

	lifecycleScope.launch {
		repeatOnLifecycle(Lifecycle.State.RESUMED) {
			if (player == null) player = MediaPlayer.create(this@attachMenuMusic, R.raw.ferraztv_menu)?.apply {
				isLooping = true
				setVolume(0.35f, 0.35f)
			}

			try {
				// Comeca 1,5 s depois de os menus aparecerem
				delay(1500.milliseconds)
				while (true) {
					val quiet = playing.isNotEmpty() || mediaManager.isPlayingAudio
					player?.let {
						if (quiet && it.isPlaying) it.pause()
						else if (!quiet && !it.isPlaying) it.start()
					}
					delay(700.milliseconds)
				}
			} finally {
				player?.release()
				player = null
			}
		}
	}
}
