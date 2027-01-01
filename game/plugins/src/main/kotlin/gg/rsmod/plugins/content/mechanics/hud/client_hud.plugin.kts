package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
import gg.rsmod.plugins.content.inter.pricecheck.PriceChecker
import gg.rsmod.plugins.content.magic.alchemy.Alchemy

/**
 * RuneLite-style information overlays (owner 2026-09-29): Ground Items, Timers & Buffs, Boosts Information, Opponent
 * Information. The client draws; this plugin feeds it the server's own state (ClientHudSync, Chunk ground-item entries)
 * and owns the `hud` settings command. Information only - nothing here acts for the player.
 */

// Ground Items value: the same player-facing valuation as the price checker (GE guide, else our seed, else cache cost).
on_world_init {
    ClientHud.itemValue = { player, id -> PriceChecker.value(player, Item(id, 1)) }
    // "HA" price: what the high alchemy spell really pays here.
    ClientHud.itemAlch = { id -> Alchemy.coins(world.definitions.get(ItemDef::class.java, id), true, gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(world, id)) }
    // End of every cycle (Player.postCycle), so a death, hit or npc heal of this cycle is in this cycle's update.
    // The Deadman HUD (E16) rides the same end-of-cycle hook in its own try/catch: nothing can stop it the way an exception
    // removed the old self-re-arming timer, and an overlay failure cannot take the HUD with it.
    ClientHud.tick = { player ->
        try {
            gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.refresh(player)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("deadman hud for ${player.username}", e)
        }
        // N522 bundle 4a: leaving the Wilderness ends a boss-lair visit (the lair-fee death rule); the Escape Caves prayer drain.
        try {
            gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs.tick(player)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("wilderness lairs for ${player.username}", e)
        }
        try {
            gg.rsmod.plugins.content.mechanics.pvp.chest.ChestMapMarker.sync(player)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("chest map marker for ${player.username}", e)
        }
        // RUNELITE-PLUGINS-12/09: Wilderness Lines - the multi borders around the player, on entering another chunk.
        try {
            WildyLines.tick(player)
        } catch (e: Exception) {
            gg.rsmod.game.model.Trace.crash("wilderness lines for ${player.username}", e)
        }
        ClientHudSync.tick(player)
    }
}

// Owner 2026-10-11 (OSRS Keybinding): Esc closes the open window unless the player switched that off (or keybinding off).
gg.rsmod.game.model.hud.ClientHud.escClosesInterface = { p ->
    !ClientHudConfig.bool(p, "keybinding.enabled") || ClientHudConfig.bool(p, "keybinding.escCloses")
}

on_login {
    ClientHudSync.reset(player)
    gg.rsmod.plugins.content.mechanics.pvp.chest.ChestMapMarker.reset(player)
    // Owner-ordered one-time setting changes (A42) are applied here, before the push, so the client starts with them.
    ClientHudConfig.login(player)
    LootTracker.push(player)
    PvpPerformance.push(player)
    StatusBarsHeals.send(player) // RUNELITE-PLUGINS-12/17: Status Bars restore preview
    AgilityHud.login(player) // RUNELITE-PLUGINS-12/31: the agility obstacles for the clickboxes
    // Ground Items' pie timer: a new drop's full despawn time on this server.
    ClientHud.send(player, "gdelay|${world.gameContext.gItemDespawnDelay}")
}

/**
 * `hud` / `plugins`: open the client's 78 Plugins sidebar (RuneLite-style). Every change there arrives here as a quiet
 * command and is saved with the account, then pushed back:
 *   hud set <key> <value>                      one setting (ClientHudConfig.SETTINGS; validated)
 *   hud list <highlight|hide> <add|remove> <name...>   hud list <highlight|hide> clear
 *   hud reset [boosts|opponent|grounditems|timers]
 * Typed shortcuts: hud status, hud <boosts|opponent|grounditems|timers> on|off.
 */
// RUNELITE-PLUGINS-12/10: a logout ends the PvP Performance Tracker fight (saved for the history panel).
on_logout {
    PvpPerformance.logout(player)
}

on_command("plugins") {
    ClientHud.send(player, "open")
}

fun status(player: gg.rsmod.game.model.entity.Player) {
    val on = ClientHudConfig.PLUGINS.joinToString(", ") { "$it ${if (ClientHudConfig.bool(player, "$it.enabled")) "on" else "off"}" }
    player.message("Plugins: $on. Settings: open the 78 Plugins sidebar (hud).")
    player.message("Highlighted: ${ClientHudConfig.list(player, false).joinToString(", ").ifEmpty { "none" }}.")
    player.message("Hidden: ${ClientHudConfig.list(player, true).joinToString(", ").ifEmpty { "none" }}.")
}

