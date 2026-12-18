package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.POTION_DELAY
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The raid's gourd potions (OSRS Wiki Chambers of Xeric 'Supplies' table + Overload (Chambers of Xeric)): Elder (Attack/Strength/Defence),
 * Twisted (Ranged), Kodai (Magic), Revitalisation (restores stats and Prayer), Prayer enhance (prayer over time), Xeric's aid (works as a
 * Saradomin brew), Overload (all combat stats by 4+10% / 5+13% / 6+16% for weak / normal / strong, damaging 50, reapplied every 15 seconds
 * for 5 minutes, then healing 50). Item ids: 4 doses ascending per strength (-) / normal / (+) from the first-dose ids below (cache names).
 * Only usable inside the raid (tsps message 'You can only sip this potion while inside the Chambers of Xeric.'); the gourd is gone with the
 * last sip.
 * AANVUL-RAIDS-1512/02 OVERGENOMEN van OpenRune (ISC) content/other/consumables/.../potion/cox/CoxPotionTier.kt + CoxPotionEffect.kt +
 * CoxPrayerEnhanceEffect.kt + overload/OverloadRegistry.kt + OverloadEffectService.kt: Elder = Att/Str/Def, Twisted = Ranged + Defence,
 * Kodai = Magic + Defence (4+10% / 5+13% / 6+16%); Revitalisation restores every drained stat but Hitpoints by 5+20% / 8+25% / 11+30% of
 * the base; Xeric's aid boosts Hitpoints 2+10% / 3+12% / 5+15% and Defence 2+15% / 3+18% / 5+20% of the base and drains Att/Str/Ranged/
 * Magic by 2+8% / 2+9% / 4+10% of the current level (never below 1); Prayer enhance = (base Prayer * 30/40/50% + 13/22/31) activations of
 * 1 Prayer point over 500 ticks, one per min(500 / activations, 63) ticks, warning 50 ticks before the end; Overload = 5 hits of 10
 * every 2 ticks (first after 2), boosts refreshed every 25 ticks for 500 ticks, warning 17 ticks before the end, then heal 50.
 * Antipoison (-) / potion / (+) = antipoison / superantipoison / antidote+ (Wiki). LATER: potion points (Wiki gives no numbers).
 */
object CoxPotions {
    enum class Kind(val firstDose: IntArray) {
        ELDER(intArrayOf(20913, 20917, 20921)), TWISTED(intArrayOf(20925, 20929, 20933)), KODAI(intArrayOf(20937, 20941, 20945)),
        REVITALISATION(intArrayOf(20949, 20953, 20957)), PRAYER_ENHANCE(intArrayOf(20961, 20965, 20969)),
        XERICS_AID(intArrayOf(20973, 20977, 20981)), OVERLOAD(intArrayOf(20985, 20989, 20993)),
        ANTIPOISON(intArrayOf(25754, 25758, 25762)),
    }

    data class Dose(val kind: Kind, val tier: Int, val doses: Int, val osrs: Int)

    // OpenRune CoxPotionTier.kt (Weak / Normal / Strong).
    internal val FLAT = intArrayOf(4, 5, 6)
    internal val PERCENT = intArrayOf(10, 13, 16)
    internal val RESTORE_FLAT = intArrayOf(5, 8, 11)
    internal val RESTORE_PERCENT = intArrayOf(20, 25, 30)
    internal val AID_HEAL_FLAT = intArrayOf(2, 3, 5)
    internal val AID_HEAL_PERCENT = intArrayOf(10, 12, 15)
    internal val AID_DEFENCE_FLAT = intArrayOf(2, 3, 5)
    internal val AID_DEFENCE_PERCENT = intArrayOf(15, 18, 20)
    internal val AID_DRAIN_FLAT = intArrayOf(2, 2, 4)
    internal val AID_DRAIN_PERCENT = intArrayOf(8, 9, 10)
    internal val ENHANCE_PERCENT = intArrayOf(30, 40, 50)
    internal val ENHANCE_FLAT = intArrayOf(13, 22, 31)

    // OpenRune CoxPrayerEnhanceEffect.kt companion.
    internal const val ENHANCE_EFFECT_TICKS = 500
    internal const val ENHANCE_MAX_INTERVAL = 63
    internal const val ENHANCE_WARNING_LEAD = 50

    // OpenRune OverloadRegistry.kt.
    internal const val OVERLOAD_DURATION = 500
    internal const val OVERLOAD_REFRESH = 25
    internal const val OVERLOAD_WARNING_LEAD = 17
    internal const val OVERLOAD_DAMAGE_INTERVAL = 2
    internal const val OVERLOAD_DAMAGE_HITS = 5
    internal const val OVERLOAD_DAMAGE_PER_HIT = 10

    /** OpenRune CoxPotionTier.prayerEnhanceActivations (at least 1). */
    fun enhanceActivations(tier: Int, basePrayer: Int): Int = maxOf(1, basePrayer * ENHANCE_PERCENT[tier] / 100 + ENHANCE_FLAT[tier])

