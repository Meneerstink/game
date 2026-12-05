package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * PKHOTKEYS-NIET-BEWAARD (28-11 lancering soort 17, lancering/hudkeys.py): the Bruine Bonen Technologia page (pkhotkeys.* and the
 * Gear Switcher's gearswitcher.* keys) was never saved: the server knew none of its keys, 'hud set' answered "cannot be" and every
 * login brought the defaults back. The keys are now mirrored: stored as the client sends them and pushed back at login; only what
 * the account stored is pushed, so the client's own defaults are never overwritten. pkhotkeys.allow* stays server-only.
 */
class PkHotkeysSavedTests {
    private fun player(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        return player
    }

    private fun pushed(block: () -> Unit): Map<String, String> {
        val sent = mutableListOf<String>()
        ClientHud.observer = { _, payload -> sent += payload }
        try {
            block()
        } finally {
            ClientHud.observer = null
        }
        return sent.filter { it.startsWith("cfg|") }.flatMap { it.removePrefix("cfg|").split(';') }.filter { '=' in it }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
    }

    @AfterTest
    fun clear() {
        ClientHud.observer = null
    }

    @Test
    fun `pk hotkey binds and switches are saved and come back at login`() {
        val player = player()
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.bind.vengeanceKey", "CTRL+SHIFT+F10"))
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.bind.script3Key", "NONE"))
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.showTargetBox", "false"))
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.targetBoxColour", "ff00ff"))
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.hudLowHp", "35"))
        assertTrue(ClientHudConfig.set(player, "gearswitcher.enabled", "true"))
        val values = pushed { ClientHudConfig.login(player) }
        assertEquals("CTRL+SHIFT+F10", values["pkhotkeys.bind.vengeanceKey"])
        assertEquals("NONE", values["pkhotkeys.bind.script3Key"])
        assertEquals("false", values["pkhotkeys.showTargetBox"])
        assertEquals("ff00ff", values["pkhotkeys.targetBoxColour"])
        assertEquals("35", values["pkhotkeys.hudLowHp"])
        assertEquals("true", values["gearswitcher.enabled"])
        // The other plugins are pushed as before.
        assertEquals("true", values["boosts.enabled"])
    }

    @Test
    fun `a pk key the account never set is not pushed - the client keeps its own default`() {
        val values = pushed { ClientHudConfig.login(player()) }
        assertTrue(values.keys.none { it.startsWith("pkhotkeys.") || it.startsWith("gearswitcher.") }, values.keys.filter { it.startsWith("pk") }.toString())
    }

    @Test
    fun `changing a key again keeps one value`() {
        val player = player()
        ClientHudConfig.set(player, "pkhotkeys.bind.eatKey", "SHIFT+F10")
        ClientHudConfig.set(player, "pkhotkeys.bind.eatKey", "F5")
        assertEquals("F5", ClientHudConfig.get(player, "pkhotkeys.bind.eatKey"))
        assertEquals("F5", pushed { ClientHudConfig.push(player) }["pkhotkeys.bind.eatKey"])
    }

    @Test
    fun `server-only switches, foreign prefixes and unsafe values are refused`() {
        val player = player()
        assertFalse(ClientHudConfig.set(player, "pkhotkeys.allowCombatHints", "true"), "allow* is the owner's switch")
        assertFalse(ClientHudConfig.set(player, "staff.godmode", "true"))
        assertFalse(ClientHudConfig.set(player, "pkhotkeys.bind.eatKey", "a;b=c"), "separators would break the save")
        assertFalse(ClientHudConfig.set(player, "pkhotkeys.bind.eatKey", "x".repeat(41)))
        assertFalse(ClientHudConfig.set(player, "pkhotkeys.bad key", "F5"))
        assertTrue(pushed { ClientHudConfig.push(player) }.keys.none { it.startsWith("pkhotkeys.") || it.startsWith("staff.") })
    }

    @Test
    fun `at most MAX_MIRRORED keys per account`() {
        val player = player()
        repeat(ClientHudConfig.MAX_MIRRORED) { assertTrue(ClientHudConfig.set(player, "pkhotkeys.k$it", "1")) }
        assertFalse(ClientHudConfig.set(player, "pkhotkeys.oneMore", "1"))
        assertTrue(ClientHudConfig.set(player, "pkhotkeys.k0", "2"), "an existing key can still change")
    }

    @Test
    fun `reset of the plugin or of everything drops the pk keys`() {
        val player = player()
        ClientHudConfig.set(player, "pkhotkeys.bind.eatKey", "F5")
        ClientHudConfig.reset(player, "pkhotkeys")
        assertEquals("", ClientHudConfig.get(player, "pkhotkeys.bind.eatKey"))
        ClientHudConfig.set(player, "gearswitcher.enabled", "true")
        ClientHudConfig.reset(player)
        assertEquals("", ClientHudConfig.get(player, "gearswitcher.enabled"))
    }
}
