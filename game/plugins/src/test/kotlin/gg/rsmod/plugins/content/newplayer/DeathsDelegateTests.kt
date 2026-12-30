package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.tools.importer.DeathsDelegateNpcTool
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.mechanics.deadman.NigelDialogue
import gg.rsmod.plugins.content.areas.deathsoffice.DeathDialogue
import gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import io.mockk.*
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        val task = mockk<QueueTask>()
        every { task.ctx } returns player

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
        // DELEGATE-TEKST-1812 (owner 19-12, voorstel B): the OSRS Deadman tutorial points, no sigil or rule list in minute one
        listOf("attack you", "guarded towns", "bank", "skull", "six seconds", "Nigel").forEach { assertTrue(it in text, it) }
        listOf("sigil", "Guardian Angel", "bots", "macros").forEach { assertFalse(it in text, it) }
        assertEquals(3, DeathsDelegate.RULES.size)
        assertTrue((all + DeathsDelegate.INTRO + DeathsDelegate.PLAYER_REPLY).all { it.length <= 130 })
    }

    @Test
    fun `the creator goes first and the delegate starts after Play or resumes on a later login`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content")
        val starter = File(src, "starter/starter_kit.plugin.kts").readText()
        val creator = File(src, "mechanics/identitykit/character_creator.plugin.kts").readText()
        val delegate = File(src, "newplayer/deaths_delegate.plugin.kts").readText()

        assertTrue("DeathsDelegate.PENDING] = true" in starter)
        assertTrue("CharacterCreatorRules.CREATOR_PENDING] = true" in starter)
        assertTrue("CharacterCreator.open(player, firstLogin = true)" in starter)
        assertTrue("DeathsDelegate.talk(this)" !in starter)

        val play = creator.substringAfter("component = Ui.CLICK_PLAY)").substringBefore("on_logout")
        assertInOrder(play, "CharacterCreator.play(player) ?: return@on_button", "CREATOR_PENDING] = false", "DeathsDelegate.talk(this)")
        assertInOrder(creator.substringAfter("on_login {"), "CREATOR_PENDING] != true", "CharacterCreator.open(player, firstLogin = true)")
        assertInOrder(delegate.substringAfter("on_login {"), "!DeathsDelegate.pending(player)", "CREATOR_PENDING] == true", "DeathsDelegate.talk(this)")
    }

    @Test
    fun `the delegate can still be spoken to and the office portal can send the player on`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content")
        val talkTo = File(src, "newplayer/deaths_delegate.plugin.kts").readText()
            .substringAfter("on_npc_option(DeathsDelegate.NPC, \"Talk-to\"").substringBefore("on_login {")
        assertTrue("DeathsDelegate.talk(this)" in talkTo)
        assertTrue("DeathsDelegate.sendOn(player)" in File(src, "areas/deathsoffice/deaths_office.plugin.kts").readText())
    }


    @Test
    fun `DELEGATE-FACE-AFSTAND the delegate stands right next to the new player's start tile`() {
        // Owner 18-12 'staan ze ver van hem weg': was 2 tiles (an empty tile between them).
        assertEquals(1, DeathsDelegate.START_TILE.getDistance(DeathsDelegate.NPC_TILE))
    }

    @Test
    fun `SPELER-20261227-6 Death and his Delegate stay seated when somebody talks to them`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content")
        for ((file, id) in listOf("newplayer/deaths_delegate.plugin.kts" to "DeathsDelegate.NPC,", "areas/deathsoffice/deaths_office.plugin.kts" to "DeathsOfficeArea.DEATH,")) {
            val spawn = File(src, file).readLines().first { it.startsWith("spawn_npc($id") }
            assertTrue("static = true" in spawn, spawn)
        }
    }

    @Test
    fun `DELEGATE-WEGKLIKKEN the welcome lock refuses walking, npcs, objects and Esc but allows logout`() {
        val lock = DeathsDelegate.WELCOME_LOCK
        assertFalse(lock.canMove())
        assertFalse(lock.canNpcInteract())
        assertFalse(lock.canInterfaceInteract())
        assertFalse(lock.canTeleport())
        assertTrue(lock.canLogout())
    }

    @Test
    fun `a new player is held and faced during the welcome, then sent to Nigel with the modern teleport`() = runBlocking {
        val player = mockk<Player>(relaxed = true)
        val npc = mockk<Npc>(relaxed = true)
        val attrs = AttributeMap()
        every { player.attr } returns attrs
        attrs[DeathsDelegate.PENDING] = true
        attrs[NEW_ACCOUNT_ATTR] = true
        var tile = DeathsDelegate.START_TILE
        every { player.tile } answers { tile }
        every { player.moveTo(any<Tile>()) } answers { tile = firstArg() }
        every { npc.tile } returns DeathsDelegate.NPC_TILE
        val task = mockk<QueueTask>()
        every { task.ctx } returns player
        coEvery { task.wait(any<Int>()) } just Runs

        mockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        mockkStatic("gg.rsmod.plugins.api.ext.PlayerExtKt")
        val welcomeLock = DeathsDelegate.WELCOME_LOCK // read before mockkObject: a mocked object returns a child mock for the getter
        mockkObject(DeathsDelegate, NigelDialogue, DmmStartLocation)
        try {
            every { DeathsDelegate.npcIn(player) } returns npc
            // The pets have their own test (MembershipTests); this mock player has no backpack, and another class may have opened them.
            every { DeathsDelegate.startersFor(any()) } returns emptyList()
            coEvery { task.chatNpc(*anyVararg(), npc = any(), facialExpression = any(), title = any(), wrap = any(), animationOverride = any()) } just Runs
            coEvery { task.chatPlayer(*anyVararg(), facialExpression = any(), title = any(), wrap = any()) } just Runs
            every { player.playSound(any(), any(), any(), any(), any()) } just Runs
            coEvery { NigelDialogue.greetNewPlayer(any()) } just Runs
            every { DmmStartLocation.open(any()) } just Runs

            DeathsDelegate.talk(task)

            val teleport = TeleportType.MODERN
            verifyOrder {
                player.lock = welcomeLock
                player.facePawn(npc)
                player.animate(teleport.animation)
                player.graphic(teleport.graphic!!)
                player.moveTo(NewPlayerConfig.current.firstLoginTile)
                player.animate(teleport.endAnimation!!)
                player.graphic(teleport.endGraphic!!)
                player.lock = LockState.NONE
            }
            // SPELER-20261227-6: his model looks at the arrival tile at rest; turning him to the player makes him look away.
            verify(exactly = 0) { npc.facePawn(any()) }
            coVerify(exactly = 1) { NigelDialogue.greetNewPlayer(task) }
            assertEquals(false, attrs[DeathsDelegate.PENDING])
        } finally {
            unmockkAll()
        }
    }

    @Test
    fun `NIGEL-FACE-SCHOENEN Nigel and the new player turn to each other for his greeting`() = runBlocking {
        val player = mockk<Player>(relaxed = true)
        val nigel = mockk<Npc>(relaxed = true)
        val task = mockk<QueueTask>()
        every { task.ctx } returns player
        mockkStatic("gg.rsmod.plugins.api.ext.QueueTaskExtKt")
        mockkObject(NigelDialogue)
        try {
            every { NigelDialogue.nearbyNigel(player, any()) } returns nigel
            coEvery { task.chatNpc(*anyVararg(), npc = any(), facialExpression = any(), title = any(), wrap = any(), animationOverride = any()) } just Runs
            NigelDialogue.greetNewPlayer(task)
            coVerifyOrder {
                player.facePawn(nigel)
                nigel.facePawn(player)
                task.chatNpc(*anyVararg(), npc = 15316, facialExpression = any(), title = any(), wrap = any(), animationOverride = any())
                nigel.resetFacePawn()
            }
        } finally {
            unmockkAll()
        }
    }

    private fun assertInOrder(source: String, vararg statements: String) {
        var start = 0
        for (statement in statements) {
            val index = source.indexOf(statement, start)
            assertTrue(index >= start, "Missing or out of order: $statement")
            start = index + statement.length
        }
    }
}
