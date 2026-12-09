package gg.rsmod.plugins.content.skills.thieving.pickpocketing

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeadmanPickpocketTests {
    @Test
    fun `the guarded edge blocks pickpocket before checking levels or applying any effects`() {
        N11Fixture().use { f ->
            val npc = mockk<Npc>()
            every { f.player.tile } returns Tile(3174, 3420)
            every { f.skills.getCurrentLevel(Skills.THIEVING) } returns 0
            f.player.queue { Pickpocketing.pickpocket(this, npc, PickpocketTarget.ManWoman) }
            f.queues.cycle()

            verify(exactly = 1) { f.player.write(match<Message> { it is MessageGameMessage && it.message == Pickpocketing.GUARDED_MESSAGE }) }
            verify(exactly = 0) { f.skills.getCurrentLevel(Skills.THIEVING) }
            verify(exactly = 0) { f.player.animate(any(), any(), any(), any()) }
            assertEquals(28, f.inventory.freeSlotCount)
        }
    }

    @Test
    fun `the tile just outside the Varrock gate uses the ordinary Thieving requirements`() {
        N11Fixture().use { f ->
            every { f.player.tile } returns Tile(3173, 3420)
            every { f.skills.getCurrentLevel(Skills.THIEVING) } returns 0
            f.player.queue { Pickpocketing.pickpocket(this, mockk<Npc>(), PickpocketTarget.ManWoman) }
            f.queues.cycle()

            verify(exactly = 1) {
                f.player.write(match<Message> { it is MessageGameMessage && it.message == "You need a Thieving level of 1 to do that." })
            }
        }
    }

    @Test
    fun `the separate Master Fisher option uses the same guarded area refusal`() {
        N11Fixture().use { f ->
            every { f.definitions.get(NpcDef::class.java, Npcs.MASTER_FISHER) } returns
                NpcDef(Npcs.MASTER_FISHER).apply {
                    options[0] = "Talk-to"
                    options[1] = "Pickpocket"
                }
            f.load("areas.kandarin.Master_fisher_plugin")
            every { f.player.tile } returns Tile(3174, 3420)

            assertTrue(f.repo.executeNpc(f.player, Npcs.MASTER_FISHER, 2))
            f.queues.cycle()
            verify(exactly = 1) { f.player.write(match<Message> { it is MessageGameMessage && it.message == Pickpocketing.GUARDED_MESSAGE }) }
        }
    }

    @Test
    fun `quest key pickpockets (Sigmund, Zealot) stay possible in guarded areas so the quests can be finished`() {
        // DMM-OSRS-GELIJK 32 (keuze agent 09-12, eigenaar nakijken): Sigmund stands in guarded Lumbridge Castle and only gives
        // The Lost Tribe's key - no Thieving loot or XP; blocking him would make the quest impossible for new accounts.
        val plugin = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/quests/foundation/extra/extra_quests.plugin.kts").readText()
        assertTrue("SIGMUND_2082, \"Pickpocket\"" in plugin && "ZEALOT, \"Pickpocket\"" in plugin)
        assertTrue("blockedByGuards" !in plugin)
    }
}
