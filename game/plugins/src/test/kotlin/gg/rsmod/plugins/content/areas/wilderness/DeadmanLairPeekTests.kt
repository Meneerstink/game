package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertTrue

class DeadmanLairPeekTests {
    @Test
    fun `every lair refuses both clicks without checking kill counts or revealing occupants`() {
        N11Fixture().use { f ->
            val lairs = WildernessLairs.LAIRS.map { it.entrance } +
                listOf(WildernessLairs.SILK_CHASM_ENTRANCE, WildernessLairs.WEB_CHASM_ENTRANCE)
            every { f.definitions.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()) }
            every { f.definitions.get(ObjectDef::class.java, any()) } answers {
                val id = secondArg<Int>()
                ObjectDef(id).apply {
                    when (id) {
                        Objs.PASSAGE_38811 -> {
                            options[0] = "Go-through"
                            options[1] = "Peek-in"
                        }
                        in lairs -> {
                            options[0] = if (id == WildernessLairs.VETION_REST_ENTRANCE) "Jump-down" else "Enter"
                            options[1] = "Peek"
                            options[2] = "Check-fee"
                        }
                        else -> {
                            options[0] = "Exit"
                            options[1] = "Enter"
                            options[2] = "Check-fee"
                            options[3] = "Go-through"
                            options[4] = "Climb-up"
                        }
                    }
                }
            }
            f.load("areas.wilderness.Corporeal_beast_lair_plugin")
            f.load("areas.wilderness.bosses.Boss_lairs_plugin")
            f.load("areas.wilderness.bosses.Venenatis_plugin")
            val allEntrances = lairs + Objs.PASSAGE_38811
            for (id in allEntrances) {
                repeat(2) { assertTrue(f.repo.executeObject(f.player, id, 2), "Peek binding for loc $id") }
            }
            verify(exactly = allEntrances.size * 2) { f.player.write(match<Message> { it is MessageGameMessage }) }
            verify(exactly = allEntrances.size * 2) {
                f.player.write(match<Message> { it is MessageGameMessage && it.message == WildernessLairs.DEADMAN_PEEK_MESSAGE })
            }
            verify(exactly = 0) { f.player.getNpcKillCount(any()) }
            verify(exactly = 0) { f.world.players }
        }
    }
}
