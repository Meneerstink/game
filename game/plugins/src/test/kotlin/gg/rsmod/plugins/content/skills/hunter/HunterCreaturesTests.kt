package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** HUNTER-CORE (OPERATIE FINAL census 28-11): the trap creatures and butterflies are the OSRS Wiki infobox values. */
class HunterCreaturesTests {
    private fun c(name: String) = HunterCreatures.ALL.single { it.name == name }

    @Test
    fun `impling capture awards the Wiki base XP for its location`() {
        val puroPuro = Tile(2592, 4320)
        val surface = Tile(3222, 3220)
        val wiki = mapOf(
            Npcs.BABY_IMPLING to (18.0 to 20.0), Npcs.YOUNG_IMPLING to (20.0 to 22.0),
            Npcs.GOURMET_IMPLING to (22.0 to 24.0), Npcs.EARTH_IMPLING to (25.0 to 27.0),
            Npcs.ESSENCE_IMPLING to (27.0 to 29.0), Npcs.ECLECTIC_IMPLING to (30.0 to 32.0),
            Npcs.NATURE_IMPLING to (34.0 to 36.0), Npcs.MAGPIE_IMPLING to (44.0 to 216.0),
            Npcs.NINJA_IMPLING to (50.0 to 240.0), Npcs.DRAGON_IMPLING to (65.0 to 300.0),
        )
        for ((npc, xp) in wiki) {
            val tier = checkNotNull(ImplingData.byNpc(npc))
            assertEquals("Puro-Puro NPC $npc", xp.first, tier.captureXp(puroPuro), 0.0)
            assertEquals("Surface NPC $npc", xp.second, tier.captureXp(surface), 0.0)
        }
    }

    @Test
    fun `sigil of the hunter adds one chinchompa for a roll below 50 percent and leaves other loot alone`() {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.world.random(1..1) } returns 1
        val chinchompas = listOf(Items.CHINCHOMPA, Items.RED_CHINCHOMPA, Items.BLACK_CHINCHOMPA)
        chinchompas.forEach { assertEquals(1, Hunter.catchAmount(player, it, 1..1)) }

