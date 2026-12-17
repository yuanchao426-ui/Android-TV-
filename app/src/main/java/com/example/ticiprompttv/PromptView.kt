package com.example.ticiprompttv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View
import android.os.Handler
import android.os.Looper
import java.util.Locale

class PromptView(context: Context) : View(context) {
    companion object {
        private const val BG_COLOR = 0xFF343434.toInt()       // 深灰暖色
        private const val TEXT_COLOR = 0xFFE6E1D8.toInt()     // 柔和米白
        private const val SECONDARY_COLOR = 0xFFBEB8AD.toInt()
        private const val PANEL_COLOR = 0xFF292725.toInt()
        private const val SELECTED_COLOR = 0xFF665747.toInt()
        private const val REFERENCE_COLOR = 0xFF766B5E.toInt()
    }

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEXT_COLOR
        textSize = 42f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val secondaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SECONDARY_COLOR
        textSize = 20f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = REFERENCE_COLOR
        strokeWidth = 2f
    }
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99000000.toInt()
    }
    private val handler = Handler(Looper.getMainLooper())

    var onExitConfirmed: (() -> Unit)? = null

    private val sourceText = """
        欢迎使用电视提词器第二阶段

        这是为荣耀 M321 电视盒子升级的正式阅读界面。
        背景采用深灰暖色，文字采用柔和米白色。

        按遥控器 OK 键，可以暂停或继续滚动。
        阅读界面隐藏控制菜单，按菜单键才显示控制面板。
        在菜单隐藏时，使用上、下键调整滚动速度。
        使用左、右键调整字体大小。

        按返回键会显示退出确认，只有选择确定并按 OK 才会退出。
        选择取消后，会回到原来的阅读位置。

        后续版本将增加电脑编辑稿件、局域网发送和电视本地保存功能。
    """.trimIndent()

    private val lines = mutableListOf<String>()
    private var scrollOffset = 0f
    private var speed = 1.2f
    private var running = true
    private var menuVisible = false
    private var exitDialogVisible = false
    private var exitChoice = 0 // 0 = 取消（默认），1 = 确定退出
    private var selectedMenu = 0
    private var showReferenceLine = true
    private var lastWidth = 0
    private var lastHeight = 0

    private val menuItems = arrayOf(
        "播放 / 暂停",
        "回到开头",
        "滚动速度",
        "字体大小",
        "参考线",
        "关闭菜单"
    )

    private val hideMenuRunnable = Runnable {
        if (menuVisible && !exitDialogVisible) {
            menuVisible = false
            invalidate()
        }
    }

    init {
        setBackgroundColor(BG_COLOR)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun rebuildLines() {
        if (width <= 0) return
        lines.clear()
        val maxWidth = width * 0.82f
        for (paragraph in sourceText.split("\n")) {
            if (paragraph.isBlank()) {
                lines.add("")
                continue
            }
            var current = ""
            for (ch in paragraph) {
                val candidate = current + ch
                if (current.isNotEmpty() && textPaint.measureText(candidate) > maxWidth) {
                    lines.add(current)
                    current = ch.toString()
                } else {
                    current = candidate
                }
            }
            if (current.isNotEmpty()) lines.add(current)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        lastWidth = w
        lastHeight = h
        rebuildLines()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(BG_COLOR)

        val lineHeight = textPaint.textSize * 1.7f
        val left = width * 0.09f
        var y = height * 0.30f - scrollOffset
        for (line in lines) {
            if (y > -lineHeight && y < height + lineHeight) {
                canvas.drawText(line, left, y, textPaint)
            }
            y += lineHeight
        }

        if (showReferenceLine) {
            val referenceY = height * 0.48f
            canvas.drawLine(width * 0.055f, referenceY, width * 0.945f, referenceY, linePaint)
        }

        if (menuVisible && !exitDialogVisible) drawMenu(canvas)
        if (exitDialogVisible) drawExitDialog(canvas)

        if (running && !exitDialogVisible) {
            scrollOffset += speed
            val totalHeight = lines.size * lineHeight + height * 0.6f
            if (scrollOffset > totalHeight) scrollOffset = 0f
            postInvalidateDelayed(16)
        }
    }

    private fun drawMenu(canvas: Canvas) {
        val panel = RectF(width * 0.18f, height * 0.49f, width * 0.82f, height * 0.94f)
        panelPaint.color = PANEL_COLOR
        canvas.drawRoundRect(panel, 18f, 18f, panelPaint)

        val rowHeight = (panel.height() - 48f) / menuItems.size
        for (i in menuItems.indices) {
            val top = panel.top + 14f + i * rowHeight
            val row = RectF(panel.left + 12f, top, panel.right - 12f, top + rowHeight - 3f)
            if (i == selectedMenu) {
                panelPaint.color = SELECTED_COLOR
                canvas.drawRoundRect(row, 9f, 9f, panelPaint)
            }
            val value = when (i) {
                0 -> if (running) "播放 / 暂停" else "继续播放"
                2 -> "滚动速度：${String.format(Locale.US, "%.2f", speed)}"
                3 -> "字体大小：${textPaint.textSize.toInt()}"
                4 -> "参考线：${if (showReferenceLine) "开" else "关"}"
                else -> menuItems[i]
            }
            secondaryPaint.textSize = 23f
            canvas.drawText(value, row.left + 18f, row.centerY() + secondaryPaint.textSize * 0.35f, secondaryPaint)
        }
        secondaryPaint.textSize = 17f
        canvas.drawText("上下选择 · 左右调整 · OK确认", panel.left + 18f, panel.bottom - 5f, secondaryPaint)
    }

    private fun drawExitDialog(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
        val box = RectF(width * 0.24f, height * 0.30f, width * 0.76f, height * 0.72f)
        panelPaint.color = PANEL_COLOR
        canvas.drawRoundRect(box, 20f, 20f, panelPaint)

        secondaryPaint.color = TEXT_COLOR
        secondaryPaint.textSize = 32f
        val title = "确定退出提词器？"
        canvas.drawText(title, box.centerX() - secondaryPaint.measureText(title) / 2f, box.top + 76f, secondaryPaint)

        secondaryPaint.color = SECONDARY_COLOR
        secondaryPaint.textSize = 21f
        val subtitle = "当前阅读位置将会保留"
        canvas.drawText(subtitle, box.centerX() - secondaryPaint.measureText(subtitle) / 2f, box.top + 122f, secondaryPaint)

        val buttonTop = box.top + 170f
        val buttonBottom = buttonTop + 64f
        val cancelRect = RectF(box.left + 35f, buttonTop, box.centerX() - 12f, buttonBottom)
        val exitRect = RectF(box.centerX() + 12f, buttonTop, box.right - 35f, buttonBottom)

        panelPaint.color = if (exitChoice == 0) SELECTED_COLOR else 0xFF4B4946.toInt()
        canvas.drawRoundRect(cancelRect, 10f, 10f, panelPaint)
        panelPaint.color = if (exitChoice == 1) SELECTED_COLOR else 0xFF4B4946.toInt()
        canvas.drawRoundRect(exitRect, 10f, 10f, panelPaint)

        secondaryPaint.color = TEXT_COLOR
        secondaryPaint.textSize = 25f
        val cancel = "取消"
        val exit = "确定退出"
        canvas.drawText(cancel, cancelRect.centerX() - secondaryPaint.measureText(cancel) / 2f,
            cancelRect.centerY() + 9f, secondaryPaint)
        canvas.drawText(exit, exitRect.centerX() - secondaryPaint.measureText(exit) / 2f,
            exitRect.centerY() + 9f, secondaryPaint)
    }

    private fun resetMenuTimeout() {
        handler.removeCallbacks(hideMenuRunnable)
        handler.postDelayed(hideMenuRunnable, 5000L)
    }

    fun toggleMenu() {
        if (exitDialogVisible) return
        menuVisible = !menuVisible
        if (menuVisible) resetMenuTimeout() else handler.removeCallbacks(hideMenuRunnable)
        invalidate()
    }

    fun showExitConfirmation() {
        handler.removeCallbacks(hideMenuRunnable)
        exitDialogVisible = true
        exitChoice = 0
        invalidate()
    }

    fun pressOk() {
        if (exitDialogVisible) {
            if (exitChoice == 1) {
                onExitConfirmed?.invoke()
            } else {
                exitDialogVisible = false
                invalidate()
            }
            return
        }
        if (menuVisible) {
            when (selectedMenu) {
                0 -> togglePause()
                1 -> {
                    scrollOffset = 0f
                    running = true
                }
                2, 3, 4 -> adjustSelectedMenu(1)
                5 -> menuVisible = false
            }
            if (menuVisible) resetMenuTimeout() else handler.removeCallbacks(hideMenuRunnable)
            invalidate()
        } else {
            togglePause()
        }
    }

    fun pressUp() {
        if (exitDialogVisible) return
        if (menuVisible) {
            selectedMenu = (selectedMenu - 1 + menuItems.size) % menuItems.size
            resetMenuTimeout()
        } else {
            changeSpeed(0.25f)
        }
        invalidate()
    }

    fun pressDown() {
        if (exitDialogVisible) return
        if (menuVisible) {
            selectedMenu = (selectedMenu + 1) % menuItems.size
            resetMenuTimeout()
        } else {
            changeSpeed(-0.25f)
        }
        invalidate()
    }

    fun pressLeft() {
        if (exitDialogVisible) {
            exitChoice = 0
            invalidate()
            return
        }
        if (menuVisible) {
            adjustSelectedMenu(-1)
            resetMenuTimeout()
        } else {
            changeFontSize(-2f)
        }
        invalidate()
    }

    fun pressRight() {
        if (exitDialogVisible) {
            exitChoice = 1
            invalidate()
            return
        }
        if (menuVisible) {
            adjustSelectedMenu(1)
            resetMenuTimeout()
        } else {
            changeFontSize(2f)
        }
        invalidate()
    }

    private fun adjustSelectedMenu(direction: Int) {
        when (selectedMenu) {
            0, 1, 5 -> Unit
            2 -> changeSpeed(direction * 0.1f)
            3 -> changeFontSize(direction * 2f)
            4 -> showReferenceLine = !showReferenceLine
        }
        if (selectedMenu == 3) {
            rebuildLines()
            scrollOffset = 0f
        }
    }

    fun togglePause() {
        running = !running
        invalidate()
    }

    fun changeSpeed(delta: Float) {
        speed = (speed + delta).coerceIn(0.25f, 3.0f)
        invalidate()
    }

    private fun changeFontSize(delta: Float) {
        textPaint.textSize = (textPaint.textSize + delta).coerceIn(28f, 72f)
        rebuildLines()
        scrollOffset = 0f
        invalidate()
    }

    fun pauseScroll() {
        running = false
        invalidate()
    }

    fun resumeScroll() {
        if (!exitDialogVisible) running = true
        invalidate()
    }
}

