package gg.rsmod.plugins.content.activity.duel_arena

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets
import gg.rsmod.plugins.content.skills.summoning.Familiar

/**
 * RCV-010 C2: Duel Arena rule enforcement and match lifecycle. Source: Novite 667
 * `controlers/impl/DuelArena.java` + `DuelRules.java` (rule semantics, validation, countdown, placement, payout and
 * every message, kept verbatim including its spelling).
 */
object DuelArenaRules {
    /** Novite `FUN_WEAPONS = { new Item(4566) }` (rubber chicken). */
    const val FUN_WEAPON = 4566

    /** OSRS Wiki "Duel Arena" (Fun Weapons): the rubber chickens, every colour of flowers and the mouse toy; no fists. */
    val FUN_WEAPONS: Set<Int> = setOf(FUN_WEAPON, 10732, 6541) + (2460..2476 step 2)

    /** [ItemDef.equipType] of a two-handed weapon: it also fills the shield slot. */
    private const val TWO_HANDED = 5

    const val TWO_HANDED_WARNING = "Beware: You won't be able to use two-handed weapons such as bows."

    val CAN_FIGHT_ATTR = AttributeKey<Boolean>()

    const val NO_MAGIC_MESSAGE = "You cannot use Magic in this duel!"

    const val NO_MOVEMENT_MESSAGE = "You cannot move during this duel!"

    /** Ammunition of [player] that misses the retrieval roll: kept for after the duel while fighting one, else on the floor at [tile]. */
    fun dropAmmo(player: Player, item: Int, amount: Int, tile: gg.rsmod.game.model.Tile) {
        gg.rsmod.plugins.content.activity.fist_of_guthix.FistOfGuthix.matchOf(player)?.let {
            it.keepAmmo(player, item, amount)
            return
        }
        val match = fighting(player)
        if (match != null) match.keepAmmo(player, item, amount) else player.world.spawn(gg.rsmod.game.model.entity.GroundItem(item, amount, tile, player))
    }

    fun returnAmmo(match: DuelArenaMatch, player: Player) {
        match.takeAmmo(player).forEach { gg.rsmod.plugins.api.ext.giveOrDrop(player, it) }
    }

    /** The two players of one running duel: they fight each other inside the safe Duel Arena, whatever their combat levels. */
    fun areOpponents(a: Player, b: Player): Boolean = a !== b && fighting(a)?.let { it.other(a) === b && fighting(b) === it } == true

    fun fighting(player: Player): DuelArenaMatch? = player.getDuelMatch()?.takeIf { it.stage == DuelStage.FIGHTING }

    /** [gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions] rule for players in a duel. */
    fun activityRefusal(player: Player, action: RestrictedAction): String? {
        val match = fighting(player) ?: return null
        val rules = match.rules
        return when (action) {
            RestrictedAction.EAT -> "You cannot eat during this duel.".takeIf { DuelRule.NO_FOOD in rules }
            RestrictedAction.DRINK -> "You cannot drink during this duel.".takeIf { DuelRule.NO_DRINKS in rules }
            RestrictedAction.PRAYER -> "You can't use prayers in this duel.".takeIf { DuelRule.NO_PRAYER in rules }
            RestrictedAction.SPECIAL_ATTACK -> "You can't use special attacks in this duel.".takeIf { DuelRule.NO_SPECIAL_ATTACKS in rules }
            RestrictedAction.TELEPORT -> "A magical force prevents you from teleporting from the arena."
            RestrictedAction.SUMMON -> "Summoning has been disabled during this duel!".takeIf { DuelRule.ENABLE_SUMMONING !in rules }
            RestrictedAction.UTILITY_SPELL -> null
            RestrictedAction.AID -> "You can't help a player who is fighting a duel."
            RestrictedAction.SPELL -> NO_MAGIC_MESSAGE.takeIf { DuelRule.NO_MAGIC in rules }
        }
    }

