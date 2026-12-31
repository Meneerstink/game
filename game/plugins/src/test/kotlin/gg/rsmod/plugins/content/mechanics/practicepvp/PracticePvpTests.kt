package gg.rsmod.plugins.content.mechanics.practicepvp

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.api.ext.sendOption
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.Preset
import gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** TESTPLAN-3012 part 109: nothing of your own goes in, nothing free comes out, and only the two of a match fight. */
class PracticePvpTests {
    private val players = mutableListOf<Player>()

    @BeforeTest
    fun quiet() {
        mockkStatic(EXT)
        mockkObject(RemoteAccess)
        every { RemoteAccess.refuse(any(), any()) } returns false
        every { RemoteAccess.moveRefusal(any(), any()) } returns null
    }

    @AfterTest
    fun restore() {
        players.forEach(PracticePvp::cleanup)
        unmockkObject(RemoteAccess)
        unmockkStatic(EXT)
    }

    @Test
    fun `anyone carrying or wearing something of his own is refused and keeps it`() {
        val carrying = player().also { it.inventory[0] = Item(Items.ABYSSAL_WHIP) }
        val wearing = player().also { it.equipment[EquipmentType.RING.id] = Item(Items.RING_OF_RECOIL) }
        PracticePvp.queueUp(carrying, Preset.MELEE)
        PracticePvp.queueUp(wearing, Preset.MELEE)
        assertFalse(PracticePvp.isHoldingTempGear(carrying) || PracticePvp.isHoldingTempGear(wearing))
        assertEquals(Items.ABYSSAL_WHIP, carrying.inventory[0]?.id)
        assertEquals(listOf(Items.RING_OF_RECOIL), worn(wearing))
    }

    @Test
    fun `each preset gives its own gear and leaving takes every piece away`() {
        for (preset in Preset.values()) {
            val player = player()
            PracticePvp.queueUp(player, preset)
            assertEquals(listOfNotNull(preset.weapon, preset.shield, preset.body, preset.legs, preset.helm).toSet(), worn(player).toSet(), preset.label)
            assertTrue(PracticePvp.isHoldingTempGear(player), "bank, shops, trade and the Grand Exchange ask this")
            repeat(2) { PracticePvp.cleanup(player) }
            assertEquals(emptyList(), worn(player), preset.label)
            assertFalse(PracticePvp.isHoldingTempGear(player))
        }
    }

    @Test
    fun `two waiting players become one match, only they may fight, and one leaving ends it for both`() {
        val (a, b, c) = List(3) { player() }
        PracticePvp.queueUp(a, Preset.MELEE)
        assertFalse(PracticePvp.inMatch(a), "alone in the queue")
        PracticePvp.queueUp(b, Preset.RANGE)
        PracticePvp.queueUp(c, Preset.MAGE)
        assertTrue(PracticePvp.areMatched(a, b) && PracticePvp.areMatched(b, a))
        assertFalse(PracticePvp.areMatched(a, c) || PracticePvp.areMatched(c, b) || PracticePvp.inMatch(c))

        PracticePvp.cleanup(b)
        assertFalse(PracticePvp.inMatch(a) || PracticePvp.inMatch(b))
        assertFalse(PracticePvp.areMatched(a, b))
        assertEquals(emptyList(), worn(a) + worn(b))
        assertTrue(PracticePvp.isHoldingTempGear(c), "the third player still waits")
    }

    @Test
    fun `free gear that was saved during a match is gone at the next login`() {
        val before = player()
        PracticePvp.queueUp(before, Preset.MELEE)
        val key = before.attr
        val after = player()
        // The save keeps the worn gear and the attributes with a persistence key (the granted slots), not the match itself.
        for (slot in 0 until before.equipment.capacity) after.equipment[slot] = before.equipment[slot]
        val granted = Class.forName(PracticePvp::class.java.name).getDeclaredField("GRANTED_SLOTS_ATTR").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val slots = granted.get(PracticePvp) as gg.rsmod.game.model.attr.AttributeKey<String>
        assertTrue(slots.persistenceKey != null)
        after.attr[slots] = key[slots]!!
        PracticePvp.cleanup(after) // on_login
        assertEquals(emptyList(), worn(after))
    }

    private fun worn(player: Player) = (0 until player.equipment.capacity).mapNotNull { player.equipment[it]?.id }

    private fun player(): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.isOnline } returns true
        every { p.tile } returns Tile(3158, 3497)
        every { p.attr } returns AttributeMap()
        every { p.inventory } returns ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        every { p.equipment } returns ItemContainer(SummoningTestCache.definitions, EQUIPMENT_KEY)
        every { p.refreshBonuses() } just Runs
        every { p.sendOption(any(), any(), any()) } just Runs
        players += p
        return p
    }

    private companion object {
        const val EXT = "gg.rsmod.plugins.api.ext.PlayerExtKt"
    }
}
