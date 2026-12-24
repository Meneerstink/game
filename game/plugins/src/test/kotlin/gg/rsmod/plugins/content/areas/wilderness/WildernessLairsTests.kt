package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * N522 bundle 4a: the OSRS Wilderness boss lair fee - 50,000 coins (inventory, then bank), 10,000 less per top-damage boss kill, lost
 * (and dropped for the killer) only to a player kill before leaving the Wilderness since the last lair / Escape Caves visit.
 */
class WildernessLairsTests {
    private fun player(inventory: Int, bank: Int, at: Tile = Tile(3321, 3790)): Player {
        val coinDef = ItemDef(Items.COINS_995).apply { name = "Coins"; stacks = true }
        val definitions = mockk<DefinitionSet>(relaxed = true)
        every { definitions.get(ItemDef::class.java, any()) } returns coinDef
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns definitions
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.tile } returns at
        every { player.inventory } returns ItemContainer(definitions, 28, ContainerStackType.STACK)
        every { player.bank } returns ItemContainer(definitions, 800, ContainerStackType.STACK)
        if (inventory > 0) player.inventory.add(Items.COINS_995, inventory)
        if (bank > 0) player.bank.add(Items.COINS_995, bank)
        return player
    }

    @Test
    fun `owner 24-12 - every boss lair entrance opens without a diary or a boss task`() {
        val p = player(0, 0)
        listOf(
            WildernessLairs.CALLISTO_DEN_ENTRANCE,
            WildernessLairs.VETION_REST_ENTRANCE,
            WildernessLairs.SILK_CHASM_ENTRANCE,
            WildernessLairs.HUNTERS_END_ENTRANCE,
            WildernessLairs.SKELETAL_TOMB_ENTRANCE,
            WildernessLairs.WEB_CHASM_ENTRANCE,
        ).forEach { assertTrue(WildernessLairs.entryAllowed(p, it), "entrance $it") }
    }

    @Test
    fun `OSRS rule - medium diary opens multi lairs and hard diary opens singles plus lairs`() {
        val p = player(0, 0)
        val multi = listOf(WildernessLairs.CALLISTO_DEN_ENTRANCE, WildernessLairs.VETION_REST_ENTRANCE, WildernessLairs.SILK_CHASM_ENTRANCE)
        val singles = listOf(WildernessLairs.HUNTERS_END_ENTRANCE, WildernessLairs.SKELETAL_TOMB_ENTRANCE, WildernessLairs.WEB_CHASM_ENTRANCE)

        Diaries.setClaimed(p, Diaries.Diary.WILDERNESS, 2)
        multi.forEach { assertTrue(WildernessLairs.osrsRequirementMet(p, it), "entrance $it") }
        singles.forEach { assertFalse(WildernessLairs.osrsRequirementMet(p, it), "entrance $it") }

        Diaries.setClaimed(p, Diaries.Diary.WILDERNESS, 3)
        (multi + singles).forEach { assertTrue(WildernessLairs.osrsRequirementMet(p, it), "entrance $it") }
    }

    @Test
    fun `OSRS rule - matching active Krystilia boss task opens both lairs without a diary`() {
        val p = player(0, 0)
        val entrances = mapOf(
            SlayerAssignment.CALLISTO to listOf(WildernessLairs.CALLISTO_DEN_ENTRANCE, WildernessLairs.HUNTERS_END_ENTRANCE),
            SlayerAssignment.VETION to listOf(WildernessLairs.VETION_REST_ENTRANCE, WildernessLairs.SKELETAL_TOMB_ENTRANCE),
            SlayerAssignment.VENENATIS to listOf(WildernessLairs.SILK_CHASM_ENTRANCE, WildernessLairs.WEB_CHASM_ENTRANCE),
        )
        p.attr[Krystilia.TASK] = true
        p.attr[SLAYER_AMOUNT] = 2
        for ((task, allowed) in entrances) {
            p.attr[SLAYER_ASSIGNMENT] = task.identifier
            for (entrance in entrances.values.flatten()) {
                assertEquals(entrance in allowed, WildernessLairs.osrsRequirementMet(p, entrance), "task $task, entrance $entrance")
            }
        }

        p.attr[SLAYER_AMOUNT] = 0
        entrances.values.flatten().forEach { assertFalse(WildernessLairs.osrsRequirementMet(p, it), "entrance $it") }
    }

    @Test
    fun `the Escape Caves drain run energy at the prayer rate - 1 point per 5 ticks, more the longer you stay, never below 0`() {
        val p = player(0, 0, at = Tile(3350, 10260))
        var run = 50.0
        every { p.runEnergy } answers { run }
        every { p.runEnergy = any() } answers { run = firstArg() }
        p.attr[WildernessLairs.ESCAPE_DRAIN_TICKS] = 0
        repeat(5) { WildernessLairs.tick(p) }
        assertEquals(49.0, run) // tick 5: max(1, 5 / 20) = 1
        repeat(35) { WildernessLairs.tick(p) }
        assertEquals(41.0, run) // ticks 10..35 take 1 each (6), ticks 40 takes 2
        run = 1.0
        repeat(5) { WildernessLairs.tick(p) }
        assertEquals(0.0, run)
    }

    @Test
    fun `someone entering a lair stops everyone inside that lair from teleporting for 3 ticks, other lairs and the surface stay free`() {
        val den = WildernessLairs.LAIRS.single { it.name == "Callisto's Den" }
        val inDen = Tile(3360, 10330, 0)
        WildernessLairs.noteEntry(den.arrival, 1000)
        assertTrue(WildernessLairs.entryTeleportLocked(inDen, 1000))
        assertTrue(WildernessLairs.entryTeleportLocked(inDen, 1002))
        assertFalse(WildernessLairs.entryTeleportLocked(inDen, 1003))
        val rest = WildernessLairs.LAIRS.single { it.name == "Vet'ion's Rest" }
        assertFalse(WildernessLairs.entryTeleportLocked(rest.arrival, 1001))
        assertFalse(WildernessLairs.entryTeleportLocked(Tile(3291, 3848), 1001))
        WildernessLairs.noteEntry(Tile(3424, 10212, 2), 2000) // Silk Chasm
        assertTrue(WildernessLairs.entryTeleportLocked(Tile(3430, 10215, 2), 2001))
        WildernessLairs.noteEntry(Tile(3291, 3848), 3000) // an exit to the surface marks nothing
        assertFalse(WildernessLairs.entryTeleportLocked(Tile(3291, 3848), 3000))
    }

    @Test
    fun `the 50,000 fee comes from the inventory then the bank, and each top-damage boss kill takes 10,000 off the next fee`() {
        val p = player(inventory = 20_000, bank = 100_000)
        assertEquals(50_000, WildernessLairs.fee(p))
        assertTrue(WildernessLairs.pay(p))
        assertEquals(0, p.inventory.getItemCount(Items.COINS_995))
        assertEquals(70_000, p.bank.getItemCount(Items.COINS_995))
        assertTrue(WildernessLairs.paid(p))

        repeat(2) { WildernessLairs.onTopDamageKill(p) }
        assertEquals(30_000, WildernessLairs.fee(p))
        repeat(9) { WildernessLairs.onTopDamageKill(p) }
        assertEquals(0, WildernessLairs.fee(p), "never below nothing")

        val short = player(inventory = 10_000, bank = 39_999)
        assertFalse(WildernessLairs.pay(short))
        assertEquals(10_000, short.inventory.getItemCount(Items.COINS_995))
        assertFalse(WildernessLairs.paid(short))
    }

    @Test
    fun `a player kill before leaving the Wilderness drops the paid fee for the killer, once - a monster death costs nothing`() {
        val p = player(0, 50_000)
        WildernessLairs.pay(p)
        p.attr[WildernessLairs.SINCE_VISIT] = true
        assertEquals(emptyList(), WildernessLairs.onDeath(p, null), "a monster death keeps the fee")
        assertTrue(WildernessLairs.paid(p))
        val loot = WildernessLairs.onDeath(p, player(0, 0))
        assertEquals(listOf(Items.COINS_995 to 50_000), loot.map { it.id to it.amount })
        assertFalse(WildernessLairs.paid(p))
        assertEquals(emptyList(), WildernessLairs.onDeath(p, player(0, 0)))
    }

    @Test
    fun `leaving the Wilderness ends the visit, so a later player kill keeps the fee`() {
        val p = player(0, 50_000, at = Tile(3222, 3218)) // Lumbridge
        WildernessLairs.pay(p)
        p.attr[WildernessLairs.SINCE_VISIT] = true
        WildernessLairs.tick(p)
        assertFalse(p.attr[WildernessLairs.SINCE_VISIT] == true)
        assertEquals(emptyList(), WildernessLairs.onDeath(p, player(0, 0)))
        assertTrue(WildernessLairs.paid(p))

        val inWild = player(0, 50_000, at = Tile(3321, 3790))
        inWild.attr[WildernessLairs.SINCE_VISIT] = true
        WildernessLairs.tick(inWild)
        assertTrue(inWild.attr[WildernessLairs.SINCE_VISIT] == true, "still in the Wilderness")
    }

    @Test
    fun `the Escape Caves routes pair each surface cave with its arrival and its exit, and lair exits share a point within 10 seconds`() {
        assertEquals(4, WildernessLairs.ESCAPE_ROUTES.size)
        WildernessLairs.ESCAPE_ROUTES.forEach { r ->
            assertTrue(WildernessLairs.inEscapeCaves(r.arrival), "${r.arrival}")
            assertTrue(WildernessLairs.inEscapeCaves(r.exitTile), "${r.exitTile}")
            assertTrue(kotlin.math.abs(r.arrival.x - r.exitTile.x) <= 2 && kotlin.math.abs(r.arrival.z - r.exitTile.z) <= 2, "arrival beside its exit")
            assertEquals(r, WildernessLairs.surfaceRoute(r.surface))
            assertEquals(r, WildernessLairs.exitRoute(r.exitTile))
        }
        WildernessLairs.LAIR_EXIT_POINTS.forEach { assertTrue(WildernessLairs.inEscapeCaves(it), "$it") }
        val silk = WildernessLairs.SILK_CHASM_EXIT
        val first = WildernessLairs.lairExitPoint(silk, 1000) { 1 }
        assertEquals(first, WildernessLairs.lairExitPoint(silk, 1010) { 2 }, "within 17 ticks: the same point")
        assertEquals(WildernessLairs.LAIR_EXIT_POINTS[0], WildernessLairs.lairExitPoint(-1, 1011) { 0 }, "another lair rolls its own point")
        assertEquals(WildernessLairs.LAIR_EXIT_POINTS[2], WildernessLairs.lairExitPoint(silk, 1030) { 2 })
    }

    @Test
    fun `the four new lairs - each exit tile names one lair, big lairs lead to the Escape Caves, levels follow the OSRS Wiki`() {
        assertEquals(4, WildernessLairs.LAIRS.size)
        WildernessLairs.LAIRS.forEach { lair ->
            assertEquals(lair, WildernessLairs.lairByExit(lair.exitLoc, lair.exitTile), lair.name)
            assertEquals(lair, WildernessLairs.lairByEntrance(lair.entrance), lair.name)
            assertTrue(lair.contains(lair.arrival), "${lair.name} arrival inside")
            assertTrue(lair.contains(lair.exitTile), "${lair.name} exit inside")
        }
        assertEquals(listOf("Callisto's Den", "Vet'ion's Rest"), WildernessLairs.LAIRS.filter { it.surfaceExit == null }.map { it.name })
        val levels = WildernessLairs.LAIRS.associate { it.name to it.arrival.getWildernessLevel() }
        assertEquals(mapOf("Callisto's Den" to 40, "Vet'ion's Rest" to 35, "Hunter's End" to 21, "Skeletal Tomb" to 21), levels)
        assertEquals(35, gg.rsmod.game.model.Tile(3424, 10212, 2).getWildernessLevel(), "Silk Chasm")
        assertTrue(gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses.CALLISTO_SPAWN.let { WildernessLairs.LAIRS[0].contains(it) })
        assertTrue(gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses.VETION_SPAWN.let { WildernessLairs.LAIRS[1].contains(it) })
    }

    @Test
    fun `the Escape Caves are open - the four surface caves are placed and the camera fix is in the client`() {
        assertTrue(WildernessLairs.ESCAPE_CAVES_OPEN)
        assertEquals(4, WildernessLairs.SURFACE.count { it.id == WildernessLairs.ESCAPE_CAVE_SURFACE })
    }

    @Test
    fun `while the Escape Caves are closed only the Silk Chasm entrance is placed and its exit leads to its approach side`() {
        if (WildernessLairs.ESCAPE_CAVES_OPEN) return
        assertEquals(listOf(WildernessLairs.SILK_CHASM_ENTRANCE, WildernessLairs.WEB_CHASM_ENTRANCE), WildernessLairs.SURFACE.map { it.id })
        val exit = WildernessLairs.SILK_CHASM_SURFACE_EXIT
        assertTrue(kotlin.math.abs(exit.x - 3321) <= 2 && kotlin.math.abs(exit.z - 3794) <= 2, "beside the entrance")
    }

    @Test fun `logout follows the March 2026 hotfix while small lairs use their own surface exits`() {
        val den = WildernessLairs.LAIRS.single { it.name == "Callisto's Den" }
        val rest = WildernessLairs.LAIRS.single { it.name == "Vet'ion's Rest" }
        val hunters = WildernessLairs.LAIRS.single { it.name == "Hunter's End" }
        assertEquals(WildernessLairs.surfaceLanding(WildernessLairs.ESCAPE_ROUTES[1]), WildernessLairs.logoutExit(den.arrival, 1000) { 1 })
        assertEquals(WildernessLairs.surfaceLanding(WildernessLairs.ESCAPE_ROUTES[2]), WildernessLairs.logoutExit(rest.arrival, 2000) { 2 })
        assertEquals(WildernessLairs.surfaceLanding(WildernessLairs.ESCAPE_ROUTES[0]), WildernessLairs.logoutExit(gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat.VENENATIS_ARENA.spawn, 3000) { 0 })
        assertEquals(hunters.surfaceExit, WildernessLairs.logoutExit(hunters.arrival, 4000) { 0 })
        val tomb = WildernessLairs.LAIRS.single { it.name == "Skeletal Tomb" }
        assertEquals(tomb.surfaceExit, WildernessLairs.logoutExit(tomb.arrival, 4000) { 0 })
        assertEquals(WildernessLairs.WEB_CHASM_SURFACE_EXIT, WildernessLairs.logoutExit(Tile(1632, 11556, 2), 4000) { 0 })
        kotlin.test.assertNull(WildernessLairs.logoutExit(Tile(3164, 3494), 5000) { 0 })
        repeat(4) { r -> assertFalse(WildernessLairs.inEscapeCaves(WildernessLairs.logoutExit(den.arrival, 1000) { r }!!)) }
    }

    @Test fun `lair arrivals also drain after prolonged residence and reconnect cannot reset stored residence`() {
        val p = player(0, 0, Tile(3350, 10260))
        var run = 10.0
        every { p.runEnergy } answers { run }
        every { p.runEnergy = any() } answers { run = firstArg() }
        repeat(WildernessLairs.ESCAPE_DWELL_GRACE_TICKS) { WildernessLairs.tick(p) }
        assertEquals(10.0, run)
        repeat(5) { WildernessLairs.tick(p) }
        assertEquals(9.0, run)
        // Login loads the persisted counter. Surface-entry state is absent on a lair arrival.
        p.attr[WildernessLairs.ESCAPE_STAY_TICKS] = 90
        repeat(5) { WildernessLairs.tick(p) }
        assertEquals(7.0, run)
        every { p.tile } returns Tile(3283, 3773)
        WildernessLairs.tick(p)
        kotlin.test.assertNull(p.attr[WildernessLairs.ESCAPE_STAY_TICKS])
    }

    @Test fun `Artio grants the same capped discount and incomplete forms grant none`() {
        val p = player(0, 50_000)
        WildernessLairs.onCompletedKill(p, gg.rsmod.plugins.api.cfg.Npcs.VETION_OLD)
        WildernessLairs.onCompletedKill(p, gg.rsmod.plugins.api.cfg.Npcs.CALVARION)
        assertEquals(50_000, WildernessLairs.fee(p))
        repeat(4) { WildernessLairs.onCompletedKill(p, gg.rsmod.plugins.api.cfg.Npcs.ARTIO) }
        assertTrue(WildernessLairs.pay(p))
        p.attr[WildernessLairs.SINCE_VISIT] = true
        assertEquals(10_000, WildernessLairs.onDeath(p, player(0, 0)).single().amount, "only paid escrow is refunded")
        repeat(5) { WildernessLairs.onCompletedKill(p, gg.rsmod.plugins.api.cfg.Npcs.ARTIO) }
        assertTrue(WildernessLairs.pay(p))
        p.attr[WildernessLairs.SINCE_VISIT] = true
        assertTrue(WildernessLairs.onDeath(p, player(0, 0)).isEmpty(), "a free entry cannot mint 50k")
    }

    @Test fun `Peek uses completed counts for both phases and includes Artio and Calvarion`() {
        val p = player(0, 0)
        val ids = gg.rsmod.plugins.api.cfg.Npcs
        every { p.getNpcKillCount(any()) } returns 0
        every { p.getNpcKillCount(ids.VETION_OLD) } returns 1000
        every { p.getNpcKillCount(ids.VETION_REBORN_OLD) } returns 19
        val rest = WildernessLairs.LAIRS.single { it.name == "Vet'ion's Rest" }
        assertEquals(19, WildernessLairs.peekKillCount(p, rest))
        every { p.getNpcKillCount(ids.ARTIO) } returns 20
        every { p.getNpcKillCount(ids.CALVARION_ENRAGED) } returns 21
        assertEquals(20, WildernessLairs.peekKillCount(p, WildernessLairs.LAIRS.single { it.name == "Hunter's End" }))
        assertEquals(21, WildernessLairs.peekKillCount(p, WildernessLairs.LAIRS.single { it.name == "Skeletal Tomb" }))
    }
}
