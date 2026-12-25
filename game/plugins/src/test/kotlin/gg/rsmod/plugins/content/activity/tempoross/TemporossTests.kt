package gg.rsmod.plugins.content.activity.tempoross

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.skills.fishing.Fishing
import gg.rsmod.plugins.content.skills.fishing.FishingItems
import gg.rsmod.plugins.content.skills.fishing.TackleBox
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import org.junit.Assume.assumeTrue
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tempoross after the OSRS Wiki and donor TSPS-241; the fights run on the imported map. */
class TemporossTests {
    // ---- numbers ----

    @Test
    fun `permits, xp and catches follow the Wiki`() {
        assertEquals(0, Tempoross.permitsFor(1999, 0.0))
        assertEquals(1, Tempoross.permitsFor(2000, 0.0))
        assertEquals(2, Tempoross.permitsFor(2350, 0.49))
        assertEquals(1, Tempoross.permitsFor(2350, 0.51))
        assertEquals(4, Tempoross.permitsFor(4100, 0.99))
        assertEquals(listOf(450, 742, 890, 1000), listOf(35, 69, 70, 99).map { Tempoross.xpBase(it) })
        assertEquals(1.0, Tempoross.catchChance(99, Tempoross.Harpoon.PLAIN))
        assertTrue(Tempoross.catchChance(60, Tempoross.Harpoon.CRYSTAL) > Tempoross.catchChance(60, Tempoross.Harpoon.DRAGON))
        assertEquals(2683, TemporossFight.scaled(2683, 1800, 1))
        assertEquals(72_000, TemporossFight.scaled(2683, 1800, 40))
    }

    @Test
    fun `the bars are empty at nothing and never below one percent before that`() {
        assertEquals(listOf(0, 1, 50, 100), listOf(0, 1, 500, 1000).map { TemporossHud.percent(it, 1000) })
        assertEquals(listOf(0, 1, 86, 172), listOf(0, 1, 500, 1000).map { TemporossHud.width(it, 1000) })
        assertEquals(listOf(5, 5, 30, 10), listOf(0, 8, 50, 9).map { TemporossLobby.seconds(it) })
    }

    @Test
    fun `a piece of the spirit angler outfit is worth as much as the angler's`() {
        val angler = listOf(FishingItems.ANGLER_HAT, FishingItems.ANGLER_TOP, FishingItems.ANGLER_WADERS, FishingItems.ANGLER_BOOTS)
        assertEquals(0.025, Fishing.anglerBonus(Tempoross.SPIRIT_ANGLER.toSet()))
        assertEquals(0.025, Fishing.anglerBonus(setOf(angler[0], Tempoross.SPIRIT_TOP, angler[2], Tempoross.SPIRIT_BOOTS)))
        assertEquals(0.008, Fishing.anglerBonus(setOf(Tempoross.SPIRIT_TOP)))
    }

    // ---- the pool ----

    @Test
    fun `what the drop viewer shows is what the pool gives`() {
        val lines = TemporossRewards.lines(99)
        assertEquals(1.0, lines.sumOf { it.third } + 1.0 / TemporossRewards.PET_CHANCE, 1e-9)
        val random = Random(7)
        val found = HashMap<Int, Int>()
        val searches = 400_000
        repeat(searches) { (TemporossRewards.roll(99, { false }, random)?.id ?: -1).let { found.merge(it, 1, Int::plus) } }
        for ((item, _, chance) in lines) {
            val real = (found[item] ?: 0) / searches.toDouble()
            assertTrue(abs(real - chance) < maxOf(chance * 0.05, 0.00025), "$item: $real instead of $chance")
        }
    }

    @Test
    fun `a second barrel is soaked pages and the fish follow the level`() {
        val random = Random(3)
        repeat(20_000) { assertTrue(TemporossRewards.roll(50, { true }, random)?.id !in setOf(FishingItems.FISH_BARREL, Tempoross.TACKLE_BOX)) }
        assertEquals(Items.RAW_HERRING, TemporossRewards.fishFor(35).first().item)
        assertEquals(Items.RAW_MANTA_RAY, TemporossRewards.fishFor(81).last().item)
        assertEquals(230, TemporossRewards.CASKET_LOOT.sumOf { it.weight })
        assertEquals(160, TemporossRewards.MAIN.sumOf { it.weight } + 90)
    }

