package gg.rsmod.plugins.content.mechanics.practicepvp

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import java.lang.ref.WeakReference

/**
 * Safe Practice PvP (PROJECT_PLAN SS15): no real-item loss, no economic reward, free
 * temporary presets.
 *
 * ponytail/security tradeoff, flagged prominently for the owner (see IMPLEMENTATION_STATUS.md
 * FUTURE FINETUNING): rather than building a full stash/restore of a player's real
 * inventory+equipment (a real item-loss/dupe risk to get exactly right under time pressure),
 * entry *requires* both the inventory and equipment to already be empty - there is never
 * anything real to protect. Presets are intentionally mid-tier (not BIS) so that even the
 * unaddressed gap below is low economic impact:
 *
 * Temp items are NOT flagged untradeable at the item-definition level (can't add new items
 * to a fixed cache), so [isHoldingTempGear] plus a guard at each real entry point
 * (`Bank.open`/`Bank.openDepositBox`, the "Trade with" option, `Player.openShop`) is the fix
 * instead - refuses cleanly with a message, before anything opens, so no item or point is ever
 * at risk (nothing is removed/spent by the refusal itself). The `::ge_sell`/`::ge_buy` commands
 * (grand_exchange.plugin.kts) are also guarded the same way - the doc note that used to be here
 * ("GE is not guarded, nothing reachable to leak through") was wrong: the command route was
 * already a real, reachable entry point that could sell free temp gear for real GP. Cleanup
 * (death/leave/logout, all three wired below) remains the primary mechanism; these guards close
 * the mid-match window cleanup alone didn't cover.
 */
object PracticePvp {
    private val IN_MATCH_ATTR = AttributeKey<Boolean>()
    private val PARTNER_ATTR = AttributeKey<WeakReference<Player>>()

    /**
     * The worn slots that hold free preset gear, "3,5,4". Saved (test plan 30-12): the gear itself is in the save as well, and after a
     * server that stopped during a match nothing remembered it was free - the player kept it.
     */
    private val GRANTED_SLOTS_ATTR = AttributeKey<String>(persistenceKey = "practice_pvp_slots")

    private val queue = ArrayList<Player>()

    enum class Preset(
        val label: String,
        val weapon: Int,
        val shield: Int?,
        val body: Int,
        val legs: Int,
        val helm: Int,
    ) {
        MELEE("Melee", Items.ADAMANT_SCIMITAR, Items.ADAMANT_KITESHIELD, Items.ADAMANT_PLATEBODY, Items.ADAMANT_PLATELEGS, Items.ADAMANT_FULL_HELM),
        RANGE("Ranged", Items.ADAMANT_CROSSBOW, Items.ADAMANT_KITESHIELD, Items.STUDDED_BODY, Items.STUDDED_CHAPS, Items.COIF),
        MAGE("Magic", Items.STAFF_OF_AIR, null, Items.MYSTIC_ROBE_TOP, Items.MYSTIC_ROBE_BOTTOM, Items.WIZARD_HAT),
    }

    fun queueUp(
        player: Player,
        preset: Preset,
    ) {
        if (player.attr[IN_MATCH_ATTR] == true) {
            player.filterableMessage("You're already in a Practice PvP match.")
            return
        }
        // Bug search 2026-10-02: a match starts where the newest player stands and pulls the waiting one there, so
        // both ends obey the remote-route rule: queueing from a safe zone, and the waiting player only moved if every
        // teleport rule still holds for them right now (RemoteAccess).
        if (gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.refuse(player, "join Practice PvP")) {
            return
        }
        if (!player.inventory.isEmpty || !player.equipment.isEmpty) {
            player.filterableMessage("Bank your items first - Practice PvP requires an empty inventory and equipment.")
            return
        }
        queue.removeIf { it == player || !it.isOnline }
        var opponent: Player? = null
        while (opponent == null && queue.isNotEmpty()) {
            val next = queue.removeAt(0)
            val refusal = gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess.moveRefusal(next, "be taken to a Practice PvP match")
            if (refusal == null) {
                opponent = next
            } else {
                next.message(refusal)
                next.message("You have been removed from the Practice PvP queue.")
                cleanup(next)
            }
        }
        if (opponent == null) {
            queue.add(player)
            player.filterableMessage("Queued for Practice PvP. Waiting for an opponent...")
            grant(player, preset)
            return
        }
        queue.remove(opponent)
        grant(player, preset)
        startMatch(player, opponent)
    }

