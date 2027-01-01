package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.GOD_SPELL_CHARGE_TIMER
import gg.rsmod.game.model.timer.STAFF_OF_LIGHT_TIMER
import gg.rsmod.game.model.timer.STUN_TIMER
import gg.rsmod.game.model.timer.SUPER_ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.activity.cox.CoxPotions
import gg.rsmod.plugins.content.activity.toa.ToaConsumables
import gg.rsmod.plugins.content.areas.godwars.GodWars
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves
import gg.rsmod.plugins.content.items.cannon.DwarfMultiCannon
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.items.osrs.DragonfireBlast
import gg.rsmod.plugins.content.items.osrs.StaffOfTheDead
import gg.rsmod.plugins.content.items.potion.BrewPotions
import gg.rsmod.plugins.content.items.potion.StaminaPotions
import gg.rsmod.plugins.content.magic.SpellbookSwap
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems

/**
 * RUNELITE-GELIJK-1212/13: the RuneLite Timers & Buffs infoboxes (1.13.10, timersandbuffs/GameTimer + GameCounter) beyond the PK and
 * damage-over-time block of the `tmr` payload. Every value is the running server state, read each tick; `buf|<key>:<value>;...` names
 * the active ones and is sent only when one starts, stops or leaves the client's own countdown. The client (RspsBuffTimers) knows the
 * icon, the text and the setting of each [Buff.key].
 *
 * RuneLite timers without a state here, so without a setting either: Abyssal Sire, Fortis Colosseum, Moons of Peril, Scurrius,
 * tormented demon buffs and moonlight potion (content this server does not have), Farmer's affinity (Puro-Puro), the
 * Arceuus spells, Heal Group (no cooldown here) and the divine potions (removed by the owner, RemovedPotions).
 */
object BuffTimers {
    /** Magic Imbue (lunar_spells.plugin.kts arms it and ends the imbue). */
    val MAGIC_IMBUE = TimerKey()

    /** The combat spell that froze the player (RuneLite shows that spell's icon); gone with the freeze. */
    val FREEZE_SPELL = AttributeKey<Int>()

    /** The running stun came from a failed pickpocket (RuneLite shows only those). */
    val PICKPOCKET_STUN = AttributeKey<Boolean>()

    enum class Mode { COUNTDOWN, ELAPSED, COUNTER }

