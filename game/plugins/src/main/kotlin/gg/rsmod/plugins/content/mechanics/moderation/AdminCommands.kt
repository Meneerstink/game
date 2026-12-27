package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.NO_CLIP_ATTR
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.plugins.api.ext.hasStorageBit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.cmd.TestSpawnRegistry

/**
 * ITEMTOOL-2712 (owner 27-12 "een aparte admin knop: met de admin commands maximaal 30 commands die ik kan aanklikken ook objecten ver..."):
 * the Admin tab of the Item Tool. A button runs the staff command that already exists, with its own rank check and log line; the client gets
 * the buttons from here and shows which switches are on.
 */
object AdminCommands {
    enum class Group(val label: String) { YOU("You"), BOOKS("Bank and books"), PLAYERS("Players"), OBJECTS("Objects"), MONSTERS("Monsters") }

    /**
     * [ask] = the question the client asks first (its answer goes behind the command), [confirm] = asks "are you sure", [on] = a switch and
     * whether it is on, [run] = instead of [command].
     */
    class Button(
        val group: Group,
        val label: String,
        val tip: String,
        val command: String = "",
        val ask: String = "",
        val confirm: Boolean = false,
        val on: ((Player) -> Boolean)? = null,
        val run: ((Player) -> Unit)? = null,
    )

    const val MAX_BUTTONS = 30
    /** The key of dev_tools.plugin.kts (DEV_ON). */
    private val DEVELOPER_MODE = AttributeKey<Boolean>("dev_mode_on")

    private fun endless(player: Player, type: InfiniteVarsType) = player.hasStorageBit(INFINITE_VARS_STORAGE, type)

    val ALL: List<Button> = listOf(
        Button(Group.YOU, "Heal and restore", "Hitpoints, prayer, run energy, special attack and drained levels full again", "restore"),
        Button(Group.YOU, "God mode", "You take no damage", "god", on = { it.hitModifier != null }),
        Button(Group.YOU, "Endless hitpoints", "Your hitpoints never go down", "infhp", on = { endless(it, InfiniteVarsType.HP) }),
        Button(Group.YOU, "Endless prayer", "Your prayer points never go down", "infpray", on = { endless(it, InfiniteVarsType.PRAY) }),
        Button(Group.YOU, "Endless run energy", "Your run energy never goes down", "infrun", on = { endless(it, InfiniteVarsType.RUN) }),
        Button(Group.YOU, "Invisible", "Other players do not see you", "invisible", on = { it.invisible }),
        Button(Group.YOU, "Walk through walls", "Nothing blocks your way", "noclip", on = { it.attr[NO_CLIP_ATTR] == true }),
        Button(Group.YOU, "All skills 99", "Every skill to level 99", "master", confirm = true),
        Button(Group.YOU, "Skull", "The 5 minute player killer skull", "skullme"),
        Button(Group.YOU, "Teleport home", "To the home of the server", "home"),

        Button(Group.BOOKS, "Open bank", "Your bank, wherever you are", "bank"),
        Button(Group.BOOKS, "Normal spells", "The normal spellbook", "spellbook standard"),
        Button(Group.BOOKS, "Ancient spells", "The Ancient Magicks", "spellbook ancient"),
        Button(Group.BOOKS, "Lunar spells", "The Lunar spellbook", "spellbook lunar"),
        Button(Group.BOOKS, "Normal prayers", "The normal prayer book", "prayerbook normal"),
        Button(Group.BOOKS, "Curses", "The Ancient Curses", "prayerbook curses"),

        Button(Group.PLAYERS, "Go to player", "Teleports you to a player", "teleto", ask = "Go to which player?"),
        Button(Group.PLAYERS, "Bring player", "Teleports a player to you", "teletome", ask = "Bring which player to you?"),
        Button(Group.PLAYERS, "Kick player", "Logs a player out", "kick", ask = "Kick which player?"),
        Button(Group.PLAYERS, "Mute player", "One hour no chat", "mute", ask = "Mute which player for one hour?"),
        Button(Group.PLAYERS, "Unmute player", "Lets a player chat again", "unmute", ask = "Unmute which player?"),
        Button(Group.PLAYERS, "Jail player", "One hour in jail", "jail", ask = "Jail which player for one hour?"),
        Button(Group.PLAYERS, "Unjail player", "Lets a player out of jail", "unjail", ask = "Let which player out of jail?"),

        Button(
            Group.OBJECTS, "Move or remove objects", "While this is on: right-click an object in the game and choose Remove, Rotate, Move or Pick",
            "devmode", on = { it.attr[DEVELOPER_MODE] == true },
        ),
        Button(Group.OBJECTS, "Undo last change", "Takes back the last thing you removed, moved, turned or placed", "undoedit"),
        Button(Group.OBJECTS, "Find object number", "Shows objects with this name and their numbers in the console", "objsearch", ask = "Name of the object?"),
        Button(Group.OBJECTS, "Place object here", "Puts an object on your own tile; it stays until you take it back", "place", ask = "Number of the object?"),

        Button(Group.MONSTERS, "Kill nearest monster", "The nearest monster within 15 tiles dies the normal way, with its drops", run = ::killNearest),
        Button(Group.MONSTERS, "Remove spawned monsters", "Takes away everything you spawned with this tool", confirm = true, run = ::removeSpawned),
    )

