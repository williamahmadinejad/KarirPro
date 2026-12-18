package com.example.karirpro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ConfettiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var rotation: Float,
        var vRot: Float,
        val color: Int,
        val isCircle: Boolean
    )

    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var isAnimating = false

    private val palette = listOf(
        Color.parseColor("#10B981"),
        Color.parseColor("#2563EB"),
        Color.parseColor("#F59E0B"),
        Color.parseColor("#EC4899"),
        Color.parseColor("#8B5CF6"),
        Color.parseColor("#06B6D4")
    )

    fun burst() {
        particles.clear()
        val startX = if (width > 0) width / 2f else 500f
        val startY = if (height > 0) height * 0.28f else 350f

        repeat(75) {
            val angle = Random.nextDouble(0.0, Math.PI * 2)
            val speed = Random.nextFloat() * 18f + 6f
            particles.add(
                Particle(
                    x = startX,
                    y = startY,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat() - 8f,
                    size = Random.nextFloat() * 12f + 8f,
                    rotation = Random.nextFloat() * 360f,
                    vRot = Random.nextFloat() * 14f - 7f,
                    color = palette.random(),
                    isCircle = Random.nextBoolean()
                )
            )
        }
        isAnimating = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isAnimating || particles.isEmpty()) return

        var anyVisible = false
        for (p in particles) {
            p.x += p.vx
            p.y += p.vy
            p.vy += 0.65f
            p.vx *= 0.98f
            p.rotation += p.vRot

            if (p.y < height + 50f) {
                anyVisible = true
                paint.color = p.color
                canvas.save()
                canvas.translate(p.x, p.y)
                canvas.rotate(p.rotation)
                if (p.isCircle) {
                    canvas.drawCircle(0f, 0f, p.size / 2f, paint)
                } else {
                    canvas.drawRect(-p.size / 2f, -p.size / 3f, p.size / 2f, p.size / 3f, paint)
                }
                canvas.restore()
            }
        }

        if (anyVisible) {
            postInvalidateOnAnimation()
        } else {
            isAnimating = false
        }
    }
}