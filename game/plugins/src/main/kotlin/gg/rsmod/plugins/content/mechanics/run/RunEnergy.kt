package gg.rsmod.plugins.content.mechanics.run

import gg.rsmod.game.model.attr.HAMSTRING
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import kotlin.math.min
import kotlin.math.floor

/**
 * @author Tom <rspsmods@gmail.com>
 */
object RunEnergy {
    val RUN_DRAIN = TimerKey()

    /**
     * OSRS Wiki "Energy" (audit 30-12; ours was an unsourced curve: 0.50% a tick at 99 Agility without weight where OSRS takes 0.40%, and 0.36%
     * back where OSRS gives 0.24%). In units of 1/100 percent: floor(60 + 67 x weight / 64) x (1 - agility / 300), weight between 0 and 64 kg.
     */
    fun drainPerTick(agility: Int, weight: Double): Double =
        floor(floor(60 + 67 * weight.coerceIn(0.0, 64.0) / 64) * (1 - agility / 300.0)) / 100

    /** Standing or walking: floor(agility / 10) + 15, in 1/100 percent. Resting and musicians are of this revision and keep their own rate. */
    fun recoverPerTick(agility: Int): Double = (agility / 10 + 15) / 100.0

    /** OSRS Wiki "Morrigan's throwing axe" (all versions, Deadman Mode included): Hamstring makes the target's run energy
     * "drain 6x faster" for the next minute (was 4, unsourced). */
    const val HAMSTRING_DRAIN_MULTIPLIER = 6

    /** All Settings 389 (OSRS "Energy threshold to re-enable running"): after run energy NATURALLY ran out, running switches itself
     *  back on at this much energy; 0 = "Do not enable" (OSRS default). SETTINGS-OSRS-ALLSETTINGS/20. */
    val REENABLE_AT = gg.rsmod.game.model.attr.AttributeKey<Int>(persistenceKey = "run_reenable_at")

    /** Set when the energy ran out while running; cleared by the player's own run click or by the re-enable. */
    private val DEPLETED = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    fun reenableAt(p: Player): Int = (p.attr[REENABLE_AT] ?: 0).coerceIn(0, 100)

    /** Pure, for the tests: running comes back on once the energy reached the threshold after it ran out. */
    fun shouldReenable(depleted: Boolean, threshold: Int, energy: Double, runState: Int): Boolean =
        depleted && threshold > 0 && runState == 0 && energy >= threshold

    fun toggle(p: Player) {
        if (p.isResting()) {
            return
        }
        p.attr.remove(DEPLETED)
        if (p.runEnergy >= 1.0) {
            p.toggleVarp(Varps.RUN_STATE)
        } else {
            p.setVarp(Varps.RUN_STATE, 0)
            p.message("You don't have enough run energy left.")
        }
        gg.rsmod.plugins.content.inter.gameframe.ControlsSettings.renderRun(p)
    }

    /** The orb's energy, and the Controls Settings Run button (CONTROLS-SETTINGS) when the whole percent changed. */
    private fun sendEnergy(p: Player) {
        p.sendRunEnergy(p.runEnergy.toInt())
        gg.rsmod.plugins.content.inter.gameframe.ControlsSettings.energyChanged(p)
    }

    fun drain(p: Player) {
        if (p.isRunning() && p.hasMoveDestination()) {
            // N463 Ruinous Grace: "When running, Prayer points are drained instead of run energy" - the prayer's own drain is the cost.
            if (!p.hasStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.RUN) &&
                !gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.graceKeepsRunEnergy(p)
            ) {
                var decrement = drainPerTick(p.skills.getCurrentLevel(Skills.AGILITY), p.weight)

                if (p.attr.has(HAMSTRING)) {
                    decrement *= HAMSTRING_DRAIN_MULTIPLIER
                }
                // OSRS stamina potions: "a 70% reduction in run energy depletion" while the effect lasts (StaminaPotions).
                decrement *= gg.rsmod.plugins.content.items.potion.StaminaPotions.drainMultiplier(p)

                p.runEnergy = 0.0.coerceAtLeast((p.runEnergy - decrement))
                if (p.runEnergy <= 0) {
                    p.varps.setState(Varps.RUN_STATE, 0)
                    p.attr[DEPLETED] = true
                }
                sendEnergy(p)
            }
        } else if (p.runEnergy < 100.0 && p.lock.canRestoreRunEnergy()) {
            val agilityLevel = p.skills.getCurrentLevel(Skills.AGILITY)
            val recovery =
                when (p.getVarp(Varps.RUN_STATE)) {
                    3 -> recoverRateResting(agilityLevel)
                    4 -> recoverRateMusician(agilityLevel)
                    // OSRS Wiki Agility cape: +3% natural restoration while worn, shared by the plain max cape.
                    // The graceful outfit: up to 30% (Graceful).
                    else -> recoverPerTick(agilityLevel) * gg.rsmod.plugins.content.skills.agility.Graceful.restoreFactor(p) *
                        if (gg.rsmod.plugins.content.skills.SkillcapePerks.worn(p, gg.rsmod.plugins.content.skills.Skillcapes.AGILITY)) 1.03 else 1.0
                }
            p.runEnergy = 100.0.coerceAtMost((p.runEnergy + recovery))
            if (shouldReenable(p.attr[DEPLETED] == true, reenableAt(p), p.runEnergy, p.getVarp(Varps.RUN_STATE))) {
                p.attr.remove(DEPLETED)
                p.setVarp(Varps.RUN_STATE, 1)
                gg.rsmod.plugins.content.inter.gameframe.ControlsSettings.renderRun(p)
            }
            sendEnergy(p)
        }
    }

    fun renew(
        p: Player,
        amount: Double,
    ) {
        p.runEnergy = min(100.0, p.runEnergy + amount)
        sendEnergy(p)
    }

    private fun recoverRateResting(agilityLevel: Int) = agilityLevel.interpolate(1.68, 2.4, 1, 99)

    private fun recoverRateMusician(agilityLevel: Int) = agilityLevel.interpolate(2.28, 4.0, 1, 99)
}
