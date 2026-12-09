package com.metroguide.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.metroguide.data.MetroNetwork

/**
 * Small programmatic-UI toolbox shared by all screens (the app intentionally
 * avoids XML layouts and Compose). Colors are parsed from the dataset's
 * `colorHex` values with a safe fallback.
 */
object Ui {

    const val BRAND = 0xFF006064.toInt()
    const val BRAND_DARK = 0xFF004D50.toInt()
    const val TEXT = 0xFF1B1B1F.toInt()
    const val MUTED = 0xFF667085.toInt()
    const val BG = 0xFFF4F7F8.toInt()
    const val CARD_STROKE = 0xFFDDE3E6.toInt()
    const val ERROR = 0xFFB3261E.toInt()
    const val TRANSFER = 0xFFF57C00.toInt()
    const val OK_GREEN = 0xFF2E7D32.toInt()

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun color(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (_: Exception) {
        0xFF757575.toInt()
    }

    fun card(context: Context, bgColor: Int = Color.WHITE): GradientDrawable =
        GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(context, 14f).toFloat()
            setStroke(dp(context, 1f), CARD_STROKE)
        }

    fun pill(context: Context, bgColor: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(context, 14f).toFloat()
        }

    fun lineColor(network: MetroNetwork, line: Int): Int =
        color(LineNames.colorHex(network, line))

    /** Persian display name of a station id, falling back to the raw id. */
    fun stationLabel(network: MetroNetwork, id: String): String =
        network.stations[id]?.nameFa ?: id

    /** Pills showing the given line numbers, laid out in a row. */
    fun linePills(context: Context, network: MetroNetwork, lines: List<Int>): LinearLayout {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (line in lines.take(4)) {
            val chip = TextView(context).apply {
                text = LineNames.nameFa(line)
                textSize = 12f
                setTextColor(Color.WHITE)
                setPadding(dp(context, 10), dp(context, 2), dp(context, 10), dp(context, 2))
                background = pill(context, lineColor(network, line))
            }
            row.addView(
                chip,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, dp(context, 2), dp(context, 8), dp(context, 2))
                }
            )
        }
        return row
    }

    fun text(
        context: Context,
        value: String,
        sizeSp: Float,
        color: Int = TEXT,
        bold: Boolean = false
    ): TextView = TextView(context).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun button(
        context: Context,
        label: String,
        bg: Int,
        textColor: Int = Color.WHITE
    ): Button = Button(context).apply {
        text = label
        textSize = 16f
        setTextColor(textColor)
        isAllCaps = false
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(context, 14f).toFloat()
        }
        setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12))
        gravity = Gravity.CENTER
    }

    /** Vertical linear container used as a card with padding. */
    fun cardContainer(context: Context, bgColor: Int = Color.WHITE): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = card(context, bgColor)
            setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14))
        }

    fun params(
        parent: LinearLayout,
        width: Int = ViewGroup.LayoutParams.MATCH_PARENT,
        height: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
        l: Int = 0,
        t: Int = 0,
        r: Int = 0,
        b: Int = 0
    ): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height).apply {
            setMargins(dp(parent.context, l), dp(parent.context, t), dp(parent.context, r), dp(parent.context, b))
        }
}
