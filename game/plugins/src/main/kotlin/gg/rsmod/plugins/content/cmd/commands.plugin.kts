package gg.rsmod.plugins.content.cmd

import de.mkammerer.argon2.Argon2Factory
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.message.impl.LogoutFullMessage
import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.region.ChunkCoords
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.service.serializer.PlayerSerializerService
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.inter.bank.openBank
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.multi.MultiService
import gg.rsmod.plugins.content.mechanics.music.RegionMusicService
import gg.rsmod.plugins.content.npcs.Constants
import gg.rsmod.plugins.content.skills.farming.core.FarmTicker
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.util.Misc
import java.text.DecimalFormat
import java.text.NumberFormat

// GENDER-CMD 29-11 (bord soort 6, plan v2): staff only - players change their look at the Make-over Mage (OSRS).
on_command("male", Privilege.ADMIN_POWER) {
    player.appearance = Appearance.DEFAULT
    player.addBlock(UpdateBlockType.APPEARANCE)
}

on_command("female", Privilege.ADMIN_POWER) {
    player.appearance = Appearance.DEFAULT_FEMALE
    player.addBlock(UpdateBlockType.APPEARANCE)
}

on_command("farm_tick", Privilege.ADMIN_POWER) {
    player.farmingManager().onFarmingTick(
        FarmTicker.SeedTypesForTick(SeedType.values().toSet(), SeedType.values().toSet()),
    )
}

on_command("clear", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::clear 1</col>") { values ->
        val amount = values[0].toInt()
        for (i in 0 until amount) {
            val item = player.inventory[i]
            if (item != null) {
                player.inventory.remove(item, beginSlot = i)
            }
        }
    }
}

// RUNELITE-PLUGINS-12/45 (06-12): '::setcharges forging|binding|clay <n>' sets the charges of a charged jewellery item, so a test
// scenario can break one with a single action (Item Charges break notifications); the counters are the ones the skills spend.
on_command("setcharges", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val n = args.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 140)
    if (n == null) {
        player.message("Usage: ::setcharges forging|binding|clay <n>")
        return@on_command
    }
    when (args[0].lowercase()) {
        "forging" -> player.attr[gg.rsmod.game.model.attr.RING_OF_FORGING_CHARGES] = n
        "binding" -> player.attr[gg.rsmod.plugins.content.skills.runecrafting.BindingNecklace.USES_LEFT] = n
        "clay" -> player.attr[gg.rsmod.plugins.content.skills.mining.BraceletOfClay.CHARGES_ATTR] = n
        else -> {
            player.message("Usage: ::setcharges forging|binding|clay <n>")
            return@on_command
        }
    }
    player.message("${args[0].lowercase()} charges: $n")
}

on_command("empty", Privilege.ADMIN_POWER) {
    for (item in player.inventory.toList()) {
        if (item != null) {
            player.inventory.remove(item)
        }
    }
    // `empty all`: the worn items too (agent tests of item-free minigame entrances on the test server).
    if (player.getCommandArgs().firstOrNull()?.lowercase() == "all") {
        for (slot in 0 until player.equipment.capacity) player.equipment[slot] = null
    }
}

// Owner 28-12: "is er een commando om mijn bank leeg te maken?". Only with `confirm`, there is no way back.
on_command("emptybank", Privilege.OWNER_POWER) {
    val filled = player.bank.rawItems.count { it != null }
    if (player.getCommandArgs().firstOrNull()?.lowercase() != "confirm") {
        player.message("This deletes all $filled stacks in your bank for good. Type ::emptybank confirm to do it.")
        return@on_command
    }
    gg.rsmod.plugins.content.inter.bank.BankTabs.empty(player)
    player.message("Your bank is empty: $filled stacks deleted.")
}

on_command("pnpc", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::pnpc 1</col>") { values ->
        val id = values[0].toInt()
        player.setTransmogId(id)
    }
}

on_command("objanim", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::objanim LENGTHWISE_WALL 1</col>",
    ) { values ->
        val id = values[1].toInt()
        val idType = values[0]
        // No need for the null check here
        val tile = Tile(player.tile.x, player.tile.z, player.tile.height)
        val ObjectSelect = player.world.getObject(tile, ObjectType.valueOf(idType))
        ObjectSelect?.let { nonNullObjectSelect ->
            player.write(LocAnimMessage(gameObject = nonNullObjectSelect, animation = id))
            player.message("${player.world.getObject(tile, ObjectType.valueOf(idType))}")
        }
    }
}

// PRIORITY 2 audit tooling: find real cache object data instead of guessing IDs (owner rule).
// ::objsearch <name> - cache-wide ObjectDef name search, no client/tile needed.
on_command("objsearch", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::objsearch wall</col>") { values ->
        val query = values.joinToString(" ").toLowerCase()
        val allObjDefs = player.world.definitions.getAll(ObjectDef::class.java) as Map<Int, ObjectDef>
        val matches = allObjDefs.filter { (_, def) -> def.name.toLowerCase().contains(query) }
        if (matches.isEmpty()) {
            player.message("No objects found with name containing: $query")
        } else {
            player.message("Found ${matches.size} object def(s) (showing up to 20):")
            matches.entries.take(20).forEach { (id, def) ->
                val opts = def.options.filterNotNull().joinToString(", ")
                player.message("ID $id: \"${def.name}\" options=[$opts]")
            }
        }
    }
}

// ::objsnear [radius] - real PLACED objects around the player (default radius 10), with tile +
// rotation, so a route/door/shortcut can be confirmed from a real coordinate without guessing.
on_command("objsnear", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val radius = args.getOrNull(0)?.toIntOrNull() ?: 10
    val found = LinkedHashMap<String, MutableList<Tile>>()
    for (dx in -radius..radius) {
        for (dz in -radius..radius) {
            val tile = player.tile.transform(dx, dz)
            val chunk = player.world.chunks.get(tile, createIfNeeded = false) ?: continue
            chunk.getEntities<gg.rsmod.game.model.entity.GameObject>(
                tile,
                gg.rsmod.game.model.EntityType.STATIC_OBJECT,
                gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT,
            ).forEach { obj ->
                val def = player.world.definitions.get(ObjectDef::class.java, obj.id)
                val label = "${obj.id} \"${def.name}\" rot=${obj.rot} type=${obj.type}"
                found.getOrPut(label) { mutableListOf() }.add(tile)
            }
        }
    }
    if (found.isEmpty()) {
        player.message("No objects found within $radius tiles.")
    } else {
        player.message("Found ${found.size} distinct object(s) within $radius tiles (showing up to 25):")
        found.entries.take(25).forEach { (label, tiles) ->
            player.message("$label at ${tiles.take(3).joinToString(", ")}${if (tiles.size > 3) " (+${tiles.size - 3} more)" else ""}")
        }
    }
}

// ::itemsearch <name> - cache-wide ItemDef name search, so near-duplicate ids sharing a display
// name (holiday-event leftovers, charge variants, etc.) can be told apart before being used,
// instead of guessing which one is the real wieldable/tradeable item (owner "no guessing" rule).
on_command("itemsearch", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::itemsearch korasi</col>") { values ->
        val query = values.joinToString(" ").toLowerCase()
        val count = player.world.definitions.getCount(ItemDef::class.java)
        val matches = mutableListOf<Pair<Int, ItemDef>>()
        for (i in 0 until count) {
            val def = player.world.definitions.getNullable(ItemDef::class.java, i) ?: continue
            if (def.name.toLowerCase().contains(query)) {
                matches.add(i to def)
            }
        }
        if (matches.isEmpty()) {
            player.message("No items found with name containing: $query")
        } else {
            player.message("Found ${matches.size} item def(s) (showing up to 20):")
            matches.take(20).forEach { (id, def) ->
                val equippable = def.equipmentMenu.any { it != null }
                player.message(
                    "ID $id: \"${def.name}\" tradeable=${def.tradeable} members=${def.members} " +
                        "equippable=$equippable noteLinkId=${def.noteLinkId} cost=${def.cost}",
                )
            }
        }
    }
}

on_command("players") {
    // Count the total number of players online
    val count = world.players.count()
    // Map to store player IDs and their corresponding Player objects
    val playersMap = mutableMapOf<Int, Player>()
    // Populate playersMap with player IDs and their Player objects
    world.players.forEach { p ->
        playersMap[playersMap.size] = p
    }
    // Check if the player initiating the command is not in combat and not interacting with an interface
    if (!player.timers.has(ACTIVE_COMBAT_TIMER) && player.interfaces.currentModal == -1) {
        // Open scroll interface to display player information
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 275)

        // Hide a specific component in the interface
        player.setComponentHidden(interfaceId = 275, component = 14, hidden = true)

        // Set the count of online players in a specific component of the interface
        player.setComponentText(interfaceId = 275, component = 2, "Players Online: $count")

        // Clear components 16 to 315 to prepare for displaying player information
        for (i in 16..315) {
            player.setComponentText(interfaceId = 275, component = i, "")
        }
        // Display player information in the interface for each player
        playersMap.forEach { (i, p) ->
            // Determine privilege icon based on player's privilege level
            val icon =
                when (p.privilege.id) {
                    1 -> "<img=0>" // pmods
                    2, 3 -> "<img=1>" // owners and moderators
                    else -> "" // Default case (no icon)
                }
            // Set player information in the interface
            player.setComponentText(interfaceId = 275, component = 17 + i, "$icon ${Misc.formatForDisplay(p.username)}")
        }
    } else {
        // If the player is in combat or interacting with an interface
        if (count == 1) {
            // Display the count of players when only one player is online
            player.message("There is currently 1 player online.")
        } else {
            // Display the count of players and show information for the first 5 players
            player.message("There are currently $count players online. Showing first 5 players.")
            playersMap.values.take(5).forEach { p ->
                // Determine privilege icon for each player and display their username
                val icon =
                    when (p.privilege.id) {
                        1 -> "<img=0>"
                        2, 3 -> "<img=1>"
                        else -> ""
                    }
                player.message(" - $icon ${Misc.formatForDisplay(p.username)}")
            }
        }
    }
}

// OPERATIE FINAL rechten-proef 27-11: was for every player = find anyone in Deadman (P1); OSRS has no locate. Staff only now.
on_command("locate", Privilege.MOD_POWER) {
    // Get command arguments
    val args = player.getCommandArgs()
    // Validate command usage and arguments
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::locate username</col>",
    ) { values ->
        // Find the player object based on the provided username
        val p = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        // Get the area name where the player is located
        val areaName = getAreaName(p)
        // Determine privilege icon based on player's privilege level
        val icon =
            when (p.privilege.id) {
                1 -> "<img=0>" // Represents a specific privilege level (pmod)
                2, 3 -> "<img=1>" // Represents another privilege level (admin, owner)
                else -> "" // Default case (no icon)
            }
        player.message(
            "Player $icon<col=42C66C>${Misc.formatForDisplay(p.username)}</col> is in: <col=1A43bf>$areaName</col>.",
        )
    }
}

on_command("yell") {
    player.message(
        "To talk in the global chat, start your message in public chat with a period (.)",
        ChatMessageType.CONSOLE,
    )
}

val bossKcCommands = listOf("bosskills", "bosskc")
val slayerKcCommands = listOf("slayerkills", "slayerkc")

