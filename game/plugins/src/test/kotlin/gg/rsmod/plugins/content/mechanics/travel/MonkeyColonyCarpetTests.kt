package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonkeyColonyCarpetTests {
    @Test
    fun `the colony spawn advertises Travel through its visible form`() {
        val definitions = RealMapWorld.world.definitions
        val spawn = definitions.get(NpcDef::class.java, 13237)
        val merchant = definitions.get(NpcDef::class.java, MonkeyColonyCarpet.MERCHANT)

        assertTrue(MonkeyColonyCarpet.MERCHANT in requireNotNull(spawn.transforms))
        assertEquals("Travel", merchant.options[2])
    }

    @Test
    fun `Do No Evil unlocks both outbound destinations`() {
        val player = mockk<Player>()
        mockkObject(QuestStatus)
        try {
            every { QuestStatus.isCompleted(player, "Do No Evil") } returns false
            assertTrue(MonkeyColonyCarpet.destinations(player).isEmpty())

            every { QuestStatus.isCompleted(player, "Do No Evil") } returns true
            assertEquals(
                listOf(MonkeyColonyCarpet.Destination.SHANTAY_PASS, MonkeyColonyCarpet.Destination.SOUTH_POLLNIVNEACH),
                MonkeyColonyCarpet.destinations(player),
            )
        } finally {
            unmockkObject(QuestStatus)
        }
    }
}
