package com.alair.dressanimals

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Draws every garment in the game - hats, tops, bottoms, shoes.
 *
 * Each shape is authored once in a UNIT box (0..1 in both axes) and is
 * rendered twice through the same geometry: as the big icon in the tray
 * and, transformed onto the body anchor, as the piece the animal wears.
 * That is what makes "the shirt snaps on" look exactly like the shirt
 * the child dragged.
 *
 * Colors: [main] is the fabric, [accent] the trim (collar, sole,
 * stripes, buttons). Same role as IconRenderer in the siblings.
 */
class GarmentRenderer(private val density: Float) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    // set by draw() for the duration of one shape
    private lateinit var target: Canvas
    private var main = 0

    /**
     * Draw [shape] so it exactly fills [rect] (unit geometry is scaled
     * into it), fabric [color], trim [accent].
     */
    fun draw(canvas: Canvas, shape: Int, rect: RectF, color: Int, accent: Int) {
        if (rect.width() <= 1f || rect.height() <= 1f) return
        target = canvas
        main = color
        canvas.save()
        canvas.translate(rect.left, rect.top)
        canvas.scale(rect.width(), rect.height())
        fill.color = color
        stroke.color = darken(color)
        stroke.strokeWidth = 0.035f
        when (shape) {
            HAT_BERET -> hatBeret(accent)
            HAT_CAP -> hatCap(accent)
            HAT_SUN -> hatSun(accent)
            HAT_BEANIE -> hatBeanie(accent)
            HAT_POINTY -> hatPointy(accent)
            TOP_TSHIRT -> topTee(accent, stripes = false)
            TOP_STRIPE -> topTee(accent, stripes = true)
            TOP_SWEATER -> topSweater(accent)
            TOP_RAINCOAT -> topRaincoat(accent)
            TOP_VEST -> topVest(accent)
            TOP_SCARF -> topScarf(accent)
            BOT_SHORTS -> botLegs(accent, long = false)
            BOT_JEANS -> botLegs(accent, long = true)
            BOT_OVERALLS -> botOveralls(accent)
            BOT_SWEATS -> botSweats(accent)
            SHOE_SNEAKER -> shoeSneaker(accent)
            SHOE_LOAFER -> shoeLoafer(accent)
            SHOE_BOOT -> shoeBoot(accent)
            SHOE_SNOW -> shoeSnow(accent)
        }
        canvas.restore()
    }

    // ---------------------------------------------------------------- hats

    private fun hatBeret(accent: Int) {
        oval(0.06f, 0.30f, 0.94f, 0.86f)
        fill.color = accent
        rrect(0.20f, 0.72f, 0.80f, 0.94f, 0.06f)
        stroke.strokeWidth = 0.055f
        target.drawCircle(0.58f, 0.26f, 0.055f, stroke)
    }

    private fun hatCap(accent: Int) {
        arc(0.10f, 0.18f, 0.90f, 0.98f, 180f, 180f, true)
        oval(0.00f, 0.70f, 1.00f, 0.98f)
        fill.color = accent
        target.drawCircle(0.50f, 0.20f, 0.055f, fill)
        stroke.color = accent
        stroke.strokeWidth = 0.04f
        line(0.50f, 0.24f, 0.50f, 0.72f)
    }

    private fun hatSun(accent: Int) {
        oval(0.00f, 0.56f, 1.00f, 0.96f)
        arc(0.24f, 0.10f, 0.76f, 0.80f, 180f, 180f, true)
        fill.color = accent
        rrect(0.24f, 0.54f, 0.76f, 0.68f, 0.03f)
    }

    private fun hatBeanie(accent: Int) {
        arc(0.10f, 0.14f, 0.90f, 0.96f, 180f, 180f, true)
        fill.color = accent
        rrect(0.07f, 0.70f, 0.93f, 0.95f, 0.07f)
        target.drawCircle(0.50f, 0.12f, 0.10f, fill)
    }

    private fun hatPointy(accent: Int) {
        oval(0.00f, 0.72f, 1.00f, 0.94f)
        rrect(0.24f, 0.08f, 0.76f, 0.84f, 0.04f)
        fill.color = accent
        rrect(0.24f, 0.60f, 0.76f, 0.74f, 0.02f)
    }

    // ---------------------------------------------------------------- tops

    private fun teePath(): Path {
        val p = Path()
        p.moveTo(0.38f, 0.10f)
        p.lineTo(0.62f, 0.10f)
        p.lineTo(1.00f, 0.28f)
        p.lineTo(0.87f, 0.52f)
        p.lineTo(0.76f, 0.45f)
        p.lineTo(0.78f, 0.94f)
        p.lineTo(0.22f, 0.94f)
        p.lineTo(0.24f, 0.45f)
        p.lineTo(0.13f, 0.52f)
        p.lineTo(0.00f, 0.28f)
        p.close()
        return p
    }

    private fun topTee(accent: Int, stripes: Boolean) {
        val p = teePath()
        fill.color = main
        path(p)
        if (stripes) {
            target.save()
            target.clipPath(p)
            fill.color = accent
            for (i in 0 until 4) {
                val y = 0.30f + i * 0.18f
                target.drawRect(0f, y, 1f, y + 0.09f, fill)
            }
            target.restore()
        }
        stroke.color = accent
        stroke.strokeWidth = 0.055f
        path.reset()
        path.moveTo(0.38f, 0.11f)
        path.quadTo(0.50f, 0.24f, 0.62f, 0.11f)
        target.drawPath(path, stroke)
        stroke.color = darken(main)
        stroke.strokeWidth = 0.035f
        target.drawPath(p, stroke)
    }

    private fun topSweater(accent: Int) {
        val p = Path()
        p.moveTo(0.36f, 0.08f)
        p.lineTo(0.64f, 0.08f)
        p.lineTo(1.00f, 0.26f)
        p.lineTo(0.90f, 0.62f)
        p.lineTo(0.77f, 0.55f)
        p.lineTo(0.79f, 0.95f)
        p.lineTo(0.21f, 0.95f)
        p.lineTo(0.23f, 0.55f)
        p.lineTo(0.10f, 0.62f)
        p.lineTo(0.00f, 0.26f)
        p.close()
        fill.color = main
        path(p)
        fill.color = accent
        rrect(0.21f, 0.86f, 0.79f, 0.97f, 0.03f)
        rrect(0.86f, 0.55f, 0.99f, 0.66f, 0.03f)
        rrect(0.01f, 0.55f, 0.14f, 0.66f, 0.03f)
        stroke.color = accent
        stroke.strokeWidth = 0.05f
        path.reset()
        path.moveTo(0.36f, 0.09f)
        path.quadTo(0.50f, 0.22f, 0.64f, 0.09f)
        target.drawPath(path, stroke)
        stroke.color = darken(main)
        stroke.strokeWidth = 0.035f
        target.drawPath(p, stroke)
    }

    private fun topRaincoat(accent: Int) {
        val p = Path()
        p.moveTo(0.34f, 0.10f)
        p.lineTo(0.66f, 0.10f)
        p.lineTo(0.96f, 0.26f)
        p.lineTo(0.85f, 0.46f)
        p.lineTo(0.78f, 0.42f)
        p.lineTo(0.88f, 0.96f)
        p.lineTo(0.12f, 0.96f)
        p.lineTo(0.22f, 0.42f)
        p.lineTo(0.15f, 0.46f)
        p.lineTo(0.04f, 0.26f)
        p.close()
        fill.color = main
        path(p)
        fill.color = accent
        rrect(0.32f, 0.06f, 0.68f, 0.18f, 0.05f)
        stroke.color = accent
        stroke.strokeWidth = 0.045f
        line(0.50f, 0.20f, 0.50f, 0.94f)
        fill.color = Color.WHITE
        target.drawCircle(0.38f, 0.40f, 0.035f, fill)
        target.drawCircle(0.38f, 0.62f, 0.035f, fill)
        stroke.color = darken(main)
        stroke.strokeWidth = 0.035f
        target.drawPath(p, stroke)
    }

    private fun topVest(accent: Int) {
        val p = Path()
        p.moveTo(0.30f, 0.08f)
        p.lineTo(0.70f, 0.08f)
        p.lineTo(0.84f, 0.22f)
        p.lineTo(0.80f, 0.95f)
        p.lineTo(0.20f, 0.95f)
        p.lineTo(0.16f, 0.22f)
        p.close()
        fill.color = main
        path(p)
        // open front panel + collar
        fill.color = accent
        path.reset()
        path.moveTo(0.44f, 0.10f)
        path.lineTo(0.56f, 0.10f)
        path.lineTo(0.56f, 0.95f)
        path.lineTo(0.44f, 0.95f)
        path.close()
        target.drawPath(path, fill)
        stroke.color = accent
        stroke.strokeWidth = 0.05f
        path.reset()
        path.moveTo(0.30f, 0.09f)
        path.lineTo(0.44f, 0.24f)
        path.moveTo(0.70f, 0.09f)
        path.lineTo(0.56f, 0.24f)
        target.drawPath(path, stroke)
        stroke.color = darken(main)
        stroke.strokeWidth = 0.035f
        target.drawPath(p, stroke)
    }

    private fun topScarf(accent: Int) {
        // wrap around the neck
        fill.color = main
        rrect(0.04f, 0.18f, 0.96f, 0.54f, 0.12f)
        // hanging tail
        rrect(0.58f, 0.46f, 0.88f, 0.98f, 0.07f)
        // stripes + fringe
        fill.color = accent
        rrect(0.58f, 0.62f, 0.88f, 0.74f, 0.02f)
        rrect(0.58f, 0.84f, 0.88f, 0.94f, 0.02f)
        for (i in 0 until 3) {
            val x = 0.62f + i * 0.11f
            rrect(x, 0.06f, x + 0.05f, 0.20f, 0.02f)
        }
        stroke.color = darken(main)
        stroke.strokeWidth = 0.035f
    }

    // ---------------------------------------------------------------- bottoms

    private fun botLegs(accent: Int, long: Boolean) {
        val bottomY = if (long) 0.97f else 0.84f
        fill.color = main
        rrect(0.11f, 0.16f, 0.47f, bottomY, 0.07f)
        rrect(0.53f, 0.16f, 0.89f, bottomY, 0.07f)
        fill.color = accent
        rrect(0.10f, 0.03f, 0.90f, 0.16f, 0.04f)
        rrect(0.11f, bottomY - 0.09f, 0.47f, bottomY, 0.04f)
        rrect(0.53f, bottomY - 0.09f, 0.89f, bottomY, 0.04f)
    }

    private fun botOveralls(accent: Int) {
        fill.color = main
        rrect(0.12f, 0.34f, 0.47f, 0.92f, 0.07f)
        rrect(0.53f, 0.34f, 0.88f, 0.92f, 0.07f)
        rrect(0.12f, 0.30f, 0.88f, 0.52f, 0.05f)
        rrect(0.30f, 0.06f, 0.70f, 0.36f, 0.05f)
        stroke.strokeWidth = 0.075f
        stroke.color = main
        path.reset()
        path.moveTo(0.34f, 0.10f)
        path.lineTo(0.16f, 0.34f)
        path.moveTo(0.66f, 0.10f)
        path.lineTo(0.84f, 0.34f)
        target.drawPath(path, stroke)
        fill.color = accent
        target.drawCircle(0.33f, 0.31f, 0.045f, fill)
        target.drawCircle(0.67f, 0.31f, 0.045f, fill)
        stroke.strokeWidth = 0.035f
        stroke.color = accent
        line(0.30f, 0.11f, 0.70f, 0.11f)
    }

    private fun botSweats(accent: Int) {
        fill.color = main
        rrect(0.08f, 0.14f, 0.46f, 0.96f, 0.12f)
        rrect(0.54f, 0.14f, 0.92f, 0.96f, 0.12f)
        fill.color = accent
        rrect(0.08f, 0.03f, 0.92f, 0.18f, 0.05f)
        rrect(0.09f, 0.86f, 0.45f, 0.97f, 0.04f)
        rrect(0.55f, 0.86f, 0.91f, 0.97f, 0.04f)
    }

    // ---------------------------------------------------------------- shoes
    // Every shoe shape draws a PAIR: left at cx=0.26, right at cx=0.74.

    private fun shoeSneaker(accent: Int) {
        for (cx in floatArrayOf(0.26f, 0.74f)) {
            fill.color = main
            path.reset()
            path.moveTo(cx - 0.20f, 0.72f)
            path.lineTo(cx - 0.20f, 0.44f)
            path.quadTo(cx - 0.18f, 0.24f, cx + 0.02f, 0.26f)
            path.quadTo(cx + 0.20f, 0.30f, cx + 0.21f, 0.62f)
            path.lineTo(cx + 0.21f, 0.72f)
            path.close()
            target.drawPath(path, fill)
            fill.color = accent
            rrect(cx - 0.23f, 0.68f, cx + 0.24f, 0.88f, 0.05f)
            stroke.color = darken(main)
            stroke.strokeWidth = 0.04f
            path.reset()
            path.moveTo(cx - 0.10f, 0.38f)
            path.lineTo(cx + 0.08f, 0.44f)
            path.moveTo(cx - 0.11f, 0.50f)
            path.lineTo(cx + 0.07f, 0.56f)
            target.drawPath(path, stroke)
        }
    }

    private fun shoeLoafer(accent: Int) {
        for (cx in floatArrayOf(0.26f, 0.74f)) {
            fill.color = main
            oval(cx - 0.21f, 0.34f, cx + 0.21f, 0.82f)
            fill.color = accent
            rrect(cx - 0.22f, 0.70f, cx + 0.22f, 0.90f, 0.05f)
            rrect(cx - 0.14f, 0.50f, cx + 0.14f, 0.60f, 0.03f)
        }
    }

    private fun shoeBoot(accent: Int) {
        for (cx in floatArrayOf(0.26f, 0.74f)) {
            val dir = if (cx < 0.5f) -1f else 1f
            fill.color = main
            path.reset()
            path.moveTo(cx - 0.15f, 0.10f)
            path.lineTo(cx + 0.15f, 0.10f)
            path.lineTo(cx + 0.15f, 0.62f)
            path.lineTo(cx + dir * 0.24f, 0.74f)
            path.quadTo(cx + dir * 0.26f, 0.88f, cx + dir * 0.10f, 0.88f)
            path.lineTo(cx - 0.15f, 0.88f)
            path.close()
            target.drawPath(path, fill)
            fill.color = accent
            rrect(cx - 0.17f, 0.06f, cx + 0.17f, 0.20f, 0.04f)
            rrect(cx - 0.17f, 0.80f, cx + dir * 0.24f, 0.94f, 0.04f)
        }
    }

    private fun shoeSnow(accent: Int) {
        for (cx in floatArrayOf(0.26f, 0.74f)) {
            val dir = if (cx < 0.5f) -1f else 1f
            fill.color = main
            path.reset()
            path.moveTo(cx - 0.17f, 0.16f)
            path.lineTo(cx + 0.17f, 0.16f)
            path.lineTo(cx + 0.17f, 0.62f)
            path.quadTo(cx + dir * 0.26f, 0.70f, cx + dir * 0.26f, 0.82f)
            path.lineTo(cx + dir * 0.26f, 0.90f)
            path.lineTo(cx - 0.17f, 0.90f)
            path.close()
            target.drawPath(path, fill)
            fill.color = accent
            rrect(cx - 0.19f, 0.08f, cx + 0.19f, 0.24f, 0.07f)
            rrect(cx - 0.19f, 0.84f, cx + dir * 0.27f, 0.96f, 0.04f)
        }
    }

    // ---------------------------------------------------------------- helpers
    // Coordinates live in the 0..1 unit box; the canvas is pre-scaled.

    private fun rrect(l: Float, t: Float, r: Float, b: Float, rx: Float) {
        target.drawRoundRect(RectF(l, t, r, b), rx, rx, fill)
    }

    private fun oval(l: Float, t: Float, r: Float, b: Float) {
        target.drawOval(RectF(l, t, r, b), fill)
    }

    private fun arc(
        l: Float, t: Float, r: Float, b: Float,
        start: Float, sweep: Float, useCenter: Boolean
    ) {
        target.drawArc(RectF(l, t, r, b), start, sweep, useCenter, fill)
    }

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
        path.reset()
        path.moveTo(x0, y0)
        path.lineTo(x1, y1)
        target.drawPath(path, stroke)
    }

    private fun path(p: Path) {
        target.drawPath(p, fill)
    }

    private fun darken(c: Int): Int = Color.rgb(
        (Color.red(c) * 0.72f).toInt(),
        (Color.green(c) * 0.72f).toInt(),
        (Color.blue(c) * 0.72f).toInt()
    )

    companion object {
        // ---- shape ids (referenced from the Animals.kt outfits) --------
        const val HAT_BERET = 0
        const val HAT_CAP = 1
        const val HAT_SUN = 2
        const val HAT_BEANIE = 3
        const val HAT_POINTY = 4

        const val TOP_TSHIRT = 10
        const val TOP_STRIPE = 11
        const val TOP_SWEATER = 12
        const val TOP_RAINCOAT = 13
        const val TOP_VEST = 14
        const val TOP_SCARF = 15

        const val BOT_SHORTS = 20
        const val BOT_JEANS = 21
        const val BOT_OVERALLS = 22
        const val BOT_SWEATS = 23

        const val SHOE_SNEAKER = 30
        const val SHOE_LOAFER = 31
        const val SHOE_BOOT = 32
        const val SHOE_SNOW = 33
    }
}
