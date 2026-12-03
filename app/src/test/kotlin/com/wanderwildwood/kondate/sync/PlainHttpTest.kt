package com.wanderwildwood.kondate.sync

import okhttp3.Request
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainHttpTest {

    @Test
    fun httpsIsFine() {
        assertTrue(LoginFlow.httpsAddress("https://cloud.example.org"))
        assertTrue(LoginFlow.httpsAddress("  https://192.168.1.5:8443/ "))
    }

    @Test
    fun plainHttpIsRefusedAtHomeToo() {
        for (a in listOf(
            "http://192.168.1.5", "http://10.0.0.2:8080", "http://100.101.102.103:11000", "http://[fd12::5]/",
            "http://nextcloud", "http://cloud.local", "http://pc.tail1234.ts.net", "http://localhost:8080",
            "http://cloud.example.org", "http://8.8.8.8/", "not an address", "",
        )) assertFalse(a, LoginFlow.httpsAddress(a))
    }

    @Test
    fun aSavedHttpServerIsNotAsked() {
        for (u in listOf("http://cloud.example.org/remote.php/dav/", "http://192.168.1.5/remote.php/dav/")) {
            val e = runCatching { http.newCall(Request.Builder().url(u).build()).execute() }.exceptionOrNull()
            assertTrue(e.toString(), e is Unreachable && e.message == "plain http")
        }
    }

    @Test
    fun aServerAtHomeOverHttpHearsNothing() {
        java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { socket ->
            socket.soTimeout = 1500
            val e = runCatching {
                http.newCall(Request.Builder().url("http://127.0.0.1:${socket.localPort}/dav/").build()).execute().close()
            }.exceptionOrNull()
            assertTrue(e.toString(), e is Unreachable)
            val heard = runCatching { socket.accept().close() }.isSuccess
            assertFalse("a connection was opened", heard)
        }
    }
}
