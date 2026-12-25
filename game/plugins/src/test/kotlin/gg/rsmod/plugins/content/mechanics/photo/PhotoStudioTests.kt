package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR
import gg.rsmod.plugins.content.inter.attack.AttackTab
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PhotoStudioTests {
    @Test
    fun `FOTOTOOL2-1812 the search never finds removed items`() {
        fun def(id: Int) = ItemDef(id).apply { equipSlot = EquipmentType.HEAD.id }
        assertTrue(PhotoStudio.findable(def(Items.RUNE_FULL_HELM), EquipmentType.HEAD))
        assertFalse(PhotoStudio.findable(def(Items.RUNE_FULL_HELM), EquipmentType.CHEST))
        assertFalse(PhotoStudio.findable(def(Items.PERNIX_COWL), EquipmentType.HEAD))
        assertFalse(PhotoStudio.findable(def(Items.CORRUPT_DRAGON_MED_HELM), EquipmentType.HEAD))
    }

    @Test
    fun `twenty-two actors fit and removal clears placement and frees a slot`() {
        val scene = PhotoStudio.Scene(client())
        val cast = List(PhotoStudio.MAX_ACTORS + 1) { client() }
        cast.take(PhotoStudio.MAX_ACTORS).forEach { assertTrue(scene.add(it)) }
        assertFalse(scene.add(cast.last()))
        scene.placing = cast.first()

        PhotoStudio.remove(scene, cast.first())

        assertNull(scene.placing)
        verify(exactly = 1) { cast.first().handleLogout() }
        assertTrue(scene.add(cast.last()))
        assertEquals(PhotoStudio.MAX_ACTORS, scene.actors.size)
    }

    @Test
    fun `FOTOSTUDIO-DMM-DRUKTE every tier has cheap mid and high gear and 22 names`() {
        assertEquals(22, PhotoStudio.MAX_ACTORS)
        assertEquals(PhotoStudio.MAX_ACTORS, PhotoCrowd.NAMES.distinct().size)
        PhotoCrowd.Tier.values().forEach { tier ->
            PhotoCrowd.Budget.values().forEach { budget -> assertTrue(PhotoCrowd.KITS.getValue(tier).getValue(budget).isNotEmpty(), "$tier $budget") }
        }
        assertEquals(listOf(1, 20, 42, 70, 99), PhotoCrowd.Tier.values().map { it.defence })
        val random = kotlin.random.Random(7)
        val tiers = List(500) { PhotoCrowd.pickTier("mix", random) }.toSet()
        assertEquals(PhotoCrowd.Tier.values().toSet(), tiers)
        assertSame(PhotoCrowd.Tier.VOID, PhotoCrowd.pickTier("void"))
        assertSame(PhotoCrowd.Budget.HIGH, PhotoCrowd.pickBudget("high"))
    }

    @Test
    fun `new actor retaliates by default and cannot save`() {
        val director = client()
        val actor = client()

        PhotoStudio.configureActor(actor, director)

        assertSame(director, PhotoStudio.ownerOf(actor))
        assertTrue(actor.attr[PHOTO_ACTOR_ATTR] == true)
        assertTrue(actor.attr[NEVER_SAVE_ATTR] == true)
        verify { actor.varps.setState(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 0) }
    }

    @Test
    fun `food uses displayed HP strictly below the threshold and respects delay`() {
        val actor = client()
        every { actor.skills.getMaxLevel(Skills.CONSTITUTION) } returns 99
        every { actor.getCurrentLifepoints() } returns 51
        assertFalse(PhotoStudio.shouldEat(actor))
        assertFalse(PhotoStudio.setEatBelow(actor, 100))
        assertTrue(PhotoStudio.setEatBelow(actor, 50))

        every { actor.getCurrentLifepoints() } returns 50
        assertFalse(PhotoStudio.shouldEat(actor))
        every { actor.getCurrentLifepoints() } returns 49
        assertTrue(PhotoStudio.shouldEat(actor))
        actor.timers[FOOD_DELAY] = 3
        assertFalse(PhotoStudio.shouldEat(actor))
        actor.timers.remove(FOOD_DELAY)
        assertTrue(PhotoStudio.setEatBelow(actor, 0))
        assertFalse(PhotoStudio.shouldEat(actor))
    }

    @Test
    fun `owner 18-12 a bot wears an Ankou Legendary Look with its skin and gets its own kits back`() {
        val actor = client()
        var appearance = gg.rsmod.game.model.Appearance.DEFAULT.copy(looks = intArrayOf(0, 10, 18, 26, 33, 36, 42), colors = IntArray(11))
        every { actor.appearance } answers { appearance }
        every { actor.appearance = any() } answers { appearance = firstArg() }

        PhotoStudio.setLegendaryLook(actor, 0)

        val toxic = gg.rsmod.game.model.LegendaryLooks.LOOKS[0]
        assertEquals(toxic.index, gg.rsmod.game.model.LegendaryLooks.lookOf(appearance.looks, false)?.index)
        assertEquals(toxic.skin, appearance.colors[5])
        PhotoStudio.setLegendaryLook(actor, -1)
        assertEquals(listOf(0, 10, 18, 26, 33, 36, 42), appearance.looks.toList())
    }

    @Test
    fun `FOTOTOOL2-1812 bot names are cleaned to 12 safe characters and every boss has a key`() {
        assertEquals("Zezima", PhotoStudio.cleanName("  Zezima  "))
        assertEquals("BadName", PhotoStudio.cleanName("Bad|<Name>"))
        assertEquals("Bad Name", PhotoStudio.cleanName("Bad <|> Name"))
        assertEquals("Abcdefghijkl", PhotoStudio.cleanName("Abcdefghijklmnop"))
        assertNull(PhotoStudio.cleanName("|||"))
        assertNull(PhotoStudio.cleanName("1234"))
        assertEquals(PhotoBosses.ALL.size, PhotoBosses.ALL.map { it.key }.distinct().size)
        assertTrue(PhotoBosses.ALL.map { it.key }.containsAll(listOf("bandos", "armadyl", "saradomin", "zamorak", "nex", "corp", "kq", "olm", "wardens")))
    }

    private fun client(): Client = mockk<Client>(relaxed = true).also { client ->
        every { client.attr } returns AttributeMap()
        every { client.timers } returns TimerMap()
        every { client.isOnline } returns true
        every { client.isAlive() } returns true
    }

    @Test
    fun `FOTOTOOL3-1912 the panel emotes are emote tab names with their own animation`() {
        val panelEmotes = listOf("YES", "NO", "BOW", "ANGRY", "THINK", "WAVE", "SHRUG", "CHEER", "BECKON", "LAUGH", "JUMP_FOR_JOY", "DANCE",
            "JIG", "SPIN", "HEADBANG", "CRY", "BLOW_KISS", "PANIC", "RASPBERRY", "CLAP", "SALUTE", "ZOMBIE_DANCE", "SCARED", "AIR_GUITAR",
            "DRAMATIC_POINT", "FAINT", "FREEZE")
        panelEmotes.forEach { assertTrue(PhotoStudio.emoteOf(it) != null, it) }
        assertEquals(gg.rsmod.plugins.content.inter.emotes.Emote.WAVE, PhotoStudio.emoteOf("wave"))
        assertNull(PhotoStudio.emoteOf("SKILLCAPE"))
        assertNull(PhotoStudio.emoteOf("nope"))
        assertNull(PhotoStudio.emoteOf(null))
    }

    @Test
    fun `FOTOTOOL4-2512 every formation keeps two empty tiles between all bots`() {
        for (shape in listOf("line", "rows", "circle", "wedge", "square")) for (count in 1..PhotoStudio.MAX_ACTORS) {
            val spots = PhotoStudio.formationOffsets(shape, count)
            assertEquals(count, spots.size, "$shape $count")
            for (i in spots.indices) for (j in 0 until i) {
                val gap = maxOf(Math.abs(spots[i].first - spots[j].first), Math.abs(spots[i].second - spots[j].second))
                assertTrue(gap >= PhotoStudio.SPACING, "$shape with $count bots: $i and $j are $gap apart")
            }
        }
    }

    @Test
    fun `FOTOTOOL4-2512 twenty-two bots fit around the director in the open with two empty tiles between them`() {
        val origin = gg.rsmod.game.model.Tile(3200, 3200, 0)
        val open = (-13..13).flatMap { x -> (-13..13).map { z -> origin.transform(x, z, 0) } }.sortedBy { it.getDistance(origin) }
        val spots = PhotoStudio.spaced(open, listOf(origin), PhotoStudio.MAX_ACTORS)
        assertEquals(PhotoStudio.MAX_ACTORS, spots.size)
        val all = spots + origin
        for (a in all) for (b in all) if (a != b) assertFalse(a.isWithinRadius(b, 2), "$a and $b")
    }

    @Test
    fun `FOTOTOOL4-2512 a photo bot casts its own spell and only a fighting familiar joins in`() {
        val director = client()
        val actor = client()
        val target = client()
        assertNull(PhotoStudio.spellFor(actor, target))
        PhotoStudio.configureActor(actor, director)
        assertNull(PhotoStudio.spellFor(actor, target))
        every { actor.world.definitions.get(VarbitDef::class.java, any()) } returns VarbitDef(0)
        PhotoStudio.setSpell(actor, "ICE_BARRAGE")
        assertEquals(gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.ICE_BARRAGE, PhotoStudio.spellFor(actor, target))
        PhotoStudio.setSpell(actor, "off")
        assertNull(PhotoStudio.spellFor(actor, target))
        assertTrue(PhotoStudio.SPELLS.none { it.name.startsWith("WEAK_") || it.name.startsWith("WARLOCK") })
        assertTrue(PhotoStudio.SPELLS.size > 40)

        assertTrue(PhotoStudio.fights(gg.rsmod.plugins.content.skills.summoning.SummoningPouchData.STEEL_TITAN.npc))
        assertFalse(PhotoStudio.fights(gg.rsmod.plugins.content.skills.summoning.SummoningPouchData.PACK_YAK.npc))
        assertFalse(PhotoStudio.fights(1))
    }
}
