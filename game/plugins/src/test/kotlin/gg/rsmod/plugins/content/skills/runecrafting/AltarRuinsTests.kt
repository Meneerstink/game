package gg.rsmod.plugins.content.skills.runecrafting

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEntranaRestrictedEquipment
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import io.netty.buffer.Unpooled
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 2-1-2027: the law and chaos tiaras opened each other's ruins, the death and blood ruins did not listen to theirs at all. */
class AltarRuinsTests {
    @Test
    fun `every tiara sets the varbit of its own ruins and the opened ruins are bound`() {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        val placed = (2452..2462).toList() + 2464
        try {
            val ruins = placed.map { id -> ObjectDef(id).apply { decode(Unpooled.wrappedBuffer(library.data(16, id ushr 8, id and 0xFF)!!)) } }
            val wrong = Altar.values.filter { it.tiara != null }.mapNotNull { altar ->
                val def = ruins.singleOrNull { it.varbit == altar.varbit }
                val states = def?.transforms?.filter { it > 0 }?.toSet()
                if (states != null && altar.ruins?.toSet()?.containsAll(states) == true) null else "$altar: varbit ${altar.varbit}, ruins ${altar.ruins?.toList()}, cache $states"
            }
            assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
            assertEquals(placed.size, Altar.values.count { it.tiara != null })
            assertTrue(Altar.values.filter { it.tiara != null }.all { it.exitPortal != null && it.exit != null && it.entrance != null })
        } finally {
            library.close()
        }
    }

    @Test
    fun `a law tiara and plain clothes may go to Entrana, armour and held items may not`() {
        val f = DeadmanPlayerFixture()
        fun carries(id: Int, slot: EquipmentType, name: String, bonus: BonusSlot? = null): Boolean {
            f.define(id).also { it.equipSlot = slot.id; it.name = name; it.bonuses = IntArray(18); if (bonus != null) it.bonuses[bonus.id] = 3 }
            f.inventory[0] = Item(id)
            return f.player.hasEntranaRestrictedEquipment()
        }
        assertFalse(carries(Items.LAW_TIARA, EquipmentType.HEAD, "Law tiara"))
        assertFalse(carries(701, EquipmentType.CHEST, "Priest gown", BonusSlot.PRAYER_BONUS))
        assertTrue(carries(702, EquipmentType.HEAD, "Iron med helm", BonusSlot.DEFENCE_STAB))
        assertTrue(carries(703, EquipmentType.CHEST, "Odd shirt", BonusSlot.STRENGTH_BONUS))
        assertTrue(carries(704, EquipmentType.WEAPON, "Butterfly net"))
        assertTrue(carries(705, EquipmentType.HEAD, "Prospector helmet"))
    }
}