bossKcCommands.forEach { command ->
    on_command(command) {
        val bossKillCounts = mutableMapOf<String, Int>()
        Constants.BOSS_NPC_IDS.forEach { npcId ->
            var npcName = ""
            if (npcId == Constants.BARROWS_CHEST_ID) {
                npcName = "Barrows Chests"
            } else {
                val npcDef = player.world.definitions.get(NpcDef::class.java, npcId)
                npcName = npcDef.name
            }
            bossKillCounts[npcName] = player.getNpcKillCount(npcId)
        }
        displayKillCounts(player, bossKillCounts, "Boss Kill Counts")
    }
}

slayerKcCommands.forEach { command ->
    on_command(command) {
        val slayerKillCounts = mutableMapOf<String, Int>()
        Constants.SLAYER_NPC_IDS.forEach { npcId ->
            val npcDef = player.world.definitions.get(NpcDef::class.java, npcId)
            val npcName = npcDef.name
            // Slayer NPCs can have multiple IDs, so let's combine the counts
            slayerKillCounts[npcName] = slayerKillCounts.getOrDefault(npcName, 0) + player.getNpcKillCount(npcId)
        }
        displayKillCounts(player, slayerKillCounts, "Slayer Kill Counts")
    }
}

val checkNpcKillCommands = listOf("kc", "kills", "checknpckill", "checknpckills")

checkNpcKillCommands.forEach { command ->
    on_command(command) {
        val arguments = player.getCommandArgs()
        if (arguments.isNotEmpty()) {
            val npcInput = arguments.joinToString(" ").toLowerCase()

            try {
                // Try to parse as an ID
                val npcId = npcInput.toInt()
                val killCount = player.getNpcKillCount(npcId)
                val npcDef = player.world.definitions.get(NpcDef::class.java, npcId)
                val npcName = npcDef.name
                player.message("Kill count for $npcName: ${NumberFormat.getNumberInstance(java.util.Locale.ENGLISH).format(killCount as Int)}")
            } catch (e: NumberFormatException) {
                // If not an ID, treat as a name
                val allNpcDefs = player.world.definitions.getAll(NpcDef::class.java) as Map<Int, NpcDef>
                val matchingDefs = allNpcDefs.filter { (_, def) -> def.name.toLowerCase().startsWith(npcInput) }

                if (matchingDefs.isEmpty()) {
                    player.message("No NPCs found with the name: $npcInput")
                } else {
                    val results =
                        matchingDefs.mapNotNull { (id, def) ->
                            val killCount = player.getNpcKillCount(id)
                            if (killCount >
                                0
                            ) {
                                "Kill count for ${def.name} (ID: $id): ${NumberFormat.getNumberInstance(java.util.Locale.ENGLISH).format(
                                    killCount as Int,
                                )}"
                            } else {
                                null
                            }
                        }

                    if (results.isEmpty()) {
                        player.message("Kill count for $npcInput: 0")
                    } else {
                        results.forEach(player::message)
                    }
                }
            }
        } else {
            player.message("Please provide an NPC ID or name.")
        }
    }
}

on_command("addloyalty", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::addloyalty alycia 1</col>",
    ) { values ->
        val p = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        val amount = if (values.size > 1) Math.min(Int.MAX_VALUE.toLong(), values[1].parseAmount()).toInt() else 1
        p.addLoyalty(amount)
        p.message(
            "You have been granted ${Misc.formatWithIndefiniteArticle(
                "loyalty point",
                amount,
            )}, as a thank you for your contributions.",
        )
    }
}

on_command("addslayerpoints", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::addslayerpoints alycia 1</col>",
    ) { values ->
        val p = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        val amount = if (values.size > 1) Math.min(Int.MAX_VALUE.toLong(), values[1].parseAmount()).toInt() else 1
        p.addSlayerPoints(amount)
        p.message("You have been given ${Misc.formatWithIndefiniteArticle("slayer point", amount)}.")
    }
}

on_command("damage", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::damage alycia 99</col>",
    ) { values ->
        val targetPlayer = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        val takeDamage = values[1].toIntOrNull() ?: return@tryWithUsage
        player.dealHit(
            target = targetPlayer,
            minHit = takeDamage.toDouble(),
            maxHit = takeDamage.toDouble() + 0.01,
            landHit = true,
            delay = 1,
            hitType = HitType.REGULAR_HIT,
        )
    }
}

// N92 (owner 2026-10-17 "VERVANGEN"): the time-played bonus XP is gone, so the staff command ::bonusxp (grant/revoke/list "bonus XP
// access") that only fed it is removed too (Keurmeester round 3: it promised something that no longer does anything).

// Owner 2026-10-10 (staff tools): moderators go to and fetch players for reports.
on_command("teleto", Privilege.MOD_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::teleto alycia</col>",
    ) { values ->
        val p = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        // DGN: no Ring of kinship look any more; Darkan PlayerModifiers.java:69-82 `teleto` moves at once (p.tele).
        player.moveTo(p.tile)
        gg.rsmod.plugins.content.diaries.Diaries.staffMoved(player) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
    }
}

on_command("teletome", Privilege.MOD_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::teletome alycia</col>",
    ) { values ->
        val p = world.getPlayerForName(values[0].replace("_", " "))
        if (p == null) {
            player.message("No such player.")
            return@tryWithUsage
        }
        // DGN: Darkan PlayerModifiers.java `teletome` moves the target at once (target.tele).
        p.moveTo(player.tile)
        gg.rsmod.plugins.content.diaries.Diaries.staffMoved(p) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
        p.message("You have been teleported to ${player.username}")
    }
}

on_command("reboot", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::reboot 500</col>") { values ->
        val cycles = values[0].toInt()
        world.rebootTimer = cycles
        world.sendRebootTimer()
    }
}

on_command("kick", Privilege.MOD_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::kick alycia</col>") { values ->
        val p = world.getPlayerForName(values[0].replace("_", " ")) ?: return@tryWithUsage
        p.requestLogout()
        p.write(LogoutFullMessage())
        p.channelClose()
    }
}

on_command("rate") {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::rate 0</col> or <col=42C66C>::rate attack</col>",
    ) { values ->
        var skill: Int
        try {
            skill = values[0].toInt()
        } catch (e: NumberFormatException) {
            var name = values[0].lowercase()
            when (name) {
                "con" -> name = "construction"
                "cons", "hp", "constitution" -> name = "hitpoints" // OSRS name (cache enum 680 says Hitpoints)
                "craft" -> name = "crafting"
                "hunt" -> name = "hunter"
                "slay" -> name = "slayer"
                "pray" -> name = "prayer"
                "mage" -> name = "magic"
                "fish" -> name = "fishing"
                "herb" -> name = "herblore"
                "rc" -> name = "runecrafting"
                "fm" -> name = "firemaking"
                "att" -> name = "attack"
                "str" -> name = "strength"
                "def" -> name = "defence"
                "wc" -> name = "woodcutting"
                "fletch" -> name = "fletching"
                "smith" -> name = "smithing"
                "mine" -> name = "mining"
                "agil" -> name = "agility"
                "thiev" -> name = "thieving"
                "farm" -> name = "farming"
                "summon" -> name = "summoning"
            }
            skill = Skills.getSkillForName(world, player.skills.maxSkills, name)
        }
        if (skill in 0 until player.skills.maxSkills && gg.rsmod.game.model.skill.SkillSet.isRemovedSkill(skill)) {
            // DGN: a removed skill gains nothing, so it has no rate to show.
            player.message("${Skills.getSkillName(world, skill)} has been removed from the game.")
        } else if (skill in 0 until player.skills.maxSkills) {
            // N92: the rate shown is the rate Player.addXp gains at - the ONE factor (Annihilation tier through XpRates), never a
            // second formula (the 2011 level curve x1 -> x5 that used to sit here was a leftover copy, Keurmeester round 3).
            val rate = player.xpMultiplier(skill)
            player.message(
                "Your experience rate for ${Skills.getSkillName(world, skill).lowercase()} is " +
                    "${gg.rsmod.plugins.content.mechanics.pvp.annihilation.AnnihilationTier.format(rate)}x",
                type = ChatMessageType.CONSOLE,
            )
        } else {
            player.message("Could not find skill with identifier: ${values[0]}", type = ChatMessageType.CONSOLE)
        }
    }
}

// Owner 2026-10-10 (staff tools): a free teleport is not a moderator tool.
on_command("home", Privilege.ADMIN_POWER) {
    val home = world.gameContext.home
    player.moveTo(home)
    gg.rsmod.plugins.content.diaries.Diaries.staffMoved(player) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
}

// Audit S-04: old password required and verified, PasswordPolicy for the new one, one attempt per minute, Argon2 off the
// game thread, and the password is never echoed (see PasswordChange).
on_command("changepass") {
    val args = player.getCommandArgs()
    val client = player as? Client ?: return@on_command
    if (args.size != 2) {
        player.message(PasswordChange.USAGE, type = ChatMessageType.CONSOLE)
        return@on_command
    }
    PasswordChange.request(client, args[0], args[1]) { reply ->
        player.message(reply, type = ChatMessageType.CONSOLE)
    }
}

on_command("noclip", Privilege.ADMIN_POWER) {
    val noClip = !(player.attr[NO_CLIP_ATTR] ?: false)
    player.attr[NO_CLIP_ATTR] = noClip
    player.message(
        "No-clip: ${if (noClip) "<col=178000>enabled</col>" else "<col=42C66C>disabled</col>"}",
        type = ChatMessageType.CONSOLE,
    )
}

on_command("mypos") {
    val instancedMap = world.instanceAllocator.getMap(player.tile)
    val tile = player.tile
    val clipboardPosition = "${tile.x}, ${tile.z}, ${tile.height}"
    if (instancedMap == null) {
        player.message(
            "Tile=[<col=42C66C>${tile.x}, ${tile.z}, ${tile.height}</col>], Region=${player.tile.regionId}, Chunk Coords=${player.tile.chunkCoords}, Chunk Hash=${player.tile.chunkCoords.hashCode()} Object=${player.world.getObject(
                tile,
                ObjectType.INTERACTABLE,
            )}",
            type = ChatMessageType.CONSOLE,
        )
    } else {
        val delta = tile - instancedMap.area.bottomLeft
        player.message(
            "Tile=[<col=42C66C>${tile.x}, ${tile.z}, ${tile.height}</col>], Relative=[${delta.x}, ${delta.z}]",
            type = ChatMessageType.CONSOLE,
        )
    }
    // The revision-667 client recognizes this console-only marker and copies the
    // plain X, Z, height triplet to the local Windows clipboard.
    player.message("__RSPS_COPY_POS__:$clipboardPosition", type = ChatMessageType.CONSOLE)
}

on_command("getmultichunks", Privilege.ADMIN_POWER) {
    val multiCombatChunks = world.getMultiCombatChunks()
    print("$multiCombatChunks")
}

on_command("addchunks", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    if (args.size < 4) {
        player.message("Usage: ::addchunks <northEastX> <northEastZ> <southWestX> <southWestZ>")
        return@on_command
    }

    try {
        val northEastX = args[0].toInt()
        val northEastZ = args[1].toInt()
        val southWestX = args[2].toInt()
        val southWestZ = args[3].toInt()

        val chunkHashes = calculateChunkHashes(northEastX, northEastZ, southWestX, southWestZ, player)

        val multiService = world.getService(MultiService::class.java)

        multiService?.appendMultiCombatChunks(chunkHashes)
        player.message("Chunks added successfully.")
    } catch (e: NumberFormatException) {
        player.message("Invalid coordinates. Please ensure all coordinates are integers.")
    }
}