    /** Novite `keepCombating`. */
    fun attackRefusal(attacker: Player, target: Pawn, style: CombatClass, weaponId: Int): String? {
        // Nobody outside the duel may hit a duelist (he would decide who wins the stake).
        val targetMatch = (target as? Player)?.let(::fighting)
        if (targetMatch != null && targetMatch.other(target) !== attacker) return "That player is fighting a duel."
        val match = fighting(attacker) ?: return null
        if (attacker.attr[CAN_FIGHT_ATTR] != true) return "The duel hasn't started yet."
        if (target !== match.other(attacker)) {
            return "You may only attack your target, you can find your target by following the hint icon on your map."
        }
        val rules = match.rules
        return when {
            style == CombatClass.MAGIC && DuelRule.NO_MAGIC in rules -> NO_MAGIC_MESSAGE
            style == CombatClass.RANGED && DuelRule.NO_RANGED in rules -> "You cannot use Range in this duel!"
            style == CombatClass.MELEE && DuelRule.NO_MELEE in rules -> "You cannot use Melee in this duel!"
            DuelRule.FUN_WEAPONS in rules && weaponId !in FUN_WEAPONS -> "You can only use fun weapons in this duel!"
            else -> null
        }
    }

    /** Novite `canEquip`: a locked slot cannot be equipped during the fight. */
    fun equipRefusal(player: Player, itemId: Int): String? {
        val match = fighting(player) ?: return null
        val def = player.world.definitions.get(ItemDef::class.java, itemId)
        val handsTaken = isLocked(EquipmentType.SHIELD, match) && isTwoHanded(def)
        if (match.lockedSlots.none { it.slot.id == def.equipSlot } && !handsTaken) return null
        return "You can't equip ${def.name.lowercase()} during this duel."
    }

    private fun isTwoHanded(def: ItemDef): Boolean = def.equipSlot == EquipmentType.WEAPON.id && def.equipType == TWO_HANDED

    /** The worn slots [player] has to empty for this duel: every locked slot, and a two-handed weapon when the shield slot is locked. */
    fun slotsToClear(match: DuelArenaMatch, player: Player): List<Int> {
        val slots = match.lockedSlots.map { it.slot.id }.toMutableSet()
        val weapon = player.equipment[EquipmentType.WEAPON.id]
        if (weapon != null && isLocked(EquipmentType.SHIELD, match) && isTwoHanded(player.world.definitions.get(ItemDef::class.java, weapon.id))) {
            slots += EquipmentType.WEAPON.id
        }
        return slots.filter { player.equipment[it] != null }
    }

    /** Whether the ammunition slot is locked in the duel [player] fights now: ammo stored in a quiver is then not fired either. */
    fun ammoLocked(player: Player): Boolean = fighting(player)?.let { isLocked(EquipmentType.AMMO, it) } == true

    private fun holdsFunWeapon(player: Player): Boolean =
        (player.inventory.rawItems.asSequence() + player.equipment.rawItems.asSequence()).any { it != null && it.id in FUN_WEAPONS }

    /** Novite rule buttons 63/64: No Movement and Obstacles exclude each other. Returns the messages to send. */
    fun toggleRule(match: DuelArenaMatch, rule: DuelRule): List<String> {
        if (rule in match.rules) match.rules.remove(rule) else match.rules.add(rule)
        val messages = mutableListOf<String>()
        if (rule == DuelRule.NO_MOVEMENT && DuelRule.OBSTACLES in match.rules) {
            match.rules.remove(DuelRule.OBSTACLES)
            messages += "You can't have movement without obstacles."
        } else if (rule == DuelRule.OBSTACLES && DuelRule.NO_MOVEMENT in match.rules) {
            match.rules.remove(DuelRule.NO_MOVEMENT)
            messages += "You can't have obstacles without movement."
        }
        match.resetAccepted()
        return messages
    }

    /** Novite `DuelRules.canAccept`. */
    fun acceptRefusal(match: DuelArenaMatch, player: Player): String? {
        val rules = match.rules
        if (DuelRule.NO_RANGED in rules && DuelRule.NO_MELEE in rules && DuelRule.NO_MAGIC in rules) {
            return "You have to be able to use atleast one combat style in a duel."
        }
        // A duel in which nobody can land a hit never ends with No Forfeit on: no weapon leaves only fists (melee) and spells.
        val weaponLocked = isLocked(EquipmentType.WEAPON, match)
        if (weaponLocked && DuelRule.NO_MELEE in rules && DuelRule.NO_MAGIC in rules) {
            return "You have to be able to use atleast one combat style in a duel."
        }
        if (DuelRule.FUN_WEAPONS in rules) {
            if (weaponLocked) return "You can't use fun weapons while the weapon slot is disabled."
            if (DuelRule.NO_MELEE in rules && DuelRule.NO_MAGIC in rules) return "You have to be able to use atleast one combat style in a duel."
            if (!holdsFunWeapon(player)) return "You need a fun weapon, such as a rubber chicken or flowers, for this duel."
        }
        // PETS-NALOPEN-2812 (owner 2026-12-28: a combat pet follows "zelfde regels als summmoning").
        if (DuelRule.ENABLE_SUMMONING !in rules && listOf(player, match.other(player)).any { Familiar.current(it) != null || BarrowsPets.isOut(it) }) {
            return "Summoning has been disabled during this duel!"
        }
        var count = 0
        slotsToClear(match, player).forEach { slot ->
            val worn = player.equipment[slot] ?: return@forEach
            val stackableInPack = slot == EquipmentType.AMMO.id &&
                player.world.definitions.get(ItemDef::class.java, worn.id).stackable && player.inventory.contains(worn.id)
            if (!stackableInPack) count++
        }
        var freeSlots = player.inventory.freeSlotCount - count
        if (freeSlots < 0) return "You do not have enough inventory space to remove all the equipment."
        freeSlots -= match.stakeOf(player).rawItems.count { it != null }
        if (freeSlots < 0) return "You do not have enough room in your inventory for this stake."
        return null
    }

