package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.TestClock
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.ardougne.SilkMerchant
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaveResurrection
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DIARIES-OSRS 54 (Fight Cave resurrection), 55 (silk for 60 coins) and 87 (Camulet destinations). */
class DiarySmallPerksTests {
    private val definitions = mockk<DefinitionSet>(relaxed = true).also {
        every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).apply { if (id == Items.COINS_995 || id == SilkMerchant.NOTED_SILK) stacks = true } }
    }
    private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
    private val bag = ItemContainer(definitions, INVENTORY_KEY)
    private val attributes = AttributeMap()
    private val levels = SkillSet(25)
    private var hp = 0
    private val player = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.inventory } returns bag
        every { it.attr } returns attributes
        every { it.skills } returns levels
        every { it.tile } returns Tile(2655, 3302)
        every { it.getMaximumLifepoints() } returns 99
        every { it.setCurrentLifepoints(any()) } answers { hp = firstArg() }
    }

    @AfterTest fun reset() = TestClock.reset()

    private fun done(id: String) = Diaries.done(player).contains(id)

    @Test
    fun `the fight cave saves an elite Karamja player once a day with full stats`() {
        for (tiers in 0..3) {
            Diaries.setClaimed(player, Diary.KARAMJA, tiers)
            assertFalse(FightCaveResurrection.use(player), "tiers $tiers")
        }
        Diaries.setClaimed(player, Diary.KARAMJA, 4)
        levels.setBaseLevel(Skills.PRAYER, 70)
        levels.setCurrentLevel(Skills.PRAYER, 1)
        assertTrue(FightCaveResurrection.use(player))
        assertEquals(99, hp)
        assertEquals(70, levels.getCurrentLevel(Skills.PRAYER))
        verify { player.clearHits() }
        assertFalse(FightCaveResurrection.use(player), "second death on the same day")
        TestClock.advance(86_400_000)
        assertTrue(FightCaveResurrection.use(player), "the next day")
    }

    @Test
    fun `both ghostspeak amulets let you understand a ghost when worn, another amulet does not`() {
        val worn = ItemContainer(definitions, gg.rsmod.game.model.container.key.EQUIPMENT_KEY)
        every { player.equipment } returns worn
        val slot = gg.rsmod.plugins.api.EquipmentType.AMULET.id
        assertFalse(DiaryItems.ghostspeak(player))
        for (amulet in listOf(Items.GHOSTSPEAK_AMULET, Items.GHOSTSPEAK_AMULET_4250)) {
            worn[slot] = gg.rsmod.game.model.item.Item(amulet)
            assertTrue(DiaryItems.ghostspeak(player), "$amulet")
        }
        worn[slot] = gg.rsmod.game.model.item.Item(Items.AMULET_OF_STRENGTH)
        assertFalse(DiaryItems.ghostspeak(player))
    }

    @Test
    fun `the cave asks for the resurrection only while the attempt runs`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/areas/tzhaar/fightcaves/FightCaves.kt").readText()
        assertTrue(source.contains("player.preventDeath = { inCave(player) && FightCaveResurrection.use(player) }"))
        assertTrue(source.substringAfter("fun leave(").substringBefore("\n    }\n").contains("player.preventDeath = null"))
        assertTrue(source.substringAfter("fun clearSession(").substringBefore("\n    }\n").contains("player.preventDeath = null"))
    }

    @Test
    fun `only silk sold for 60 finishes the Ardougne task`() {
        val task = Diaries.tasks(Diary.ARDOUGNE, Diaries.Tier.EASY)[2].id
        assertEquals(0, SilkMerchant.sell(player, 60))
        for (price in listOf(20, 40, 50)) {
            bag.add(Items.SILK, 2)
            assertEquals(2, SilkMerchant.sell(player, price))
            assertFalse(done(task), "sold for $price")
        }
        bag.add(Items.SILK, 3)
        assertEquals(3, SilkMerchant.sell(player, 60))
        assertTrue(done(task))
        assertEquals(0, bag.getItemCount(Items.SILK))
        assertEquals(2 * (20 + 40 + 50) + 3 * 60, bag.getItemCount(Items.COINS_995))
    }

    @Test
    fun `a full bag of silk is paid out`() {
        bag.add(Items.SILK, 28)
        assertEquals(28, SilkMerchant.sell(player, 60))
        assertEquals(28 * 60, bag.getItemCount(Items.COINS_995))
    }

    @Test
    fun `both Camulet landings are open floor, and the ladder out of the temple can be reached`() {
        val inside = Landing.pocket(RealMapWorld.world.collision, Tile(3105, 9315), limit = 5000)
        assertTrue(inside.size > 40, "inside: ${inside.size}")
        assertTrue(inside.any { it.isWithinRadius(Tile(3104, 9309), 1) }, "ladder")
        assertTrue(Landing.pocket(RealMapWorld.world.collision, Tile(3191, 2924), limit = 3000).size > 1000, "entrance")
    }

    @Test
    fun `Pyramid Plunder, the Barrows chest and the antivenom are the OSRS tasks again`() {
        fun id(diary: Diary, tier: Diaries.Tier, n: Int) = Diaries.tasks(diary, tier)[n - 1].id
        for (skill in listOf(Skills.THIEVING, Skills.DEFENCE)) levels.setBaseLevel(skill, 99)
        val sarcophagus = id(Diary.DESERT, Diaries.Tier.EASY, 9)
        val goldChest = id(Diary.DESERT, Diaries.Tier.ELITE, 5)
        val barrows = id(Diary.MORYTANIA, Diaries.Tier.ELITE, 6)
        Diaries.event(player, "plunder:sarcophagus:2")
        Diaries.event(player, "plunder:chest:7")
        assertFalse(done(sarcophagus) || done(goldChest) || done(barrows))
        Diaries.event(player, "plunder:sarcophagus:1")
        Diaries.event(player, "plunder:chest:8")
        Diaries.event(player, "chest:barrows in a set")
        assertTrue(done(sarcophagus) && done(goldChest) && done(barrows))
        val potion = Diaries.tasks(Diary.KARAMJA, Diaries.Tier.ELITE)[3].trigger as Diaries.Trigger.Gain
        assertTrue(potion.area!!.has(Tile(2733, 3225)))
        assertTrue("anti-venom(4)" in potion.names.map { it.lowercase() })
        assertEquals(8, gg.rsmod.plugins.content.activity.pyramid_plunder.PlunderRules.rooms.size)
    }

    @Test
    fun `hunting, crevice, gem rock, sewer and stairs tasks are the OSRS tasks again`() {
        fun task(diary: Diary, tier: Diaries.Tier, n: Int) = Diaries.tasks(diary, tier)[n - 1]
        for (skill in listOf(Skills.HUNTER, Skills.AGILITY, Skills.WOODCUTTING)) levels.setBaseLevel(skill, 99)
        mapOf(
            task(Diary.WESTERN, Diaries.Tier.MEDIUM, 3) to "hunt:${gg.rsmod.plugins.content.skills.hunter.Pitfall.Beast.LARUPIA.label}",
            task(Diary.WESTERN, Diaries.Tier.HARD, 4) to "hunt:falconry:${gg.rsmod.plugins.content.skills.hunter.Falconry.Catch.DASHING.name.lowercase()}",
            task(Diary.ARDOUGNE, Diaries.Tier.HARD, 6) to "hunt:red salamander",
            task(Diary.DESERT, Diaries.Tier.EASY, 1) to "hunt:golden warbler",
            task(Diary.DESERT, Diaries.Tier.EASY, 10) to "cactus:water",
            task(Diary.DESERT, Diaries.Tier.MEDIUM, 3) to "hunt:orange salamander",
            task(Diary.FREMENNIK, Diaries.Tier.EASY, 1) to "hunt:cerulean twitch",
            task(Diary.FREMENNIK, Diaries.Tier.MEDIUM, 6) to "hunt:snowy knight",
            task(Diary.FREMENNIK, Diaries.Tier.HARD, 2) to "hunt:${gg.rsmod.plugins.content.skills.hunter.Pitfall.Beast.KYATT.label}",
            task(Diary.FREMENNIK, Diaries.Tier.HARD, 5) to "craft:neitiznot shield",
            task(Diary.MORYTANIA, Diaries.Tier.MEDIUM, 1) to "hunt:swamp lizard",
            task(Diary.FALADOR, Diaries.Tier.MEDIUM, 11) to "shortcut:dwarven mine crevice",
            task(Diary.KARAMJA, Diaries.Tier.MEDIUM, 14) to "hunt:${gg.rsmod.plugins.content.skills.hunter.Pitfall.Beast.GRAAHK.label}",
        ).forEach { (task, event) ->
            assertFalse(done(task.id), task.id)
            Diaries.event(player, event)
            assertTrue(done(task.id), task.id)
        }
        val topaz = task(Diary.KARAMJA, Diaries.Tier.MEDIUM, 19).trigger as Diaries.Trigger.Gain
        assertTrue(topaz.area!!.has(Tile(2821, 2998)) && topaz.area!!.has(Tile(2840, 9397)))
        val magic = task(Diary.LUMBRIDGE, Diaries.Tier.ELITE, 3).trigger as Diaries.Trigger.Gain
        assertTrue(magic.area!!.has(Tile(3368, 3312)))
        val platebody = task(Diary.LUMBRIDGE, Diaries.Tier.ELITE, 4).trigger as Diaries.Trigger.Gain
        assertTrue(platebody.area!!.has(Tile(3112, 9688)))
        val stairs = task(Diary.KARAMJA, Diaries.Tier.MEDIUM, 17).trigger as Diaries.Trigger.Enter
        assertTrue(stairs.area!!.has(Tile(2643, 9594, 2)) && !stairs.area!!.has(Tile(2648, 9591, 0)))
    }
}
