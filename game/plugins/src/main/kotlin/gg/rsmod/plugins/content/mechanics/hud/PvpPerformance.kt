package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import java.util.Locale

/**
 * RuneLite PvP Performance Tracker (Matsyir, plugin hub; RUNELITE-PLUGINS-12 punt 10), server half. The donor guesses every
 * attack from OSRS animations, gear and assumed levels; this server KNOWS each attack (style, accuracy, max hit, the
 * defender's overhead, the attacker's prayers), so [attack] is called by the shared hit routine (combat PawnExt.dealHit)
 * for every player-on-player hit and the client panel only shows what arrives here.
 *
 * Statistics per fighter, as the donor's Fighter: off-pray hits (attacks the defender did not protect against), deserved
 * damage (accuracy x average hit), damage dealt, magic hits (landed / attempts, expected = sum of accuracies), offensive
 * pray (donor AnimationData.isUsingSuccessfulOffensivePray, with the 667 curses added: Turmoil, Leech Ranged/Magic) and
 * HP healed. A fight ends at a death or after [NEW_FIGHT_DELAY_MS] without an attack (donor NEW_FIGHT_DELAY 21 s).
 *
 * Payloads: `pvpf|<fight>` (a fight, new or updated - the client replaces the entry with that id) and `pvpclear`.
 * Fight: id|opponent|startMs|endMs|result|<my stats>|<opponent stats>; result 0 ongoing, 1 won, 2 lost, 3 ended.
 * Stats: attacks,offPray,deserved x10,dealt,magicAttacks,magicHits,magicExpected x100,offensivePray,hpHealed.
 */
object PvpPerformance {
    const val NEW_FIGHT_DELAY_MS = 21_000L
    const val MAX_SAVED = 200

    private val SAVED = AttributeKey<String>(persistenceKey = "pvp_performance")
    private val FIGHT = AttributeKey<Fight>()
    private val ACCURACY = AttributeKey<Double>()

    class Stats {
        var attacks = 0
        var offPray = 0
        var deserved = 0.0
        var dealt = 0
        var magicAttacks = 0
        var magicHits = 0
        var magicExpected = 0.0
        var offensivePray = 0
        var hpHealed = 0

        /**
         * RUNELITE-PLUGINS-12/19 Hits on robes (FightPerformance.calculateRobeHits): range/melee attacks THIS fighter took while the
         * legs / the body had ranged defence <= 0, and while both did. The client's robeHitFilter (BOTTOM/TOP/BOTH/EITHER) picks;
         * EITHER = bottom + top - both.
         */
        var robeBottom = 0
        var robeTop = 0
        var robeBoth = 0

        /**
         * RUNELITE-PLUGINS-12/46 KO chances (donor TrackedStatistic.KO_CHANCES): attacks by THIS fighter that could have killed -
         * accuracy x the chance a uniform 0..max roll reaches the target's lifepoints at the moment of the attack, > 0 - and the
         * chance that at least one did: 1 - product(1 - p). Sent as count, total x 10000.
         */
        var koChances = 0
        var noKo = 1.0

        fun encode() =
            "$attacks,$offPray,${Math.round(deserved * 10)},$dealt,$magicAttacks,$magicHits,${Math.round(magicExpected * 100)},$offensivePray,$hpHealed," +
                "$robeBottom,$robeTop,$robeBoth,$koChances,${Math.round((1.0 - noKo) * 10000)}"
    }

    class Fight(val id: Long, val opponent: String, val start: Long) {
        val me = Stats()
        val them = Stats()
        var last = start
        var end = 0L
        var result = 0

        fun encode() = "$id|${opponent.replace("|", "")}|$start|$end|$result|${me.encode()}|${them.encode()}"
    }

    var clock: () -> Long = System::currentTimeMillis

    /** Tests replace this (prayer varbits need a cache). */
    var offensiveCheck: (Player, CombatClass) -> Boolean = { p, s -> offensivePray(p, s) }

    /** (robe bottom, robe top) of a defender; tests replace this (item bonuses need a cache). */
    var robeCheck: (Player) -> Pair<Boolean, Boolean> = { p -> robes(p) }

