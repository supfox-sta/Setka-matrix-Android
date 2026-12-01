/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.textcomposer.components.markdown

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.style.DynamicDrawableSpan
import android.widget.TextView
import androidx.compose.runtime.compositionLocalOf

/** Resolves ":name:" tokens of custom emoji to pictures so the composer can show them instead of plain text. */
interface ComposerEmojiRenderer {
    /** All known tokens, e.g. ":party_parrot:". */
    val tokens: Set<String>

    /** Loads the picture for [token]; [onReady] may be called later, on any thread. */
    fun load(token: String, sizePx: Int, onReady: (Drawable) -> Unit)
}

val LocalComposerEmoji = compositionLocalOf<ComposerEmojiRenderer?> { null }

private val tokenRegex = Regex(":[^\\s:]{1,64}:")

internal class ComposerEmojiSpan(
    val token: String,
    private val sizePx: Int,
) : DynamicDrawableSpan(ALIGN_BOTTOM) {
    @Volatile
    var picture: Drawable? = null

    private val empty = object : Drawable() {
        override fun draw(canvas: Canvas) = Unit
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSPARENT
    }.also { it.setBounds(0, 0, sizePx, sizePx) }

    override fun getDrawable(): Drawable = picture ?: empty

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        val d = getDrawable()
        canvas.save()
        canvas.translate(x, (bottom - sizePx - paint.fontMetricsInt.descent / 2).toFloat())
        d.draw(canvas)
        canvas.restore()
    }

    override fun getSize(
        paint: Paint,
        text: CharSequence?,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int = sizePx
}

/** Shows every known ":token:" in [editable] as a picture. Safe to call after each edit. */
internal fun Editable.applyComposerEmoji(renderer: ComposerEmojiRenderer?, view: TextView) {
    if (renderer == null) return
    val existing = getSpans(0, length, ComposerEmojiSpan::class.java)
    val sizePx = (view.textSize * 1.35f).toInt().coerceAtLeast(24)
    val wanted = ArrayList<Triple<Int, Int, String>>()
    tokenRegex.findAll(this).forEach { m ->
        if (m.value in renderer.tokens) wanted.add(Triple(m.range.first, m.range.last + 1, m.value))
    }
    // Drop spans whose text changed or disappeared.
    existing.forEach { span ->
        val s = getSpanStart(span)
        val e = getSpanEnd(span)
        val still = wanted.any { it.first == s && it.second == e && it.third == span.token }
        if (!still) removeSpan(span)
    }
    wanted.forEach { (start, end, token) ->
        val has = getSpans(start, end, ComposerEmojiSpan::class.java).any { getSpanStart(it) == start && getSpanEnd(it) == end }
        if (has) return@forEach
        val span = ComposerEmojiSpan(token, sizePx)
        setSpan(span, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        renderer.load(token, sizePx) { drawable ->
            drawable.setBounds(0, 0, sizePx, sizePx)
            span.picture = drawable
            view.post { view.invalidate() }
        }
    }
}
