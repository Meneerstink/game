package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import io.mockk.*
import kotlin.test.*

class SlayerEquipmentTests {
    private fun npc(f: N11Fixture, name: String, health: Int = 40): Npc {
        val n = mockk<Npc>(relaxed = true)
        every { n.attr } returns AttributeMap()
        every { n.def } returns NpcDef(1).apply { this.name = name }
        every { n.combatDef } returns NpcCombatDef.DEFAULT
        every { n.world } returns f.world
        every { f.skills.getCurrentLevel(Skills.SLAYER) } returns 99
        var hp = health
        every { n.getCurrentLifepoints() } answers { hp }
        every { n.setCurrentLifepoints(any()) } answers { hp = firstArg() }
        every { n.damageMap.getMostDamage() } returns f.player
        return n
    }
    private fun equip(f: N11Fixture, slot: EquipmentType, id: Int, name: String) {
        f.def(id).name = name
        f.equipment[slot.id] = Item(id)
    }

    @Test fun `all helmet colours and native full helmets protect while a black mask does not`() {
        N11Fixture().use { f ->
            equip(f, EquipmentType.HEAD, 100001, "Black slayer helmet (i)")
            listOf("earmuffs", "nose peg", "face mask").forEach { assertTrue(SlayerEquipment.headProtection(f.player, it)) }
            equip(f, EquipmentType.HEAD, 100002, "Full slayer helmet")
            assertTrue(SlayerEquipment.headProtection(f.player, "nose peg"))
            equip(f, EquipmentType.HEAD, Items.BLACK_MASK, "Black mask")
            assertFalse(SlayerEquipment.headProtection(f.player, "nose peg"))
            equip(f, EquipmentType.HEAD, 100003, "Masked earmuffs")
            assertTrue(SlayerEquipment.headProtection(f.player, "earmuffs"))
            assertTrue(SlayerEquipment.headProtection(f.player, "face mask"))
            assertFalse(SlayerEquipment.headProtection(f.player, "nose peg"))
        }
    }

    @Test fun `mirror and V shield protect and insulated boots have a real condition`() {
        N11Fixture().use { f ->
            equip(f, EquipmentType.SHIELD, Items.MIRROR_SHIELD, "Mirror shield")
            assertTrue(SlayerEquipment.mirror(f.player))
            equip(f, EquipmentType.SHIELD, 100004, "V's shield")
            assertTrue(SlayerEquipment.mirror(f.player))
            f.equipment[EquipmentType.SHIELD.id] = null
            assertFalse(SlayerEquipment.mirror(f.player))
            assertFalse(SlayerEquipment.insulated(f.player))
            equip(f, EquipmentType.BOOTS, Items.INSULATED_BOOTS, "Insulated boots")
            assertTrue(SlayerEquipment.insulated(f.player))
        }
    }

    @Test fun `missing bulk Slayer requirements cannot be bypassed and level boundaries are exact`() {
        N11Fixture().use { f ->
            val n = npc(f, "Spiritual mage")
            every { f.skills.getMaxLevel(Skills.SLAYER) } returns 82
            every { f.skills.getCurrentLevel(Skills.SLAYER) } returns 82
            assertTrue(Combat.slayerLevelTooLow(f.player, n))
            every { f.skills.getMaxLevel(Skills.SLAYER) } returns 83
            every { f.skills.getCurrentLevel(Skills.SLAYER) } returns 83
            assertFalse(Combat.slayerLevelTooLow(f.player, n))
            every { f.skills.getMaxLevel(Skills.SLAYER) } returns 78
            assertFalse(Combat.slayerLevelTooLow(f.player, n)) // a temporary boost can unlock combat, not assignment
            assertEquals(39, SlayerEquipment.requiredLevel(npc(f, "Molanisk")))
            assertEquals(70, SlayerEquipment.requiredLevel(npc(f, "Kurask")))
        }
    }

    @Test fun `normal weapons cannot harm Kurask but leaf weapons and Magic Dart can`() {
        N11Fixture().use { f ->
            val n = npc(f, "Kurask")
            equip(f, EquipmentType.WEAPON, Items.ABYSSAL_WHIP, "Abyssal whip")
            assertFalse(SlayerEquipment.canDamage(f.player, n, CombatClass.MELEE))
            assertFalse(SlayerEquipment.canDamage(f.player, n, CombatClass.MAGIC, CombatSpell.FIRE_STRIKE.uniqueId))
            equip(f, EquipmentType.WEAPON, Items.LEAFBLADED_SWORD, "Leaf-bladed sword")
            assertTrue(SlayerEquipment.canDamage(f.player, n, CombatClass.MELEE))
            assertTrue(SlayerEquipment.canDamage(f.player, n, CombatClass.MAGIC, CombatSpell.MAGIC_DART.uniqueId))
        }
    }