    /** The donor's test: the worn legs / body item has ranged defence <= 0 (an empty slot is no robe). */
    fun robes(player: Player): Pair<Boolean, Boolean> {
        fun robe(slot: gg.rsmod.plugins.api.EquipmentType): Boolean {
            val id = player.equipment[slot.id]?.id ?: return false
            val def = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id) ?: return false
            return def.bonuses.getOrElse(gg.rsmod.plugins.api.BonusSlot.DEFENCE_RANGED.id) { 0 } <= 0
        }
        return robe(gg.rsmod.plugins.api.EquipmentType.LEGS) to robe(gg.rsmod.plugins.api.EquipmentType.CHEST)
    }

    /** The defender's lifepoints when the attack is made; tests replace this. */
    var hpCheck: (Player) -> Int = { p -> p.getCurrentLifepoints() }

    /** Chance one attack kills: accuracy x P(uniform 0..max >= hp) (the donor's KO chance, a roll of 0 never kills). */
    fun koChance(accuracy: Double, maxHit: Double, hp: Int): Double {
        val max = Math.floor(maxHit).toInt()
        if (hp <= 0 || max < hp) return 0.0
        return accuracy.coerceIn(0.0, 1.0) * (max - hp + 1).toDouble() / (max + 1).toDouble()
    }

    private fun on(player: Player) =ClientHudConfig.bool(player, "pvpperformancetracker.enabled")

    /** The formula wrappers of dealHit know the accuracy; the core routine that calls [attack] does not. */
    fun noteAccuracy(attacker: Player, accuracy: Double) {
        attacker.attr[ACCURACY] = accuracy
    }

    /** One player-on-player attack, at the moment it is made (before the hitsplat). Damage arrives with [landed]. */
    fun attack(attacker: Player, target: Player, style: CombatClass?, maxHit: Double, landed: Boolean): Pair<Stats, Stats>? {
        val noted = attacker.attr[ACCURACY]
        attacker.attr.remove(ACCURACY)
        val accuracy = noted ?: (if (landed) 1.0 else 0.0)
        if (style == null) return null
        val now = clock()
        val mine = fight(attacker, target.username, now)
        val theirs = fight(target, attacker.username, now)
        val offPray = !target.isProtectedFrom(style)
        val offensive = offensiveCheck(attacker, style)
        val ko = koChance(accuracy, maxHit, hpCheck(target))
        for (s in listOfNotNull(mine?.me, theirs?.them)) {
            s.attacks++
            if (ko > 0.0) {
                s.koChances++
                s.noKo *= 1.0 - ko
            }
            if (offPray) s.offPray++
            s.deserved += accuracy.coerceIn(0.0, 1.0) * maxHit.coerceAtLeast(0.0) / 2.0
            if (style == CombatClass.MAGIC) {
                s.magicAttacks++
                if (landed) s.magicHits++
                s.magicExpected += accuracy.coerceIn(0.0, 1.0)
            }
            if (offensive) s.offensivePray++
        }
        if (style != CombatClass.MAGIC) {
            val (bottom, top) = robeCheck(target)
            for (d in listOfNotNull(mine?.them, theirs?.me)) {
                if (bottom) d.robeBottom++
                if (top) d.robeTop++
                if (bottom && top) d.robeBoth++
            }
        }
        mine?.let { send(attacker, it) }
        theirs?.let { send(target, it) }
        return (mine?.me ?: Stats()) to (theirs?.them ?: Stats())
    }

    /** The damage of an attack from [attack], when its hitsplat lands. */
    fun landed(attacker: Player, target: Player, stats: Pair<Stats, Stats>, damage: Int) {
        if (damage <= 0) return
        stats.first.dealt += damage
        stats.second.dealt += damage
        attacker.attr[FIGHT]?.takeIf { it.me === stats.first }?.let { send(attacker, it) }
        target.attr[FIGHT]?.takeIf { it.them === stats.second }?.let { send(target, it) }
    }

    /** Lifepoints a player in a fight healed (food, potions, ...): Player.heal. */
    fun healed(player: Player, amount: Int) {
        if (amount <= 0) return
        val fight = player.attr[FIGHT]?.takeIf { it.end == 0L && clock() - it.last <= NEW_FIGHT_DELAY_MS } ?: return
        fight.me.hpHealed += amount
        send(player, fight)
        player.world.getPlayerForName(fight.opponent)?.attr?.get(FIGHT)?.takeIf { it.opponent == player.username && it.end == 0L }?.let {
            it.them.hpHealed += amount
            send(player.world.getPlayerForName(fight.opponent)!!, it)
        }
    }

    /** A player died: both fights end (won / lost). */
    fun died(victim: Player, killer: Player?) {
        finish(victim, 2)
        if (killer != null && killer.attr[FIGHT]?.opponent == victim.username) finish(killer, 1)
    }

    fun logout(player: Player) = finish(player, 3)

    private fun fight(player: Player, opponent: String, now: Long): Fight? {
        if (!on(player)) return null
        val current = player.attr[FIGHT]
        if (current != null && current.end == 0L && current.opponent == opponent && now - current.last <= NEW_FIGHT_DELAY_MS) {
            current.last = now
            return current
        }
        if (current != null && current.end == 0L) finish(player, 3)
        return Fight(now, opponent, now).also { player.attr[FIGHT] = it }
    }

    private fun finish(player: Player, result: Int) {
        val fight = player.attr[FIGHT] ?: return
        if (fight.end != 0L) return
        fight.end = clock()
        fight.result = result
        send(player, fight)
        save(player, fight)
        if (ClientHudConfig.bool(player, "pvpperformancetracker.fightLogInChat")) {
            val pct = if (fight.me.attacks == 0) 0 else fight.me.offPray * 100 / fight.me.attacks
            player.message(
                "PvP Performance vs ${fight.opponent}: off-pray ${fight.me.offPray}/${fight.me.attacks} ($pct%), deserved " +
                    String.format(Locale.ENGLISH, "%.0f", fight.me.deserved) + " vs " + String.format(Locale.ENGLISH, "%.0f", fight.them.deserved) + ".",
            )
        }
    }

    private fun limit(player: Player) = ClientHudConfig.get(player, "pvpperformancetracker.fightHistoryLimit").toIntOrNull()?.coerceIn(1, MAX_SAVED) ?: 100

    private fun save(player: Player, fight: Fight) {
        if (fight.me.attacks == 0 && fight.them.attacks == 0) return
        val lines = load(player) + fight.encode()
        player.attr[SAVED] = lines.takeLast(limit(player)).joinToString("\n")
    }

    fun load(player: Player): List<String> = player.attr[SAVED]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

    /** Login: the saved fights for the history panel. */
    fun push(player: Player) {
        if (!on(player)) return
        for (line in load(player)) ClientHud.send(player, "pvpf|$line")
    }

    /** The panel's "Clear all fights". */
    fun reset(player: Player) {
        player.attr.remove(SAVED)
        player.attr.remove(FIGHT)
        ClientHud.send(player, "pvpclear")
    }

    private fun send(player: Player, fight: Fight) {
        if (on(player)) ClientHud.send(player, "pvpf|${fight.encode()}")
    }

    /** Donor AnimationData.AttackStyle.isUsingSuccessfulOffensivePray + the 667 curses for the same style. */
    fun offensivePray(player: Player, style: CombatClass): Boolean =
        when (style) {
            CombatClass.MELEE ->
                Prayers.isActive(player, Prayer.PIETY) || Prayers.isActive(player, Prayer.ULTIMATE_STRENGTH) || AncientCurses.isTurmoilActive(player)
            CombatClass.RANGED ->
                Prayers.isActive(player, Prayer.RIGOUR) || Prayers.isActive(player, Prayer.EAGLE_EYE) ||
                    AncientCurses.isCurseActive(player, AncientCurse.LEECH_RANGED)
            CombatClass.MAGIC ->
                Prayers.isActive(player, Prayer.AUGURY) || Prayers.isActive(player, Prayer.MYSTIC_MIGHT) ||
                    AncientCurses.isCurseActive(player, AncientCurse.LEECH_MAGIC)
            else -> false
        }
}
