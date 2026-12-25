package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlin.test.*

/** HERC-PYRAMID-PLUNDER: Zenyte GuardianMummyDialogue charge()/uncharge() + OSRS Wiki 6 gold / 12 stone / 24 pottery-ivory. */
class PlunderSceptreTests {
    @AfterTest fun cleanup() = unmockkAll()

    private fun player(desert: Int = 0): Player {
        val defs = mockk<DefinitionSet>()
        // Noted artefacts (odd ids 9027..9043) stack, like the cache.
        every { defs.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).also { d -> if (d.id % 2 == 1) d.stacks = true } }
        val p = mockk<Player>(relaxed = true)
        val inv = ItemContainer(defs, 28, ContainerStackType.NORMAL)
        val eq = ItemContainer(defs, 14, ContainerStackType.NORMAL)
        every { p.inventory } returns inv
        every { p.equipment } returns eq
        val attr = AttributeMap()
        every { p.attr } returns attr
        if (desert > 0) Diaries.setClaimed(p, Diaries.Diary.DESERT, desert)
        return p
    }

    @Test fun `needed amounts are the OSRS 6 gold 12 stone 24 pottery and ivory`() {
        assertEquals(6, PlunderSceptre.Kind.GOLD.needed)
        assertEquals(12, PlunderSceptre.Kind.STONE.needed)
        assertEquals(24, PlunderSceptre.Kind.POTTERY_IVORY.needed)
        assertTrue(Items.IVORY_COMB in PlunderSceptre.Kind.POTTERY_IVORY.artefacts)
        assertEquals(Items.GOLD_SEAL_NOTED, Items.GOLD_SEAL + 1)
        assertEquals(Items.IVORY_COMB_NOTED, Items.IVORY_COMB + 1)
    }

    @Test fun `six gold artefacts incl noted ones charge the empty sceptre and nothing more is taken`() {
        val p = player()
        p.inventory.add(PlunderSceptre.EMPTY)
        p.inventory.add(Items.GOLD_SEAL, 2)
        p.inventory.add(Items.GOLDEN_SCARAB_NOTED, 3)
        p.inventory.add(Items.GOLDEN_STATUETTE_NOTED, 4)
        assertEquals(PlunderSceptre.Result.Charged, PlunderSceptre.charge(p, PlunderSceptre.Kind.GOLD))
        assertTrue(p.inventory.contains(Items.PHARAOHS_SCEPTRE_3))
        assertFalse(p.inventory.contains(PlunderSceptre.EMPTY))
        assertEquals(0, p.inventory.getItemCount(Items.GOLD_SEAL))
        assertEquals(0, p.inventory.getItemCount(Items.GOLDEN_SCARAB_NOTED))
        assertEquals(3, p.inventory.getItemCount(Items.GOLDEN_STATUETTE_NOTED))
    }

    @Test fun `too few artefacts takes nothing and a full sceptre is not recharged`() {
        val p = player()
        p.inventory.add(PlunderSceptre.EMPTY)
        p.inventory.add(Items.STONE_SEAL_NOTED, 11)
        assertEquals(PlunderSceptre.Result.TooFew(12), PlunderSceptre.charge(p, PlunderSceptre.Kind.STONE))
        assertEquals(11, p.inventory.getItemCount(Items.STONE_SEAL_NOTED))
        assertTrue(p.inventory.contains(PlunderSceptre.EMPTY))

        val q = player()
        q.inventory.add(Items.PHARAOHS_SCEPTRE_3)
        q.inventory.add(Items.GOLD_SEAL_NOTED, 50)
        assertEquals(PlunderSceptre.Result.NoSceptre, PlunderSceptre.charge(q, PlunderSceptre.Kind.GOLD))
        assertEquals(50, q.inventory.getItemCount(Items.GOLD_SEAL_NOTED))
    }

    @Test fun `a worn empty sceptre is charged in place and a charged one is emptied`() {
        val p = player()
        p.equipment[3] = Item(PlunderSceptre.EMPTY)
        p.inventory.add(Items.POTTERY_SCARAB_NOTED, 10)
        p.inventory.add(Items.IVORY_COMB_NOTED, 20)
        assertEquals(PlunderSceptre.Result.Charged, PlunderSceptre.charge(p, PlunderSceptre.Kind.POTTERY_IVORY))
        assertEquals(Items.PHARAOHS_SCEPTRE_3, p.equipment[3]?.id)
        assertEquals(6, p.inventory.getItemCount(Items.IVORY_COMB_NOTED))

        assertTrue(PlunderSceptre.hasCharged(p))
        assertTrue(PlunderSceptre.uncharge(p))
        assertEquals(PlunderSceptre.EMPTY, p.equipment[3]?.id)
        assertFalse(PlunderSceptre.uncharge(p))
    }

    @Test fun `the Desert diary raises a full sceptre to 10 25 50 and 100 charges`() {
        for ((tier, max) in listOf(3, 10, 25, 50, 100).withIndex()) {
            val p = player(tier)
            p.inventory.add(PlunderSceptre.EMPTY)
            p.inventory.add(Items.GOLD_SEAL_NOTED, 12)
            assertEquals(max, PlunderSceptre.maxCharges(p))
            assertEquals(PlunderSceptre.Result.Charged, PlunderSceptre.charge(p, PlunderSceptre.Kind.GOLD))
            assertEquals(max, PlunderSceptre.carriedCharges(p))
            assertEquals(6, p.inventory.getItemCount(Items.GOLD_SEAL_NOTED))
            assertEquals(PlunderSceptre.Result.NoSceptre, PlunderSceptre.charge(p, PlunderSceptre.Kind.GOLD), "full at tier $tier")
            assertEquals(6, p.inventory.getItemCount(Items.GOLD_SEAL_NOTED))
        }
    }

    @Test fun `a partly used sceptre is filled again and the emptiest one goes first`() {
        val p = player(2)
        p.inventory[0] = PlunderSceptre.of(7)
        p.inventory[1] = Item(Items.PHARAOHS_SCEPTRE_1)
        p.inventory.add(Items.GOLD_SEAL_NOTED, 6)
        assertEquals(1, PlunderSceptre.carriedCharges(p))
        assertEquals(PlunderSceptre.Result.Charged, PlunderSceptre.charge(p, PlunderSceptre.Kind.GOLD))
        assertEquals(25, PlunderSceptre.charges(p.inventory[1]!!))
        assertEquals(7, PlunderSceptre.charges(p.inventory[0]!!))
    }

    @Test fun `charges count down from 100 to the empty sceptre through the cache's own three`() {
        var item = PlunderSceptre.of(100)
        val ids = mutableListOf<Int>()
        for (left in 99 downTo 0) {
            item = PlunderSceptre.of(PlunderSceptre.charges(item) - 1)
            assertEquals(left, PlunderSceptre.charges(item))
            ids += item.id
        }
        assertEquals(97, ids.count { it == Items.PHARAOHS_SCEPTRE_3 }) // 99 down to 3
        assertEquals(listOf(Items.PHARAOHS_SCEPTRE_2, Items.PHARAOHS_SCEPTRE_1, Items.PHARAOHS_SCEPTRE), ids.takeLast(3))
        assertNull(PlunderSceptre.of(3).getAttr(ItemAttribute.CHARGES))
    }

    @Test fun `uncharging a 100 charge sceptre leaves a clean empty one`() {
        val p = player(4)
        p.inventory[0] = PlunderSceptre.of(100)
        assertTrue(PlunderSceptre.uncharge(p))
        assertEquals(PlunderSceptre.EMPTY, p.inventory[0]?.id)
        assertNull(p.inventory[0]?.getAttr(ItemAttribute.CHARGES))
    }
}
