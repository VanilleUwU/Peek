package com.vanilletee.peek

import com.vanilletee.peek.extraction.SharedLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedLinkTest {
    @Test
    fun acceptsSingleSupportedLinkIncludingShareCaption() {
        val link = "https://www.instagram.com/reel/synthetic/?x=1&y=2"
        assertEquals(link, SharedLink.fromText(link))
        assertEquals(link, SharedLink.fromText("Synthetic example\n<$link>"))
        assertEquals("https://vm.tiktok.com/test/", SharedLink.fromText("Example\nhttps://vm.tiktok.com/test/"))
        assertEquals("https://www.tiktok.com/@qa/video/123", SharedLink.fromText("https://www.tiktok.com/@qa/video/123"))
    }

    @Test
    fun rejectsInvalidUnsupportedOrUnrelatedContent() {
        for (text in listOf(
            null, "", "just a caption", "https://example.invalid/tiktok.com",
            "https://instagram.com.example.invalid/reel/synthetic",
            "https://www.instagram.com@other.invalid/reel/synthetic",
            "https://www.instagram.com/unsupported", "https://www.tiktok.com/news",
            "http://www.instagram.com/reel/synthetic", "file:///synthetic.mp4",
            "a".repeat(16_385)
        )) assertNull(text, SharedLink.fromText(text))
    }

    @Test
    fun rejectsAmbiguousMultiLinkShares() {
        assertNull(SharedLink.fromText("https://www.instagram.com/reel/a https://vm.tiktok.com/b"))
        assertNull(SharedLink.fromText("https://vm.tiktok.com/b https://example.invalid/"))
    }
}
