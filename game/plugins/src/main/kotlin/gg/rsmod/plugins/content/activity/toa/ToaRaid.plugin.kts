package gg.rsmod.plugins.content.activity.toa

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.mechanics.death.SafeDeath

SafeDeath.register { player -> ToaLobby.of(player.world).raid(player.uid)?.contains(player) == true }
// N462: every raid room is multi-combat (see ToaMap.CACHE_REGIONS); instance tiles resolve through these copy sources.
ToaMap.CACHE_REGIONS.forEach { region -> set_multi_combat_region(region) }
// OSRS Wiki Tombs of Amascut (Mechanics): "It is not possible to cast standard spellbook utility spells inside the raid (with the exception of
// Telekinetic Grab and Monster Inspect), although utility spells from the Lunar spellbook do work." Teleports are not utility spells.
// ONZEKER: the refusal message is not in the sources.
gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.register { p, action ->
    if (action == gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL && ToaLobby.of(p.world).raid(p.uid)?.contains(p) == true)
        "You can't use that spell here." else null
}

can_attack { attacker, target ->
    val raidA = (attacker as? Player)?.let { ToaLobby.of(world).raid(it.uid) }
    val raidB = (target as? Player)?.let { ToaLobby.of(world).raid(it.uid) }
    if (raidA == null && raidB == null) true
    else world.instanceAllocator.getMap(attacker.tile) === world.instanceAllocator.getMap(target.tile) &&
        !(attacker is Player && target is Player) &&
        (attacker !is Player || raidA?.canFight(attacker) == true) &&
        (target !is Player || raidB?.canFight(target) == true)
}

ToaPath.values().forEach { path ->
    arrayOf("Enter", "Quick-Enter").forEach { option ->
        val unselectedSource = when (path) {
            ToaPath.SCABARAS -> 46156; ToaPath.APMEKEN -> 46159; ToaPath.CRONDIS -> 46162; ToaPath.HET -> 46165
        }
        listOfNotNull(path.door, ToaIds.loc(unselectedSource)).distinct().forEach { door ->
            on_obj_option(door, option) {
                val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_obj_option
                player.queue {
                    if (!raid.checkpoints.offered(player.uid) || ToaUi.confirmSupplies(this)) raid.enterChallenge(player, path)
                }
            }
        }
        on_obj_option(path.bossDoor, option) { ToaLobby.of(world).raid(player.uid)?.enterBoss(player, path) }
    }
}

arrayOf("Pass", "Quick-Pass").forEach { option ->
    on_obj_option(ToaLocs.BARRIER, option) {
        ToaLobby.of(world).raid(player.uid)?.passBarrier(player, player.getInteractingGameObj())
    }
}

mapOf(ToaLocs.KEPHRI_CRYSTAL to ToaPath.SCABARAS, ToaLocs.AKKHA_CRYSTAL to ToaPath.HET,
    ToaLocs.BABA_CRYSTAL to ToaPath.APMEKEN, ToaLocs.ZEBAK_CRYSTAL to ToaPath.CRONDIS).forEach { (id, path) ->
    arrayOf("Use", "Quick-Use").forEach { option ->
        // <boss>_teleport (cache2686 loc.sym): the crystal in the room's entrance takes the party over the arena's invisible wall.
        // Plain adjacent reach: a line-of-sight range failed on Akkha's solid 2x2 crystal ('I can't reach that!', 07-11 testclient).
        on_obj_option(id, option) { ToaLobby.of(world).raid(player.uid)?.crystal(player, path) }
    }
}

on_obj_option(ToaLocs.WARDENS_CRYSTAL, "Use") { ToaLobby.of(world).raid(player.uid)?.crystal(player, null) }

// The closed root 46167 has no options in cache2686; ToaScene swaps in the imported open door 46168 (Enter/Quick-Enter) once all paths are done.
on_obj_option(ToaLocs.WARDENS, 1) { ToaLobby.of(world).raid(player.uid)?.enterWardens(player) }
on_obj_option(ToaLocs.WARDENS, 2) { ToaLobby.of(world).raid(player.uid)?.enterWardens(player) }
ToaIds.loc(46168)?.let { id ->
    arrayOf("Enter", "Quick-Enter").forEach { option ->
        on_obj_option(id, option) {
            val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_obj_option
            player.queue {
                if (!raid.checkpoints.offered(player.uid) || ToaUi.confirmSupplies(this)) raid.enterWardens(player)
            }
        }
    }
}

