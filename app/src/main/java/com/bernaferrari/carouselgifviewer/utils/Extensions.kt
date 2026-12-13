package com.bernaferrari.carouselgifviewer.utils

import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.ShareCompat
import androidx.core.net.toUri

fun Context.shareText(subject: String, text: String) {
    ShareCompat.IntentBuilder(this)
        .setType("text/plain")
        .setSubject(subject)
        .setText(text)
        .startChooser()
}

fun Context.openUrl(url: String) {
    try {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(this, url.toUri())
    } catch (e: Exception) {
        // Fallback to regular browser intent
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        startActivity(intent)
    }
}
