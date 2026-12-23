package ir.farsibazi.core

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.math.hypot
import kotlin.random.Random

private val bank = WordBank.loadBundled()

private fun stage(vararg words: String): GameState {
    val letters = words.flatMap { bank[it]!!.letters }
    return GameState(1, words.toList(), emptySet(), letters.mapIndexed { i, c -> Tile(i, c, i) }, letters.size)
}

/** Picks distinct tile ids spelling the word from the remaining tiles. */
private fun path(s: GameState, word: String): List<Int> =
    bank[word]!!.letters.fold(emptyList()) { p, c -> p + s.tiles.first { it.letter == c && it.id !in p }.id }

class WordBankTest {
    @Test fun bankIsValid() {
        assertTrue(bank.words.size in 2000..3000)
        assertEquals(bank.words.size, bank.words.map { it.text }.toSet().size)
        for (w in bank.words) {
            assertEquals(w.text, w.letters.size, w.sounds.size)
            assertTrue(w.text, w.letters.all { Sounds.default(it) != null })
        }
    }
}

class EngineTest {
    @Test fun repeatedLettersEachGetATile() {
        val s = StageGenerator(bank).generate(1, 14, emptyMap())
        assertEquals(bank[s.words.single()]!!.letters.sorted(), s.tiles.map { it.letter }.sorted())
        assertEquals(2, stage("بابا").tiles.count { it.letter == 'ب' })
    }

    @Test fun solvesInAnyOrderAndRemovesOnlyUsedTiles() {
        var s = stage("دیوار", "درخت", "آب")
        for (word in listOf("آب", "دیوار", "درخت")) {
            val p = path(s, word)
            val r = GameEngine.submit(s, p, bank) as SubmitResult.Solved
            assertEquals(s.tiles.filter { it.id !in p }, r.state.tiles)
            s = r.state
        }
        assertTrue(s.isComplete)
        assertTrue(s.tiles.isEmpty())
    }

    @Test fun wrongPathChangesNothing() {
        val s = stage("دیوار")
        assertEquals(SubmitResult.Wrong, GameEngine.submit(s, path(s, "دیوار").reversed(), bank))
        assertEquals(SubmitResult.Wrong, GameEngine.submit(s, listOf(0, 0), bank))
        assertEquals(SubmitResult.Ignored, GameEngine.submit(s, listOf(0), bank))
    }

    @Test fun halfSpaceIsNotALetter() {
        val s = stage("می‌روم")
        assertEquals(5, s.tiles.size)
        assertTrue(GameEngine.submit(s, path(s, "می‌روم"), bank) is SubmitResult.Solved)
    }

    @Test fun tileCannotBeUsedTwice() {
        assertEquals(listOf(1, 2), GameEngine.extendPath(GameEngine.extendPath(listOf(1), 2), 1))
    }

    @Test fun letterSoundFollowsTheWord() {
        val s = stage("دیوار")
        assertEquals("v", GameEngine.soundForPath(s, path(s, "دیوار").take(3), bank))
        val u = stage("مو")
        assertEquals("u", GameEngine.soundForPath(u, path(u, "مو"), bank))
    }

    @Test fun stateSurvivesEncoding() {
        var s = stage("دیوار", "آب")
        s = (GameEngine.submit(s, path(s, "آب"), bank) as SubmitResult.Solved).state
        assertEquals(s, GameState.decode(s.encode()))
        assertNull(GameState.decode("garbage"))
    }
}

class GeneratorTest {
    @Test fun followsLevelRulesAndCapacity() {
        val g = StageGenerator(bank, Random(7))
        val counts = mutableSetOf<Int>()
        for (level in 1..700) {
            val s = g.generate(level, 12, emptyMap())
            assertTrue(s.tiles.size <= 12)
            assertEquals(s.tiles.size, s.tiles.map { it.slot }.toSet().size)
            if (level <= 200) assertEquals(1, s.words.size)
            if (level in 201..400) assertTrue(s.words.size <= 2)
            if (level > 400) counts += s.words.size
        }
        assertTrue(counts.containsAll(listOf(1, 2, 3, 4)))
    }

    @Test fun smallestCircleStillWorks() {
        val g = StageGenerator(bank, Random(1))
        repeat(100) { assertTrue(g.generate(900, 8, emptyMap()).tiles.size <= 8) }
    }

