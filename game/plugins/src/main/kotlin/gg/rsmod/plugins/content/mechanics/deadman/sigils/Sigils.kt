package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.plugins.api.ext.message
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull

/**
 * PROJECT48 SIGILS - the state and the rules (OSRS Wiki Deadman: Armageddon/Sigils):
 *  - at most [MAX_ATTUNED] sigils are attuned (= active) at any one time;
 *  - a sigil is attuned and unattuned only at a bank, never while skulled; attuning swaps the unattuned item for the attuned item in
 *    the same inventory slot, unattuning swaps it back;
 *  - an attuned sigil is untradeable; a CARRIED sigil (attuned or not) is lost on every unsafe death ([dropCarriedAttunements],
 *    DOOD-HOUDEN-WENS/12); an unattuned sigil is not traded either (owner 25-12: off the Grand Exchange).
 * Every effect asks [has] (or [effective], which also applies the "does not stack" rules): one cheap check per hook.
 */
object Sigils {
    const val MAX_ATTUNED = 3

    /** Set once the player took the starting sigil (S-K5 a). */
    val START_CHOSEN = AttributeKey<Boolean>(persistenceKey = "sigil_start_chosen")

    /** The free starting sigil (OSRS Wiki Deadman: Reborn/Sigils + the OSRS window in video B0aty 1cCnKkMGLPc 2:58, owner 04-12). */
    val START_CHOICES: List<Sigil> = listOf(Sigil.THE_RUTHLESS_RANGER, Sigil.THE_FORMIDABLE_FIGHTER, Sigil.THE_MENACING_MAGE) // Feral Fighter retired 05-12 (owner keuze 3)

    /**
     * Who gets the free sigil (owner 04-12 'zoek uit welke players een gratis sigil kunnen krijgen'): OSRS Wiki Deadman: Reborn/Sigils
     * "Upon starting Deadman: Reborn for the first time ... players are presented with the following selection of Tier 2 sigils" -
     * so every account once (new players and existing ones that never claimed it). The second OSRS case ("after all lives are lost")
     * has no equivalent here (no lives). Since 04-12 nothing pops up any more (OSRS: two chat lines + the Sigils button), so team
     * test accounts and bots are no longer skipped.
     */
    fun mayClaimStart(player: Player): Boolean = player.attr[START_CHOSEN] != true

    /** S04 Sigil of Exaggeration: the non-combat skills (Cooking .. Construction) and the boost they hold. */
    val EXAGGERATED_SKILLS: IntRange = 7..22

    /** The attuned sigils of a player: sigil numbers, comma separated (persisted). */
    val ATTUNED = AttributeKey<String>(persistenceKey = "p48_sigils_attuned")

    /** Epoch second until which an activatable sigil is cooling down (Int seconds: the player save reads numbers back as Int). */
    val COOLDOWN_UNTIL: Map<Sigil, AttributeKey<Int>> =
        Sigil.values().filter { it.activatable }.associateWith { AttributeKey<Int>(persistenceKey = "p48_sigil_cd_${it.number}") }

    /** Epoch second until which an activated sigil's window lasts. */
    val ACTIVE_UNTIL: Map<Sigil, AttributeKey<Int>> =
        Sigil.values().filter { it.activatable }.associateWith { AttributeKey<Int>(persistenceKey = "p48_sigil_on_${it.number}") }

    /** Sigils that cannot be attuned together ("cannot be used in conjunction with ..."). */
    private val EXCLUSIVE_GROUPS: List<Set<Sigil>> = listOf(setOf(Sigil.ARCANE_SWIFTNESS, Sigil.THE_GUNSLINGER, Sigil.THE_SWASHBUCKLER))

    /** "Does not stack": when both are attuned only the first one (the stronger) works. */
    private val OVERRIDES: List<Pair<Sigil, Sigil>> =
        listOf(
            Sigil.ENHANCED_HARVEST to Sigil.THE_FORAGER,
            Sigil.TITANIUM to Sigil.RESISTANCE,
            Sigil.THE_RAMPART to Sigil.FORTIFICATION,
        )

    enum class Result {
        OK,
        NOT_A_SIGIL,
        REMOVED,
        NOT_AT_BANK,
        SKULLED,
        FULL,
        EXCLUSIVE,
        ALREADY,
        NOT_ATTUNED,
        ITEM_CHANGED,
    }

