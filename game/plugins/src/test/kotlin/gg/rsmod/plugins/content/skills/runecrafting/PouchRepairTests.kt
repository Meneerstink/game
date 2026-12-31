package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.SpellbookData
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lunar "Repair Rune Pouch" (RuneScape Wiki, Livid Farm 2011): repairs one pouch and makes it last 400% as long. */
class PouchRepairTests {
    private val definitions = mockk<DefinitionSet>()
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val varps = VarpSet((760..773).toSet())
    private val player = mockk<Player>(relaxed = true)

    init {
        every { definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        every { player.inventory } returns inventory
        every { player.varps } returns varps
        every { player.attr } returns AttributeMap()
    }

    @Test
    fun `the spell costs what the 667 spellbook says`() {
        val spell = SpellbookData.REPAIR_RUNE_POUCH
        assertEquals(430 to 68, spell.interfaceId to spell.component)
        assertEquals(75, spell.level)
        assertEquals(
            mapOf(Items.ASTRAL_RUNE to 2, Items.COSMIC_RUNE to 1, Items.LAW_RUNE to 1),
            spell.runes.associate { it.id to it.amount },
        )
    }

    @Test
    fun `a crumbled pouch becomes whole in its own slot and lasts four times as long`() {
        inventory[5] = Item(Items.GIANT_POUCH_5515)
        player.setPouchDegradation(Pouch.GIANT_POUCH, 22)
        val pouch = PouchRepair.of(Items.GIANT_POUCH_5515)!!
        assertTrue(PouchRepair.isWorn(player, pouch))

        PouchRepair.strengthen(player, pouch, 5)
        assertEquals(Items.GIANT_POUCH, inventory[5]?.id)
        assertEquals(1, inventory.occupiedSlotCount)
        assertEquals(0, player.getPouchDegradation(Pouch.GIANT_POUCH))

        // 10 fills are normal, so 30 pass before the first one counts as wear again.
        repeat(30) { assertTrue(PouchRepair.useStrength(player, Pouch.GIANT_POUCH), "fill $it") }
        assertFalse(PouchRepair.useStrength(player, Pouch.GIANT_POUCH))
        assertNull(player.attr[PouchRepair.strengthKey(Pouch.GIANT_POUCH)])
    }

    @Test
    fun `a whole pouch is refused, a part used one is not`() {
        val large = PouchRepair.of(Items.LARGE_POUCH)!!
        assertFalse(PouchRepair.isWorn(player, large))
        player.setPouchDegradation(Pouch.LARGE_POUCH, 1)
        assertTrue(PouchRepair.isWorn(player, large))

        inventory[0] = Item(Items.LARGE_POUCH)
        PouchRepair.strengthen(player, large, 0)
        assertFalse(PouchRepair.isWorn(player, large))
        PouchRepair.useStrength(player, Pouch.LARGE_POUCH)
        assertTrue(PouchRepair.isWorn(player, large))
    }

    @Test
    fun `the small pouch never wears and other items are no pouch`() {
        assertNull(PouchRepair.of(Items.SMALL_POUCH))
        assertNull(PouchRepair.of(Items.LAW_RUNE))
        assertEquals(0, Pouch.SMALL_POUCH.uses)
    }
}
