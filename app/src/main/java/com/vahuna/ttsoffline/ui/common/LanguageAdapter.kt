package com.vahuna.ttsoffline.ui.common

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

/**
 * Spinner adapter for language names like "Tiếng Trung (ZH)".
 *
 * The collapsed spinner shows the short form ("Tiếng Trung") so it never gets truncated,
 * while the dropdown list keeps the full label. `getItem()` / `selectedItem.toString()`
 * still return the full string, so the language-matching logic elsewhere is unchanged.
 */
class LanguageAdapter(context: Context, items: Array<String>) :
    ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {

    init {
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = super.getView(position, convertView, parent)
        (view as? TextView)?.text = getItem(position)?.substringBefore(" (")
        return view
    }
}
