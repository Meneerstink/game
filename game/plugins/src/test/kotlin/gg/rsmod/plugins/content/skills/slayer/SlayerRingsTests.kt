package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.attr.CRAFT_ROS
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.crafting.jewellery.JewelleryAction
import gg.rsmod.plugins.content.skills.crafting.jewellery.JewelleryData
import io.mockk.every
import kotlin.test.*

class SlayerRingsTests {
    private fun craftingFixture() = N11Fixture().also { f ->
        every { f.skills.getCurrentLevel(Skills.CRAFTING) } returns 75
        f.inventory.add(Items.GOLD_BAR, 1)
        f.inventory.add(Items.ENCHANTED_GEM, 1)
        f.inventory.add(Items.RING_MOULD, 1)
    }

    @Test fun `a forged crafting action without Ring Bling keeps all materials`() {
        craftingFixture().use { f ->
            f.player.queue { JewelleryAction.craftJewellery(this, f.player, JewelleryData.SLAYER_RING.products.single(), 1) }
            repeat(8) { f.queues.cycle() }
            assertEquals(1, f.inventory.getItemCount(Items.GOLD_BAR))
            assertEquals(1, f.inventory.getItemCount(Items.ENCHANTED_GEM))
            assertEquals(0, f.inventory.getItemCount(Items.RING_OF_SLAYING_8))
        }
    }

    @Test fun `removing the gem during crafting does not lose the gold bar and an unlocked craft produces one ring`() {
        craftingFixture().use { f ->
            f.attrs[CRAFT_ROS] = true
            f.player.queue { JewelleryAction.craftJewellery(this, f.player, JewelleryData.SLAYER_RING.products.single(), 1) }
            f.queues.cycle()
            f.inventory.remove(Items.ENCHANTED_GEM, 1)
            repeat(8) { f.queues.cycle() }
            assertEquals(1, f.inventory.getItemCount(Items.GOLD_BAR))
            assertEquals(0, f.inventory.getItemCount(Items.RING_OF_SLAYING_8))
            f.inventory.add(Items.ENCHANTED_GEM, 1)
            f.player.queue { JewelleryAction.craftJewellery(this, f.player, JewelleryData.SLAYER_RING.products.single(), 1) }
            repeat(8) { f.queues.cycle() }
            assertEquals(0, f.inventory.getItemCount(Items.GOLD_BAR))
            assertEquals(0, f.inventory.getItemCount(Items.ENCHANTED_GEM))
            assertEquals(1, f.inventory.getItemCount(Items.RING_OF_SLAYING_8))
        }
    }

    @Test fun `eight charges become seven and the final inventory ring becomes exactly one gem`() {
        N11Fixture().use { f ->
            val ring = Item(Items.RING_OF_SLAYING_8)
            f.inventory[0] = ring
            assertTrue(SlayerRings.consume(f.player, false, 0, ring))
            assertEquals(Items.RING_OF_SLAYING_7, f.inventory[0]?.id)
            assertFalse(SlayerRings.consume(f.player, false, 0, ring))
            val last = Item(Items.RING_OF_SLAYING_1)
            f.inventory[0] = last
            assertTrue(SlayerRings.consume(f.player, false, 0, last))
            assertEquals(Items.ENCHANTED_GEM, f.inventory[0]?.id)
            assertEquals(0, SlayerRings.charges(Items.ENCHANTED_GEM))
            assertNull(SlayerRings.replacement(Items.ENCHANTED_GEM))
        }
    }

    @Test fun `a delayed callback cannot consume a replacement item or another identical ring`() {
        N11Fixture().use { f ->
            val old = Item(Items.RING_OF_SLAYING_8)
            f.inventory[0] = old
            f.inventory[0] = Item(Items.ABYSSAL_WHIP)
            assertFalse(SlayerRings.consume(f.player, false, 0, old))
            assertEquals(Items.ABYSSAL_WHIP, f.inventory[0]?.id)
            f.inventory[0] = Item(Items.RING_OF_SLAYING_8)
            assertFalse(SlayerRings.consume(f.player, false, 0, old))
            assertEquals(Items.RING_OF_SLAYING_8, f.inventory[0]?.id)
        }
    }

    @Test fun `the last worn charge frees the ring slot and puts the gem in the inventory`() {
        N11Fixture().use { f ->
            val ring = Item(Items.RING_OF_SLAYING_1)
            f.equipment[EquipmentType.RING.id] = ring
            assertTrue(SlayerRings.consume(f.player, true, EquipmentType.RING.id, ring))
            assertNull(f.equipment[EquipmentType.RING.id])
            assertEquals(1, f.inventory.getItemCount(Items.ENCHANTED_GEM))
            assertFalse(SlayerRings.consume(f.player, true, EquipmentType.RING.id, ring))
        }
    }

    @Test fun `a full pack does not delete the worn ring or its last charge`() {
        N11Fixture().use { f ->
            repeat(28) { f.inventory.add(100000 + it, 1) }
            val ring = Item(Items.RING_OF_SLAYING_1)
            f.equipment[EquipmentType.RING.id] = ring
            assertFalse(SlayerRings.consume(f.player, true, EquipmentType.RING.id, ring))
            assertSame(ring, f.equipment[EquipmentType.RING.id])
            assertEquals(0, f.inventory.getItemCount(Items.ENCHANTED_GEM))
        }
    }
}
