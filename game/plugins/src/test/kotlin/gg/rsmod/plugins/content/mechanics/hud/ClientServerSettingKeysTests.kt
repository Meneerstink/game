package gg.rsmod.plugins.content.mechanics.hud

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 06-12 nachtrun (blok 4): the client's 78 Plugins pages had three XP tracker settings the server did not know, so every change
 * came back as "hud: 'xptracker.onScreenDisplayModeBottom' cannot be ..." and was never saved. Every setting a client page offers
 * (RspsHudConfig: bool/choice/colour/integer/... (plugin, "key", ...)) must be a server setting or a mirrored key.
 */
class ClientServerSettingKeysTests {
    private val client = File(System.getProperty("rsps.clientSrc", "C:/RSPS/2011scape-client/2011scape-client"), "runescape/src/main/java/RspsHudConfig.java")

    @Test
    fun `every setting on a client plugin page is known to the server`() {
        if (!client.isFile) return // the client repository is not on this machine
        val known = ClientHudConfig.SETTINGS.map { it.key }.toSet()
        val plugin = HashMap<String, String>()
        val missing = ArrayList<String>()
        val decl = Regex("""String\s+(\w+)\s*=\s*"(\w+)"""")
        val ref = Regex("""String\s+(\w+)\s*=\s*(Rsps\w+)\.PLUGIN\s*;""")
        val constant = Regex("""PLUGIN\s*=\s*"(\w+)"""")
        val call = Regex("""\b(bool|choice|colour|optionalColour|integer)\(\s*(\w+)\s*,\s*"(\w+)"\s*,""")
        client.readLines().forEach { line ->
            decl.find(line)?.let { plugin[it.groupValues[1]] = it.groupValues[2] }
            // 06-12: 'String ic = RspsItemCharges.PLUGIN;' - the plugin name is that class's PLUGIN constant (missed before, so the
            // Item Charges notification/infobox and Slayer weakness keys were refused by the server unnoticed).
            ref.find(line)?.let { m ->
                val source = File(client.parentFile, "${m.groupValues[2]}.java")
                if (source.isFile) constant.find(source.readText())?.let { plugin[m.groupValues[1]] = it.groupValues[1] }
            }
            call.find(line)?.let { m ->
                val owner = plugin[m.groupValues[2]] ?: return@let
                val key = "$owner.${m.groupValues[3]}"
                if (key !in known && !ClientHudConfig.mirrored(key)) missing += key
            }
        }
        assertTrue(missing.isEmpty(), "client settings the server refuses: $missing")
    }

    /** RUNELITE-PLUGINS-12/55: a plugin the server has off by default is off in the client's defaults too (resetToDefaults). */
    @Test
    fun `plugins off by default on the server are off by default in the client`() {
        if (!client.isFile) return
        val text = client.readText()
        val clientOff = Regex("""values\.put\("(\w+)\.enabled",\s*"false"\)""").findAll(text).map { it.groupValues[1] }.toSet()
        val serverOff =
            ClientHudConfig.SETTINGS.filter { it.key.endsWith(".enabled") && it.default == "false" }.map { it.key.removeSuffix(".enabled") }
                .filter { it != "pkhotkeys" && it != "gearswitcher" } // staff-only, the client switches them by rank
        val missing = serverOff.filter { it !in clientOff }
        assertTrue(missing.isEmpty(), "off on the server, on in the client defaults: $missing")
    }
}