on_obj_option(ToaLocs.EXIT, "Leave") { ToaLobby.of(world).leaveRaid(player) }
on_obj_option(ToaLocs.WARDENS_EXIT, "Leave") { ToaLobby.of(world).leaveRaid(player) }
listOf(ToaLocs.KEPHRI_EXIT, ToaLocs.AKKHA_EXIT, ToaLocs.BABA_EXIT, ToaLocs.ZEBAK_EXIT).forEach { id ->
    on_obj_option(id, "Leave") { ToaLobby.of(world).leaveRaid(player) }
}

listOfNotNull(ToaIds.loc(44786), ToaIds.loc(44787), ToaIds.loc(44790)).distinct().forEach { id ->
    on_obj_option(id, 1) { ToaLobby.of(world).raid(player.uid)?.openChest(player, player.getInteractingGameObj()) }
}

// Wiki Sarcophagus (Osmumten): 44826 (unique) = Open, 44934 (opened) = Search.
listOf(44826 to "Open", 44934 to "Search").forEach { (osrs, option) ->
    ToaIds.loc(osrs)?.let { id ->
        on_obj_option(id, option) { ToaLobby.of(world).raid(player.uid)?.openSarcophagus(player, player.getInteractingGameObj()) }
    }
}

// cache2686 2/9/11689: Osmumten after a demi-boss, ops Talk-to / Proceed (ToaScene.BOSS_OSMUMTEN).
ToaNpcs.TOA_OSMUMTEN_VIS.localId?.let { id ->
    arrayOf("Talk-to", "Proceed").forEach { option ->
        on_npc_option(id, option) {
            val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_npc_option
            if (option == "Proceed") raid.proceed(player) else player.queue {
                chatNpc(ToaDialogues.DEMI, npc = id)
                raid.proceed(player) // revalidates room/membership after the dialogue
            }
        }
    }
}

// cache2686 11690 Osmumten in the Wardens entry corridor (ops Talk-to / Begin): Strategies 1423, every party member speaks to him first.
ToaNpcs.TOA_OSMUMTEN_WARDENS_VIS.localId?.let { id ->
    arrayOf("Talk-to", "Begin").forEach { option ->
        on_npc_option(id, option) { ToaLobby.of(world).raid(player.uid)?.readyForWardens(player) }
    }
}

ToaNpcs.TOA_OSMUMTEN_VAULT_VIS_2.localId?.let { id ->
    arrayOf("Talk-to", "Leave").forEach { option ->
        on_npc_option(id, option) {
            val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_npc_option
            if (raid.progress.finished && raid.contains(player)) player.queue {
                if (option == "Talk-to") ToaDialogues.vault(this, player, id)
                // Revalidate after every awaited conversation: leaving a raid must not cause a later dialogue to leave a new raid.
                if (!raid.contains(player) || ToaLobby.of(world).raid(player.uid) !== raid) return@queue
                if (options("Yes.", "No.", title = "Are you ready to leave the Tombs of Amascut?") == 1)
                    if (raid.contains(player) && ToaLobby.of(world).raid(player.uid) === raid) ToaLobby.of(world).leaveRaid(player)
            }
        }
    }
}

ToaNpcs.TOA_MIDRAIDLOOT_TRADER.localId?.let { id ->
    on_npc_option(id, "Claim") {
        ToaLobby.of(world).raid(player.uid)?.let { raid ->
            if (raid.contains(player) && !player.isDead()) player.queue {
                val stage = raid.checkpoints.stage
                if (!raid.checkpoints.offered(player.uid)) messageBox(ToaDialogues.CLAIMED)
                else {
                    messageBox(ToaDialogues.OFFER)
                    if (raid.contains(player) && !player.isDead() && raid.checkpoints.stage == stage && raid.checkpoints.offered(player.uid))
                        ToaUi.showSupplies(player, raid)
                }
            }
        }
    }
}

ToaIds.loc(49583)?.let { id ->
    on_obj_option(id, "Deposit") {
        val raid = ToaLobby.of(world).raid(player.uid)
        if (raid?.contains(player) == true && raid.progress.completedPaths.size in listOf(2, 4))
            gg.rsmod.plugins.content.inter.bank.Bank.openDepositBox(player)
    }
}

