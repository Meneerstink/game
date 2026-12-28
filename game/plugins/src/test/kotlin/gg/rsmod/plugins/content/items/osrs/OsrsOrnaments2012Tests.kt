package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.formula.VoidKnight
import gg.rsmod.plugins.content.mechanics.death.PvpDeathBreakables
import gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/11: OSRS ornament kits, (or)/(o) items and Mystic (dusk) (batch punt-11-ornament). */
class OsrsOrnaments2012Tests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))

    private fun row(id: Int): List<String> {
        val start = yml.indexOf("- id: $id")
        assertTrue(start >= 0, "items.yml has no row $id")
        val end = (start + 1 until yml.size).firstOrNull { yml[it].startsWith("- id: ") } ?: yml.size
        return yml.subList(start, end).map { it.trim() }
    }

    @Test
    fun `every route joins the generic kit routes`() {
        assertEquals(51, OsrsOrnaments2012.ROUTES.size)
        OsrsOrnaments2012.ROUTES.forEach { (ornamented, route) ->
            val row = OsrsOrnamentKits.forOrnamented(ornamented)
            assertNotNull(row, "route for $ornamented")
            assertEquals(route.first, row.base)
            assertEquals(route.second, row.kit)
        }
    }

    @Test
    fun `kits and ornamented items are untradeable and have items yml rows`() {
        (OsrsOrnaments2012.KITS + OsrsOrnaments2012.ROUTES.keys).forEach {
            assertTrue("tradeable: false" in row(it), "$it untradeable")
        }
        OsrsOrnaments2012.MYSTIC_DUSK.forEach { assertTrue(row(it).any { line -> line.startsWith("name: ") }) }
    }

    @Test
    fun `the Deadman Shop sells every kit and the Brimstone chest the Mystic dusk set`() {
        val store = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/store/StoreCatalogue.kt").readText()
        assertTrue("OsrsOrnaments2012.KITS" in store)
        assertEquals(11, OsrsOrnaments2012.KITS.distinct().size)
        val nigel = NigelWares.Gear.values().map { it.item }.toSet()
        OsrsOrnaments2012.MYSTIC_DUSK.forEach { assertTrue(it !in nigel, "Nigel sells $it") } // AUDIT-KEUZES-2612/3 (owner 28-12)
        assertEquals(OsrsOrnaments2012.MYSTIC_DUSK, gg.rsmod.plugins.content.skills.slayer.BrimstoneChest.DUSK)
    }

    @Test
    fun `an ornamented item behaves as its base`() {
        assertEquals(Items.ABYSSAL_WHIP, DeadmanCosmetics.base(OsrsOrnaments2012.ABYSSAL_WHIP_OR))
        assertEquals(Items.DRAGON_CLAWS, CorruptedWeapons.specialBase(OsrsOrnaments2012.DRAGON_CLAWS_OR))
        assertEquals(Items.DRAGON_WARHAMMER, CorruptedWeapons.presentationBase(OsrsOrnaments2012.DRAGON_WARHAMMER_OR))
        assertEquals(Items.RUNE_CROSSBOW, CorruptedWeapons.bowBase(OsrsOrnaments2012.RUNE_CROSSBOW_OR))
        assertEquals(Items.IBANS_STAFF, DeadmanCosmetics.base(OsrsOrnaments2012.IBANS_STAFF_O))
        val tentacle = Item(OsrsOrnaments2012.ABYSSAL_TENTACLE_OR).apply { putAttr(ItemAttribute.CHARGES, 1234) }
        val base = DeadmanCosmetics.baseItem(tentacle)!!
        assertEquals(Items.ABYSSAL_TENTACLE, base.id)
        assertEquals(1234, base.attr[ItemAttribute.CHARGES])
        assertEquals(Items.ABYSSAL_WHIP, DeadmanCosmetics.base(Items.ABYSSAL_WHIP))
    }

    @Test
    fun `void (or) counts for the set bonus`() {
        assertTrue(OsrsOrnaments2012.VOID_MAGE_HELM_OR in VoidKnight.MAGE_HELMS)
        assertTrue(OsrsOrnaments2012.VOID_RANGER_HELM_L_OR in VoidKnight.RANGER_HELMS)
        assertTrue(OsrsOrnaments2012.VOID_MELEE_HELM_OR in VoidKnight.MELEE_HELMS)
    }

    @Test
    fun `trident of the seas (o) keeps its charges on one id`() {
        val staff = PoweredStaves.staffFor(OsrsOrnaments2012.TRIDENT_OF_THE_SEAS_O)
        assertNotNull(staff)
        val charged = PoweredStaves.withCharges(Item(OsrsOrnaments2012.TRIDENT_OF_THE_SEAS_O), 100)
        assertEquals(OsrsOrnaments2012.TRIDENT_OF_THE_SEAS_O, charged.id)
        assertEquals(100, PoweredStaves.charges(charged))
        assertEquals(0, PoweredStaves.charges(Item(OsrsOrnaments2012.TRIDENT_OF_THE_SEAS_O)))
        assertEquals(staff.maxCharges, PoweredStaves.charges(Item(OsrsOrnaments2012.TRIDENT_OF_THE_SEAS_FULL_O)))
    }

    @Test
    fun `PvP death - lockable sets keep the base rule, the rest convert`() {
        assertFalse(PvpDeathBreakables.converts(OsrsOrnaments2012.VOID_KNIGHT_TOP_OR))
        assertFalse(PvpDeathBreakables.converts(OsrsOrnaments2012.FIGHTER_TORSO_OR))
        assertTrue(PvpDeathBreakables.converts(OsrsOrnaments2012.ABYSSAL_WHIP_OR))
        assertTrue(PvpDeathBreakables.converts(OsrsOrnaments2012.BANDOS_CHESTPLATE_OR))
    }
}