on_command("addregions", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    if (args.isEmpty()) {
        player.message("Usage: ::addregions <regionId1> <regionId2> <regionId3> ...")
        return@on_command
    }

    try {
        val regionIds = args.map { it.toInt() }
        val multiService = world.getService(MultiService::class.java)

        multiService?.appendMultiCombatRegions(regionIds)
        player.message("Regions added successfully.")
    } catch (e: NumberFormatException) {
        player.message("Invalid region ID. Please ensure all region IDs are integers.")
    }
}

fun calculateChunkHashes(
    northEastX: Int,
    northEastZ: Int,
    southWestX: Int,
    southWestZ: Int,
    player: Player,
): MutableList<Int> {
    val chunkHashes = mutableListOf<Int>()

    for (x in southWestX..northEastX step 8) {
        for (z in southWestZ..northEastZ step 8) {
            // Create a Tile object for the current x, z coordinates
            val tile = Tile(x, z)

            // Get the ChunkCoords from the Tile
            val chunkCoord = ChunkCoords.fromTile(tile)
            val hash = chunkCoord.hashCode()

            chunkHashes.add(hash)
            player.message("Adding chunk at [ChunkX: ${chunkCoord.x}, ChunkZ: ${chunkCoord.z}] with hash: $hash")
        }
    }

    return chunkHashes
}

on_command("change", Privilege.ADMIN_POWER) {
    openCharacterCustomizing(player)
}

on_command("close_inter", Privilege.ADMIN_POWER) {
    player.closeFullscreenInterface()
}

/** N620/10 (05-12): 'eat <item id>' - five test scripts (probes/vespula_vrij_t4.sh e.a.) ate with 'as <p> eat 385', a command that
 *  never existed (silently ignored). Runs the item's own Eat/Drink option through the real item path (as the client's click). */
on_command("eat", Privilege.ADMIN_POWER) {
    val id = player.getCommandArgs().firstOrNull()?.toIntOrNull()
    val slot = if (id == null) -1 else player.inventory.rawItems.indexOfFirst { it?.id == id }
    if (id == null || slot < 0) {
        player.message("Usage: ::eat <item id> (the item in your inventory).")
        return@on_command
    }
    val menu = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).inventoryMenu
    val option = menu.indexOfFirst { it.equals("eat", true) || it.equals("drink", true) } + 1
    if (option <= 0) {
        player.message("Item $id has no Eat or Drink option.")
        return@on_command
    }
    val item = player.inventory[slot]!!
    player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM] = java.lang.ref.WeakReference(item)
    player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM_ID] = item.id
    player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT] = slot
    if (!world.plugins.executeItem(player, item.id, option)) player.message("Item $id: no handler for option $option.")
}

/** TESTCMD-CLOSEALL: test scenarios start with 'closeall' (65 lines) but the command never existed (bound=false), so an open
 *  shop/store stayed up into the next scenario. Closes the main window, a tab-area replacement and an input dialog.
 *  CLOSEALL-CHATBOX (08-12: the OSRS Report window 1263 in 752:13 stayed open): also a chatbox window - a waiting dialogue/options
 *  task is ended first (its terminate action closes 752:12/13 as a walk-away does), then whatever still sits there. */
on_command("closeall", Privilege.ADMIN_POWER) {
    player.interruptQueues()
    if (player.interfaces.isOccupied(752, 12)) player.closeComponent(parent = 752, child = 12)
    if (player.interfaces.isOccupied(752, 13)) player.closeComponent(parent = 752, child = 13)
    player.interfaces.optionsOpen = false
    player.closeInputDialog()
    player.closeMainInterface()
    player.closeInterface(InterfaceDestination.TAB_AREA)
}

/** N482 test: ::prayerbook normal|curses|ruinous - switches the prayer book (the Curses are unlocked for the test). */
on_command("prayerbook", Privilege.ADMIN_POWER) {
    val book =
        when (player.getCommandArgs().firstOrNull()?.lowercase()) {
            "curses", "ancient" -> gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.ANCIENT
            "ruinous" -> gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.RUINOUS
            else -> gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.NORMAL
        }
    if (book == gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook.ANCIENT) {
        player.attr[gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.UNLOCKED_ATTR] = true
    }
    gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.switchBook(player, book)
}

on_command("tele", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    var x: Int
    var z: Int
    var height: Int
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::tele 3200 3200</col>",
    ) { values ->
        if (values.size == 1 && values[0].contains(",")) {
            val split = values[0].split(",".toRegex())
            x = split[1].toInt() shl 6 or split[3].toInt()
            z = split[2].toInt() shl 6 or split[4].toInt()
            height = split[0].toInt()
        } else {
            x = values[0].toInt()
            z = values[1].toInt()
            height = if (values.size > 2) values[2].toInt() else 0
        }
        player.moveTo(x, z, height)
        gg.rsmod.plugins.content.diaries.Diaries.staffMoved(player) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
    }
}

on_command("telechunk", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    var chunkX: Int
    var chunkZ: Int
    var height: Int
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::telechunk 200 200</col>",
    ) { values ->
        if (values.size < 2) {
            throw IllegalArgumentException("You must provide both X and Z chunk coordinates.")
        }
        chunkX = values[0].toInt()
        chunkZ = values[1].toInt()
        height = if (values.size > 2) values[2].toInt() else 0

        val worldX = chunkX * 8
        val worldZ = chunkZ * 8

        player.moveTo(worldX, worldZ, height)
        gg.rsmod.plugins.content.diaries.Diaries.staffMoved(player) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
    }
}

on_command("teler", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::teler 12850</col>") { values ->
        val region = values[0].toInt()
        val tile = Tile.fromRegion(region)
        player.moveTo(tile)
        gg.rsmod.plugins.content.diaries.Diaries.staffMoved(player) // DIARY-MELDING-TELEPORT: a staff move is no diary teleport
    }
}

on_command("anim", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::anim 1</col>") { values ->
        val id = values[0].toInt()
        val animCycles = world.getAnimationDelay(id)
        val animDuration = ((world.getAnimationDelay(id) - 1) * 600.0) + 1
        val animFrames = world.getAnimationFrames(id)
        player.animate(id)
        player.message(
            "Animate: $id, Duration: ~ $animDuration ms or $animCycles cycles, Frames: $animFrames",
            type = ChatMessageType.CONSOLE,
        )
    }
}

/** N522 nachtrun deel 2 (skeletal bake proof): `::npcanim <seq>` plays a sequence on the npc nearest to the player (within 10 tiles). */
on_command("npcanim", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::npcanim 16236</col>") { values ->
        val id = values[0].toInt()
        val npc = world.npcs.entries.filterNotNull().filter { it.tile.height == player.tile.height && it.tile.isWithinRadius(player.tile, 10) }
            .minByOrNull { it.tile.getDistance(player.tile) }
        if (npc == null) {
            player.message("No npc within 10 tiles.", type = ChatMessageType.CONSOLE)
            return@tryWithUsage
        }
        npc.animate(id)
        player.message("Npc ${npc.id} (${npc.name}) animates $id, ${world.getAnimationFrames(id)} frames.", type = ChatMessageType.CONSOLE)
    }
}

on_command("render", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::render 1</col>") { values ->
        val id = values[0].toInt()
        player.setRenderAnimation(id, 5)
        player.message("Render Animation: $id", type = ChatMessageType.CONSOLE)
    }
}

on_command("gfx", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::gfx 1</col>") { values ->
        val id = values[0].toInt()
        val height = if (values.size >= 2) values[1].toInt() else 100
        player.graphic(id, height)
        player.message("Graphic: $id", type = ChatMessageType.CONSOLE)
    }
}

on_command("sound", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::sound 1</col>") { values ->
        val id = values[0].toInt()
        player.playSound(id)
        player.message("Sound: $id", type = ChatMessageType.CONSOLE)
    }
}

on_command("avtrace", Privilege.ADMIN_POWER) {
    val trace = gg.rsmod.game.model.AvTrace
    trace.enabled = !trace.enabled
    player.message("AV trace (graphics, sounds, summoning casts) is now ${if (trace.enabled) "on" else "off"}.", type = ChatMessageType.CONSOLE)
}

on_command("jingle", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::jingle 1</col>") { values ->
        val id = values[0].toInt()
        player.playJingle(id)
        player.message("Jingle: $id", type = ChatMessageType.CONSOLE)
    }
}

on_command("song", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::song 1</col>") { values ->
        val id = values[0].toInt()
        player.playSong(id)
        player.message("Song: $id", type = ChatMessageType.CONSOLE)
    }
}

on_command("infrun", Privilege.ADMIN_POWER) {
    player.toggleStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.RUN)
    player.message(
        "Infinite run: ${
            if (!player.hasStorageBit(
                    INFINITE_VARS_STORAGE,
                    InfiniteVarsType.RUN,
                )
            ) {
                "<col=42C66C>disabled</col>"
            } else {
                "<col=178000>enabled</col>"
            }
        }",
        type = ChatMessageType.CONSOLE,
    )
}

on_command("infpray", Privilege.ADMIN_POWER) {
    player.toggleStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.PRAY)
    player.message(
        "Infinite prayer: ${
            if (!player.hasStorageBit(
                    INFINITE_VARS_STORAGE,
                    InfiniteVarsType.PRAY,
                )
            ) {
                "<col=42C66C>disabled</col>"
            } else {
                "<col=178000>enabled</col>"
            }
        }",
        type = ChatMessageType.CONSOLE,
    )
}

on_command("infspec", Privilege.ADMIN_POWER) {
    player.toggleStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.SPEC)
    val on = AttackTab.endless(player)
    if (on) AttackTab.setEnergy(player, 100)
    player.message("Infinite special attack: ${if (on) "<col=178000>enabled</col>" else "<col=42C66C>disabled</col>"}", type = ChatMessageType.CONSOLE)
}

on_command("infhp", Privilege.ADMIN_POWER) {
    player.toggleStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.HP)
    player.message(
        "Infinite hp: ${
            if (!player.hasStorageBit(
                    INFINITE_VARS_STORAGE,
                    InfiniteVarsType.HP,
                )
            ) {
                "<col=42C66C>disabled</col>"
            } else {
                "<col=178000>enabled</col>"
            }
        }",
        type = ChatMessageType.CONSOLE,
    )
}

on_command("invisible", Privilege.ADMIN_POWER) {
    player.invisible = !player.invisible
    player.message(
        "Invisible: ${if (!player.invisible) "<col=42C66C>false</col>" else "<col=178000>true</col>"}",
        type = ChatMessageType.CONSOLE,
    )
}

on_command("camangle", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()

    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::camangle pitch yaw</col>",
    ) { values ->
        val pitch = values[0].toInt()
        val yaw = values[1].toInt()

        player.forceCameraAngle(pitch, yaw)
    }
}

on_command("cammoveto", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()

    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::cammoveto rate x z height step</col>",
    ) { values ->
        val rate = values[0].toInt()
        val x = values[1].toInt()
        val z = values[2].toInt()
        val y = values[3].toInt()
        val step = values[4].toInt()

        player.moveCameraTo(rate, x, z, y, step)
    }
}

