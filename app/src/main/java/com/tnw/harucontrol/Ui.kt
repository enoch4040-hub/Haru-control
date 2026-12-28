package com.tnw.harucontrol

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton

/** Color palette shared by all screens (light surface, matches the web mini-app). */
object C {
    val BG = Color.parseColor("#F4F5F7")
    val CARD = Color.parseColor("#FFFFFF")
    val INK = Color.parseColor("#16181D")
    val SUB = Color.parseColor("#555C69")
    val LINE = Color.parseColor("#D0D5DD")
    val ACCENT = Color.parseColor("#1F5FD1")
    val ACCENT_SOFT = Color.parseColor("#E8EFFC")
    val ACCENT_TEXT = Color.parseColor("#0B1220")
    val OK = Color.parseColor("#1A7F4B")
    val OK_SOFT = Color.parseColor("#E6F4EC")
    val BAD = Color.parseColor("#B9322B")
    val BAD_SOFT = Color.parseColor("#FBE9E8")
    val WARN = Color.parseColor("#A84B06")
    val WARN_SOFT = Color.parseColor("#FDF1E3")
    val DARK_BG = Color.parseColor("#0E1015")
    val DARK_TEXT = Color.parseColor("#ECEEF2")
    val DARK_SUB = Color.parseColor("#A3ABB9")
    val DARK_ACCENT = Color.parseColor("#7AA7FF")
    val DARK_CARD = Color.parseColor("#1A1D24")
    val DARK_LINE = Color.parseColor("#39404C")
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.roundBg(fill: Int, radiusDp: Float = 14f, stroke: Int? = null): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * resources.displayMetrics.density
        setColor(fill)
        if (stroke != null) setStroke(dp(1), stroke)
    }

fun Context.textView(
    text: String = "",
    sizeSp: Float = 15f,
    bold: Boolean = false,
    color: Int = C.INK,
    lineSpacing: Float = 1.25f
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    setLineSpacing(0f, lineSpacing)
}

fun Context.button(text: String, filled: Boolean = false): MaterialButton =
    MaterialButton(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        minHeight = dp(48)
        minimumHeight = dp(48)
        cornerRadius = dp(12)
        if (filled) {
            backgroundTintList = ColorStateList.valueOf(C.ACCENT)
            setTextColor(Color.WHITE)
        } else {
            backgroundTintList = ColorStateList.valueOf(C.ACCENT_SOFT)
            setTextColor(C.ACCENT)
        }
    }

fun Context.smallButton(text: String): MaterialButton = button(text, false).apply {
    textSize = 13f
    minHeight = dp(42)
    minimumHeight = dp(42)
    cornerRadius = dp(10)
}

fun Context.card(vertical: Boolean = true): LinearLayout = LinearLayout(this).apply {
    orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    background = roundBg(C.CARD, 14f, C.LINE)
    setPadding(dp(14), dp(14), dp(14), dp(14))
}

fun Context.matchWrap(topDp: Int = 0, bottomDp: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        topMargin = dp(topDp)
        bottomMargin = dp(bottomDp)
    }

fun Context.matchExact(heightDp: Int, topDp: Int = 0, bottomDp: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)).apply {
        topMargin = dp(topDp)
        bottomMargin = dp(bottomDp)
    }