    @Test
    fun `the tackle box keeps tackle and gives it back`() {
        val player = BacklogBundleWorld.player()
        player.inventory.add(Items.FEATHER, 500)
        player.inventory.add(Items.HARPOON, 2)
        player.inventory.add(Items.RAW_SHARK)
        TackleBox.fill(player)
        assertEquals(mapOf(Items.FEATHER to 500, Items.HARPOON to 2), TackleBox.contents(player).toMap())
        assertEquals(listOf(Items.RAW_SHARK), player.inventory.filterNotNull().map { it.id })
        assertEquals(20, TackleBox.take(player, Items.FEATHER, 20))
        TackleBox.empty(player)
        assertTrue(TackleBox.contents(player).isEmpty())
        assertEquals(500, player.inventory.getItemCount(Items.FEATHER))
        if (world.filestore.data(5, "m58_97") != null) TackleBox.TACKLE.forEach { assertTrue(world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, it).name.isNotBlank()) }
    }

    @Test
    fun `bait works from the tackle box and an unprotected box gives its contents to the killer`() {
        val player = BacklogBundleWorld.player()
        player.inventory.add(Items.FEATHER, 2)
        player.inventory.add(Items.HARPOON)
        TackleBox.fill(player)
        assertEquals(null, TackleBox.bait(player, listOf(Items.FEATHER)))
        player.inventory.add(Tempoross.TACKLE_BOX)
        assertEquals(Items.FEATHER, TackleBox.bait(player, listOf(Items.FISHING_BAIT, Items.FEATHER)))
        TackleBox.useBait(player, listOf(Items.FEATHER))
        assertEquals(1, TackleBox.contents(player)[Items.FEATHER])
        val loot = TackleBox.lostToKiller(player).associate { it.id to it.amount }
        assertEquals(mapOf(Items.FEATHER to 1, Items.HARPOON to 1), loot)
        assertTrue(TackleBox.contents(player).isEmpty())
    }

    // ---- the talk ----

    @Test
    fun `every conversation holds together`() {
        val actions = mutableSetOf<String>()
        fun walk(e: JsonElement) {
            when (e) {
                is JsonArray -> e.forEach(::walk)
                is JsonObject -> {
                    e["call"]?.let { assertTrue(UnkahTalk.talks.has(it.asString), "no ${it.asString}") }
                    e["action"]?.let { actions += it.asString }
                    e.entrySet().forEach { walk(it.value) }
                }
            }
        }
        walk(UnkahTalk.talks)
        assertEquals(setOf("leave", "south", "north", "flakes", "fish", "exchange"), actions)
        val used = listOf("pudi.first", "pudi.again", "pudi.board", "dudi", "nathwood", "sathwood", "gita", "ishmael", "retired", "pool", "angler") +
            listOf("sailor", "taiman", "koanee", "timallus", "lauretta").flatMap { listOf("$it.first", "$it.again") } +
            listOf("pudi", "dudi", "deri", "peri").flatMap { listOf("$it.cove", "$it.coveWon") }
        assertEquals(emptyList(), used.filter { !UnkahTalk.talks.has(it) })
    }

    // ---- the fight, on the real map ----

    private val world get() = BacklogBundleWorld.world

    /** A cache from before the import has no such map square, npc or loc. */
    private fun needsMap() = assumeTrue(Tempoross.ready() && world.filestore.data(5, "m58_97") != null)

    private fun cove(crew: Int = 1): Pair<TemporossCove, List<Client>> {
        needsMap()
        val cove = assertNotNull(TemporossCove.open(world, crew))
        val players = List(crew) { i -> BacklogBundleWorld.player().also { cove.arrive(it, i) } }
        cove.fight.begin()
        return cove to players
    }

    private fun TemporossFight.ticks(n: Int) = repeat(n) { tick() }

    private fun TemporossFight.surface() { while (phase == TemporossFight.Phase.INTRO) tick() }

    @Test
    fun `everything in the cove can be reached from the ship`() {
        val (cove, _) = cove()
        fun near(at: Pair<Int, Int>, size: Int = 1) = (at.first - 1..at.first + size).any { x -> (at.second - 1..at.second + size).any { z -> x to z in cove.floor } }
        assertTrue(cove.floor.size in 200..1500, "${cove.floor.size}")
        TemporossCove.ARRIVALS.forEach { assertTrue(it in cove.floor, "arrival $it") }
        for (spec in TemporossStations.CRATES) {
            assertNotNull(cove.mapLoc(spec.at), "crate ${spec.at}")
            assertNotNull(cove.mapLoc(spec.cannonAt), "cannon ${spec.cannonAt}")
            assertTrue(near(spec.at), "crate ${spec.at}")
        }
        TemporossStations.TETHERS.forEach { assertTrue(near(it.at), "${it.area} ${it.kind}") }
        (TemporossStations.NORTH_SITES + TemporossStations.SOUTH_SITES).forEach { assertTrue(near(it), "spot $it") }
        TemporossStations.POOL_TILES.forEach { assertTrue(near(it, 3), "pool $it") }
        TemporossFight.LOSABLE.keys.forEach { assertNotNull(world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, it).name) }
        cove.close()
        assertEquals(null, Tempoross.coveAt(cove.tile(3035 to 2852)))
    }

    @Test
    fun `cannon fire sinks it, the pools finish it, and permits are paid`() {
        val (cove, players) = cove()
        val player = players.single()
        val fight = cove.fight
        fight.surface()
        assertEquals(TemporossFight.Phase.SURFACED, fight.phase)
        val crate = fight.stations.crates.first()
        repeat(20) { crate.queue.addLast(Tempoross.COOKED) }
        fight.tick()
        assertEquals(2, crate.look, "twenty fish: the full crate")
        while (fight.phase == TemporossFight.Phase.SURFACED) fight.tick().also { assertTrue(fight.ticks < 300) }
        assertEquals(TemporossFight.Phase.SUBMERGED, fight.phase)
        assertEquals(0, fight.energy)
        fight.addPoints(player, 2700)
        fight.damageEssence(fight.maxEssence)
        assertEquals(true, fight.won)
        assertEquals(2, Tempoross.permits(player))
        assertEquals(1, Tempoross.kills(player))
        fight.ticks(40)
        assertTrue(cove.closed)
        assertEquals(TemporossLobby.DOCK, player.tile)
        assertNull(player.attr[Tempoross.INSIDE])
    }

    /** One tick of what he is doing; the queues are internal to the game module. */
    private fun Client.work() = (gg.rsmod.game.model.entity.Pawn::class.java.methods.first { it.name.startsWith("getQueues") }.invoke(this) as gg.rsmod.game.model.queue.QueueTaskSet).cycle()

    /** The fight and the player's own work, tick by tick. */
    private fun run(fight: TemporossFight, player: Client, ticks: Int, until: () -> Boolean = { false }) {
        repeat(ticks) {
            if (until()) return
            fight.tick()
            player.work()
        }
    }

    @Test
    fun `catch, cook, load, and the pool from the player's side`() {
        val (cove, players) = cove()
        val player = players.single()
        val fight = cove.fight
        val stations = fight.stations
        fight.surface()
        player.inventory.add(Items.HARPOON)
        fun npc(osrs: Int) = cove.npcs().first { it.id == BossIds.npc(osrs) }
        // Only his own work runs here: a wave would take fish.
        repeat(5) { stations.fish(player, npc(TemporossStations.SPOT_NORTH)); repeat(12) { player.work() } }
        val raw = player.inventory.getItemCount(Tempoross.RAW)
        assertTrue(raw in 8..20, "$raw fish")
        assertEquals(raw * 5, cove.sailors.getValue(player).points)
        val shrine = gg.rsmod.game.model.entity.DynamicObject(BossIds.loc(TemporossStations.SHRINE)!!, 10, 0, player.tile)
        stations.cook(player, shrine)
        repeat(raw * 3 + 2) { player.work() }
        assertEquals(raw, player.inventory.getItemCount(Tempoross.COOKED))
        assertEquals(raw * 15, cove.sailors.getValue(player).points)
        val energy = fight.energy
        stations.load(player, npc(10577))
        run(fight, player, 70) { !player.inventory.contains(Tempoross.COOKED) }
        run(fight, player, 5)
        assertTrue(fight.energy <= energy - raw * 100, "$energy -> ${fight.energy} for $raw fish")
        fight.damageEnergy(fight.energy)
        run(fight, player, 12)
        stations.fishPool(player, npc(TemporossStations.POOL_INACTIVE))
        run(fight, player, 9)
        assertTrue(fight.maxEssence - fight.essence in 160..240, "${fight.maxEssence - fight.essence}")
        cove.close()
    }

    @Test
    fun `under water the energy comes back, and the fourth time the storm wins`() {
        val (cove, _) = cove()
        val fight = cove.fight
        repeat(3) {
            while (fight.phase != TemporossFight.Phase.SURFACED) fight.tick()
            fight.damageEnergy(fight.maxEnergy)
            assertEquals(TemporossFight.Phase.SUBMERGED, fight.phase)
            fight.ticks(10)
            assertEquals(0, fight.energy)
        }
        while (fight.phase != TemporossFight.Phase.SURFACED) fight.tick()
        fight.ticks(31)
        assertEquals(false, fight.won)
        fight.ticks(4)
        assertTrue(cove.closed)
    }

    @Test
    fun `a rope holds against the wave and the untethered are thrown back`() {
        val (cove, players) = cove(2)
        val (tied, loose) = players
        val fight = cove.fight
        fight.surface()
        listOf(tied, loose).forEach {
            it.inventory.add(Items.ROPE)
            it.inventory.add(Tempoross.RAW, 5)
        }
        val mast = fight.stations.tethers.first { it.spec.area == "west" }
        tied.moveTo(cove.tile(3037 to 2850))
        loose.moveTo(cove.tile(3036 to 2852))
        fight.stations.tether(tied, assertNotNull(mast.loc))
        assertNotNull(tied.attr[MOVEMENT_RESTRICTION_ATTR])
        val before = loose.tile
        fight.wave()
        fight.ticks(13)
        assertEquals(5, tied.inventory.getItemCount(Tempoross.RAW))
        assertTrue(loose.inventory.getItemCount(Tempoross.RAW) < 5)
        assertTrue(cove.x(loose.tile) to cove.z(loose.tile) in cove.floor, "thrown to ${loose.tile} from $before")
        fight.ticks(3)
        assertNull(tied.attr[MOVEMENT_RESTRICTION_ATTR])
        cove.close()
    }

    @Test
    fun `whoever logs out or drops out mid-fight is back on the dock without cove fish`() {
        needsMap()
        val players = List(2) { BacklogBundleWorld.player() }
        assertTrue(Tempoross.sail(world, players))
        val (leaves, crashed) = players
        val cove = assertNotNull(Tempoross.coveOf(leaves))
        players.forEach { it.inventory.add(Tempoross.RAW, 3) }
        Tempoross.logout(leaves)
        assertEquals(TemporossLobby.DOCK, leaves.tile)
        assertEquals(0, leaves.inventory.getItemCount(Tempoross.RAW))
        assertNull(leaves.attr[Tempoross.INSIDE])
        assertFalse(cove.closed, "the other one fights on")
        // After a crash the save still says he is inside.
        assertEquals(true, crashed.attr[Tempoross.INSIDE])
        Tempoross.login(crashed)
        assertEquals(TemporossLobby.DOCK, crashed.tile)
        assertEquals(0, crashed.inventory.getItemCount(Tempoross.RAW))
        assertNull(crashed.attr[Tempoross.INSIDE])
        cove.close()
        Tempoross.tick(world)
        assertNull(Tempoross.coveAt(cove.tile(3035 to 2852)))
    }

    @Test
    fun `the cove is a safe zone only while there is one`() {
        val (cove, players) = cove()
        val tile = cove.tile(3035 to 2852)
        assertTrue(cove.contains(tile))
        Tempoross.dropCoveItems(players.single())
        assertTrue(GuardedZones.contains(TemporossLobby.DECK))
        cove.close()
        assertFalse(GuardedZones.contains(tile))
        assertTrue(players.single().skills.getMaxLevel(Skills.FISHING) == 99 && BossIds.npc(TemporossLobby.PUDI) != null)
    }
}
