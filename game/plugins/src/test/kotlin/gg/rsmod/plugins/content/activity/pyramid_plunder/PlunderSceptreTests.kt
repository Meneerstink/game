package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlin.test.*

/** HERC-PYRAMID-PLUNDER: Zenyte GuardianMummyDialogue charge()/uncharge() + OSRS Wiki 6 gold / 12 stone / 24 pottery-ivory. */
class PlunderSceptreTests {
    @AfterTest fun cleanup() = unmockkAll()

    private fun player(): Player {
        val defs = mockk<DefinitionSet>()
        // Noted artefacts (odd ids 9027..9043) stack, like the cache.
        every { defs.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()).also { d -> if (d.id % 2 == 1) d.stacks = true } }
        val p = mockk<Player>(relaxed = true)
        val inv = ItemContainer(defs, 28, ContainerStackType.NORMAL)
        val eq = ItemContainer(defs, 14, ContainerStackType.NORMAL)
        every { p.inventory } returns inv
        every { p.equipment } returns eq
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

    @Test fun `too few artefacts takes nothing and a charged sceptre is not recharged`() {
        val p = player()
        p.inventory.add(PlunderSceptre.EMPTY)
        p.inventory.add(Items.STONE_SEAL_NOTED, 11)
        assertEquals(PlunderSceptre.Result.TooFew(12), PlunderSceptre.charge(p, PlunderSceptre.Kind.STONE))
        assertEquals(11, p.inventory.getItemCount(Items.STONE_SEAL_NOTED))
        assertTrue(p.inventory.contains(PlunderSceptre.EMPTY))

        val q = player()
        q.inventory.add(Items.PHARAOHS_SCEPTRE_1)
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
}
