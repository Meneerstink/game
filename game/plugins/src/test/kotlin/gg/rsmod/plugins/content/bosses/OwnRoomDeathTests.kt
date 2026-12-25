package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.kourend.catacombs.Skotizo
import gg.rsmod.plugins.content.areas.kourend.forthos.Sarachnis
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A death in the Hydra's, Skotizo's or Sarachnis' own room ends at the respawn point, not at the room's door: the floor before the Hydra's
 * lair burned the player a second time, which lost the items Orrvor had just stored (seen with a bot, 25-12-2026).
 */
class OwnRoomDeathTests {
    @Suppress("UNCHECKED_CAST")
    private fun sessions(owner: Any) = owner.javaClass.getDeclaredField("sessions").apply { isAccessible = true }.get(owner) as MutableMap<Player, Any>

    @Test
    fun `a death inside is reported once, a death elsewhere never`() {
        val player = mockk<Player>(relaxed = true)
        val rooms =
            listOf<Triple<Any, Any, () -> Boolean>>(
                Triple(AlchemicalHydra, mockk<AlchemicalHydra.Session>(relaxed = true), { AlchemicalHydra.died(player) }),
                Triple(Skotizo, mockk<Skotizo.Session>(relaxed = true), { Skotizo.died(player) }),
                Triple(Sarachnis, mockk<Sarachnis.Session>(relaxed = true), { Sarachnis.died(player) }),
            )
        for ((owner, session, died) in rooms) {
            assertFalse(died(), "no room: ${owner.javaClass.simpleName}")
            sessions(owner)[player] = session
            assertTrue(died(), "died inside: ${owner.javaClass.simpleName}")
            assertFalse(died(), "the room is gone: ${owner.javaClass.simpleName}")
        }
    }

    @Test
    fun `the respawn rule of the boss rooms asks all three`() {
        val rule = Paths.get("src/main/kotlin/gg/rsmod/plugins/content/bosses/boss_fights.plugin.kts").toFile().readText()
        listOf("AlchemicalHydra.died(player)", "Skotizo.died(player)", "Sarachnis.died(player)", "GodWarsPrivateChambers.died(player)").forEach { assertTrue(it in rule, it) }
    }
}
