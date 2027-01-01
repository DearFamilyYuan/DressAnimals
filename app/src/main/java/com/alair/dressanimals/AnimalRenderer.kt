package com.alair.dressanimals

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the ten dressing animals: one shared standing body template
 * (legs, feet, torso, arms) plus per-kind head features (ears, muzzle,
 * beak, trunk, flippers...).
 *
 * [Geom] converts a bounding box into every body part AND the four
 * garment anchors, so GameView can hit-test drops and place worn
 * clothes from the same numbers the drawing uses. Unit-less: GameView
 * passes pixel geometry from its relayout(), one implementation works
 * on any screen. Same role as AnimalRenderer in Small Animals Bathing.
 */
class AnimalRenderer(private val density: Float) {

    /** Body part + garment-anchor geometry inside one bounding box. */
    class Geom(val box: RectF) {
        val w: Float = box.width()
        val h: Float = box.height()

        val headCx: Float = box.left + w * 0.5f
        val headCy: Float = box.top + h * 0.175f
        val headR: Float = h * 0.155f

        val torso: RectF = RectF(
            box.left + w * 0.215f, box.top + h * 0.335f,
            box.right - w * 0.215f, box.top + h * 0.745f
        )

        val armW: Float = w * 0.14f
        val armTop: Float = box.top + h * 0.375f
        val armBottom: Float = box.top + h * 0.645f

        val legW: Float = w * 0.165f
        val legTop: Float = box.top + h * 0.695f
        val legBottom: Float = box.top + h * 0.945f
        val footCxL: Float = box.left + w * 0.375f
        val footCxR: Float = box.left + w * 0.625f
        val footTop: Float = box.top + h * 0.90f
        val footH: Float = h * 0.095f
        val footW: Float = w * 0.26f

        /** Where a worn garment of [slot] sits (its drawing rect). */
        fun anchor(slot: Slot): RectF = when (slot) {
            Slot.HAT -> RectF(
                headCx - headR * 1.30f, headCy - headR * 1.55f,
                headCx + headR * 1.30f, headCy + headR * 0.50f
            )
            Slot.TOP -> RectF(
                torso.left - armW * 0.75f, torso.top - h * 0.015f,
                torso.right + armW * 0.75f, torso.bottom
            )
            Slot.BOTTOM -> RectF(
                torso.left - w * 0.035f, torso.top + h * 0.245f,
                torso.right + w * 0.035f, legTop + h * 0.115f
            )
            Slot.SHOES -> RectF(
                footCxL - footW * 0.5f, footTop - h * 0.025f,
                footCxR + footW * 0.5f, box.bottom + h * 0.025f
            )
        }

        /** Generous drop zone around an anchor (about 1.6x the anchor). */
        fun zone(slot: Slot): RectF {
            val a = anchor(slot)
            return RectF(
                a.left - w * 0.075f, a.top - h * 0.055f,
                a.right + w * 0.075f, a.bottom + h * 0.055f
            )
        }

        val centerX: Float get() = box.centerX()
        val centerY: Float get() = box.centerY()
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    private var outline = 0
    private var body = 0
    private var belly = 0
    private var ear = 0

    // ---------------------------------------------------------------- base
    // Legs -> feet -> torso -> belly -> arms. GameView interleaves the
    // BOTTOM / SHOES / TOP garments, then calls drawHead(), then the hat.

