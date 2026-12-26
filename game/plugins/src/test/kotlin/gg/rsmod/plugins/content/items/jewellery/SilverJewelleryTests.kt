package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.jewellery.SilverJewellery.Jewel
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AUDIT-2612: the opal, jade and topaz jewellery (OSRS Wiki pages of the items). */
class SilverJewelleryTests {
    private var roll = 0.0
    private var cycle = 1

    @Test
    fun `the last charge takes the item and the next one is full`() {
        val player = player(Jewel.DODGY_NECKLACE)
        repeat(9) { assertTrue(SilverJewellery.dodges(player)) }
        assertEquals("Your dodgy necklace has 1 charge left.", SilverJewellery.checkMessage(player, Jewel.DODGY_NECKLACE))
        assertNotNull(player.equipment[EquipmentType.AMULET.id])
        assertTrue(SilverJewellery.dodges(player))
        assertNull(player.equipment[EquipmentType.AMULET.id])
        assertEquals(10, SilverJewellery.chargesLeft(player, Jewel.DODGY_NECKLACE))
        assertFalse(SilverJewellery.dodges(player), "nothing worn")
    }

    @Test
    fun `it only works one time in four`() {
        val player = player(Jewel.DODGY_NECKLACE)
        roll = 0.25
        assertFalse(SilverJewellery.dodges(player))
        assertEquals(10, SilverJewellery.chargesLeft(player, Jewel.DODGY_NECKLACE))
        roll = 0.2499
        assertTrue(SilverJewellery.dodges(player))
    }

    @Test
    fun `the slayer bracelets count a kill twice or not at all`() {
        assertEquals(1, SilverJewellery.slayerKillCount(player(null)))
        assertEquals(2, SilverJewellery.slayerKillCount(player(Jewel.EXPEDITIOUS_BRACELET)))
        assertEquals(0, SilverJewellery.slayerKillCount(player(Jewel.BRACELET_OF_SLAUGHTER)))
        roll = 0.9
        assertEquals(1, SilverJewellery.slayerKillCount(player(Jewel.BRACELET_OF_SLAUGHTER)))
    }

    @Test
    fun `chemistry gives a fourth dose, never for a potion without one`() {
        val player = player(Jewel.AMULET_OF_CHEMISTRY)
        val four = { id: Int -> if (id == 100) 200 else null }
        roll = 0.049
        assertEquals(200, SilverJewellery.brewed(player, 100, four))
        assertEquals(101, SilverJewellery.brewed(player, 101, four))
        assertEquals(4, SilverJewellery.chargesLeft(player, Jewel.AMULET_OF_CHEMISTRY), "one charge for one potion")
        roll = 0.05
        assertEquals(100, SilverJewellery.brewed(player, 100, four))
    }

    @Test
    fun `Efaritay's aid helps against vampyres only and uses one charge an attack`() {
        val player = player(Jewel.EFARITAYS_AID)
        val vampyre = npc("Vampyre Juvinate")
        assertEquals(1.10, SilverJewellery.damageFactor(player, vampyre))
        assertEquals(1.0, SilverJewellery.accuracyFactor(player, vampyre), "the accuracy is for silver weapons only")
        player.equipment[EquipmentType.WEAPON.id] = Item(Items.SILVER_SICKLE_B)
        assertEquals(1.15, SilverJewellery.accuracyFactor(player, vampyre))
        for (name in listOf("Goblin", "Vampire bat", "Revenant vampyre")) assertEquals(1.0, SilverJewellery.damageFactor(player, npc(name)), name)
        assertEquals(1.0, SilverJewellery.damageFactor(player(null), vampyre))
        repeat(2) { SilverJewellery.onHitLanded(player, vampyre) }
        assertEquals(199, SilverJewellery.chargesLeft(player, Jewel.EFARITAYS_AID))
        cycle++
        SilverJewellery.onHitLanded(player, vampyre)
        assertEquals(198, SilverJewellery.chargesLeft(player, Jewel.EFARITAYS_AID))
    }

    @Test
    fun `the necklace of faith gives a quarter of the Prayer level below a fifth of the Hitpoints`() {
        val player = player(null)
        player.equipment[EquipmentType.AMULET.id] = Item(Items.NECKLACE_OF_FAITH)
        every { player.getMaximumLifepoints() } returns 100
        every { player.skills.getMaxLevel(Skills.PRAYER) } returns 99
        for (hp in listOf(20, 0)) {
            every { player.getCurrentLifepoints() } returns hp
            SilverJewellery.onHitTaken(player)
            assertNotNull(player.equipment[EquipmentType.AMULET.id], "$hp hitpoints")
        }
        every { player.getCurrentLifepoints() } returns 19
        SilverJewellery.onHitTaken(player)
        verify(exactly = 1) { player.alterPrayerPoints(24, 0) }
        assertNull(player.equipment[EquipmentType.AMULET.id])
    }

    @Test
    fun `teleport jewellery goes from five uses to nothing`() {
        assertEquals(Items.RING_OF_RETURNING_4, SilverJewellery.next(SilverJewellery.RETURNING, Items.RING_OF_RETURNING_5))
        assertEquals(-1, SilverJewellery.next(SilverJewellery.RETURNING, Items.RING_OF_RETURNING_1))
        fun text(item: Int) = SilverJewellery.usesMessage("ring of returning", SilverJewellery.RETURNING, item)
        assertEquals("Your ring of returning has four uses left.", text(Items.RING_OF_RETURNING_5))
        assertEquals("Your ring of returning has three uses left.", text(Items.RING_OF_RETURNING_4))
        assertEquals("Your ring of returning has one use left.", text(Items.RING_OF_RETURNING_2))
        assertEquals("Your ring of returning crumbles away.", text(Items.RING_OF_RETURNING_1))
    }

    private fun npc(name: String): Npc = mockk<Npc>(relaxed = true).also { every { it.def.name } returns name }

    private fun player(worn: Jewel?): Player {
        val world = mockk<World>(relaxed = true)
        every { world.randomDouble() } answers { roll }
        every { world.currentCycle } answers { cycle }
        val player = mockk<Player>(relaxed = true)
        val equipment = ItemContainer(DefinitionSet(), EQUIPMENT_KEY)
        if (worn != null) equipment[worn.slot.id] = Item(worn.item)
        every { player.world } returns world
        every { player.equipment } returns equipment
        every { player.attr } returns AttributeMap()
        return player
    }
}
