package gg.rsmod.plugins.content.mechanics.death

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SALVE-EI-DOOD (P0, owner 30-11 'volg je advies' = A): the imported OSRS imbues follow OSRS.
 *  - OSRS Wiki "Salve amulet(ei)": "As the amulet is untradeable and does not break, it will always be kept on PvP death";
 *    Salve amulet(i) the same (untradeable, no broken form; owner choice A);
 *  - "Items Kept on Death": Slayer helmet (imbued or non-imbued) - "Dropped to the PKer as a black mask";
 *  - "Ring of wealth (i)": "the imbue will be removed from the ring and converted to 50,000 coins. In a PvP death, the coins
 *    appear in the inventory of the player who killed you";
 *  - all of them "tradeable = No" on their Wiki infobox (charged Ring of wealth (i1)..(i5) too).
 */
class SalveImbueDeathTests {
    private val slayerHelmetI = 25484
    private val salveI = 25485
    private val salveEi = 25486
    private val rowI = 25487
    private val rowICharged = (25488..25492).toList()

    private fun defs(): DefinitionSet {
        val defs = DefinitionSet()
        defs.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        var id = -1
        File("../../data/cfg/items.yml").forEachLine { line ->
            when {
                line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                line.startsWith("  tradeable: ") && id >= 0 -> defs.getNullable(ItemDef::class.java, id)?.tradeable = line.endsWith("true")
            }
        }
        return defs
    }

    @Test
    fun `the imported imbues are untradeable like OSRS`() {
        val defs = defs()
        for (id in listOf(slayerHelmetI, salveI, salveEi, rowI) + rowICharged) {
            assertFalse(defs.get(ItemDef::class.java, id).tradeable, "$id (${defs.get(ItemDef::class.java, id).name}) must be untradeable")
        }
    }

    @Test
    fun `salve amulet i and ei are always kept on a PvP death`() {
        val defs = defs()
        for (id in listOf(salveI, salveEi)) {
            assertTrue(id in UntradeableDeathProtection.ALWAYS_KEPT_PVP, "$id always kept on PvP death")
            assertTrue(UntradeableDeathProtection.handles(defs, id), "$id goes through the untradeable route, never to the killer")
            for (deep in listOf(false, true)) {
                val fate = UntradeableDeathProtection.fateOf(defs, Item(id, 1), deep)
                assertEquals(UntradeableFate.UNCHANGED, fate.fate, "$id kept (deep=$deep)")
                assertEquals(0L, fate.killerCoins, "$id: nothing for the killer (deep=$deep)")
            }
        }
    }

    @Test
    fun `ENDURANCE-RING-TRADEABLE the charged ring of endurance is untradeable and drops uncharged for the killer`() {
        assertFalse(defs().get(ItemDef::class.java, 25469).tradeable, "25469 Ring of endurance (charged) untradeable (OSRS)")
        assertEquals(listOf(25470 to 1), PvpDeathBreakables.killerItems(Item(25469, 1))?.map { it.id to it.amount })
    }

    @Test
    fun `slayer helmet i drops a black mask for the killer`() {
        assertTrue(PvpDeathBreakables.converts(slayerHelmetI))
        assertEquals(listOf(Items.BLACK_MASK to 1), PvpDeathBreakables.killerItems(Item(slayerHelmetI, 1))?.map { it.id to it.amount })
    }

    @Test
    fun `ring of wealth i gives the killer the plain ring and 50,000 coins`() {
        val expected =
            mapOf(
                rowI to Items.RING_OF_WEALTH, 25488 to Items.RING_OF_WEALTH_4, 25489 to Items.RING_OF_WEALTH_4,
                25490 to Items.RING_OF_WEALTH_3, 25491 to Items.RING_OF_WEALTH_2, 25492 to Items.RING_OF_WEALTH_1,
            )
        for ((ring, plain) in expected) {
            assertTrue(PvpDeathBreakables.converts(ring), "$ring converts")
            assertEquals(listOf(plain to 1, Items.COINS_995 to 50_000), PvpDeathBreakables.killerItems(Item(ring, 1))?.map { it.id to it.amount }, "$ring")
        }
    }

    @Test
    fun `a protected ring of wealth i loses its imbue on a PvP death - the killer gets 50,000 coins`() {
        val defs = DefinitionSet().also { it.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())) }
        val victim = mockk<Player>(relaxed = true)
        every { victim.attr } returns AttributeMap()
        every { victim.tile } returns Tile(3200, 3700, 0)
        every { victim.inventory } returns ItemContainer(defs, INVENTORY_KEY)
        every { victim.equipment } returns ItemContainer(defs, EQUIPMENT_KEY)
        val ring = Item(25490, 1)
        victim.inventory[0] = ring
        val protected = listOf(DeathSlotItem(DeathContainerSource.INVENTORY, 0, ring))
        val pvp = DeathResolutionResult(DeathContext.WILDERNESS_PVP, victim, null, DeathItemRiskResult(1, protected, emptyList()))

        val dropped = PvpDeathBreakables.stripProtectedEther(victim, pvp)

        assertEquals(Items.RING_OF_WEALTH_3, victim.inventory[0]?.id, "the victim keeps the plain ring (same charges)")
        assertEquals(listOf(Items.COINS_995 to 50_000), dropped.map { it.id to it.amount })
    }

    @Test
    fun `a PvM death takes the ring of wealth i imbue too - 50,000 coins for the gravestone`() {
        val defs = DefinitionSet().also { it.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())) }
        val victim = mockk<Player>(relaxed = true)
        every { victim.attr } returns AttributeMap()
        every { victim.inventory } returns ItemContainer(defs, INVENTORY_KEY)
        every { victim.equipment } returns ItemContainer(defs, EQUIPMENT_KEY)
        victim.inventory[3] = Item(rowI, 1)
        // (inventory only: refreshBonuses on a worn item needs a real world in this unit test)
        victim.inventory[7] = Item(25488, 1)

        assertEquals(100_000, PvpDeathBreakables.stripWealthImbuePvm(victim))
        assertEquals(Items.RING_OF_WEALTH, victim.inventory[3]?.id)
        assertEquals(Items.RING_OF_WEALTH_4, victim.inventory[7]?.id)
        assertEquals(0, PvpDeathBreakables.stripWealthImbuePvm(victim), "nothing left to strip")
    }
}
