package com.vanilletee.peek.extraction

import android.content.Intent

/** Distinguishes normal open-link intents from Android's plain-text Share action. */
internal object ContentIntent {
    fun url(intent: Intent?): String? = when (intent?.action) {
        Intent.ACTION_SEND -> if (intent.type == "text/plain") {
            SharedLink.fromText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
        } else null
        Intent.ACTION_VIEW -> intent.dataString
        else -> null
    }
}