    fun drawBase(canvas: Canvas, g: Geom, def: AnimalDef) {
        canvasRef = canvas
        body = def.body
        belly = def.belly
        ear = def.ear
        outline = darken(def.body)
        stroke.color = outline
        stroke.strokeWidth = 2.6f * density

        // legs
        fill.color = body
        val legRx = g.legW * 0.45f
        for (cx in floatArrayOf(g.footCxL, g.footCxR)) {
            rr(cx - g.legW / 2, g.legTop, cx + g.legW / 2, g.legBottom, legRx)
        }

        // feet
        when (def.kind) {
            Animals.KIND_DUCK -> {
                fill.color = 0xFFFF9800.toInt()
                for ((i, cx) in floatArrayOf(g.footCxL, g.footCxR).withIndex()) {
                    webbed(canvas, g, cx, if (i == 0) -1f else 1f)
                }
            }
            Animals.KIND_PENGUIN -> {
                fill.color = 0xFFFF7043.toInt()
                for ((i, cx) in floatArrayOf(g.footCxL, g.footCxR).withIndex()) {
                    webbed(canvas, g, cx, if (i == 0) -1f else 1f)
                }
            }
            else -> {
                fill.color = darken(body)
                val frx = g.footH * 0.5f
                rr(g.footCxL - g.footW / 2, g.footTop,
                    g.footCxL + g.footW / 2, g.footTop + g.footH, frx)
                rr(g.footCxR - g.footW / 2, g.footTop,
                    g.footCxR + g.footW / 2, g.footTop + g.footH, frx)
            }
        }

        // torso
        fill.color = body
        val trx = g.torso.width() * 0.42f
        rr(g.torso.left, g.torso.top, g.torso.right, g.torso.bottom, trx)

        // belly patch (penguin shows a white tummy; the rest a soft one)
        fill.color = when (def.kind) {
            Animals.KIND_PENGUIN -> Color.WHITE
            Animals.KIND_DUCK -> Color.WHITE
            else -> belly
        }
        val pad = g.w * 0.045f
        canvas.drawOval(
            RectF(
                g.torso.left + pad, g.torso.top + g.h * 0.10f,
                g.torso.right - pad, g.torso.bottom - g.h * 0.035f
            ), fill
        )

        // arms / wings
        fill.color = body
        if (def.kind == Animals.KIND_DUCK || def.kind == Animals.KIND_PENGUIN) {
            val wr = g.armW * 0.75f
            canvas.drawOval(
                RectF(
                    g.torso.left - g.armW * 0.85f, g.armTop,
                    g.torso.left + g.armW * 0.45f, g.armBottom
                ), fill
            )
            canvas.drawOval(
                RectF(
                    g.torso.right - g.armW * 0.45f, g.armTop,
                    g.torso.right + g.armW * 0.85f, g.armBottom
                ), fill
            )
            stroke.color = outline
            stroke.strokeWidth = 2.6f * density
            canvas.drawOval(
                RectF(
                    g.torso.left - g.armW * 0.85f, g.armTop,
                    g.torso.left + g.armW * 0.45f, g.armBottom
                ), stroke
            )
            canvas.drawOval(
                RectF(
                    g.torso.right - g.armW * 0.45f, g.armTop,
                    g.torso.right + g.armW * 0.85f, g.armBottom
                ), stroke
            )
            fill.color = body
        } else {
            val arx = g.armW * 0.5f
            rr(g.torso.left - g.armW * 0.62f, g.armTop,
                g.torso.left + g.armW * 0.55f, g.armBottom, arx)
            rr(g.torso.right - g.armW * 0.55f, g.armTop,
                g.torso.right + g.armW * 0.62f, g.armBottom, arx)
        }
    }

    // ---------------------------------------------------------------- head

    fun drawHead(canvas: Canvas, g: Geom, def: AnimalDef, blink: Boolean, happy: Boolean) {
        canvasRef = canvas
        body = def.body
        belly = def.belly
        ear = def.ear
        outline = darken(def.body)
        stroke.color = outline
        stroke.strokeWidth = 2.6f * density

        drawEars(canvas, g, def)

        fill.color = body
        canvas.drawCircle(g.headCx, g.headCy, g.headR, fill)
        stroke.color = outline
        canvas.drawCircle(g.headCx, g.headCy, g.headR, stroke)

        drawFacePatch(canvas, g, def)
        drawEyes(canvas, g, blink, happy)
        drawMouth(canvas, g, happy)
        if (happy) blush(canvas, g)
    }

