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

	private companion object {
		const val SKIP_TIMEOUT_MS = 2000L
	}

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

	// A intro fica com todas as teclas do comando, para nada chegar ao ecra de tras
	override fun dispatchKeyEvent(event: KeyEvent): Boolean = when (event.keyCode) {
		KeyEvent.KEYCODE_DPAD_CENTER,
		KeyEvent.KEYCODE_ENTER,
		KeyEvent.KEYCODE_NUMPAD_ENTER,
		KeyEvent.KEYCODE_BACK -> {
			if (event.action == KeyEvent.ACTION_UP) skip()
			true
		}

		KeyEvent.KEYCODE_DPAD_UP,
		KeyEvent.KEYCODE_DPAD_DOWN,
		KeyEvent.KEYCODE_DPAD_LEFT,
		KeyEvent.KEYCODE_DPAD_RIGHT -> true

		else -> super.dispatchKeyEvent(event)
	}

	private fun skip() {
		val view = web ?: return finish()
		// A propria intro desvanece imagem e som e avisa quando acaba
		view.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape'}))", null)
		// Rede de seguranca se a pagina nao responder
		view.postDelayed(::finish, SKIP_TIMEOUT_MS)
	}

	override fun finish() {
		super.finish()
		@Suppress("DEPRECATION")
		overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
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