on_command("hud") {
    val raw = player.getCommandArgs().toList()
    val args = raw.map { it.lowercase() }
    when (args.getOrNull(0)) {
        // What this client can read that an older one can not (RspsOwnPet).
        "can" -> if (args.getOrNull(1) == "petcolours") player.readNpcColours()
        // The name of saved bots keeps its capitals.
        "photo" -> if (args.size > 1) PhotoStudio.panel(player, if (args[1] == "save") listOf("save") + raw.drop(2) else args.drop(1)) else PhotoStudio.open(player)
        // ADMINTOOL-2512: the Item Tool window and "Teleport here" on the world map.
        "admin" -> gg.rsmod.plugins.content.mechanics.moderation.AdminItems.panel(player, args.drop(1))
        null, "open" -> {
            // RUNELITE-PLUGINS-12: 'hud open xp|loot|quest|<plugin>' opens that panel / plugin config in the client
            ClientHud.send(player, args.getOrNull(1)?.let { "open|$it" } ?: "open")
            return@on_command
        }
        "status", "help" -> {
            status(player)
            return@on_command
        }
        // RUNELITE-PLUGINS-12/33: the OSRS special attack orb (client RspsOrbs) = a click on the special attack bar.
        "spec" -> gg.rsmod.plugins.content.inter.attack.AttackTab.clickSpecialBar(player, fromOrb = true)
        "set" -> {
            // Keys are camelCase (RuneLite's): take them as typed.
            val key = raw.getOrNull(1) ?: return@on_command
            val value = raw.getOrNull(2) ?: return@on_command
            if (!ClientHudConfig.set(player, key, value)) player.message("hud: '$key' cannot be '$value'.")
        }
        "list" -> {
            val hidden =
                when (args.getOrNull(1)) {
                    "highlight" -> false
                    "hide" -> true
                    else -> return@on_command
                }
            val name = raw.drop(3).joinToString(" ")
            when (args.getOrNull(2)) {
                "add" -> if (!ClientHudConfig.add(player, hidden, name)) player.message("hud: '$name' could not be added (list full or empty name).")
                "remove" -> ClientHudConfig.remove(player, hidden, name)
                "clear" -> ClientHudConfig.clear(player, hidden)
                else -> return@on_command
            }
        }
        "pvp" -> {
            // PvP Performance Tracker panel: "hud pvp reset" (Clear all fights).
            if (args.getOrNull(1) == "reset") PvpPerformance.reset(player)
            // RUNELITE-PLUGINS-12/59 right-click menu per fight: "hud pvp log|fav|delete <fight id> <opponent...>".
            val fightId = raw.getOrNull(2)?.toLongOrNull()
            val opponent = raw.drop(3).joinToString(" ")
            if (fightId != null && opponent.isNotEmpty()) {
                when (args.getOrNull(1)) {
                    "log" -> PvpPerformance.sendLog(player, fightId, opponent)
                    "fav" -> PvpPerformance.toggleFavourite(player, fightId, opponent)
                    "delete" -> PvpPerformance.delete(player, fightId, opponent)
                }
            }
            return@on_command
        }
        "loot" -> {
            // Loot Tracker panel: "hud loot reset" (Reset All) / "hud loot reset <level> <name...>" (one box's Reset).
            if (args.getOrNull(1) != "reset") return@on_command
            val level = raw.getOrNull(2)?.toIntOrNull()
            if (level == null) LootTracker.reset(player, null, -1) else LootTracker.reset(player, raw.drop(3).joinToString(" "), level)
            return@on_command
        }
        "reset" -> {
            val plugin = args.getOrNull(1)
            // PKHOTKEYS-NIET-BEWAARD: the mirrored pages (pkhotkeys / gearswitcher) reset too.
            if (plugin != null && plugin !in ClientHudConfig.PLUGINS && !ClientHudConfig.mirrored("$plugin.enabled")) return@on_command
            ClientHudConfig.reset(player, plugin)
        }
        in ClientHudConfig.PLUGINS -> {
            val plugin = args[0]
            val on = when (args.getOrNull(1)) {
                "on" -> true
                "off" -> false
                else -> !ClientHudConfig.bool(player, "$plugin.enabled")
            }
            ClientHudConfig.set(player, "$plugin.enabled", on.toString())
            player.message("$plugin ${if (on) "on" else "off"}.")
        }
        else -> {
            status(player)
            return@on_command
        }
    }
    ClientHudConfig.push(player)
    // The Quest Helper plugin's switches act at once (arrow, panel and chat line on or off).
    gg.rsmod.plugins.content.quests.foundation.QuestHelper.refresh(player)
}
