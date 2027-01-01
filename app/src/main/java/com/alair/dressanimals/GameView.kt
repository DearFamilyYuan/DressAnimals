package com.alair.dressanimals

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * "给小熊穿衣服" (Dress Up Animals): drag clothes onto a naked little
 * animal, one piece at a time.
 *
 * A round shows one animal (bear / bunny / kitten / puppy / duckling /
 * piggy / monkey / elephant / fox / penguin) with its four garments
 * laid out below. Drag the right piece onto the right body part and it
 * snaps on ("啪" + chime + the animal wiggles); drop it in the wrong
 * place and it springs back home with a gentle "try again~" - never a
 * penalty. Tap works too: tap a garment to put it on, tap the animal to
 * dress the next piece. When all four are on, the animal spins around,
 * jumps and laughs under a star rain; after ten animals the big
 * celebration plays.
 *
 * Design goals (same rules as the sibling projects):
 *  - nothing can "go wrong": no lives, no losing, no fail state
 *  - huge forgiving hit zones; tap fallback under every drag
 *  - every action gives sound + haptics + a visual reaction
 *  - no text buttons: the big dressed animal IS the start button
 *  - a 10-minute session timer ends play on its own; MainActivity loops
 *    a gentle voice reminder afterwards (screen-time for parents)
 */
class GameView(context: Context) : View(context), Choreographer.FrameCallback {

    // ---------------------------------------------------------------- small anim types

    private class Particle(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        val size: Float, val color: Int, var life: Float, val maxLife: Float,
        val star: Boolean, var rot: Float
    )

    private class Ring(
        val x: Float, val y: Float, val r0: Float,
        var life: Float, val maxLife: Float, val color: Int
    )

    private class FloatText(
        val x: Float, var y: Float, var life: Float, val maxLife: Float,
        val text: String, val color: Int
    )

    /** One garment: in the tray, dragged, flying on, worn, springing home. */
    private class Item(
        val def: Garment,
        val slotIdx: Int,             // tray position 0..3
        var x: Float, var y: Float,   // center (tray / finger)
        var state: State = State.FREE,
        var animT: Float = 0f,
        var fromX: Float = 0f, var fromY: Float = 0f,
        var spawnT: Float = 0f,
        val bobPhase: Float = Random.nextFloat() * 6.28f
    ) {
        enum class State { FREE, DRAG, FLY_ON, WORN, FLY_HOME }
    }

    private enum class Phase { MENU, PLAY, ROUND_DONE, FINISH, END }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private val animalArt = AnimalRenderer(density)
    private val garmentArt = GarmentRenderer(density)

    private val particles = mutableListOf<Particle>()
    private val rings = mutableListOf<Ring>()
    private val floatTexts = mutableListOf<FloatText>()

    private val palette = intArrayOf(
        0xFFEF5350.toInt(), 0xFFFF7043.toInt(), 0xFFFFB300.toInt(),
        0xFF66BB6A.toInt(), 0xFF26C6DA.toInt(), 0xFF42A5F5.toInt(),
        0xFFAB47BC.toInt(), 0xFFEC407A.toInt()
    )

    // ---------------------------------------------------------------- session state
    private var phase = Phase.MENU
    private var roundIdx = 0
    private var roundT = 0f          // seconds in current phase
    private var totalTime = 0f       // active play seconds (10-min timer)
    private var lastFrameNanos = 0L

    /** Set by MainActivity when the 10-minute session is over. */
    var isTimeUp = false
    var onTimeUp: (() -> Unit)? = null

    // ---- round content
    private var geom: AnimalRenderer.Geom =
        AnimalRenderer.Geom(RectF(0f, 0f, 1f, 1f))
    private val items = mutableListOf<Item>()
    private var dragIdx: Int? = null
    private var dragX = 0f
    private var dragY = 0f
    private var dragMoved = false
    private var lastRetryVoiceAt = -10f
    private var idleT = 0f          // seconds since last touch (idle voice nudge)
    private var praiseIdx = 0
    private var roundDoneIdx = 0

    // ---- animal reactions
    private var wobbleAmp = 0f      // degrees; decays after each garment
    private var wobblePhase = 0f    // starts at 0 so the snap has no jump
    private var blinkIn = 1.5f
    private var blinking = false
    private var spinDeg = 0f        // celebration spin
    private var hopY = 0f           // celebration hop offset
    private var spawnT = 0f         // round entrance

    // ---- tray layout (recomputed on resize)
    private var cardR = 0f

