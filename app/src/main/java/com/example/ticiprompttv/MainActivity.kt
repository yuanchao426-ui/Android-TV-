
package com.example.ticiprompttv

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

class MainActivity : Activity() {

    private lateinit var promptView: PromptView

    private var fileDialog: AlertDialog? = null
    private var currentDirectory: File? = null
    private var downloadDirectory: File? = null

    companion object {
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

        downloadDirectory = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )
    }

    // 打开内置文件浏览器
    private fun openTextPicker() {

        val directory = downloadDirectory

        if (directory == null) {
            showMessage("无法获取Download目录")
            return
        }

        if (!directory.exists()) {
            if (!directory.mkdirs()) {
                showMessage("Download目录不存在，且无法创建")
                return
            }
        }

        if (!directory.canRead()) {
            showMessage("没有读取Download目录的权限")
            return
        }

        currentDirectory = directory
        showDirectory(directory)
    }

    // 显示文件夹内容
    private fun showDirectory(directory: File) {

        if (!directory.exists() || !directory.isDirectory) {
            showMessage("无法打开文件夹")
            return
        }

        val entries = directory.listFiles()

        if (entries == null) {
            showMessage("无法读取文件夹内容")
            return
        }

        val items = ArrayList<File>()

        // 先显示文件夹
        val folders = entries.filter {
            it.isDirectory && it.canRead()
        }.sortedBy {
            it.name.toLowerCase()
        }

        // 再显示TXT文件
        val textFiles = entries.filter {
            it.isFile &&
            it.name.toLowerCase().endsWith(".txt")
        }.sortedBy {
            it.name.toLowerCase()
        }

        if (directory.absolutePath != downloadDirectory?.absolutePath) {
            items.add(File(".."))
        }

        items.addAll(folders)
        items.addAll(textFiles)

        if (items.isEmpty()) {
            showMessage("这个文件夹里没有TXT文件")
            return
        }

        val labels = items.map { file ->

            when {
                file.name == ".." -> "⬆ 返回上一级"
                file.isDirectory -> "📁  " + file.name
                else -> "📄  " + file.name
            }

        }.toTypedArray()

        val builder = AlertDialog.Builder(this)

        builder.setTitle(
            "选择文案\n" + directory.absolutePath
        )

        builder.setItems(labels) { _, which ->

            val selected = items[which]

            if (selected.name == "..") {

                val parent = directory.parentFile

                if (parent != null &&
                    parent.absolutePath.startsWith(
                        downloadDirectory?.absolutePath ?: ""
                    )
                ) {
                    currentDirectory = parent
                    showDirectory(parent)
                }

            } else if (selected.isDirectory) {

                currentDirectory = selected
                showDirectory(selected)

            } else {

                importTextFile(selected)
            }
        }

        builder.setNegativeButton("关闭", null)

        fileDialog = builder.create()
        fileDialog?.show()
    }

    // 读取TXT文件
    private fun importTextFile(file: File) {

        try {

            val bytes = file.readBytes()
            val cleanText = decodeText(bytes)

            if (cleanText.isBlank()) {
                showMessage("文件内容为空")
                return
            }

            val saved = getSharedPreferences(
                PREFS_NAME, MODE_PRIVATE
            ).edit()
                .putString(KEY_LAST_TEXT, cleanText)
                .putString(KEY_LAST_NAME, file.name)
                .commit()

            if (!saved) {
                showMessage("本地保存失败")
                return
            }

            promptView.setPromptText(cleanText)

            Toast.makeText(
                this,
                "导入成功：" + file.name,
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {

            showMessage(
                "读取失败：" + (e.message ?: "未知错误")
            )
        }
    }

    // UTF-8优先，失败时尝试GB18030
    private fun decodeText(bytes: ByteArray): String {

        var data = bytes

        if (
            data.size >= 3 &&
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

    private fun showMessage(message: String) {

        AlertDialog.Builder(this)
            .setTitle("提示")
            .setMessage(message)
            .setPositiveButton("确定", null)
            .show()
    }

    // 遥控器按键
    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent?
    ): Boolean {

        when (keyCode) {

            KeyEvent.KEYCODE_BACK -> {

                if (fileDialog?.isShowing == true) {
                    fileDialog?.dismiss()
                    return true
                }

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

        if (fileDialog?.isShowing == true) {
            fileDialog?.dismiss()
            return
        }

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
