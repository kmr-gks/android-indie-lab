package jp.androidindielab.watercalc

import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

abstract class WaterCalculatorActivity : Activity() {
    private val japaneseGlyphInflater by lazy { JapaneseGlyphInflater(layoutInflater) }

    override fun getSystemService(name: String): Any? =
        if (name == LAYOUT_INFLATER_SERVICE) japaneseGlyphInflater else super.getSystemService(name)
}

// Spinner rows and dialog layouts use an inflater, including themed clones created by Android.
private class JapaneseGlyphInflater(private val delegate: LayoutInflater) :
    LayoutInflater(delegate, delegate.context) {

    override fun cloneInContext(newContext: Context): LayoutInflater =
        JapaneseGlyphInflater(delegate.cloneInContext(newContext))

    override fun inflate(resource: Int, root: ViewGroup?, attachToRoot: Boolean): View =
        delegate.inflate(resource, root, attachToRoot).apply { useJapaneseGlyphs() }

    override fun inflate(parser: XmlPullParser, root: ViewGroup?, attachToRoot: Boolean): View =
        delegate.inflate(parser, root, attachToRoot).apply { useJapaneseGlyphs() }
}

// Set the rendering locale on the view so it also applies when its text changes.
internal fun View.useJapaneseGlyphs() {
    when (this) {
        is TextView -> textLocale = Locale.JAPAN
        is ViewGroup -> for (index in 0 until childCount) getChildAt(index).useJapaneseGlyphs()
    }
}
