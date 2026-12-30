package com.phamthang.base.data.character

import com.phamthang.base.domain.character.Finger
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
    private val requests = mutableListOf<String>()

    @Before
    fun setUp() {
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path.removePrefix("/")
            requests += path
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

    @Test
    fun `reads all characters and sets`() = runBlocking {
        val repository = repository()
        val characters = repository.loadCharacters().getOrThrow()
        val sets = repository.loadSets().getOrThrow()
        assertEquals(75, characters.size)
        assertEquals(0x5190FF, characters.first().color)
        assertTrue(characters.first().animation.endsWith("characters/v1/cartoon/whale.gif"))
        assertEquals(30, sets.size)
        assertTrue(sets.all { it.fingers.keys == Finger.entries.toSet() })
        assertEquals("one request is enough", 1, requests.size)
    }

    @Test
    fun `names each set after its category and its place in it`() = runBlocking {
        val names = repository().loadSets().getOrThrow().map { it.name }
        assertEquals(listOf("Cartoon 1", "Cartoon 2", "Cartoon 3", "Cartoon 4", "Cartoon 5", "Chibi 1"), names.take(6))
        assertEquals("Toy Style 5", names.last())
    }

    @Test
    fun `what is broken does not take the rest with it`() = runBlocking {
        list = """{"data": {"characters": [null, {"id": 1}, {"id": 2, "category": "A", "gif_url": "a.gif", "color": "red"}],
            "sets": [{"id": 1, "category": "A", "thumbnail_url": "a.webp", "fingers": {"thumb": 1}},
            {"id": 2, "category": "A", "thumbnail_url": "a.webp", "fingers": {"thumb": 1, "index": 2}}]}}"""
        val repository = repository()
        val character = repository.loadCharacters().getOrThrow().single()
        assertEquals("without a color, the trail is white", 0xFFFFFF, character.color)
        val set = repository.loadSets().getOrThrow().single()
        assertEquals("A 1", set.name)
        assertEquals(mapOf(Finger.INDEX to character), set.fingers)
    }

    @Test
    fun `works offline with what was loaded before`() = runBlocking {
        val first = repository()
        val character = first.loadCharacters().getOrThrow().first()
        val file = first.loadAnimation(character).getOrThrow()
        assertEquals(picture, file.readText())
        server.stop(0)
        val second = repository()
        assertEquals(character, second.loadCharacters().getOrThrow().first())
        assertEquals(file, second.loadAnimation(character).getOrThrow())
        assertTrue(second.loadAnimation(second.loadCharacters().getOrThrow().last()).isFailure)
    }

    @Test
    fun `fails without a connection and works once it is back`() = runBlocking {
        val good = list
        list = "<html>Sign in</html>"
        val repository = repository()
        assertTrue(repository.loadSets().isFailure)
        list = good
        assertEquals(30, repository.loadSets().getOrThrow().size)
    }

    @Test
    fun `does not keep a page that is not a picture`() = runBlocking {
        val repository = repository()
        val character = repository.loadCharacters().getOrThrow().first()
        val good = picture
        picture = "<html>Sign in</html>"
        assertTrue(repository.loadAnimation(character).isFailure)
        assertEquals(0, File(folder.root, "animations").listFiles().orEmpty().size)
        picture = good
        assertTrue(repository.loadAnimation(character).isSuccess)
    }

    @Test
    fun `deletes the animations that are no longer in the list`() = runBlocking {
        val first = repository()
        val characters = first.loadCharacters().getOrThrow()
        val old = first.loadAnimation(characters[0]).getOrThrow()
        val kept = first.loadAnimation(characters[1]).getOrThrow()
        list = list.replace("/cartoon/whale.gif", "/cartoon/whale-2.gif")
        repository().loadCharacters().getOrThrow()
        assertTrue(!old.exists() && kept.exists())
    }
}
