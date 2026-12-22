package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig
import gg.rsmod.plugins.content.newplayer.SummoningKit

/*
 * The new-player foundation (owner 2026-09-26): the permanent quest choices window, the npcs of the eight short quests, and the login work that keeps
 * the quest list right (cohort, OSRS list entries, "unfinished quests on top").
 */

NewPlayerConfig.reload()
FoundationQuests.register()

// ------------------------------------------------------------------------------------------------------ login

on_login {
    // The legacy cohort's quests and the OSRS list entries are completed by QuestStatus.login (quest_tab.plugin.kts).
    // Owner 2026-09-26: quest lamps are inventory items; lamps that waited at the Quest Guide are handed out once.
    FoundationRewards.itemiseOldLamps(player)
    FoundationQuests.applyQuestListOrder(player)
}

// The short quests' fight steps: the owner's kill of a quest foe completes the step (QuestFights).
on_npc_killed { killer, npc -> QuestFights.onKilled(killer, npc) }

// The quest bosses' own mechanics (QuestBosses: Dessous, Kamil, Damis, Fareed, Elvarg).
QuestBosses.SCRIPTS.forEach { script ->
    on_npc_combat(*script.ids) {
        npc.queue { script.handleSpecialCombat(this) }
    }
}

// Quest Helper (QuestHelper): arrows to the tracked quest's next step, and fight-step bosses appearing on arrival.
on_login {
    QuestHelper.Panel.forget(player)
    if (QuestHelper.needsTimer(player)) QuestHelper.start(player)
    QuestHelperPanel.push(player, force = true, list = true)
}

// The Quest Helper side panel (QuestHelperPanel, client RspsQuestHelper): its buttons send these.
on_command("questpanel") {
    val args = player.getCommandArgs()
    val quest = args.getOrNull(1)?.toIntOrNull()?.let { slot -> FoundationQuests.HELPERS.firstOrNull { it.slot == slot } }
    when (args.getOrNull(0)) {
        "list" -> player.attr.remove(QuestHelperPanel.VIEW)
        "view" -> if (quest != null) player.attr[QuestHelperPanel.VIEW] = quest.slot
        "track" -> if (quest != null) {
            player.attr.remove(QuestHelperPanel.VIEW)
            QuestHelper.track(player, quest)
        }
        "stop" -> {
            // "Stop helper" keeps it off until the player starts it again (as the quest list's Toggle Map Hint does).
            player.attr[QuestHelper.OFF] = true
            QuestHelper.stop(player)
            // CLUEHELPER-WEGKLIKKEN 29-11: "Stop helper" also closes a helped clue (reading the scroll again brings it back).
            if (gg.rsmod.plugins.content.scrolls.ClueHelper.active(player)) gg.rsmod.plugins.content.scrolls.ClueHelper.end(player)
        }
        "travel" -> {
            val target = quest?.let { QuestHelperPanel.travelTarget(player, it) }
            if (quest != null && target != null && QuestHelperPanel.inHall(player)) {
                player.queue { travel(target.first, target.second, target.third) }
            } else {
                player.message("You can only travel to a quest from the Grand Exchange.")
            }
        }
    }
    QuestHelperPanel.push(player, force = true)
}

on_timer(QuestHelper.TIMER) {
    QuestHelper.tick(player)
    if (QuestHelper.needsTimer(player)) player.timers[QuestHelper.TIMER] = QuestHelper.INTERVAL
}

on_command("questhelper") {
    val quest = QuestHelper.tracked(player) ?: FoundationQuests.HELPERS.firstOrNull { FoundationQuests.inProgress(player, it) }
    if (quest == null) {
        player.message("You have no quest in progress to track.")
    } else {
        QuestHelper.toggle(player, quest)
    }
}

