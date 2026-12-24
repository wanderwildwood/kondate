package com.wanderwildwood.kondate.ui

import android.content.ClipboardManager
import android.content.Context
import com.wanderwildwood.kondate.importer.PastedRecipe
import com.wanderwildwood.kondate.importer.Reader

/** What is on the clipboard, looked at only when Paste recipe text is pressed. */
sealed interface Copied {
    /** Nothing, or something the phone marks as private (a password). */
    data object Nothing : Copied
    /** The address of a page, to be read. */
    data class Link(val url: String) : Copied
    /** Enough lines to be a recipe, to be sorted into a draft. */
    data class Recipe(val text: String) : Copied
    /** A line or two: put in the box, for the reader to go on from. */
    data class Words(val text: String) : Copied

    companion object {
        fun from(context: Context): Copied {
            val clip = runCatching { context.getSystemService(ClipboardManager::class.java)?.primaryClip }.getOrNull() ?: return Nothing
            // ClipDescription.EXTRA_IS_SENSITIVE, by its value: the name is Android 13's, the mark is older.
            if (clip.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return Nothing
            if (clip.itemCount == 0) return Nothing
            return of(clip.getItemAt(0).text?.toString().orEmpty())
        }

        fun of(text: String): Copied {
            if (text.isBlank()) return Nothing
            Reader.addressIn(text)?.takeIf { Reader.isLinkShare(text) }?.let { return Link(it) }
            return if (PastedRecipe.looksLikeOne(text)) Recipe(text) else Words(text)
        }
    }
}
