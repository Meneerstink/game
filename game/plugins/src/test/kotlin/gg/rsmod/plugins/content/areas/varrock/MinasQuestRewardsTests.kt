package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.areas.varrock.MinasQuestRewards.Claim
import gg.rsmod.plugins.content.areas.varrock.MinasQuestRewards.Report
import gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests
import gg.rsmod.plugins.content.quests.foundation.bracket.ShieldOfArrav
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

class MinasQuestRewardsTests {
    private val definitions = mockk<DefinitionSet>().also {
        every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
    }
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val varps = VarpSet(setOf(VarrockMuseum.KUDOS_VARP, Varps.SHIELD_OF_ARRAV_PROGRESS_1, Varps.SHIELD_OF_ARRAV_PROGRESS_2))
    private val player = mockk<Player>(relaxed = true).also {
        every { it.attr } returns AttributeMap().apply { set(BracketQuests.TEST_OPEN, mutableSetOf(ShieldOfArrav.slot)) }
        every { it.inventory } returns inventory
        every { it.varps } returns varps
    }

    @Test
    fun `unfinished quest and full inventory leave the reward available for a later claim`() {
        val report = Report.SHIELD_OF_ARRAV
        assertEquals(Claim.UNAVAILABLE, MinasQuestRewards.claim(player, report))

        varps.setState(Varps.SHIELD_OF_ARRAV_PROGRESS_1, 7)
        repeat(28) { inventory.add(Items.CABBAGE) }
        assertEquals(Claim.INVENTORY_FULL, MinasQuestRewards.claim(player, report))
        assertEquals(0, varps.getState(VarrockMuseum.KUDOS_VARP))
        assertEquals(0, inventory.getItemCount(Items.ANTIQUE_LAMP_11186))
        assertEquals(1, inventory.remove(Items.CABBAGE).completed)
        assertEquals(Claim.AWARDED, MinasQuestRewards.claim(player, report))
        assertEquals(Claim.UNAVAILABLE, MinasQuestRewards.claim(player, report))
        assertEquals(1, inventory.getItemCount(Items.ANTIQUE_LAMP_11186))
        assertEquals(5, varps.getState(VarrockMuseum.KUDOS_VARP))
    }

    @Test
    fun `saved report prevents a second lamp after login while another quest can still earn kudos`() {
        varps.setState(Varps.SHIELD_OF_ARRAV_PROGRESS_1, 7)
        varps.setState(VarrockMuseum.KUDOS_VARP, 10)
        assertEquals(Claim.AWARDED, MinasQuestRewards.claim(player, Report.SHIELD_OF_ARRAV))
        val reloaded = AttributeMap()
        player.attr.toPersistentMap().forEach { (key, value) -> reloaded[AttributeKey<Any>(key)] = value }
        every { player.attr } returns reloaded
        assertEquals(Claim.UNAVAILABLE, MinasQuestRewards.claim(player, Report.SHIELD_OF_ARRAV))
        assertEquals(Claim.AWARDED, MinasQuestRewards.claim(player, Report.RUNE_MYSTERIES))
        assertEquals(Claim.UNAVAILABLE, MinasQuestRewards.claim(player, Report.RUNE_MYSTERIES))
        assertEquals(1, inventory.getItemCount(Items.ANTIQUE_LAMP_11186))
        assertEquals(20, varps.getState(VarrockMuseum.KUDOS_VARP))
    }
}
