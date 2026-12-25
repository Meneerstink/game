package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.ShiloVillage
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 25-12: Mosol Rei gives a lost wampum belt again (untradeable in data/cfg/items.yml). */
class QuestStartItemTests {
    private val definitions = mockk<DefinitionSet>().also {
        every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        every { it.getNullable(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
    }
    private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
    private val player = mockk<Player>(relaxed = true).also {
        every { it.world } returns world
        every { it.inventory } returns ItemContainer(definitions, INVENTORY_KEY)
        every { it.bank } returns ItemContainer(definitions, BANK_KEY)
        every { it.equipment } returns ItemContainer(definitions, EQUIPMENT_KEY)
    }

    private fun lost(stage: Int, npc: Int = Npcs.MOSOL_REI) = FoundationQuests.lostItems(player, ShiloVillage, stage, npc).map { it.first }

    @Test
    fun `a lost wampum belt comes back from Mosol Rei until Trufitus has it`() {
        assertEquals(listOf(Items.WAMPUM_BELT), lost(1))
        assertEquals(emptyList(), lost(2))
        assertEquals(emptyList(), lost(1, Npcs.TRUFITUS))
    }

    @Test
    fun `no second belt while one is carried or banked`() {
        player.inventory.add(Items.WAMPUM_BELT, 1)
        assertEquals(emptyList(), lost(1))
        player.inventory.remove(Items.WAMPUM_BELT)
        player.bank.add(Items.WAMPUM_BELT, 1)
        assertEquals(emptyList(), lost(1))
    }
}
