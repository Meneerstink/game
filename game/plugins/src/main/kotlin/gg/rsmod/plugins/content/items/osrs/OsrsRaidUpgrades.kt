package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment

/**
 * OSRS-ONTBREKEND-2012 punt 3/4/5 (owner 20-12: 'eye of ayak holy sang staff', 'dinhz blazing ghomal avernic 5 en 6 d hide shielden',
 * 'jucticiair xerician robes'). Imported in batch punt-030405 (tx-20261220-062317, OSRS ids in the comments, stats from the OSRS cache).
 *
 * Their OSRS sources are not on this server (ToB Hard Mode holy ornament kit, the blazing bulwark kit, Ghommal's combat achievement tiers,
 * ToB Justiciar, Lizardman shaman Xerician fabric), so by the owner's rule (20-12 c) they come from Nigel for Deadman Points:
 * Justiciar and Xerician are sold ([gg.rsmod.plugins.content.mechanics.deadman.NigelWares.Gear]); the four upgrades take the player's own
 * base item ([Upgrade]) and can be undone with the item's own Revert / Dismantle option (the points are not refunded).
 */
object OsrsRaidUpgrades {
    const val EYE_OF_AYAK = 26021 // OSRS 31113
    const val EYE_OF_AYAK_UNCHARGED = 26022 // OSRS 31115
    const val HOLY_SANGUINESTI_STAFF = 26023 // OSRS 25731
    const val HOLY_SANGUINESTI_STAFF_UNCHARGED = 26024 // OSRS 25733
    const val DINHS_BLAZING_BULWARK = 26025 // OSRS 28682
    const val GHOMMALS_AVERNIC_DEFENDER_5 = 26026 // OSRS 27550
    const val GHOMMALS_AVERNIC_DEFENDER_6 = 26027 // OSRS 27552
    const val GREEN_DHIDE_SHIELD = 26028 // OSRS 22275
    const val BLUE_DHIDE_SHIELD = 26029 // OSRS 22278
    const val RED_DHIDE_SHIELD = 26030 // OSRS 22281
    const val BLACK_DHIDE_SHIELD = 26031 // OSRS 22284
    const val JUSTICIAR_FACEGUARD = 26032 // OSRS 22326
    const val JUSTICIAR_CHESTGUARD = 26033 // OSRS 22327
    const val JUSTICIAR_LEGGUARDS = 26034 // OSRS 22328
    const val XERICIAN_HAT = 26035 // OSRS 13385
    const val XERICIAN_TOP = 26036 // OSRS 13387
    const val XERICIAN_ROBE = 26037 // OSRS 13389

    /** Dinh's bulwark = CoX import of OSRS 21015 (data/cfg/cox/ids.tsv; [gg.rsmod.plugins.content.activity.cox.DinhsBulwark.OSRS]). */
    const val DINHS_BULWARK = 24938

    val GHOMMALS = setOf(GHOMMALS_AVERNIC_DEFENDER_5, GHOMMALS_AVERNIC_DEFENDER_6)
    val BULWARKS = setOf(DINHS_BULWARK, DINHS_BLAZING_BULWARK)

    /**
     * A Nigel upgrade of the player's own [base] item into [result]. Holy sanguinesti also takes a charged Sanguinesti staff and keeps
     * its charges ([resultFor]). Prices (ours, logged on OSRS-ONTBREKEND-2012/16).
     */
    enum class Upgrade(val base: Int, val result: Int, val price: Int, val named: String) {
        HOLY_SANGUINESTI(Items.SANGUINESTI_STAFF_UNCHARGED, HOLY_SANGUINESTI_STAFF_UNCHARGED, 2_500, "Holy sanguinesti staff"),
        BLAZING_BULWARK(DINHS_BULWARK, DINHS_BLAZING_BULWARK, 2_500, "Dinh's blazing bulwark"),
        GHOMMALS_5(Items.AVERNIC_DEFENDER, GHOMMALS_AVERNIC_DEFENDER_5, 3_000, "Ghommal's avernic defender 5"),
        GHOMMALS_6(Items.AVERNIC_DEFENDER, GHOMMALS_AVERNIC_DEFENDER_6, 5_000, "Ghommal's avernic defender 6"),
        ;

