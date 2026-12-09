package com.metroguide.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.metroguide.R
import com.metroguide.data.MetroNetwork
import com.metroguide.data.Station
import com.metroguide.data.StationLookup

/**
 * Searchable station picker dialog. Shows every open station sorted by its
 * Persian name; typing filters through [StationLookup.search], which
 * normalizes Arabic/Persian letterforms (ي/ی، ك/ک) and matches English names.
 */
object StationPicker {

    fun show(context: Context, network: MetroNetwork, onPicked: (Station) -> Unit) {
        val dp = { v: Int -> Ui.dp(context, v) }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

        val search = EditText(context).apply {
            hint = context.getString(R.string.search_station_hint)
            setSingleLine(true)
        }
        container.addView(search)

        val list = ListView(context).apply { divider = null }
        container.addView(
            list,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(420)
            )
        )

        val dialog = AlertDialog.Builder(context)
            .setTitle(R.string.choose_station)
            .setView(container)
            .setNegativeButton(R.string.skip, null)
            .create()

        val adapter = object : BaseAdapter() {
            private var items: List<Station> = StationLookup.search(network, "", limit = 500)

            fun filter(query: String) {
                items = StationLookup.search(network, query, limit = 500)
                notifyDataSetChanged()
            }

            override fun getCount(): Int = items.size
            override fun getItem(position: Int): Station = items[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val station = getItem(position)
                val row = (convertView as? LinearLayout) ?: LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    val name = TextView(context).apply {
                        textSize = 16f
                        setTextColor(Ui.TEXT)
                    }
                    val sub = TextView(context).apply {
                        textSize = 12f
                        setTextColor(Ui.MUTED)
                    }
                    addView(name)
                    addView(sub)
                    tag = Pair(name, sub)
                }
                val (name, sub) = row.tag as Pair<TextView, TextView>
                name.text = station.nameFa
                val linesText = station.lines.sorted().joinToString("، ") { LineNames.nameFa(it) }
                sub.text = listOf(station.nameEn, linesText)
                    .filter { it.isNotEmpty() }
                    .joinToString("  ·  ")
                return row
            }
        }
        list.adapter = adapter

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                adapter.filter(s?.toString().orEmpty())
            }
        })

        list.setOnItemClickListener { _, _, position, _ ->
            val station = adapter.getItem(position)
            dialog.dismiss()
            onPicked(station)
        }

        dialog.show()
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        // keep the dialog content readable over the light theme
        container.setBackgroundColor(Color.WHITE)
    }
}