    fun forfeitRefusal(match: DuelArenaMatch): String? =
        when {
            match.stage != DuelStage.FIGHTING -> "You're not fighting yet."
            DuelRule.NO_FORFEIT in match.rules -> "Forfeiting is disabled for this duel."
            else -> null
        }

    /** Novite `battleTeleport`: a free tile within 7 of the arena centre; with No Movement the opponent is adjacent. */
    fun battleTiles(match: DuelArenaMatch, centre: Tile): Pair<Tile, Tile> {
        val world = match.challenger.world
        val first = world.findRandomTileAround(centre, radius = DuelArenaLocations.PLACEMENT_RADIUS) ?: centre
        val noMovement = DuelRule.NO_MOVEMENT in match.rules
        val second = (0 until 10).asSequence()
            .mapNotNull { world.findRandomTileAround(if (noMovement) first else centre, radius = if (noMovement) 1 else DuelArenaLocations.PLACEMENT_RADIUS) }
            .firstOrNull { !it.sameAs(first) } ?: centre
        return first to second
    }

    fun onFightStart(match: DuelArenaMatch) {
        listOf(match.challenger, match.opponent).forEach { player ->
            player.attr[CAN_FIGHT_ATTR] = false
            if (DuelRule.NO_MOVEMENT in match.rules) player.attr[MOVEMENT_RESTRICTION_ATTR] = NO_MOVEMENT_MESSAGE
            player.message("Your battle will begin shortly.")
        }
    }

    fun onFightEnd(player: Player) {
        player.attr.remove(CAN_FIGHT_ATTR)
        player.attr.remove(MOVEMENT_RESTRICTION_ATTR)
    }

    /** Winner receives both stakes; anything that does not fit is dropped under the winner (Novite `addDroppable`). */
    fun payout(match: DuelArenaMatch, winner: Player) {
        listOf(match.challengerStake, match.opponentStake).forEach { stake ->
            stake.rawItems.filterNotNull().forEach { item -> giveOrDrop(winner, item) }
            stake.removeAll()
        }
        // Both saves together: with one of them on disk alone, a crash gave the stake to both players or to nobody.
        match.challenger.persistNow()
        match.opponent.persistNow()
    }

    /*
     * Every path that gives stake back (payout, decline, logout while configuring) uses the shared
     * gg.rsmod.plugins.api.ext.giveOrDrop: the item goes back with its attributes, and whatever the inventory has no
     * room for drops under the player - a plain `inventory.add` destroyed it, and an id-only add repaired degraded gear.
     */

    /**
     * Bug search 2026-10-02: the fight start moves both players from the lobby - a death zone under Deadman rules - into
     * the arena. Each must still stand in the lobby (the `duel` command never required it) and pass the teleport rules
     * ([RemoteAccess.escapeRefusal]: Tele Block, activity locks, not skulled, not hit in the last 7 seconds), or a player
     * escaped a fight by accepting a duel with a friend. Null when [player] may be moved into the arena now.
     */
    fun startRefusal(player: Player): String? {
        if (!DuelArenaInterfaces.inLobby(player.tile)) return "You need to be in the Duel Arena lobby to start a duel."
        return RemoteAccess.escapeRefusal(player)
    }

    fun lostMessage(winner: Player) = "Oh dear, it seems you have lost to ${winner.username}."

    fun wonMessage(loser: Player) = "Congradulations! You easily defeated ${loser.username}."

    fun isLocked(slot: EquipmentType, match: DuelArenaMatch) = match.lockedSlots.any { it.slot == slot }
}
