package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.def.ItemDef

/*
 * PROJECT48 SIGILS: the item options of the 130 sigil items (cache options: Attune / Unattune / Activate / Check / Inspect).
 * Attune and unattune only while safely in a bank (SigilBank: GE hall, bank room, near a booth/chest/banker), never while skulled.
 */

// G14: a dropped sigil stays visible to the one who dropped it only (wiki: not tradeable, GE only) - no floor trades.
gg.rsmod.game.model.entity.GroundItem.neverPublic = { Sigils.isSigilItem(it) }

// SPELER-20261204-9: "safely in a bank" = the GE hall, a bank room, or near a bank booth/chest/banker (SigilBank), not only beside a booth.
fun nearBank(player: Player): Boolean = SigilBank.atBank(player)

fun sigilMessage(
    player: Player,
    result: Sigils.Result,
    attuning: Boolean,
) {
    when (result) {
        Sigils.Result.REMOVED -> player.message(Sigils.REMOVED_MESSAGE)
        Sigils.Result.OK -> player.message(if (attuning) "You feel a surge of power as you attune to the Sigil." else "You unattune the Sigil. Its powers leave you for now.")
        Sigils.Result.NOT_AT_BANK -> player.message("You can only ${if (attuning) "attune" else "unattune"} a sigil at a bank.")
        Sigils.Result.SKULLED -> player.message("You cannot ${if (attuning) "attune" else "unattune"} a sigil while skulled.")
        Sigils.Result.FULL -> player.message("You already have attuned to ${Sigils.MAX_ATTUNED} Sigils. You must unattune one before attuning to more.")
        Sigils.Result.EXCLUSIVE -> player.message("This sigil cannot be used in conjunction with the sigil you already have attuned.")
        Sigils.Result.ALREADY -> player.message("You already have this sigil attuned.")
        else -> player.message("Nothing interesting happens.")
    }
}

/*
 * The cache items come from OSRS (build 2686) and differ per sigil: the un-attuned item has "Attune" or "Unlock", the attuned one has
 * "Unattune" (some also "Activate" / "Check") or ONLY "Destroy". Every option the item really has is hooked; an attuned sigil without
 * "Unattune" is un-attuned by using it on a bank (NotedFoodOnBank's any-item-on-bank hook calls [Sigils.useOnBank]).
 */
fun hasInvOption(
    id: Int,
    name: String,
): Boolean = world.definitions.get(ItemDef::class.java, id).inventoryMenu.any { it.equals(name, true) }

Sigil.values().forEach { sigil ->
    listOf("attune", "unlock").filter { hasInvOption(sigil.unattunedId, it) }.forEach { option ->
        on_item_option(sigil.unattunedId, option) {
            val slot = player.getInteractingItemSlot()
            sigilMessage(player, Sigils.attune(player, slot, nearBank(player)), attuning = true)
        }
    }
    if (hasInvOption(sigil.attunedId, "unattune")) {
        on_item_option(sigil.attunedId, "unattune") {
            val slot = player.getInteractingItemSlot()
            sigilMessage(player, Sigils.unattune(player, slot, nearBank(player)), attuning = false)
        }
    }
    if (hasInvOption(sigil.attunedId, "check")) {
        on_item_option(sigil.attunedId, "check") {
            Sigils.overview(player).forEach { player.message(it) }
        }
    }
    if (hasInvOption(sigil.attunedId, "activate")) {
        on_item_option(sigil.attunedId, "activate") {
            // Last Recall spends its cooldown only when its teleport really starts (SigilEffects.activateLastRecall).
            if (sigil == Sigil.LAST_RECALL) {
                SigilEffects.activateLastRecall(player)
                return@on_item_option
            }
            if (Sigils.activate(player, sigil)) {
                SigilFx.activated(player, sigil)
                SigilEffects.activated(player, sigil)
            }
        }
    }
    // Destroy on an ATTUNED sigil (wiki infobox: "You must unattune the Sigil before you can destroy it."). The inventory sends Drop /
    // Destroy as option 10 (IfButton1Handler), so it is bound by number; bound here, the generic Destroy dialogue (destroy_item) skips it.
    // Without this the item was destroyed while the sigil stayed attuned: its effect for ever and a slot that never came free.
    // SPELER-20261204-8 (05-12): a RETIRED sigil (owner 23-11 / 05-12) is no longer attuned to anything and can never be unattuned,
    // so refusing its Destroy left a dead item in the backpack for ever: it now gets the normal destroy question.
    on_item_option(sigil.attunedId, 10) {
        if (sigil.enabled) {
            player.message(Sigils.DESTROY_ATTUNED_MESSAGE)
        } else {
            player.message(Sigils.REMOVED_MESSAGE)
            player.queue(TaskPriority.WEAK) { destroyItem(sigil.attunedId) }
        }
    }
    listOf(sigil.attunedId, sigil.unattunedId).filter { hasInvOption(it, "inspect") }.forEach { id ->
        on_item_option(id, "inspect") {
            player.message("${sigil.label} (tier ${sigil.tier}, ${sigil.kind.name.lowercase()}).")
            // The wiki effect text (SigilTexts), cut into chat lines.
            SigilTexts.lines(sigil).forEach { player.message(it) }
        }
    }
}