    @Test fun usedSingleWordsBecomeLessLikely() {
        val g = StageGenerator(bank)
        val w = bank["دیوار"]!!
        val used = mapOf(w.text to WordUse(single = 1, total = 1, lastLevel = 1))
        assertTrue(g.weight(w, 100, 1, used) < g.weight(w, 100, 1, emptyMap()) / 10)
        assertTrue(g.weight(w, 500, 3, used) > g.weight(w, 500, 1, used))
    }

    @Test fun earlyStagesAreEasyAndVaried() {
        val g = StageGenerator(bank, Random(3))
        val history = mutableMapOf<String, WordUse>()
        val words = (1..200).map { level ->
            val w = g.generate(level, 14, history).words.single()
            history[w] = WordUse(1, 1, level)
            bank[w]!!
        }
        assertTrue(words.take(30).all { it.letters.size <= 4 })
        assertTrue(words.map { it.text }.toSet().size > 180)
    }
}

class LayoutTest {
    @Test fun touchAreasNeverOverlap() {
        for (side in listOf(280f, 328f, 380f, 600f)) {
            val n = CircleLayout.capacity(side)
            assertTrue(n >= StageGenerator.MIN_TILES)
            for (count in 2..n) {
                val l = CircleLayout.of(side, side, count)
                val a = l.centers[0]; val b = l.centers[1]
                assertTrue(hypot(a.x - b.x, a.y - b.y) + 0.01f >= 2 * l.hitRadius)
                assertTrue("side=$side count=$count", l.hitRadius >= 23.9f)
                assertEquals(0, l.slotAt(a.x, a.y))
                assertNull(l.slotAt(side / 2, side / 2).takeIf { count > 2 })
            }
        }
    }
}

class DownloadTest {
    private val files = mutableMapOf<String, ByteArray>()
    private val requests = mutableListOf<String>()

    private fun manifest(vararg names: String) = names.mapIndexed { i, n ->
        val b = files.getValue("$n.ogg")
        "$n\t$n.ogg\t${b.size}\t${Sounds.sha256(b)}\t1\t$i"
    }.joinToString("\n")

    private fun withServer(block: (String, AudioStore) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { x ->
            val name = x.requestURI.path.removePrefix("/")
            requests += name
            val b = files[name]
            if (b == null) x.sendResponseHeaders(404, -1)
            else { x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.write(b) }
            x.close()
        }
        server.start()
        val dir = Files.createTempDirectory("audio").toFile()
        try { block("http://127.0.0.1:${server.address.port}/", AudioStore(dir)) }
        finally { server.stop(0); dir.deleteRecursively() }
    }

    @Test fun downloadsOnceAndResumesAfterFailure() = withServer { url, store ->
        files["a.ogg"] = byteArrayOf(1, 2, 3); files["b.ogg"] = byteArrayOf(4, 5)
        files["manifest.tsv"] = manifest("a", "b").toByteArray()
        val b = files.remove("b.ogg")!!
        assertEquals(DownloadResult.RETRY, store.sync(url))
        assertEquals(50, store.progress().percent)
        files["b.ogg"] = b
        requests.clear()
        assertEquals(DownloadResult.COMPLETE, store.sync(url))
        assertEquals(listOf("manifest.tsv", "b.ogg"), requests)
        assertEquals(100, store.progress().percent)
        assertArrayEquals(b, store.find("b")!!.readBytes())
    }

    @Test fun corruptFileIsNeverInstalled() = withServer { url, store ->
        files["a.ogg"] = byteArrayOf(1, 2, 3)
        files["manifest.tsv"] = manifest("a").toByteArray()
        files["a.ogg"] = byteArrayOf(9, 9, 9)
        assertEquals(DownloadResult.RETRY, store.sync(url))
        assertNull(store.find("a"))
        assertTrue(store.dir.listFiles()!!.none { it.name.endsWith(".part") })
    }

    @Test fun offlineIsNotAnError() {
        val store = AudioStore(File(Files.createTempDirectory("off").toFile(), "x"))
        assertEquals(DownloadResult.RETRY, store.sync("http://127.0.0.1:1/"))
        assertNotNull(store.progress())
        assertNull(store.find("missing"))
    }

    @Test fun rejectsPathsOutsideTheStore() {
        assertTrue(runCatching { parseManifest("a\t../x.ogg\t1\t00\t1\t0") }.isFailure)
    }
}
