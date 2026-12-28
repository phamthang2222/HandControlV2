package com.phamthang.base.data.catalog

import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.Feature
import com.phamthang.base.domain.catalog.FileType
import com.phamthang.base.domain.catalog.SceneLook
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Runs against a small server that answers with the files in the folder "server", like the real one. */
class EffectCatalogImplTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val source = File("../server")
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val address = "http://127.0.0.1:${server.address.port}/"
    private var list = File(source, "effects.json").readText().replace("https://example.com/", address)
    private var isBroken = false
    private val requests = mutableListOf<String>()

    @Before
    fun setUp() {
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path.removePrefix("/")
            requests += path
            val answer = when {
                path == "api/app93/effects" -> list.toByteArray()
                isBroken -> "<html>Not found</html>".toByteArray()
                else -> File(source, path).readBytes()
            }
            exchange.sendResponseHeaders(200, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        server.start()
    }

    @After
    fun tearDown() = server.stop(0)

    /** A new one stands for a new start of the app. */
    private fun catalog() = EffectCatalogImpl(
        Retrofit.Builder().baseUrl(address).addConverterFactory(GsonConverterFactory.create()).build()
            .create(CatalogApi::class.java),
        CatalogFolder(folder.root)
    )

    private fun EffectCatalogImpl.effect(feature: Feature, code: String): CatalogEffect =
        effects.value.orEmpty().first { it.feature == feature && it.code == code }

    private fun filesOnPhone(): List<File> = File(folder.root, "files").listFiles().orEmpty().toList()

    @Test
    fun `loads all effects and every one of their files`() = runBlocking {
        val catalog = catalog()
        assertNull(catalog.effects.value)
        assertTrue(catalog.refresh().isSuccess)
        val effects = catalog.effects.value.orEmpty()
        assertEquals(mapOf(Feature.EFFECT_CONTROL to 33, Feature.HAND_TRACKING to 20, Feature.REVERSE_EFFECTS to 20),
            effects.groupingBy { it.feature }.eachCount())
        assertEquals(SceneLook(listOf(0.3f, 0.9f, 1f), usesCamera = false), catalog.effect(Feature.HAND_TRACKING, "ocean").look)
        assertEquals(SceneLook(null, null), catalog.effect(Feature.EFFECT_CONTROL, "fire").look)
        for (effect in effects) {
            val ready = catalog.download(effect).last() as Download.Ready
            assertEquals(effect.files.map { it.type }.toSet(), ready.files.keys)
            for (file in effect.files) {
                val original = File(source, file.url.removePrefix(address))
                assertTrue(file.url, original.readBytes().contentEquals(ready.files.getValue(file.type).readBytes()))
            }
        }
    }

    @Test
    fun `shows how far a download is, and downloads only once`() = runBlocking {
        val catalog = catalog().apply { refresh() }
        val dragon = catalog.effect(Feature.EFFECT_CONTROL, "dragon")
        val steps = catalog.download(dragon).toList()
        val percents = steps.filterIsInstance<Download.Running>().map { it.percent }
        assertEquals(0, percents.first())
        assertEquals(100, percents.last())
        assertEquals(percents.sorted().distinct(), percents)
        assertTrue(steps.last() is Download.Ready)
        requests.clear()
        assertTrue(catalog.download(dragon).toList().single() is Download.Ready)
        assertEquals(emptyList<String>(), requests)
    }

    @Test
    fun `works offline with what was downloaded before`() = runBlocking {
        val before = catalog().apply { refresh() }
        before.download(before.effect(Feature.HAND_TRACKING, "ocean")).last()
        server.stop(0)

        val catalog = catalog()
        assertTrue(catalog.refresh().isFailure)
        assertEquals(before.effects.value, catalog.effects.value)
        val ready = catalog.download(catalog.effect(Feature.HAND_TRACKING, "ocean")).last() as Download.Ready
        assertEquals(setOf(FileType.SHADER, FileType.TEXTURE), ready.files.keys)
        assertTrue(catalog.download(catalog.effect(Feature.HAND_TRACKING, "galaxy")).last() is Download.Failed)
    }

    @Test
    fun `refuses a file that is not the one in the list`() = runBlocking {
        val catalog = catalog().apply { refresh() }
        val fire = catalog.effect(Feature.EFFECT_CONTROL, "fire")
        isBroken = true
        assertTrue(catalog.download(fire).last() is Download.Failed)
        assertEquals(emptyList<File>(), filesOnPhone())
        isBroken = false
        assertTrue(catalog.download(fire).last() is Download.Ready)
    }

    @Test
    fun `deletes files that no effect needs any more at the next start`() = runBlocking {
        val catalog = catalog().apply { refresh() }
        catalog.download(catalog.effect(Feature.EFFECT_CONTROL, "fire")).last()
        catalog.download(catalog.effect(Feature.EFFECT_CONTROL, "ice")).last()
        val old = catalog.effect(Feature.EFFECT_CONTROL, "fire").files.single().sha256
        list = list.replace(old, "0".repeat(64))
        catalog.refresh()
        // The camera may still show it.
        assertEquals(2, filesOnPhone().size)
        catalog().refresh()
        assertEquals(1, filesOnPhone().size)
        assertFalse(File(folder.root, "files/$old").exists())
    }

    @Test
    fun `leaves out effects that are broken or need a newer app`() = runBlocking {
        fun effect(code: String, more: String) =
            """{"feature":"effect_control","code":"$code","name":{"en":"A"},"thumbnail_url":"a.webp","config":{},$more}"""

        fun file(sha256: String) = """"files":[{"type":"model","url":"a","size_bytes":1,"sha256":"$sha256"}]"""
        list = """{"data":[
            ${effect("good", file("a".repeat(64)))},
            ${effect("newer", """"min_app_version":100000""")},
            ${effect("path", file("../../shared_prefs/a.xml"))},
            ${effect("unknown_file", """"files":[{"type":"sound","url":"a","size_bytes":1,"sha256":"${"a".repeat(64)}"}]""")},
            {"feature":"hats","code":"hat","thumbnail_url":"a.webp"}, {"code":"half"}, null]}"""
        val catalog = catalog().apply { refresh() }
        assertEquals(listOf("good"), catalog.effects.value?.map { it.code })
    }

    @Test
    fun `keeps the last list when the server answers with something else`() = runBlocking {
        val catalog = catalog().apply { refresh() }
        list = """{"message":"Server Error"}"""
        assertTrue(catalog.refresh().isFailure)
        assertEquals(73, catalog.effects.value?.size)
        list = "<html>Error</html>"
        assertTrue(catalog.refresh().isFailure)
        assertEquals(73, catalog.effects.value?.size)
    }
}
