package com.digonterkagoj.app

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.widget.TextView

/**
 * Noto Serif Bengali ফন্ট লোড ও প্রয়োগের সহায়ক।
 * ফন্ট ফাইল না থাকলে Android-এর serif ফন্ট ব্যবহার হয়, অ্যাপ বন্ধ হয় না।
 */
object AppFonts {

    private const val FONT_ASSET = "fonts/NotoSerifBengali-Bold.ttf"

    private var cachedBase: Typeface? = null

    private fun base(context: Context): Typeface {
        cachedBase?.let { return it }
        val typeface = try {
            Typeface.createFromAsset(context.assets, FONT_ASSET)
        } catch (e: Exception) {
            Typeface.SERIF
        }
        cachedBase = typeface
        return typeface
    }

    /**
     * নির্দিষ্ট ওজনের টাইপফেস। API 28+ হলে সঠিক ওজন (যেমন 700, 800),
     * এর নিচে হলে শুধু bold।
     */
    fun weight(context: Context, weight: Int): Typeface {
        val b = base(context)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(b, weight, false)
        } else {
            Typeface.create(b, if (weight >= 700) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    fun apply(view: TextView, context: Context, weight: Int) {
        view.typeface = weight(context, weight)
    }
}
