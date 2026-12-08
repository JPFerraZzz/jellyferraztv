package org.jellyfin.androidtv.ui.startup

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.FragmentActivity
import timber.log.Timber

/** Intro do FerrazTV, em assets/ferraztv/intro.html. OK ou Voltar saltam-na. */
class IntroActivity : FragmentActivity() {
	private var web: WebView? = null

	@SuppressLint("SetJavaScriptEnabled")
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

		// Sem WebView disponivel segue-se logo para a app
		val view = runCatching { WebView(this) }
			.onFailure { Timber.w(it, "WebView unavailable, skipping intro") }
			.getOrNull() ?: return finish()

		view.setBackgroundColor(Color.BLACK)
		view.settings.javaScriptEnabled = true
		view.settings.mediaPlaybackRequiresUserGesture = false
		view.webViewClient = object : WebViewClient() {
			override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
				if (request.url.scheme == "ftv") finish()
				return true
			}
		}
		setContentView(view)
		view.loadUrl("file:///android_asset/ferraztv/intro.html")
		web = view
	}

	override fun dispatchKeyEvent(event: KeyEvent): Boolean = when (event.keyCode) {
		KeyEvent.KEYCODE_DPAD_CENTER,
		KeyEvent.KEYCODE_ENTER,
		KeyEvent.KEYCODE_BACK -> {
			if (event.action == KeyEvent.ACTION_UP) finish()
			true
		}

		else -> super.dispatchKeyEvent(event)
	}

	override fun onPause() {
		web?.onPause()
		super.onPause()
	}

	override fun onResume() {
		super.onResume()
		web?.onResume()
	}

	override fun onDestroy() {
		web?.destroy()
		web = null
		super.onDestroy()
	}
}
