package com.tnw.harucontrol

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText

/** EditText that refuses paste/cut/copy/select-all and shows no suggestions. */
class NoPasteEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatEditText(context, attrs) {

    override fun onTextContextMenuItem(id: Int): Boolean {
        if (id == android.R.id.paste ||
            id == android.R.id.pasteAsPlainText ||
            id == android.R.id.cut ||
            id == android.R.id.copy ||
            id == android.R.id.selectAll
        ) {
            return false
        }
        return super.onTextContextMenuItem(id)
    }

    override fun isSuggestionsEnabled(): Boolean = false
}