        /** What [heldId] becomes, or null when it is not this upgrade's base. */
        fun resultFor(heldId: Int): Int? =
            when {
                heldId == base -> result
                this == HOLY_SANGUINESTI && heldId == Items.SANGUINESTI_STAFF -> HOLY_SANGUINESTI_STAFF
                else -> null
            }

        val accepted: Set<Int> get() = if (this == HOLY_SANGUINESTI) setOf(base, Items.SANGUINESTI_STAFF) else setOf(base)
    }

    /** Revert / Dismantle: the upgraded item -> the base item (charges stay on a charged staff). */
    val REVERT: Map<Int, Int> =
        mapOf(
            HOLY_SANGUINESTI_STAFF to Items.SANGUINESTI_STAFF,
            HOLY_SANGUINESTI_STAFF_UNCHARGED to Items.SANGUINESTI_STAFF_UNCHARGED,
            DINHS_BLAZING_BULWARK to DINHS_BULWARK,
            GHOMMALS_AVERNIC_DEFENDER_5 to Items.AVERNIC_DEFENDER,
            GHOMMALS_AVERNIC_DEFENDER_6 to Items.AVERNIC_DEFENDER,
            // AUDIT-2612: these three had a dead "Dismantle".
            OsrsMeleeWeapons.HOLY_GHRAZI_RAPIER to OsrsMeleeWeapons.GHRAZI_RAPIER,
            OsrsMeleeWeapons.HOLY_SCYTHE_OF_VITUR_UNCHARGED to OsrsMeleeWeapons.SCYTHE_OF_VITUR_UNCHARGED,
            OsrsMeleeWeapons.SANGUINE_SCYTHE_OF_VITUR_UNCHARGED to OsrsMeleeWeapons.SCYTHE_OF_VITUR_UNCHARGED,
        )

    val JUSTICIAR = setOf(JUSTICIAR_FACEGUARD, JUSTICIAR_CHESTGUARD, JUSTICIAR_LEGGUARDS)

    /**
     * OSRS Wiki "Justiciar armour" set effect: with all three pieces worn, damage taken is reduced by the wearer's defence bonus against
     * the attack's style divided by 3,000 (+300 = 10 %); it does not work against other players. An NPC melee hit uses the NPC's
     * own attack style (combat def), a magic-melee hit the magic defence.
     */
    fun wearsJusticiar(player: Player): Boolean =
        player.getEquipment(EquipmentType.HEAD)?.id == JUSTICIAR_FACEGUARD &&
            player.getEquipment(EquipmentType.CHEST)?.id == JUSTICIAR_CHESTGUARD &&
            player.getEquipment(EquipmentType.LEGS)?.id == JUSTICIAR_LEGGUARDS

    fun justiciarReduce(damage: Int, defenceBonus: Int): Int {
        if (damage <= 0) return damage
        // Jagex's Theatre of Blood launch example rounds the remaining damage down: 30 × 0.85 = 25.
        // The set removes at least one damage, and a negative defence bonus must never increase damage.
        val numerator = 3_000L - defenceBonus.coerceIn(0, 3_000)
        val remaining = (damage.toLong() * numerator / 3_000L).toInt()
        return minOf(damage - 1, remaining)
    }

    fun modifyIncoming(attacker: Pawn, target: Player, hitType: HitType, damage: Int): Int {
        if (attacker !is Npc || damage <= 0 || !wearsJusticiar(target)) return damage
        val b = target.equipmentBonuses
        val bonus =
            when (hitType) {
                HitType.RANGE -> b[BonusSlot.DEFENCE_RANGED.id]
                HitType.MAGIC -> b[BonusSlot.DEFENCE_MAGIC.id]
                HitType.MELEE ->
                    when (attacker.combatDef.attackStyleType) {
                        StyleType.STAB -> b[BonusSlot.DEFENCE_STAB.id]
                        StyleType.SLASH -> b[BonusSlot.DEFENCE_SLASH.id]
                        StyleType.CRUSH -> b[BonusSlot.DEFENCE_CRUSH.id]
                        StyleType.MAGIC_MELEE -> b[BonusSlot.DEFENCE_MAGIC.id]
                        else -> minOf(b[BonusSlot.DEFENCE_STAB.id], b[BonusSlot.DEFENCE_SLASH.id], b[BonusSlot.DEFENCE_CRUSH.id])
                    }
                else -> return damage
            }
        return justiciarReduce(damage, bonus)
    }
}
