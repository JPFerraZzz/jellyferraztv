package org.jellyfin.androidtv.ui.startup

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import org.jellyfin.androidtv.ui.playback.ExternalPlayerActivity

/** Mostra a intro sempre que a app passa para o ecra, quer arranque agora quer volte do fundo. */
class IntroOnOpen : Application.ActivityLifecycleCallbacks {
	private var started = 0
	private var changingConfig = false

	override fun onActivityStarted(activity: Activity) {
		val opening = started++ == 0 && !changingConfig
		// Voltar de um leitor externo nao e abrir a app
		if (opening && activity !is IntroActivity && activity !is ExternalPlayerActivity) {
			activity.startActivity(Intent(activity, IntroActivity::class.java))
		}
	}

	override fun onActivityStopped(activity: Activity) {
		started--
		changingConfig = activity.isChangingConfigurations
	}

	override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
	override fun onActivityResumed(activity: Activity) = Unit
	override fun onActivityPaused(activity: Activity) = Unit
	override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
	override fun onActivityDestroyed(activity: Activity) = Unit
}
