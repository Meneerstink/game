package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.tools.importer.DeathsDelegateNpcTool
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.content.areas.deathsoffice.DeathDialogue
import gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import io.mockk.*
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** INTRO-NIEUW/07-08: Death's Delegate welcomes a brand-new character in Death's Office and sends it next to Nigel. */
class DeathsDelegateTests {
    @Test
    fun `returning players get a greeting and can still use the office portal`() = runBlocking {
        val player = mockk<Player>(relaxed = true)
        val attrs = AttributeMap()
        every { player.attr } returns attrs
        // A legacy save can still contain both old introduction flags.
        attrs[DeathsDelegate.PENDING] = true
        attrs[CharacterCreatorRules.CREATOR_PENDING] = true
        val task = QueueTask(player, TaskPriority.STANDARD)

        mockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        try {
            coEvery { task.chatNpc("Greetings, mortal.", npc = DeathsDelegate.NPC) } just Runs
            DeathsDelegate.talk(task)
            coVerify(exactly = 1) { task.chatNpc("Greetings, mortal.", npc = DeathsDelegate.NPC) }
            verify(exactly = 0) { player.moveTo(any<Tile>()) }
            assertEquals(true, attrs[DeathsDelegate.PENDING])
            assertEquals(true, attrs[CharacterCreatorRules.CREATOR_PENDING])
            assertTrue(!DeathsDelegate.pending(player) && DeathDialogue.mayLeave(player))
        } finally {
            unmockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        }
    }

    @Test
    fun `the delegate npc is the one the cache tool writes, a small Death`() {
        assertEquals(DeathsDelegateNpcTool.NPC_ID, DeathsDelegate.NPC)
        assertEquals("Death's Delegate", DeathsDelegateNpcTool.NAME)
        assertTrue(DeathsDelegateNpcTool.SCALE < 128)
    }

    @Test
    fun `a new character starts in the office next to the delegate and ends in guarded Lumbridge`() {
        assertTrue(DeathsOfficeArea.inOffice(DeathsDelegate.START_TILE))
        assertTrue(DeathsOfficeArea.inOffice(DeathsDelegate.NPC_TILE))
        assertTrue(DeathsDelegate.START_TILE.getDistance(DeathsDelegate.NPC_TILE) <= 2)
        assertEquals("Lumbridge", GuardedZones.zoneAt(NewPlayerConfig.FIRST_LOGIN_TILE)?.name)
    }

    @Test
    fun `the rules are short chatbox lines about our Deadman rules`() {
        val all = DeathsDelegate.RULES + DeathsDelegate.FAREWELL
        assertTrue(all.all { it.length <= 130 }, all.filter { it.length > 130 }.toString())
        val text = all.joinToString(" ")
        listOf("Guardian Angel", "bank", "bots", "safe zones", "Nigel").forEach { assertTrue(it in text, it) }
    }

    @Test
    fun `the welcome starts after Play, resumes while pending, and is left by the portal`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content")
        val play = File(src, "mechanics/identitykit/character_creator.plugin.kts").readText()
            .substringAfter("on_button(interfaceId = Ui.INTERFACE, component = Ui.CLICK_PLAY)")
        assertTrue("DeathsDelegate.talk(this)" in play)
        assertTrue("DeathsDelegate.pending(player)" in File(src, "newplayer/deaths_delegate.plugin.kts").readText())
        assertTrue("DeathsDelegate.sendOn(player)" in File(src, "areas/deathsoffice/deaths_office.plugin.kts").readText())
    }
}
