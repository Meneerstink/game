package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.CONSECUTIVE_SLAYER_TASKS
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RUNELITE-PLUGINS-12/30: the server half of RuneLite's Slayer plugin. `slay|<left>|<start>|<points>|<streak>|<name>`, the start
 * amount (RuneLite "Start:") is the highest count seen for this task and is forgotten when the task ends.
 */
class SlayerHudTests {

    private fun player(): Player {
        val attr = AttributeMap()
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns attr
        every { player.getSlayerPointsCount() } returns 120
        return player
    }

    @Test
    fun `no task sends the empty task`() {
        assertEquals("slay|0|0|0|0|", SlayerHud.payload(player()))
    }

    @Test
    fun `a task sends left, start, points, streak and the task name`() {
        val p = player()
        p.attr[SLAYER_ASSIGNMENT] = "Abyssal Demons"
        p.attr[SLAYER_AMOUNT] = 140
        p.attr[CONSECUTIVE_SLAYER_TASKS] = 7
        assertEquals("slay|140|140|120|7|Abyssal Demons", SlayerHud.payload(p))
        p.attr[SLAYER_AMOUNT] = 139
        assertEquals("slay|139|140|120|7|Abyssal Demons", SlayerHud.payload(p), "start stays at the first count")
        p.attr.remove(SLAYER_AMOUNT)
        assertEquals("slay|0|0|0|0|", SlayerHud.payload(p))
        p.attr[SLAYER_AMOUNT] = 20
        assertEquals("slay|20|20|120|7|Abyssal Demons", SlayerHud.payload(p), "a new task starts a new start amount")
    }

    @Test
    fun `Slayer is in the plugin list, on by default`() {
        assertTrue("slayer" in ClientHudConfig.PLUGINS)
        assertTrue(ClientHudConfig.SETTINGS.any { it.key == "slayer.targetColor" })
    }

    @Test
    fun `RUNELITE-PLUGINS-12-54 !task answers like RuneLite taskLookup and only for the command`() {
        // RuneLite SlayerPlugin.taskLookup: "Slayer Task: <task>: <killed>/<initial> killed" ("<n> left" when killed < 0).
        assertEquals("Slayer Task: Cows: 5/20 killed", SlayerHud.taskAnswer("Cows", 15, 20))
        assertEquals("Slayer Task: Cows: 0/20 killed", SlayerHud.taskAnswer("Cows", 20, 20))
        assertEquals(null, SlayerHud.taskCommand(player(), "hello"), "other chat stays as typed")
        assertEquals(null, SlayerHud.taskCommand(player(), "!task"), "no task: the line stays '!task' (donor returns without an answer)")
        assertTrue(ClientHudConfig.SETTINGS.any { it.key == "slayer.taskCommand" }, "SlayerConfig taskCommand, on by default")
        val src = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/hud/slayer_task_command.plugin.kts").readText()
        assertTrue("world.socialHooks.publicChatRewrite = { player, text -> SlayerHud.taskCommand(player, text) }" in src)
        val handler = java.io.File("../src/main/kotlin/gg/rsmod/game/message/handler/MessagePublicHandler.kt").readText()
        assertTrue("world.socialHooks.publicChatRewrite?.invoke(client as Player, unpacked) ?: formatSentence(unpacked)" in handler)
    }
}