on_command("camshake", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()

    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::camshake frequency index time center amplitude</col>",
    ) { values ->
        val frequency = values[0].toInt()
        val index = values[1].toInt()
        val time = values[2].toInt()
        val center = values[3].toInt()
        val amplitude = values[4].toInt()

        player.shakeCamera(frequency, index, time, center, amplitude)
    }
}

on_command("camreset", Privilege.ADMIN_POWER) {
    player.resetCamera()
}

on_command("camresetsmooth", Privilege.ADMIN_POWER) {
    player.resetCameraSmooth()
}

on_command("camlookat", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()

    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::camlookat x z height step speed</col>",
    ) { values ->
        val x = values[0].toInt()
        val z = values[1].toInt()
        val height = values[2].toInt()
        val step = values[3].toInt()
        val speed = values[4].toInt()

        player.cameraLookAt(x, z, height, step, speed)
    }
}

on_command("npc", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::npc id walk-radius</col>",
    ) { values ->
        val id = values[0].toInt()
        val walkradius = if (values.size > 1) values[1].toInt() else 0
        val npc = Npc(id, player.tile, world)
        npc.walkRadius = walkradius
        world.spawn(npc)
        TestSpawnRegistry.trackNpc(npc)
        // LESSEN-HULPMIDDELEN (1) TEGELCHECK (30-11): een npc waarvan een tegel van zijn lichaam geblokkeerd is (clipmap) loopt niet
        // ('no route' = proeffout, geen gamefout) - het commando zegt het zelf, met de tegel erbij.
        val size = npc.getSize().coerceAtLeast(1)
        val blocked =
            (0 until size).flatMap { dx -> (0 until size).map { dz -> player.tile.transform(dx, dz) } }
                .firstOrNull { !TestLib.standable(world, it) }
        if (blocked != null) {
            player.message("[tegelcheck] WARN npc $id (${size}x$size) staat op een geblokkeerde tegel ${blocked.x},${blocked.z} - kies een vrije plek.")
        }
    }
}

on_command("removenpc", Privilege.ADMIN_POWER) {
    val chunk = world.chunks.getOrCreate(player.tile)
    val npc =
        chunk.getEntities<Npc>(player.tile, EntityType.NPC).firstOrNull()
    if (npc != null) {
        world.remove(npc)
        player.message(
            "Removed npc id = <col=e20f00>${npc.id}</col> name = <col=e20f00>${npc.name}</col>.",
            type = ChatMessageType.GAME_MESSAGE,
        )
    } else {
        player.message("No NPC found in the tile your standing on.", type = ChatMessageType.CONSOLE)
        player.message("No NPC found in the tile your standing on.", type = ChatMessageType.GAME_MESSAGE)
    }
}

on_command("obj", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::obj id type rotation</col>",
    ) { values ->
        val id = values[0].toInt()
        val type = if (values.size > 1) values[1].toInt() else 10
        val rot = if (values.size > 2) values[2].toInt() else 0
        val obj = DynamicObject(id, type, rot, player.tile)
        world.spawn(obj)
        TestSpawnRegistry.trackObject(obj)
    }
}

on_command("tempobj", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::obj id type rotation timer</col>",
    ) { values ->
        val id = values[0].toInt()
        val type = if (values.size > 1) values[1].toInt() else 10
        val rot = if (values.size > 2) values[2].toInt() else 0
        val timer = if (values.size > 3) values[3].toInt() else 0
        val obj = DynamicObject(id, type, rot, player.tile)
        world.spawnTemporaryObject(obj, timer)
    }
}

on_command("changeobj", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::changeobj objectId objectX objectZ objectRotation newRotation</col>",
    ) { values ->
        val currentObjectId = values[0].toInt()
        val currentX = values[1].toInt()
        val currentZ = values[2].toInt()
        val currentRotation = values[3].toInt()

        val newRotation = if (values.size > 4) values[4].toInt() else -1
        val newX = if (values.size > 5) values[5].toInt() else -1
        val newZ = if (values.size > 6) values[6].toInt() else -1
        val newObjectId = if (values.size > 7) values[7].toInt() else -1
        val wait = 3
        player.transformObject(
            currentObjectId,
            currentX,
            currentZ,
            currentRotation,
            newObjectId,
            newX,
            newZ,
            newRotation,
            wait,
        )
    }
}

on_command("removeobj", Privilege.ADMIN_POWER) {
    val chunk = world.chunks.getOrCreate(player.tile)
    val obj =
        chunk.getEntities<GameObject>(player.tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).firstOrNull()
    if (obj != null) {
        world.remove(obj)
        player.message("Removed object id = <col=e20f00>${obj.id}</col>.", type = ChatMessageType.GAME_MESSAGE)
    } else {
        player.message("No object found in the tile your standing on.", type = ChatMessageType.CONSOLE)
        player.message("No object found in the tile your standing on.", type = ChatMessageType.GAME_MESSAGE)
    }
}

on_command("master", Privilege.ADMIN_POWER) {
    for (i in gg.rsmod.plugins.content.mechanics.removed.RemovedSkills.activeSkills(player)) {
        player.skills.setBaseLevel(i, 99)
    }
    player.calculateAndSetCombatLevel()
}

// ---- Deadman test commands (owner retest 2026-09-16) ----

/** Shows the Deadman zone state of the current tile: guarded city name, Wilderness level or "Dangerous". */
on_command("zone") {
    val zone = gg.rsmod.plugins.content.mechanics.pvp.GuardedZones.zoneAt(player.tile)
    val wild = player.tile.getWildernessLevel()
    val text =
        when {
            wild > 0 -> "Wilderness level $wild (death zone)"
            zone != null -> "Guarded: ${zone.name} (safe zone)"
            else -> "Dangerous (death zone)"
        }
    player.message("Tile ${player.tile.x},${player.tile.z},${player.tile.height}: $text", type = ChatMessageType.CONSOLE)
    player.message("Tile ${player.tile.x},${player.tile.z},${player.tile.height}: $text", type = ChatMessageType.GAME_MESSAGE)
}

/**
 * `skullme`: the real 5-minute Deadman PK skull, so guards/HUD/teleport rules can be tested alone.
 * `skullme <colour>` (owner 2026-10-09 Q9, for photos): the same skull with its timer, shown in that colour - the five Deadman
 * tiers the client draws (DeadmanIcons: the cache's own white/red frames are never drawn), white = the white-grey iron tier,
 * yellow-eyed like any skulled player; `skullme off` = the real risk colour again (the timer runs on).
 */
