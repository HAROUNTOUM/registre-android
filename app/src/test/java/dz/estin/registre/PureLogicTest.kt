package dz.estin.registre

import dz.estin.registre.admin.makeupRequest
import dz.estin.registre.core.files.DocumentKind
import dz.estin.registre.core.files.sampleSize
import dz.estin.registre.core.network.MakeupRequest
import dz.estin.registre.core.session.ServerUrl
import dz.estin.registre.core.ui.Formats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PureLogicTest {
    @Test
    fun `server address is reduced to its origin`() {
        assertEquals("https://registre.estin.dz", ServerUrl.normalize("  registre.estin.dz/connexion/?a=1#b ", allowHttp = false))
        assertEquals("https://host.test:8443", ServerUrl.normalize("https://host.test:8443/", allowHttp = false))
        assertEquals("http://10.0.2.2:8000", ServerUrl.normalize("http://10.0.2.2:8000", allowHttp = true))
    }

    @Test
    fun `unusable or unsafe server addresses are refused`() {
        listOf("", "   ", "http://registre.estin.dz", "https://user:pass@host.test", "ftp://host.test", "a b.test", "https://")
            .forEach { assertNull(it, ServerUrl.normalize(it, allowHttp = false)) }
    }

    @Test
    fun `document kind comes from the content`() {
        assertEquals(DocumentKind.PDF, DocumentKind.of("%PDF-1.7".toByteArray()))
        assertEquals(DocumentKind.JPEG, DocumentKind.of(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1)))
        assertNull(DocumentKind.of("<html>".toByteArray()))
        assertNull(DocumentKind.of(ByteArray(0)))
    }

    @Test
    fun `photos are decoded at the smallest sufficient size`() {
        assertEquals(1, sampleSize(1200, 900, 2000))
        assertEquals(2, sampleSize(4000, 3000, 2000))
        assertEquals(4, sampleSize(3000, 9000, 2000))
    }

    @Test
    fun `makeup date and times are checked before sending`() {
        assertEquals(MakeupRequest("2027-01-05", "08:30", "10:00"), makeupRequest("5/1/2027", "8:30", "10:00"))
        assertNull(makeupRequest("31/2/2027 ", "8:30", ""))
        assertNull(makeupRequest("5/1/2027", "10:00", "8:30"))
        assertNull(makeupRequest("demain", "8:30", "10:00"))
    }

    @Test
    fun `dates are shown in french at the school's time`() {
        assertEquals("Jeu. 24 déc.", Formats.day("2026-12-24"))
        assertEquals("24 déc. 2026 à 21:30", Formats.dateTime("2026-12-24T20:30:00Z"))
        assertEquals("pas une date", Formats.day("pas une date"))
        assertEquals("12 h", Formats.hours(12.0))
        assertEquals("1,5 h", Formats.hours(1.5))
    }
}
