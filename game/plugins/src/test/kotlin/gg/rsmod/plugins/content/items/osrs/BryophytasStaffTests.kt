package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Bryophyta's staff follows the OSRS Wiki of 25-12-2026, and the drops of the giants can be worn. */
class BryophytasStaffTests {
    private val f = DeadmanPlayerFixture()
    private val p = f.player

    init {
        f.define(BryophytasStaff.UNCHARGED)
        f.define(BryophytasStaff.CHARGED)
        f.define(Items.NATURE_RUNE, stackable = true)
    }

    @Test
    fun `it holds a thousand nature runes and pays with them while worn`() {
        p.inventory.add(BryophytasStaff.UNCHARGED)
        p.inventory.add(Items.NATURE_RUNE, 1_500)
        val slot = p.inventory.getItemIndex(BryophytasStaff.UNCHARGED, false)
        BryophytasStaff.charge(p, slot)
        assertEquals(500, p.inventory.getItemCount(Items.NATURE_RUNE))
        val staff = p.inventory[slot]!!
        assertEquals(1_000, BryophytasStaff.charges(staff))
        assertEquals(0, BryophytasStaff.available(p, Items.NATURE_RUNE), "only when worn")
        p.equipment[EquipmentType.WEAPON.id] = staff
        assertEquals(1_000, BryophytasStaff.available(p, Items.NATURE_RUNE))
        assertEquals(0, BryophytasStaff.available(p, Items.FIRE_RUNE))
        assertEquals(2, BryophytasStaff.take(p, Items.NATURE_RUNE, 2, roll = 0.5))
        assertEquals(998, BryophytasStaff.available(p, Items.NATURE_RUNE))
        assertEquals(2, BryophytasStaff.take(p, Items.NATURE_RUNE, 2, roll = 0.01), "one of the two is saved")
        assertEquals(997, BryophytasStaff.available(p, Items.NATURE_RUNE))
    }

    @Test
    fun `empty it is the uncharged staff again`() {
        p.equipment[EquipmentType.WEAPON.id] = BryophytasStaff.withCharges(Item(BryophytasStaff.UNCHARGED), 1)
        assertEquals(1, BryophytasStaff.take(p, Items.NATURE_RUNE, 3, roll = 0.5), "the other two come from the inventory")
        assertEquals(BryophytasStaff.UNCHARGED, p.equipment[EquipmentType.WEAPON.id]!!.id)
    }

    @Test
    fun `the giants' weapons and the guardians' granite have their OSRS bonuses`() {
        val rows = File("../../data/cfg/items.yml").readText().replace("\r", "").split("\n- id: ").associateBy { it.substringBefore('\n').removePrefix("- id: ").toIntOrNull() }
        mapOf(
            26284 to listOf("equip_slot: 3", "equip_type: 5", "weapon_type: 10", "attack_speed: 7", "attack_slash: 50", "attack_crush: 65", "melee_strength: 70", "'skill': 0, 'level': 40"),
            26288 to listOf("equip_slot: 3", "weapon_type: 1", "attack_crush: 40", "attack_magic: 15", "'skill': 6, 'level': 30"),
            26292 to listOf("equip_slot: 3", "weapon_type: 1", "attack_crush: 40", "attack_magic: 15", "'skill': 6, 'level': 30", "tradeable: false"),
            26254 to listOf("attack_stab: 5", "attack_crush: 9", "defence_stab: 8", "melee_strength: 7"),
            26256 to listOf("defence_stab: 2", "defence_magic: -2", "defence_ranged: 12"),
        ).forEach { (id, fields) -> fields.forEach { assertTrue(it in rows.getValue(id), "$id misses '$it'") } }
    }
}