on_command("skullme", Privilege.ADMIN_POWER) {
    val colour = player.getCommandArgs().firstOrNull()?.lowercase()
    if (colour == null) {
        gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.applyTestSkull(player)
        player.message("You are now PK-skulled for 5 minutes.", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    val icons =
        mapOf(
            "white" to SkullIcon.DMM_LOW_RISK_SKULLED, "bronze" to SkullIcon.DMM_VERY_LOW_RISK_SKULLED,
            "green" to SkullIcon.DMM_MEDIUM_RISK_SKULLED, "blue" to SkullIcon.DMM_HIGH_RISK_SKULLED,
            "red" to SkullIcon.DMM_VERY_HIGH_RISK_SKULLED,
        )
    val risk = gg.rsmod.plugins.content.mechanics.pvp.RiskSkull
    if (colour == "off") {
        player.attr.remove(risk.ADMIN_ICON)
        risk.refresh(player)
        player.message("Your skull shows your real risk again.", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    val icon = icons[colour]
    if (icon == null) {
        player.message("Usage: skullme [${icons.keys.joinToString("|")}|off]", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    player.attr[risk.ADMIN_ICON] = icon.id
    gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.applyTestSkull(player)
    risk.refresh(player)
    player.message("You are PK-skulled for 5 minutes with a $colour skull (skullme off = your real colour).", type = ChatMessageType.GAME_MESSAGE)
}

/**
 * `lootkeys <1-5>` (owner 2026-10-09 Q9, for photos): puts that many loot keys in your inventory (empty keys on free key
 * slots, LootKeys.KEY_IDS), so the skull shows the key count; `lootkeys 0` takes the empty ones away again.
 */
on_command("lootkeys", Privilege.ADMIN_POWER) {
    val keys = gg.rsmod.plugins.content.mechanics.pvp.LootKeys
    val wanted = player.getCommandArgs().firstOrNull()?.toIntOrNull()
    if (wanted == null || wanted !in 0..keys.MAX_KEYS) {
        player.message("Usage: lootkeys <0-${keys.MAX_KEYS}>", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    if (wanted == 0) {
        val slots = keys.slots(player)
        var removed = 0
        keys.KEY_IDS.forEachIndexed { i, id -> if (slots[i].isEmpty() && player.inventory.remove(id, 1).hasSucceeded()) removed++ }
        player.message("Removed $removed empty loot key(s).", type = ChatMessageType.GAME_MESSAGE)
    } else {
        var added = 0
        for (i in keys.freeSlots(player)) {
            if (keys.heldKeyIndexes(player).size >= wanted) break
            if (player.inventory.add(keys.KEY_IDS[i], 1).hasSucceeded()) added++
        }
        player.message("You now carry ${keys.heldKeyIndexes(player).size} loot key(s) (+$added).", type = ChatMessageType.GAME_MESSAGE)
    }
    gg.rsmod.plugins.content.mechanics.pvp.RiskSkull.refresh(player)
}

/** Teleports to Deadman guard post n (1-based) and names its city; without a number lists the count per city. */
on_command("guardpost", Privilege.ADMIN_POWER) {
    val posts = gg.rsmod.plugins.content.mechanics.pvp.GuardPosts.ALL
    val args = player.getCommandArgs()
    val index = args.firstOrNull()?.toIntOrNull()
    if (index == null || index !in 1..posts.size) {
        posts.groupBy { it.city }.forEach { (city, list) ->
            val first = posts.indexOf(list.first()) + 1
            player.message("$city: posts $first-${first + list.size - 1}", type = ChatMessageType.GAME_MESSAGE)
        }
        player.message("Usage: guardpost <1-${posts.size}>", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    val post = posts[index - 1]
    val tile = gg.rsmod.plugins.content.mechanics.pvp.CityGuards.nearestWalkable(world, post.tile) ?: post.tile
    player.moveTo(tile)
    player.message("Guard post $index/${posts.size}: ${post.city} (${if (post.ranged) "ranged" else "melee"}) at ${tile.x},${tile.z}", type = ChatMessageType.GAME_MESSAGE)
}

/** Owner retest aid (2026-09-18): state of every Deadman guard within 15 tiles - target, facing, patrol. */
on_command("guardinfo", Privilege.ADMIN_POWER) {
    val lines = gg.rsmod.plugins.content.mechanics.pvp.CityGuards.describeNearby(world, player.tile)
    if (lines.isEmpty()) player.message("No Deadman guards within 15 tiles.", type = ChatMessageType.GAME_MESSAGE)
    lines.forEach { player.message(it, type = ChatMessageType.GAME_MESSAGE) }
}
on_command("drainskills", Privilege.DEV_POWER) {
    for (i in 0 until player.skills.maxSkills) {
        player.skills.setCurrentLevel(i, 1)
    }
}

on_command("restore", Privilege.ADMIN_POWER) {
    player.setCurrentLifepoints(player.getMaximumLifepoints())
    player.runEnergy = 100.0
    AttackTab.setEnergy(player, 100)
    // N609 13-11 (owner: 'restore commando dat die geen range en melee reset bij potion drinken'): only DRAINED stats come back up
    // to their real level; a potion boost (super combat, ranging) above it stays, so test bots fight with real boosts.
    for (i in 0 until player.skills.maxSkills) {
        val max = player.skills.getMaxLevel(i)
        if (player.skills.getCurrentLevel(i) < max) player.skills.setCurrentLevel(i, max)
    }
    // N609 14-11 (nachtrun ronde 8, testbot 'You need to recharge your Prayer at an altar.' midden in een gevecht): prayer POINTS are a
    // separate counter (Prayers PRAYER_POINTS_VARP 2382) - resetting the Prayer level alone left them at 0. Fill them as a prayer potion would.
    player.setCurrentPrayerPoints(player.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.PRAYER))
    player.message("You have been given restored stats.", type = ChatMessageType.GAME_MESSAGE)
    player.message("You have been given restored stats.", type = ChatMessageType.CONSOLE)
}

on_command("reset", Privilege.ADMIN_POWER) {
    for (i in 0 until player.skills.maxSkills) {
        player.skills.setBaseLevel(i, if (i == Skills.CONSTITUTION) 10 else 1)
    }
    player.calculateAndSetCombatLevel()
}

on_command("setxp", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::setlvl 0 99</col> or <col=42C66C>::setlvl attack 99</col>",
    ) { values ->
        var skill: Int
        try {
            skill = values[0].toInt()
        } catch (e: NumberFormatException) {
            var name = values[0].lowercase()
            when (name) {
                "con" -> name = "construction"
                "hp" -> name = "hitpoints"
                "craft" -> name = "crafting"
                "hunt" -> name = "hunter"
                "slay" -> name = "slayer"
                "pray" -> name = "prayer"
                "mage" -> name = "magic"
                "fish" -> name = "fishing"
                "herb" -> name = "herblore"
                "rc" -> name = "runecrafting"
                "fm" -> name = "firemaking"
            }
            skill = Skills.getSkillForName(world, player.skills.maxSkills, name)
        }
        if (gg.rsmod.plugins.content.mechanics.removed.RemovedSkills.isRemoved(skill)) {
            player.message("Dungeoneering is removed from this server.", type = ChatMessageType.CONSOLE)
            return@tryWithUsage
        }
        if (skill != -1) {
            val oldLevel = player.skills.getMaxLevel(skill)
            val oldTotal = player.skills.calculateTotalLevel
            val experience = values[1].toDouble()
            player.skills.setBaseXp(skill, experience)
            val increment = player.skills.getMaxLevel(skill) - oldLevel
            if (increment > 0) {
                player.attr[LAST_TOTAL_LEVEL] = oldTotal
                player.attr[LEVEL_UP_SKILL_ID] = skill
                player.attr[LEVEL_UP_INCREMENT] = increment
                world.plugins.executeSkillLevelUp(player)
            }
            player.message(
                "You have set your ${Skills.getSkillName(world, skill)} experience to: $experience!",
                type = ChatMessageType.CONSOLE,
            )
        } else {
            player.message("Could not find skill with identifier: ${values[0]}", type = ChatMessageType.CONSOLE)
        }
    }
}

on_command("setlvl", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::setlvl 0 99</col> or <col=42C66C>::setlvl attack 99</col>",
    ) { values ->
        var skill: Int
        try {
            skill = values[0].toInt()
        } catch (e: NumberFormatException) {
            var name = values[0].lowercase()
            when (name) {
                "con" -> name = "construction"
                "hp" -> name = "hitpoints"
                "craft" -> name = "crafting"
                "hunt" -> name = "hunter"
                "slay" -> name = "slayer"
                "pray" -> name = "prayer"
                "mage" -> name = "magic"
                "fish" -> name = "fishing"
                "herb" -> name = "herblore"
                "rc" -> name = "runecrafting"
                "fm" -> name = "firemaking"
            }
            skill = Skills.getSkillForName(world, player.skills.maxSkills, name)
        }
        if (gg.rsmod.plugins.content.mechanics.removed.RemovedSkills.isRemoved(skill)) {
            player.message("Dungeoneering is removed from this server.", type = ChatMessageType.CONSOLE)
            return@tryWithUsage
        }
        if (skill != -1) {
            val level = values[1].toInt()
            val oldLevel = player.skills.getMaxLevel(skill)
            val oldTotal = player.skills.calculateTotalLevel
            player.skills.setBaseLevel(skill, level)
            val increment = player.skills.getMaxLevel(skill) - oldLevel
            if (increment > 0) {
                player.attr[LAST_TOTAL_LEVEL] = oldTotal
                player.attr[LEVEL_UP_SKILL_ID] = skill
                player.attr[LEVEL_UP_INCREMENT] = increment
                world.plugins.executeSkillLevelUp(player)
            }
            // N620/13 (05-12): a LOWER level never reached the level-up path, so the combat level stayed (a 'combat 3' test player was
            // still 126 and no cowardly npc attacked him - WOESTIJN-AGGRO). Recalculate it for every change.
            player.calculateAndSetCombatLevel()
            player.message(
                "You have set your ${Skills.getSkillName(world, skill)} level to: $level!",
                type = ChatMessageType.CONSOLE,
            )
        } else {
            player.message("Could not find skill with identifier: ${values[0]}", type = ChatMessageType.CONSOLE)
        }
    }
}

on_command("item", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::item 4151 1</col> or <col=42C66C>::item 4151</col>",
    ) { values ->
        val item = values[0].toInt()
        val amount = if (values.size > 1) Math.min(Int.MAX_VALUE.toLong(), values[1].parseAmount()).toInt() else 1
        if (gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.adminSpawn(player, item)) return@tryWithUsage
        if (item < world.definitions.getCount(ItemDef::class.java)) {
            val def = world.definitions.get(ItemDef::class.java, Item(item).toUnnoted(world.definitions).id)
            // ITEM-CMD-REMOVED (owner 05-12 'corrupt moest toch uit de game'): removed/unobtainable items are not spawned either.
            if (gg.rsmod.plugins.content.mechanics.removed.RemovedItems.blocksSpawn(world.definitions.get(ItemDef::class.java, item))) {
                player.message("${def.name} ($item) is removed from the game and cannot be spawned.", type = ChatMessageType.CONSOLE)
                return@tryWithUsage
            }
            val result = player.inventory.add(item = item, amount = amount, assureFullInsertion = false)
            player.message(
                "You have spawned <col=42C66C>${DecimalFormat().format(
                    result.completed,
                )} x ${def.name}</col></col> ($item).",
                type = ChatMessageType.CONSOLE,
            )
        } else {
            player.message("Item $item does not exist in cache.", type = ChatMessageType.CONSOLE)
        }
    }
}

/** Easy admin item spawn: ::spawn dragon claws 1 or ::spawn dragon_claws 1. */
on_command("spawn", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example: <col=42C66C>::spawn dragon claws 1</col>") { values ->
        if (values.isEmpty()) return@tryWithUsage
        val parsedAmount = values.lastOrNull()?.toIntOrNull()
        val amount = parsedAmount?.coerceAtLeast(1) ?: 1
        val nameParts = if (parsedAmount != null && values.size > 1) values.dropLast(1) else values.toList()
        val query = nameParts.joinToString(" ").replace("_", " ").trim().lowercase()
        if (query.isBlank()) return@tryWithUsage
        val count = world.definitions.getCount(ItemDef::class.java)
        val exact = (0 until count).firstNotNullOfOrNull { id ->
            world.definitions.getNullable(ItemDef::class.java, id)?.takeIf { it.name.equals(query, ignoreCase = true) }?.let { id to it }
        }
        val match = exact ?: (0 until count).firstNotNullOfOrNull { id ->
            world.definitions.getNullable(ItemDef::class.java, id)?.takeIf { it.name.lowercase().contains(query) }?.let { id to it }
        }
        if (match == null) {
            player.message("No item found for '$query'. Use ::itemsearch $query.", type = ChatMessageType.CONSOLE)
            return@tryWithUsage
        }
        if (gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.adminSpawn(player, match.first)) return@tryWithUsage
        if (gg.rsmod.plugins.content.mechanics.removed.RemovedItems.blocksSpawn(match.second)) {
            player.message("${match.second.name} (${match.first}) is removed from the game and cannot be spawned.", type = ChatMessageType.CONSOLE)
            return@tryWithUsage
        }
        val result = player.inventory.add(match.first, amount, assureFullInsertion = false)
        player.message("Spawned ${result.completed} x ${match.second.name} (id ${match.first}).", type = ChatMessageType.CONSOLE)
    }
}

on_command("give", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::give item_name amount, end with #n or #noted for noted spawn, replace (3) with .3 or (g) with .g</col>",
    ) { values ->
        val noted = values[0].endsWith(".noted") || values[0].endsWith(".n")
        val item =
            values[0]
                .replace("[", "")
                .replace("]", "")
                .replace("(", "")
                .replace(")", "")
                .replace(",", "'")
                .replace("_", " ")
                .replace(".6", " (6)")
                .replace(".5", " (5)")
                .replace(".4", " (4)")
                .replace(".3", " (3)")
                .replace(".2", " (2)")
                .replace(".1", " (1)")
                .replace(".e", " (e)")
                .replace(".i", " (i)")
                .replace(".g", " (g)")
                .replace(
                    ".or",
                    " (or)",
                ).replace(
                    ".sp",
                    " (sp)",
                ).replace(
                    ".t",
                    " (t)",
                ).replace(".u", " (u)")
                .replace(".unf", " (unf)")
                .replace(".noted", "")
                .replace(".n", "")
        val amount = if (values.size > 1) Math.min(Int.MAX_VALUE.toLong(), values[1].parseAmount()).toInt() else 1
        var foundItem = false
        val showDef = true
        for (i in 0..world.definitions.getCount(ItemDef::class.java)) {
            val def = world.definitions.getNullable(ItemDef::class.java, i)
            if (def != null) {
                if (def.name.lowercase() == item.lowercase() && !foundItem) {
                    if (gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.adminSpawn(player, i)) return@tryWithUsage
                    val result =
                        player.inventory.add(
                            item = if (noted) def.noteLinkId else i,
                            amount = amount,
                            assureFullInsertion = false,
                        )
                    val s = StringBuilder()
                    s.append("You have spawned ")
                    if (amount > 1) {
                        s.append("<col=42C66C>${DecimalFormat().format(result.completed)}</col> x")
                    }
                    if (noted) {
                        s.append(" noted")
                    }
                    s.append("<col=42C66C> ${def.name}</col> (Id: <col=42C66C>$i</col>).")
                    player.message(
                        s.toString(),
                        type = ChatMessageType.CONSOLE,
                    )
                    if (showDef) {
                        val str = StringBuilder()
                        str.append("appearanceId: <col=42C66C>${def.appearanceId}</col> ")
                        str.append("maleWornModel: <col=42C66C>${def.maleWornModel}</col> ")
                        str.append("maleWornModel2: <col=42C66C>${def.maleWornModel2}</col><br> ")
                        str.append("equipSlot: <col=42C66C>${def.equipSlot}</col> ")
                        str.append("equipType: <col=42C66C>${def.equipType}</col> ")
                        str.append("cost: <col=42C66C>${def.cost}</col><br>")
                        player.message(
                            str.toString(),
                            type = ChatMessageType.CONSOLE,
                        )
                        for (j in 0 until def.inventoryMenu.size) {
                            if (def.inventoryMenu[j] == null) {
                                continue
                            }
                            player.message(
                                "Inventory option <col=42C66C>$j</col>: <col=42C66C>${def.inventoryMenu[j]}</col><br>",
                                type = ChatMessageType.CONSOLE,
                            )
                        }
                        for (k in 0 until def.groundMenu.size) {
                            if (def.groundMenu[k] == null) {
                                continue
                            }
                            player.message(
                                "Ground option <col=42C66C>$k</col>: <col=42C66C>${def.groundMenu[k]}</col><br>",
                                type = ChatMessageType.CONSOLE,
                            )
                        }
                    }
                    foundItem = true
                }
            }
        }
        if (!foundItem) {
            player.message("Item <col=e20f00>$item</col> does not exist in cache.", type = ChatMessageType.CONSOLE)
        }
    }
}

on_command("get_item_look", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::get_item_look item_name</col>",
    ) { values ->
        val itemName = values[0].replace("_", " ")
        var foundItem = false
        for (i in 0 until world.definitions.getCount(ItemDef::class.java)) {
            val def = world.definitions.getNullable(ItemDef::class.java, i)
            if (def != null && def.name.equals(itemName, ignoreCase = true)) {
                // Fetch appearanceId using getEquipId method
                val appearanceId = def.appearanceId

                // Displaying only appearanceId information
                player.message(
                    "AppearanceId for <col=42C66C>${def.name}</col> (Id: <col=42C66C>$i</col>) is <col=42C66C>$appearanceId</col>",
                    type = ChatMessageType.CONSOLE,
                )

                foundItem = true
                break
            }
        }
        if (!foundItem) {
            player.message("Item <col=e20f00>$itemName</col> does not exist in cache.", type = ChatMessageType.CONSOLE)
        }
    }
}

on_command("set_item_look", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::set_item_look item_id new_appearance_id</col>",
    ) { values ->
        if (values.size < 2) {
            player.message(
                "Invalid number of arguments. Usage: ::set_item_look item_id new_appearance_id",
                type = ChatMessageType.CONSOLE,
            )
            return@tryWithUsage
        }

        val itemId = values[0].toIntOrNull()
        val newAppearanceId = values[1].toIntOrNull()

        if (itemId == null || newAppearanceId == null) {
            player.message(
                "Invalid arguments. Both item_id and new_appearance_id must be integers.",
                type = ChatMessageType.CONSOLE,
            )
            return@tryWithUsage
        }

        val itemDef = world.definitions.getNullable(ItemDef::class.java, itemId)
        if (itemDef == null) {
            player.message("Item with ID <col=e20f00>$itemId</col> does not exist.", type = ChatMessageType.CONSOLE)
        } else {
            // Update the appearanceId
            itemDef.appearanceId = newAppearanceId
            player.message(
                "Updated appearanceId of item <col=42C66C>${itemDef.name}</col> (Id: <col=42C66C>$itemId</col>) to <col=42C66C>$newAppearanceId</col>",
                type = ChatMessageType.CONSOLE,
            )
        }
    }
}

