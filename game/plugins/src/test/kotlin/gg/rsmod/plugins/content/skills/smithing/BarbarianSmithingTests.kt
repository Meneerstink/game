package gg.rsmod.plugins.content.skills.smithing

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.key.ContainerKey
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AUDIT-2612: Otto's spears and hastae and the gold helmet (three diary tasks nobody could do), next to the OSRS Wiki tables. */
class BarbarianSmithingTests {
    private var level = 99
    private val attrs = AttributeMap()
    private val definitions = mockk<DefinitionSet>().also { d -> every { d.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) } }
    private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
    private val inv = ItemContainer(definitions, INVENTORY_KEY)
    private val skillSet = mockk<SkillSet>(relaxed = true).also { every { it.getCurrentLevel(any()) } answers { level } }
    private val player =
        mockk<Player>(relaxed = true).also { p ->
            every { p.world } returns world
            every { p.attr } returns attrs
            every { p.inventory } returns inv
            every { p.skills } returns skillSet
            every { p.containers } returns linkedMapOf<ContainerKey, ItemContainer>(INVENTORY_KEY to inv)
        }
    private val rune = BarbarianSmithing.METALS.single { it.spear == Items.RUNE_SPEAR }

    @Test
    fun `levels and experience are the wiki's`() {
        assertEquals(listOf(5 to 25.0, 20 to 50.0, 35 to 75.0, 55 to 100.0, 75 to 125.0, 90 to 150.0), BarbarianSmithing.METALS.map { it.level to it.xp })
        assertEquals(12, BarbarianSmithing.METALS.flatMap { listOf(it.spear, it.hasta) }.distinct().size)
    }

    @Test
    fun `Otto first - then spears, then hastae`() {
        listOf(Items.HAMMER, Items.RUNE_BAR, Items.RUNE_BAR, Items.MAGIC_LOGS, Items.MAGIC_LOGS).forEach { inv.add(it, 1) }
        assertFalse(BarbarianSmithing.open(player, Items.RUNE_BAR), "not taught: normal smithing")
        attrs[BarbarianSmithing.STAGE] = BarbarianSmithing.SPEARS_TAUGHT
        assertFalse(BarbarianSmithing.forge(player, rune, Items.RUNE_HASTA))
        assertEquals(2, inv.getItemCount(Items.RUNE_BAR), "nothing may be taken for a refused hasta")
        assertTrue(BarbarianSmithing.forge(player, rune, Items.RUNE_SPEAR))
        assertEquals(BarbarianSmithing.SPEAR_MADE, BarbarianSmithing.stage(player))
        attrs[BarbarianSmithing.STAGE] = BarbarianSmithing.HASTAE_TAUGHT
        assertTrue(BarbarianSmithing.forge(player, rune, Items.RUNE_HASTA))
        assertEquals(BarbarianSmithing.HASTA_MADE, BarbarianSmithing.stage(player))
        assertEquals(listOf(1, 1, 0, 0), listOf(Items.RUNE_SPEAR, Items.RUNE_HASTA, Items.RUNE_BAR, Items.MAGIC_LOGS).map { inv.getItemCount(it) })
        assertFalse(BarbarianSmithing.forge(player, rune, Items.RUNE_SPEAR), "no bars left")
    }

    @Test
    fun `bars without the right logs stay with normal smithing and the best workable metal goes first`() {
        attrs[BarbarianSmithing.STAGE] = BarbarianSmithing.HASTA_MADE
        inv.add(Items.RUNE_BAR, 1)
        inv.add(Items.LOGS, 1)
        assertNull(BarbarianSmithing.carried(player))
        inv.add(Items.BRONZE_BAR, 1)
        inv.add(Items.MAGIC_LOGS, 1)
        assertEquals(Items.RUNE_SPEAR, BarbarianSmithing.carried(player)?.spear)
        level = 50
        assertEquals(Items.BRONZE_SPEAR, BarbarianSmithing.carried(player)?.spear)
    }

    @Test
    fun `a gold helmet takes three bars, level 50 and is made once`() {
        inv.add(Items.HAMMER, 1)
        repeat(6) { inv.add(Items.GOLD_BAR, 1) }
        level = 49
        assertFalse(GoldHelmet.make(player))
        level = 50
        assertTrue(GoldHelmet.make(player))
        assertFalse(GoldHelmet.make(player))
        assertEquals(1 to 3, inv.getItemCount(Items.GOLD_HELMET) to inv.getItemCount(Items.GOLD_BAR))
    }
}
