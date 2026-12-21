package ua.com.merchik.merchik.branding

import android.content.res.Resources
import android.graphics.drawable.DrawableWrapper
import android.util.AttributeSet
import androidx.annotation.Keep
import org.xmlpull.v1.XmlPullParser
import java.util.WeakHashMap

// Used only by the app's ImageViews and image loaders, never by the launcher or System UI.
@Keep
class SeasonalLogoDrawable : DrawableWrapper(null) {
    private lateinit var resources: Resources
    private var original = 0

    override fun inflate(
        r: Resources, parser: XmlPullParser, attrs: AttributeSet, theme: Resources.Theme?
    ) {
        resources = r
        original = attrs.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "src", 0)
        synchronized(instances) { instances[this] = Unit }
        update()
    }

    // Android must not cache a snapshot of the inner bitmap across a season change.
    override fun getConstantState(): ConstantState? = null

    private fun update() {
        drawable = resources.getDrawable(SeasonalBranding.image(original), null)
    }

    companion object {
        private val instances = WeakHashMap<SeasonalLogoDrawable, Unit>()

        internal fun refreshAll() {
            val active = synchronized(instances) { instances.keys.toList() }
            active.forEach { it.update() }
        }
    }
}
