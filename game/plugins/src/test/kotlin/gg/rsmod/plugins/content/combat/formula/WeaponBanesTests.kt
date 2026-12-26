package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.Demonbane
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.SoulreaperAxe
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AUDIT-2612: weapons against one kind of monster, zogres, and the Soul Stacks of the Soulreaper axe (OSRS Wiki). */
class WeaponBanesTests {
    private var cycle = 1000

    @Test
    fun `a weapon is only stronger against its own kind of monster`() {
        fun check(weapon: Int, monster: String, damage: Double, accuracy: Double) {
            val player = player(weapon)
            assertEquals(damage, WeaponBanes.damageFactor(player, npc(monster)), "$weapon on $monster")
            assertEquals(accuracy, WeaponBanes.accuracyFactor(player, npc(monster)), "$weapon on $monster")
            assertEquals(1.0, WeaponBanes.damageFactor(player, npc("Goblin")), "$weapon on Goblin")
            assertEquals(1.0, WeaponBanes.accuracyFactor(player, npc("Goblin")), "$weapon on Goblin")
        }
        check(OsrsMeleeWeapons.GRANITE_HAMMER, "Gargoyle", 1.30, 1.30)
        check(OsrsMeleeWeapons.LEAF_BLADED_BATTLEAXE, "Kurask", 1.175, 1.0)
        check(OsrsMeleeWeapons.SUNSPEAR, "Vyrewatch", 1.50, 1.25)
        check(Items.IVANDIS_FLAIL_1, "Vampyre Juvinate", 1.20, 1.0)
        check(Items.ROD_OF_IVANDIS_10, "Vampyre Juvenile", 1.10, 1.0)
        check(Items.SILVERLIGHT, "Vampyre Juvinate", 1.0, 1.0)
        check(Items.ABYSSAL_WHIP, "Gargoyle", 1.0, 1.0)
        assertEquals(26.0, WeaponBanes.apply(20.0, 1.30), "20 x 1.3 may not become 25")
        assertEquals(47.0, WeaponBanes.apply(40.0, 1.175))
    }

    @Test
    fun `zogres take a quarter of everything but brutal arrows and Crumble Undead`() {
        val zogre = npc("Zogre")
        assertEquals(10, WeaponBanes.damageTaken(player(Items.ABYSSAL_WHIP), zogre, HitType.MELEE, 40))
        assertEquals(10, WeaponBanes.damageTaken(player(Items.MAGIC_SHORTBOW, Items.RUNE_ARROW), zogre, HitType.RANGE, 40))
        assertEquals(40, WeaponBanes.damageTaken(player(Items.COMP_OGRE_BOW, Items.RUNE_BRUTAL), zogre, HitType.RANGE, 40))
        val mage = player(Items.STAFF_OF_FIRE)
        assertEquals(10, WeaponBanes.damageTaken(mage, zogre, HitType.MAGIC, 40))
        mage.attr[Combat.CASTING_SPELL] = CombatSpell.CRUMBLE_UNDEAD
        assertEquals(20, WeaponBanes.damageTaken(mage, zogre, HitType.MAGIC, 40))
        assertEquals(40, WeaponBanes.damageTaken(player(Items.ABYSSAL_WHIP), npc("Zombie"), HitType.MELEE, 40))
    }

    @Test
    fun `Soul Stacks build up to five, fade one per 50 ticks and are gone after Behead`() {
        val player = player(OsrsMeleeWeapons.SOULREAPER_AXE)
        assertEquals(0.0, SoulreaperAxe.strengthBonus(player, 99))
        repeat(7) { SoulreaperAxe.afterAttack(player); cycle += 5 }
        assertEquals(5, SoulreaperAxe.stacks(player))
        assertEquals(29.0, SoulreaperAxe.strengthBonus(player, 99), "30 % of 99")
        cycle += 45
        assertEquals(4, SoulreaperAxe.stacks(player))
        player.equipment[EquipmentType.WEAPON.id] = Item(Items.ABYSSAL_WHIP)
        assertEquals(0.0, SoulreaperAxe.strengthBonus(player, 99), "another weapon has nothing from the stacks")
        SoulreaperAxe.afterAttack(player)
        assertEquals(4, SoulreaperAxe.stacks(player), "they stay after a switch")
        assertEquals(4, SoulreaperAxe.takeStacks(player))
        assertEquals(0, SoulreaperAxe.stacks(player))
    }

    @Test
    fun `an infernal tecpatl has ten percent demonbane and the nagua weapons hit twice`() {
        assertEquals(10, Demonbane.meleePercent(player(OsrsMeleeWeapons.INFERNAL_TECPATL), npc("Greater demon")))
        assertEquals(0, Demonbane.meleePercent(player(OsrsMeleeWeapons.INFERNAL_TECPATL), npc("Goblin")))
        for (weapon in listOf(OsrsMeleeWeapons.SULPHUR_BLADES, OsrsMeleeWeapons.GLACIAL_TEMOTLI, Items.TORAGS_HAMMERS, Items.TORAGS_HAMMERS_25)) {
            assertTrue(weapon in OsrsMeleeWeapons.TWO_HIT_WEAPONS, "$weapon")
        }
        assertFalse(OsrsMeleeWeapons.GRANITE_LONGSWORD in OsrsMeleeWeapons.TWO_HIT_WEAPONS)
    }

    private fun npc(name: String): Npc = mockk<Npc>(relaxed = true).also { every { it.def.name } returns name }

    private fun player(weapon: Int, ammo: Int? = null): Player {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        every { world.definitions } returns DEFINITIONS
        val player = mockk<Player>(relaxed = true)
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        equipment[EquipmentType.WEAPON.id] = Item(weapon)
        ammo?.let { equipment[EquipmentType.AMMO.id] = Item(it, 100) }
        every { player.world } returns world
        every { player.equipment } returns equipment
        every { player.attr } returns AttributeMap()
        return player
    }

    private companion object {
        val DEFINITIONS = DefinitionSet()
    }
}