    private fun nowSeconds(): Int = (System.currentTimeMillis() / 1000L).toInt()

    fun attuned(player: Player): List<Sigil> {
        val numbers = player.attr[ATTUNED]?.split(',')?.mapNotNull { it.toIntOrNull() } ?: return emptyList()
        // OSRS scripts 5237: prefer attunement slot 1, then 2, then 3. Keep the saved slot order; retired sigils (owner 23-11) drop out.
        return numbers.distinct().mapNotNull { number -> Sigil.available.firstOrNull { it.number == number } }
    }

    private fun store(
        player: Player,
        list: List<Sigil>,
    ) {
        player.attr[ATTUNED] = list.joinToString(",") { it.number.toString() }
    }

    /** Whether [sigil] is attuned (the plain check; see [effective] for the stacking rules). */
    fun has(
        player: Player,
        sigil: Sigil,
    ): Boolean = attuned(player).contains(sigil)

    /** Whether [sigil] works now: attuned and not overridden by a stronger sigil that does not stack with it. */
    fun effective(
        player: Player,
        sigil: Sigil,
    ): Boolean {
        val on = attuned(player)
        if (sigil !in on) return false
        return OVERRIDES.none { (strong, weak) -> weak == sigil && strong in on }
    }

    fun isAttunedItem(itemId: Int): Boolean = Sigil.ofAttuned(itemId) != null

    /** Any sigil item, attuned or not: wiki "they cannot be traded directly from player to player"; owner 25-12: not on the Grand Exchange either. */
    fun isSigilItem(itemId: Int): Boolean = Sigil.ofAttuned(itemId) != null || Sigil.ofUnattuned(itemId) != null

    fun isUnattunedItem(itemId: Int): Boolean = Sigil.ofUnattuned(itemId) != null

    /** Attunes the unattuned sigil in inventory [slot]. [atBank] = the player stands at / is using a bank (the caller decides). */
    fun attune(
        player: Player,
        slot: Int,
        atBank: Boolean,
    ): Result {
        if (slot !in 0 until player.inventory.capacity) return Result.ITEM_CHANGED
        val item = player.inventory[slot] ?: return Result.ITEM_CHANGED
        val sigil = Sigil.ofUnattuned(item.id) ?: return Result.NOT_A_SIGIL
        val check = canAttune(player, sigil, atBank)
        if (check != Result.OK) return check
        player.inventory[slot] = Item(sigil.attunedId)
        markAttuned(player, sigil)
        return Result.OK
    }

    /** The attune rules, shared by the item option and the Attuned Sigils window: OK when [sigil] may be attuned now. */
    fun canAttune(
        player: Player,
        sigil: Sigil,
        atBank: Boolean,
    ): Result {
        if (!sigil.enabled) return Result.REMOVED
        if (!atBank) return Result.NOT_AT_BANK
        if (PvpSkull.hasSkullTimer(player)) return Result.SKULLED
        val on = attuned(player)
        if (sigil in on) return Result.ALREADY
        if (on.size >= MAX_ATTUNED) return Result.FULL
        if (EXCLUSIVE_GROUPS.any { sigil in it && on.any { other -> other in it } }) return Result.EXCLUSIVE
        return Result.OK
    }

    private fun markAttuned(
        player: Player,
        sigil: Sigil,
    ) {
        store(player, attuned(player) + sigil)
        onChanged(player, sigil, attuned = true)
        SigilFx.attuned(player, sigil)
        SigilWornSlot.refresh(player)
        player.persistNow()
    }

    private fun markUnattuned(
        player: Player,
        sigil: Sigil,
    ) {
        store(player, attuned(player) - sigil)
        onChanged(player, sigil, attuned = false)
        SigilFx.unattuned(player)
        SigilWornSlot.refresh(player)
        player.persistNow()
    }

