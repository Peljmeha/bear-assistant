package com.bear.assistant

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

class AvatarView(context: Context, private val sizePx: Int) : FrameLayout(context) {
    private val holder = FrameLayout(context)
    private val image = ImageView(context)
    private val emoji = TextView(context)
    private val prop = TextView(context)
    private val wand = TextView(context)
    private val sparks = TextView(context)
    private var item: Avatars.Item = Avatars.all[0]
    private var pose = "idle"
    private var breathe: ObjectAnimator? = null
    private var shake: ObjectAnimator? = null

    init {
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        image.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        image.clipToOutline = true
        holder.addView(image, FrameLayout.LayoutParams(sizePx, sizePx))

        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(0x33808080)
        emoji.background = bg
        emoji.gravity = Gravity.CENTER
        emoji.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx * 0.55f)
        holder.addView(emoji, FrameLayout.LayoutParams(sizePx, sizePx))

        prop.text = "💻"
        prop.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx * 0.3f)
        prop.visibility = View.GONE
        holder.addView(
            prop,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            )
        )
        addView(holder, FrameLayout.LayoutParams(sizePx, sizePx))

        wand.text = "🪄"
        wand.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx * 0.45f)
        wand.visibility = View.GONE
        addView(
            wand,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            )
        )

        sparks.text = "✨"
        sparks.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx * 0.6f)
        sparks.visibility = View.GONE
        addView(
            sparks,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        render()
    }

    fun setAvatar(id: String, animated: Boolean = false) {
        val next = Avatars.byId(id)
        if (!animated) {
            item = next
            render()
            startLoops()
        } else {
            playWand {
                item = next
                render()
            }
        }
    }

    fun setPose(p: String) {
        pose = p
        render()
        startLoops()
    }

    private fun render() {
        val dark = context.getSharedPreferences("bear", Context.MODE_PRIVATE)
            .getBoolean("dark", false)
        var resId = 0
        val base = item.imageBase
        if (base != null) {
            val suffix = if (pose == "typing") "_typing" else "_idle"
            if (dark) {
                resId = context.resources.getIdentifier(
                    base + suffix + "_dark", "drawable", context.packageName
                )
            }
            if (resId == 0) {
                resId = context.resources.getIdentifier(
                    base + suffix, "drawable", context.packageName
                )
            }
        }
        if (resId != 0) {
            image.setImageResource(resId)
            image.visibility = View.VISIBLE
            emoji.visibility = View.GONE
            prop.visibility = View.GONE
        } else {
            image.visibility = View.GONE
            emoji.visibility = View.VISIBLE
            emoji.text = item.emoji
            prop.visibility = if (pose == "typing") View.VISIBLE else View.GONE
        }
    }

    private fun startLoops() {
        if (breathe == null) {
            breathe = ObjectAnimator.ofPropertyValuesHolder(
                holder,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f)
            ).apply {
                duration = 1600
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
        }
        if (breathe?.isStarted != true) breathe?.start()
        if (pose == "typing") {
            if (shake == null) {
                shake = ObjectAnimator.ofFloat(holder, View.TRANSLATION_Y, 0f, -sizePx * 0.025f).apply {
                    duration = 140
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                }
            }
            if (shake?.isStarted != true) shake?.start()
        } else {
            shake?.cancel()
            holder.translationY = 0f
        }
    }

    private fun stopLoops() {
        breathe?.cancel()
        shake?.cancel()
        holder.scaleX = 1f
        holder.scaleY = 1f
        holder.translationY = 0f
    }

    private fun playWand(swap: () -> Unit) {
        stopLoops()
        wand.visibility = View.VISIBLE
        wand.alpha = 0f
        wand.rotation = -50f
        sparks.visibility = View.VISIBLE
        sparks.alpha = 0f
        sparks.scaleX = 0.4f
        sparks.scaleY = 0.4f
        wand.animate().alpha(1f).rotation(40f).setDuration(450).start()
        sparks.animate().alpha(1f).scaleX(1.2f).scaleY(1.2f).setDuration(450).start()
        holder.animate().scaleX(0.3f).scaleY(0.3f).alpha(0f).setDuration(450).withEndAction {
            swap()
            holder.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(350).start()
            wand.animate().alpha(0f).setDuration(350).start()
            sparks.animate().alpha(0f).scaleX(1.6f).scaleY(1.6f).setDuration(450).withEndAction {
                wand.visibility = View.GONE
                sparks.visibility = View.GONE
                startLoops()
            }.start()
        }.start()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startLoops()
    }

    override fun onDetachedFromWindow() {
        stopLoops()
        super.onDetachedFromWindow()
    }
}
