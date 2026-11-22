package com.studycompanion.ui.notes

import android.graphics.Typeface
import android.text.Editable
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class RichKind(val code: String) {
    BOLD("b"), ITALIC("i"), UNDERLINE("u"), STRIKE("s"), COLOR("c"), HIGHLIGHT("g"), HEADING("h"), CODE("k")
}

// Our own span types, so the keyboard's and spell checker's spans are never mistaken for formatting.
class RtBold : StyleSpan(Typeface.BOLD)
class RtItalic : StyleSpan(Typeface.ITALIC)
class RtUnderline : UnderlineSpan()
class RtStrike : StrikethroughSpan()
class RtColor(color: Int) : ForegroundColorSpan(color)
class RtHighlight(color: Int) : BackgroundColorSpan(color)

class RtHeading : MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) = style(paint)
    override fun updateDrawState(paint: TextPaint) = style(paint)
    private fun style(paint: TextPaint) {
        paint.textSize *= 1.4f
        paint.typeface = Typeface.create(paint.typeface, Typeface.BOLD)
    }
}

/** Inline code: monospace text on a faint grey background that works in both themes. */
class RtCode : MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) = mono(paint)
    override fun updateDrawState(paint: TextPaint) {
        mono(paint)
        paint.bgColor = 0x33808080
    }

    private fun mono(paint: TextPaint) {
        val style = paint.typeface?.style ?: Typeface.NORMAL // keeps bold or italic if they are on too
        paint.typeface = Typeface.create(Typeface.MONOSPACE, style)
    }
}

/**
 * Word-style formatting for a text box. Toggles apply to the selection, or, with no selection,
 * to the text typed next. The text box itself only ever shows the formatted result.
 */