    /**
     * Select in the Attuned Sigils window (SPELER-20261204-11): attunes [sigil] wherever the player keeps it - the inventory item first,
     * otherwise the one in the bank (swapped in place there). ITEM_CHANGED when the player no longer has the unattuned item.
     */
    fun attuneOwned(
        player: Player,
        sigil: Sigil,
        atBank: Boolean,
    ): Result {
        val inv = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == sigil.unattunedId }
        if (inv != null) return attune(player, inv, atBank)
        if (!player.bank.contains(sigil.unattunedId)) return Result.ITEM_CHANGED
        val check = canAttune(player, sigil, atBank)
        if (check != Result.OK) return check
        if (!swapInBank(player, sigil.unattunedId, sigil.attunedId)) return Result.ITEM_CHANGED
        markAttuned(player, sigil)
        return Result.OK
    }

    /** Unselect in the Attuned Sigils window: unattunes [sigil] whether its attuned item is in the inventory or in the bank. */
    fun unattuneOwned(
        player: Player,
        sigil: Sigil,
        atBank: Boolean,
    ): Result {
        val inv = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == sigil.attunedId }
        if (inv != null) return unattune(player, inv, atBank)
        if (!player.bank.contains(sigil.attunedId)) return Result.ITEM_CHANGED
        if (!sigil.enabled) return Result.REMOVED
        if (!atBank) return Result.NOT_AT_BANK
        if (PvpSkull.hasSkullTimer(player)) return Result.SKULLED
        if (!swapInBank(player, sigil.attunedId, sigil.unattunedId)) return Result.ITEM_CHANGED
        markUnattuned(player, sigil)
        return Result.OK
    }

    /** One [from] in the bank becomes [to]: in its own slot (and tab) when it is a single item, else one off the stack + one added. */
    private fun swapInBank(
        player: Player,
        from: Int,
        to: Int,
    ): Boolean {
        val bank = player.bank
        val slot = (0 until bank.capacity).firstOrNull { bank[it]?.id == from } ?: return false
        if (bank[slot]!!.amount == 1) {
            bank[slot] = Item(to)
            return true
        }
        if (bank.remove(from, 1, beginSlot = slot).hasFailed()) return false
        if (bank.add(to, 1).hasFailed()) {
            bank.add(from, 1)
            return false
        }
        return true
    }

    /** The unattuned sigils in the player's inventory that are not attuned yet - the window's Select rows. */
    fun owned(player: Player): List<Sigil> {
        // SPELER-20261206-4 (owner 06-12 'hij hoort alleen de sigils te laten zien die je in je inventory hebt'): the bank is not looked at.
        val ids = (0 until player.inventory.capacity).mapNotNull { player.inventory[it]?.id }
        val on = attuned(player)
        return ids.mapNotNull { Sigil.ofUnattuned(it) }.filter { it.enabled && it !in on }.distinct()
    }

    /** Unattunes the attuned sigil in inventory [slot]. */
    /**
     * An attuned sigil used on a bank: the cache items of many sigils have no "Unattune" option (only "Destroy"), so this is the way to
     * un-attune them. Returns true when [item] was an attuned sigil (the answer is already told to the player).
     */
    fun useOnBank(
        player: Player,
        slot: Int,
    ): Boolean {
        val item = player.inventory[slot] ?: return false
        if (Sigil.ofItem(item.id)?.enabled == false) {
            player.message(REMOVED_MESSAGE)
            return true
        }
        // The cache item of the Sigil of Mobility has no "Attune" option at all, so an un-attuned sigil used on a bank attunes it.
        if (Sigil.ofUnattuned(item.id) != null) {
            when (attune(player, slot, atBank = true)) {
                Result.REMOVED -> player.message(REMOVED_MESSAGE)
                Result.OK -> player.message("You feel a surge of power as you attune to the Sigil.")
                Result.SKULLED -> player.message("You cannot attune a sigil while skulled.")
                Result.FULL -> player.message("You already have attuned to $MAX_ATTUNED Sigils. You must unattune one before attuning to more.")
                Result.EXCLUSIVE -> player.message("This sigil cannot be used in conjunction with the sigil you already have attuned.")
                Result.ALREADY -> player.message("You already have this sigil attuned.")
                else -> player.message("Nothing interesting happens.")
            }
            return true
        }
        if (Sigil.ofAttuned(item.id) == null) return false
        when (unattune(player, slot, atBank = true)) {
            Result.REMOVED -> player.message(REMOVED_MESSAGE)
            Result.OK -> player.message("You unattune the Sigil. Its powers leave you for now.")
            Result.SKULLED -> player.message("You cannot unattune a sigil while skulled.")
            else -> player.message("Nothing interesting happens.")
        }
        return true
    }

    fun unattune(
        player: Player,
        slot: Int,
        atBank: Boolean,
    ): Result {
        if (slot !in 0 until player.inventory.capacity) return Result.ITEM_CHANGED
        val item = player.inventory[slot] ?: return Result.ITEM_CHANGED
        val sigil = Sigil.ofAttuned(item.id) ?: return Result.NOT_A_SIGIL
        if (!sigil.enabled) return Result.REMOVED
        if (!atBank) return Result.NOT_AT_BANK
        if (PvpSkull.hasSkullTimer(player)) return Result.SKULLED
        player.inventory[slot] = Item(sigil.unattunedId)
        markUnattuned(player, sigil)
        return Result.OK
    }

    /** The immediate effect of attuning or unattuning (the rest is read by the hooks): Exaggeration applies its boost at once. */
    private fun onChanged(
        player: Player,
        sigil: Sigil,
        attuned: Boolean,
    ) {
        if (sigil == Sigil.THE_LIGHTBEARER) {
            gg.rsmod.plugins.content.inter.attack.SpecialEnergyRegen.onSigilChanged(player, attuned)
        }
        if (sigil != Sigil.EXAGGERATION) return
        for (skill in EXAGGERATED_SKILLS) {
            val max = player.skills.getMaxLevel(skill)
            if (attuned) {
                player.skills.alterCurrentLevel(skill, SigilBalance.EXAGGERATION_BOOST, SigilBalance.EXAGGERATION_BOOST)
            } else if (player.skills.getCurrentLevel(skill) > max) {
                player.skills.setCurrentLevel(skill, max)
            }
        }
    }

    /**
     * A sigil used up by its own effect (S65 Guardian Angel on a PvP death): the attuned item leaves the inventory (or the bank) and the
     * sigil leaves the attuned list, so its slot is free again. False when [sigil] was not attuned (nothing changes).
     */
    fun consume(
        player: Player,
        sigil: Sigil,
    ): Boolean {
        val on = attuned(player)
        if (sigil !in on) return false
        if (player.inventory.remove(sigil.attunedId).hasFailed()) player.bank.remove(sigil.attunedId)
        store(player, on - sigil)
        onChanged(player, sigil, attuned = false)
        SigilWornSlot.refresh(player)
        return true
    }

    /**
     * DOOD-HOUDEN-WENS/12+16 (owner 06-12): on an unsafe death every sigil the player carries is lost, attuned or not. The attuned ones
     * lose their attunement here, before the death resolves: the attuned item becomes the plain sigil in the same slot and leaves the
     * attuned list, so the killer (PvP) or the gravestone (PvM) gets an ordinary sigil and the slot is free. Sigils in the bank keep
     * their attunement. Returns the sigils whose attunement ended.
     */
    fun dropCarriedAttunements(player: Player): List<Sigil> {
        val on = attuned(player)
        val dropped = mutableListOf<Sigil>()
        for (sigil in on) {
            val slot = player.inventory.getItemIndex(sigil.attunedId, skipAttrItems = false)
            if (slot < 0) continue
            player.inventory[slot] = Item(sigil.unattunedId)
            dropped += sigil
        }
        if (dropped.isEmpty()) return dropped
        store(player, on - dropped.toSet())
        dropped.forEach { onChanged(player, it, attuned = false) }
        SigilWornSlot.refresh(player)
        return dropped
    }

    /** Owner 23-11: retired items are inert; compensation is still the owner's decision. */
    const val REMOVED_MESSAGE = "This sigil has been removed and no longer grants any effect or uses an attunement slot."

    /** OSRS Wiki, infobox of every attuned sigil item: the answer to its Destroy option. */
    fun fadedMessage(sigil: Sigil): String = "Your attunement to the ${sigil.label} has faded: its sigil is no longer with you."

    const val DESTROY_ATTUNED_MESSAGE ="You must unattune the Sigil before you can destroy it."

    /**
     * Repairs a player whose attuned list names a sigil whose attuned item is gone from both the inventory and the bank. Without the
     * item that sigil can never be unattuned again, so its effect would stay forever and its slot would never come free. The list
     * follows the item: the lost sigils are dropped from it. Returns them (the caller tells the player).
     * An attuned item cannot normally be lost (untradeable, always kept on death, its Destroy option refuses), so this only fires for
     * an account that was already broken or an item removed by staff.
     */
    fun reconcile(player: Player): List<Sigil> {
        // Free retired attunement slots without deleting or exchanging the legacy items.
        val saved = player.attr[ATTUNED]?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
        val retired = Sigil.values().filter { !it.enabled && it.number in saved }
        val on = attuned(player)
        if (retired.isNotEmpty()) {
            store(player, on)
            player.message(REMOVED_MESSAGE)
            // SIGIL-FERAL-FIGHTER punt 02: owner 05-12 12:00 'Nee' - holders of the retired Feral Fighter do NOT get a new free starting choice.
        }
        if (on.isEmpty()) return emptyList()
        val lost = on.filter { !player.inventory.contains(it.attunedId) && !player.bank.contains(it.attunedId) }
        if (lost.isEmpty()) return emptyList()
        store(player, on - lost.toSet())
        lost.forEach { onChanged(player, it, attuned = false) }
        SigilWornSlot.refresh(player)
        return lost
    }

    /** Seconds left of the cooldown of an activatable [sigil] (0 = ready). */
    fun cooldownLeft(
        player: Player,
        sigil: Sigil,
    ): Int {
        val key = COOLDOWN_UNTIL[sigil] ?: return 0
        return ((player.attr[key] ?: 0) - nowSeconds()).coerceAtLeast(0)
    }

    /** Seconds left of an activation window of [sigil] (0 = not active). */
    fun windowLeft(
        player: Player,
        sigil: Sigil,
    ): Int {
        val key = ACTIVE_UNTIL[sigil] ?: return 0
        return ((player.attr[key] ?: 0) - nowSeconds()).coerceAtLeast(0)
    }

    /** Whether the activation window of [sigil] is open (the sigil is attuned and was activated within its window). */
    fun windowOpen(
        player: Player,
        sigil: Sigil,
    ): Boolean = effective(player, sigil) && windowLeft(player, sigil) > 0

    /** Closes the window of [sigil] early (a one-shot effect that was used up). */
    fun consumeWindow(
        player: Player,
        sigil: Sigil,
    ) {
        if (windowLeft(player, sigil) > 0) SigilFx.windowEnded(player, sigil)
        ACTIVE_UNTIL[sigil]?.let { player.attr.remove(it) }
    }

    /**
     * Activates [sigil]: checks that it is attuned and ready, starts the cooldown and the window. Returns false (with a message)
     * when it cannot be activated; the caller then runs the instant effect of sigils with window 0.
     */
    /**
     * SIGIL-TEKST-BRON 23-11: the cooldown refusal from DMM video frames (work/gpt-b/tmp/sigiltekst/strikes-sheet.jpg): 'Your Sigil still
     * needs another 13 seconds before it's ready.' and, with one second left, 'Your Sigil can be activated in 1 second.'
     */
    fun notReady(left: Int): String =
        if (left <= 1) "Your Sigil can be activated in 1 second." else "Your Sigil still needs another $left seconds before it's ready."

    fun activate(
        player: Player,
        sigil: Sigil,
    ): Boolean {
        if (!sigil.activatable) return false
        if (!effective(player, sigil)) {
            player.message("This sigil is not attuned.")
            return false
        }
        val left = cooldownLeft(player, sigil)
        if (left > 0) {
            player.message(Sigils.notReady(left))
            return false
        }
        val now = nowSeconds()
        player.attr[COOLDOWN_UNTIL.getValue(sigil)] = now + sigil.cooldownSeconds
        if (sigil.windowSeconds > 0) player.attr[ACTIVE_UNTIL.getValue(sigil)] = now + sigil.windowSeconds
        return true
    }

    /** The chat lines of the overview (item option Check, command ::sigils). */
    fun overview(player: Player): List<String> {
        val on = attuned(player)
        if (on.isEmpty()) return listOf("You have no attuned sigils (max $MAX_ATTUNED). Attune a sigil at a bank.")
        return on.map { sigil ->
            val state =
                when {
                    !sigil.activatable -> "active"
                    cooldownLeft(player, sigil) > 0 -> "ready in ${cooldownLeft(player, sigil)} s"
                    else -> "ready"
                }
            "${sigil.label}: $state"
        }
    }
}
