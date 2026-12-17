package com.example.ticiprompttv

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var promptView: PromptView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )

        promptView = PromptView(this)
        promptView.onExitConfirmed = { finish() }
        setContentView(promptView)
        promptView.requestFocus()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                // Every Back press opens (or keeps) the explicit exit confirmation.
                promptView.showExitConfirmation()
                return true
            }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> {
                promptView.toggleMenu()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_SPACE -> {
                promptView.pressOk()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                promptView.pressUp()
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                promptView.pressDown()
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                promptView.pressLeft()
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                promptView.pressRight()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Covers devices/launchers that dispatch Back through onBackPressed.
        if (::promptView.isInitialized) promptView.showExitConfirmation()
        else super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        if (::promptView.isInitialized) promptView.resumeScroll()
    }

    override fun onPause() {
        if (::promptView.isInitialized) promptView.pauseScroll()
        super.onPause()
    }
}

