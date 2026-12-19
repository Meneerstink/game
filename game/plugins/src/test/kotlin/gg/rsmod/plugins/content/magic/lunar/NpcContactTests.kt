package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.content.magic.N72Fixture
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import io.mockk.every
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

/** N72 Astral Contact / NPC Contact: the Void donor's interface 429 layout on our npcs. */
class NpcContactTests {
    @Test
    fun `two spell clicks before opening pay for one NPC Contact`() {
        N72Fixture(Spellbook.LUNAR).use { f ->
            val spell = SpellbookData.NPC_CONTACT
            every { f.f.definitions.getAll(NpcDef::class.java) } returns emptyMap<Int, NpcDef>()
            f.f.load("magic.lunar.Lunar_spells_plugin")
            f.runes(spell, 2)

            repeat(2) { assertTrue(f.f.repo.executeButton(f.player, spell.interfaceId, spell.component)) }
            assertFalse(f.player.isInterfaceVisible(NpcContact.INTERFACE))
            spell.runes.forEach { assertEquals(it.amount, f.inventory.getItemCount(it.id)) }
            verify(exactly = 1) { f.player.addXp(Skills.MAGIC, NpcContact.XP) }
            f.tick(3)
            assertTrue(f.player.isInterfaceVisible(NpcContact.INTERFACE))

            f.player.closeInterface(NpcContact.INTERFACE)
            // LUNAR-SPAM-1812: the shared Lunar cast delay (NPC Contact 6000 ms = 10 ticks) has to run out first.
            f.tick(LunarCastDelay.ticks(spell.spellName))
            assertTrue(f.f.repo.executeButton(f.player, spell.interfaceId, spell.component))
            f.tick(3)
            assertTrue(f.player.isInterfaceVisible(NpcContact.INTERFACE))
            spell.runes.forEach { assertEquals(0, f.inventory.getItemCount(it.id)) }
        }
    }

    @Test
    fun `Watson's OSRS head gets the closer camera like Krystilia (INTERFACES-OSRS-GROOTTE 61)`() {
        N72Fixture(Spellbook.LUNAR).use { f ->
            every { f.f.definitions.getAll(NpcDef::class.java) } returns emptyMap<Int, NpcDef>()
            NpcContact.open(f.player)
            verify {
                f.player.write(
                    gg.rsmod.game.message.impl.IfSetAngleMessage(
                        hash = (NpcContact.INTERFACE shl 16) or 31, zoom = NpcContact.WATSON_ZOOM, xan = 20, yan = 1999,
                    ),
                )
            }
        }
    }

    @Test
    fun `missing level or runes refuse the spell before payment and opening`() {
        for (lowLevel in listOf(true, false)) N72Fixture(Spellbook.LUNAR).use { f ->
            val spell = SpellbookData.NPC_CONTACT
            f.f.load("magic.lunar.Lunar_spells_plugin")
            if (lowLevel) {
                f.runes(spell)
                f.skills.setCurrentLevel(Skills.MAGIC, spell.level - 1)
            }
            val before = f.inventory.toMap()
            assertTrue(f.f.repo.executeButton(f.player, spell.interfaceId, spell.component))
            f.tick(3)
            assertFalse(f.player.isInterfaceVisible(NpcContact.INTERFACE))
            assertEquals(before, f.inventory.toMap())
            verify(exactly = 0) { f.player.addXp(Skills.MAGIC, NpcContact.XP) }
        }
    }

    @Test
    fun `every contact has its own head and name component, none hidden, none the random or close button`() {
        val components = NpcContact.CONTACTS.flatMap { listOf(it.head, it.label) }
        assertEquals(components.size, components.toSet().size)
        assertTrue(components.none { it in NpcContact.HIDDEN || it == NpcContact.RANDOM_HEAD || it == NpcContact.RANDOM_LABEL || it == NpcContact.CLOSE })
        NpcContact.CONTACTS.forEach { c ->
            assertEquals(c, NpcContact.byComponent(c.head))
            assertEquals(c, NpcContact.byComponent(c.label))
        }
        assertNull(NpcContact.byComponent(NpcContact.CLOSE))
    }

