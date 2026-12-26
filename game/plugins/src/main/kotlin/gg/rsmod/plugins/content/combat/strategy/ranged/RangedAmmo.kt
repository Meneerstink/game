package gg.rsmod.plugins.content.combat.strategy.ranged

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.hasWeaponType
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.BowType
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.CrossbowType
import gg.rsmod.plugins.content.items.osrs.DizanasQuiver

private val SALAMANDER_WEAPONS = setOf(
    Items.ORANGE_SALAMANDER,
    Items.RED_SALAMANDER,
    Items.BLACK_SALAMANDER,
    Items.SWAMP_LIZARD,
)
private val SALAMANDER_AMMO = arrayOf(Items.SWAMP_TAR)

/**
 * The ammunition a bow or crossbow shot fires. OSRS Wiki "Dizana's quiver": the quiver is "an additional ammunition slot,
 * which can only be filled with arrows or bolts", with "the ammo in the actual ammo slot prioritised"; the ammo used
 * "depend[s] on the player's currently equipped ranged weapon". So the worn ammo slot fires when it suits the weapon,
 * otherwise the ammo stored in a worn Dizana's quiver does.
 *
 * Weapons without an ammo list here keep the old behaviour (the ammo slot as it is). Ranged attack/strength bonuses of the
 * fired quiver ammo replace those of the unused slot ammo for a quiver shot, and (audit I-01) ammunition the weapon does not fire
 * adds no bonuses at all (the wiki DPS calculator `ammoApplicability` counts ammo bonuses only for ammo the weapon uses).
 */
object RangedAmmo {
    data class Fired(val item: Item, val fromQuiver: Boolean)
    private data class Spent(val item: Int, val weapon: Int?, val cycle: Int)
    private val LAST_SPENT = gg.rsmod.game.model.attr.AttributeKey<Spent>(resetOnDeath = true)

    /** The last arrow/bolt may already be removed before dealHit checks Slayer weapon immunity. */
    fun spentThisCycle(player: Player): Int? = player.attr[LAST_SPENT]?.takeIf {
        it.cycle == player.world.currentCycle && it.weapon == player.getEquipment(EquipmentType.WEAPON)?.id
    }?.item

    /** Ammo item ids the wielded weapon accepts, or null when the weapon has no ammo list. */
    fun validAmmo(weaponId: Int?): Array<Int>? =
        when {
            gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(weaponId) ->
                gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.bolts.toTypedArray()
            weaponId in SALAMANDER_WEAPONS -> SALAMANDER_AMMO
            else -> CrossbowType.values.firstOrNull { it.item == gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.bowBase(weaponId) }?.ammo
                ?: BowType.values.firstOrNull { it.item == gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.bowBase(weaponId) }?.ammo?.takeIf { it.isNotEmpty() }?.let(::withSeekingArrows)
        }

    fun isSalamander(weaponId: Int?): Boolean = weaponId in SALAMANDER_WEAPONS

    /** A bow that fires a base arrow tier also fires that tier's seeking arrow (ammo2, [Arrows.SEEKING_ARROWS]), and one for rune arrows also ice arrows. */
    fun withSeekingArrows(ammo: Array<Int>): Array<Int> =
        ammo + gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Arrows.SEEKING_ARROWS
            .filterValues { base -> base.any { it in ammo } }.keys +
            gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Arrows.ICE_ARROWS.filter { gg.rsmod.plugins.api.cfg.Items.RUNE_ARROW in ammo }

