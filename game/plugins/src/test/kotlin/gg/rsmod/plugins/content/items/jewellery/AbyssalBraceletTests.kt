package gg.rsmod.plugins.content.items.jewellery

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.magic.jewelleryenchanting.EnchantmentData
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ABYSSAL-BRACELET-3112: a worn bracelet stops the skull of the Abyss, five times (OSRS Wiki "Abyssal bracelet"). */
class AbyssalBraceletTests {
    private val gloves = EquipmentType.GLOVES.id

    @Test
    fun `five visits without a skull, then the bracelet is gone and the Abyss skulls again`() {
        val player = player()
        player.equipment[gloves] = Item(Items.ABYSSAL_BRACELET_5)
        for (left in listOf(Items.ABYSSAL_BRACELET_4, Items.ABYSSAL_BRACELET_3, Items.ABYSSAL_BRACELET_2, Items.ABYSSAL_BRACELET_1, null)) {
            PvpSkull.onAbyssEntered(player)
            assertFalse(PvpSkull.isSkulled(player), "left $left")
            assertEquals(left, player.equipment[gloves]?.id)
        }
        PvpSkull.onAbyssEntered(player)
        assertTrue(PvpSkull.isSkulled(player))
    }

    @Test
    fun `without the bracelet, or with it in the inventory, the Abyss skulls`() {
        val bare = player()
        PvpSkull.onAbyssEntered(bare)
        assertTrue(PvpSkull.isSkulled(bare))

        val carried = player()
        carried.inventory[0] = Item(Items.ABYSSAL_BRACELET_5)
        PvpSkull.onAbyssEntered(carried)
        assertTrue(PvpSkull.isSkulled(carried))
        assertEquals(Items.ABYSSAL_BRACELET_5, carried.inventory[0]?.id)
    }

    @Test
    fun `a skull that is there stays, does not start over and costs no charge`() {
        val player = player()
        PvpSkull.onAbyssEntered(player)
        player.timers[SKULL_ICON_DURATION_TIMER] = 40
        player.equipment[gloves] = Item(Items.ABYSSAL_BRACELET_1)
        PvpSkull.onAbyssEntered(player)
        assertTrue(PvpSkull.isSkulled(player))
        assertEquals(40, player.timers[SKULL_ICON_DURATION_TIMER])
        assertEquals(Items.ABYSSAL_BRACELET_1, player.equipment[gloves]?.id)
    }

    @Test
    fun `the lines count down and the last one crumbles`() {
        assertEquals("Your abyssal bracelet has five charges left.", AbyssalBracelet.chargeMessage(AbyssalBracelet.charges(Items.ABYSSAL_BRACELET_5)))
        assertEquals("Your abyssal bracelet has one charge left.", AbyssalBracelet.chargeMessage(1))
        assertEquals("Your abyssal bracelet crumbles to dust.", AbyssalBracelet.chargeMessage(0))
    }

    @Test
    fun `Lvl-4 Enchant makes it out of a diamond bracelet and the Forinthry brace stays out of the game`() {
        val row = EnchantmentData.values().single { it.raw == Items.DIAMOND_BRACELET }
        assertEquals(Items.ABYSSAL_BRACELET_5 to SpellbookData.LVL_4_ENCHANT, row.product to row.spell)
        assertTrue(AbyssalBracelet.ITEMS.none { it in RemovedItems.UNOBTAINABLE_IDS || it in RemovedItems.IDS })
        assertNull(EnchantmentData.values().firstOrNull { it.product == Items.FORINTHRY_BRACE_5 })
    }

    private fun player(): Player {
        val home = Tile(3140, 3640, 0)
        val world = mockk<World>(relaxed = true)
        every { world.gameContext.home } returns home
        every { world.definitions } returns DEFINITIONS // the risk colour of the skull reads what the player carries
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns home
        every { player.entityType } returns EntityType.PLAYER
        every { player.isOnline } returns true
        every { player.lock } returns LockState.NONE
        every { player.combatLevel } returns 100
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        return player
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
