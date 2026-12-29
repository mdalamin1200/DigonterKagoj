package com.digonterkagoj.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * কোন লিংক WebView-র ভেতরে খুলবে আর কোনটা বাইরের অ্যাপে যাবে, সেটা ঠিক করে।
 */
object UrlRouter {

    /** WebView নিজে যেগুলো হ্যান্ডেল করবে, এখানে আমরা হাত দেব না */
    private val webViewSchemes = setOf("about", "javascript", "data", "blob", "file")

    /** digonterkagoj.com বা তার সাবডোমেইন কিনা */
    fun isInternal(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host == AppConfig.HOST || host.endsWith(".${AppConfig.HOST}")
    }

    /**
     * লিংকটি অ্যাপের বাইরে খোলা হলে true ফেরত দেয়।
     * false মানে WebView নিজেই লিংকটি লোড করবে।
     */
    fun openOutside(context: Context, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme in webViewSchemes) return false

        return when (scheme) {
            "http", "https" -> {
                if (isInternal(uri)) false
                else start(context, Intent(Intent.ACTION_VIEW, uri))
            }
            "intent" -> openIntentUrl(context, uri)
            // mailto:, tel:, sms:, whatsapp:, fb:, ইত্যাদি
            else -> start(context, Intent(Intent.ACTION_VIEW, uri))
        }
    }

    /** intent:// লিংক: সংশ্লিষ্ট অ্যাপ খুলবে, না পেলে browser_fallback_url-এ যাবে */
    private fun openIntentUrl(context: Context, uri: Uri): Boolean {
        return try {
            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            if (start(context, intent)) {
                true
            } else {
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (fallback.isNullOrBlank()) false
                else openOutside(context, Uri.parse(fallback))
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun start(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
