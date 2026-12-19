package com.example.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class BengaluruBaseLayer(
    val bitmap: Bitmap,
    val worldMinX: Float,
    val worldMaxZ: Float,
    val pxPerMeter: Float
)

object BengaluruMapRenderer {
    // Palette: clean realistic daytime cartography
    private const val COLOR_LAND = 0xFFECE9E1.toInt()
    private const val COLOR_PARK_FILL = 0xFFCFE3C7.toInt()
    private const val COLOR_PARK_BORDER = 0xFFB8D1AF.toInt()
    private const val COLOR_WATER_FILL = 0xFFC1DCEB.toInt()
    private const val COLOR_WATER_BORDER = 0xFFA3C7DE.toInt()
    private const val COLOR_BUILDING_FILL = 0xFFDDD9D0.toInt()
    private const val COLOR_BUILDING_BORDER = 0xFFC9C4BA.toInt()
    private const val COLOR_RAIL = 0xFF9C9890.toInt()
    private const val COLOR_ROAD_CASING = 0xFFCECAC0.toInt()
    private const val COLOR_ROAD_MAJOR = 0xFFFFFFFF.toInt()
    private const val COLOR_ROAD_MINOR = 0xFFF7F5F0.toInt()
    private const val COLOR_ROAD_HIGHWAY = 0xFFFFF1CE.toInt()

    val AmberAccent = Color(0xFFFFB400)
    val RouteBlue = Color(0xFF2563EB)
    val RouteBlueCasing = Color(0xFF1E3A8A)
    val SafeGreen = Color(0xFF4CC36A)

    fun buildBaseLayer(data: BengaluruMapData): BengaluruBaseLayer {
        // Core Bengaluru bounds (meters around MG Road anchor)
        val worldMinX = -4100f
        val worldMaxX = 3650f
        val worldMinZ = -3550f
        val worldMaxZ = 3450f
        val pxPerMeter = 0.30f // 2325 x 2100 RGB_565 (~9.7 MB)

        val bmpW = ((worldMaxX - worldMinX) * pxPerMeter).toInt().coerceAtLeast(512)
        val bmpH = ((worldMaxZ - worldMinZ) * pxPerMeter).toInt().coerceAtLeast(512)
        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_LAND)

        fun bx(wx: Float): Float = (wx - worldMinX) * pxPerMeter
        fun by(wz: Float): Float = (worldMaxZ - wz) * pxPerMeter

