package com.koma.reader.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthStoreUrlTest {

    @Test
    fun normalizesServerUrlToHttpsWithoutTrailingSlash() {
        assertEquals("https://kavita.example.com", AuthStore.normalizeServerUrl("kavita.example.com/"))
        assertEquals("https://kavita.example.com", AuthStore.normalizeServerUrl("https://kavita.example.com///"))
        assertEquals("https://kavita.example.com", AuthStore.normalizeServerUrl("http://kavita.example.com/"))
        assertEquals("https://kavita.example.com/books", AuthStore.normalizeServerUrl("  https://kavita.example.com/books/  "))
    }
}