on_login { player.timers[SigilSkilling.LITHENESS_TIMER] = SigilSkilling.LITHENESS_TICKS }

// An armed Formidable Fighter bonus is lost at death, with the OSRS line (SigilCombat.onDeath).
on_player_death { SigilCombat.onDeath(player) }

// SigilFx: the OSRS sounds "no longer active" (a window ran out) and "cooldown finished" of an activated sigil.
SigilFx.WINDOW_TIMER.forEach { (sigil, key) -> on_timer(key) { if (Sigils.effective(player, sigil)) SigilFx.windowEnded(player, sigil) } }
// Chat line from OSRS DMM video cMUhQb_j3dw 02:04 (Sigil of Binding; same wording with the sigil's own name for the others:
// HIisFATzF8c 09:48 Sigil of Finality). Green in both videos (cMUhQb_j3dw 05:34 transparent chat, HIisFATzF8c fixed chat).
SigilFx.COOLDOWN_TIMER.forEach { (sigil, key) ->
    on_timer(key) {
        if (Sigils.effective(player, sigil)) {
            SigilFx.cooldownFinished(player)
            player.message("<col=006000>The cooldown for your ${sigil.label} is over. It can now be activated.</col>")
        }
    }
}

// An attuned sigil whose item is nowhere (inventory, bank) can never be unattuned: free its slot and say so (Sigils.reconcile).
on_login {
    Sigils.reconcile(player).forEach { player.message(Sigils.fadedMessage(it)) }
}
on_timer(SigilSkilling.LITHENESS_TIMER) { SigilSkilling.lithenessTick(player) }

/*
 * SIGIL-VENSTER-OSRS (owner 04-12, OSRS video B0aty 1cCnKkMGLPc 2:56-3:01): the free starting sigil.
 * Login: the two OSRS chat lines. The player opens the Attuned Sigils window with the Sigils button on the Worn Items tab, presses
 * Select on one of the three Tier 2 sigils; the window closes and the chatbox asks "Selecting: Sigil of the feral fighter" /
 * "Confirm your choice." / "Cancel." - a confirmed choice shows "Please wait..." and then the item box
 * "You have claimed your free sigil. ..." with the sigil in the inventory (or the bank when the inventory is full).
 */
fun needsStart(player: gg.rsmod.game.model.entity.Player) = Sigils.mayClaimStart(player)

on_login {
    if (!needsStart(player)) return@on_login
    // OSRS lines, literally (video 2:57, owner photo 'Schermafbeelding 2026-12-04 163512').
    player.message("You are eligible to receive a free Sigil. Click the Sigils button on the Worn Items side-panel to open the menu.")
    player.message("You can only attune to Sigils while you are safely in a bank.")
}

/** The chatbox line of the confirmation, as OSRS writes it: "Selecting: Sigil of the feral fighter". */
fun selectingTitle(sigil: Sigil): String = "Selecting: " + sigil.label.take(9) + sigil.label.drop(9).lowercase()

fun confirmStart(
    player: gg.rsmod.game.model.entity.Player,
    sigil: Sigil,
) {
    if (!needsStart(player) || sigil !in Sigils.START_CHOICES) return
    AttunedSigilsUi.close(player)
    player.queue {
        val title = selectingTitle(sigil)
        if (options("Confirm your choice.", "Cancel.", title = title) != 1) return@queue
        // OSRS: the chosen line turns into "Please wait..." while the server hands the sigil out (video 3:00).
        player.openInterface(interfaceId = 228, parent = 752, child = 13)
        player.setComponentText(interfaceId = 228, component = 1, text = title)
        // Fixed black: the mouse still rests on this line after the Confirm click and the client's hover colour (white) made
        // it pale; in OSRS the line is no longer an option and stays black like "Cancel." (SIGIL-VENSTER-OSRS/07).
        player.setComponentText(interfaceId = 228, component = 2, text = "<col=000000>Please wait...</col>")
        player.setComponentText(interfaceId = 228, component = 3, text = "Cancel.")
        gg.rsmod.plugins.api.ext.OptionTitleSwords.apply(player, 228, title)
        wait(2)
        if (player.interfaces.isOccupied(752, 13)) player.closeComponent(parent = 752, child = 13)
        if (!needsStart(player)) return@queue
        if (player.inventory.add(sigil.unattunedId, 1).hasSucceeded() || player.bank.add(sigil.unattunedId, 1).hasSucceeded()) {
            player.attr[Sigils.START_CHOSEN] = true
            // OSRS item box, literally (video 3:00, SIGIL-TEKST-BRON).
            itemMessageBox(
                "You have claimed your free sigil.<br>Click on it, in a safe area such as a bank, to attune it<br>so you can receive its benefits.",
                sigil.unattunedId,
            )
        } else {
            player.message("You have no room for your free sigil. Make room and choose it again from the Sigils button.")
        }
    }
}

