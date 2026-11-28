package com.teleppapp.teleprompter.data.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

/**
 * Mã hóa của app phải khớp từng byte với trang web (web/public/link.js).
 * Bộ số mẫu sinh từ server/test/link.test.js ("bộ số mẫu cho app Android").
 */
class WebCryptoTest {
    private val hostKey = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
    private val key = "ICEiIyQlJicoKSorLC0uLzAxMjM0NTY3ODk6Ozw9Pj8"
    private val iv = Base64.getUrlDecoder().decode("QEFCQ0RFRkdISUpL")
    private val plain = """{"type":"edit","title":"Giá [GIÁ]","body":"Chào cả nhà 👋","cards":[],"mode":"TEXT","baseRev":7}"""
    private val room = "x8nP0fTTwJyh_IVwABwfLL"
    private val data = "QEFCQ0RFRkdISUpLuXbJ-CAT5zFwVzRB8Wh9UGfn6e-QYp38KZdXoUCxiEsJkkI8Gv7DSSnuH76_k9ssfvfJU1xQc90QjArABlXLgL7ChKp2Qk5mmT5rf22uRApnIEbMj5Gs1hllBLwCOgUEtUBw5B7BqOK72IbUQOd2a3yAYfjsw_hI"

    @Test fun linkIdMatchesWeb() = assertEquals(room, WebCrypto.linkIdFor(hostKey))

    @Test fun sealMatchesWeb() = assertEquals(data, WebCrypto.seal(key, room, plain, iv))

    @Test fun openWebData() = assertEquals(plain, WebCrypto.open(key, room, data))

    @Test fun wrongRoomOrKeyFails() {
        assertNull(WebCrypto.open(key, "other-room", data))
        assertNull(WebCrypto.open(WebCrypto.randomKey(), room, data))
    }

    @Test fun wireMsgFromWeb() {
        val m = WireMsg.open(key, room, data)
        assertNotNull(m)
        assertEquals("edit", m!!.type)
        assertEquals("Chào cả nhà 👋", m.cleanBody)
        assertEquals(7L, m.baseRev)
    }

    @Test fun parseQrAndLink() {
        val k = WebCrypto.randomKey()
        val qr = WebCrypto.parseLink("https://teleppapp.com/p/$room#k=$k&h=$hostKey")
        assertEquals(ParsedLink(room, k, hostKey), qr)
        assertEquals(ParsedLink(room, k, null), WebCrypto.parseLink("https://teleppapp.com/p/$room#k=$k"))
        // hostKey không khớp linkId, thiếu khóa, đường dẫn sai: bỏ.
        assertNull(WebCrypto.parseLink("https://teleppapp.com/p/$room#k=$k&h=$k"))
        assertNull(WebCrypto.parseLink("https://teleppapp.com/p/$room"))
        assertNull(WebCrypto.parseLink("https://teleppapp.com/x/$room#k=$k"))
    }

    @Test fun linkKeysRoundTrip() {
        val l = LinkKeys.generate()
        assertEquals(l, LinkKeys.decode(l.encode()))
        assertEquals(true, l.encode().startsWith(LinkKeys.storedPrefix(l.linkId)))
        assertNull(LinkKeys.decode("8sQ1x2abcdefghijklmnop"))   // giá trị cũ thời Firestore
    }
}