    fun fired(player: Player): Fired? {
        if (gg.rsmod.plugins.content.starter.DeadmanStarterPack.isBow(player.getEquipment(EquipmentType.WEAPON)?.id)) return null
        // Crystal bows and the Bow of Faerdhinen generate their own arrows: worn ammo is never fired or used.
        if (gg.rsmod.plugins.content.items.osrs.CrystalEquipment.isCrystalBow(player.getEquipment(EquipmentType.WEAPON)?.id)) return null
        // Craw's bow and the Webweaver bow run on revenant ether (OSRS Wiki "does not require ammunition"): worn arrows are neither fired
        // nor counted. Without this a dragon arrow in the slot added +60 ranged strength.
        if (player.getEquipment(EquipmentType.WEAPON)?.id in gg.rsmod.plugins.content.items.osrs.RevenantBows.ALL) return null
        val slot = player.getEquipment(EquipmentType.AMMO)
        // A duel with the ammunition slot disabled also disables the quiver's own ammunition.
        val stored =
            DizanasQuiver.storedAmmo(player.getEquipment(EquipmentType.CAPE))
                ?.takeUnless { gg.rsmod.plugins.content.activity.duel_arena.DuelArenaRules.ammoLocked(player) }
        val valid = validAmmo(player.getEquipment(EquipmentType.WEAPON)?.id)
        if (valid == null) {
            // No ammo list for this weapon: a bow fires arrows and a crossbow bolts, from the ammo slot first, then the quiver
            // (so a god blessing or other non-ammo item in the ammo slot is never fired). Other weapons keep the slot as it is.
            val kind =
                when {
                    player.hasWeaponType(gg.rsmod.plugins.api.WeaponType.BOW) -> gg.rsmod.plugins.api.ProjectileType.ARROW
                    player.hasWeaponType(gg.rsmod.plugins.api.WeaponType.CROSSBOW) -> gg.rsmod.plugins.api.ProjectileType.BOLT
                    else -> return slot?.let { Fired(it, false) }
                }
            fun isKind(id: Int) = RangedProjectile.values.any { id in it.items && it.type == kind }
            if (slot != null && isKind(slot.id)) return Fired(slot, false)
            return stored?.takeIf { isKind(it.id) }?.let { Fired(it, true) }
        }
        if (slot != null && slot.id in valid) return Fired(slot, false)
        return if (stored != null && stored.id in valid) Fired(stored, true) else null
    }

    /** Uses [amount] of the fired ammo from the slot it came from. */
    fun consume(
        player: Player,
        fired: Fired,
        amount: Int = 1,
    ) {
        player.attr[LAST_SPENT] = Spent(fired.item.id, player.getEquipment(EquipmentType.WEAPON)?.id, player.world.currentCycle)
        if (fired.fromQuiver) DizanasQuiver.removeStored(player, amount) else player.equipment.remove(fired.item.id, amount)
    }

    /**
     * Bonus change for the ammunition the shot does not use (called for bows, crossbows and every other non-thrown weapon):
     * - a quiver shot uses the stored ammo's bonus instead of the slot's;
     * - Audit I-01: ammunition in the ammo slot that the weapon does not fire (Bow of Faerdhinen / crystal bows, or ammo the weapon
     *   does not accept) adds nothing, as in OSRS (wiki DPS calculator `ammoApplicability`). A non-ammunition item in the slot (god
     *   blessing) always keeps its bonuses.
     * 0 when the slot ammo is the ammo that fires.
     */
    fun quiverBonusCorrection(
        player: Player,
        slot: BonusSlot,
    ): Int {
        val slotId = player.getEquipment(EquipmentType.AMMO)?.id
        val fired = fired(player)
        if (fired != null && !fired.fromQuiver) return 0
        fun bonus(id: Int?) = if (id == null) 0 else player.world.definitions.get(ItemDef::class.java, id).bonuses[slot.id]
        val unusedSlotAmmo = if (slotId != null && isAmmunition(slotId)) bonus(slotId) else 0
        val quiverAmmo = if (fired != null) bonus(fired.item.id) else 0
        return quiverAmmo - unusedSlotAmmo
    }

    /** Audit I-01: arrows, bolts, javelins, darts, knives, ... - anything a ranged weapon can fire (not a god blessing). */
    fun isAmmunition(itemId: Int): Boolean = gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isBolt(itemId) || RangedProjectile.values.any { itemId in it.items }
}