    // ---------------------------------------------------------------- sound

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var voiceStream = 0

    private val sfx = object {
        val pop = soundPool.load(context, R.raw.pop, 1)
        val ding = soundPool.load(context, R.raw.ding, 1)
        val boing = soundPool.load(context, R.raw.boing, 1)
        val sparkle = soundPool.load(context, R.raw.sparkle, 1)
        val fanfare = soundPool.load(context, R.raw.fanfare, 1)
        val tap = soundPool.load(context, R.raw.tap, 1)
    }

    /** Voice lines keep the last played stream so a new line cuts the old. */
    private fun playVoice(resId: Int, volume: Float = 1f) {
        if (voiceStream != 0) {
            soundPool.stop(voiceStream)
        }
        val id = soundPool.load(context, resId, 1)
        soundPool.setOnLoadCompleteListener { pool, sampleId, status ->
            if (status == 0 && sampleId == id) {
                voiceStream = pool.play(id, volume, volume, 1, 0, 1f)
            }
        }
    }

    private fun playSfx(id: Int, volume: Float = 1f, rate: Float = 1f) {
        soundPool.play(id, volume, volume, 1, 0, rate)
    }

    private fun slotVoice(slot: Slot): Int = when (slot) {
        Slot.HAT -> R.raw.slot_hat
        Slot.TOP -> R.raw.slot_top
        Slot.BOTTOM -> R.raw.slot_bottom
        Slot.SHOES -> R.raw.slot_shoes
    }