on_command("food", Privilege.ADMIN_POWER) {
    player.inventory.add(item = Items.MANTA_RAY, amount = player.inventory.freeSlotCount)
}

on_command("varp", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::varp 173 1</col>") { values ->
        val varp = values[0].toInt()
        val state = values[1].toInt()
        val oldState = player.getVarp(varp)
        player.setVarp(varp, state)
        player.message(
            "Set varp (<col=42C66C>$varp</col>) from <col=42C66C>$oldState</col> to <col=42C66C>${
                player.getVarp(
                    varp,
                )
            }</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("varc", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::varc 173 1</col>") { values ->
        val varc = values[0].toInt()
        val state = values[1].toInt()
        val oldState = player.getVarc(varc)
        player.setVarc(varc, state)
        player.message(
            "Set varc (<col=42C66C>$varc</col>) from <col=42C66C>$oldState</col> to <col=42C66C>$state</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("object_varbit", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::object_varbit 8151</col>",
    ) { values ->
        val objectId = values[0].toInt()
        val objectDef = player.world.definitions.get(ObjectDef::class.java, objectId)
        val varbit = objectDef.varbit
        val varp =
            player.world.definitions
                .get(VarbitDef::class.java, varbit)
                .varp

        player.message(
            "Varbit for object <col=42C66C>$objectId</col>: <col=42C66C>$varbit</col> in varp <col=42C66C>$varp</col>.",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("varbit", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::varbit 5451 1</col>",
    ) { values ->
        val varbit = values[0].toInt()
        val state = values[1].toInt()
        val oldState = player.getVarbit(varbit)
        player.setVarbit(varbit, state)
        player.message(
            "Set varbit (<col=42C66C>$varbit</col>) from <col=42C66C>$oldState</col> to <col=42C66C>${
                player.getVarbit(
                    varbit,
                )
            }</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("getvarbit", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::getvarbit 5451</col>",
    ) { values ->
        val varbit = values[0].toInt()
        val state = player.getVarbit(varbit)
        player.message(
            "Get varbit (<col=42C66C>$varbit</col>): <col=42C66C>$state</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("getvarbits", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::getvarbits 83</col>",
    ) { values ->
        val varp = values[0].toInt()
        val varbits = mutableListOf<VarbitDef>()
        val totalVarbits = world.definitions.getCount(VarbitDef::class.java)
        for (i in 0 until totalVarbits) {
            val varbit = world.definitions.getNullable(VarbitDef::class.java, i)
            if (varbit?.varp == varp) {
                varbits.add(varbit)
            }
        }
        player.message("Varbits for varp <col=42C66C>$varp</col>:")
        varbits.forEach { varbit ->
            player.message(
                "  ${varbit.id} [bits ${varbit.startBit}-${varbit.endBit}] [current ${player.getVarbit(varbit.id)}]",
                type = ChatMessageType.CONSOLE,
            )
        }
    }
}

on_command("getvarp", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::getvarp 83</col>",
    ) { values ->
        val varp = values[0].toInt()
        val state = player.getVarp(varp)
        player.message(
            "Get varp (<col=42C66C>$varp</col>): <col=42C66C>$state</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("interface", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::interface 214</col>",
    ) { values ->
        val component = values[0].toInt()
        player.openInterface(component, InterfaceDestination.MAIN_SCREEN)
        player.message("Opening interface <col=42C66C>$component</col>", type = ChatMessageType.CONSOLE)
    }
}
on_command("componenttext", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::interface 214</col>",
    ) { values ->
        val interfaceId = values[0].toInt()
        val componentId = values[1].toInt()
        val text = values[2]
        player.setComponentText(interfaceId, componentId, text)
        player.message(
            "Set Text <col=42C66C>$text</col> to componentId:<col=42C66C>$componentId</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

/**
 * `clip [x z [height]]`: the server's collision of a tile and its eight neighbours, with every loc on them and the fields the
 * 667 client's own collision uses (blockwalk, breakroutefinding, shape, rotation, size). Owner priority #1 2026-10-03 (stuck /
 * noclip): the same lines go to the server log, so a report can be compared tile by tile with the client's `[walktrace]`.
 */
on_command("clip", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val centre =
        if (args.size >= 2) {
            Tile(args[0].toInt(), args[1].toInt(), if (args.size >= 3) args[2].toInt() else player.tile.height)
        } else {
            player.tile
        }
    val lines = gg.rsmod.plugins.content.mechanics.traversal.CollisionProbe.describe(world, centre)
    lines.forEach { line ->
        player.message(line, type = ChatMessageType.CONSOLE)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.NPCPATH) { "clip ${player.username}: $line" }
    }
}

// ::itembox <item> <amountOrZoom> - shows the item message box (interface 519) to check how a model fits (N522 fee box, 2026-11-04).
on_command("itembox", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val item = args.getOrNull(0)?.toIntOrNull() ?: 995
    val amount = args.getOrNull(1)?.toIntOrNull() ?: 1
    player.queue { itemMessageBox("itembox item=$item amountOrZoom=$amount", item = item, amountOrZoom = amount) }
}

on_command("equ", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::equ 3 19709</col>") { values ->
        val id = values[1].toInt()
        val slot = values[0].toInt()
        if (id < 0) {
            // `equ <slot> -1` empties the slot (it threw on the -1 item definition).
            player.equipment[slot] = null
            player.message("Equipment slot <col=42C66C>($slot)</col> emptied.", type = ChatMessageType.CONSOLE)
        } else if (id < world.definitions.getCount(ItemDef::class.java)) {
            val def = world.definitions.get(ItemDef::class.java, Item(id).toUnnoted(world.definitions).id)
            player.equipment[slot] = Item(id)
            player.message(
                "You have equipped <col=42C66C>${def.name}</col> ($id) to equipment slot <col=42C66C>($slot)</col>.",
                type = ChatMessageType.CONSOLE,
            )
            // A weapon put in by this command attacked with the previous weapon's type (night run 2026-10-11: a Bow of
            // Faerdhinen swung as melee after a Colossal blade); refresh it as the equip route does.
            if (slot == EquipmentType.WEAPON.id) player.sendWeaponComponentInformation()
        } else {
            player.message("Item $id does not exist in cache.", type = ChatMessageType.CONSOLE)
        }
    }
}

on_command("hit", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::hit 10</col>") { values ->
        val damage = values[0].toInt()
        player.hit(damage = damage, type = HitType.MAGIC)
    }
}

on_command("bank", Privilege.ADMIN_POWER) {
    // SPELER-20261205-2/07: '::bank box' = the deposit box screen (scenario Bank/SPELER-20261205-2-07 without walking to one).
    if (player.getCommandArgs().firstOrNull()?.lowercase() == "box") {
        gg.rsmod.plugins.content.inter.bank.Bank.openDepositBox(player)
        return@on_command
    }
    player.openBank()
}

on_command("shop", Privilege.ADMIN_POWER) {
    player.openShop("Edgeville General Store")
}

on_command("varps", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::varps 10 20 1</col>") {
        values ->
        val varpStart = values[0].toInt()
        val varpEnd = values[1].toInt()
        val value = values[2].toInt()

        for (i in varpStart..varpEnd) {
            try {
                val oldVarp = player.getVarp(i)
                player.setVarp(i, value)
                player.message(
                    "Set varp (<col=42C66C>$i</col>) from <col=42C66C>$oldVarp</col> to <col=42C66C>${
                        player.getVarp(
                            i,
                        )
                    }</col>",
                    type = ChatMessageType.CONSOLE,
                )
            } catch (_: Exception) {
                player.message("Failed to set varp $i", type = ChatMessageType.CONSOLE)
            }
        }
    }
}

on_command("varbits", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(player, args, "Invalid format! Example of proper command <col=42C66C>::varbits 10 20 1</col>") {
        values ->
        val varbitStart = values[0].toInt()
        val varbitEnd = values[1].toInt()
        val value = values[2].toInt()

        for (i in varbitStart..varbitEnd) {
            try {
                val oldVarbit = player.getVarbit(i)
                player.setVarbit(i, value)
                player.message(
                    "Set varbit (<col=42C66C>$i</col>) from <col=42C66C>$oldVarbit</col> to <col=42C66C>${
                        player.getVarbit(
                            i,
                        )
                    }</col>",
                    type = ChatMessageType.CONSOLE,
                )
            } catch (_: Exception) {
                player.message("Failed to set varbit $i", type = ChatMessageType.CONSOLE)
            }
        }
    }
}

on_command("getvarc", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::getvarc 83</col>",
    ) { values ->
        val varc = values[0].toInt()
        val state = player.getVarc(varc)
        player.message(
            "Get varc (<col=42C66C>$varc</col>): <col=42C66C>$state</col>",
            type = ChatMessageType.CONSOLE,
        )
    }
}