    /** In RuneLite's GameTimer order; [value] 0 = not active. */
    enum class Buff(val key: String, val mode: Mode = Mode.COUNTDOWN, val value: (Player) -> Int) {
        STAMINA("sta", value = { left(it, StaminaPotions.STAMINA_TIMER) }),
        ANTIFIRE("af", value = { left(it, ANTIFIRE_TIMER) }),
        SUPER_ANTIFIRE("saf", value = { left(it, SUPER_ANTIFIRE_TIMER) }),
        // RuneLite starts the first at every part that is added and at a repair, the second when the cannon breaks.
        CANNON("can", value = { DwarfMultiCannon.ticksToBreak(it) }),
        CANNON_REPAIR("canr", value = { DwarfMultiCannon.ticksToDecay(it) }),
        MAGIC_IMBUE("imb", value = { left(it, BuffTimers.MAGIC_IMBUE) }),
        IMBUED_HEART("heart", value = { left(it, DmmItems.HEART_COOLDOWN) }),
        OVERLOAD("ovl", value = { CoxPotions.overloadTicks(it) }),
        PRAYER_ENHANCE("enh", value = { CoxPotions.prayerEnhanceTicks(it) }),
        GOD_WARS_ALTAR("gwd", value = { left(it, GodWars.ALTAR_RECHARGE_TIMER) }),
        CHARGE("chg", value = { left(it, GOD_SPELL_CHARGE_TIMER) }),
        // RuneLite drops the box when the staff comes off; the effect itself waits for the next hit (StaffOfTheDead).
        STAFF_OF_THE_DEAD("sotd", value = { if (StaffOfTheDead.isWieldingPowerOfDeathStaff(it)) left(it, STAFF_OF_LIGHT_TIMER) else 0 }),
        DRAGONFIRE_SHIELD("dfs", value = { left(it, DragonfireBlast.COOLDOWN) }),
        PICKPOCKET("pick", value = { if (it.attr[PICKPOCKET_STUN] == true) left(it, STUN_TIMER) else 0 }),
        SMELLING_SALTS("salt", value = { ToaConsumables.saltsTicks(it) }),
        MENAPHITE_REMEDY("men", value = { cycles(it, BrewPotions.MENAPHITE_TIMER, (it.attr[BrewPotions.MENAPHITE_LEFT] ?: 0) - 1, BrewPotions.MENAPHITE_INTERVAL) }),
        LIQUID_ADRENALINE("adr", value = { left(it, ToaConsumables.ADRENALINE_TIMER) }),
        SILK_DRESSING("silk", value = { ToaConsumables.silkTicks(it) }),
        CRYSTAL_SCARAB("scar", value = { ToaConsumables.scarabTicks(it) }),
        SPELLBOOK_SWAP("swap", value = { left(it, SpellbookSwap.TIMER) }),
        // Goading counts its cycles down to zero and ends on the next one (BrewPotions.goadingTick).
        GOADING("goad", value = { cycles(it, BrewPotions.GOADING_TIMER, it.attr[BrewPotions.GOADING_LEFT] ?: 0, BrewPotions.GOADING_INTERVAL) }),
        PRAYER_REGENERATION("preg", value = { cycles(it, BrewPotions.PRAYER_REGEN_TIMER, (it.attr[BrewPotions.PRAYER_REGEN_LEFT] ?: 0) - 1, BrewPotions.PRAYER_REGEN_INTERVAL) }),
        SURGE("surge", value = { left(it, BrewPotions.SURGE_COOLDOWN) }),
        FIGHT_CAVES("tzh", Mode.ELAPSED, { FightCaves.elapsedTicks(it) }),
        BURN_DAMAGE("burn", Mode.COUNTER, { Burns.totalDamage(it) }),
    }

    private val BUFFS = Buff.values()

    fun left(player: Player, key: TimerKey): Int = if (player.timers.has(key)) player.timers[key] else 0

    /** A repeating timer: the running [key] plus the [more] full intervals after it. */
    fun cycles(player: Player, key: TimerKey, more: Int, interval: Int): Int =
        if (player.timers.has(key)) player.timers[key] + more.coerceAtLeast(0) * interval else 0

    private class State {
        var cycle = 0
        var sent = IntArray(BUFFS.size)
    }

    private val STATE = AttributeKey<State>()

    /** A fresh session: the client starts without buffs. */
    fun reset(player: Player) {
        player.attr[STATE] = State()
    }

    fun sync(player: Player) {
        val state = player.attr[STATE] ?: return
        if (player.attr[PICKPOCKET_STUN] == true && !player.timers.has(STUN_TIMER)) player.attr.remove(PICKPOCKET_STUN)
        val now = player.world.currentCycle
        val elapsed = now - state.cycle
        val values = IntArray(BUFFS.size) { BUFFS[it].value(player) }
        if (values.indices.none { changed(BUFFS[it].mode, state.sent[it], values[it], elapsed) }) return
        ClientHud.send(player, payload(values))
        state.sent = values
        state.cycle = now
    }

    private fun changed(mode: Mode, sent: Int, actual: Int, elapsed: Int): Boolean =
        when (mode) {
            Mode.COUNTER -> sent != actual
            Mode.ELAPSED -> if (sent == 0 || actual == 0) sent != actual else sent + elapsed != actual
            Mode.COUNTDOWN -> maxOf(0, sent - elapsed) != actual
        }

    fun payload(values: IntArray): String =
        values.indices.filter { values[it] > 0 }.joinToString(";", prefix = "buf|") { "${BUFFS[it].key}:${values[it]}" }

    /**
     * The last `tmr` field: which spell the freeze came from, as the client numbers them (0 = any other freeze, RuneLite's default Ice
     * Barrage box).
     */
    fun freezeSpell(player: Player): Int {
        if (!player.timers.has(FROZEN_TIMER)) {
            player.attr.remove(FREEZE_SPELL)
            return 0
        }
        return player.attr[FREEZE_SPELL] ?: 0
    }
}
