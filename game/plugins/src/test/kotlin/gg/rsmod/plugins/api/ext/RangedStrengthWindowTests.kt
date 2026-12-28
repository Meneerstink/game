package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.impl.IfSetTextMessage
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import io.mockk.every
import io.mockk.spyk
import kotlin.test.Test
import kotlin.test.assertEquals

/** RANGED-STR-JAVELINS-2712 (owner 2026-12-27): "met javelins aan staat Ranged STR op +265" with a bow that uses no ammunition. */
class RangedStrengthWindowTests {
    private fun strength(id: Int) = BacklogBundleWorld.world.definitions.get(ItemDef::class.java, id).bonuses[BonusSlot.RANGED_STRENGTH_BONUS.id]

    private fun shown(
        weapon: Int,
        ammo: Int?,
        before: Int? = null,
    ): String {
        val texts = mutableListOf<String>()
        val player = spyk<Player>(BacklogBundleWorld.player())
        every { player.write(*anyVararg()) } answers {
            args.flatMap { (it as? Array<*>)?.toList() ?: listOf(it) }.filterIsInstance<IfSetTextMessage>().filter { it.parent == 667 && it.child == 46 }.forEach { texts += it.text }
        }
        ammo?.let { player.equipment[EquipmentType.AMMO.id] = Item(it, 100) }
        before?.let {
            player.equipment[EquipmentType.WEAPON.id] = Item(it, 10)
            player.refreshBonuses()
        }
        player.equipment[EquipmentType.WEAPON.id] = Item(weapon)
        player.refreshBonuses()
        return texts.last()
    }

    @Test
    fun `ammunition the bow does not fire adds nothing in the window`() {
        val bow = strength(Items.BOW_OF_FAERDHINEN)
        assertEquals("Ranged STR: +$bow", shown(Items.BOW_OF_FAERDHINEN, null))
        assertEquals("Ranged STR: +$bow", shown(Items.BOW_OF_FAERDHINEN, Items.OSRS_DRAGON_JAVELIN))
        assertEquals("Ranged STR: +$bow", shown(Items.BOW_OF_FAERDHINEN, Items.DRAGON_ARROW))
        assertEquals("Ranged STR: +$bow", shown(Items.BOW_OF_FAERDHINEN, Items.OSRS_DRAGON_JAVELIN, before = Items.DRAGON_DART))
    }

    @Test
    fun `ammunition the weapon fires still counts`() {
        assertEquals("Ranged STR: +${strength(Items.HEAVY_BALLISTA) + strength(Items.OSRS_DRAGON_JAVELIN)}", shown(Items.HEAVY_BALLISTA, Items.OSRS_DRAGON_JAVELIN))
        assertEquals("Ranged STR: +${strength(Items.TWISTED_BOW) + strength(Items.DRAGON_ARROW)}", shown(Items.TWISTED_BOW, Items.DRAGON_ARROW))
        assertEquals("Ranged STR: +${strength(Items.TWISTED_BOW)}", shown(Items.TWISTED_BOW, Items.OSRS_DRAGON_JAVELIN))
    }
}
