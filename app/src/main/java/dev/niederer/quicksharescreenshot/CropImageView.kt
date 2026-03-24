package dev.niederer.quicksharescreenshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.io.File
import java.io.FileOutputStream

/**
 * Custom crop view that displays an image with no initial selection.
 * The user drags to draw a crop rectangle, then can resize/move/redraw it.
 * Optimized for e-ink displays (high contrast, no animations).
 */
class CropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // --- Image state ---
    private var bitmap: Bitmap? = null
    private val imageMatrix = Matrix()
    private val inverseMatrix = Matrix()
    private val imageRect = RectF()

    // --- Crop selection state ---
    private var cropRect: RectF? = null
    private var selectionFinalized = false

    // --- Touch interaction state ---
    private enum class TouchMode { NONE, DRAWING, MOVING, RESIZING }
    private var touchMode = TouchMode.NONE

    // DRAWING mode: anchor point
    private var drawStartX = 0f
    private var drawStartY = 0f

    // MOVING mode: offset from touch to cropRect top-left
    private var moveOffsetX = 0f
    private var moveOffsetY = 0f

    // RESIZING mode: which handle is active
    private enum class Handle {
        TOP_LEFT, TOP, TOP_RIGHT,
        LEFT, RIGHT,
        BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT
    }
    private var activeHandle: Handle? = null

    // --- Listener for selection events ---
    var onSelectionFinalized: (() -> Unit)? = null

    // --- Minimum crop size (20dp) ---
    private val minCropSize: Float = 20f * resources.displayMetrics.density

    // --- Handle hit radius (24dp) and draw size (10dp) ---
    private val handleHitRadius: Float = 24f * resources.displayMetrics.density
    private val handleDrawSize: Float = 10f * resources.displayMetrics.density

    // --- Paint objects (created once, reused) ---
    private val dimPaint = Paint().apply {
        color = Color.argb(150, 255, 255, 255)
        style = Paint.Style.FILL
    }

    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        style = Paint.Style.STROKE
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    init {
        val density = resources.displayMetrics.density
        framePaint.strokeWidth = 3f * density
        gridPaint.strokeWidth = 1.5f * density
    }

    // ======================================================================
    // Public API
    // ======================================================================

    /**
     * Load a bitmap from a file path and reset the selection.
     */
    fun loadImage(filePath: String) {
        bitmap = BitmapFactory.decodeFile(filePath)
        cropRect = null
        selectionFinalized = false
        requestLayout()
        invalidate()
    }

    /**
     * Returns true if a valid crop selection exists.
     */
    fun hasCropSelection(): Boolean {
        val crop = cropRect
        return crop != null && selectionFinalized
                && crop.width() >= minCropSize && crop.height() >= minCropSize
    }

    /**
     * Crop the bitmap to the current selection and save to the given file.
     * If no selection exists, saves the full image.
     *
     * @return the absolute path of the saved file, or null on failure.
     */
    fun cropAndSave(
        destFile: File,
        format: Bitmap.CompressFormat,
        quality: Int
    ): String? {
        val bmp = bitmap ?: return null

        val croppedBitmap = if (hasCropSelection()) {
            val bitmapCropRect = RectF(cropRect!!)
            inverseMatrix.mapRect(bitmapCropRect)

            val left = bitmapCropRect.left.toInt().coerceIn(0, bmp.width - 1)
            val top = bitmapCropRect.top.toInt().coerceIn(0, bmp.height - 1)
            val right = bitmapCropRect.right.toInt().coerceIn(left + 1, bmp.width)
            val bottom = bitmapCropRect.bottom.toInt().coerceIn(top + 1, bmp.height)

            Bitmap.createBitmap(bmp, left, top, right - left, bottom - top)
        } else {
            bmp
        }

        return try {
            FileOutputStream(destFile).use { fos ->
                croppedBitmap.compress(format, quality, fos)
            }
            if (croppedBitmap !== bmp) {
                croppedBitmap.recycle()
            }
            destFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Clear the current crop selection.
     */
    fun clearSelection() {
        cropRect = null
        selectionFinalized = false
        touchMode = TouchMode.NONE
        activeHandle = null
        invalidate()
    }

    // ======================================================================
    // Layout
    // ======================================================================

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeImageMatrix()
    }

    private fun computeImageMatrix() {
        val bmp = bitmap ?: return
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw == 0f || vh == 0f) return

        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()

        val scale = minOf(vw / bw, vh / bh)
        val dx = (vw - bw * scale) / 2f
        val dy = (vh - bh * scale) / 2f

        imageMatrix.reset()
        imageMatrix.postScale(scale, scale)
        imageMatrix.postTranslate(dx, dy)

        imageRect.set(0f, 0f, bw, bh)
        imageMatrix.mapRect(imageRect)

        imageMatrix.invert(inverseMatrix)
    }

    // ======================================================================
    // Drawing
    // ======================================================================

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bitmap ?: return

        // 1. Draw the image
        canvas.drawBitmap(bmp, imageMatrix, null)

        // 2. Draw crop overlay if selection exists
        val crop = cropRect
        if (crop != null && crop.width() > 0 && crop.height() > 0) {
            drawDimOverlay(canvas, crop)
            drawCropFrame(canvas, crop)
            drawGridLines(canvas, crop)
            if (selectionFinalized) {
                drawHandles(canvas, crop)
            }
        }
    }

    private fun drawDimOverlay(canvas: Canvas, crop: RectF) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Top strip
        canvas.drawRect(0f, 0f, w, crop.top, dimPaint)
        // Bottom strip
        canvas.drawRect(0f, crop.bottom, w, h, dimPaint)
        // Left strip
        canvas.drawRect(0f, crop.top, crop.left, crop.bottom, dimPaint)
        // Right strip
        canvas.drawRect(crop.right, crop.top, w, crop.bottom, dimPaint)
    }

    private fun drawCropFrame(canvas: Canvas, crop: RectF) {
        canvas.drawRect(crop, framePaint)
    }

    private fun drawGridLines(canvas: Canvas, crop: RectF) {
        val thirdW = crop.width() / 3f
        val thirdH = crop.height() / 3f

        // Vertical lines
        canvas.drawLine(crop.left + thirdW, crop.top, crop.left + thirdW, crop.bottom, gridPaint)
        canvas.drawLine(crop.left + 2 * thirdW, crop.top, crop.left + 2 * thirdW, crop.bottom, gridPaint)

        // Horizontal lines
        canvas.drawLine(crop.left, crop.top + thirdH, crop.right, crop.top + thirdH, gridPaint)
        canvas.drawLine(crop.left, crop.top + 2 * thirdH, crop.right, crop.top + 2 * thirdH, gridPaint)
    }

    private fun drawHandles(canvas: Canvas, crop: RectF) {
        val half = handleDrawSize / 2f
        val midX = crop.centerX()
        val midY = crop.centerY()

        val points = listOf(
            crop.left to crop.top,
            midX to crop.top,
            crop.right to crop.top,
            crop.left to midY,
            crop.right to midY,
            crop.left to crop.bottom,
            midX to crop.bottom,
            crop.right to crop.bottom
        )

        for ((x, y) in points) {
            canvas.drawRect(x - half, y - half, x + half, y + half, handlePaint)
        }
    }

    // ======================================================================
    // Touch handling
    // ======================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(imageRect.left, imageRect.right)
        val y = event.y.coerceIn(imageRect.top, imageRect.bottom)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> handleDown(x, y, event.x, event.y)
            MotionEvent.ACTION_MOVE -> handleMove(x, y)
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> handleUp()
        }
        return true
    }

    private fun handleDown(x: Float, y: Float, rawX: Float, rawY: Float) {
        val crop = cropRect

        if (crop != null && selectionFinalized) {
            // Check resize handles first
            val handle = hitTestHandle(rawX, rawY, crop)
            if (handle != null) {
                touchMode = TouchMode.RESIZING
                activeHandle = handle
                return
            }

            // Check if inside crop rect -> move
            if (crop.contains(rawX, rawY)) {
                touchMode = TouchMode.MOVING
                moveOffsetX = rawX - crop.left
                moveOffsetY = rawY - crop.top
                return
            }

            // Outside -> clear and start new
            cropRect = null
            selectionFinalized = false
        }

        // Start drawing a new rectangle
        touchMode = TouchMode.DRAWING
        drawStartX = x
        drawStartY = y
        cropRect = RectF(x, y, x, y)
        invalidate()
    }

    private fun hitTestHandle(x: Float, y: Float, crop: RectF): Handle? {
        val midX = crop.centerX()
        val midY = crop.centerY()
        val r = handleHitRadius

        data class HandleDef(val hx: Float, val hy: Float, val handle: Handle)

        val handles = listOf(
            HandleDef(crop.left, crop.top, Handle.TOP_LEFT),
            HandleDef(crop.right, crop.top, Handle.TOP_RIGHT),
            HandleDef(crop.left, crop.bottom, Handle.BOTTOM_LEFT),
            HandleDef(crop.right, crop.bottom, Handle.BOTTOM_RIGHT),
            HandleDef(midX, crop.top, Handle.TOP),
            HandleDef(midX, crop.bottom, Handle.BOTTOM),
            HandleDef(crop.left, midY, Handle.LEFT),
            HandleDef(crop.right, midY, Handle.RIGHT),
        )

        for (h in handles) {
            if (kotlin.math.abs(x - h.hx) <= r && kotlin.math.abs(y - h.hy) <= r) {
                return h.handle
            }
        }
        return null
    }

    private fun handleMove(x: Float, y: Float) {
        when (touchMode) {
            TouchMode.DRAWING -> {
                cropRect = RectF(
                    minOf(drawStartX, x), minOf(drawStartY, y),
                    maxOf(drawStartX, x), maxOf(drawStartY, y)
                )
                invalidate()
            }
            TouchMode.MOVING -> {
                val crop = cropRect ?: return
                val newLeft = (x - moveOffsetX)
                    .coerceIn(imageRect.left, imageRect.right - crop.width())
                val newTop = (y - moveOffsetY)
                    .coerceIn(imageRect.top, imageRect.bottom - crop.height())
                crop.offsetTo(newLeft, newTop)
                invalidate()
            }
            TouchMode.RESIZING -> {
                resizeByHandle(x, y)
                invalidate()
            }
            TouchMode.NONE -> { /* ignore */ }
        }
    }

    private fun resizeByHandle(x: Float, y: Float) {
        val crop = cropRect ?: return

        when (activeHandle) {
            Handle.TOP_LEFT -> {
                crop.left = x.coerceAtMost(crop.right - minCropSize)
                crop.top = y.coerceAtMost(crop.bottom - minCropSize)
            }
            Handle.TOP -> {
                crop.top = y.coerceAtMost(crop.bottom - minCropSize)
            }
            Handle.TOP_RIGHT -> {
                crop.right = x.coerceAtLeast(crop.left + minCropSize)
                crop.top = y.coerceAtMost(crop.bottom - minCropSize)
            }
            Handle.LEFT -> {
                crop.left = x.coerceAtMost(crop.right - minCropSize)
            }
            Handle.RIGHT -> {
                crop.right = x.coerceAtLeast(crop.left + minCropSize)
            }
            Handle.BOTTOM_LEFT -> {
                crop.left = x.coerceAtMost(crop.right - minCropSize)
                crop.bottom = y.coerceAtLeast(crop.top + minCropSize)
            }
            Handle.BOTTOM -> {
                crop.bottom = y.coerceAtLeast(crop.top + minCropSize)
            }
            Handle.BOTTOM_RIGHT -> {
                crop.right = x.coerceAtLeast(crop.left + minCropSize)
                crop.bottom = y.coerceAtLeast(crop.top + minCropSize)
            }
            null -> { /* ignore */ }
        }

        // Clamp to image bounds
        crop.left = crop.left.coerceAtLeast(imageRect.left)
        crop.top = crop.top.coerceAtLeast(imageRect.top)
        crop.right = crop.right.coerceAtMost(imageRect.right)
        crop.bottom = crop.bottom.coerceAtMost(imageRect.bottom)
    }

    private fun handleUp() {
        if (touchMode == TouchMode.DRAWING) {
            val crop = cropRect
            if (crop == null || crop.width() < minCropSize || crop.height() < minCropSize) {
                cropRect = null
                selectionFinalized = false
            } else {
                selectionFinalized = true
                onSelectionFinalized?.invoke()
            }
        }
        touchMode = TouchMode.NONE
        activeHandle = null
        invalidate()
    }
}
