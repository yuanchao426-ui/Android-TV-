
package com.example.ticiprompttv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View
import android.os.Handler
import android.os.Looper
import java.util.Locale
import kotlin.math.ceil

class PromptView(context: Context) : View(context) {

    companion object {
        private const val BG_COLOR = 0xFF343434.toInt()
        private const val TEXT_COLOR = 0xFFE6E1D8.toInt()
        private const val SECONDARY_COLOR = 0xFFBEB8AD.toInt()
        private const val PANEL_COLOR = 0xFF292725.toInt()
        private const val SELECTED_COLOR = 0xFF665747.toInt()
        private const val REFERENCE_COLOR = 0xFF766B5E.toInt()

        // 50英寸、16:9电视，28厘米约占屏幕宽度25.3%
        private const val READING_WIDTH_RATIO = 0.253f
    }

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEXT_COLOR
        textSize = 42f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)

        // 文字左对齐
        textAlign = Paint.Align.LEFT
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
    var onImportRequested: (() -> Unit)? = null

    private var sourceText = """
        欢迎使用电视提词器

        这是电视提词器升级版。
        现在支持从U盘导入电脑编辑好的TXT稿件。
        导入后的稿件会保存在电视盒子本地。

        阅读区域调整为屏幕中央28厘米宽。
        所有字幕从左向右排列。
        字幕滚动到末尾后，会自动无缝衔接开头。

        按遥控器OK键，可以暂停或继续滚动。
        在菜单隐藏时，使用上、下键调整滚动速度。
        使用左、右键调整字体大小。

        按菜单键显示控制菜单。
        按返回键显示退出确认。
        只有选择确定并按OK才会退出。
    """.trimIndent()

    private val lines = mutableListOf<String>()

    private var scrollOffset = 0f
    private var speed = 1.2f
    private var running = true

    private var menuVisible = false
    private var exitDialogVisible = false
    private var exitChoice = 0
    private var selectedMenu = 0
    private var showReferenceLine = true

    private val menuItems = arrayOf(
        "播放 / 暂停",
        "回到开头",
        "滚动速度",
        "字体大小",
        "参考线",
        "从U盘导入稿件",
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

    // 获取阅读区左右边界
    private fun getReadingLeft(): Float {
        val readingWidth = getReadingWidth()
        return (width - readingWidth) / 2f
    }

    private fun getReadingRight(): Float {
        return getReadingLeft() + getReadingWidth()
    }

    // 50英寸16:9屏幕，按实际View宽度计算28厘米
    private fun getReadingWidth(): Float {
        if (width <= 0) return 0f

        return (width * READING_WIDTH_RATIO)
            .coerceAtMost(width.toFloat())
    }

    // 根据阅读区宽度自动换行
    private fun rebuildLines() {
        if (width <= 0) return

        lines.clear()

        val maxWidth = getReadingWidth()

        if (maxWidth <= 0f) return

        val normalizedText = sourceText
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        for (paragraph in normalizedText.split("\n")) {

            if (paragraph.isEmpty()) {
                lines.add("")
                continue
            }

            var current = ""

            for (ch in paragraph) {
                val candidate = current + ch

                if (
                    current.isNotEmpty() &&
                    textPaint.measureText(candidate) > maxWidth
                ) {
                    lines.add(current)
                    current = ch.toString()
                } else {
                    current = candidate
                }
            }

            if (current.isNotEmpty()) {
                lines.add(current)
            }
        }

        if (lines.isEmpty()) {
            lines.add("")
        }
    }

    // 导入新稿件
    fun setPromptText(text: String) {
        sourceText = text.removePrefix("\uFEFF")

        rebuildLines()

        scrollOffset = 0f
        running = true

        menuVisible = false
        handler.removeCallbacks(hideMenuRunnable)

        invalidate()
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int
    ) {
        super.onSizeChanged(w, h, oldw, oldh)

        rebuildLines()
        scrollOffset = 0f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.drawColor(BG_COLOR)

        val lineHeight = textPaint.textSize * 1.7f

        val totalHeight =
            (lines.size * lineHeight).coerceAtLeast(lineHeight)

        val left = getReadingLeft()
        val right = getReadingRight()

        val centerX = width / 2f

        // 字幕阅读区强制裁剪，绝不允许文字越界
        val saveCount = canvas.save()

        canvas.clipRect(
            left,
            0f,
            right,
            height.toFloat()
        )

        // 文字统一从阅读区左边缘开始
        val startX = left

        // 第一行基准位置
        val startY = height * 0.52f

        // 根据内容高度重复绘制，保证无缝循环
        val repeatCount =
            ceil(height / totalHeight).toInt() + 2

        for (i in -1..repeatCount) {
            val firstY =
                startY - scrollOffset + i * totalHeight

            drawTextSequence(
                canvas,
                startX,
                firstY,
                lineHeight
            )
        }

        canvas.restoreToCount(saveCount)

        // 参考线只显示在中央阅读区
        if (showReferenceLine) {
            val referenceY = height * 0.48f

            canvas.drawLine(
                left,
                referenceY,
                right,
                referenceY,
                linePaint
            )
        }

        if (menuVisible && !exitDialogVisible) {
            drawMenu(canvas)
        }

        if (exitDialogVisible) {
            drawExitDialog(canvas)
        }

        // 无缝循环
        if (running && !exitDialogVisible) {

            scrollOffset += speed

            if (scrollOffset >= totalHeight) {
                scrollOffset %= totalHeight
            }

            postInvalidateDelayed(16)
        }
    }

    // 绘制一轮字幕
    private fun drawTextSequence(
        canvas: Canvas,
        startX: Float,
        firstY: Float,
        lineHeight: Float
    ) {
        var y = firstY

        for (line in lines) {

            if (y > -lineHeight && y < height + lineHeight) {

                if (line.isNotEmpty()) {
                    canvas.drawText(
                        line,
                        startX,
                        y,
                        textPaint
                    )
                }
            }

            y += lineHeight
        }
    }

    private fun drawMenu(canvas: Canvas) {

        val panel = RectF(
            width * 0.16f,
            height * 0.34f,
            width * 0.84f,
            height * 0.96f
        )

        panelPaint.color = PANEL_COLOR
        canvas.drawRoundRect(panel, 18f, 18f, panelPaint)

        val topPadding = 18f
        val bottomPadding = 38f

        val rowHeight =
            (panel.height() - topPadding - bottomPadding) /
                menuItems.size

        for (i in menuItems.indices) {

            val top = panel.top + topPadding + i * rowHeight

            val row = RectF(
                panel.left + 12f,
                top,
                panel.right - 12f,
                top + rowHeight - 3f
            )

            if (i == selectedMenu) {
                panelPaint.color = SELECTED_COLOR
                canvas.drawRoundRect(row, 9f, 9f, panelPaint)
            }

            val value = when (i) {
                0 -> if (running) "播放 / 暂停" else "继续播放"

                2 -> "滚动速度：${
                    String.format(Locale.US, "%.2f", speed)
                }"

                3 -> "字体大小：${textPaint.textSize.toInt()}"

                4 -> "参考线：${if (showReferenceLine) "开" else "关"}"

                else -> menuItems[i]
            }

            secondaryPaint.textSize = 23f

            canvas.drawText(
                value,
                row.left + 18f,
                row.centerY() + secondaryPaint.textSize * 0.35f,
                secondaryPaint
            )
        }

        secondaryPaint.textSize = 17f

        canvas.drawText(
            "上下选择 · 左右调整 · OK确认",
            panel.left + 18f,
            panel.bottom - 9f,
            secondaryPaint
        )
    }

    private fun drawExitDialog(canvas: Canvas) {

        canvas.drawRect(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            overlayPaint
        )

        val box = RectF(
            width * 0.24f,
            height * 0.30f,
            width * 0.76f,
            height * 0.72f
        )

        panelPaint.color = PANEL_COLOR
        canvas.drawRoundRect(box, 20f, 20f, panelPaint)

        secondaryPaint.color = TEXT_COLOR
        secondaryPaint.textSize = 32f

        val title = "确定退出提词器？"

        canvas.drawText(
            title,
            box.centerX() - secondaryPaint.measureText(title) / 2f,
            box.top + 76f,
            secondaryPaint
        )

        secondaryPaint.color = SECONDARY_COLOR
        secondaryPaint.textSize = 21f

        val subtitle = "当前阅读位置将会保留"

        canvas.drawText(
            subtitle,
            box.centerX() - secondaryPaint.measureText(subtitle) / 2f,
            box.top + 122f,
            secondaryPaint
        )

        val buttonTop = box.top + 170f
        val buttonBottom = buttonTop + 64f

        val cancelRect = RectF(
            box.left + 35f,
            buttonTop,
            box.centerX() - 12f,
            buttonBottom
        )

        val exitRect = RectF(
            box.centerX() + 12f,
            buttonTop,
            box.right - 35f,
            buttonBottom
        )

        panelPaint.color =
            if (exitChoice == 0) SELECTED_COLOR
            else 0xFF4B4946.toInt()

        canvas.drawRoundRect(cancelRect, 10f, 10f, panelPaint)

        panelPaint.color =
            if (exitChoice == 1) SELECTED_COLOR
            else 0xFF4B4946.toInt()

        canvas.drawRoundRect(exitRect, 10f, 10f, panelPaint)

        secondaryPaint.color = TEXT_COLOR
        secondaryPaint.textSize = 25f

        val cancel = "取消"
        val exit = "确定退出"

        canvas.drawText(
            cancel,
            cancelRect.centerX() -
                secondaryPaint.measureText(cancel) / 2f,
            cancelRect.centerY() + 9f,
            secondaryPaint
        )

        canvas.drawText(
            exit,
            exitRect.centerX() -
                secondaryPaint.measureText(exit) / 2f,
            exitRect.centerY() + 9f,
            secondaryPaint
        )
    }

    private fun resetMenuTimeout() {
        handler.removeCallbacks(hideMenuRunnable)
        handler.postDelayed(hideMenuRunnable, 5000L)
    }

    fun toggleMenu() {
        if (exitDialogVisible) return

        menuVisible = !menuVisible

        if (menuVisible) {
            resetMenuTimeout()
        } else {
            handler.removeCallbacks(hideMenuRunnable)
        }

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

                5 -> {
                    menuVisible = false
                    handler.removeCallbacks(hideMenuRunnable)
                    onImportRequested?.invoke()
                }

                6 -> {
                    menuVisible = false
                    handler.removeCallbacks(hideMenuRunnable)
                }
            }

            if (menuVisible) {
                resetMenuTimeout()
            } else {
                handler.removeCallbacks(hideMenuRunnable)
            }

            invalidate()

        } else {
            togglePause()
        }
    }

    fun pressUp() {
        if (exitDialogVisible) return

        if (menuVisible) {
            selectedMenu =
                (selectedMenu - 1 + menuItems.size) % menuItems.size

            resetMenuTimeout()
        } else {
            changeSpeed(0.25f)
        }

        invalidate()
    }

    fun pressDown() {
        if (exitDialogVisible) return

        if (menuVisible) {
            selectedMenu =
                (selectedMenu + 1) % menuItems.size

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

            0, 1, 5, 6 -> Unit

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

        textPaint.textSize =
            (textPaint.textSize + delta).coerceIn(28f, 72f)

        rebuildLines()

        scrollOffset = 0f

        invalidate()
    }

    fun pauseScroll() {
        running = false
        invalidate()
    }

    fun resumeScroll() {
        if (!exitDialogVisible) {
            running = true
        }

        invalidate()
    }
}
