package com.phamthang.base.data.character

import com.phamthang.base.domain.character.CharacterLibrary
import com.phamthang.base.domain.character.Finger
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Runs against a small server that gives the answer in server/characters.json, like the real one. */
class CharacterRepositoryImplTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val address = "http://127.0.0.1:${server.address.port}/"
    private var list = File("../server/characters.json").readText().replace("https://example.com/", address)
    private var picture = "GIF89a and so on"
    private val requests = Collections.synchronizedList(mutableListOf<String>())
    private var beforeAnswer = {}

    @Before
    fun setUp() {
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path.removePrefix("/")
            requests += path
            beforeAnswer()
            val answer = (if (path == "api/app93/characters") list else picture).toByteArray()
            exchange.sendResponseHeaders(200, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        server.start()
    }

    @After
    fun tearDown() = server.stop(0)

    /** A new one stands for a new start of the app. */
    private fun repository() = CharacterRepositoryImpl(
        Retrofit.Builder().baseUrl(address).addConverterFactory(GsonConverterFactory.create()).build()
            .create(CharacterApi::class.java),
        CharacterFolder(folder.root)
    )

    private suspend fun CharacterRepositoryImpl.characters() = loaded().characters

    private suspend fun CharacterRepositoryImpl.sets() = loaded().sets

    /** Asks the server, but takes what is there if that fails. */
    private suspend fun CharacterRepositoryImpl.loaded(): CharacterLibrary {
        refresh()
        return checkNotNull(library.value)
    }

    @Test
    fun `reads all characters and sets`() = runBlocking {
        val repository = repository()
        val characters = repository.characters()
        val sets = repository.sets()
        assertEquals(75, characters.size)
        assertEquals(0x5190FF, characters.first().color)
        assertTrue(characters.first().animation.endsWith("characters/v1/cartoon/whale.gif"))
        assertEquals(30, sets.size)
        assertTrue(sets.all { it.fingers.keys == Finger.entries.toSet() })
    }

    @Test
    fun `names each set after its category and its place in it`() = runBlocking {
        val names = repository().sets().map { it.name }
        assertEquals(listOf("Cartoon 1", "Cartoon 2", "Cartoon 3", "Cartoon 4", "Cartoon 5", "Chibi 1"), names.take(6))
        assertEquals("Toy Style 5", names.last())
    }

    @Test
    fun `what is broken does not take the rest with it`() = runBlocking {
        list = """{"data": {"characters": [null, {"id": 1}, {"id": 2, "category": "A", "gif_url": "a.gif", "color": "red"}],
            "sets": [{"id": 1, "category": "A", "thumbnail_url": "a.webp", "fingers": {"thumb": 1}},
            {"id": 2, "category": "A", "thumbnail_url": "a.webp", "fingers": {"thumb": 1, "index": 2}}]}}"""
        val repository = repository()
        val character = repository.characters().single()
        assertEquals("without a color, the trail is white", 0xFFFFFF, character.color)
        val set = repository.sets().single()
        assertEquals("A 1", set.name)
        assertEquals(mapOf(Finger.INDEX to character), set.fingers)
    }

    @Test
    fun `works offline with what was loaded before`() = runBlocking {
        val first = repository()
        val character = first.characters().first()
        val file = first.loadAnimation(character).getOrThrow()
        assertEquals(picture, file.readText())
        server.stop(0)
        val second = repository()
        assertEquals(character, second.characters().first())
        assertEquals(file, second.loadAnimation(character).getOrThrow())
        assertTrue(second.loadAnimation(second.characters().last()).isFailure)
    }

    @Test
    fun `fails without a connection and works once it is back`() = runBlocking {
        val good = list
        list = "<html>Sign in</html>"
        val repository = repository()
        assertTrue(repository.refresh().isFailure)
        list = good
        assertEquals(30, repository.sets().size)
    }

    @Test
    fun `does not keep a page that is not a picture`() = runBlocking {
        val repository = repository()
        val character = repository.characters().first()
        val good = picture
        picture = "<html>Sign in</html>"
        assertTrue(repository.loadAnimation(character).isFailure)
        assertEquals(0, File(folder.root, "animations").listFiles().orEmpty().size)
        picture = good
        assertTrue(repository.loadAnimation(character).isSuccess)
    }

    @Test
    fun `shows the saved list before the server answers`() = runBlocking {
        repository().refresh()
        val answers = CountDownLatch(1)
        beforeAnswer = { answers.await(10, TimeUnit.SECONDS) }
        val second = repository()
        val refresh = async(Dispatchers.IO) { second.refresh() }
        val library = withTimeout(5_000) { second.library.filterNotNull().first() }
        assertEquals(75, library.characters.size)
        assertFalse(refresh.isCompleted)
        answers.countDown()
        assertTrue(refresh.await().isSuccess)
    }

    @Test
    fun `downloads an animation once, however many ask for it`() = runBlocking {
        val repository = repository()
        val character = repository.characters().first()
        requests.clear()
        beforeAnswer = { Thread.sleep(50) }
        val files = List(4) { async(Dispatchers.IO) { repository.loadAnimation(character).getOrThrow() } }.awaitAll()
        assertEquals(1, files.toSet().size)
        assertEquals(1, requests.size)
    }

    @Test
    fun `deletes the animations that are no longer in the list`() = runBlocking {
        val first = repository()
        val characters = first.characters()
        val old = first.loadAnimation(characters[0]).getOrThrow()
        val kept = first.loadAnimation(characters[1]).getOrThrow()
        list = list.replace("/cartoon/whale.gif", "/cartoon/whale-2.gif")
        first.refresh()
        assertTrue("it may be on the screen", old.exists())
        repository().refresh()
        assertTrue(!old.exists() && kept.exists())
    }
}