    // ---------------------------------------------------------------- layout

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        relayout()
    }

    private fun relayout() {
        if (width == 0 || height == 0) return
        val bh = height * 0.46f
        val bw = bh * 0.62f
        val top = height * 0.155f
        geom = AnimalRenderer.Geom(
            RectF(width / 2f - bw / 2, top, width / 2f + bw / 2, top + bh)
        )
        cardR = min(width * 0.105f, height * 0.075f)
        // re-place anything that is sitting in the tray
        for (it in items) {
            if (it.state == Item.State.FREE) {
                val (x, y) = trayPos(it.slotIdx)
                it.x = x
                it.y = y
            }
        }
        Log.i(TAG, "layout w=$width h=$height box=${geom.box} cardR=${cardR.toInt()}")
    }

    private fun trayPos(i: Int): Pair<Float, Float> =
        width * (i + 0.5f) / 4f to height * 0.845f

    // ---------------------------------------------------------------- game loop

    override fun doFrame(frameTimeNanos: Long) {
        val dt = if (lastFrameNanos == 0L) 0f
        else min(0.05f, (frameTimeNanos - lastFrameNanos) / 1_000_000_000f)
        lastFrameNanos = frameTimeNanos
        if (!isTimeUp) {
            when (phase) {
                Phase.PLAY, Phase.ROUND_DONE, Phase.FINISH -> {
                    totalTime += dt
                    if (totalTime >= SESSION_SECONDS) {
                        isTimeUp = true
                        Log.i(TAG, "time_up total=${totalTime}s")
                        onTimeUp?.invoke()
                    }
                }
                else -> {}
            }
            advance(dt)
        }
        invalidate()
        if (!isTimeUp) {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        Choreographer.getInstance().removeFrameCallback(this)
        soundPool.release()
    }

    fun onResumeGame() {
        lastFrameNanos = 0L
        Choreographer.getInstance().removeFrameCallback(this)
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun onPauseGame() {
        Choreographer.getInstance().removeFrameCallback(this)
    }

    private fun advance(dt: Float) {
        roundT += dt
        if (spawnT < 1f) spawnT = (spawnT + dt * 2.4f).coerceAtMost(1f)

        // particles / rings / float texts
        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += dp(520f) * dt
            p.rot += dt * 3f
            p.life -= dt
            if (p.life <= 0f) pi.remove()
        }
        val ri = rings.iterator()
        while (ri.hasNext()) {
            val r = ri.next()
            r.life -= dt
            if (r.life <= 0f) ri.remove()
        }
        val fi = floatTexts.iterator()
        while (fi.hasNext()) {
            val f = fi.next()
            f.y -= dp(42f) * dt
            f.life -= dt
            if (f.life <= 0f) fi.remove()
        }

        // garment animations
        for (it in items) {
            if (it.spawnT < 1f) it.spawnT = (it.spawnT + dt * 2.6f).coerceAtMost(1f)
            when (it.state) {
                Item.State.FLY_ON -> {
                    it.animT = (it.animT + dt * 2.6f).coerceAtMost(1f)
                    if (it.animT >= 1f) snapOn(it)
                }
                Item.State.FLY_HOME -> {
                    it.animT = (it.animT + dt * 2.6f).coerceAtMost(1f)
                    if (it.animT >= 1f) {
                        it.state = Item.State.FREE
                        val (x, y) = trayPos(it.slotIdx)
                        it.x = x
                        it.y = y
                    }
                }
                else -> {}
            }
        }

        // animal reactions
        if (wobbleAmp > 0f) {
            wobblePhase += dt * 17f
            wobbleAmp = (wobbleAmp - dt * 13f).coerceAtLeast(0f)
            if (wobbleAmp == 0f) wobblePhase = 0f
        }
        blinkIn -= dt
        if (blinkIn <= 0f) {
            blinking = !blinking
            blinkIn = if (blinking) 0.14f else (1.6f + Random.nextFloat() * 2.5f)
        }

        // phase transitions
        when (phase) {
            Phase.ROUND_DONE -> {
                val t = roundT
                spinDeg = if (t < 1.5f) easeInOut((t / 1.5f).coerceIn(0f, 1f)) * 360f else 360f
                hopY = if (t in 0.2f..1.9f) {
                    sin(((t - 0.2f) / 1.7f) * Math.PI).toFloat() * geom.h * 0.10f
                } else 0f
                if (t < 2.6f && t % 0.12f < dt) spawnStarShower(3, big = false)
                if (t > 2.9f) {
                    spinDeg = 0f
                    hopY = 0f
                    if (roundIdx + 1 < Animals.N_ROUNDS) {
                        roundIdx++
                        // the animal's own arrival line is the prompt
                        startRound(playPrompt = false)
                    } else {
                        startFinish()
                    }
                }
            }
            Phase.FINISH -> {
                if (roundT < 4.0f && roundT % 0.10f < dt) spawnStarShower(3, big = true)
                if (roundT > 4.4f) {
                    phase = Phase.END
                    roundT = 0f
                    Log.i(TAG, "end")
                    playVoice(R.raw.bye)
                }
            }
            else -> {}
        }

        // idle voice nudge: 6s without a touch -> repeat the round prompt
        if (!isTimeUp && phase == Phase.PLAY && roundT > 2f) {
            idleT += dt
            if (idleT > 6f) {
                idleT = 0f
                Log.i(TAG, "idle_nudge round=${roundIdx + 1}")
                playVoice(R.raw.prompt)
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun easeOutBack(t: Float): Float {
        val u = t - 1f
        return 1f + 2.70158f * u * u * u + 1.70158f * u * u
    }

    private fun easeInOut(t: Float): Float = t * t * (3f - 2f * t)

    /** Smoothstep for the fly-on arc. */
    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    private fun spawnStarShower(count: Int, big: Boolean) {
        val rnd = Random(System.nanoTime())
        repeat(count) {
            particles.add(
                Particle(
                    rnd.nextFloat() * width, -dp(30f) - rnd.nextFloat() * dp(80f),
                    (rnd.nextFloat() - 0.5f) * dp(if (big) 70f else 50f),
                    dp(150f) + rnd.nextFloat() * dp(if (big) 220f else 150f),
                    dp(8f) + rnd.nextFloat() * dp(10f),
                    palette[rnd.nextInt(palette.size)],
                    2.4f + rnd.nextFloat() * 1.4f, 3.8f,
                    rnd.nextFloat() < 0.65f, rnd.nextFloat() * 360f
                )
            )
        }
    }

    // ---------------------------------------------------------------- round setup

    private fun startGame() {
        roundIdx = 0
        totalTime = 0f
        praiseIdx = 0
        roundDoneIdx = 0
        playVoice(R.raw.welcome)
        startRound(playPrompt = false)
    }

    private fun startRound(playPrompt: Boolean = true) {
        phase = Phase.PLAY
        roundT = 0f
        idleT = 0f
        spawnT = 0f
        wobbleAmp = 0f
        wobblePhase = 0f
        spinDeg = 0f
        hopY = 0f
        items.clear()
        dragIdx = null

        if (geom.box.width() <= 1f) relayout()
        val def = Animals.get(roundIdx)

        for ((i, g) in def.items.withIndex()) {
            val (x, y) = trayPos(i)
            items.add(Item(g, i, x, y))
        }

        Log.i(TAG, "round=${roundIdx + 1} animal=${def.key} w=$width h=$height")
        for (slot in Slot.values()) {
            val z = geom.zone(slot)
            Log.i(TAG, "slot=$slot x=${geom.anchor(slot).centerX().toInt()} " +
                    "y=${geom.anchor(slot).centerY().toInt()} " +
                    "zone=${z.left.toInt()},${z.top.toInt()}," +
                    "${z.right.toInt()},${z.bottom.toInt()}")
        }
        for (it in items) {
            Log.i(TAG, "item i=${it.slotIdx} slot=${it.def.slot} " +
                    "shape=${it.def.shape} x=${it.x.toInt()} y=${it.y.toInt()}")
        }
        playVoice(def.voice)
        if (playPrompt) playVoice(R.raw.prompt)
    }

    private fun startFinish() {
        phase = Phase.FINISH
        roundT = 0f
        Log.i(TAG, "finish")
        playSfx(sfx.fanfare)
        playVoice(R.raw.finish)
        val rnd = Random(42)
        repeat(90) {
            val x = rnd.nextFloat() * width
            val y = -rnd.nextFloat() * height * 0.5f
            particles.add(
                Particle(
                    x, y,
                    (rnd.nextFloat() - 0.5f) * dp(60f),
                    dp(140f) + rnd.nextFloat() * dp(180f),
                    dp(8f) + rnd.nextFloat() * dp(10f),
                    palette[rnd.nextInt(palette.size)],
                    2.2f + rnd.nextFloat() * 1.6f, 3.8f,
                    rnd.nextFloat() < 0.6f, rnd.nextFloat() * 360f
                )
            )
        }
    }

    // ---------------------------------------------------------------- interaction

    private fun itemRadius(): Float = cardR * 1.6f

    private fun itemAt(x: Float, y: Float): Int? {
        var best: Int? = null
        var bestD = Float.MAX_VALUE
        for ((i, it) in items.withIndex()) {
            if (it.state != Item.State.FREE) continue
            val d = hypot(x - it.x, y - it.y)
            if (d < bestD && d < itemRadius()) {
                best = i
                bestD = d
            }
        }
        return best
    }

    private fun slotAt(x: Float, y: Float): Slot? {
        for (slot in Slot.values()) {
            if (geom.zone(slot).contains(x, y)) return slot
        }
        return null
    }

    private fun animalAt(x: Float, y: Float): Boolean = geom.box.contains(x, y)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                idleT = 0f
                when (phase) {
                    Phase.MENU -> {
                        playSfx(sfx.tap)
                        startGame()
                        return true
                    }
                    Phase.END -> {
                        playSfx(sfx.tap)
                        startGame()
                        return true
                    }
                    Phase.PLAY -> {
                        if (isTimeUp) return true
                        val i = itemAt(event.x, event.y)
                        if (i != null) {
                            dragIdx = i
                            dragX = event.x
                            dragY = event.y
                            dragMoved = false
                            items[i].state = Item.State.DRAG
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            playSfx(sfx.pop, 0.7f, 1.15f)
                            rings.add(
                                Ring(items[i].x, items[i].y, cardR * 1.1f,
                                    0.35f, 0.35f, 0xFFFFB300.toInt())
                            )
                            return true
                        }
                        // tap fallback: tap the animal to dress the next piece
                        if (animalAt(event.x, event.y)) {
                            equipNext()
                            return true
                        }
                        return true
                    }
                    else -> return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                dragIdx?.let { i ->
                    if (hypot(event.x - dragX, event.y - dragY) > dp(8f)) dragMoved = true
                    dragX = event.x
                    dragY = event.y
                    items[i].x = event.x
                    items[i].y = event.y
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val i = dragIdx ?: return true
                dragIdx = null
                if (isTimeUp || phase != Phase.PLAY) {
                    springHome(i, silent = true)
                    return true
                }
                val it = items[i]
                it.x = event.x
                it.y = event.y
                val own = geom.zone(it.def.slot).contains(event.x, event.y)
                val other = slotAt(event.x, event.y)
                Log.i(TAG, "up item=$i slot=${it.def.slot} moved=$dragMoved " +
                        "x=${event.x.toInt()} y=${event.y.toInt()} " +
                        "own=$own other=$other animal=${animalAt(event.x, event.y)}")
                // A tap is "the piece never left its card" - slow or fast
                // release in place both count, so the fallback stays usable
                val (hx, hy) = trayPos(it.slotIdx)
                val atHome = hypot(event.x - hx, event.y - hy) <= itemRadius()
                if (!dragMoved && atHome) {
                    equip(i)
                    return true
                }
                when {
                    // own zone first: the zones overlap by design, so a
                    // piece released on its own spot always wins
                    own -> equip(i)
                    other != null || animalAt(event.x, event.y) -> wrongDrop(i)
                    else -> springHome(i, silent = true)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** Tap fallback: dress the first garment still lying in the tray. */
    private fun equipNext() {
        val next = items.indexOfFirst { it.state == Item.State.FREE }
        if (next >= 0) equip(next)
    }

    private fun equip(i: Int) {
        val it = items[i]
        if (it.state != Item.State.FREE && it.state != Item.State.DRAG) return
        it.state = Item.State.FLY_ON
        it.animT = 0f
        it.fromX = it.x
        it.fromY = it.y
        playSfx(sfx.pop, 0.8f, 1.1f)
        Log.i(TAG, "equip_start round=${roundIdx + 1} item=$i slot=${it.def.slot}")
    }

    private fun snapOn(it: Item) {
        it.state = Item.State.WORN
        val anchor = geom.anchor(it.def.slot)
        playSfx(sfx.ding)
        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        playVoice(slotVoice(it.def.slot))

        // the animal wiggles - phase starts at 0 so nothing jumps
        wobbleAmp = 6.5f
        wobblePhase = 0f

        rings.add(
            Ring(anchor.centerX(), anchor.centerY(), anchor.width() * 0.45f,
                0.45f, 0.45f, 0xFFFFD54F.toInt())
        )
        val rnd = Random(System.nanoTime())
        repeat(10) {
            val ang = rnd.nextFloat() * 6.28f
            val sp = dp(70f) + rnd.nextFloat() * dp(120f)
            particles.add(
                Particle(
                    anchor.centerX(), anchor.centerY(),
                    cos(ang) * sp, sin(ang) * sp - dp(50f),
                    dp(5f) + rnd.nextFloat() * dp(5f),
                    palette[rnd.nextInt(palette.size)],
                    1.0f + rnd.nextFloat() * 0.7f, 1.6f,
                    rnd.nextFloat() < 0.6f, rnd.nextFloat() * 360f
                )
            )
        }
        floatTexts.add(
            FloatText(anchor.centerX(), anchor.top - dp(14f), 1.1f, 1.1f,
                praiseText(), 0xFFFF5C7A.toInt())
        )
        Log.i(TAG, "equip_ok round=${roundIdx + 1} slot=${it.def.slot}")
        if (items.all { i -> i.state == Item.State.WORN }) roundDone()
    }

    private fun praiseText(): String = when (praiseIdx++ % 3) {
        0 -> resources.getString(R.string.praise1)
        1 -> resources.getString(R.string.praise2)
        else -> resources.getString(R.string.praise3)
    }

    private fun springHome(i: Int, silent: Boolean) {
        val it = items[i]
        it.state = Item.State.FLY_HOME
        it.animT = 0f
        it.fromX = it.x
        it.fromY = it.y
        if (!silent) {
            playSfx(sfx.boing, 0.7f)
        }
    }

    private fun wrongDrop(i: Int) {
        springHome(i, silent = false)
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        Log.i(TAG, "wrong_drop round=${roundIdx + 1} item=$i")
        if (roundT - lastRetryVoiceAt > 1.6f) {
            lastRetryVoiceAt = roundT
            playVoice(if (Random.nextBoolean()) R.raw.retry1 else R.raw.retry2)
        }
    }

    private fun roundDone() {
        phase = Phase.ROUND_DONE
        roundT = 0f
        spinDeg = 0f
        hopY = 0f
        Log.i(TAG, "round_done round=${roundIdx + 1} animal=${Animals.get(roundIdx).key}")
        playSfx(sfx.sparkle)
        playVoice(if (roundDoneIdx++ % 2 == 0) R.raw.round_done1 else R.raw.round_done2)
        spawnStarShower(14, big = false)
        floatTexts.add(
            FloatText(geom.box.centerX(), geom.box.top, 1.4f, 1.4f,
                resources.getString(R.string.praise1), 0xFFFF5C7A.toInt())
        )
    }

    // ---------------------------------------------------------------- drawing

    private val bgPaint = Paint()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD
        )
    }

    /** Total animal rotation (celebration spin + post-dress wobble). */
    private val bodyDeg: Float
        get() = spinDeg + (if (wobbleAmp > 0f) sin(wobblePhase) * wobbleAmp else 0f)

    /** Map a point from body space to screen space (rotation + hop). */
    private fun bodyPoint(x: Float, y: Float): Pair<Float, Float> {
        val px = geom.box.centerX()
        val py = geom.box.bottom
        val rad = Math.toRadians(bodyDeg.toDouble())
        val dx = x - px
        val dy = y - py
        val rx = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val ry = (dx * sin(rad) + dy * cos(rad)).toFloat()
        return px + rx to py + ry - hopY
    }

    private fun bodyRect(r: RectF): RectF {
        val (cx, cy) = bodyPoint(r.centerX(), r.centerY())
        return RectF(cx - r.width() / 2, cy - r.height() / 2,
            cx + r.width() / 2, cy + r.height() / 2)
    }

    private fun lerpRect(a: RectF, b: RectF, t: Float): RectF = RectF(
        lerp(a.left, b.left, t), lerp(a.top, b.top, t),
        lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t)
    )

    private fun itemRect(it: Item): RectF {
        val side = cardR * 1.95f
        val anchor = geom.anchor(it.def.slot)
        return when (it.state) {
            Item.State.WORN -> anchor
            Item.State.FLY_ON -> {
                val from = RectF(it.fromX - side / 2, it.fromY - side / 2,
                    it.fromX + side / 2, it.fromY + side / 2)
                lerpRect(from, bodyRect(anchor), smooth(it.animT))
            }
            Item.State.FLY_HOME -> {
                val (hx, hy) = trayPos(it.slotIdx)
                val to = RectF(hx - side / 2, hy - side / 2, hx + side / 2, hy + side / 2)
                lerpRect(bodyRect(anchor), to, easeOutBack(it.animT))
            }
            else -> {
                var s = 1f
                if (it.spawnT < 1f) s = easeOutBack(it.spawnT).coerceAtMost(1.15f)
                val w = side * s
                RectF(it.x - w / 2, it.y - w / 2, it.x + w / 2, it.y + w / 2)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawBackground(canvas)

        when (phase) {
            Phase.MENU -> drawMenu(canvas)
            Phase.END -> drawEnd(canvas)
            else -> {
                drawFloorShadow(canvas)
                drawAnimalGroup(canvas)
                drawTrayCards(canvas)
                drawTrayItems(canvas)
                drawBanner(canvas)
            }
        }

        drawParticles(canvas)
        drawFloatTexts(canvas)

        drawTimerChip(canvas)
        if (isTimeUp) drawTimeUp(canvas)
    }

    private fun drawBackground(canvas: Canvas) {
        val shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            0xFFFFE8C8.toInt(), 0xFFFDF3E3.toInt(),
            Shader.TileMode.CLAMP
        )
        bgPaint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        bgPaint.shader = null
    }

    /**
     * The animal plus everything it wears, under one transform so the
     * wobble / celebration spin carries the clothes with the body.
     */
    private fun drawAnimalGroup(canvas: Canvas) {
        val def = Animals.get(roundIdx)
        canvas.save()
        val deg = bodyDeg
        if (deg != 0f) canvas.rotate(deg, geom.box.centerX(), geom.box.bottom)
        if (hopY != 0f) canvas.translate(0f, -hopY)

        animalArt.drawBase(canvas, geom, def)
        drawWorn(canvas, Slot.BOTTOM)
        drawWorn(canvas, Slot.SHOES)
        drawWorn(canvas, Slot.TOP)
        animalArt.drawHead(canvas, geom, def, blink = blinking,
            happy = phase == Phase.ROUND_DONE || phase == Phase.FINISH)
        drawWorn(canvas, Slot.HAT)

        canvas.restore()
    }

    private fun drawWorn(canvas: Canvas, slot: Slot) {
        for (it in items) {
            if (it.def.slot != slot) continue
            if (it.state == Item.State.WORN) {
                garmentArt.draw(canvas, it.def.shape, geom.anchor(slot),
                    it.def.color, it.def.accent)
            }
        }
    }

    private fun drawFloorShadow(canvas: Canvas) {
        fillPaint.color = 0x22000000
        canvas.drawOval(
            RectF(
                geom.box.centerX() - geom.w * 0.30f, geom.box.bottom - geom.h * 0.025f,
                geom.box.centerX() + geom.w * 0.30f, geom.box.bottom + geom.h * 0.030f
            ), fillPaint
        )
    }

    private fun drawTrayCards(canvas: Canvas) {
        for (i in 0 until 3) {
            val (x, y) = trayPos(i)
            fillPaint.color = 0x59FFFFFF
            val r = RectF(x - cardR, y - cardR, x + cardR, y + cardR)
            canvas.drawRoundRect(r, cardR * 0.34f, cardR * 0.34f, fillPaint)
            strokePaint.color = 0x33000000
            strokePaint.strokeWidth = 2f * density
            canvas.drawRoundRect(r, cardR * 0.34f, cardR * 0.34f, strokePaint)
        }
    }

    private fun drawTrayItems(canvas: Canvas) {
        // Everything except WORN lives in screen space (worn pieces are
        // drawn inside the animal transform so they wiggle with the body).
        for (it in items) {
            if (it.state == Item.State.WORN) continue
            garmentArt.draw(canvas, it.def.shape, itemRect(it),
                it.def.color, it.def.accent)
        }
    }

    private fun drawBanner(canvas: Canvas) {
        textPaint.color = 0xFF8D6E63.toInt()
        textPaint.textSize = dp(18f)
        canvas.drawText(
            resources.getString(R.string.round_progress, roundIdx + 1, Animals.N_ROUNDS),
            width / 2f, height * 0.075f, textPaint
        )
    }

    private fun drawMenu(canvas: Canvas) {
        val cx = width / 2f
        textPaint.color = 0xFF0277BD.toInt()
        textPaint.textSize = dp(44f)
        canvas.drawText(resources.getString(R.string.menu_title),
            cx, height * 0.16f, textPaint)
        textPaint.color = 0xFFEF6C00.toInt()
        textPaint.textSize = dp(22f)
        canvas.drawText(resources.getString(R.string.menu_subtitle),
            cx, height * 0.22f, textPaint)

        // the big start button IS a dressed animal (no text button)
        val def = Animals.get(0)
        val bh = height * 0.42f
        val bw = bh * 0.62f
        val top = height * 0.30f
        val box = RectF(cx - bw / 2, top, cx + bw / 2, top + bh)
        val g = AnimalRenderer.Geom(box)
        val t = roundT
        val bob = sin(t * 2.4f) * dp(9f)
        canvas.save()
        canvas.translate(0f, bob)
        fillPaint.color = 0x22000000
        canvas.drawOval(
            RectF(cx - bw * 0.32f, box.bottom - bh * 0.02f,
                cx + bw * 0.32f, box.bottom + bh * 0.03f), fillPaint)
        animalArt.drawBase(canvas, g, def)
        garmentArt.draw(canvas, def.item(Slot.BOTTOM).shape, g.anchor(Slot.BOTTOM),
            def.item(Slot.BOTTOM).color, def.item(Slot.BOTTOM).accent)
        garmentArt.draw(canvas, def.item(Slot.TOP).shape, g.anchor(Slot.TOP),
            def.item(Slot.TOP).color, def.item(Slot.TOP).accent)
        animalArt.drawHead(canvas, g, def, blink = false, happy = true)
        garmentArt.draw(canvas, def.item(Slot.HAT).shape, g.anchor(Slot.HAT),
            def.item(Slot.HAT).color, def.item(Slot.HAT).accent)
        canvas.restore()

        // pulsing ring around the button
        val pulse = 1f + 0.06f * sin(t * 3f)
        strokePaint.color = 0x66FF8A65
        strokePaint.strokeWidth = dp(5f)
        canvas.drawCircle(cx, top + bh * 0.55f, bw * 0.62f * pulse, strokePaint)
    }

    private fun drawEnd(canvas: Canvas) {
        val cx = width / 2f
        textPaint.color = 0xFF0277BD.toInt()
        textPaint.textSize = dp(46f)
        canvas.drawText(resources.getString(R.string.end_title),
            cx, height * 0.26f, textPaint)
        textPaint.color = 0xFFEF6C00.toInt()
        textPaint.textSize = dp(24f)
        canvas.drawText(resources.getString(R.string.end_subtitle),
            cx, height * 0.33f, textPaint)

        // three happy dressed animals sway together
        val picks = intArrayOf(0, 4, 9)
        for ((i, idx) in picks.withIndex()) {
            val def = Animals.get(idx)
            val bh = height * 0.24f
            val bw = bh * 0.62f
            val x = cx + (i - 1) * width * 0.30f
            val top = height * 0.44f
            val box = RectF(x - bw / 2, top, x + bw / 2, top + bh)
            val g = AnimalRenderer.Geom(box)
            val tilt = sin(roundT * 3f + i * 1.2f) * 7f
            canvas.save()
            canvas.rotate(tilt, x, box.bottom)
            animalArt.drawBase(canvas, g, def)
            garmentArt.draw(canvas, def.item(Slot.BOTTOM).shape, g.anchor(Slot.BOTTOM),
                def.item(Slot.BOTTOM).color, def.item(Slot.BOTTOM).accent)
            garmentArt.draw(canvas, def.item(Slot.SHOES).shape, g.anchor(Slot.SHOES),
                def.item(Slot.SHOES).color, def.item(Slot.SHOES).accent)
            garmentArt.draw(canvas, def.item(Slot.TOP).shape, g.anchor(Slot.TOP),
                def.item(Slot.TOP).color, def.item(Slot.TOP).accent)
            animalArt.drawHead(canvas, g, def, blink = false, happy = true)
            garmentArt.draw(canvas, def.item(Slot.HAT).shape, g.anchor(Slot.HAT),
                def.item(Slot.HAT).color, def.item(Slot.HAT).accent)
            canvas.restore()
        }

        textPaint.color = 0xFF8D6E63.toInt()
        textPaint.textSize = dp(21f)
        canvas.drawText(resources.getString(R.string.end_again),
            cx, height * 0.80f, textPaint)
    }

    private fun drawParticles(canvas: Canvas) {
        for (p in particles) {
            val a = (255f * (p.life / p.maxLife)).toInt().coerceIn(0, 255)
            if (p.star) {
                drawStar(canvas, p.x, p.y, p.size,
                    (a shl 24) or (p.color and 0x00FFFFFF), p.rot)
            } else {
                fillPaint.color = (a shl 24) or (p.color and 0x00FFFFFF)
                canvas.save()
                canvas.translate(p.x, p.y)
                canvas.rotate(p.rot)
                canvas.drawRect(-p.size, -p.size * 0.6f, p.size, p.size * 0.6f, fillPaint)
                canvas.restore()
            }
        }
        for (r in rings) {
            val t = 1f - r.life / r.maxLife
            strokePaint.color = ((255f * (1f - t)).toInt() shl 24) or
                    (r.color and 0x00FFFFFF)
            strokePaint.strokeWidth = dp(3f)
            canvas.drawCircle(r.x, r.y, r.r0 * (0.7f + t * 1.1f), strokePaint)
        }
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int,
                         rot: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rot)
        val p = Path()
        for (i in 0 until 10) {
            val ang = Math.PI / 5 * i - Math.PI / 2
            val rr = if (i % 2 == 0) r else r * 0.45f
            val x = (cos(ang) * rr).toFloat()
            val y = (sin(ang) * rr).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        fillPaint.color = color
        canvas.drawPath(p, fillPaint)
        canvas.restore()
    }

    private fun drawFloatTexts(canvas: Canvas) {
        for (f in floatTexts) {
            val a = (255f * (f.life / f.maxLife)).toInt().coerceIn(0, 255)
            textPaint.color = (a shl 24) or (f.color and 0x00FFFFFF)
            textPaint.textSize = dp(26f)
            canvas.drawText(f.text, f.x, f.y, textPaint)
        }
    }

    private fun drawTimerChip(canvas: Canvas) {
        if (phase == Phase.MENU) return
        val remain = (SESSION_SECONDS - totalTime).coerceAtLeast(0f)
        val mm = (remain / 60f).toInt()
        val ss = (remain % 60f).toInt()
        val label = "%d:%02d".format(mm, ss)
        val cx = width - dp(58f)
        val cy = dp(30f)
        fillPaint.color = 0x55FFFFFF
        val rect = RectF(cx - dp(42f), cy - dp(17f), cx + dp(42f), cy + dp(17f))
        canvas.drawRoundRect(rect, dp(14f), dp(14f), fillPaint)
        textPaint.color = 0xFF6D4C41.toInt()
        textPaint.textSize = dp(16f)
        canvas.drawText(label, cx, cy + dp(6f), textPaint)
    }

    @Suppress("DEPRECATION")
    private fun drawTimeUp(canvas: Canvas) {
        fillPaint.color = 0xB3FFFFFF.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)
        textPaint.color = 0xFFEF6C00.toInt()
        textPaint.textSize = dp(52f)
        canvas.drawText(resources.getString(R.string.time_up),
            width / 2f, height * 0.42f, textPaint)
        textPaint.color = 0xFF8D6E63.toInt()
        textPaint.textSize = dp(24f)
        canvas.drawText(resources.getString(R.string.time_up_sub),
            width / 2f, height * 0.50f, textPaint)
    }

    private companion object {
        private const val TAG = "DressAnimals"
        private const val SESSION_SECONDS = 600f
    }
}