    private fun drawEars(canvas: Canvas, g: Geom, def: AnimalDef) {
        val r = g.headR
        fill.color = body
        stroke.color = outline
        stroke.strokeWidth = 2.6f * density
        when (def.kind) {
            Animals.KIND_BEAR -> {
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(
                        g.headCx + s * r * 0.92f, g.headCy - r * 0.78f, r * 0.34f, fill)
                    canvas.drawCircle(
                        g.headCx + s * r * 0.92f, g.headCy - r * 0.78f, r * 0.34f, stroke)
                    fill.color = belly
                    canvas.drawCircle(
                        g.headCx + s * r * 0.92f, g.headCy - r * 0.78f, r * 0.17f, fill)
                    fill.color = body
                }
            }
            Animals.KIND_RABBIT -> {
                for (s in intArrayOf(-1, 1)) {
                    val cx = g.headCx + s * r * 0.46f
                    val rect = RectF(cx - r * 0.24f, g.headCy - r * 1.95f,
                        cx + r * 0.24f, g.headCy - r * 0.55f)
                    rr(rect.left, rect.top, rect.right, rect.bottom, r * 0.24f)
                    fill.color = belly
                    rr(rect.left + r * 0.08f, rect.top + r * 0.14f,
                        rect.right - r * 0.08f, rect.bottom - r * 0.16f, r * 0.16f)
                    fill.color = body
                }
            }
            Animals.KIND_CAT -> {
                for (s in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.30f, g.headCy - r * 0.80f)
                    path.lineTo(g.headCx + s * r * 0.92f, g.headCy - r * 1.42f)
                    path.lineTo(g.headCx + s * r * 0.98f, g.headCy - r * 0.55f)
                    path.close()
                    fill.color = body
                    canvas.drawPath(path, fill)
                    canvas.drawPath(path, stroke)
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.44f, g.headCy - r * 0.84f)
                    path.lineTo(g.headCx + s * r * 0.84f, g.headCy - r * 1.22f)
                    path.lineTo(g.headCx + s * r * 0.86f, g.headCy - r * 0.66f)
                    path.close()
                    fill.color = ear
                    canvas.drawPath(path, fill)
                }
            }
            Animals.KIND_DOG -> {
                fill.color = ear
                for (s in intArrayOf(-1, 1)) {
                    val rect = RectF(
                        g.headCx + s * r * 0.72f - r * 0.40f, g.headCy - r * 0.75f,
                        g.headCx + s * r * 0.72f + r * 0.40f, g.headCy + r * 0.72f
                    )
                    rr(rect.left, rect.top, rect.right, rect.bottom, r * 0.36f)
                }
            }
            Animals.KIND_PIG -> {
                for (s in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.34f, g.headCy - r * 0.86f)
                    path.lineTo(g.headCx + s * r * 0.94f, g.headCy - r * 1.30f)
                    path.lineTo(g.headCx + s * r * 0.96f, g.headCy - r * 0.60f)
                    path.close()
                    fill.color = body
                    canvas.drawPath(path, fill)
                    canvas.drawPath(path, stroke)
                    fill.color = ear
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.48f, g.headCy - r * 0.86f)
                    path.lineTo(g.headCx + s * r * 0.86f, g.headCy - r * 1.16f)
                    path.lineTo(g.headCx + s * r * 0.86f, g.headCy - r * 0.70f)
                    path.close()
                    canvas.drawPath(path, fill)
                }
            }
            Animals.KIND_MONKEY -> {
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(
                        g.headCx + s * r * 1.02f, g.headCy, r * 0.34f, fill)
                    canvas.drawCircle(
                        g.headCx + s * r * 1.02f, g.headCy, r * 0.34f, stroke)
                    fill.color = belly
                    canvas.drawCircle(
                        g.headCx + s * r * 1.02f, g.headCy, r * 0.18f, fill)
                    fill.color = body
                }
            }
            Animals.KIND_ELEPHANT -> {
                fill.color = ear
                for (s in intArrayOf(-1, 1)) {
                    val rect = RectF(
                        g.headCx + s * r * 0.86f - r * 0.60f, g.headCy - r * 0.85f,
                        g.headCx + s * r * 0.86f + r * 0.60f, g.headCy + r * 0.95f
                    )
                    rr(rect.left, rect.top, rect.right, rect.bottom, r * 0.55f)
                }
                fill.color = body
            }
            Animals.KIND_FOX -> {
                for (s in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.28f, g.headCy - r * 0.84f)
                    path.lineTo(g.headCx + s * r * 0.96f, g.headCy - r * 1.50f)
                    path.lineTo(g.headCx + s * r * 1.00f, g.headCy - r * 0.52f)
                    path.close()
                    fill.color = ear
                    canvas.drawPath(path, fill)
                    canvas.drawPath(path, stroke)
                    path.reset()
                    path.moveTo(g.headCx + s * r * 0.46f, g.headCy - r * 0.86f)
                    path.lineTo(g.headCx + s * r * 0.86f, g.headCy - r * 1.28f)
                    path.lineTo(g.headCx + s * r * 0.88f, g.headCy - r * 0.68f)
                    path.close()
                    fill.color = belly
                    canvas.drawPath(path, fill)
                }
            }
            else -> { /* duck / penguin: no ears */ }
        }
        fill.color = body
        stroke.color = outline
    }

    /** Muzzle / beak / trunk / face patch drawn under the eyes. */
    private fun drawFacePatch(canvas: Canvas, g: Geom, def: AnimalDef) {
        val r = g.headR
        when (def.kind) {
            Animals.KIND_BEAR, Animals.KIND_DOG -> {
                fill.color = belly
                canvas.drawOval(
                    RectF(g.headCx - r * 0.52f, g.headCy - r * 0.02f,
                        g.headCx + r * 0.52f, g.headCy + r * 0.78f), fill)
                fill.color = 0xFF4E342E.toInt()
                canvas.drawCircle(g.headCx, g.headCy + r * 0.22f, r * 0.16f, fill)
            }
            Animals.KIND_PIG -> {
                fill.color = ear
                canvas.drawOval(
                    RectF(g.headCx - r * 0.46f, g.headCy + r * 0.02f,
                        g.headCx + r * 0.46f, g.headCy + r * 0.58f), fill)
                fill.color = darken(ear)
                canvas.drawCircle(g.headCx - r * 0.18f, g.headCy + r * 0.30f, r * 0.075f, fill)
                canvas.drawCircle(g.headCx + r * 0.18f, g.headCy + r * 0.30f, r * 0.075f, fill)
            }
            Animals.KIND_MONKEY -> {
                fill.color = belly
                canvas.drawOval(
                    RectF(g.headCx - r * 0.78f, g.headCy - r * 0.52f,
                        g.headCx + r * 0.78f, g.headCy + r * 0.88f), fill)
                fill.color = 0xFF5D4037.toInt()
                canvas.drawCircle(g.headCx, g.headCy + r * 0.30f, r * 0.13f, fill)
            }
            Animals.KIND_DUCK -> {
                fill.color = 0xFFFF9800.toInt()
                canvas.drawOval(
                    RectF(g.headCx - r * 0.44f, g.headCy + r * 0.06f,
                        g.headCx + r * 0.44f, g.headCy + r * 0.52f), fill)
                stroke.color = darken(0xFFFF9800.toInt())
                stroke.strokeWidth = 2.2f * density
                path.reset()
                path.moveTo(g.headCx - r * 0.40f, g.headCy + r * 0.30f)
                path.lineTo(g.headCx + r * 0.40f, g.headCy + r * 0.30f)
                canvas.drawPath(path, stroke)
                stroke.color = outline
                stroke.strokeWidth = 2.6f * density
            }
            Animals.KIND_ELEPHANT -> {
                // trunk: thick round-capped stroke hanging off the face
                stroke.color = outline
                stroke.strokeWidth = r * 0.46f
                stroke.strokeCap = Paint.Cap.ROUND
                path.reset()
                path.moveTo(g.headCx, g.headCy + r * 0.18f)
                path.quadTo(g.headCx + r * 0.10f, g.headCy + r * 1.05f,
                    g.headCx - r * 0.16f, g.headCy + r * 1.28f)
                canvas.drawPath(path, stroke)
                stroke.strokeWidth = r * 0.34f
                stroke.color = body
                canvas.drawPath(path, stroke)
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.color = outline
                stroke.strokeWidth = 2.6f * density
            }
            Animals.KIND_FOX -> {
                fill.color = belly
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(
                        g.headCx + s * r * 0.30f, g.headCy + r * 0.42f, r * 0.40f, fill)
                }
                fill.color = 0xFF4E342E.toInt()
                canvas.drawCircle(g.headCx, g.headCy + r * 0.40f, r * 0.15f, fill)
            }
            Animals.KIND_PENGUIN -> {
                fill.color = Color.WHITE
                canvas.drawOval(
                    RectF(g.headCx - r * 0.80f, g.headCy - r * 0.62f,
                        g.headCx + r * 0.80f, g.headCy + r * 0.72f), fill)
                fill.color = 0xFFFF7043.toInt()
                path.reset()
                path.moveTo(g.headCx - r * 0.26f, g.headCy + r * 0.16f)
                path.lineTo(g.headCx + r * 0.26f, g.headCy + r * 0.16f)
                path.lineTo(g.headCx, g.headCy + r * 0.46f)
                path.close()
                canvas.drawPath(path, fill)
            }
            Animals.KIND_CAT -> {
                fill.color = Color.WHITE
                canvas.drawOval(
                    RectF(g.headCx - r * 0.44f, g.headCy + r * 0.14f,
                        g.headCx + r * 0.44f, g.headCy + r * 0.68f), fill)
                fill.color = 0xFFEC407A.toInt()
                path.reset()
                path.moveTo(g.headCx - r * 0.12f, g.headCy + r * 0.26f)
                path.lineTo(g.headCx + r * 0.12f, g.headCy + r * 0.26f)
                path.lineTo(g.headCx, g.headCy + r * 0.42f)
                path.close()
                canvas.drawPath(path, fill)
                // whiskers
                stroke.color = 0xFF9E9E9E.toInt()
                stroke.strokeWidth = 1.8f * density
                path.reset()
                for (s in intArrayOf(-1, 1)) {
                    path.moveTo(g.headCx + s * r * 0.34f, g.headCy + r * 0.34f)
                    path.lineTo(g.headCx + s * r * 0.95f, g.headCy + r * 0.22f)
                    path.moveTo(g.headCx + s * r * 0.34f, g.headCy + r * 0.46f)
                    path.lineTo(g.headCx + s * r * 0.95f, g.headCy + r * 0.52f)
                }
                canvas.drawPath(path, stroke)
                stroke.color = outline
                stroke.strokeWidth = 2.6f * density
            }
            else -> {}
        }
        fill.color = body
    }

    private fun drawEyes(canvas: Canvas, g: Geom, blink: Boolean, happy: Boolean) {
        val r = g.headR
        val eyeY = g.headCy - r * 0.16f
        val dx = r * 0.40f
        stroke.color = 0xFF37474F.toInt()
        when {
            happy -> {
                stroke.strokeWidth = 4.2f * density
                for (s in intArrayOf(-1, 1)) {
                    canvas_arc(canvas, g.headCx + s * dx - r * 0.24f, eyeY - r * 0.18f,
                        g.headCx + s * dx + r * 0.24f, eyeY + r * 0.26f, 180f, 180f)
                }
            }
            blink -> {
                stroke.strokeWidth = 3.6f * density
                for (s in intArrayOf(-1, 1)) {
                    path.reset()
                    path.moveTo(g.headCx + s * dx - r * 0.17f, eyeY)
                    path.lineTo(g.headCx + s * dx + r * 0.17f, eyeY)
                    canvas.drawPath(path, stroke)
                }
            }
            else -> {
                fill.color = Color.WHITE
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(g.headCx + s * dx, eyeY, r * 0.185f, fill)
                }
                fill.color = 0xFF263238.toInt()
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(g.headCx + s * dx, eyeY + r * 0.03f, r * 0.11f, fill)
                }
                fill.color = Color.WHITE
                for (s in intArrayOf(-1, 1)) {
                    canvas.drawCircle(
                        g.headCx + s * dx + r * 0.04f, eyeY - r * 0.04f, r * 0.045f, fill)
                }
            }
        }
        stroke.strokeWidth = 2.6f * density
    }

    private fun drawMouth(canvas: Canvas, g: Geom, happy: Boolean) {
        val r = g.headR
        if (happy) {
            fill.color = 0xFFD84315.toInt()
            canvas.drawOval(
                RectF(g.headCx - r * 0.30f, g.headCy + r * 0.52f,
                    g.headCx + r * 0.30f, g.headCy + r * 0.94f), fill)
        } else {
            stroke.color = darken(0xFF5D4037.toInt())
            stroke.strokeWidth = 3.4f * density
            canvas_arc(canvas, g.headCx - r * 0.26f, g.headCy + r * 0.48f,
                g.headCx + r * 0.26f, g.headCy + r * 0.84f, 20f, 140f)
            stroke.strokeWidth = 2.6f * density
        }
    }

    private fun blush(canvas: Canvas, g: Geom) {
        fill.color = 0x55FF80AB
        canvas.drawCircle(
            g.headCx - g.headR * 0.66f, g.headCy + g.headR * 0.40f, g.headR * 0.17f, fill)
        canvas.drawCircle(
            g.headCx + g.headR * 0.66f, g.headCy + g.headR * 0.40f, g.headR * 0.17f, fill)
        fill.color = body
    }

    // ---------------------------------------------------------------- helpers

    private fun rr(l: Float, t: Float, r: Float, b: Float, rx: Float) {
        val rect = RectF(l, t, r, b)
        val rad = minOf(rx, rect.width() / 2f, rect.height() / 2f)
        stroke.color = outline
        stroke.strokeWidth = 2.6f * density
        val c = canvasRef ?: return
        c.drawRoundRect(rect, rad, rad, fill)
        c.drawRoundRect(rect, rad, rad, stroke)
    }

    // draw() helpers need the current canvas; set by the public entry points
    private var canvasRef: Canvas? = null

    private fun canvas_arc(
        c: Canvas, l: Float, t: Float, r: Float, b: Float, start: Float, sweep: Float
    ) {
        c.drawArc(RectF(l, t, r, b), start, sweep, false, stroke)
    }

    private fun webbed(canvas: Canvas, g: Geom, cx: Float, dir: Float) {
        val top = g.footTop
        val bot = g.footTop + g.footH
        path.reset()
        path.moveTo(cx - g.footW * 0.28f, top)
        path.lineTo(cx + g.footW * 0.28f, top)
        path.lineTo(cx + dir * g.footW * 0.52f, bot)
        path.lineTo(cx + dir * g.footW * 0.24f, bot - g.footH * 0.18f)
        path.lineTo(cx + dir * g.footW * 0.02f, bot)
        path.lineTo(cx - dir * g.footW * 0.24f, bot - g.footH * 0.10f)
        path.close()
        canvas.drawPath(path, fill)
        stroke.color = darken(fill.color)
        stroke.strokeWidth = 2.2f * density
        canvas.drawPath(path, stroke)
        stroke.color = outline
        stroke.strokeWidth = 2.6f * density
    }

    private fun darken(c: Int): Int = Color.rgb(
        (Color.red(c) * 0.70f).toInt(),
        (Color.green(c) * 0.70f).toInt(),
        (Color.blue(c) * 0.70f).toInt()
    )
}