        player.attr[Sigils.ATTUNED] = Sigil.THE_HUNTER.number.toString()
        for (chin in chinchompas) {
            every { player.world.randomDouble() } returnsMany listOf(0.49999, 0.50)
            assertEquals(2, Hunter.catchAmount(player, chin, 1..1))
            assertEquals(1, Hunter.catchAmount(player, chin, 1..1))
        }
        assertEquals(1, Hunter.catchAmount(player, Items.BONES, 1..1))
    }

    @Test
    fun `every trap creature has its OSRS Wiki level and plain experience - no fixed multiplier on top of the bracket rate`() {
        val wiki =
            mapOf(
                "Crimson swift" to (1 to 34.0), "Golden warbler" to (5 to 47.0), "Copper longtail" to (9 to 61.2),
                "Cerulean twitch" to (11 to 64.5), "Tropical wagtail" to (19 to 95.2), "Ferret" to (27 to 115.2),
                "Grey chinchompa" to (53 to 198.4), "Red chinchompa" to (63 to 265.0), "Black chinchompa" to (73 to 315.0),
                "Swamp lizard" to (29 to 152.0), "Orange salamander" to (47 to 224.0), "Red salamander" to (59 to 272.0),
                "Black salamander" to (67 to 319.2),
                "Wild kebbit" to (23 to 128.0), "Barb-tailed kebbit" to (33 to 168.0), "Prickly kebbit" to (37 to 204.0),
                "Sabre-toothed kebbit" to (51 to 200.0),
            )
        assertEquals(wiki.keys, HunterCreatures.ALL.map { it.name }.toSet())
        wiki.forEach { (name, v) ->
            assertEquals(name, v.first, c(name).level)
            assertEquals(name, v.second, c(name).xp, 0.0)
        }
    }

    @Test
    fun `birds give bones, raw bird meat and 5-10 feathers of their colour and a snare - chinchompas a box trap`() {
        HunterCreatures.ALL.filter { it.trapItem == Items.BIRD_SNARE }.forEach { bird ->
            assertEquals(bird.name, listOf(Items.BONES, Items.RAW_BIRD_MEAT), bird.loot.take(2).map { it.first })
            assertEquals(bird.name, 5..10, bird.loot[2].second)
        }
        assertEquals(Items.BOX_TRAP, c("Grey chinchompa").trapItem)
        assertEquals(listOf(Items.RED_CHINCHOMPA to 1..1), c("Red chinchompa").loot)
    }

    @Test
    fun `traps at once follow the OSRS table with one more in the Wilderness`() {
        assertEquals(2, HunterCreatures.maxTraps(1, false))
        assertEquals(2, HunterCreatures.maxTraps(39, false))
        assertEquals(3, HunterCreatures.maxTraps(40, false))
        assertEquals(4, HunterCreatures.maxTraps(60, false))
        assertEquals(5, HunterCreatures.maxTraps(80, false))
        assertEquals(6, HunterCreatures.maxTraps(99, true))
    }

    @Test
    fun `each creature npc and caught object maps to exactly one creature`() {
        HunterCreatures.ALL.forEach { creature ->
            creature.npcs.forEach { assertEquals(creature, HunterCreatures.byNpc(it)) }
            // Net-trap creatures have no own caught object (-1): it comes from the young tree (NetTraps).
            if (creature.caughtObj >= 0) assertEquals(creature, HunterCreatures.byCaughtObj(creature.caughtObj))
        }
        assertNull(HunterCreatures.byNpc(-1))
        val own = HunterCreatures.ALL.filter { it.caughtObj >= 0 }
        assertEquals(own.size, own.map { it.caughtObj }.toSet().size)
        val nets = NetTraps.TREES.flatMap { listOf(it.tree, it.set, it.caught) }
        assertEquals(nets.size, nets.toSet().size)
    }

    @Test
    fun `deadfall kebbits are caught on a boulder with knife and logs and give bones plus their part`() {
        val kebbits = HunterCreatures.ALL.filter { it.trapItem == Deadfalls.TRAP_ITEM }
        assertEquals(4, kebbits.size)
        kebbits.forEach { k ->
            assertEquals(k.name, Items.BONES, k.loot.first().first)
            assertTrue(k.name, k.caughtObj >= 0)
            assertTrue(k.name, Deadfalls.BOULDERS.none { it.tree == k.caughtObj || it.set == k.caughtObj })
        }
        assertEquals(Items.KEBBIT_CLAWS, c("Wild kebbit").loot[1].first)
        assertEquals(Items.KEBBIT_SPIKE, c("Prickly kebbit").loot[1].first)
        assertEquals(23, Deadfalls.LEVEL)
        Deadfalls.BOULDERS.forEach { assertEquals(-1, it.caught) }
    }

    @Test
    fun `butterflies are the OSRS levels and experience and become their jar item`() {
        val wiki = mapOf("Ruby harvest" to (15 to 24.0), "Sapphire glacialis" to (25 to 34.0), "Snowy knight" to (35 to 44.0), "Black warlock" to (45 to 54.0))
        assertEquals(wiki.keys, Butterflies.ALL.map { it.name }.toSet())
        Butterflies.ALL.forEach { b ->
            assertEquals(b.name, wiki.getValue(b.name).first, b.level)
            assertEquals(b.name, wiki.getValue(b.name).second, b.xp, 0.0)
        }
        assertEquals(Items.BLACK_WARLOCK, Butterflies.byNpc(gg.rsmod.plugins.api.cfg.Npcs.BLACK_WARLOCK)!!.jarred)
        assertTrue(Butterflies.ALL.all { Butterflies.byNpc(it.npc) == it })
    }

    @Test
    fun `a butterfly is caught barehanded ten levels higher`() {
        val levels = Butterflies.ALL.associate { it.name to Hunter.butterflyLevel(it, net = false) }
        assertEquals(mapOf("Ruby harvest" to 25, "Sapphire glacialis" to 35, "Snowy knight" to 45, "Black warlock" to 55), levels)
        Butterflies.ALL.forEach { assertEquals(it.level, Hunter.butterflyLevel(it, net = true)) }
    }

    @Test
    fun `a freed black warlock boosts Strength by 4 plus 15 percent`() {
        val player = mockk<Player>(relaxed = true)
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>(relaxed = true)
        every { player.skills } returns skills
        every { skills.getMaxLevel(gg.rsmod.plugins.api.Skills.STRENGTH) } returns 99
        HunterRelease.boost(player, Items.BLACK_WARLOCK)
        io.mockk.verify(exactly = 1) { skills.alterCurrentLevel(gg.rsmod.plugins.api.Skills.STRENGTH, 18, 18) }
    }
}
