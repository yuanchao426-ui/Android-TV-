
package com.example.ticiprompttv

import android.app.Activity
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var promptView: PromptView

    companion object {
        private const val REQUEST_IMPORT_TEXT = 4101
        private const val PREFS_NAME = "teleprompter"
        private const val KEY_LAST_TEXT = "last_text"
        private const val KEY_LAST_NAME = "last_name"
    }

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
        promptView.onImportRequested = { openTextPicker() }

        setContentView(promptView)
        promptView.requestFocus()

        // 启动时恢复上次保存的稿件
        val savedText = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(KEY_LAST_TEXT, null)

        if (!savedText.isNullOrBlank()) {
            promptView.setPromptText(savedText)
        }
    }

    private fun openTextPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
        }

        try {
            startActivityForResult(intent, REQUEST_IMPORT_TEXT)
        } catch (e: Exception) {
            // 部分电视系统不支持 OPEN_DOCUMENT，尝试备用选择方式
            try {
                val fallback = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                }
                startActivityForResult(fallback, REQUEST_IMPORT_TEXT)
            } catch (e2: Exception) {
                Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_LONG).show()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != REQUEST_IMPORT_TEXT ||
            resultCode != Activity.RESULT_OK
        ) return

        val uri: Uri = data?.data ?: return

        try {
            val text = contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } ?: throw Exception("无法读取文件")

            val cleanText = text.removePrefix("\uFEFF")

            if (cleanText.isBlank()) {
                Toast.makeText(this, "这个 TXT 文件没有内容", Toast.LENGTH_LONG).show()
                return
            }

            // 先完整读取成功，再更新当前稿件和本地保存
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_TEXT, cleanText)
                .putString(KEY_LAST_NAME, getFileName(uri))
                .apply()

            promptView.setPromptText(cleanText)

            Toast.makeText(this, "稿件导入成功", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "导入失败，请检查 TXT 文件",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun getFileName(uri: Uri): String {
        var name = "导入的稿件"

        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )

            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    name = cursor.getString(index) ?: name
                }
            }
        } catch (_: Exception) {
        } finally {
            cursor?.close()
        }

        return name
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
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
        if (::promptView.isInitialized) {
            promptView.showExitConfirmation()
        } else {
            super.onBackPressed()
        }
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
