package com.vanilletee.peek

import com.vanilletee.peek.extraction.SupportedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupportedPlatformTest {
    @Test
    fun acceptsAdvertisedHttpsHosts() {
        for (host in listOf("tiktok.com", "www.tiktok.com", "m.tiktok.com", "vm.tiktok.com", "vt.tiktok.com", "WWW.TIKTOK.COM")) {
            assertEquals(SupportedPlatform.TIKTOK, SupportedPlatform.fromUrl("https://$host/example"))
        }
        for (host in listOf("instagram.com", "www.instagram.com")) {
            assertEquals(SupportedPlatform.INSTAGRAM, SupportedPlatform.fromUrl("https://$host/p/test"))
        }
    }

    @Test
    fun rejectsLookalikesAndDomainNamesInOtherUrlParts() {
        for (url in listOf(
            "https://tiktok.com.example.invalid/test",
            "https://example.invalid/tiktok.com",
            "https://example.invalid/?url=https://instagram.com",
            "https://tiktok.com@example.invalid/",
            "https://example.invalid@tiktok.com/",
            "https://example.invalid/#instagram.com",
            "https://www.instagram.com:8080/p/test",
            "https://notinstagram.com/test"
        )) assertNull(url, SupportedPlatform.fromUrl(url))
    }

    @Test
    fun rejectsMalformedAndNonHttpsInputs() {
        for (url in listOf(
            "", " ", "instagram.com", "http://www.instagram.com/test",
            "javascript:tiktok.com", "file:///tiktok.com", "https://tiktok.com/a b",
            "https://"
        )) assertNull(url, SupportedPlatform.fromUrl(url))
    }
}