    @Test
    fun `the slayer master contacts answer as our slayer masters and the dark mage as the abyss dark mage`() {
        val masters = SlayerMaster.values().map { it.id }.toSet() + 7779
        NpcContact.CONTACTS.filter { it.name != "Dark mage" && it.name != "Watson" }.forEach { c -> assertTrue(c.npcIds.any { it in masters }, c.name) }
        assertEquals(listOf(Npcs.DARK_MAGE_2262), NpcContact.CONTACTS.single { it.name == "Dark mage" }.npcIds)
        // Void: 63 xp (spells.tables 630 / 10), anim 4413, gfx 728 height 130, sound 3618.
        assertEquals(63.0, NpcContact.XP)
        assertEquals(listOf(4413, 728, 130, 3618), listOf(NpcContact.ANIMATION, NpcContact.GRAPHIC, NpcContact.GRAPHIC_HEIGHT, NpcContact.SOUND))
    }

    @Test
    fun `NPC-CONTACT-POPPETJES-1812 the shown contacts stand in two even rows with each head centred above its name`() {
        val rows = NpcContact.rows(krystilia = true)
        assertEquals(listOf(5, 5), rows.map { it.size })
        val moves = NpcContact.layout(rows).associateBy { it.component }
        rows.forEachIndexed { r, row ->
            val centres =
                row.map { s ->
                    val head = moves.getValue(s.box)
                    val label = moves.getValue(s.label)
                    val headCentre2 = 2 * head.x + s.width
                    val labelCentre2 = if (s.layer >= 0) 2 * (head.x + label.x) + s.labelWidth else 2 * label.x + s.labelWidth
                    assertTrue(kotlin.math.abs(headCentre2 - labelCentre2) <= 2, "name of ${s.head} centred under its head")
                    if (s.layer < 0) assertTrue(kotlin.math.abs((if (r == 0) 341 else 568) - (2 * label.y + s.labelHeight)) <= 1, "name line of row $r") // odd height: half a pixel
                    headCentre2
                }
            // centres a fifth of the 488 px panel apart (+-1 px rounding), the row centred on the panel
            centres.zipWithNext().forEach { (a, b) -> assertTrue(kotlin.math.abs(b - a - 2 * 488 / 5) <= 2, "spacing $centres") }
            assertTrue(kotlin.math.abs(centres.first() + centres.last() - 2 * 512) <= 4, "row $r centred: $centres")
        }
        // Watson's head and name share one column now (was Cyrisus' head place over Larry's name box)
        val watsonHead = moves.getValue(31)
        val watsonName = moves.getValue(49)
        assertTrue(kotlin.math.abs((2 * watsonHead.x + 62) - (2 * watsonName.x + 67)) <= 2)
    }

    @Test
    fun `without Krystilia the lower row of four is centred`() {
        val rows = NpcContact.rows(krystilia = false)
        assertEquals(4, rows[1].size)
        val moves = NpcContact.layout(rows).associateBy { it.component }
        val first = rows[1].first().let { 2 * moves.getValue(it.box).x + it.width }
        val last = rows[1].last().let { 2 * moves.getValue(it.box).x + it.width }
        assertTrue(kotlin.math.abs(first + last - 2 * 512) <= 4)
    }

    @Test
    fun `opening the window moves Watson into his own column`() {
        N72Fixture(Spellbook.LUNAR).use { f ->
            every { f.f.definitions.getAll(NpcDef::class.java) } returns emptyMap<Int, NpcDef>()
            NpcContact.open(f.player)
            val expected = NpcContact.layout(NpcContact.rows(gg.rsmod.plugins.content.skills.slayer.Krystilia.npcId(f.player.world) != null)).first { it.component == 31 }
            verify { f.player.write(gg.rsmod.game.message.impl.IfSetPositionMessage((NpcContact.INTERFACE shl 16) or 31, expected.x, expected.y)) }
        }
    }
}
