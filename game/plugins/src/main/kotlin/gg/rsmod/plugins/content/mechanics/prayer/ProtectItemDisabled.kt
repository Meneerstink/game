package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.model.attr.PROTECT_ITEM_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*

/**
 * N503 D1 (owner 2026-11-01 01:5x, OSRS Deadman / High Risk worlds): Protect Item does not work - in all three books. It stays in the
 * prayer tab, shown with the OSRS High Risk icon (OSRS sprite 912, the pouch with a skull; cache: ProtectItemHighRiskCacheTool), and a
 * click only says why. A death never keeps an extra item for it (DeathRules.keepCount ignores it).
 *
 * Every activation route asks [refuse] first: the normal book (Prayers.toggle / toggleNow / activate), the curse book (its Protect
 * Item slot is the normal prayer, AncientCurses.onBookButton), Ruinous Powers (RuinousPowers.toggle / activate) and the three
 * quick-prayer sets (selection and the orb). [clearAtLogin] switches off what an older save still had on or selected.
 */
object ProtectItemDisabled {
    /** Our own text: OSRS sends the refusal from the server and the wording is not in the cache. */
    const val MESSAGE = "Protect Item does not work in Deadman Mode."

    /**
     * DOOD-HOUDEN-WENS/06 (owner 06-12 klikvraag b7607d0c: 'als je guardian sigil geattuned hebt je wel prot item kan selecteren in
     * alle prayerbooks dus normale prot itemicoon'): with the Sigil of the Guardian Angel attuned (and effective) Protect Item can be
     * switched on in all three books; the client shows the normal icon then (hud 'pitem', StructType.protectItemUsable). What it keeps
     * stays the Guardian Angel's one extra item on a PvP death ([gg.rsmod.plugins.content.mechanics.death.DeathRules.guardianAngelKeep])
     * - keuze agent, eigenaar nakijken. Not OSRS (the wiki sigil only saves the Bank Key).
     */
    fun allowed(player: Player): Boolean =
        gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(player, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.THE_GUARDIAN_ANGEL)

    private val SENT_ATTR = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    /**
     * Every few ticks (ClientHudSync): tells the client when the Guardian Angel starts or stops counting, and switches Protect Item off in
     * every book the moment it no longer may be on (the sigil unattuned, consumed by a death or overridden).
     */
    fun sync(player: Player) {
        val now = allowed(player)
        if (player.attr[SENT_ATTR] != now) {
            player.attr[SENT_ATTR] = now
            gg.rsmod.game.model.hud.ClientHud.send(player, "pitem|" + if (now) 1 else 0)
            // The book's cells read their icon when the tab is built: build it again so the icon changes now.
            player.openInterface(gg.rsmod.plugins.api.InterfaceDestination.PRAYER_TAB)
        }
        if (!now) switchOff(player)
    }

    /** Protect Item off in all three books (the quick sets are left alone: they never hold it). */
    fun switchOff(player: Player) {
        if (player.getVarbit(Prayer.PROTECT_ITEM.varbit) != 0) player.setVarbit(Prayer.PROTECT_ITEM.varbit, 0)
        if (player.getVarbit(AncientCurse.PROTECT_ITEM_VARBIT) != 0) player.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
        if (player.getVarbit(RuinousPrayer.PROTECT_ITEM.varbit) != 0) player.setVarbit(RuinousPrayer.PROTECT_ITEM.varbit, 0)
        if (player.attr[PROTECT_ITEM_ATTR] == true) player.attr[PROTECT_ITEM_ATTR] = false
    }

    /** A login: the client learns the state again. */
    fun resetSent(player: Player) {
        player.attr.remove(SENT_ATTR)
    }

    /**
     * Tells [player] why and plays the OSRS refusal sound. Always true, so callers can write `if (refuse(p)) return`.
     * N543 (owner 2026-11-02 'hij moet chatinterface geven, nu geeft die chatmelding'): the reason opens in the chatbox dialogue, like
     * the other prayer refusals (Rigour/Augury scroll, Knight Waves), instead of a chat line.
     */
    fun refuse(player: Player): Boolean {
        Prayers.refuseSound(player)
        player.queue { messageBox(MESSAGE) }
        return true
    }

    /** At login: Protect Item off and out of every quick set (normal, curses, Ruinous). Nothing else of the save changes. */
    fun clearAtLogin(player: Player) {
        if (player.getVarbit(Prayer.PROTECT_ITEM.varbit) != 0) player.setVarbit(Prayer.PROTECT_ITEM.varbit, 0)
        if (player.getVarbit(Prayer.PROTECT_ITEM.qpVarbit) != 0) player.setVarbit(Prayer.PROTECT_ITEM.qpVarbit, 0)
        if (player.getVarbit(AncientCurse.PROTECT_ITEM_VARBIT) != 0) player.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
        if (player.getVarbit(RuinousPrayer.PROTECT_ITEM.varbit) != 0) player.setVarbit(RuinousPrayer.PROTECT_ITEM.varbit, 0)
        if (player.getVarbit(RuinousPrayer.PROTECT_ITEM.quickVarbit) != 0) player.setVarbit(RuinousPrayer.PROTECT_ITEM.quickVarbit, 0)
        val quickCurse = AncientCurse.QUICK_VARBIT_BASE + AncientCurse.PROTECT_ITEM_SLOT
        if (player.getVarbit(quickCurse) != 0) player.setVarbit(quickCurse, 0)
        player.attr.remove(PROTECT_ITEM_ATTR)
    }
}