on_command("unlocksong", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    tryWithUsage(
        player,
        args,
        "Invalid format! Example of proper command <col=42C66C>::unlocksong 83</col>",
    ) { values ->
        val trackId = values[0].toInt()
        player.unlockSong(trackId)
    }
}

on_command("resettracks", Privilege.ADMIN_POWER) {
    world.getService(RegionMusicService::class.java)?.musicTrackVarps?.forEach {
        if (it == -1) return@forEach
        player.setVarp(it, 0)
    }
}

on_command("unlockalltracks", Privilege.ADMIN_POWER) {
    world.getService(RegionMusicService::class.java)?.musicTrackVarps?.forEach {
        if (it == -1) return@forEach
        player.setVarp(it, -1)
    }
}

on_command("instanceregion", Privilege.ADMIN_POWER) {
    val baseX = (player.tile.regionId shr 8 and 0xFF) shl 6
    val baseZ = (player.tile.regionId and 0xFF) shl 6

    val bottomLeftTile = Tile(baseX, baseZ)
    val topRightTile = Tile(baseX + 63, baseZ + 63)

    val areaToCopy =
        Area(
            bottomLeftTile.x,
            bottomLeftTile.z,
            topRightTile.x + 8,
            topRightTile.z + 8,
        )
    val instancedChunkSet = generateInstance(areaToCopy)
    val instancedMapConfigurationBuilder = InstancedMapConfiguration.Builder()
    instancedMapConfigurationBuilder.addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT)
    instancedMapConfigurationBuilder.setOwner(player.uid)
    instancedMapConfigurationBuilder.setExitTile(world.gameContext.home)
    val instancedMapConfiguration = instancedMapConfigurationBuilder.build()
    val instancedChunk = world.instanceAllocator.allocate(player.world, instancedChunkSet, instancedMapConfiguration)!!

    player.queue {
        player.teleportTo(instancedChunk.area.bottomLeftX + 21, instancedChunk.area.bottomLeftZ + 19)
    }
}

fun generateInstance(mainMapArea: Area): InstancedChunkSet {
    val numChunksX = (mainMapArea.topRightX - mainMapArea.bottomLeftX) / 8
    val numChunksZ = (mainMapArea.topRightZ - mainMapArea.bottomLeftZ) / 8
    val instanceChunkSet = InstancedChunkSet.Builder()
    for (x in (0 until numChunksX)) {
        for (z in (0 until numChunksZ)) {
            for (height in 0..3) {
                instanceChunkSet.set(
                    chunkX = (x),
                    chunkZ = (z),
                    height = (height),
                    rot = 0,
                    copy =
                        Tile(
                            x = (mainMapArea.bottomLeftX + (x * 8)),
                            z = (mainMapArea.bottomLeftZ + (z * 8)),
                            height = (height),
                        ),
                )
            }
        }
    }
    return instanceChunkSet.build()
}

fun displayKillCounts(
    player: Player,
    killCounts: Map<String, Int>,
    title: String,
) {
    // Open interface
    player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 275)
    player.setComponentText(interfaceId = 275, component = 2, title)

    // Clear components for displaying data
    for (i in 16..315) {
        player.setComponentText(interfaceId = 275, component = i, "")
    }

    // Display kill counts
    killCounts.entries.forEachIndexed { index, (npcName, count) ->
        player.setComponentText(
            interfaceId = 275,
            component = 17 + index,
            "$npcName: ${NumberFormat.getNumberInstance(java.util.Locale.ENGLISH).format(count)}",
        )
    }
}

fun tryWithUsage(
    player: Player,
    args: Array<String>,
    failMessage: String,
    tryUnit: Function1<Array<String>, Unit>,
) {
    try {
        tryUnit.invoke(args)
    } catch (e: NumberFormatException) {
        // A typed argument that is not a number ("10345:", "+") is a typo, not a server crash: usage line only.
        player.message(failMessage, type = ChatMessageType.CONSOLE)
    } catch (e: IndexOutOfBoundsException) {
        // Too few arguments typed: same.
        player.message(failMessage, type = ChatMessageType.CONSOLE)
    } catch (e: Exception) {
        player.message(failMessage, type = ChatMessageType.CONSOLE)
        gg.rsmod.game.model.Trace.crash("command", e)
    }
}

fun getArgumentLine(
    args: Array<String>,
    offset: Int,
    length: Int,
): String {
    val sb = StringBuilder()
    for (i in offset until length) {
        if (i != offset) {
            sb.append(" ")
        }
        sb.append(args[i])
    }
    return sb.toString()
}

// Function to retrieve the player's area name based on region ID
fun getAreaName(player: Player): String {
    // Get the region ID of the player's current tile
    return when (player.tile.regionId) {
        // Begin Region Mapping
        9270 ->
            "Eagles' Peak"
        9526, 9782, 9525, 9781, 9780 ->
            "Tree Gnome Stronghold"
        10039 ->
            "Barbarian Outpost"
        10038, 10036, 10037, 10294 ->
            "Kandarin"
        10293 ->
            "Fishing Guild"
        9779, 10035 ->
            "West Ardougne"
        10291, 10547, 10292, 10548 ->
            "East Ardougne"
        10803 ->
            "Witchaven"
        10804 ->
            "Legends' Guild"
        10549 ->
            "Ranging Guild"
        10550 ->
            "McGrubor's Wood"
        10806, 10805 ->
            "Seers' Village"
        11061, 11062, 11317 ->
            "Catherby"
        10033 ->
            "Tree Gnome Village"
        10032, 10288 ->
            "Yanille"
        10545 ->
            "Port Khazard"
        10802, 10801, 11058, 11057, 11313, 11569, 10645, 10644, 10900, 10899, 10901 ->
            "Brimhaven"
        11056, 11312, 11568, 11055, 11311, 11567, 11823, 11054, 11566, 11822, 11053, 11309, 11565, 11821 ->
            "Karamja"
        11310 ->
            "Shilo Village"
        11318 ->
            "White Wolf Mountain"
        11319, 11575 ->
            "Burthorpe"
        11574, 11573 ->
            "Taverley"
        11830 ->
            "Near Goblin Village"
        12086 ->
            "Edgeville Monastery"
        12342 ->
            "Edgeville"
        12598 ->
            "Grand Exchange"
        12854 ->
            "Near Varrock Palace"
        13110 ->
            "Lumber Yard"
        11829 ->
            "North of Falador"
        11828, 12084, 11827 ->
            "Falador"
        12083 ->
            "Falador Farm"
        11570, 11826 ->
            "Rimmington"
        12082, 12081 ->
            "Port Sarim"
        11825, 11824 ->
            "Mudskipper Point"
        12337 ->
            "Wizards' Tower"
        12085 ->
            "Near Dwarven Mine"
        12341 ->
            "Barbarian Village"
        12597 ->
            "West Varrock"
        12853 ->
            "East Varrock"
        13109 ->
            "East of Varrock"
        12596 ->
            "Near Champions' Guild"
        12852 ->
            "South of Varrock"
        13108 ->
            "South east of Varrock"
        12593, 12849, 12693, 12949 ->
            "Lumbridge Swamp"
        12850, 12851, 12595, 12950, 13206 ->
            "Lumbridge"
        12594 ->
            "Behind Lumbridge Castle"
        12338, 12339 ->
            "Draynor Village"
        12340 ->
            "Near Draynor Manor"
        13107 ->
            "Al Kharid Mine"
        13363 ->
            "Mage Training Arena"
        13362 ->
            "Duel Arena"
        13106, 13105, 13361 ->
            "Al Kharid"
        12591, 12590, 12589, 12588, 12587, 12848, 12847, 12846, 12845, 12844, 12843, 13104, 13103, 13102, 13101, 13100,
        13099, 13355, 13356, 13357, 13358, 13359, 13360, 13872, 13871, 13870,
        ->
            "Kharidian Desert"
        13366, 13622 ->
            "Paterdomus"
        13623 ->
            "Slayer Tower"
        13878 ->
            "Canifis"
        13879, 13621, 13877, 13620, 13876, 13619, 13875, 13618, 13874, 13873, 14129, 14130, 14133, 14134, 14135, 14389,
        14390, 14391,
        ->
            "Morytania"
        14131, 14231, 16217 ->
            "Barrows"
        14385, 14386, 14387, 14388, 14132, 14642, 14644 ->
            "Meiyerditch"
        14647, 14646, 14645 ->
            "Port Phasmatys"
        11417, 11673, 11416, 11672, 11671, 11928 ->
            "Taverley Dungeon"
        11929, 12185, 12184, 12183, 11927 ->
            "Dwarven Mine"
        12444, 12443, 12442, 12186, 12441, 12698, 12954, 13210 ->
            "Edgeville Dungeon"
        11831, 11832, 11833, 11834, 11835, 11836, 11837, 12087, 12089, 12090, 12091, 12092, 12093, 12343, 12344, 12345,
        12346, 12347, 12348, 12349, 12599, 12600, 12601, 12602, 12603, 12604, 12605, 12855, 12856, 12857, 12858, 12859,
        12860, 12861, 13111, 13112, 13113, 13114, 13115, 13116, 13117, 13367, 13368, 13369, 13370, 13371, 13372, 13373,
        ->
            "the Wilderness"
        // End Region Mapping
        else -> "Unknown Area, Region ID: " + player.tile.regionId
        // if region ID returns any value not in this mapping, displays this string.
    }
}

/**
 * R04.2 diagnostic: manual re-trigger of the same census [gg.rsmod.game.model.npc.NpcCensus]
 * writes automatically on every boot (see `debug-npc-census` in dev-settings.yml, World.postLoad)
 * - covers every NPC definition in the cache, not only currently-spawned instances. Useful to
 * refresh ./npc_inventory.csv after spawning new content without a full restart.
 */
on_command("npc_inventory", Privilege.OWNER_POWER) {
    val summary = gg.rsmod.game.model.npc.NpcCensus.writeCsv(world)
    player.message(summary, type = ChatMessageType.CONSOLE)
}
/**
 * Owner-only object census. It cross-references cached object options with
 * registered object and item-on-object handlers.
 */
on_command("object_inventory", Privilege.OWNER_POWER) {
    val summary = gg.rsmod.game.model.obj.ObjectCensus.writeCsv(world)
    player.message(summary, type = ChatMessageType.CONSOLE)
}

/**
 * R12.1: owner-only maxtest - maxes/recalculates skills and combat level, restores HP/prayer/
 * run/spec (same fields `::restore` already sets), grants a safe non-exclusive baseline
 * melee/ranged/magic kit (see [grantTestGearKit]) and coins. Deliberately does NOT touch quest
 * state - use `::completequests` separately, which only marks the actually-implemented quests
 * done, never fabricated ones.
 */
