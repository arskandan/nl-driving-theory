package nl.drivetheory

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ======================= Signs =======================

@Composable
fun SignView(sign: Sign, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        drawSign(sign, Offset((size.width - s) / 2f, (size.height - s) / 2f), s)
    }
}

private val textPaint = Paint().apply { isAntiAlias = true; textAlign = Paint.Align.CENTER }

fun DrawScope.drawSign(sign: Sign, topLeft: Offset, sz: Float) {
    val k = sz / 100f
    withTransform({
        translate(topLeft.x, topLeft.y)
        scale(k, k, pivot = Offset.Zero)
    }) {
        for (l in sign.layers) {
            when (l) {
                is Layer.Circle -> {
                    l.fill?.let { drawCircle(Color(it), l.r, Offset(l.cx, l.cy)) }
                    l.stroke?.let { drawCircle(Color(it), l.r, Offset(l.cx, l.cy), style = Stroke(width = l.sw)) }
                }
                is Layer.PathLayer -> {
                    l.fill?.let { drawPath(l.path, Color(it)) }
                    l.stroke?.let {
                        drawPath(
                            l.path, Color(it),
                            style = Stroke(
                                width = l.sw,
                                cap = if (l.roundCap) StrokeCap.Round else StrokeCap.Butt,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
                is Layer.Text -> drawIntoCanvas { c ->
                    textPaint.color = l.fill
                    textPaint.textSize = l.size
                    textPaint.typeface = if (l.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    val fm = textPaint.fontMetrics
                    c.nativeCanvas.drawText(l.text, l.x, l.y - (fm.ascent + fm.descent) / 2f, textPaint)
                }
            }
        }
    }
}

// ======================= Junction scenes =======================

private val GRASS = Color(0xFF9CCB7A)
private val ROAD = Color(0xFF5E6266)
private val PAVE = Color(0xFFCFCFCF)
private val MARK = Color(0xFFF4F4F4)
private val ME = Color(0xFF1F6FE0)
private val CAR_COLORS = listOf(Color(0xFFD9452B), Color(0xFF2E9E3E), Color(0xFF8E44AD), Color(0xFFE67E22))

private fun dirVec(d: String): Offset = when (d) {
    "N" -> Offset(0f, -1f)
    "S" -> Offset(0f, 1f)
    "E" -> Offset(1f, 0f)
    else -> Offset(-1f, 0f)
}

private fun rightOf(h: Offset) = Offset(-h.y, h.x)

private fun armAngle(d: String): Float = when (d) { // screen angle, y down
    "E" -> 0f; "S" -> 90f; "W" -> 180f; else -> -90f
}

private class Geo(val w: Float, kind: String) {
    val c = Offset(w / 2f, w / 2f)
    val h = w * 0.12f                       // half road width
    val lane = h * 0.5f                     // car lane offset from centre line
    val bikeLane = h * 0.88f
    val ringOuter = if (kind == "roundabout") h * 2.5f else 0f
    val ringInner = h * 1.25f
    val ringLane = (ringOuter + ringInner) / 2f
    val junctionEdge = if (kind == "roundabout") ringOuter else h
    val zebraD = junctionEdge + w * 0.055f
    val stopD = junctionEdge + w * 0.1f
    val startD = w * 0.62f
}

private fun bezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val a = 1 - t
    return p0 * (a * a) + p1 * (2 * a * t) + p2 * (t * t)
}

private fun lerp(a: Offset, b: Offset, t: Float) = a + (b - a) * t

private fun laneOffset(g: Geo, v: Vehicle) = if (v.type == "bike") g.bikeLane else g.lane

/** Position of a road user. phase: 0 = approaching (u 0..1 to stop line); 1 = crossing (u 0..1); 2 = gone. */
private fun position(g: Geo, kind: String, v: Vehicle, phase: Int, u: Float): Pair<Offset, Float>? {
    if (phase == 2) return null
    val inHead = dirVec(v.from) * -1f
    val off = laneOffset(g, v)

    if (v.type == "ped") {
        // crosses the arm it stands on, at the zebra distance
        val armDir = dirVec(v.from)
        val perp = rightOf(armDir)
        val base = g.c + armDir * g.zebraD
        val a = base + perp * (-(g.h + g.w * 0.05f))
        val b = base + perp * (g.h + g.w * 0.05f)
        return if (phase == 0) Pair(a, 0f) else Pair(lerp(a, b, u), 0f)
    }

    if (v.ring) {
        // already on the roundabout; drives anticlockwise (decreasing screen angle)
        val start = armAngle(v.from) + 25f
        var end = armAngle(v.to) + 12f
        val s0 = start
        if (phase == 0) {
            val a = s0 + 20f * (1 - u)
            return ringPos(g, a)
        }
        while (end >= s0) end -= 360f
        val split = 0.7f
        return if (u < split) ringPos(g, s0 + (end - s0) * (u / split))
        else {
            val outHead = dirVec(v.to)
            val p0 = g.c + outHead * g.ringOuter + rightOf(outHead) * off
            val p1 = g.c + outHead * (g.w * 0.65f) + rightOf(outHead) * off
            Pair(lerp(p0, p1, (u - split) / (1 - split)), angleOf(outHead))
        }
    }

    val inPoint = { d: Float -> g.c + dirVec(v.from) * d + rightOf(inHead) * off }
    if (phase == 0) {
        val e = 1 - (1 - u) * (1 - u)
        val d = g.startD + (g.stopD - g.startD) * e
        return Pair(inPoint(d), angleOf(inHead))
    }

    val outHead = dirVec(v.to)
    val outPoint = { d: Float -> g.c + outHead * d + rightOf(outHead) * off }

    if (kind == "roundabout") {
        val enterA = armAngle(v.from) - 12f
        var exitA = armAngle(v.to) + 12f
        while (exitA >= enterA) exitA -= 360f
        return when {
            u < 0.15f -> Pair(lerp(inPoint(g.stopD), inPoint(g.ringOuter), u / 0.15f), angleOf(inHead))
            u < 0.75f -> ringPos(g, enterA + (exitA - enterA) * ((u - 0.15f) / 0.6f))
            else -> Pair(lerp(outPoint(g.ringOuter), outPoint(g.w * 0.65f), (u - 0.75f) / 0.25f), angleOf(outHead))
        }
    }

    val p1 = inPoint(g.h)
    val p2 = outPoint(g.h)
    val straight = (inHead - outHead).getDistance() < 0.01f
    val ctrl = when {
        straight -> (p1 + p2) * 0.5f
        inHead.x == 0f -> Offset(p1.x, p2.y)
        else -> Offset(p2.x, p1.y)
    }
    return when {
        u < 0.15f -> Pair(lerp(inPoint(g.stopD), p1, u / 0.15f), angleOf(inHead))
        u < 0.6f -> {
            val t = (u - 0.15f) / 0.45f
            val p = bezier(p1, ctrl, p2, t)
            val q = bezier(p1, ctrl, p2, (t + 0.02f).coerceAtMost(1f))
            val ang = if (t >= 0.99f) angleOf(outHead) else Math.toDegrees(atan2((q.y - p.y).toDouble(), (q.x - p.x).toDouble())).toFloat()
            Pair(p, ang)
        }
        else -> Pair(lerp(p2, outPoint(g.w * 0.65f), (u - 0.6f) / 0.4f), angleOf(outHead))
    }
}

private fun angleOf(h: Offset) = Math.toDegrees(atan2(h.y.toDouble(), h.x.toDouble())).toFloat()

private fun ringPos(g: Geo, a: Float): Pair<Offset, Float> {
    val r = Math.toRadians(a.toDouble())
    val p = g.c + Offset((cos(r) * g.ringLane).toFloat(), (sin(r) * g.ringLane).toFloat())
    return Pair(p, a - 90f) // tangent for decreasing angle
}

/**
 * Draws a junction scene.
 * approach: 0..1 progress of road users driving up to their stop line.
 * play: <0 = not playing; otherwise 0..n where road user order[i] crosses during [i, i+1].
 */
@Composable
fun SceneView(scene: Scene, approach: Float, play: Float, modifier: Modifier = Modifier, highlight: Set<String> = emptySet()) {
    Canvas(modifier.clipToBounds()) {
        val w = size.minDimension
        val g = Geo(w, scene.kind)
        drawRoads(scene, g)
        scene.vehicles.forEachIndexed { idx, v ->
            val pos = if (play < 0f) {
                position(g, scene.kind, v, 0, approach)
            } else {
                val slot = scene.order.indexOf(v.label).toFloat()
                when {
                    play < slot -> position(g, scene.kind, v, 0, 1f)
                    play < slot + 1f -> position(g, scene.kind, v, 1, play - slot)
                    else -> position(g, scene.kind, v, 2, 0f)
                }
            }
            if (pos != null) drawRoadUser(v, idx, pos.first, pos.second, w, v.label in highlight)
        }
    }
}

private fun DrawScope.drawRoads(scene: Scene, g: Geo) {
    val w = g.w
    drawRect(GRASS, size = Size(size.width, size.height))
    val arms = scene.arms.keys
    val pave = g.h * 1.35f
    // pavements + roads per arm
    for (layer in 0..1) {
        val half = if (layer == 0) pave else g.h
        val col = if (layer == 0) PAVE else ROAD
        for (a in arms) {
            val d = dirVec(a)
            val far = g.c + d * w
            val rect = if (d.x == 0f)
                androidx.compose.ui.geometry.Rect(g.c.x - half, minOf(g.c.y, far.y), g.c.x + half, maxOf(g.c.y, far.y))
            else
                androidx.compose.ui.geometry.Rect(minOf(g.c.x, far.x), g.c.y - half, maxOf(g.c.x, far.x), g.c.y + half)
            drawRect(col, rect.topLeft, rect.size)
        }
        if (scene.kind == "roundabout") drawCircle(col, g.ringOuter + (half - g.h), g.c)
        else drawRect(col, Offset(g.c.x - half, g.c.y - half), Size(half * 2, half * 2))
    }
    if (scene.kind == "roundabout") {
        drawCircle(GRASS, g.ringInner, g.c)
        drawCircle(MARK, g.ringInner, g.c, style = Stroke(w * 0.006f))
    }
    // dashed centre lines on arms
    val dash = PathEffect.dashPathEffect(floatArrayOf(w * 0.03f, w * 0.025f))
    for (a in arms) {
        val d = dirVec(a)
        drawLine(MARK, g.c + d * (g.junctionEdge + w * 0.02f), g.c + d * w, strokeWidth = w * 0.006f, pathEffect = dash)
    }
    // tram rails
    scene.tram?.let { t ->
        val dirs = if (t == "EW") listOf("E", "W") else listOf("N", "S")
        val railCol = Color(0xFF2B2B2B)
        for (lane in listOf(-g.lane, g.lane)) for (r in listOf(-0.18f, 0.18f)) {
            val off = lane + r * g.h * 0.5f
            val a = dirVec(dirs[0]); val b = dirVec(dirs[1])
            val perp = rightOf(a)
            drawLine(railCol, g.c + a * w + perp * off, g.c + b * w + perp * off, strokeWidth = w * 0.004f)
        }
    }
    // markings & signs per arm
    for ((a, arm) in scene.arms) {
        val d = dirVec(a)
        val inHead = d * -1f
        val right = rightOf(inHead)
        if (arm.zebra) {
            val n = 7
            for (i in 0 until n) {
                val t = -g.h + (i + 0.5f) * (2 * g.h / n)
                val p = g.c + d * g.zebraD + rightOf(d) * t
                val along = d * (w * 0.022f)
                val across = rightOf(d) * (g.h / n * 0.32f)
                drawLine(MARK, p - along, p + along, strokeWidth = (across.getDistance() * 2), cap = StrokeCap.Butt)
            }
        }
        if (arm.mark == "giveway" || arm.mark == "stop") {
            // shark teeth across the incoming lane
            val n = 5
            val line = g.c + d * (g.junctionEdge + w * 0.012f)
            for (i in 0 until n) {
                val t = (i + 0.5f) / n * g.h
                val base = line + right * t
                val tri = androidx.compose.ui.graphics.Path().apply {
                    val s = g.h / n * 0.42f
                    val p1 = base + right * s
                    val p2 = base - right * s
                    val tip = base + d * (s * 1.8f)   // points at the driver who must give way
                    moveTo(p1.x, p1.y); lineTo(tip.x, tip.y); lineTo(p2.x, p2.y); close()
                }
                drawPath(tri, MARK)
            }
        }
        val signId = when (arm.mark) {
            "giveway" -> "giveway"
            "stop" -> "stop"
            "priority" -> "priorityroad"
            else -> null
        }
        val sign = Content.sign(signId)
        if (sign != null) {
            val ss = w * 0.085f
            val pos = g.c + d * (g.stopD + w * 0.02f) + right * (g.h * 1.35f + ss * 0.6f)
            drawSign(sign, Offset(pos.x - ss / 2, pos.y - ss / 2), ss)
        }
    }
}

private fun DrawScope.drawRoadUser(v: Vehicle, idx: Int, p: Offset, angle: Float, w: Float, hl: Boolean) {
    val body: Color
    val len: Float
    val wid: Float
    when (v.type) {
        "me" -> { body = ME; len = w * 0.085f; wid = w * 0.046f }
        "tram" -> { body = Color(0xFFF2C200); len = w * 0.2f; wid = w * 0.05f }
        "truck" -> { body = Color(0xFF7F8C8D); len = w * 0.13f; wid = w * 0.052f }
        "police" -> { body = Color(0xFFFFFFFF); len = w * 0.095f; wid = w * 0.048f }
        "bike" -> { body = Color(0xFF222222); len = w * 0.05f; wid = w * 0.014f }
        "ped" -> { body = Color(0xFF8E44AD); len = w * 0.022f; wid = w * 0.022f }
        else -> { body = CAR_COLORS[idx % CAR_COLORS.size]; len = w * 0.085f; wid = w * 0.046f }
    }
    if (hl) drawCircle(Color(0x66FFEB3B), len * 0.85f, p)
    rotate(angle, pivot = p) {
        when (v.type) {
            "ped" -> {
                drawCircle(body, wid, p)
                drawCircle(Color(0xFFF1C27D), wid * 0.55f, p)
            }
            "bike" -> {
                drawRoundRect(body, Offset(p.x - len / 2, p.y - wid / 2), Size(len, wid), CornerRadius(wid / 2))
                drawCircle(Color(0xFFE67E22), w * 0.013f, p)
            }
            else -> {
                drawRoundRect(body, Offset(p.x - len / 2, p.y - wid / 2), Size(len, wid), CornerRadius(wid * 0.3f))
                drawRoundRect(Color(0x33000000), Offset(p.x - len / 2, p.y - wid / 2), Size(len, wid), CornerRadius(wid * 0.3f), style = Stroke(w * 0.003f))
                // windscreen at the front (+x direction)
                drawRect(Color(0xAA9AD3F5), Offset(p.x + len * 0.12f, p.y - wid * 0.38f), Size(len * 0.16f, wid * 0.76f))
                if (v.type == "police") {
                    drawRect(Color(0xFF1565C0), Offset(p.x - len * 0.1f, p.y - wid * 0.3f), Size(len * 0.12f, wid * 0.6f))
                    drawLine(Color(0xFFE53935), Offset(p.x - len * 0.45f, p.y), Offset(p.x + len * 0.05f, p.y), strokeWidth = wid * 0.18f)
                }
            }
        }
    }
    // label bubble
    val lp = p + if (v.type == "bike") Offset(w * 0.05f, -w * 0.04f) else Offset(0f, -w * 0.065f)
    drawCircle(Color.White, w * 0.03f, lp)
    drawCircle(if (v.type == "me") ME else Color(0xFF333333), w * 0.03f, lp, style = Stroke(w * 0.004f))
    drawIntoCanvas { c ->
        textPaint.color = android.graphics.Color.BLACK
        textPaint.textSize = w * 0.036f
        textPaint.typeface = Typeface.DEFAULT_BOLD
        val fm = textPaint.fontMetrics
        c.nativeCanvas.drawText(v.label, lp.x, lp.y - (fm.ascent + fm.descent) / 2f, textPaint)
    }
}
