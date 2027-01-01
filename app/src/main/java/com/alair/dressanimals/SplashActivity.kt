package com.alair.dressanimals

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Launch splash: shows "Created By Alair" for a moment, then enters the game.
 *
 * Kid-proof rules apply here too: fullscreen, back key swallowed, and a tap
 * anywhere skips straight to the game (no waiting for impatient fingers).
 */
class SplashActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    private val goNext = Runnable {
        if (navigated || isFinishing) return@Runnable
        navigated = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_splash)
        window.decorView.setOnSystemUiVisibilityChangeListener { applyImmersive() }
        applyImmersive()
        handler.postDelayed(goNext, SPLASH_MS)
    }

    @Suppress("DEPRECATION")
    private fun applyImmersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            handler.removeCallbacks(goNext)
            goNext.run()
        }
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // swallow everything on the splash - no way back out by accident
        return if (event.keyCode == KeyEvent.KEYCODE_BACK) true
        else super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        handler.removeCallbacks(goNext)
        super.onPause()
    }

    private companion object {
        private const val SPLASH_MS = 1600L
    }
}
