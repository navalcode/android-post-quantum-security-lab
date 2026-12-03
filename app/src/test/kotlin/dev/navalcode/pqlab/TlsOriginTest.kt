package dev.navalcode.pqlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TlsOriginTest {
    @Test
    fun acceptsOrdinaryHttpsOrigins() {
        assertEquals("example.com", httpsOrigin(" HTTPS://example.com/ ").host)
        assertEquals(8443, httpsOrigin("https://127.0.0.1:8443").port)
    }

    @Test
    fun refusesCredentialsPlaintextAndExtraRequestData() {
        for (input in
            listOf(
                "http://example.com",
                "https://alice:secret@example.com",
                "https://example.com/path",
                "https://example.com/#fragment",
                "https://example.com/?token=demo",
                "https://example.com\\path",
                "https://@example.com",
                "example.com",
            )) {
            assertEquals(
                TlsError.INVALID_URL,
                assertThrows(TlsLabException::class.java) { httpsOrigin(input) }.reason,
            )
        }
    }
}