// Owner 05-12 'geef me ook alle sigils om te spawnen': admin only, every unattuned sigil (1 each) into the bank.
on_command("allsigils", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    var added = 0
    Sigil.values().forEach { sigil ->
        if (player.bank.add(gg.rsmod.game.model.item.Item(sigil.unattunedId)).hasSucceeded()) added++
    }
    player.message("$added of ${Sigil.values().size} sigils added to your bank.")
}

// DOOD-HOUDEN-WENS/06 test aid (admin): '::attunesigil <number>' puts that unattuned sigil in the first free slot and attunes it as at a bank.
on_command("attunesigil", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val number = player.getCommandArgs().firstOrNull()?.toIntOrNull() ?: return@on_command
    val sigil = Sigil.values().firstOrNull { it.number == number } ?: return@on_command player.message("No sigil $number.")
    val slot = player.inventory.rawItems.indexOfFirst { it == null }
    if (slot < 0) return@on_command player.message("No free inventory slot.")
    player.inventory[slot] = gg.rsmod.game.model.item.Item(sigil.unattunedId)
    player.message("attunesigil ${sigil.label}: ${Sigils.attune(player, slot, true)}")
}

on_command("sigils") {
    Sigils.overview(player).forEach { player.message(it) }
    AttunedSigilsUi.open(player)
}

// SIGIL-WORN-ICOON: the Sigils button of the Worn Items tab opens the Attuned Sigils window (OSRS: also for the free sigil).
on_button(interfaceId = SigilWornSlot.INTERFACE_ID, component = SigilWornSlot.LAYER) { SigilWornSlot.click(player) }

on_button(interfaceId = AttunedSigilsUi.INTERFACE_ID, component = gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS.CLOSE) {
    AttunedSigilsUi.close(player)
}
for (row in 0 until gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS.ROWS) {
    val base = gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS.row(row)
    on_button(interfaceId = AttunedSigilsUi.INTERFACE_ID, component = base + gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS.R_HIT_SELECT) {
        val pick = AttunedSigilsUi.rows(player).getOrNull(row) ?: return@on_button
        when (pick.action) {
            AttunedSigilsUi.RowAction.SELECT -> confirmStart(player, pick.sigil)
            AttunedSigilsUi.RowAction.ATTUNE ->
                when (val result = AttunedSigilsUi.attune(player, pick.sigil, nearBank(player))) {
                    Sigils.Result.ITEM_CHANGED -> player.message("You no longer have that sigil.")
                    Sigils.Result.NOT_AT_BANK -> player.message("You can only attune to Sigils while you are safely in a bank.")
                    else -> sigilMessage(player, result, attuning = true)
                }
            else -> {}
        }
    }
    // Unattune = the item option's rules (bank, no skull).
    on_button(interfaceId = AttunedSigilsUi.INTERFACE_ID, component = base + gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS.R_HIT_UNATTUNE) {
        val pick = AttunedSigilsUi.rows(player).getOrNull(row) ?: return@on_button
        if (pick.action != AttunedSigilsUi.RowAction.UNATTUNE) return@on_button
        when (val result = AttunedSigilsUi.unattune(player, pick.sigil, nearBank(player))) {
            // SIGILS-VOLLEDIG punt 10 (05-12): the item is gone (staff/broken account) -> free its slot now, not only at the next login.
            Sigils.Result.ITEM_CHANGED -> {
                val faded = Sigils.reconcile(player)
                if (faded.isEmpty()) player.message("You no longer have that sigil.")
                faded.forEach { player.message(Sigils.fadedMessage(it)) }
                AttunedSigilsUi.refresh(player)
            }
            else -> sigilMessage(player, result, attuning = false)
        }
    }
}