    @Test fun `the final broad arrow still wounds Kurask but its snapshot cannot be reused next tick`() {
        N11Fixture().use { f ->
            val n = npc(f, "Kurask")
            equip(f, EquipmentType.WEAPON, Items.MAGIC_SHORTBOW, "Magic shortbow")
            f.equipment[EquipmentType.AMMO.id] = Item(Items.BROAD_ARROW)
            every { f.world.currentCycle } returns 100
            val ammo = gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.Fired(Item(Items.BROAD_ARROW), false)
            gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.consume(f.player, ammo)
            assertNull(f.equipment[EquipmentType.AMMO.id])
            assertTrue(SlayerEquipment.canDamage(f.player, n, CombatClass.RANGED))
            every { f.world.currentCycle } returns 101
            assertFalse(SlayerEquipment.canDamage(f.player, n, CombatClass.RANGED))
        }
    }

    @Test fun `salt and coolers are consumed too early and a completed finishing blow cannot consume twice`() {
        N11Fixture().use { f ->
            f.inventory.add(Items.BAG_OF_SALT, 2)
            val strong = npc(f, "Rockslug", 50)
            assertFalse(SlayerEquipment.finish(f.player, strong))
            assertEquals(1, f.inventory.getItemCount(Items.BAG_OF_SALT))
            val weak = npc(f, "Rockslug", 40)
            assertTrue(SlayerEquipment.finish(f.player, weak))
            assertFalse(SlayerEquipment.finish(f.player, weak))
            assertEquals(0, f.inventory.getItemCount(Items.BAG_OF_SALT))
            f.inventory.add(Items.ICE_COOLER, 2)
            assertFalse(SlayerEquipment.finish(f.player, npc(f, "Desert lizard", 50)))
            assertEquals(1, f.inventory.getItemCount(Items.ICE_COOLER))
            assertTrue(SlayerEquipment.finish(f.player, npc(f, "Desert lizard", 40)))
            assertEquals(0, f.inventory.getItemCount(Items.ICE_COOLER))
        }
    }

    @Test fun `automatic finishing requires its unlock and granite or brine weapons never one shot healthy monsters`() {
        N11Fixture().use { f ->
            f.inventory.add(Items.BAG_OF_SALT, 2)
            val slug = npc(f, "Rockslug", 50)
            assertFalse(SlayerEquipment.autoFinish(f.player, slug, 20))
            f.attrs[SlayerTaskTable.unlockKey("Slug Salter")] = true
            assertFalse(SlayerEquipment.autoFinish(f.player, slug, 10))
            assertTrue(SlayerEquipment.autoFinish(f.player, slug, 20))
            assertEquals(1, f.inventory.getItemCount(Items.BAG_OF_SALT))
            equip(f, EquipmentType.WEAPON, 100006, "Granite hammer")
            assertFalse(SlayerEquipment.autoFinish(f.player, npc(f, "Gargoyle", 1000), 1))
            assertTrue(SlayerEquipment.autoFinish(f.player, npc(f, "Gargoyle", 100), 10))
            equip(f, EquipmentType.WEAPON, 100007, "Brine sabre")
            assertFalse(SlayerEquipment.autoFinish(f.player, npc(f, "Rockslug", 200), 1))
            assertTrue(SlayerEquipment.autoFinish(f.player, npc(f, "Rockslug", 200), 200))
        }
    }

    @Test fun `fungicide consumes one spray charge and other players cannot steal a finishing blow`() {
        N11Fixture().use { f ->
            f.inventory.add(Items.FUNGICIDE_SPRAY_1, 1)
            assertTrue(SlayerEquipment.finish(f.player, npc(f, "Mutated zygomite", 80)))
            assertTrue(f.inventory.contains(Items.FUNGICIDE_SPRAY_0))
            assertFalse(SlayerEquipment.finish(f.player, npc(f, "Mutated zygomite", 80)))
            f.inventory.add(Items.BAG_OF_SALT, 1)
            val other = npc(f, "Rockslug", 40)
            every { other.damageMap.getMostDamage() } returns mockk(relaxed = true)
            assertFalse(SlayerEquipment.finish(f.player, other))
            assertEquals(1, f.inventory.getItemCount(Items.BAG_OF_SALT))
        }
    }
}
