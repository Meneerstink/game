package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.combat.formula.TargetModifiers
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.*
import kotlin.test.*

class SlayerHeadBonusTests {
    @Test fun `coloured helmets and future imported imbued masks use the same task gates as the native helmet`() {
        N11Fixture().use { f ->
            val npc = mockk<Npc>(relaxed = true)
            every { npc.id } returns 1
            every { npc.def } returns NpcDef(1).apply { name = "Chicken" }
            every { npc.combatDef } returns NpcCombatDef.DEFAULT.copy(slayerAssignment = SlayerAssignment.BIRD)
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.BIRD.identifier
            f.attrs[SLAYER_AMOUNT] = 3
            f.def(100009).name = "Black mask (10) (i)"
            f.equipment[EquipmentType.HEAD.id] = Item(100009)
            assertEquals(7.0 / 6.0, TargetModifiers.equipmentMultiplier(f.player, npc))
            assertEquals(1.15, TargetModifiers.imbuedBoost(f.player, npc, magic = true))
            assertEquals(1.15, TargetModifiers.imbuedBoost(f.player, npc, magic = false))
            f.def(100009).name = "Red slayer helmet"
            assertEquals(7.0 / 6.0, TargetModifiers.equipmentMultiplier(f.player, npc))
            assertEquals(1.0, TargetModifiers.imbuedBoost(f.player, npc, magic = true))
            f.def(100009).name = "Red slayer helmet (i)"
            assertEquals(1.15, TargetModifiers.imbuedBoost(f.player, npc, magic = true))
            f.attrs[SLAYER_AMOUNT] = 0
            assertEquals(1.0, TargetModifiers.equipmentMultiplier(f.player, npc))
            assertEquals(1.0, TargetModifiers.imbuedBoost(f.player, npc, magic = true))
        }
    }
}
