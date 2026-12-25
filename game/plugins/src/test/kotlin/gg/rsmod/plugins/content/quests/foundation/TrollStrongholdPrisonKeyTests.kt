package gg.rsmod.plugins.content.quests.foundation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.TrollStronghold
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/** TROLL-PRISONKEY-1712: a lost prison key comes back from any Troll General while the prison step runs. */
class TrollStrongholdPrisonKeyTests {
    private val attributes = AttributeMap()
    private val world = mockk<World>(relaxed = true)
    private val player = mockk<Player>(relaxed = true)
    private val dropped = slot<GroundItem>()

    init {
        attributes[NEW_ACCOUNT_ATTR] = true
        attributes[QuestChoices.COHORT] = QuestChoices.CHOICE
        // The quest is a bracket quest: open it as ::p48 reset does, so its own stage counts (not the bracket completion).
        attributes[gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests.TEST_OPEN] = mutableSetOf(TrollStronghold.slot)
        every { world.definitions } returns DEFINITIONS
        every { world.spawn(capture(dropped)) } returns Unit
        every { player.world } returns world
        every { player.attr } returns attributes
        every { player.varps } returns VarpSet((0..8000).toSet())
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.bank } returns ItemContainer(DEFINITIONS, BANK_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
    }

    private fun general(id: Int = Npcs.TROLL_GENERAL_1116, owner: Player? = null): Npc {
        val npc = mockk<Npc>(relaxed = true)
        every { npc.id } returns id
        every { npc.owner } returns owner
        every { npc.tile } returns Tile(2850, 10090, 1)
        return npc
    }

    @Test
    fun `in the prison step a Troll General drops a new prison key for its killer`() {
        TrollStronghold.setStage(player, 3)
        assertEquals(3, TrollStronghold.stage(player))
        assertEquals(false, TrollStronghold.isFinished(player))
        TrollStronghold.generalKilled(player, general())
        verify(exactly = 1) { world.spawn(any<GroundItem>()) }
        assertEquals(Items.PRISON_KEY, dropped.captured.item)
        assertEquals(1, dropped.captured.amount)
        assertEquals(Tile(2850, 10090, 1), dropped.captured.tile)
    }

    @Test
    fun `no key while one is held or banked, after the door was unlocked, outside the prison step or from the quest foe`() {
        TrollStronghold.setStage(player, 3)
        player.inventory.add(Items.PRISON_KEY, 1)
        TrollStronghold.generalKilled(player, general())
        player.inventory.remove(Items.PRISON_KEY)
        player.bank.add(Items.PRISON_KEY, 1)
        TrollStronghold.generalKilled(player, general())
        player.bank.remove(Items.PRISON_KEY)
        TrollStronghold.generalKilled(player, general(Npcs.TROLL_GENERAL, owner = player))
        TrollStronghold.generalKilled(player, general(Npcs.DAD))
        attributes[TrollStronghold.PRISON_UNLOCKED] = true
        TrollStronghold.generalKilled(player, general())
        attributes.remove(TrollStronghold.PRISON_UNLOCKED)
        TrollStronghold.setStage(player, 2)
        TrollStronghold.generalKilled(player, general())
        verify(exactly = 0) { world.spawn(any<GroundItem>()) }
    }

    @Test
    fun `both prisoners free is the end of the prison step, also for an account that was stuck on it`() {
        TrollStronghold.setStage(player, 3)
        attributes[TrollStronghold.EADGAR_FREED] = true
        assertEquals(false, TrollStronghold.finishPrison(player))
        assertEquals(3, TrollStronghold.stage(player))
        attributes[TrollStronghold.GODRIC_FREED] = true
        assertEquals(true, TrollStronghold.finishPrison(player))
        assertEquals(4, TrollStronghold.stage(player))
        assertEquals(false, TrollStronghold.finishPrison(player))
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @JvmStatic
        @BeforeClass
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