class RichTextController(
    private val edit: RichEditText,
    private val onStateChanged: () -> Unit,
    private val onContentChanged: () -> Unit
) {

    private class Typing {
        var bold = false
        var italic = false
        var underline = false
        var strike = false
        var code = false
        var color: Int? = null
        var highlight: Int? = null
        var heading = false
    }

    private val typing = Typing()
    private var suppress = false
    private var inChange = false
    private var changeStart = 0
    private var changeCount = 0

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            inChange = true
        }

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            changeStart = start
            changeCount = count
        }

        override fun afterTextChanged(e: Editable) {
            try {
                if (!suppress && changeCount > 0) afterInsert(e, changeStart, changeStart + changeCount)
            } finally {
                inChange = false
            }
        }
    }

    fun attach() {
        edit.addTextChangedListener(watcher)
        edit.onSelectionChangedListener = { _, _ ->
            if (!inChange && !suppress) syncFromSelection()
            onStateChanged()
        }
    }

    fun isActive(kind: RichKind): Boolean = when (kind) {
        RichKind.BOLD -> typing.bold
        RichKind.ITALIC -> typing.italic
        RichKind.UNDERLINE -> typing.underline
        RichKind.STRIKE -> typing.strike
        RichKind.CODE -> typing.code
        RichKind.COLOR -> typing.color != null
        RichKind.HIGHLIGHT -> typing.highlight != null
        RichKind.HEADING -> typing.heading
    }

    fun plainText(): String = edit.text?.toString().orEmpty()

    // ---- Toolbar actions -------------------------------------------------------------------

    /** Bold, italic, underline, strikethrough or code. */
    fun toggle(kind: RichKind) {
        val text = edit.text ?: return
        val a = minOf(edit.selectionStart, edit.selectionEnd)
        val b = maxOf(edit.selectionStart, edit.selectionEnd)
        val turnOn: Boolean
        if (a != b) {
            turnOn = !fullyCovered(text, kind, a, b)
            applyKind(text, kind, a, b, turnOn)
            onContentChanged()
        } else {
            turnOn = !isActive(kind)
        }
        when (kind) {
            RichKind.BOLD -> typing.bold = turnOn
            RichKind.ITALIC -> typing.italic = turnOn
            RichKind.UNDERLINE -> typing.underline = turnOn
            RichKind.STRIKE -> typing.strike = turnOn
            RichKind.CODE -> typing.code = turnOn
            else -> Unit
        }
        onStateChanged()
    }

    /** Text color or highlight. Pass null to remove it. */
    fun setValue(kind: RichKind, value: Int?) {
        val text = edit.text ?: return
        val a = minOf(edit.selectionStart, edit.selectionEnd)
        val b = maxOf(edit.selectionStart, edit.selectionEnd)
        if (a != b) {
            applyKind(text, kind, a, b, value != null, value ?: 0)
            onContentChanged()
        }
        if (kind == RichKind.COLOR) typing.color = value else typing.highlight = value
        onStateChanged()
    }

    fun toggleHeading() {
        val text = edit.text ?: return
        val a = minOf(edit.selectionStart, edit.selectionEnd)
        val b = maxOf(edit.selectionStart, edit.selectionEnd)
        val pStart = text.lastIndexOf('\n', a - 1) + 1
        val nl = text.indexOf('\n', b)
        val pEnd = if (nl == -1) text.length else nl
        if (pEnd > pStart) {
            val turnOn = !fullyCovered(text, RichKind.HEADING, pStart, pEnd)
            applyKind(text, RichKind.HEADING, pStart, pEnd, turnOn)
            typing.heading = turnOn
            onContentChanged()
        } else {
            typing.heading = !typing.heading // empty line: applies to what is typed next
        }
        onStateChanged()
    }

    fun toggleBullet() = toggleList(numbered = false)

    fun toggleNumbered() = toggleList(numbered = true)

    /**
     * Turns the selected lines into a bullet or numbered list, or back to plain lines if they
     * already are one. Switching between the two kinds swaps the prefix.
     */
    private fun toggleList(numbered: Boolean) {
        val text = edit.text ?: return
        val a = minOf(edit.selectionStart, edit.selectionEnd)
        val b = maxOf(edit.selectionStart, edit.selectionEnd)

        val starts = mutableListOf<Int>()
        var p = text.lastIndexOf('\n', a - 1) + 1
        while (true) {
            starts.add(p)
            val nl = text.indexOf('\n', p)
            if (nl == -1 || nl >= b) break
            p = nl + 1
        }

        fun existingLength(start: Int): Int =
            if (text.startsWith(BULLET, start)) BULLET.length else numberLength(text, start)

        val alreadyThisKind = starts.all {
            if (numbered) numberLength(text, it) > 0 else text.startsWith(BULLET, it)
        }
        val oldLengths = starts.map { existingLength(it) }

        suppress = true
        try {
            for (i in starts.indices.reversed()) { // from the end, so earlier positions stay valid
                val start = starts[i]
                if (oldLengths[i] > 0) text.delete(start, start + oldLengths[i])
                if (!alreadyThisKind) text.insert(start, if (numbered) "${i + 1}. " else BULLET)
            }
        } finally {
            suppress = false
        }

        if (a == b) {
            val lineStart = starts.first()
            val old = oldLengths.first()
            val new = if (alreadyThisKind) 0 else if (numbered) "1. ".length else BULLET.length
            edit.setSelection(if (a < lineStart + old) lineStart + new else a + new - old)
        }
        onContentChanged()
        onStateChanged()
    }

    // ---- Saving and loading ----------------------------------------------------------------

    /** The formatting as JSON, saved next to the plain text. */
    fun serialize(): String {
        val text = edit.text ?: return ""
        val items = text.getSpans(0, text.length, Any::class.java)
            .mapNotNull { span -> kindOf(span)?.let { Triple(it, span, text.getSpanStart(span)) } }
            .sortedWith(compareBy({ it.third }, { it.first.ordinal }))
        if (items.isEmpty()) return ""

        val array = JSONArray()
        for ((kind, span, start) in items) {
            val end = text.getSpanEnd(span)
            if (end <= start) continue
            val obj = JSONObject().put("t", kind.code).put("s", start).put("e", end)
            if (kind == RichKind.COLOR || kind == RichKind.HIGHLIGHT) obj.put("v", valueOf(span))
            array.put(obj)
        }
        return array.toString()
    }

    fun load(plain: String, json: String) {
        suppress = true
        try {
            edit.setText(plain)
            val text = edit.text ?: return
            if (json.isNotBlank()) {
                try {
                    val array = JSONArray(json)
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val kind = RichKind.entries.firstOrNull { it.code == obj.optString("t") } ?: continue
                        val s = obj.optInt("s").coerceIn(0, text.length)
                        val e = obj.optInt("e").coerceIn(0, text.length)
                        if (e > s) text.setSpan(create(kind, obj.optInt("v")), s, e, FLAGS)
                    }
                } catch (_: JSONException) {
                    // A damaged formatting list only loses the formatting, never the text.
                }
            }
            edit.setSelection(text.length)
        } finally {
            suppress = false
        }
        syncFromSelection()
        onStateChanged()
    }

    // ---- Internals -------------------------------------------------------------------------

    /** Newly typed or pasted text takes the current typing style; also handles Enter and headings. */
    private fun afterInsert(e: Editable, start: Int, end: Int) {
        val inserted = e.subSequence(start, end).toString()
        val hasNewline = inserted.contains('\n')
        if (hasNewline) typing.heading = false

        applyKind(e, RichKind.BOLD, start, end, typing.bold)
        applyKind(e, RichKind.ITALIC, start, end, typing.italic)
        applyKind(e, RichKind.UNDERLINE, start, end, typing.underline)
        applyKind(e, RichKind.STRIKE, start, end, typing.strike)
        applyKind(e, RichKind.CODE, start, end, typing.code)
        applyKind(e, RichKind.COLOR, start, end, typing.color != null, typing.color ?: 0)
        applyKind(e, RichKind.HIGHLIGHT, start, end, typing.highlight != null, typing.highlight ?: 0)

        if (!hasNewline) {
            // A heading belongs to the whole line, so keep it across everything typed in it.
            val pStart = e.lastIndexOf('\n', start - 1) + 1
            val nl = e.indexOf('\n', minOf(end, e.length))
            val pEnd = if (nl == -1) e.length else nl
            if (pEnd > pStart &&
                (typing.heading || spansOf(e, RichKind.HEADING, pStart, pEnd).isNotEmpty())
            ) {
                applyKind(e, RichKind.HEADING, pStart, pEnd, true)
            }
        }
        if (inserted == "\n") continueList(e, start)
    }

    /** Length of a number prefix such as "12. " at the start of a line, or 0 if there is none. */
    private fun numberLength(text: CharSequence, lineStart: Int): Int {
        var i = lineStart
        while (i < text.length && text[i].isDigit()) i++
        return if (i > lineStart && text.startsWith(". ", i)) (i - lineStart) + 2 else 0
    }

    /**
     * Enter on a bullet or numbered line starts the next item. Enter on an empty item ends the list.
     * The new line sits right after [newlineIndex].
     */
    private fun continueList(e: Editable, newlineIndex: Int) {
        val prevStart = e.lastIndexOf('\n', newlineIndex - 1) + 1
        val prefixLength: Int
        val nextPrefix: String
        if (e.startsWith(BULLET, prevStart)) {
            prefixLength = BULLET.length
            nextPrefix = BULLET
        } else {
            val length = numberLength(e, prevStart)
            if (length == 0) return
            val number = e.subSequence(prevStart, prevStart + length - 2).toString().toIntOrNull() ?: return
            prefixLength = length
            nextPrefix = "${number + 1}. "
        }

        suppress = true
        try {
            if (newlineIndex - prevStart == prefixLength) {
                e.delete(prevStart, newlineIndex + 1)
                edit.setSelection(prevStart)
            } else {
                e.insert(newlineIndex + 1, nextPrefix)
                edit.setSelection(newlineIndex + 1 + nextPrefix.length)
            }
        } finally {
            suppress = false
        }
    }

    /** Makes the buttons reflect the text under the cursor or selection. */
    private fun syncFromSelection() {
        val text = edit.text ?: return
        if (text.isEmpty()) return
        val a = minOf(edit.selectionStart, edit.selectionEnd)
        val b = maxOf(edit.selectionStart, edit.selectionEnd)
        if (a < 0) return
        val from: Int
        val to: Int
        if (a != b) {
            from = a
            to = b
        } else {
            from = if (a > 0) a - 1 else 0
            to = from + 1
        }
        typing.bold = fullyCovered(text, RichKind.BOLD, from, to)
        typing.italic = fullyCovered(text, RichKind.ITALIC, from, to)
        typing.underline = fullyCovered(text, RichKind.UNDERLINE, from, to)
        typing.strike = fullyCovered(text, RichKind.STRIKE, from, to)
        typing.code = fullyCovered(text, RichKind.CODE, from, to)
        typing.color = spansOf(text, RichKind.COLOR, from, to).firstOrNull()?.let { valueOf(it) }
        typing.highlight = spansOf(text, RichKind.HIGHLIGHT, from, to).firstOrNull()?.let { valueOf(it) }

        val pStart = text.lastIndexOf('\n', a - 1) + 1
        val nl = text.indexOf('\n', a)
        val pEnd = if (nl == -1) text.length else nl
        typing.heading = pEnd > pStart && spansOf(text, RichKind.HEADING, pStart, pEnd).isNotEmpty()
    }

    /** Sets or clears one kind of formatting on a range, splitting and merging spans as needed. */
    private fun applyKind(text: Editable, kind: RichKind, start: Int, end: Int, on: Boolean, value: Int = 0) {
        if (start >= end) return

        // Remove the kind inside the range, keeping any parts that stick out on either side.
        for (span in spansOf(text, kind, start, end)) {
            val s = text.getSpanStart(span)
            val e = text.getSpanEnd(span)
            val v = valueOf(span)
            text.removeSpan(span)
            if (s < start) text.setSpan(create(kind, v), s, start, FLAGS)
            if (e > end) text.setSpan(create(kind, v), end, e, FLAGS)
        }
        if (!on) return

        // Join with touching spans of the same kind, so typing does not create one span per letter.
        var newStart = start
        var newEnd = end
        val from = maxOf(0, start - 1)
        val to = minOf(text.length, end + 1)
        for (span in text.getSpans(from, to, Any::class.java)) {
            if (kindOf(span) != kind || valueOf(span) != value) continue
            val s = text.getSpanStart(span)
            val e = text.getSpanEnd(span)
            if (e == start) {
                newStart = s
                text.removeSpan(span)
            } else if (s == end) {
                newEnd = e
                text.removeSpan(span)
            }
        }
        text.setSpan(create(kind, value), newStart, newEnd, FLAGS)
    }

    private fun spansOf(text: Spanned, kind: RichKind, start: Int, end: Int): List<Any> =
        text.getSpans(start, end, Any::class.java).filter { kindOf(it) == kind }

    private fun fullyCovered(text: Spanned, kind: RichKind, start: Int, end: Int): Boolean {
        if (start >= end) return false
        val ranges = spansOf(text, kind, start, end)
            .map { text.getSpanStart(it) to text.getSpanEnd(it) }
            .sortedBy { it.first }
        var covered = start
        for ((s, e) in ranges) {
            if (s > covered) return false
            covered = maxOf(covered, e)
            if (covered >= end) return true
        }
        return covered >= end
    }

    private fun kindOf(span: Any): RichKind? = when (span) {
        is RtBold -> RichKind.BOLD
        is RtItalic -> RichKind.ITALIC
        is RtUnderline -> RichKind.UNDERLINE
        is RtStrike -> RichKind.STRIKE
        is RtColor -> RichKind.COLOR
        is RtHighlight -> RichKind.HIGHLIGHT
        is RtHeading -> RichKind.HEADING
        is RtCode -> RichKind.CODE
        else -> null
    }

    private fun valueOf(span: Any): Int = when (span) {
        is RtColor -> span.foregroundColor
        is RtHighlight -> span.backgroundColor
        else -> 0
    }

    private fun create(kind: RichKind, value: Int): Any = when (kind) {
        RichKind.BOLD -> RtBold()
        RichKind.ITALIC -> RtItalic()
        RichKind.UNDERLINE -> RtUnderline()
        RichKind.STRIKE -> RtStrike()
        RichKind.COLOR -> RtColor(value)
        RichKind.HIGHLIGHT -> RtHighlight(value)
        RichKind.HEADING -> RtHeading()
        RichKind.CODE -> RtCode()
    }

    private companion object {
        const val BULLET = "• "
        const val FLAGS = Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
    }
}