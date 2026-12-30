package com.phamthang.base.data.network

import com.phamthang.base.domain.hand.FakeLogger
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RetryInterceptorTest {

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val logger = FakeLogger()
    private val client = OkHttpClient.Builder().addInterceptor(RetryInterceptor(logger, waitMillis = 1)).build()
    private val address = "http://127.0.0.1:${server.address.port}/list"

    /** The last one repeats. 0 hangs up without an answer. */
    private var answers = listOf(200)
    private var asked = 0

    @Before
    fun setUp() {
        server.createContext("/") { exchange ->
            val code = answers[minOf(asked++, answers.lastIndex)]
            if (code != 0) exchange.sendResponseHeaders(code, -1)
            exchange.close()
        }
        server.start()
    }

    @After
    fun tearDown() = server.stop(0)

    private fun ask(request: Request = Request.Builder().url(address).build()) =
        client.newCall(request).execute().use { it.code }

    @Test
    fun `asks again while the server is busy`() {
        answers = listOf(503, 502, 200)
        assertEquals(200, ask())
        assertEquals(3, asked)
        assertTrue(logger.infos.toString(), logger.infos.first().startsWith("GET /list: 503 in "))
    }

    @Test
    fun `asks again after the connection broke`() {
        answers = listOf(0, 0, 200)
        assertEquals(200, ask())
    }

    @Test
    fun `gives up after three times`() {
        answers = listOf(503)
        assertEquals(503, ask())
        assertEquals(3, asked)
    }

    @Test
    fun `does not repeat what would fail again`() {
        answers = listOf(404)
        assertEquals(404, ask())
        assertEquals(1, asked)
    }

    @Test
    fun `does not send anything twice`() {
        answers = listOf(503)
        assertEquals(503, ask(Request.Builder().url(address).post("x".toRequestBody()).build()))
        assertEquals(1, asked)
    }

    @Test
    fun `says at once that there is no connection`() {
        val offline = OkHttpClient.Builder().addInterceptor(RetryInterceptor(logger, waitMillis = 1))
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException(hostname)
            }).build()
        val request = Request.Builder().url("http://example.com/list").build()
        assertTrue(runCatching { offline.newCall(request).execute() }.exceptionOrNull() is IOException)
        assertEquals(1, logger.infos.size)
    }
}