// Admin test tool (2026-10-07, "play every quest"): the account becomes a new-player ("choice") account with every short
// quest, choice and reward record back at the start, so the quests can be replayed (use it on the test server: it saves
// nothing there). Unlocks already held stay.
on_command("questreset", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    player.attr[QuestChoices.COHORT] = QuestChoices.CHOICE
    ChoiceGroup.values().forEach { player.attr.remove(it.key) }
    FoundationQuests.SHORT.forEach { quest ->
        player.attr.remove(FoundationRewards.rewardedKey(quest))
        quest.setStage(player, 0)
    }
    QuestHelper.stop(player, silent = true)
    player.attr.remove(QuestHelper.OFF)
    gg.rsmod.plugins.content.quests.QuestStatus.sync(player)
    player.message("Quest reset: all eight short quests and the quest choices are open again.")
}

// DMM-ARMAGEDDON D7 test tool (test server only): this account follows the quest brackets of a new account (photo quests locked
// until their bracket, storylines open again). Level the account (::setlevel) to walk through the brackets.
on_command("armageddonquests", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) return@on_command player.message("Only on the test server.")
    if (player.getCommandArgs().getOrNull(0) == "status") {
        val photo = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.filter { it.slot in QuestBrackets.PHOTO_SLOTS }
        val done = photo.filter { gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, it.name) }
        player.message(
            "brackettest cohort=${QuestChoices.cohort(player)} bracket=${gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of(player).label} " +
                "photo=${done.size}/${photo.size} rfd=${QuestBrackets.rfdSubquests(player)} open=${QuestBrackets.openChoices(player).joinToString(",") { it.bracket.label }}",
        )
        player.message("brackettest locked=${(photo - done.toSet()).joinToString(",") { it.name }.take(400)}")
        return@on_command
    }
    QuestBrackets.resetForTest(player)
    player.message("Quest brackets on: bracket ${gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.of(player).label}, photo quests locked until their bracket.")
}

// Admin test tools (2026-10-07): `talknpc <id> [option]` clicks the nearest such npc's option exactly as the client does
// (the conformance bots' OpNpc packet, real handler and walk), `questguide` opens "Choose your path".
on_command("talknpc", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val id = args.getOrNull(0)?.toIntOrNull() ?: return@on_command player.message("talknpc <npc id> [option 1-5]")
    val option = args.getOrNull(1)?.toIntOrNull() ?: 1
    var best: gg.rsmod.game.model.entity.Npc? = null
    player.world.npcs.forEach { n ->
        if (n.id == id && n.tile.height == player.tile.height && n.tile.isWithinRadius(player.tile, 40) &&
            (best == null || n.tile.getDistance(player.tile) < best!!.tile.getDistance(player.tile))
        ) {
            best = n
        }
    }
    val npc = best ?: return@on_command player.message("No npc $id within 40 tiles.")
    val client = player as? gg.rsmod.game.model.entity.Client ?: return@on_command
    gg.rsmod.plugins.content.cmd.conformance.Bots.npcOption(client, npc, option)
}

on_command("questguide", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    QuestGuideUi.open(player)
}

// SPELER-20261211-5 (owner 2026-12-13): the Quest Tutor is gone - every quest starts at its own npc in the world. His other jobs:
// the Summoning start is Pikkupstix's (SummoningKit.offer), the permanent quest choices open from the quest list (QuestTabDetails),
// a bracket's storyline from Combat Brackets and the trip to a quest's start from the Quest Helper panel ("questpanel travel").

// ---- "Choose your path" (QuestGuideUi): the permanent quest choices as one window ----
on_button(interfaceId = QuestGuideUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.CLOSE) {
    QuestGuideUi.close(player)
}
on_interface_close(interfaceId = QuestGuideUi.INTERFACE_ID) {
    QuestGuideUi.onClosed(player)
}
for (r in 0 until gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.ROWS) {
    on_button(interfaceId = QuestGuideUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.rowBase(r) + gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.ROW_CONFIRM) {
        QuestGuideUi.clickConfirm(player, r)
    }
    for (c in 0 until gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.CARDS) {
        on_button(interfaceId = QuestGuideUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.cardBase(r, c)) {
            QuestGuideUi.clickCard(player, r, c)
        }
    }
}
on_button(interfaceId = QuestGuideUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.YES) {
    QuestGuideUi.clickYes(player)
}
on_button(interfaceId = QuestGuideUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.QuestGuideInterfaceImportTool.NO) {
    QuestGuideUi.clickNo(player)
}
suspend fun QueueTask.travel(place: String, destination: Tile, npc: Int? = null) {
    if (options("Send me to $place.", "I'll find my own way.", title = "Travel") != 1) return
    // Beside the npc the player is sent to (FoundationQuests.landing), so it can be reached on foot.
    val tile = FoundationQuests.landing(player.world, npc, destination)
    // Owner 2026-09-26/27: a Dangerous destination always asks first (interface 382).
    if (!gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.confirmQuestTravel(this, tile)) return
    player.canTeleport(TeleportType.MODERN) { player.teleport(tile, TeleportType.MODERN, exact = tile != destination) }
}