on_command("maxtest", Privilege.OWNER_POWER) {
    for (i in gg.rsmod.plugins.content.mechanics.removed.RemovedSkills.activeSkills(player)) {
        player.skills.setBaseLevel(i, 99)
    }
    player.calculateAndSetCombatLevel()
    player.setCurrentLifepoints(player.getMaximumLifepoints())
    player.setCurrentPrayerPoints(player.getMaximumPrayerPoints())
    player.runEnergy = 100.0
    AttackTab.setEnergy(player, 100)
    player.inventory.add(Items.COINS_995, 10_000_000)
    val granted = grantTestGearKit(player)
    player.message(
        "maxtest: all skills set to 99, combat recalculated, stats restored, 10m coins and " +
            "$granted gear-kit items granted.",
        type = ChatMessageType.CONSOLE,
    )
}

/**
 * R12.2: re-grants the same baseline kit without re-maxing skills - for when test gear is
 * lost/broken/traded away. Deliberately non-exclusive real 2011 items only (Rune melee, Rune
 * crossbow + bolts, Mystic magic set) - no dragon claws/Torva/whip/boots/etc., since R06.9
 * requires those stay earned through their real exclusive routes; a testgear command must
 * never become a shortcut around that.
 */
on_command("testgear", Privilege.OWNER_POWER) {
    val granted = grantTestGearKit(player)
    player.message("testgear: $granted baseline melee/ranged/magic kit items granted.", type = ChatMessageType.CONSOLE)
}

/**
 * Owner 2026-09-29: puts the OSRS-ported gear test list (data/cfg/osrs_gear_testlist.txt, lines "item <id> <amount>",
 * groups headed "# ===== NAME (n) =====") into the bank. "osrsgear" = every group, "osrsgear <nr>" = one group,
 * "osrsgear list" = the group numbers. The file is read on every use, so editing it needs no rebuild.
 */
on_command("osrsgear", Privilege.OWNER_POWER) {
    val file = java.io.File("./data/cfg/osrs_gear_testlist.txt")
    if (!file.exists()) {
        player.message("osrsgear: ${file.path} not found.", type = ChatMessageType.CONSOLE)
        return@on_command
    }
    val groups = mutableListOf<Pair<String, MutableList<Pair<Int, Int>>>>()
    file.readLines().forEach { line ->
        val header = Regex("^# =+ (.+?) \\(\\d+\\) =+").find(line)
        val entry = Regex("^item (\\d+) (\\d+)").find(line)
        when {
            header != null -> groups.add(header.groupValues[1] to mutableListOf())
            entry != null && groups.isNotEmpty() ->
                groups.last().second.add(entry.groupValues[1].toInt() to entry.groupValues[2].toInt())
        }
    }
    val arg = player.getCommandArgs().firstOrNull()
    if (arg == "list") {
        groups.forEachIndexed { i, (name, items) ->
            player.message("${i + 1}. $name (${items.size})", type = ChatMessageType.CONSOLE)
        }
        return@on_command
    }
    val chosen = arg?.toIntOrNull()?.let { listOfNotNull(groups.getOrNull(it - 1)) } ?: groups
    var added = 0
    val failed = mutableListOf<Int>()
    chosen.forEach { (_, items) ->
        items.forEach { (id, amount) ->
            if (player.bank.add(id, amount, assureFullInsertion = false).hasSucceeded()) added++ else failed.add(id)
        }
    }
    player.message(
        "osrsgear: $added items in je bank gezet (${chosen.joinToString { it.first }}).",
        type = ChatMessageType.CONSOLE,
    )
    if (failed.isNotEmpty()) {
        player.message("osrsgear: ${failed.size} niet gelukt (bank vol?): ${failed.take(20).joinToString()}", type = ChatMessageType.CONSOLE)
    }
}

fun grantTestGearKit(player: Player): Int {
    val kit =
        listOf(
            Items.RUNE_FULL_HELM to 1, Items.RUNE_PLATEBODY to 1, Items.RUNE_PLATELEGS to 1,
            Items.RUNE_KITESHIELD to 1, Items.RUNE_SCIMITAR to 1,
            Items.RUNE_CROSSBOW to 1, Items.ADAMANT_BOLTS to 1000,
            Items.MYSTIC_HAT to 1, Items.MYSTIC_ROBE_TOP to 1, Items.MYSTIC_ROBE_BOTTOM to 1, Items.STAFF_OF_AIR to 1,
        )
    var granted = 0
    kit.forEach { (item, amount) ->
        if (player.inventory.add(item, amount, assureFullInsertion = false).hasSucceeded()) {
            granted++
        }
    }
    return granted
}

/**
 * R12.2: marks every actually-implemented quest ([gg.rsmod.plugins.content.quests.Quest.quests]
 * - a real self-registering list of the 12 quest impls that exist in this codebase, not a
 * fabricated "all quests" claim) as finished. Sets the completion varp/varbit straight to
 * `quest.stages` first - what [gg.rsmod.plugins.content.quests.finishedQuest] (what other
 * content, e.g. Lost City's dragon-item gate, actually checks) requires - since each quest's
 * own `finishQuest()` only advances the stage by 1 from wherever it currently is, which would
 * under-shoot for a player who never played any of it. `finishQuest()` is still called
 * afterwards for its real authored item/xp/quest-point rewards.
 */
/**
 * R12.2: removes ONLY npcs/objects placed via `::npc`/`::obj` this session
 * ([TestSpawnRegistry]) - never touches real world content, since those are the only spawns
 * ever registered there.
 */
on_command("clearspawns", Privilege.OWNER_POWER) {
    val (npcCount, objCount) = TestSpawnRegistry.clear(world)
    player.message("clearspawns: removed $npcCount test npc(s) and $objCount test object(s).", type = ChatMessageType.CONSOLE)
}

/** Owner 2026-10-11: besides the owner, only these moderators may use `::completequests`. */
val COMPLETE_QUESTS_MODERATORS = setOf("hakim", "sous")

on_command("completequests", Privilege.MOD_POWER) {
    if (!player.privilege.powers.contains(Privilege.OWNER_POWER) && player.username.lowercase() !in COMPLETE_QUESTS_MODERATORS) {
        player.message("You can't use this command.", type = ChatMessageType.CONSOLE)
        return@on_command
    }
    var count = 0
    gg.rsmod.plugins.content.quests.Quest.quests.forEach { quest ->
        if (quest is gg.rsmod.plugins.content.quests.foundation.ShortQuest && quest.ownSteps) {
            // PROJECT48: a bracket mini-quest keeps its step apart from the cache variable; setStage completes the list entry.
            quest.setStage(player, quest.completedValue)
        } else if (quest.usesVarbits) {
            player.setVarbit(quest.questId, quest.stages)
        } else {
            player.setVarp(quest.questId, quest.stages)
        }
        quest.finishQuest(player)
        count++
    }
    player.message("completequests: completed $count implemented quests.", type = ChatMessageType.CONSOLE)
}

/**
 * Diagnostic: logs every outbound packet (opcode/type/size/message) at INFO so a client-side
 * "Connection lost" caused by a stream desync can be traced to the exact packet.
 */
on_command("packettrace", Privilege.ADMIN_POWER) {
    val enabled = !gg.rsmod.game.protocol.GameMessageEncoder.traceOutbound
    gg.rsmod.game.protocol.GameMessageEncoder.traceOutbound = enabled
    player.message("Outbound packet trace: ${if (enabled) "<col=178000>enabled</col>" else "<col=42C66C>disabled</col>"}", type = ChatMessageType.CONSOLE)
}

/** `poisonme [venom|burn]` (admin, HUD tests): poison at 6 (OSRS weapon poison start), venom, or one burn - for the infoboxes. */
on_command("poisonme", Privilege.ADMIN_POWER) {
    when (player.getCommandArgs().firstOrNull()) {
        "venom" -> gg.rsmod.plugins.content.mechanics.poison.Venom.envenom(player)
        "burn" -> gg.rsmod.plugins.content.items.osrs.Burns.apply(player)
        else -> gg.rsmod.plugins.content.mechanics.poison.Poison.poison(player, 6)
    }
}

/**
 * DMM-HUD-OSRS (04-12): `::protection [minutes|off]` - test: sets (default 60) or ends the new-player protection, to see the OSRS HUD
 * "Protection" / "56min" (DeadmanHud.zoneText) and the PvP gate in the test client.
 */
on_command("protection", Privilege.ADMIN_POWER) {
    val arg = player.getCommandArgs().firstOrNull()?.lowercase()
    if (arg == "off") {
        player.timers.remove(gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER)
        player.message("Protection removed.", type = ChatMessageType.GAME_MESSAGE)
        return@on_command
    }
    val minutes = (arg?.toIntOrNull() ?: 60).coerceIn(1, 60)
    player.timers[gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER] = minutes * 100
    player.attr[gg.rsmod.game.model.attr.PROTECTION_FORFEITED_ATTR] = false
    player.message("Protection set to $minutes minutes.", type = ChatMessageType.GAME_MESSAGE)
}

// RUNELITE-PLUGINS-12/07 (test tool): ::killnpc <id> - the nearest npc with that id within 15 tiles takes one hit of its remaining
// hitpoints from this player, so it dies the normal way (kill count, drops, respawn, Boss Timers) without a long fight.
on_command("killnpc", Privilege.ADMIN_POWER) {
    val id = player.getCommandArgs().firstOrNull()?.toIntOrNull()
    if (id == null) {
        player.message("Usage: ::killnpc <npc id>", type = ChatMessageType.CONSOLE)
        return@on_command
    }
    val npc = world.npcs.entries.filterNotNull()
        .filter { it.id == id && !it.isDead() && it.tile.isWithinRadius(player.tile.x, player.tile.z, player.tile.height, 15) }
        .minByOrNull { it.tile.getDistance(player.tile) }
    if (npc == null) {
        player.message("No npc $id within 15 tiles.", type = ChatMessageType.CONSOLE)
        return@on_command
    }
    val hp = npc.getCurrentLifepoints().coerceAtLeast(1)
    player.dealHit(target = npc, minHit = hp.toDouble(), maxHit = hp.toDouble() + 0.01, landHit = true, delay = 1, hitType = HitType.REGULAR_HIT)
    player.message("killnpc: hit ${npc.def.name} (${npc.id}) for $hp.", type = ChatMessageType.CONSOLE)
}

// RUNELITE-PLUGINS-12/27 testtooling (nachtrun 06-12): '::gitem <id> [amount] [dx] [dz]' drops a ground item of the player's own
// (no spawn file is written, unlike ::add_item) - for Ground Items / Loot Beams photos in a test client.
on_command("gitem", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val id = args.getOrNull(0)?.toIntOrNull()
    if (id == null) {
        player.message("Usage: ::gitem <id> [amount] [dx] [dz]")
        return@on_command
    }
    val amount = args.getOrNull(1)?.toIntOrNull() ?: 1
    val dx = args.getOrNull(2)?.toIntOrNull() ?: 0
    val dz = args.getOrNull(3)?.toIntOrNull() ?: 0
    world.spawn(GroundItem(id, amount, player.tile.transform(dx, dz), owner = player))
}
