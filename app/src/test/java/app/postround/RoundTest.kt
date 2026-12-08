package app.postround

import app.postround.data.Content
import app.postround.data.DemoSeed
import app.postround.data.District
import app.postround.domain.Game
import app.postround.domain.GameState
import app.postround.domain.Now
import app.postround.domain.Round
import app.postround.domain.Terrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoundTest {
    private val content = Content.read { p -> File("src/main/assets/content", p).takeIf { it.exists() }?.inputStream() }

    private fun round(): Round {
        val json = javaClass.classLoader!!.getResource("petrogradka.osm.json")!!.readText()
        val d = District.parse(json, DemoSeed.BOX)
        return Round(d, Terrain(d), DemoSeed.HOME)
    }

    @Test
    fun content() {
        assertTrue(content.arcs.size >= 3)
        for (a in content.arcs) {
            assertTrue("${a.id} has steps", a.steps.isNotEmpty())
            for (st in a.steps) {
                for (id in listOf(st.from, st.to)) if (id.isNotBlank() && !id.startsWith("ext:") && id != "post") assertTrue("${a.id}: cast $id", id in content.cast)
                if (st.kind == "pickup") assertTrue("${a.id}: pickup goes to the post", st.to == "post")
            }
        }
        println("content: ${content.arcs.size} stories, ${content.cast.size} cast, ${content.fillers.size} fillers, ${content.telegrams.size} telegrams, ${content.riddles.size} riddles, ${content.names.size} names")
    }

    @Test
    fun houses() {
        val r = round()
        println("houses ${r.houses.size} on ${r.streets.size} streets, post office: ${r.realPost}; kinds ${r.houses.groupingBy { it.kind }.eachCount()}")
        println("motifs ${r.motif.values.groupingBy { it }.eachCount()}")
        assertTrue(r.houses.size > 100)
        assertEquals(r.houses.size, r.byId.size)
    }

    /** Ninety days of a keen postman: every story should end, the old postwoman should write. */
    @Test
    fun ninetyDays() {
        val r = round()
        val g = Game(content)
        val today = LocalDate.of(2026, 10, 1)
        val s = g.newGame(DemoSeed.HOME, Now(today))
        DemoSeed.play(g, s, r, today.plusDays(90), 90)
        val again = GameState.fromJson(s.toJson())
        assertEquals(s.toJson().toString(), again.toJson().toString())
        println("after 90 days: done ${s.done}, km %.1f, stamps ${s.streets.size}/${r.streets.size}, threads ${s.threads.size}, riddles ${s.riddles}, mine ${s.mine.size}, rank ${g.rankName(s).ru}".format(s.km))
        println("stories done ${s.arcDone.size}/${content.arcs.size}: ${s.arcDone}; running ${s.arcs.keys - s.arcDone}")
        println("cast: " + s.cast.entries.joinToString { "${it.key}=${it.value}" })
        assertTrue(s.riddles >= 3)
        assertTrue(s.belt)
        assertTrue("stories finish", s.arcDone.size >= 15)
        assertTrue(s.bag.none { it.to.isBlank() })
        // the delivery log keeps the last week, every day's handing-over in it
        val days = s.delivered.map { it.day }.distinct()
        assertTrue("log keeps a week: $days", days.size in 5..GameState.JOURNAL_DAYS && days.all { it > s.day - GameState.JOURNAL_DAYS })
        val last = s.log.first { it.day == s.day - 1 }
        assertEquals(last.handed, s.delivered.filter { it.day == last.day }.sumOf { h -> h.items.count { it.kind != "pickup" } })
    }
    /** A shut house and a move (#4, #5): every person and piece of mail lands on a door the postman can reach. */
    @Test
    fun rehome() {
        val r = round()
        val g = Game(content)
        val today = LocalDate.of(2026, 10, 1)
        val s = g.newGame(DemoSeed.HOME, Now(today))
        DemoSeed.play(g, s, r, today.plusDays(20), 20)
        val home = s.cast.values.first()
        g.close(s, r, home)
        assertTrue(home !in s.cast.values)
        assertTrue(s.bag.all { g.reachableDoor(s, r, it.to) })
        assertTrue(s.subs.all { g.reachableDoor(s, r, it) })
        // a move: the old houses are unknown on the new map, so all of them find new ones
        val stories = s.arcs.toMap()
        s.cast.keys.toList().forEach { s.cast[it] = "Nowhere|0" }
        s.bag.replaceAll { it.readdressed(if (it.to == "post") "post" else "Nowhere|0") }
        g.rehome(s, r)
        assertTrue(s.cast.values.all { r.byId[it] != null })
        assertTrue(s.bag.all { g.reachableDoor(s, r, it.to) })
        assertEquals(stories, s.arcs.toMap())
    }

    /** A chosen distance (#28): after ninety days the round is wide; kept to 300 m, every door is within it. */
    @Test
    fun reach() {
        val r = round()
        val g = Game(content)
        val today = LocalDate.of(2026, 10, 1)
        val s = g.newGame(DemoSeed.HOME, Now(today))
        DemoSeed.play(g, s, r, today.plusDays(90), 90)
        s.reach = 300
        g.rehome(s, r)
        val near = g.onRound(s, r).map { it.id }.toSet()
        val busy = content.arcs.filter { it.id !in s.arcDone }.flatMap { it.cast }.toSet()
        assertTrue(s.cast.filterKeys { it in busy }.values.all { it in near })
        assertTrue(s.subs.all { it in near })
        assertTrue(s.bag.all { it.to == "post" || it.to in near })
        assertTrue(s.queue.all { it.to == "post" || it.to in near })
        val next = today.plusDays(91)
        g.morning(s, r, Now(next))
        assertTrue("new mail stays near", s.bag.all { it.to == "post" || it.to in near })
        assertEquals(300, GameState.fromJson(s.toJson()).reach)
    }

    /** Standing on a small house beside a tall one, the question goes to the small one, not over its roof (#31). */
    @Test
    fun askWhereStood() {
        val r = round()
        val g = Game(content)
        var spots = 0; var oldWrong = 0; var newWrong = 0
        for (h in r.houses) {
            val b = h.block
            for (y in b.y0..b.y1) for (x in b.x0..b.x1) {
                val bi = r.t.bid[y * r.t.w + x]
                if (bi < 0 || r.t.blocks[bi].index != b.index) continue
                val fx = x + 0.5f; val fy = y + 0.5f
                spots++
                val old = r.houses.filter { g.inReach(r, it, fx, fy) }.minByOrNull { r.metresTo(it, fx, fy) }
                if (old?.id != h.id) oldWrong++
                if (g.askAt(r, fx, fy)?.id != h.id) newWrong++
            }
        }
        println("ask: $spots spots on houses; the old choice missed $oldWrong, the new one $newWrong")
        assertTrue(oldWrong > 0)
        assertEquals(0, newWrong)
        // a tapped house within reach wins over the one stood on
        val h = r.houses.first { a -> r.houses.any { it.id != a.id && g.inReach(r, it, a.block.cx.toFloat(), a.block.y1.toFloat()) } }
        val other = r.houses.first { it.id != h.id && g.inReach(r, it, h.block.cx.toFloat(), h.block.y1.toFloat()) }
        assertEquals(other.id, g.askAt(r, h.block.cx.toFloat(), h.block.y1.toFloat(), other.id)?.id)
    }

    /** A country map with no house numbers: the buildings around home get them, the same way each time. */
    @Test
    fun neighboursOnABareMap() {
        val json = javaClass.classLoader!!.getResource("petrogradka.osm.json")!!.readText()
        fun bare(): Round {
            val d = District.parse(json, DemoSeed.BOX)
            val b = District(d.south, d.west, d.north, d.east, d.mpp, d.buildings, d.roads, d.water, d.greens, d.trees, d.lamps, d.places, emptyList(), d.shut)
            return Round(b, Terrain(b), DemoSeed.HOME)
        }
        val r = bare()
        println("neighbours ${r.houses.size} on ${r.streets.size} streets")
        assertTrue(r.houses.size >= 40)
        assertTrue(r.houses.all { it.guessed })
        assertEquals(r.houses.map { it.id }, bare().houses.map { it.id })
        assertTrue(round().houses.none { it.guessed })
    }

    /** Stamps on offer are the streets of today's round, plus those already collected (#34). */
    @Test
    fun stampsOfTheRound() {
        val r = round()
        val g = Game(content)
        val s = g.newGame(DemoSeed.HOME, Now(LocalDate.of(2026, 10, 1)))
        val open = g.openStreets(s, r)
        val round = g.onRound(s, r).mapTo(HashSet()) { it.street }
        assertTrue(open.all { it in round })
        assertTrue(open.size < r.streets.size)
    }

    /** Out on the round no new doors appear: what didn't fit waits for tomorrow's bag (#33). */
    @Test
    fun noNewDoorsMidday() {
        val r = round()
        val g = Game(content)
        val today = LocalDate.of(2026, 10, 1)
        val s = g.newGame(DemoSeed.HOME, Now(today))
        g.morning(s, r, Now(today))
        val h = g.onRound(s, r).first()
        s.queue += app.postround.domain.Item(s.nextId++, "letter", h.id, arrive = s.day)
        s.bag.clear()
        assertTrue(g.topUp(s, Now(today), midday = true).isEmpty())
        assertEquals(1, g.topUp(s, Now(today)).size)
    }
}
