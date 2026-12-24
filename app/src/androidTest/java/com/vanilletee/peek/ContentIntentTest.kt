package com.vanilletee.peek

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vanilletee.peek.extraction.ContentIntent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContentIntentTest {
    private val url = "https://www.instagram.com/reel/synthetic"

    @Test fun resolvesPlainTextShareToPeek() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain").setPackage(context.packageName)
        assertEquals(PeekActivity::class.java.name, intent.resolveActivity(context.packageManager)?.className)
    }

    @Test fun extractsTextAndKeepsExistingViewAction() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Synthetic caption\n$url")
        assertEquals(url, ContentIntent.url(send))
        assertEquals(url, ContentIntent.url(Intent(Intent.ACTION_VIEW, Uri.parse(url))))
        assertNull(ContentIntent.url(Intent(Intent.ACTION_SEND).setType("text/plain")))
        assertNull(ContentIntent.url(Intent(Intent.ACTION_SEND).setType("video/mp4")
            .putExtra(Intent.EXTRA_TEXT, url)))
        assertNull(ContentIntent.url(Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url)))
    }
}