// ------------------------------------------------------------------------------------- the quests' own npcs

FoundationQuests.NPC_POSTS.forEach { post ->
    spawn_npc(npc = post.npc, x = post.tile.x, z = post.tile.z, height = post.tile.height, walkRadius = 0, direction = post.facing)
    on_npc_option(npc = post.npc, option = "talk-to") {
        player.queue {
            if (!FoundationQuests.talk(this, post.npc)) chatNpc(*post.idle.toTypedArray(), facialExpression = FacialExpression.CALM_TALK)
        }
    }
}

// PROJECT48 F3: the npcs of the bracket mini-quests (spawned when they have a post, always bound to the quest talk).
// Npcs that another binding of this file already owns (one Talk-to plugin per npc): their quest talk runs through that binding.
val alreadyBound =
    FoundationQuests.NPC_POSTS.map { it.npc }.toSet() +
        setOf(Npcs.BRUNDT_THE_CHIEFTAIN, Npcs.GARKOR, Npcs.ANITA, Npcs.EDMOND, Npcs.KING_ARTHUR, Npcs.SIR_LANCELOT, BeneathCursedSands.startNpc)
val bracketNpcs = gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests.NPCS.filter { it.npc !in alreadyBound }
// One npc can stand on several posts (Lazim): every post is spawned once (two quests can share it: Awowogei), the Talk-to is bound once.
bracketNpcs.distinctBy { it.npc to it.tile }.forEach { post -> post.tile?.let { spawn_npc(npc = post.npc, x = it.x, z = it.z, height = it.height, walkRadius = 0, direction = post.facing) } }
// An npc whose cache definition has no Talk-to cannot be bound (boot error 21-11, Achietties 796): skipped with a warning (dossier BRACKET-QUESTS).
// Achietties (796, Heroes' Quest start): the server's decoder reads his option list as ["w?"] (the client cache has "Talk-to") - set it.
world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, Npcs.ACHIETTIES)?.let { def ->
    if (def.options.none { it.equals("talk-to", ignoreCase = true) }) def.options = arrayOf("Talk-to", null, null, null, null)
}
val talkable = { id: Int -> world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, id)?.options?.any { it.equals("talk-to", ignoreCase = true) } == true }
bracketNpcs.map { it.npc }.distinct().filterNot(talkable).forEach { println("[P48] WARNING: npc $it has no Talk-to option in the cache: its bracket quest cannot be talked to") }
bracketNpcs.filter { talkable(it.npc) }.groupBy { it.npc }.values.map { group -> group.firstOrNull { it.extra != null } ?: group.first() }.forEach { post ->
    on_npc_option(npc = post.npc, option = "talk-to") {
        player.queue {
            if (FoundationQuests.talk(this, post.npc)) return@queue
            // No quest business: an unlock hand-out of this npc (ONTGR) first, else its idle lines.
            if (post.extra?.invoke(this) == true) return@queue
            chatNpc(*post.idle.toTypedArray(), facialExpression = FacialExpression.CALM_TALK)
        }
    }
}

