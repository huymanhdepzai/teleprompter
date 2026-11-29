package com.teleppapp.teleprompter.data.web

import org.junit.Assert.assertEquals
import org.junit.Test

/** Thông tin trình duyệt trong tin "hello": không mang chữ của ngôn ngữ nào, app tự ghép câu theo ngôn ngữ máy. */
class WireMsgBrowserTest {
    @Test fun newWebSendsNamesOnly() =
        assertEquals("Chrome\tWindows", WireMsg(type = WireMsg.HELLO, browser = "Chrome", os = "Windows", client = "Chrome · Windows").browserKey())

    @Test fun unknownBrowserKeepsOs() =
        assertEquals("\tLinux", WireMsg(type = WireMsg.HELLO, browser = "", os = "Linux").browserKey())

    /** Trang web cũ (còn trong bộ nhớ đệm trình duyệt) chỉ gửi câu đã ghép sẵn: giữ nguyên. */
    @Test fun oldWebFallsBackToClient() =
        assertEquals("Chrome trên Windows", WireMsg(type = WireMsg.HELLO, client = "Chrome trên Windows").browserKey())
}