        val path = Path()
        fun fillPolygon(pts: FloatArray, fillPaint: Paint, strokePaint: Paint?) {
            if (pts.size < 6) return
            path.reset()
            path.moveTo(bx(pts[0]), by(pts[1]))
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(bx(pts[i]), by(pts[i + 1]))
                i += 2
            }
            path.close()
            canvas.drawPath(path, fillPaint)
            if (strokePaint != null) canvas.drawPath(path, strokePaint)
        }

        // 1. Parks
        val parkFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = COLOR_PARK_FILL
        }
        val parkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_PARK_BORDER
        }
        for (p in data.parks) {
            fillPolygon(p.points, parkFill, parkStroke)
        }

        // 2. Water polygons & waterways
        val waterFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = COLOR_WATER_FILL
        }
        val waterStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = COLOR_WATER_BORDER
        }
        for (w in data.waters) {
            fillPolygon(w.points, waterFill, waterStroke)
        }
        val streamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = COLOR_WATER_FILL
        }
        for (ww in data.waterways) {
            if (ww.size < 4) continue
            path.reset()
            path.moveTo(bx(ww[0]), by(ww[1]))
            var i = 2
            while (i + 1 < ww.size) {
                path.lineTo(bx(ww[i]), by(ww[i + 1]))
                i += 2
            }
            canvas.drawPath(path, streamPaint)
        }

        // 3. Buildings
        val bldgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = COLOR_BUILDING_FILL
        }
        val bldgStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = COLOR_BUILDING_BORDER
        }
        for (b in data.buildings) {
            fillPolygon(b, bldgFill, bldgStroke)
        }

        // 4. Rail & Metro
        val railPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = COLOR_RAIL
            pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
        }
        for (r in data.rails) {
            val pts = r.points
            if (pts.size < 4) continue
            path.reset()
            path.moveTo(bx(pts[0]), by(pts[1]))
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(bx(pts[i]), by(pts[i + 1]))
                i += 2
            }
            canvas.drawPath(path, railPaint)
        }

        // 5. Road casing pass then road fill pass
        val casingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = COLOR_ROAD_CASING
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        fun roadPx(r: OsmRoad): Float = when (r.roadClass) {
            OsmRoadClass.MOTORWAY -> 5.6f
            OsmRoadClass.TRUNK -> 5.0f
            OsmRoadClass.PRIMARY -> 4.3f
            OsmRoadClass.SECONDARY -> 3.6f
            OsmRoadClass.TERTIARY -> 2.9f
            OsmRoadClass.RESIDENTIAL -> 2.1f
            OsmRoadClass.SERVICE -> 1.4f
        }

        for (r in data.roads) {
            val pts = r.points
            if (pts.size < 4) continue
            path.reset()
            path.moveTo(bx(pts[0]), by(pts[1]))
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(bx(pts[i]), by(pts[i + 1]))
                i += 2
            }
            casingPaint.strokeWidth = roadPx(r) + 1.5f
            canvas.drawPath(path, casingPaint)
        }

        for (r in data.roads) {
            val pts = r.points
            if (pts.size < 4) continue
            path.reset()
            path.moveTo(bx(pts[0]), by(pts[1]))
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(bx(pts[i]), by(pts[i + 1]))
                i += 2
            }
            fillPaint.color = when (r.roadClass) {
                OsmRoadClass.MOTORWAY, OsmRoadClass.TRUNK -> COLOR_ROAD_HIGHWAY
                OsmRoadClass.PRIMARY, OsmRoadClass.SECONDARY -> COLOR_ROAD_MAJOR
                else -> COLOR_ROAD_MINOR
            }
            fillPaint.strokeWidth = roadPx(r)
            canvas.drawPath(path, fillPaint)
        }

        return BengaluruBaseLayer(
            bitmap = bitmap,
            worldMinX = worldMinX,
            worldMaxZ = worldMaxZ,
            pxPerMeter = pxPerMeter
        )
    }

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2B2F36.toInt()
        textSize = 23f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val labelHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xEEFFFFFF.toInt()
        textSize = 23f
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val smallHudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF14161A.toInt()
        textSize = 20f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val smallHudLightHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6FFFFFF.toInt()
        textSize = 20f
        style = Paint.Style.STROKE
        strokeWidth = 4f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    /**
     * Draws cached Bengaluru static bitmap into any DrawScope using either north-up (yawRad = 0)
     * or heading-up rotated minimap view centered at worldCenter (wx, wz).
     */
    fun DrawScope.drawCachedBaseLayer(
        layer: BengaluruBaseLayer,
        centerWorldX: Float,
        centerWorldZ: Float,
        pixelsPerMeter: Float,
        rotationDegClockwise: Float = 0f
    ) {
        drawRect(Color(COLOR_LAND))
        val screenCx = size.width * 0.5f
        val screenCy = size.height * 0.5f
        val bmpCenterPixelX = (centerWorldX - layer.worldMinX) * layer.pxPerMeter
        val bmpCenterPixelY = (layer.worldMaxZ - centerWorldZ) * layer.pxPerMeter
        val bmpScale = pixelsPerMeter / layer.pxPerMeter

        val matrix = Matrix().apply {
            postTranslate(-bmpCenterPixelX, -bmpCenterPixelY)
            postScale(bmpScale, bmpScale)
            if (rotationDegClockwise != 0f) {
                postRotate(rotationDegClockwise)
            }
            postTranslate(screenCx, screenCy)
        }
        drawContext.canvas.nativeCanvas.drawBitmap(layer.bitmap, matrix, bitmapPaint)
    }

    /**
     * High-detail vector road overlay drawn strictly inside visible viewport bounds when zoomed in.
     */
    fun DrawScope.drawVectorRoadsInBounds(
        data: BengaluruMapData,
        viewMinX: Float,
        viewMinZ: Float,
        viewMaxX: Float,
        viewMaxZ: Float,
        pixelsPerMeter: Float,
        toScreen: (Float, Float) -> Offset
    ) {
        val path = ComposePath()
        for (r in data.roads) {
            if (!r.intersects(viewMinX, viewMinZ, viewMaxX, viewMaxZ)) continue
            if (pixelsPerMeter < 0.5f && r.roadClass == OsmRoadClass.SERVICE) continue
            val pts = r.points
            if (pts.size < 4) continue
            path.reset()
            val p0 = toScreen(pts[0], pts[1])
            path.moveTo(p0.x, p0.y)
            var i = 2
            while (i + 1 < pts.size) {
                val pt = toScreen(pts[i], pts[i + 1])
                path.lineTo(pt.x, pt.y)
                i += 2
            }
            val wPx = (r.widthMeters * pixelsPerMeter * 0.72f).coerceIn(2.5f, 18f)
            drawPath(
                path = path,
                color = Color(COLOR_ROAD_CASING),
                style = Stroke(width = wPx + 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        for (r in data.roads) {
            if (!r.intersects(viewMinX, viewMinZ, viewMaxX, viewMaxZ)) continue
            if (pixelsPerMeter < 0.5f && r.roadClass == OsmRoadClass.SERVICE) continue
            val pts = r.points
            if (pts.size < 4) continue
            path.reset()
            val p0 = toScreen(pts[0], pts[1])
            path.moveTo(p0.x, p0.y)
            var i = 2
            while (i + 1 < pts.size) {
                val pt = toScreen(pts[i], pts[i + 1])
                path.lineTo(pt.x, pt.y)
                i += 2
            }
            val wPx = (r.widthMeters * pixelsPerMeter * 0.72f).coerceIn(2.5f, 18f)
            val fillCol = when (r.roadClass) {
                OsmRoadClass.MOTORWAY, OsmRoadClass.TRUNK -> Color(COLOR_ROAD_HIGHWAY)
                OsmRoadClass.PRIMARY, OsmRoadClass.SECONDARY -> Color(COLOR_ROAD_MAJOR)
                else -> Color(COLOR_ROAD_MINOR)
            }
            drawPath(
                path = path,
                color = fillCol,
                style = Stroke(width = wPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    fun DrawScope.drawZoomedStreetLabels(
        data: BengaluruMapData,
        viewMinX: Float,
        viewMinZ: Float,
        viewMaxX: Float,
        viewMaxZ: Float,
        pixelsPerMeter: Float,
        toScreen: (Float, Float) -> Offset
    ) {
        if (pixelsPerMeter < 0.34f) return
        val seenNames = HashSet<String>(32)
        val placedCells = HashSet<Long>(32)
        val nc = drawContext.canvas.nativeCanvas
        val minOrder = if (pixelsPerMeter >= 0.75f) OsmRoadClass.TERTIARY.zOrder else OsmRoadClass.SECONDARY.zOrder

        for (r in data.roads) {
            if (r.roadClass.zOrder < minOrder || r.name.isBlank()) continue
            if (!r.intersects(viewMinX, viewMinZ, viewMaxX, viewMaxZ)) continue
            if (!seenNames.add(r.name)) continue
            val pts = r.points
            if (pts.size < 4) continue
            val midIdx = (pts.size / 4) * 2
            val mx = pts[midIdx.coerceIn(0, pts.size - 2)]
            val mz = pts[(midIdx + 1).coerceIn(1, pts.size - 1)]
            val sp = toScreen(mx, mz)
            if (sp.x !in 40f..(size.width - 40f) || sp.y !in 30f..(size.height - 30f)) continue
            val cellKey = ((sp.x / 130f).toInt().toLong() shl 16) or ((sp.y / 44f).toInt().toLong() and 0xFFFFL)
            if (!placedCells.add(cellKey)) continue

            nc.drawText(r.name, sp.x, sp.y, labelHaloPaint)
            nc.drawText(r.name, sp.x, sp.y, labelTextPaint)
            if (seenNames.size >= 18) break
        }
    }

    fun DrawScope.drawActiveGpsRoute(
        waypoints: List<Pair<Float, Float>>,
        toScreen: (Float, Float) -> Offset
    ) {
        if (waypoints.size < 2) return
        val path = ComposePath()
        val p0 = toScreen(waypoints[0].first, waypoints[0].second)
        path.moveTo(p0.x, p0.y)
        for (i in 1 until waypoints.size) {
            val pt = toScreen(waypoints[i].first, waypoints[i].second)
            path.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = path,
            color = RouteBlueCasing.copy(alpha = 0.45f),
            style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = RouteBlue,
            style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    fun DrawScope.drawCarChevron(
        center: Offset,
        headingClockwiseRad: Float,
        sizeScale: Float = 1f
    ) {
        // Accuracy ring
        drawCircle(
            color = AmberAccent.copy(alpha = 0.16f),
            radius = 22f * sizeScale,
            center = center
        )
        drawCircle(
            color = AmberAccent.copy(alpha = 0.40f),
            radius = 22f * sizeScale,
            center = center,
            style = Stroke(width = 1.4f)
        )

        val fx = sin(headingClockwiseRad)
        val fy = -cos(headingClockwiseRad)
        val rx = cos(headingClockwiseRad)
        val ry = sin(headingClockwiseRad)

        fun buildChevron(ox: Float, oy: Float, s: Float): ComposePath = ComposePath().apply {
            moveTo(center.x + ox + fx * 13f * s, center.y + oy + fy * 13f * s)
            lineTo(center.x + ox - fx * 8.5f * s - rx * 8.5f * s, center.y + oy - fy * 8.5f * s - ry * 8.5f * s)
            lineTo(center.x + ox - fx * 4.5f * s, center.y + oy - fy * 4.5f * s)
            lineTo(center.x + ox - fx * 8.5f * s + rx * 8.5f * s, center.y + oy - fy * 8.5f * s + ry * 8.5f * s)
            close()
        }

        // Soft drop shadow
        drawPath(buildChevron(1.5f, 2.2f, sizeScale), Color.Black.copy(alpha = 0.35f))
        val main = buildChevron(0f, 0f, sizeScale)
        drawPath(main, Color.White, style = Stroke(width = 3.2f * sizeScale, join = StrokeJoin.Round))
        drawPath(main, AmberAccent)
    }

    fun DrawScope.drawTargetOrEdgeArrow(
        targetScreen: Offset,
        marginPx: Float = 12f
    ) {
        val inView = targetScreen.x in marginPx..(size.width - marginPx) &&
            targetScreen.y in marginPx..(size.height - marginPx)

        if (inView) {
            // Crisp amber flag/target pin
            drawCircle(Color.Black.copy(alpha = 0.30f), radius = 9.5f, center = Offset(targetScreen.x + 1f, targetScreen.y + 1.5f))
            drawCircle(Color.White, radius = 8.5f, center = targetScreen)
            drawCircle(AmberAccent, radius = 6f, center = targetScreen)
        } else {
            // Clamp to viewport edge with directional arrow
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val dx = targetScreen.x - cx
            val dy = targetScreen.y - cy
            val ang = atan2(dy, dx)
            val halfW = (cx - marginPx).coerceAtLeast(8f)
            val halfH = (cy - marginPx).coerceAtLeast(8f)
            val sx = if (kotlin.math.abs(dx) > 1e-4f) halfW / kotlin.math.abs(dx) else Float.POSITIVE_INFINITY
            val sy = if (kotlin.math.abs(dy) > 1e-4f) halfH / kotlin.math.abs(dy) else Float.POSITIVE_INFINITY
            val t = min(sx, sy).coerceAtMost(1f)
            val ex = cx + dx * t
            val ey = cy + dy * t

            val fx = cos(ang)
            val fy = sin(ang)
            val rx = -fy
            val ry = fx
            val arrow = ComposePath().apply {
                moveTo(ex + fx * 6f, ey + fy * 6f)
                lineTo(ex - fx * 6f - rx * 5f, ey - fy * 6f - ry * 5f)
                lineTo(ex - fx * 6f + rx * 5f, ey - fy * 6f + ry * 5f)
                close()
            }
            drawPath(arrow, Color.White, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
            drawPath(arrow, AmberAccent)
        }
    }

    fun DrawScope.drawScaleBarAndNorth(
        pixelsPerMeter: Float,
        northAngleRad: Float = 0f,
        bottomLeftPaddingPx: Float = 14f,
        topRightPaddingPx: Float = 16f,
        compact: Boolean = false
    ) {
        val (barPx, label) = BengaluruGeoProjection.pickNiceScaleBarMeters(
            pixelsPerMeter = pixelsPerMeter,
            maxWidthPx = if (compact) size.width * 0.36f else 150f
        )
        val y = size.height - bottomLeftPaddingPx
        val x0 = bottomLeftPaddingPx
        val x1 = x0 + barPx
        drawLine(Color(0xFF14161A), Offset(x0, y), Offset(x1, y), strokeWidth = 2.5f)
        drawLine(Color(0xFF14161A), Offset(x0, y - 4f), Offset(x0, y + 1f), strokeWidth = 2f)
        drawLine(Color(0xFF14161A), Offset(x1, y - 4f), Offset(x1, y + 1f), strokeWidth = 2f)

        val nc = drawContext.canvas.nativeCanvas
        val textX = (x0 + x1) * 0.5f
        val textY = y - 6f
        nc.drawText(label, textX, textY, smallHudLightHalo)
        nc.drawText(label, textX, textY, smallHudPaint)

        // Subtle north indicator
        val nx = size.width - topRightPaddingPx
        val ny = topRightPaddingPx + 4f
        drawCircle(Color(0xCCFFFFFF), radius = if (compact) 9f else 12f, center = Offset(nx, ny))
        drawCircle(Color(0x5514161A), radius = if (compact) 9f else 12f, center = Offset(nx, ny), style = Stroke(1f))
        val tipX = nx + sin(northAngleRad) * (if (compact) 7f else 9f)
        val tipY = ny - cos(northAngleRad) * (if (compact) 7f else 9f)
        drawLine(AmberAccent, Offset(nx, ny), Offset(tipX, tipY), strokeWidth = 2.2f, cap = StrokeCap.Round)
        nc.drawText("N", nx, ny + 5f, smallHudLightHalo)
        nc.drawText("N", nx, ny + 5f, smallHudPaint)
    }

    fun calculateZoomedNorthAngle(yawRad: Float): Float = -yawRad
    fun minWorld(a: Float, b: Float) = min(a, b)
    fun maxWorld(a: Float, b: Float) = max(a, b)
    fun dist2d(x0: Float, z0: Float, x1: Float, z1: Float) = hypot(x1 - x0, z1 - z0)
    fun radToDeg(rad: Float): Float = (rad * 180.0 / PI).toFloat()
}
