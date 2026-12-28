package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import gg.rsmod.plugins.content.mechanics.deadman.NigelRewardStore
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import gg.rsmod.plugins.content.mechanics.death.PvpDeathBreakables
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.crafting.leather.LeatherData
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012 punt 3/4/5: Holy sang, blazing bulwark, Ghommal's 5/6, d'hide shields, Justiciar, Xerician (batch punt-030405). */
class OsrsRaidUpgradesTests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))

    private fun row(id: Int): List<String> {
        val start = yml.indexOf("- id: $id")
        assertTrue(start >= 0, "items.yml has no row $id")
        val end = (start + 1 until yml.size).firstOrNull { yml[it].startsWith("- id: ") } ?: yml.size
        return yml.subList(start, end).map { it.trim() }
    }

    @Test
    fun `items yml rows carry the names, weapon types and OSRS requirements`() {
        mapOf(
            OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF to listOf("name: \"Holy sanguinesti staff\"", "weapon_type: 1", "skill_reqs: [{'skill': 6, 'level': 82}]"),
            OsrsRaidUpgrades.DINHS_BLAZING_BULWARK to listOf("name: \"Dinh's blazing bulwark\"", "weapon_type: 29", "equip_type: 5", "attack_audio: 2504"),
            OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6 to listOf("equip_slot: 5", "skill_reqs: [{'skill': 0, 'level': 70}, {'skill': 1, 'level': 70}]"),
            OsrsRaidUpgrades.BLACK_DHIDE_SHIELD to listOf("name: \"Black d'hide shield\"", "skill_reqs: [{'skill': 4, 'level': 70}, {'skill': 1, 'level': 40}]"),
            OsrsRaidUpgrades.JUSTICIAR_CHESTGUARD to listOf("name: \"Justiciar chestguard\"", "equip_slot: 4", "skill_reqs: [{'skill': 1, 'level': 75}]"),
            OsrsRaidUpgrades.XERICIAN_ROBE to listOf("name: \"Xerician robe\"", "equip_slot: 7"),
        ).forEach { (id, fields) -> fields.forEach { assertTrue(it in row(id), "$id misses '$it'") } }
    }

    @Test
    fun `Holy sanguinesti is a powered staff like the Sanguinesti`() {
        val holy = PoweredStaves.staffFor(OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF)!!
        assertEquals(PoweredStaves.Staff.HOLY_SANGUINESTI, holy)
        assertTrue(holy.leech)
        assertEquals(PoweredStaves.Staff.SANGUINESTI.maxCharges, holy.maxCharges)
        assertEquals(PoweredStaves.Staff.SANGUINESTI.baseMaxHit(99), holy.baseMaxHit(99))
        assertEquals(PoweredStaves.Staff.HOLY_SANGUINESTI, PoweredStaves.staffFor(OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF_UNCHARGED))
    }

    @Test
    fun `Nigel upgrades the player's own item in place and keeps the charges`() {
        val f = DeadmanPlayerFixture()
        (OsrsRaidUpgrades.REVERT.keys + OsrsRaidUpgrades.REVERT.values).forEach { f.define(it, false) }
        f.attr[StoreCatalogue.Currency.DEADMAN.attr] = 10_000
        assertEquals(NigelWares.Result.NO_ITEM, NigelWares.upgrade(f.player, OsrsRaidUpgrades.Upgrade.BLAZING_BULWARK))
        f.inventory[4] = Item(Items.SANGUINESTI_STAFF).also { it.attr[ItemAttribute.CHARGES] = 1234 }
        assertEquals(NigelWares.Result.OK, NigelWares.upgrade(f.player, OsrsRaidUpgrades.Upgrade.HOLY_SANGUINESTI))
        assertEquals(OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF, f.inventory[4]?.id)
        assertEquals(1234, f.inventory[4]?.attr?.get(ItemAttribute.CHARGES))
        assertEquals(7_500, NigelRewardStore.balance(f.player))
        f.inventory[5] = Item(Items.AVERNIC_DEFENDER)
        f.attr[StoreCatalogue.Currency.DEADMAN.attr] = 4_999
        assertEquals(NigelWares.Result.NOT_ENOUGH, NigelWares.upgrade(f.player, OsrsRaidUpgrades.Upgrade.GHOMMALS_6))
        assertEquals(Items.AVERNIC_DEFENDER, f.inventory[5]?.id)
        assertEquals(NigelWares.Result.OK, NigelWares.upgrade(f.player, OsrsRaidUpgrades.Upgrade.GHOMMALS_5))
        assertEquals(OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5, f.inventory[5]?.id)
        assertEquals(1_999, NigelRewardStore.balance(f.player))
    }

    @Test
    fun `Justiciar is sold by Nigel, Xerician is made from the fabric of Kourend`() {
        val sold = NigelWares.Gear.values().associate { it.item to it.price }
        OsrsRaidUpgrades.JUSTICIAR.forEach { assertEquals(8_000, sold[it]) }
        // AUDIT-KEUZES-2612/3 (owner 28-12)
        val made = gg.rsmod.plugins.content.skills.crafting.leather.LeatherData.XERICIAN_FABRIC.products.map { it.resultItem }
        listOf(OsrsRaidUpgrades.XERICIAN_HAT, OsrsRaidUpgrades.XERICIAN_TOP, OsrsRaidUpgrades.XERICIAN_ROBE).forEach { assertTrue(it !in sold && it in made, "$it") }
    }

    @Test
    fun `the Justiciar set effect takes defence bonus over 3000 off NPC hits`() {
        assertEquals(27, OsrsRaidUpgrades.justiciarReduce(30, 300))
        assertEquals(25, OsrsRaidUpgrades.justiciarReduce(30, 450))
        assertEquals(29, OsrsRaidUpgrades.justiciarReduce(30, -5))
        assertEquals(0, OsrsRaidUpgrades.justiciarReduce(1, 0))
        assertEquals(0, OsrsRaidUpgrades.justiciarReduce(0, 300))
    }

    @Test
    fun `PvP death drops the plain item and Ghommal's breaks like the Avernic defender`() {
        assertEquals(listOf(Items.SANGUINESTI_STAFF_UNCHARGED), PvpDeathBreakables.PVP_BASE[OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF])
        assertEquals(listOf(OsrsRaidUpgrades.DINHS_BULWARK), PvpDeathBreakables.PVP_BASE[OsrsRaidUpgrades.DINHS_BLAZING_BULWARK])
        assertEquals(Items.AVERNIC_DEFENDER_BROKEN, PvpDeathBreakables.breakableFor(OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6)?.brokenId)
        assertEquals(Items.AVERNIC_DEFENDER, PvpDeathBreakables.forBroken(Items.AVERNIC_DEFENDER_BROKEN)?.itemId)
    }

    @Test
    fun `d'hide shields are crafted from 2 leather and 15 nails at the OSRS levels`() {
        listOf(
            Triple(OsrsRaidUpgrades.GREEN_DHIDE_SHIELD, 62 to 124.0, Items.STEEL_NAILS),
            Triple(OsrsRaidUpgrades.BLUE_DHIDE_SHIELD, 69 to 140.0, Items.MITHRIL_NAILS),
            Triple(OsrsRaidUpgrades.RED_DHIDE_SHIELD, 76 to 156.0, Items.ADAMANTITE_NAILS),
            Triple(OsrsRaidUpgrades.BLACK_DHIDE_SHIELD, 83 to 172.0, Items.RUNE_NAILS),
        ).forEach { (shield, req, nails) ->
            val item = LeatherData.getLeatherItemForId(shield)!!
            assertEquals(2, item.amountRequired)
            assertEquals(req.first, item.levelRequired)
            assertEquals(req.second, item.experience)
            assertEquals(nails, item.nails)
        }
        assertNull(LeatherData.getLeatherItemForId(Items.BLACK_DHIDE_BODY)!!.nails)
    }
}
