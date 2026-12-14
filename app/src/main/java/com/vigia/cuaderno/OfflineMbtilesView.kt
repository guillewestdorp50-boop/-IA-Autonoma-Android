package com.vigia.cuaderno

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ScaleGestureDetector
import java.io.File
import kotlin.math.*

/**
 * Offline raster MBTiles viewer. The MBTiles file is stored locally and never fetched
 * over the network. Tiles use the standard TMS row convention.
 */
class OfflineMbtilesView(context: Context) : View(context) {
    data class Coordinate(val latitude: Double, val longitude: Double)

    private var database: SQLiteDatabase? = null
    private var bounds = doubleArrayOf(-180.0, -85.0511, 180.0, 85.0511)
    private var minZoom = 0
    private var maxZoom = 18
    private var zoom = 3.0
    private var centerX = 0.5
    private var centerY = 0.5
    private var fitRequested = false
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var tileCache = android.util.LruCache<String, Bitmap>(48)
    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x9976A58A.toInt(); strokeWidth = 1.2f; style = Paint.Style.STROKE
    }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    var onMapTap: ((Coordinate) -> Unit)? = null
    var origin: Coordinate? = null
    var destination: Coordinate? = null

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoom = (zoom + ln(detector.scaleFactor) / ln(2.0)).coerceIn(minZoom.toDouble(), maxZoom.toDouble())
                invalidate()
                return true
            }
        })

    fun loadMbtiles(file: File) {
        database?.close()
        database = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        val meta = mutableMapOf<String, String>()
        database?.rawQuery("SELECT name,value FROM metadata", null)?.use { c ->
            while (c.moveToNext()) meta[c.getString(0)] = c.getString(1)
        }
        meta["bounds"]?.split(",")?.mapNotNull { it.trim().toDoubleOrNull() }?.takeIf { it.size == 4 }?.let {
            bounds = doubleArrayOf(it[0], it[1], it[2], it[3])
        }
        minZoom = meta["minzoom"]?.toIntOrNull() ?: 0
        maxZoom = meta["maxzoom"]?.toIntOrNull() ?: 18
        zoom = minZoom.toDouble().coerceAtLeast(1.0)
        fitRequested = true
        val midLon = (bounds[0] + bounds[2]) / 2.0
        val midLat = (bounds[1] + bounds[3]) / 2.0
        centerX = lonToX(midLon)
        centerY = latToY(midLat)
        tileCache.evictAll()
        invalidate()
    }

    fun closeMap() { database?.close(); database = null; tileCache.evictAll(); invalidate() }

    fun coordinateAt(x: Float, y: Float): Coordinate {
        val scale = 256.0 * 2.0.pow(zoom)
        val worldX = centerX * scale + (x - width / 2.0)
        val worldY = centerY * scale + (y - height / 2.0)
        val lon = worldX / scale * 360.0 - 180.0
        val n = Math.PI - 2.0 * Math.PI * worldY / scale
        val lat = Math.toDegrees(atan(sinh(n))).coerceIn(-85.0511, 85.0511)
        return Coordinate(lat, lon.coerceIn(-180.0, 180.0))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!fitRequested || w <= 0 || h <= 0) return
        val west = lonToX(bounds[0]); val east = lonToX(bounds[2])
        val north = latToY(bounds[3]); val south = latToY(bounds[1])
        val dx = (east - west).coerceAtLeast(1e-9)
        val dy = (south - north).coerceAtLeast(1e-9)
        val zx = ln(w / (256.0 * dx)) / ln(2.0)
        val zy = ln(h / (256.0 * dy)) / ln(2.0)
        zoom = min(zx, zy).coerceIn(minZoom.toDouble(), maxZoom.toDouble())
        centerX = (west + east) / 2.0
        centerY = (north + south) / 2.0
        fitRequested = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(0xFF202923.toInt())
        val db = database ?: run {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE6E1D1.toInt(); textSize = 16f }
            canvas.drawText("Cargá una carta topográfica MBTiles", 18f, height / 2f, p)
            canvas.drawText("Guardada en el teléfono para usar sin internet", 18f, height / 2f + 26f, p)
            return
        }
        val scale = 256.0 * 2.0.pow(zoom)
        val left = centerX * scale - width / 2.0
        val top = centerY * scale - height / 2.0
        val right = left + width
        val bottom = top + height
        val z = zoom.roundToInt().coerceIn(minZoom, maxZoom)
        val tileSize = 256.0
        val factor = 2.0.pow(zoom - z)
        val firstX = floor(left / (tileSize * factor)).toInt()
        val lastX = floor(right / (tileSize * factor)).toInt()
        val firstY = floor(top / (tileSize * factor)).toInt()
        val lastY = floor(bottom / (tileSize * factor)).toInt()
        val count = 1 shl z
        for (ty in firstY..lastY) for (tx in firstX..lastX) {
            if (ty !in 0 until count) continue
            val wrappedX = ((tx % count) + count) % count
            val tmsY = count - 1 - ty
            val key = "$z/$wrappedX/$tmsY"
            val bitmap = tileCache.get(key) ?: runCatching {
                db.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=?",
                    arrayOf(z.toString(), wrappedX.toString(), tmsY.toString())).use { c ->
                    if (c.moveToFirst()) BitmapFactory.decodeByteArray(c.getBlob(0), 0, c.getBlob(0).size) else null
                }?.also { tileCache.put(key, it) }
            }.getOrNull()
            if (bitmap != null) {
                val x0 = (tx * tileSize * factor - left).toFloat()
                val y0 = (ty * tileSize * factor - top).toFloat()
                val size = (tileSize * factor).toFloat()
                canvas.drawBitmap(bitmap, null, RectF(x0, y0, x0 + size + 1, y0 + size + 1), tilePaint)
            }
        }
        drawGrid(canvas)
        drawMarker(canvas, origin, 0xFF65D68A.toInt(), "O")
        drawMarker(canvas, destination, 0xFFFFB45C.toInt(), "D")
    }

    private fun drawGrid(canvas: Canvas) {
        val step = when { zoom > 13 -> 0.002; zoom > 10 -> 0.01; zoom > 7 -> 0.05; else -> 0.25 }
        val nw = coordinateAt(0f, 0f); val se = coordinateAt(width.toFloat(), height.toFloat())
        var lat = floor(se.latitude / step) * step
        while (lat <= nw.latitude) {
            val y = project(lat, centerLongitude(), true)
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint); lat += step
        }
        var lon = ceil(nw.longitude / step) * step
        while (lon <= se.longitude) {
            val x = project(lon, centerLatitude(), false)
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint); lon += step
        }
    }

    private fun drawMarker(canvas: Canvas, point: Coordinate?, color: Int, label: String) {
        if (point == null) return
        val x = (lonToX(point.longitude) - centerX) * 256.0 * 2.0.pow(zoom) + width / 2.0
        val y = (latToY(point.latitude) - centerY) * 256.0 * 2.0.pow(zoom) + height / 2.0
        markerPaint.color = color
        canvas.drawCircle(x.toFloat(), y.toFloat(), 9f, markerPaint)
        markerPaint.color = 0xFF18211B.toInt(); markerPaint.textSize = 11f; markerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, x.toFloat(), y.toFloat() + 4f, markerPaint)
    }

    private fun project(value: Double, center: Double, latitude: Boolean): Float {
        val scale = 256.0 * 2.0.pow(zoom)
        val v = if (latitude) latToY(value) else lonToX(value)
        val c = if (latitude) centerY else centerX
        return ((v - c) * scale + if (latitude) height / 2.0 else width / 2.0).toFloat()
    }
    private fun centerLongitude() = centerX * 360.0 - 180.0
    private fun centerLatitude(): Double {
        val n = Math.PI - 2.0 * Math.PI * centerY
        return Math.toDegrees(atan(sinh(n)))
    }
    private fun lonToX(lon: Double) = (lon + 180.0) / 360.0
    private fun latToY(lat: Double): Double {
        val safe = lat.coerceIn(-85.0511, 85.0511)
        val sin = sin(Math.toRadians(safe))
        return 0.5 - ln((1 + sin) / (1 - sin)) / (4 * Math.PI)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; moved = false; return true }
            MotionEvent.ACTION_POINTER_DOWN -> return true
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && !scaleDetector.isInProgress) {
                    val dx = event.x - downX; val dy = event.y - downY
                    if (abs(dx) + abs(dy) > 4) moved = true
                    val scale = 256.0 * 2.0.pow(zoom)
                    centerX -= dx / scale; centerY -= dy / scale
                    downX = event.x; downY = event.y; invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!moved && !scaleDetector.isInProgress) onMapTap?.invoke(coordinateAt(event.x, event.y))
                performClick(); return true
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}