    /** `admcgrp|<n>|<heading>`, `admcmd|<n>|<group>|<flags>|<label>|<tip>|<question>`; flags: 1 = asks "are you sure", 2 = a switch. */
    fun lines(): List<String> =
        Group.values().map { "admcgrp|${it.ordinal}|${it.label}" } +
            ALL.mapIndexed { i, b -> "admcmd|$i|${b.group.ordinal}|${(if (b.confirm) 1 else 0) + (if (b.on != null) 2 else 0)}|${b.label}|${b.tip}|${b.ask}" }

    /** `admon|<n>,<n>,...`: the switches that are on. */
    fun state(player: Player): String = "admon|" + ALL.indices.filter { ALL[it].on?.invoke(player) == true }.joinToString(",")

    fun sendState(player: Player) = ClientHud.send(player, state(player))

    /** `hud admin cmd <n> [answer]`; [AdminItems.panel] checked who asks, the command checks its own rank again. */
    fun run(player: Player, index: Int, answer: List<String>) {
        val button = ALL.getOrNull(index) ?: return
        if (button.ask.isNotEmpty() && answer.isEmpty()) return
        if (button.run != null) {
            button.run.invoke(player)
        } else {
            val words = button.command.split(' ')
            // Player names are one word for these commands ("a b" = a_b).
            val given = if (button.group == Group.PLAYERS && answer.isNotEmpty()) listOf(answer.joinToString("_")) else answer
            val args = (words.drop(1) + given).toTypedArray()
            if (!player.world.plugins.executeCommand(player, words[0], args.takeIf { it.isNotEmpty() })) {
                player.message("You can't use ${button.label}.")
            } else {
                player.world.getService(LoggerService::class.java, searchSubclasses = true)?.logCommand(player, words[0], *args)
            }
        }
        if (button.on != null) {
            val on = button.on.invoke(player)
            player.message("${button.label}: ${if (on) "on" else "off"}.")
        }
        sendState(player)
    }

    private fun killNearest(player: Player) {
        val npc = player.world.npcs.entries.filterNotNull()
            .filter { it.def.isAttackable() && !it.isDead() && it.owner == null && it.tile.isWithinRadius(player.tile.x, player.tile.z, player.tile.height, 15) }
            .minByOrNull { it.tile.getDistance(player.tile) }
        if (npc == null) {
            player.message("No monster within 15 tiles.")
            return
        }
        player.world.plugins.executeCommand(player, "killnpc", arrayOf(npc.id.toString()))
    }

    private fun removeSpawned(player: Player) {
        val (npcs, objects) = clear(player.world)
        player.message("Removed $npcs spawned monsters and $objects test objects.")
    }

    private fun clear(world: World): Pair<Int, Int> = TestSpawnRegistry.clear(world)
}
