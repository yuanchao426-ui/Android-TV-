
package com.example.ticiprompttv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import android.provider.OpenableColumns
import android.net.Uri
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

class MainActivity : Activity() {

    private lateinit var promptView: PromptView

    companion object {
        private const val REQUEST_IMPORT_TEXT = 4101
        private const val PREFS_NAME = "teleprompter_data"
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

        val savedText = getSharedPreferences(
            PREFS_NAME, MODE_PRIVATE
        ).getString(KEY_LAST_TEXT, null)

        if (!savedText.isNullOrBlank()) {
            promptView.setPromptText(savedText)
        }

        setContentView(promptView)
        promptView.requestFocus()
    }

    // 使用通用文件类型，避免电视文件管理器隐藏TXT文件
    private fun openTextPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }

        try {
            startActivityForResult(intent, REQUEST_IMPORT_TEXT)
        } catch (e: Exception) {
            openFallbackPicker()
        }
    }

    private fun openFallbackPicker() {
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, REQUEST_IMPORT_TEXT)
        } catch (e: Exception) {
            Toast.makeText(
                this, "无法打开文件选择器",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun getFileName(uri: Uri): String {
        var name = "导入稿件.txt"

        try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                    )
                    if (index >= 0) {
                        name = cursor.getString(index) ?: name
                    }
                }
            }
        } catch (e: Exception) {
            // 文件名获取失败时使用默认名称
        }

        return name
    }

    // 优先按UTF-8解码；不符合UTF-8时尝试GB18030
    private fun decodeText(bytes: ByteArray): String {
        var data = bytes

        // 去掉UTF-8 BOM
        if (data.size >= 3 &&
            data[0] == 0xEF.toByte() &&
            data[1] == 0xBB.toByte() &&
            data[2] == 0xBF.toByte()
        ) {
            data = data.copyOfRange(3, data.size)
        }

        try {
            val decoder = Charset.forName("UTF-8")
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)

            return decoder.decode(
                java.nio.ByteBuffer.wrap(data)
            ).toString()
        } catch (e: Exception) {
            return Charset.forName("GB18030").decode(
                java.nio.ByteBuffer.wrap(data)
            ).toString()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != REQUEST_IMPORT_TEXT) return

        if (resultCode != Activity.RESULT_OK) {
            Toast.makeText(
                this, "已取消导入",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val uri = data?.data

        if (uri == null) {
            Toast.makeText(
                this, "没有获取到文件",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        try {
            val fileName = getFileName(uri)

            // 只接受TXT文件
            if (!fileName.lowercase().endsWith(".txt")) {
                Toast.makeText(
                    this, "请选择TXT格式的文案文件",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            val bytes = contentResolver
                .openInputStream(uri)
                ?.use { it.readBytes() }
                ?: throw Exception("无法读取文件")

            val cleanText = decodeText(bytes)

            if (cleanText.isBlank()) {
                Toast.makeText(
                    this, "文件内容为空",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            // 保存到电视本地
            val saved = getSharedPreferences(
                PREFS_NAME, MODE_PRIVATE
            ).edit()
                .putString(KEY_LAST_TEXT, cleanText)
                .putString(KEY_LAST_NAME, fileName)
                .commit()

            if (!saved) {
                Toast.makeText(
                    this, "本地保存失败，请检查存储空间",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            promptView.setPromptText(cleanText)

            Toast.makeText(
                this, "导入成功：" + fileName,
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "导入失败：" + (e.message ?: "文件读取错误"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent?
    ): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                promptView.showExitConfirmation()
                return true
            }

            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_SETTINGS -> {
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
        if (::promptView.isInitialized) {
            promptView.resumeScroll()
        }
    }

    override fun onPause() {
        if (::promptView.isInitialized) {
            promptView.pauseScroll()
        }
        super.onPause()
    }
}