    /** OpenRune CoxPrayerEnhanceEffect.apply: min(EFFECT_TICKS / activations, MAX_INTERVAL), at least 1. */
    fun enhanceInterval(activations: Int): Int = minOf(ENHANCE_EFFECT_TICKS / activations, ENHANCE_MAX_INTERVAL).coerceAtLeast(1)

    /** OpenRune drainCurrentStat: current * percent / 100 + constant, never below 1. */
    fun aidDrained(tier: Int, current: Int): Int =
        if (current <= 1) current else current - minOf(current * AID_DRAIN_PERCENT[tier] / 100 + AID_DRAIN_FLAT[tier], current - 1)

    /** OSRS id -> dose. */
    val DOSES: Map<Int, Dose> = Kind.values().flatMap { k -> k.firstDose.flatMapIndexed { tier, first -> (0..3).map { d -> first + d to Dose(k, tier, d + 1, first + d) } } }.toMap()

    fun local(d: Dose): Int? = CoxIds.item(d.osrs)

    private class Overload(val endsAt: Int, var nextBoostAt: Int, val tier: Int, var warned: Boolean = false)
    private class Enhance(val endsAt: Int, var nextAt: Int, val interval: Int, var remaining: Int, var warned: Boolean = false)
    private val overloads = ConcurrentHashMap<String, Overload>()
    private val enhances = ConcurrentHashMap<String, Enhance>()