ToaIds.item(ToaSupplies.BAG_SOURCE)?.let { id ->
    ToaSupplies.supplySources().mapNotNull(ToaIds::item).distinct().forEach { supply ->
        on_item_on_item(item1 = supply, item2 = id) {
            val a = player.getInteractingItemSlot()
            val b = player.attr[gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
            val bagSlot = if (player.inventory[a]?.id == id) a else b
            val itemSlot = if (bagSlot == a) b else a
            // ITEMONITEM-STIL 29-11: every refusal (outside the raid, stack, bag full) was silent - OSRS default reply instead.
            if (ToaLobby.of(world).raid(player.uid)?.supplies?.returnItem(player, itemSlot, bagSlot) != true)
                player.message("Nothing interesting happens.")
        }
    }
    on_item_option(id, "Open") {
        ToaLobby.of(world).raid(player.uid)?.let { ToaUi.showBag(player, it, player.getInteractingItemSlot()) }
    }
    on_item_option(id, "Withdraw 1") {
        ToaLobby.of(world).raid(player.uid)?.supplies?.withdraw(player, player.getInteractingItemSlot())
    }
    on_item_option(id, "Withdraw All") {
        ToaLobby.of(world).raid(player.uid)?.supplies?.withdraw(player, player.getInteractingItemSlot(), all = true)
    }
    on_item_option(id, "Resupply") {
        ToaLobby.of(world).raid(player.uid)?.supplies?.resupply(player, player.getInteractingItemSlot())
    }
    on_item_option(id, "Destroy") {
        val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_item_option
        val slot = player.getInteractingItemSlot()
        val item = player.inventory[slot] ?: return@on_item_option
        player.queue {
            if (confirmWarning("You will lose any items inside.") && player.inventory[slot] === item) raid.supplies.destroy(player, slot)
        }
    }
}

// N462 points + chest (ToaChest): room points at each clear (ToaRaid), the Wardens' death rolls the chest once.
ToaChest.install()
run {
    val previous = ToaRaidEvents.completed
    ToaRaidEvents.completed = { raid, record -> ToaChest.fill(raid); previous(raid, record) }
}

on_player_death_start { ToaLobby.of(world).raid(player.uid)?.deathStart(player) }

on_player_death {
    ToaLobby.of(world).raid(player.uid)?.respawn(player)
}

// Test-only lifecycle driver while puzzle/boss implementations and the open Wardens cache variant are pending.
on_command("toatest", Privilege.ADMIN_POWER) {
    if (System.getProperty("rsps.testServer") != "true") return@on_command
    val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_command
    val result = when (player.getCommandArgs().firstOrNull()?.lowercase()) {
        "clear" -> raid.progress.current?.clear(world.currentCycle)
        "wipe" -> raid.progress.current?.wipe(world.currentCycle)
        "wardens" -> raid.enterWardens(player)
        "reward" -> raid.crystal(player, null)
        // N609: every ToA reward in the chest window (page 0/1), to check icons + noted/unnoted against the Chest wiki table.
        "lootall" -> ToaChest.testAllLoot(player, raid, player.getCommandArgs().getOrNull(1)?.toIntOrNull() ?: 0)
        // Purple flames + the sarcophagus with Open, without a real unique roll (with lootall 1 = uniques in the escrow).
        "purple" -> { raid.vaultPurple(player.uid); true }
        // Wardens P2 -> P3 without the core fight (the P2 style alternates per returned core; test accounts carry one style).
        "p3" -> (gg.rsmod.plugins.content.activity.toa.bosses.ToaEncounter.forPlayer(player)
            as? gg.rsmod.plugins.content.activity.toa.bosses.WardensCombat.Session)?.let { it.exposeCore(); it.startPhaseThree(); true } ?: false
        else -> false
    }
    player.message("ToA test: $result; clears=${raid.progress.completedPaths.size}, attempts=${raid.progress.failedAttempts}, ticks=${raid.progress.elapsedCycles(world.currentCycle)}")
}

val TOA_CYCLE = TimerKey()
on_world_init { world.timers[TOA_CYCLE] = 1 }
on_timer(TOA_CYCLE) {
    // Re-armed first: World.cycle removes a world timer whose plugin throws, which stopped every raid (ultrareview #4).
    world.timers[TOA_CYCLE] = 1
    ToaLobby.of(world).cycle()
}

// N462 Raid Summary (OSRS toa_raid_summary 482): the Scoreboard 44942 (Read) on the east side of the burial chamber - "players can review
// their performance in the raid by reading the scoreboard on the eastern side of the burial chamber" (Tombs of Amascut?oldid=15391794 l.599).
ToaIds.loc(44942)?.let { scoreboard ->
    on_obj_option(obj = scoreboard, option = "read") {
        val raid = ToaLobby.of(world).raid(player.uid) ?: return@on_obj_option
        gg.rsmod.plugins.content.activity.toa.ui.ToaSummaryUi.open(player, raid.stats.times(raid.progress.elapsedCycles(world.currentCycle)),
            raid.settings.raidLevel, raid.settings.invocations.size, raid.stats.rows(raid))
    }
}
