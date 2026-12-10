package gg.rsmod.plugins.content.inter.friends

import gg.rsmod.game.tools.importer.FriendsChatTabOsrsTool
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CLAN-OF-FC-WEG: the server-written texts of the OSRS-style Friends Chat tab and the switched-off clan system. */
class FriendsChatTabTests {
    @Test
    fun `lootshare line shows the state only inside a channel`() {
        assertEquals("", FriendsChatTab.lootShareText(inChannel = false, loading = false, active = true))
        assertEquals("LootShare: Off", FriendsChatTab.lootShareText(inChannel = true, loading = false, active = false))
        assertEquals("<col=00ff00>LootShare: On", FriendsChatTab.lootShareText(inChannel = true, loading = false, active = true))
        assertTrue(FriendsChatTab.lootShareText(inChannel = true, loading = true, active = false).endsWith("Starting"))
        assertTrue(FriendsChatTab.lootShareText(inChannel = true, loading = true, active = true).endsWith("Stopping"))
    }

    @Test
    fun `the join label is the label of the new join stone`() {
        assertEquals(FriendsChatTabOsrsTool.JOIN + 10, FriendsChatTab.JOIN_LABEL)
    }

    @Test
    fun `every lootshare state change and every join and leave rewrites the tab`() {
        val loot = File("src/main/kotlin/gg/rsmod/plugins/content/inter/friends/LootShare.kt").readText()
        assertEquals(3, Regex("FriendsChatTab\\.show\\(player\\)").findAll(loot).count(), "disable, toggle start, toggle end")
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/inter/friends/friends_chat.plugin.kts").readText()
        assertTrue("friendsChatJoined = { p -> FriendsChatTab.show(p) }" in plugin)
        assertTrue("friendsChatLeft = { p -> LootShare.disable(p) }" in plugin, "leave -> disable -> show")
    }

    @Test
    fun `the clan system is off and the clan tab is never opened`() {
        assertEquals(false, gg.rsmod.plugins.content.mechanics.clan.Clans.ENABLED)
        // TAB-SUMMONING-CLANCHAT (10-12): the old clan pane 215 / 101 holds Account Management; 1110 is never opened.
        val panes = gg.rsmod.plugins.api.InterfaceDestination.values
        assertTrue(panes.none { it.interfaceId == 1110 }, "clan tab 1110 not mounted")
        assertEquals(gg.rsmod.game.tools.importer.AccountLogoutInterfaces.ACCOUNT, panes.single { it.fixedChildId == 215 }.interfaceId)
        val clanWars = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/clan/clan_wars_full.plugin.kts").readText()
        assertTrue("Clans.clanOf" !in clanWars, "Clan Wars teams are Friends Chat channels")
    }
}