    private val COMBAT = intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)

    private fun boost(p: Player, skill: Int, flat: Int, percent: Int) {
        val amount = flat + p.skills.getMaxLevel(skill) * percent / 100
        p.skills.alterCurrentLevel(skill, amount, amount)
    }

    fun drink(p: Player, slot: Int, osrs: Int) {
        val d = DOSES[osrs] ?: return
        val local = local(d) ?: return
        if (p.inventory[slot]?.id != local) return
        if (p.timers.has(POTION_DELAY)) return
        if (CoxRaids.raidAt(p.tile) == null) { p.message("You can only sip this potion while inside the Chambers of Xeric."); return }
        if (d.kind == Kind.OVERLOAD && p.getCurrentLifepoints() <= 50) { p.message("You need more than 50 Hitpoints to survive the power of the overload."); return }
        if (!p.inventory.remove(local, 1, beginSlot = slot).hasSucceeded()) return
        if (d.doses > 1) CoxIds.item(d.osrs - 1)?.let { p.inventory.add(it, 1, beginSlot = slot) }
        p.animate(Anims.EAT_FOOD)
        p.playSound(Sfx.LIQUID)
        p.timers[POTION_DELAY] = 3
        p.timers[FOOD_DELAY] = 3
        apply(p, d)
        val name = p.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, local).name.replace(Regex(" ?\\(([1234])\\)$"), "").lowercase()
        p.filterableMessage("You drink some of your $name.")
        p.filterableMessage(if (d.doses == 1) "You have finished your potion." else if (d.doses - 1 == 1) "You have 1 dose of potion left." else "You have ${d.doses - 1} doses of potion left.")
    }

    private fun apply(p: Player, d: Dose) {
        val t = d.tier
        when (d.kind) {
            Kind.ELDER -> intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { boost(p, it, FLAT[t], PERCENT[t]) }
            Kind.TWISTED -> intArrayOf(Skills.RANGED, Skills.DEFENCE).forEach { boost(p, it, FLAT[t], PERCENT[t]) }
            Kind.KODAI -> intArrayOf(Skills.MAGIC, Skills.DEFENCE).forEach { boost(p, it, FLAT[t], PERCENT[t]) }
            Kind.REVITALISATION -> {
                // OpenRune applyRevitalisation: every stat but Hitpoints, only when drained (Prayer: its points and its level).
                val prayerBase = p.skills.getMaxLevel(Skills.PRAYER)
                if (p.getCurrentPrayerPoints() < p.getMaximumPrayerPoints()) p.restorePrayer(RESTORE_FLAT[t] + prayerBase * RESTORE_PERCENT[t] / 100)
                for (s in 0..24) {
                    if (s == Skills.CONSTITUTION) continue
                    val base = p.skills.getMaxLevel(s)
                    val cur = p.skills.getCurrentLevel(s)
                    if (cur < base) p.skills.setCurrentLevel(s, minOf(base, cur + RESTORE_FLAT[t] + base * RESTORE_PERCENT[t] / 100))
                }
            }
            Kind.PRAYER_ENHANCE -> {
                val activations = enhanceActivations(t, p.skills.getMaxLevel(Skills.PRAYER))
                val interval = enhanceInterval(activations)
                val now = p.world.currentCycle
                enhances[p.username.lowercase()] = Enhance(now + ENHANCE_EFFECT_TICKS, now + interval, interval, activations)
            }
            Kind.XERICS_AID -> {
                val def = AID_DEFENCE_FLAT[t] + p.skills.getMaxLevel(Skills.DEFENCE) * AID_DEFENCE_PERCENT[t] / 100
                p.skills.alterCurrentLevel(Skills.DEFENCE, def, def)
                val hpMax = p.getMaximumLifepoints()
                val heal = AID_HEAL_FLAT[t] + hpMax * AID_HEAL_PERCENT[t] / 100
                p.setCurrentLifepoints(maxOf(p.getCurrentLifepoints(), minOf(hpMax + heal, p.getCurrentLifepoints() + heal)))
                intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.MAGIC, Skills.RANGED).forEach { s ->
                    p.skills.setCurrentLevel(s, aidDrained(t, p.skills.getCurrentLevel(s)))
                }
            }
            Kind.ANTIPOISON -> {
                gg.rsmod.plugins.content.mechanics.poison.Poison.cure(p)
                p.timers[gg.rsmod.game.model.timer.POISON_IMMUNITY] = intArrayOf(
                    gg.rsmod.plugins.content.items.potion.PotionEffects.ANTIPOISON_IMMUNITY_TICKS,
                    gg.rsmod.plugins.content.items.potion.PotionEffects.SUPER_ANTIPOISON_IMMUNITY_TICKS,
                    gg.rsmod.plugins.content.items.potion.PotionEffects.ANTIPOISON_PLUS_IMMUNITY_TICKS)[t]
            }
            Kind.OVERLOAD -> {
                COMBAT.forEach { boost(p, it, FLAT[t], PERCENT[t]) }
                overloads[p.username.lowercase()] = Overload(p.world.currentCycle + OVERLOAD_DURATION, p.world.currentCycle + OVERLOAD_REFRESH, t)
                // OpenRune OverloadEffectService.processDamage: 5 hits of 10, every 2 ticks, the first 2 ticks after the sip.
                p.queue { repeat(OVERLOAD_DAMAGE_HITS) { wait(OVERLOAD_DAMAGE_INTERVAL); p.hit(OVERLOAD_DAMAGE_PER_HIT) } }
            }
        }
    }

    /** Every tick (cox_raid.plugin.kts): overloads reapply every 15 seconds for 5 minutes then heal 50; prayer enhance a point every 6 ticks. */
    fun tick(world: gg.rsmod.game.model.World) {
        val now = world.currentCycle
        for ((name, o) in overloads.entries.toList()) {
            val p = world.getPlayerForName(name) ?: continue
            if (now >= o.endsAt) {
                overloads.remove(name)
                COMBAT.forEach { s -> if (p.skills.getCurrentLevel(s) > p.skills.getMaxLevel(s)) p.skills.setCurrentLevel(s, p.skills.getMaxLevel(s)) }
                p.heal(50)
                p.message("<col=ef1020>The effects of overload have worn off, and you feel normal again.</col>")
                continue
            }
            if (!o.warned && o.endsAt - now <= OVERLOAD_WARNING_LEAD) {
                o.warned = true
                p.message("The effects of overload will wear off in 10 seconds.")
            }
            if (now >= o.nextBoostAt) { o.nextBoostAt = now + OVERLOAD_REFRESH; COMBAT.forEach { boost(p, it, FLAT[o.tier], PERCENT[o.tier]) } }
        }
        for ((name, e) in enhances.entries.toList()) {
            val p = world.getPlayerForName(name) ?: continue
            if (now >= e.endsAt) {
                enhances.remove(name)
                p.message("Your prayer enhance effect has worn off.")
                continue
            }
            if (!e.warned && e.endsAt - now <= ENHANCE_WARNING_LEAD) {
                e.warned = true
                p.message("Your prayer enhance potion is about to expire.")
            }
            if (now >= e.nextAt) {
                e.nextAt = now + e.interval
                if (p.getCurrentPrayerPoints() < p.getMaximumPrayerPoints()) p.restorePrayer(1)
                e.remaining--
                if (e.remaining <= 0) {
                    enhances.remove(name)
                    p.message("Your prayer enhance effect has worn off.")
                }
            }
        }
    }

    /** Client Timers & Buffs (RUNELITE-GELIJK-1212/13): ticks until the running overload / prayer enhance ends, 0 = none. */
    fun overloadTicks(p: Player): Int = if (overloads.isEmpty()) 0 else overloads[p.username.lowercase()]?.let { maxOf(0, it.endsAt - p.world.currentCycle) } ?: 0
    fun prayerEnhanceTicks(p: Player): Int = if (enhances.isEmpty()) 0 else enhances[p.username.lowercase()]?.let {
        val now = p.world.currentCycle
        maxOf(0, minOf(it.endsAt - now, it.nextAt - now + (it.remaining - 1) * it.interval))
    } ?: 0

    /** Leaving the raid ends the raid's potion effects. */
    fun clear(p: Player) { overloads.remove(p.username.lowercase()); enhances.remove(p.username.lowercase()) }
}
