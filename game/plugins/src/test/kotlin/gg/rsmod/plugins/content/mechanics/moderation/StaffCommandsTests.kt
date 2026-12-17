package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.tools.importer.StaffCommandsInterfaceImportTool
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Owner 2026-10-10: the staff command list (::commands) - every command documented, ranks right, filtered by the viewer's rank. */
class StaffCommandsTests {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "data/cfg/commands.yml").exists() }
    private val texts = StaffCommands.loadTexts(File(root, "data/cfg/commands.yml"))
    private val sources = File(root, "game/plugins/src/main/kotlin")

    /** Literal on_command("name"[, Privilege.X_POWER]) bindings in the plugin sources, name -> power (null = everyone). */
    private fun literalBindings(): Map<String, String?> {
        val re = Regex("""on_command\(\s*"([^"]+)"(?:\s*,\s*(?:gg\.rsmod\.game\.model\.priv\.)?Privilege\.([A-Z_]+))?""")
        val out = mutableMapOf<String, String?>()
        sources.walkTopDown().filter { it.extension == "kts" || it.extension == "kt" }.forEach { f ->
            re.findAll(f.readText()).forEach { m ->
                val power =
                    when (m.groupValues[2]) {
                        "" -> null
                        "MOD_POWER" -> Privilege.MOD_POWER
                        "ADMIN_POWER" -> Privilege.ADMIN_POWER
                        "DEV_POWER" -> Privilege.DEV_POWER
                        else -> Privilege.OWNER_POWER
                    }
                out[m.groupValues[1].lowercase()] = power
            }
        }
        return out
    }

    @Test
    fun `every literal command has a description and the rank the code requires`() {
        val bindings = literalBindings()
        assertTrue(bindings.size > 200, "found ${bindings.size} bindings")
        val missing = bindings.keys.filter { it !in texts }
        assertTrue(missing.isEmpty(), "commands without an entry in data/cfg/commands.yml: $missing")
        val yamlRank =
            File(root, "data/cfg/commands.yml").readLines().zipWithNext().filter { it.first.startsWith("- name:") }
                .associate { (a, b) -> a.substringAfter(':').trim() to b.substringAfter(':').trim() }
        val wrong =
            bindings.mapNotNull { (name, power) ->
                val expected = StaffCommands.rankOfPower(power).name.lowercase()
                val documented = yamlRank[name] ?: return@mapNotNull null
                if (documented != expected) "$name: code $expected, file $documented" else null
            }
        assertTrue(wrong.isEmpty(), "ranks in commands.yml differ from the code: $wrong")
    }

    @Test
    fun `only admins can ban and jail`() {
        val bindings = literalBindings()
        listOf("mute", "unmute", "kick", "teleto", "teletome", "linked").forEach {
            assertEquals(Privilege.MOD_POWER, bindings[it], it)
        }
        listOf("home", "helios", "crown", "teleport", "ban", "unban", "jail", "unjail", "ipban", "unipban", "pcban", "unpcban")
            .forEach { assertEquals(Privilege.ADMIN_POWER, bindings[it], it) }
    }

    @Test
    fun `only the admin Crown has a ban action`() {
        val source = File(sources, "gg/rsmod/plugins/content/items/helios/crown_of_helios.plugin.kts").readText()
        val openCrownMenu = source.substringAfter("fun Player.openCrownMenu()")
            .substringBefore("on_command(")
        assertTrue(openCrownMenu.contains("if (CrownOfHelios.isAdmin(player)) crownMenu() else moderatorCrownMenu()"))

        val moderatorMenus = source.substringAfter("suspend fun QueueTask.moderatorCrownMenu()")
            .substringBefore("suspend fun QueueTask.playerManagementMenu()")
        assertTrue(moderatorMenus.contains("3 -> moderatorPlayerManagementMenu()"))
        assertTrue(moderatorMenus.contains("Kick a player"))
        assertFalse(moderatorMenus.contains("Ban a player"))
        assertFalse(moderatorMenus.contains("BannedPlayers.ban("))

        val adminMenus = source.substringAfter("suspend fun QueueTask.crownMenu()")
            .substringBefore("suspend fun QueueTask.moderatorCrownMenu()")
        val beforeAdminOptions = adminMenus.substringBefore("val choice")
        assertTrue(beforeAdminOptions.contains("if (!CrownOfHelios.isAdmin(player))"))
        assertTrue(beforeAdminOptions.contains("if (CrownOfHelios.canUseCrown(player)) moderatorCrownMenu()"))
        assertTrue(beforeAdminOptions.contains("return"))
        assertTrue(adminMenus.contains("4 -> moreMenu()"))
        assertTrue(adminMenus.contains("3 -> playerManagementMenu()"))
        val adminPlayerManagement = source.substringAfter("suspend fun QueueTask.playerManagementMenu()")
            .substringBefore("fun Player.openCrownMenu()")
        assertTrue(adminPlayerManagement.contains("\"Ban a player\""))
        assertTrue(adminPlayerManagement.contains("BannedPlayers.ban("))
    }

    @Test
    fun `a viewer sees his own rank and lower, and search narrows the list`() {
        val registry = mapOf("mute" to Privilege.MOD_POWER, "tele" to Privilege.ADMIN_POWER, "maxtest" to Privilege.OWNER_POWER, "players" to null)
        val all = StaffCommands.entries(registry, texts)
        assertEquals(setOf("mute", "players"), StaffCommands.visible(all, StaffCommands.Rank.MODERATOR, "").map { it.name }.toSet())
        assertEquals(setOf("mute", "tele", "players"), StaffCommands.visible(all, StaffCommands.Rank.ADMIN, "").map { it.name }.toSet())
        assertEquals(4, StaffCommands.visible(all, StaffCommands.Rank.OWNER, "").size)
        assertEquals(listOf("tele"), StaffCommands.visible(all, StaffCommands.Rank.OWNER, "::tele").map { it.name })
        assertEquals("No description yet.", StaffCommands.entries(mapOf("zzz" to null), emptyMap()).single().description)
        // Tabs (A17): Players, Punish, Teleport, Info - one per category.
        assertEquals(StaffCommandsInterfaceImportTool.TAB_LABELS, StaffCommands.Tab.values().map { it.category.label })
        assertEquals(listOf("tele"), StaffCommands.visible(all, StaffCommands.Rank.OWNER, "", StaffCommands.Category.TELEPORT).map { it.name })
        assertEquals(listOf("players"), StaffCommands.visible(all, StaffCommands.Rank.ADMIN, "", StaffCommands.Category.PLAYERS).map { it.name })
        assertEquals(listOf("mute"), StaffCommands.visible(all, StaffCommands.Rank.MODERATOR, "", StaffCommands.Category.PUNISH).map { it.name })
    }

    @Test
    fun `A17 - a moderator gets four short task tabs with only his own commands`() {
        val registry = literalBindings()
        val all = StaffCommands.entries(registry, texts)
        val mod = StaffCommands.Rank.MODERATOR
        fun tab(c: StaffCommands.Category) = StaffCommands.visible(all, mod, "", c).map { it.name }.toSet()
        // AC/12 (17-12): Zenyte SanctionCommands - yell mute, IP mute and the ::revoke list are moderator commands too.
        assertEquals(setOf("kick", "mute", "unmute", "yellmute", "unyellmute", "ipmute", "unipmute", "revoke"), tab(StaffCommands.Category.PUNISH))
        assertEquals(setOf("teleto", "teletome"), tab(StaffCommands.Category.TELEPORT))
        assertEquals(setOf("players", "locate", "linked"), tab(StaffCommands.Category.PLAYERS))
        assertEquals(setOf("zone", "mypos", "breachinfo", "hotspot"), tab(StaffCommands.Category.INFO))
        // Every category in commands.yml is one of the four and belongs to a real command.
        val yml = File(root, "data/cfg/commands.yml").readText()
        val used = Regex("""\n  category: (\S+)""").findAll(yml).map { it.groupValues[1] }.toSet()
        assertEquals(emptySet(), used - StaffCommands.Category.values().map { it.key }.toSet())
        all.filter { it.category != null }.forEach { assertTrue(it.name in registry, it.name) }
        // Search still reaches a command without a category (dev tools, gear presets).
        assertTrue(StaffCommands.visible(all, StaffCommands.Rank.OWNER, "maxtest").any { it.name == "maxtest" })
    }

    @Test
    fun `A17 - the window keeps its component ids, shows four tabs and Search, hides the rest`() {
        assertEquals(7, StaffCommandsInterfaceImportTool.TABS.size, "same ids as tx-20261010-195851")
        assertEquals(15 + 7 * 23, StaffCommandsInterfaceImportTool.SEARCH)
        assertEquals(listOf("Players", "Punish", "Teleport", "Info"), StaffCommandsInterfaceImportTool.TAB_LABELS)
    }

    @Test
    fun `recent repeats the arguments and drops commands above the viewer's rank`() {
        val registry = mapOf("mute" to Privilege.MOD_POWER, "tele" to Privilege.ADMIN_POWER, "players" to null)
        val all = StaffCommands.entries(registry, texts)
        val recent = StaffCommands.recent(all, StaffCommands.Rank.MODERATOR, listOf("tele 3200 3200", "mute bob 10", "gone", "players"))
        assertEquals(listOf("::mute bob 10", "::players"), recent.map { it.line })
        assertEquals(listOf("bob", "10"), recent.first().args)
    }

    @Test
    fun `run asks for arguments only when the usage has them`() {
        assertTrue(StaffCommands.requiredArgs("::mute <player> <minutes>"))
        assertTrue(!StaffCommands.requiredArgs("::mod [search]") && StaffCommands.optionalArgs("::mod [search]"))
        assertTrue(!StaffCommands.requiredArgs("::gear_tbow") && !StaffCommands.optionalArgs("::gear_tbow"))
    }

    @Test
    fun `every gear preset is an owner command with its own entry`() {
        val names = GearPresets.ALL.map { it.command }
        assertEquals(names.size, names.toSet().size)
        assertTrue(names.size >= 10, "$names")
        val yamlRank =
            File(root, "data/cfg/commands.yml").readLines().zipWithNext().filter { it.first.startsWith("- name:") }
                .associate { (a, b) -> a.substringAfter(':').trim() to b.substringAfter(':').trim() }
        names.forEach { assertEquals("owner", yamlRank[it], "commands.yml rank of $it") }
    }

    @Test
    fun `the screen has a row for every command`() {
        assertTrue(texts.size <= StaffCommandsInterfaceImportTool.ROWS, "${texts.size} commands, ${StaffCommandsInterfaceImportTool.ROWS} rows")
    }
}
