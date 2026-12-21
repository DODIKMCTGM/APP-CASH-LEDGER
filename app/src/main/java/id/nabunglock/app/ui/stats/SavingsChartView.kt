package id.nabunglock.app.ui.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

class SavingsChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var values: List<Long> = emptyList()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#15803D")
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22C55E")
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 30f
        textAlign = Paint.Align.CENTER
    }

    fun setData(cumulativeTotals: List<Long>) {
        values = cumulativeTotals
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 36f

        if (values.isEmpty()) {
            canvas.drawText("Belum ada data setoran untuk grafik.", w / 2f, h / 2f, textPaint)
            return
        }

        // Garis bantu horizontal
        for (i in 0..3) {
            val y = pad + (h - 2 * pad) * (i / 3f)
            canvas.drawLine(pad, y, w - pad, y, gridPaint)
        }

        val maxVal = (values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val stepX = if (values.size > 1) (w - 2 * pad) / (values.size - 1) else 0f

        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = if (values.size == 1) w / 2f else pad + idx * stepX
            val y = (h - pad) - ((v / maxVal) * (h - 2 * pad))
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            canvas.drawCircle(x, y, 8f, dotPaint)
        }
        canvas.drawPath(path, linePaint)
    }
}
