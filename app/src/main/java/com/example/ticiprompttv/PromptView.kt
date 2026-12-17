package com.example.ticiprompttv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View

class PromptView(context: Context) : View(context) {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 42f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        textSize = 19f
    }
    private val sourceText = """
        欢迎使用电视提词器测试版

        这是为荣耀 M321 电视盒子制作的第一个简单测试版本。

        测试一：观察文字能否正常显示。
        测试二：观察文字是否能够自动向上滚动。
        测试三：使用遥控器确认键，暂停或继续滚动。
        测试四：使用遥控器上键加快速度，下键减慢速度。

        如果文字滚动到最后，会自动从头开始。

        后续版本再增加电脑编辑稿件、局域网发送、电视本地保存等功能。

        当前版本只用于验证电视盒子的兼容性。
    """.trimIndent()

    private val lines = mutableListOf<String>()
    private var scrollOffset = 0f
    private var speed = 1.2f
    private var running = true
    private var status = "播放中"

    init {
        setBackgroundColor(Color.BLACK)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun buildLines(maxWidth: Float) {
        lines.clear()
        for (paragraph in sourceText.split("\n")) {
            if (paragraph.isBlank()) {
                lines.add("")
                continue
            }
            var current = ""
            for (ch in paragraph) {
                val candidate = current + ch
                if (current.isNotEmpty() && paint.measureText(candidate) > maxWidth) {
                    lines.add(current)
                    current = ch.toString()
                } else current = candidate
            }
            if (current.isNotEmpty()) lines.add(current)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildLines(w * 0.82f)
        scrollOffset = 0f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val lineHeight = paint.textSize * 1.75f
        val left = width * 0.09f
        var y = height * 0.30f - scrollOffset
        for (line in lines) {
            if (y > -lineHeight && y < height + lineHeight) {
                canvas.drawText(line, left, y, paint)
            }
            y += lineHeight
        }
        canvas.drawText(
            "$status   速度：${"%.2f".format(speed)}   OK暂停/继续  上下键调速",
            width * 0.04f, height * 0.95f, hintPaint
        )
        if (running) {
            scrollOffset += speed
            val totalHeight = lines.size * lineHeight + height * 0.5f
            if (scrollOffset > totalHeight) scrollOffset = 0f
            postInvalidateDelayed(16)
        }
    }

    fun togglePause() {
        running = !running
        status = if (running) "播放中" else "已暂停"
        invalidate()
    }

    fun changeSpeed(delta: Float) {
        speed = (speed + delta).coerceIn(0.25f, 5.0f)
        invalidate()
    }

    fun pauseScroll() {
        running = false
        invalidate()
    }

    fun resumeScroll() {
        running = true
        invalidate()
    }
}