// QUEST-LAMP 22-12: npcs that only give a lost quest item back (QuestItemReclaim). Kael on his OSRS tile in the old Myreque hideout; the
// ghost at the Goblin Cave entrance, where this server fights Bouncer; the Dark Mage already stands in West Ardougne (spawns_9779).
spawn_npc(npc = Npcs.KAEL_FORSHAW_7675, x = 3624, z = 9630, direction = Direction.SOUTH)
spawn_npc(npc = QuestItemReclaim.GENERALS_SHADOW_GHOST, x = 2621, z = 3391, direction = Direction.WEST)
mapOf(
    Npcs.KAEL_FORSHAW_7675 to "The Myreque thanks you for all you have done.",
    QuestItemReclaim.GENERALS_SHADOW_GHOST to "Woooo... It is quiet here without Bouncer.",
    Npcs.DARK_MAGE to "Leave me to my studies.",
).forEach { (id, idle) ->
    on_npc_option(npc = id, option = "talk-to") {
        player.queue { if (!QuestItemReclaim.talk(this, id)) chatNpc(idle, facialExpression = FacialExpression.CALM_TALK) }
    }
}

// King Arthur and Sir Lancelot already stand in Camelot (spawns_11062) but had nothing to say.
on_npc_option(npc = Npcs.KING_ARTHUR, option = "talk-to") {
    player.queue {
        if (!FoundationQuests.talk(this, Npcs.KING_ARTHUR)) {
            chatNpc("Welcome to Camelot. The Round Table is always glad of", "a brave soul.", facialExpression = FacialExpression.HAPPY)
        }
    }
}

on_npc_option(npc = Npcs.SIR_LANCELOT, option = "talk-to") {
    player.queue {
        if (!FoundationQuests.talk(this, Npcs.SIR_LANCELOT)) {
            chatNpc("I am Sir Lancelot, the greatest knight in the land.", "Try not to swoon.", facialExpression = FacialExpression.SNOBBY)
        }
    }
}

// Npcs of the longer short quests that stand in the world already but had nothing to say (owner 2026-09-26).
mapOf(
    Npcs.BRUNDT_THE_CHIEFTAIN to listOf("Welcome to Rellekka, outerlander. Mind your", "manners in my longhall."),
    Npcs.GARKOR to listOf("The 10th squad stands ready. Ook!", "Er - I mean, at your service."),
    Npcs.ANITA to listOf("It's so peaceful by the Grand Tree now.", "Thank you for everything."),
    // Edmond already stands in East Ardougne (spawns_10292); the quest used to spawn a second one next to him.
    Npcs.EDMOND to listOf("Ardougne is quieter these days, thank Saradomin.", "Elena sends her regards from Prifddinas."),
    // N462 Beneath Cursed Sands starts at Jamila's stall in Sophanem (spawns_13099); her OSRS greeting (Transcript:Beneath Cursed Sands).
    BeneathCursedSands.startNpc to listOf("Hello there. Looking to buy some of my wares?"),
).forEach { (id, idle) ->
    // N462 07-11 testclient: Jamila stands behind her stall's counter (Sophanem market) - talk across it like OSRS.
    on_npc_option(npc = id, option = "talk-to", lineOfSightDistance = if (id == BeneathCursedSands.startNpc) 2 else -1) {
        player.queue {
            if (!FoundationQuests.talk(this, id)) chatNpc(*idle.toTypedArray(), facialExpression = FacialExpression.CALM_TALK)
        }
    }
}

// Lunar Diplomacy (OSRS Wiki quick guide): "Cannot equip any different equipment when fighting Me".
can_equip_any_item { p, _ ->
    val foe = QuestFights.active(p)
    if (foe != null && foe.id == Npcs.ME) {
        p.message("You can't change your equipment in the dream world.")
        false
    } else {
        true
    }
}
// N211 (owner 2026-10-22): quest foes that rise from an item used on an object (Dessous: the blessed pot on the Vampyre tomb).
on_item_on_obj(obj = DESSOUS_TOMB, item = Items.BLESSED_POT_4665) {
    if (!QuestFights.trigger(player, Items.BLESSED_POT_4665, DESSOUS_TOMB)) player.message("Nothing interesting happens.")
}