    private fun grant(
        player: Player,
        preset: Preset,
    ) {
        val slots = mutableListOf<Int>()
        fun give(item: Int, slot: EquipmentType) {
            player.equipment[slot.id] = Item(item)
            slots.add(slot.id)
        }
        give(preset.weapon, EquipmentType.WEAPON)
        preset.shield?.let { give(it, EquipmentType.SHIELD) }
        give(preset.body, EquipmentType.CHEST)
        give(preset.legs, EquipmentType.LEGS)
        give(preset.helm, EquipmentType.HEAD)
        player.attr[GRANTED_SLOTS_ATTR] = slots.joinToString(",")
        player.refreshBonuses()
        player.message("You are equipped with the ${preset.label} preset.")
    }

    private fun startMatch(
        a: Player,
        b: Player,
    ) {
        a.attr[IN_MATCH_ATTR] = true
        b.attr[IN_MATCH_ATTR] = true
        a.attr[PARTNER_ATTR] = WeakReference(b)
        b.attr[PARTNER_ATTR] = WeakReference(a)
        b.teleportTo(gg.rsmod.game.model.Tile(a.tile))
        // N559 D11 (07-12): a match starts in a safe zone, where the zone takes "Attack" away - both get it back for the match.
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.forgetZone(a)
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.forgetZone(b)
        a.sendOption("Attack", 2)
        b.sendOption("Attack", 2)
        a.filterableMessage("Your Practice PvP match against ${b.username} has begun. Fight!")
        b.filterableMessage("Your Practice PvP match against ${a.username} has begun. Fight!")
    }

    /** In a running match (not only queued). */
    fun inMatch(player: Player): Boolean = player.attr[IN_MATCH_ATTR] == true

    fun areMatched(
        a: Player,
        b: Player,
    ): Boolean = (a.attr[IN_MATCH_ATTR] == true && a.attr[PARTNER_ATTR]?.get() == b) ||
        gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.paired(a, b)

    /** True while [player] is holding granted temp preset gear - the actual leak surface,
     * not just [IN_MATCH_ATTR] (queued-but-not-yet-matched players already hold temp gear too,
     * per [grant] being called before [startMatch]). */
    fun isHoldingTempGear(player: Player): Boolean = player.attr[GRANTED_SLOTS_ATTR] != null

    /**
     * N514 / N503 D11 (owner 2026-11-01): a death in a Practice PvP match - or while still holding its free preset - is a safe death:
     * nothing is lost, nobody gets loot, no gravestone (SafeDeath, like the Duel Arena and Clan Wars).
     */
    fun safeDeath(player: Player): Boolean = player.attr[IN_MATCH_ATTR] == true || isHoldingTempGear(player)

    /** Call on death, manual leave, logout and login (a server that stopped mid-match) - always safe/idempotent. */
    fun cleanup(player: Player) {
        val slots = player.attr[GRANTED_SLOTS_ATTR]
        if (slots != null) {
            slots.split(',').mapNotNull(String::toIntOrNull).forEach { slot -> player.equipment[slot] = null }
            player.attr.remove(GRANTED_SLOTS_ATTR)
            player.refreshBonuses()
        }
        val partner = player.attr[PARTNER_ATTR]?.get()
        val wasInMatch = player.attr[IN_MATCH_ATTR] == true
        player.attr.remove(IN_MATCH_ATTR)
        player.attr.remove(PARTNER_ATTR)
        if (wasInMatch) gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.forgetZone(player)
        queue.remove(player)
        if (partner != null && partner.attr[IN_MATCH_ATTR] == true) {
            partner.filterableMessage("Your Practice PvP opponent has left. Match over.")
            cleanup(partner)
        }
    }
}
