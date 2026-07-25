package com.gestureapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.min

data class AppGridInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val shortcutId: String = ""  // empty = launch app, non-empty = launch shortcut
)

class FollowerView(context: Context) : View(context) {

    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val endPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val burstPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val gridBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gridBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        textAlign = Paint.Align.CENTER
    }

    private var startX = 0f; private var startY = 0f
    private var fingerX = 0f; private var fingerY = 0f
    private var progress = 0f
    private var longAchieved = false
    private var holdProgress = 0f
    private var r = 0; private var g = 0; private var b = 0
    private var d = 1f
    private var burstStartTime = 0L
    private var wasLongPrev = false

    // App grid state
    private var appGridMode = false
    private var gridItems = listOf<AppGridInfo>()
    private var selectedGridIndex = -1
    private var gridRows = 3
    private var gridCols = 2
    private var cellW = 0f
    private var cellH = 0f
    private var gridOriginX = 0f
    private var gridOriginY = 0f
    private var edgePos = EdgePosition.LEFT

    companion object {
        private const val BURST_DURATION_MS = 350L
    }

    fun setup(edge: EdgePosition, sx: Float, sy: Float, sw: Int, sh: Int, zoneColor: Int) {
        d = resources.displayMetrics.density
        r = Color.red(zoneColor); g = Color.green(zoneColor); b = Color.blue(zoneColor)
        startX = when (edge) { EdgePosition.LEFT -> 0f; EdgePosition.RIGHT -> sw.toFloat(); EdgePosition.BOTTOM -> sx }
        startY = when (edge) { EdgePosition.LEFT, EdgePosition.RIGHT -> sy; EdgePosition.BOTTOM -> sh.toFloat() }
        edgePos = edge
        longAchieved = false
        wasLongPrev = false
        burstStartTime = 0L
        appGridMode = false
        selectedGridIndex = -1
    }

    fun updateFinger(fx: Float, fy: Float, prog: Float, long: Boolean, holdProg: Float = 0f) {
        if (appGridMode) {
            // In grid mode, finger movement tracks selection
            fingerX = fx; fingerY = fy; progress = 1f
            updateGridSelection(fx, fy)
            return
        }
        fingerX = fx; fingerY = fy; progress = prog.coerceIn(0f, 1f)
        holdProgress = holdProg.coerceIn(0f, 1f)
        if (long && !wasLongPrev) {
            burstStartTime = System.currentTimeMillis()
        }
        wasLongPrev = long
        if (long) longAchieved = true
        invalidate()
    }

    // ── App grid API ──

    fun showAppGrid(items: List<AppGridInfo>, zonePosition: EdgePosition) {
        appGridMode = true
        longAchieved = true
        gridItems = items
        edgePos = zonePosition
        when (zonePosition) {
            EdgePosition.LEFT, EdgePosition.RIGHT -> { gridRows = 3; gridCols = 2 }
            EdgePosition.BOTTOM -> { gridRows = 2; gridCols = 3 }
        }
        // Cell dimensions
        cellW = (56f * d)
        cellH = (68f * d)
        selectedGridIndex = -1
        invalidate()
    }

    fun hideAppGrid() {
        appGridMode = false
        selectedGridIndex = -1
        invalidate()
    }

    fun getSelectedPackage(): String? {
        if (selectedGridIndex in gridItems.indices) {
            return gridItems[selectedGridIndex].packageName
        }
        return null
    }

    fun getSelectedShortcutId(): String {
        if (selectedGridIndex in gridItems.indices) {
            return gridItems[selectedGridIndex].shortcutId
        }
        return ""
    }

    private fun updateGridSelection(fx: Float, fy: Float) {
        val oldSel = selectedGridIndex
        selectedGridIndex = -1

        for (row in 0 until gridRows) {
            for (col in 0 until gridCols) {
                val idx = row * gridCols + col
                if (idx >= gridItems.size) continue

                val (cx, cy) = gridCellCenter(row, col)
                val hw = cellW / 2f
                val hh = cellH / 2f

                // Check if finger is actually over this cell (with some padding)
                val touchPad = (16f * d)
                if (fx >= cx - hw - touchPad && fx <= cx + hw + touchPad &&
                    fy >= cy - hh - touchPad && fy <= cy + hh + touchPad) {
                    selectedGridIndex = idx
                }
            }
        }
        // No fallback: if finger is outside all cells, nothing is selected → cancel on release
        if (selectedGridIndex != oldSel) invalidate()
    }

    /** Returns the center position of a grid cell */
    private fun gridCellCenter(row: Int, col: Int): Pair<Float, Float> {
        val gap = (8f * d)
        val totalW = gridCols * cellW + (gridCols - 1) * gap
        val totalH = gridRows * cellH + (gridRows - 1) * gap

        return when (edgePos) {
            EdgePosition.LEFT -> {
                val gx = gridOriginX + col * (cellW + gap) + cellW / 2f
                val gy = gridOriginY + row * (cellH + gap) + cellH / 2f
                Pair(gx, gy)
            }
            EdgePosition.RIGHT -> {
                val gx = gridOriginX + col * (cellW + gap) + cellW / 2f
                val gy = gridOriginY + row * (cellH + gap) + cellH / 2f
                Pair(gx, gy)
            }
            EdgePosition.BOTTOM -> {
                val gx = gridOriginX + col * (cellW + gap) + cellW / 2f
                val gy = gridOriginY + row * (cellH + gap) + cellH / 2f
                Pair(gx, gy)
            }
        }
    }

    /** Recalculate grid origin based on finger position */
    fun repositionGrid(fx: Float, fy: Float) {
        val gap = (8f * d)
        val totalW = gridCols * cellW + (gridCols - 1) * gap
        val totalH = gridRows * cellH + (gridRows - 1) * gap
        val edgeGap = (16f * d)

        when (edgePos) {
            EdgePosition.LEFT -> {
                gridOriginX = edgeGap
                gridOriginY = (fy - totalH / 2f).coerceIn(edgeGap, height - totalH - edgeGap)
            }
            EdgePosition.RIGHT -> {
                gridOriginX = width - edgeGap - totalW
                gridOriginY = (fy - totalH / 2f).coerceIn(edgeGap, height - totalH - edgeGap)
            }
            EdgePosition.BOTTOM -> {
                gridOriginX = (fx - totalW / 2f).coerceIn(edgeGap, width - totalW - edgeGap)
                gridOriginY = height - edgeGap - totalH
            }
        }
        invalidate()
    }

    // ── Drawing ──

    override fun onDraw(canvas: Canvas) {
        if (appGridMode && gridItems.isNotEmpty()) {
            drawAppGrid(canvas)
            return
        }

        val clampedProg = progress.coerceIn(0f, 1f)
        val baseW = (3 * d); val maxW = (18 * d)
        val beamW = baseW + (maxW - baseW) * clampedProg
        val endR = (beamW * 0.5f).coerceAtLeast(4 * d)

        // ── Color computation ──
        val (dispR, dispG, dispB) = if (longAchieved) {
            Triple(
                min((r * 0.3f + 220f).toInt(), 255),
                min((g * 0.3f + 200f).toInt(), 255),
                min((b * 0.3f + 140f).toInt(), 255)
            )
        } else {
            Triple(r, g, b)
        }

        // ── Burst ring ──
        val burstElapsed = System.currentTimeMillis() - burstStartTime
        if (longAchieved && burstElapsed < BURST_DURATION_MS) {
            val t = burstElapsed.toFloat() / BURST_DURATION_MS
            val burstR = endR + (t * 60f * d)
            val burstAlpha = ((1f - t) * 160).toInt()
            val burstWidth = (3f * d * (1f - t * 0.4f))
            burstPaint.strokeWidth = burstWidth
            burstPaint.color = Color.argb(burstAlpha, dispR, dispG, dispB)
            canvas.drawCircle(fingerX, fingerY, burstR, burstPaint)
            invalidate()
        }

        // ── End circle ──
        val endAlpha = if (longAchieved) 255 else (200 + (55 * holdProgress)).toInt()
        endPaint.color = Color.argb(endAlpha, dispR, dispG, dispB)
        canvas.drawCircle(fingerX, fingerY, endR, endPaint)

        // ── Success ring ──
        if (longAchieved) {
            val successR = endR + 4f * d
            ringPaint.strokeWidth = 2.5f * d
            ringPaint.color = Color.argb(200, dispR, dispG, dispB)
            canvas.drawCircle(fingerX, fingerY, successR, ringPaint)
        }

        // ── Beam line ──
        if (clampedProg >= 0.01f) {
            val opacityBoost = if (longAchieved) 1f else 0f
            val alpha = (140 + 60 * clampedProg + 50 * opacityBoost).toInt().coerceIn(0, 255)
            beamPaint.strokeWidth = beamW
            beamPaint.color = Color.argb(alpha, dispR, dispG, dispB)
            canvas.drawLine(startX, startY, fingerX, fingerY, beamPaint)
        }

        // ── Charging ring ──
        if (holdProgress > 0f && holdProgress < 1f && !longAchieved) {
            val ringR = endR + 5 * d
            ringPaint.strokeWidth = 2.5f * d
            ringPaint.color = Color.argb(60, r, g, b)
            canvas.drawCircle(fingerX, fingerY, ringR, ringPaint)
            ringPaint.color = Color.argb(200, r, g, b)
            canvas.drawArc(
                RectF(fingerX - ringR, fingerY - ringR, fingerX + ringR, fingerY + ringR),
                -90f, 360f * holdProgress, false, ringPaint
            )
        }
    }

    private fun drawAppGrid(canvas: Canvas) {
        val gap = (8f * d)
        val totalW = gridCols * cellW + (gridCols - 1) * gap
        val totalH = gridRows * cellH + (gridRows - 1) * gap

        // Draw semi-transparent background for the grid
        val bgAlpha = if (selectedGridIndex >= 0) 180 else 120
        gridBgPaint.color = Color.argb(bgAlpha, 20, 20, 35)
        canvas.drawRoundRect(
            gridOriginX - gap, gridOriginY - gap,
            gridOriginX + totalW + gap, gridOriginY + totalH + gap,
            12f * d, 12f * d, gridBgPaint
        )

        // Draw each cell
        for (i in gridItems.indices) {
            val row = i / gridCols
            val col = i % gridCols
            val cx = gridOriginX + col * (cellW + gap) + cellW / 2f
            val cy = gridOriginY + row * (cellH + gap) + cellH / 2f
            val isSelected = i == selectedGridIndex

            // Cell background
            val cellBg = RectF(cx - cellW / 2f, cy - cellH / 2f, cx + cellW / 2f, cy + cellH / 2f)
            if (isSelected) {
                gridBgPaint.color = Color.argb(100, r, g, b)
                canvas.drawRoundRect(cellBg, 8f * d, 8f * d, gridBgPaint)
                gridBorderPaint.strokeWidth = 2f * d
                gridBorderPaint.color = Color.argb(200, r, g, b)
                canvas.drawRoundRect(cellBg, 8f * d, 8f * d, gridBorderPaint)
            } else {
                gridBgPaint.color = Color.argb(40, 255, 255, 255)
                canvas.drawRoundRect(cellBg, 8f * d, 8f * d, gridBgPaint)
            }

            // App icon
            val icon = gridItems[i].icon
            val iconSize = (28f * d).toInt()
            val iconLeft = (cx - iconSize / 2f).toInt()
            val iconTop = (cy - iconSize / 2f - 6f * d).toInt()
            icon.setBounds(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            icon.alpha = if (isSelected) 255 else 180
            icon.draw(canvas)

            // App label
            val label = if (gridItems[i].label.length > 8)
                gridItems[i].label.take(7) + "…" else gridItems[i].label
            labelPaint.textSize = 9f * d
            labelPaint.color = if (isSelected) Color.argb(255, r, g, b)
                else Color.argb(180, 220, 220, 220)
            canvas.drawText(label, cx, cy + 16f * d, labelPaint)
        }


    }
}
