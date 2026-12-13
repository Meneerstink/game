package gg.rsmod.plugins.content.mechanics.prayer

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PROTECT_ITEM_ATTR
import gg.rsmod.game.model.bits.INFINITE_VARS_STORAGE
import gg.rsmod.game.model.bits.InfiniteVarsType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*

object Prayers {
    private val PRAYER_DRAIN_COUNTER = AttributeKey<Int>()

    /**
     * PvP run 2026-10-03 (conform combat "prayer flicking"). OSRS Wiki "Prayer flicking": "The game does not drain prayer for prayers on
     * the tick they are activated" - what makes 1-tick flicking free. Prayer, curse or Turmoil -> the cycle it was last switched on.
     */
    private val ACTIVATED_CYCLE = AttributeKey<MutableMap<Any, Int>>()

    /** Records that [key] (a [Prayer], an [AncientCurse] or [AncientCurses.TURMOIL_KEY]) was switched on this cycle. */
    fun markActivated(
        p: Player,
        key: Any,
    ) {
        val map = p.attr[ACTIVATED_CYCLE] ?: mutableMapOf<Any, Int>().also { p.attr[ACTIVATED_CYCLE] = it }
        map[key] = p.world.currentCycle
    }

    /** True on the cycle [key] was switched on: it does not drain on that tick. */
    fun activatedThisTick(
        p: Player,
        key: Any,
    ): Boolean = p.attr[ACTIVATED_CYCLE]?.get(key) == p.world.currentCycle

    val PRAYER_DRAIN = TimerKey(removeOnZero = false)
    private val DISABLE_OVERHEADS = TimerKey()

    private const val DEACTIVATE_PRAYER_SOUND = Sfx.CANCEL_PRAYER

    /** Owner mix decision (2026-09-18): every prayerbook sound plays 10% quieter (255 * 0.9). */
    const val PRAYER_SOUND_VOLUME = 230

    /**
     * N488 (owner 2026-10-31: "0 praypoints ... geen sound van lege prayer"): OSRS `[clientscript,prayer_op]` (osrs-dumps script 462)
     * refuses a prayer click with `sound_synth(synth_2673)` - after "You need to recharge your Prayer at an altar." when the Prayer
     * points are 0, on its own when a requirement is missing. All three books use these, so none of them is silent.
     */
    const val REFUSE_SOUND = Sfx.PRAYER_OFF
    const val NO_POINTS_MESSAGE = "You need to recharge your Prayer at an altar."

    fun refuseSound(p: Player) {
        p.playSound(REFUSE_SOUND, volume = PRAYER_SOUND_VOLUME)
    }

    fun refuseNoPoints(p: Player) {
        refuseSound(p)
        p.message(NO_POINTS_MESSAGE)
    }

    /**
     * Whether this player currently has the prayer book in quick-prayer *selection* mode. This used
     * to be a single `var` on this object, i.e. one flag shared by every player on the server.
     */
    private val QUICK_PRAYER_SELECT_MODE = AttributeKey<Boolean>()

    private const val PRAYER_POINTS_VARP = 2382
    const val ACTIVE_PRAYERS_VARP = 1395

    /**
     * Varc 181 is the client's quick-prayer *selection-mode* flag, not a set of prayers. Interface
     * 271's component 4 carries `onVarcTransmit` script 1236 with varc trigger 181; 1236 calls
     * client script 1717, which branches on `varc 181 == 1` to decide whether to show component 42
     * (the "Select Quick Prayers" checkbox grid, built by client script 1388) and hide component 0,
     * or the other way around. Client scripts 1237, 1293 and 1704 branch on the same varc.
     *
     * The selected prayers themselves live in one varbit per prayer - see [Prayer.qpVarbit].
     */
    const val QUICK_PRAYER_SELECT_MODE_VARC = 181
    const val QUICK_PRAYERS_ACTIVE_VARC = 182

    /** Slot grid holding the "Activate" prayer buttons; built by client script 1237. */
    private const val ACTIVATE_PRAYERS_COMPONENT = 8

    /** Slot grid holding the "Select"/"Deselect" quick-prayer buttons; built by client script 1388. */
    private const val SELECT_QUICK_PRAYERS_COMPONENT = 42

    private const val PRAYER_BOOK_INTERFACE = 271

    /** `1 shl 1` - enable op 1 only, which is the single op both grids' children are given. */
    private const val OP1_ONLY = 2

    /*
     * `getInteractingOption()` is the index of the received opcode in the IfButtonMessage opcode
     * list of data/packets.yml (`10,64,61,4,52,81,18,25,91,20`), plus one - it is NOT the client's
     * op index. Component 749:1 bakes op1 = "Turn Quick Prayers On" (IF_BUTTON1, opcode 61 -> 3)
     * and op2 = "Select Quick Prayers" (IF_BUTTON2, opcode 64 -> 2).
     */
    const val QUICK_PRAYERS_SELECT_OPTION = 2
    const val QUICK_PRAYERS_TOGGLE_OPTION = 3

    // Unused
    private const val KING_RANSOMS_QUEST_VARBIT = 3909 // Used for chivalry/piety prayer.
    const val RIGOUR_UNLOCK_VARBIT = 5451
    const val AUGURY_UNLOCK_VARBIT = 5452

    enum class StatMod {
        ATTACK,
        STRENGTH,
        DEFENSE,
        RANGE,
        MAGE,
    }

    fun init(player: Player) {
        // Active prayers are stored in the player's persistent varps. Do not clear them during
        // login: doing so turns a valid saved prayer state into an off state before the first
        // client sync. Rebuild the non-varp runtime mirrors after the serializer has restored the
        // varps, otherwise Protect Item and Ancient Curses would look off to server-side consumers
        // even though their client activation bits were saved.
        resetStatMods(player)
        setQuickPrayerSelectMode(player, false)
        // N503 D1: Protect Item no longer works - an older save's active or quick-selected Protect Item is switched off.
        ProtectItemDisabled.clearAtLogin(player)
        player.attr[PROTECT_ITEM_ATTR] = isActive(player, Prayer.PROTECT_ITEM)
        AncientCurses.restoreActiveState(player)
        player.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
        player.syncVarp(ACTIVE_PRAYERS_VARP)
        player.syncVarp(AncientCurse.ACTIVE_VARP)
        // restoreActiveState() publishes the curse overhead when the ancient book is active; the
        // normal-book setter only knows the normal prayer icon table and would otherwise wipe it.
        // N463: the Ruinous book publishes its own overhead (and clears stale Ruinous bits on the other books).
        player.syncVarp(gg.rsmod.game.tools.importer.RuinousPowersCacheTool.ACTIVE_VARP)
        RuinousPowers.restore(player)
        if (AncientCurses.getBook(player) == AncientCurses.PrayerBook.NORMAL) {
            setOverhead(player)
        }
    }

    private fun isSelectingQuickPrayers(player: Player): Boolean = player.attr.getOrDefault(QUICK_PRAYER_SELECT_MODE, false)

    /**
     * Enters or leaves quick-prayer selection mode. Both halves matter: the varc tells the client
     * which of the two grids to build and show, and the events tell it which of the two grids may
     * actually transmit a click. Neither grid has any baked events of its own - both component 8
     * and component 42 decode as `events=0x000000` - so without the [Player.setEvents] call the
     * client draws the menu entry and then silently drops the click.
     */
    private fun setQuickPrayerSelectMode(
        player: Player,
        selecting: Boolean,
    ) {
        player.attr[QUICK_PRAYER_SELECT_MODE] = selecting
        player.setVarc(QUICK_PRAYER_SELECT_MODE_VARC, if (selecting) 1 else 0)
        unlockPrayerBookButtons(player)
    }

    fun unlockPrayerBookButtons(player: Player) {
        val selecting = isSelectingQuickPrayers(player)
        setPrayerGridEvents(player, ACTIVATE_PRAYERS_COMPONENT, enabled = !selecting)
        setPrayerGridEvents(player, SELECT_QUICK_PRAYERS_COMPONENT, enabled = selecting)
    }

    private fun setPrayerGridEvents(
        player: Player,
        component: Int,
        enabled: Boolean,
    ) {
        player.setEvents(
            interfaceId = PRAYER_BOOK_INTERFACE,
            component = component,
            from = 0,
            to =
                when (AncientCurses.getBook(player)) {
                    AncientCurses.PrayerBook.ANCIENT -> AncientCurse.TURMOIL_SLOT
                    AncientCurses.PrayerBook.RUINOUS -> RuinousPrayer.values.size - 1
                    else -> Prayer.values.size - 1
                },
            setting = if (enabled) OP1_ONLY else 0,
        )
    }

    fun isQuickPrayerSelected(
        player: Player,
        prayer: Prayer,
    ): Boolean = player.getVarbit(prayer.qpVarbit) != 0

    private fun selectedQuickPrayers(player: Player): List<Prayer> = Prayer.values.filter { it != Prayer.PROTECT_ITEM && isQuickPrayerSelected(player, it) }

    /**
     * The prayer stat modifiers backing varbits 6857-6861. These are per-player values, so they
     * cannot live in a single array on this object - one player's modifiers would otherwise be
     * transmitted to every other player's prayer interface.
     */
    private val STAT_MODS = AttributeKey<IntArray>()

    private fun statMods(player: Player): IntArray =
        player.attr[STAT_MODS] ?: IntArray(StatMod.values().size).also { player.attr[STAT_MODS] = it }

    fun decreaseStatModifier(
        player: Player,
        mod: StatMod,
        bonus: Int,
        max: Int,
    ): Boolean {
        val statMods = statMods(player)
        if (statMods[mod.ordinal] > max) {
            statMods[mod.ordinal]--
            updateStatMod(player, mod)
            return true
        }
        return false
    }

    fun increaseStatModifier(
        player: Player,
        mod: StatMod,
        bonus: Int,
        max: Int,
    ): Boolean {
        val statMods = statMods(player)
        if (statMods[mod.ordinal] < max) {
            statMods[mod.ordinal]++
            updateStatMod(player, mod)
            return true
        }
        return false
    }

    private fun resetStatMods(player: Player) {
        StatMod.values().forEach { mod ->
            setStatMod(player, mod, 0)
        }
    }

    private fun getStatMod(
        player: Player,
        mod: StatMod,
    ): Int = statMods(player)[mod.ordinal]

    private fun setStatMod(
        player: Player,
        mod: StatMod,
        bonus: Int,
    ) {
        statMods(player)[mod.ordinal] = bonus
        updateStatMod(player, mod)
    }

    private fun updateStatMod(
        player: Player,
        mod: StatMod,
    ) {
        player.setVarbit(6857 + mod.ordinal, 30 + statMods(player)[mod.ordinal])
    }

    private fun updateStatMods(player: Player) {
        for (m in StatMod.values()) {
            updateStatMod(player, m)
        }
    }

    fun disableOverheads(
        p: Player,
        cycles: Int,
    ) {
        p.timers[DISABLE_OVERHEADS] = cycles
    }

    /** True while a Sever-type effect blocks overhead prayers; the curse book reads the same timer for its Deflects. */
    fun overheadsDisabled(p: Player): Boolean = p.timers.has(DISABLE_OVERHEADS)

    fun deactivateAll(p: Player) {
        // N463: every shutdown of the prayer book (death, 0 points, book switch, Redemption, Nex) covers the Ruinous book too.
        RuinousPowers.deactivateAll(p)
        p.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
        Prayer.values.forEach { prayer ->
            if (isActive(p, prayer)) {
                deactivate(p, prayer)
            }
        }
        p.setVarp(ACTIVE_PRAYERS_VARP, 0)
        p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
        resetStatMods(p)
        p.attr.remove(PROTECT_ITEM_ATTR)
        if (p.prayerIcon != -1) {
            p.prayerIcon = -1
            p.addBlock(UpdateBlockType.APPEARANCE)
        }
    }

    suspend fun toggle(
        it: QueueTask,
        prayer: Prayer,
    ) {
        val p = it.player

        if (p.isDead() || !p.lock.canUsePrayer()) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            return
        } else if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                p, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.PRAYER,
            )
        ) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            return
        } else if (!checkRequirements(it, prayer)) {
            return
        } else if (prayer.group == PrayerGroup.OVERHEAD && p.timers.has(DISABLE_OVERHEADS)) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            p.message("You cannot use overhead prayers right now.")
            return
        } else if (p.getVarp(PRAYER_POINTS_VARP) == 0) {
            refuseNoPoints(p)
            return
        }
        it.terminateAction = { p.syncVarp(ACTIVE_PRAYERS_VARP) }
        while (p.lock.delaysPrayer()) {
            it.wait(1)
        }
        flip(p, prayer)
    }

    private fun flip(
        p: Player,
        prayer: Prayer,
    ) {
        p.syncVarp(ACTIVE_PRAYERS_VARP)
        val active = p.getVarbit(prayer.varbit) != 0
        if (active) {
            deactivate(p, prayer)
        } else {
            activate(p, prayer)
        }
        p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
    }

    /**
     * A prayer-book click handled at once, on the click's own tick (PvP run 2026-10-03). It used to run in a STRONG queue: a second
     * click in the same tick terminated the first before it ran, so 1-tick flicking (off + on in one tick) turned the prayer off, and
     * every prayer click cancelled the player's other queued actions - OSRS prayer clicks interrupt nothing and every click of a tick
     * applies (OSRS Wiki "Prayer flicking"). Returns false when the click needs the queued [toggle] (a requirement dialogue, or a
     * lock that delays prayers).
     */
    fun toggleNow(
        p: Player,
        prayer: Prayer,
    ): Boolean {
        // N98: a missing prayer scroll / Defence level goes through the queued path, which shows the refusal box.
        if (p.lock.delaysPrayer() || (prayer == Prayer.PROTECT_ITEM && !ProtectItemDisabled.allowed(p)) || p.skills.getMaxLevel(Skills.PRAYER) < PrayerScrolls.levelOf(p, prayer) || knightWavesRefusal(p, prayer) != null ||
            PrayerScrolls.refusal(p, prayer) != null
        ) {
            return false
        }
        if (p.isDead() || !p.lock.canUsePrayer()) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            return true
        }
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                p, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.PRAYER,
            )
        ) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            return true
        }
        if (prayer.group == PrayerGroup.OVERHEAD && p.timers.has(DISABLE_OVERHEADS)) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            p.message("You cannot use overhead prayers right now.")
            return true
        }
        if (p.getVarp(PRAYER_POINTS_VARP) == 0) {
            refuseNoPoints(p)
            return true
        }
        flip(p, prayer)
        return true
    }

    private val ATTACK_TIERS = setOf(Prayer.CLARITY_OF_THOUGHT, Prayer.IMPROVED_REFLEXES, Prayer.INCREDIBLE_REFLEXES)
    private val STRENGTH_TIERS = setOf(Prayer.BURST_OF_STRENGTH, Prayer.SUPERHUMAN_STRENGTH, Prayer.ULTIMATE_STRENGTH)
    private val DEFENCE_TIERS = setOf(Prayer.THICK_SKIN, Prayer.ROCK_SKIN, Prayer.STEEL_SKIN)
    private val RANGED_TIERS = setOf(Prayer.SHARP_EYE, Prayer.HAWK_EYE, Prayer.EAGLE_EYE)
    private val MAGIC_TIERS = setOf(Prayer.MYSTIC_WILL, Prayer.MYSTIC_LORE, Prayer.MYSTIC_MIGHT)
    private val ALL_ROUND = setOf(Prayer.CHIVALRY, Prayer.PIETY, Prayer.RIGOUR, Prayer.AUGURY)
    private val PROTECTS = setOf(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MISSILES, Prayer.PROTECT_FROM_MELEE)
    private val SMITE_GROUP = setOf(Prayer.RETRIBUTION, Prayer.REDEMPTION, Prayer.SMITE)

    /**
     * What switching [prayer] on switches off: Darkan `PrayerManager.activatePrayer` (owner 2026-10-04: "darkan is the way"),
     * which Novite's `switchPrayer` close lists match apart from Rigour/Augury and the restore prayers. The former group /
     * overlap rule (rsmod) let Thick Skin and Rigour/Augury stand together, made Rapid Restore close Rapid Renewal, and turned
     * Protect from Summoning off with every other Protect prayer, while the 667 cache has the combined head icons for exactly
     * that pair (conform curses 2026-10-09: 234 ordered pairs differed).
     */
    private val CLOSES: Map<Prayer, Set<Prayer>> by lazy {
        val map = HashMap<Prayer, Set<Prayer>>()
        ATTACK_TIERS.forEach { map[it] = ATTACK_TIERS + RANGED_TIERS + MAGIC_TIERS + ALL_ROUND }
        STRENGTH_TIERS.forEach { map[it] = STRENGTH_TIERS + RANGED_TIERS + MAGIC_TIERS + ALL_ROUND }
        DEFENCE_TIERS.forEach { map[it] = DEFENCE_TIERS + ALL_ROUND }
        (RANGED_TIERS + MAGIC_TIERS).forEach { map[it] = ATTACK_TIERS + STRENGTH_TIERS + RANGED_TIERS + MAGIC_TIERS + ALL_ROUND }
        ALL_ROUND.forEach { map[it] = ATTACK_TIERS + STRENGTH_TIERS + RANGED_TIERS + MAGIC_TIERS + DEFENCE_TIERS + ALL_ROUND }
        setOf(Prayer.RAPID_RENEWAL, Prayer.RAPID_HEAL).forEach { map[it] = setOf(Prayer.RAPID_RENEWAL, Prayer.RAPID_HEAL) }
        PROTECTS.forEach { map[it] = PROTECTS + SMITE_GROUP }
        map[Prayer.PROTECT_FROM_SUMMONING] = setOf(Prayer.PROTECT_FROM_SUMMONING) + SMITE_GROUP
        SMITE_GROUP.forEach { map[it] = PROTECTS + Prayer.PROTECT_FROM_SUMMONING + SMITE_GROUP }
        map
    }

    /** The other prayers [prayer] switches off when it goes on ([CLOSES]; Rapid Restore and Protect Item close nothing). */
    fun closes(prayer: Prayer): List<Prayer> = (CLOSES[prayer] ?: emptySet()).filter { it != prayer }

    fun activate(
        p: Player,
        prayer: Prayer,
    ) {
        // N503 D1: no route switches Protect Item on (quick sets, curses, scripts); the clicks are refused in checkRequirements.
        // DOOD-HOUDEN-WENS/06: except with the Guardian Angel attuned.
        if (prayer == Prayer.PROTECT_ITEM && !ProtectItemDisabled.allowed(p)) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            return
        }
        if (!isActive(p, prayer)) {
            closes(prayer).forEach { other ->
                if (isActive(p, other)) {
                    deactivate(p, other)
                }
            }

            p.setVarbit(
                prayer.varbit,
                1,
            )
            markActivated(p, prayer)
            if (prayer.sound != -1 && AncientCurses.getBook(p) != AncientCurses.PrayerBook.ANCIENT) {
                p.playSound(prayer.sound, volume = PRAYER_SOUND_VOLUME)
            }

            setOverhead(p)
            if (prayer == Prayer.PROTECT_ITEM) {
                p.attr[PROTECT_ITEM_ATTR] = true
                if (AncientCurses.getBook(p) == AncientCurses.PrayerBook.ANCIENT) p.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 1)
            }
            // Debug toolkit: prayer switches with their sound; a normal-book prayer without a sound id is a PROBLEM.
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) { "prayer on ${p.username} ${prayer.name} sound=${prayer.sound} points=${p.getVarp(PRAYER_POINTS_VARP)}" }
            if (prayer.sound == -1 && AncientCurses.getBook(p) != AncientCurses.PrayerBook.ANCIENT) {
                gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.COMBAT) { "prayer ${prayer.name} has no activation sound" }
            }
        }
    }

    fun deactivate(
        p: Player,
        prayer: Prayer,
    ) {
        if (isActive(p, prayer)) {
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) { "prayer off ${p.username} ${prayer.name}" }
            p.setVarbit(prayer.varbit, 0)
            p.playSound(DEACTIVATE_PRAYER_SOUND, volume = PRAYER_SOUND_VOLUME)
            setOverhead(p)

            if (prayer == Prayer.PROTECT_ITEM) {
                p.attr[PROTECT_ITEM_ATTR] = false
                p.setVarbit(AncientCurse.PROTECT_ITEM_VARBIT, 0)
            }
        }
    }

    private fun getDrainResistance(p: Player): Int {
        return 60 + (p.getPrayerBonus() * 2)
    }

    fun drainPrayer(p: Player) {
        if (gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.ownerOf(p) != null) return
        // The curse book keeps its active state in its own varps, so `ACTIVE_PRAYERS_VARP == 0` is
        // not "nothing is on" for a player on the ancient book - gate on the real total instead.
        val drainRate = calculateDrainRate(p)
        if (p.isDead() || drainRate == 0 || p.hasStorageBit(INFINITE_VARS_STORAGE, InfiniteVarsType.PRAY)) {
            p.attr.remove(PRAYER_DRAIN_COUNTER)
            return
        }
        // Prayer points are now stored/displayed 1:1. The source drain counter still advances in
        // tenths-of-a-point units, so one whole point must consume ten resistance thresholds.
        // This preserves the sourced drain cadence while removing the old 990-point storage unit.
        val drainResistance = getDrainResistance(p) * 10
        var prayerDrainCounter = p.attr.getOrDefault(PRAYER_DRAIN_COUNTER, 0) + drainRate
        while (prayerDrainCounter >= drainResistance) {
            p.decreasePrayerPoints(1)
            prayerDrainCounter -= drainResistance
        }
        p.attr.put(PRAYER_DRAIN_COUNTER, prayerDrainCounter)

        if (p.getVarp(PRAYER_POINTS_VARP) == 0) {
            deactivateAll(p)
            AncientCurses.deactivateAllCurses(p)
            // N488: the "empty prayer" sound when the points run out (LostCity prayer.rs2 `sound_synth(prayer_drain)` with this
            // message; RuneLite SoundEffectID PRAYER_DEPLETE_TWINKLE 2672 = Sfx.PRAYER_DRAIN). Every book drains through here.
            p.playSound(Sfx.PRAYER_DRAIN, volume = PRAYER_SOUND_VOLUME)
            p.message("You have run out of prayer points, you can recharge at an altar.")
        }
    }

    fun selectQuickPrayer(
        it: Plugin,
        prayer: Prayer,
    ) {
        val player = it.player

        if (player.isDead() || !player.lock.canUsePrayer()) {
            player.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
            return
        }

        val enabled = isQuickPrayerSelected(player, prayer)

        it.player.queue {
            if (enabled) {
                player.setVarbit(prayer.qpVarbit, 0)
                return@queue
            }
            if (!checkRequirements(this, prayer)) {
                /*
                 * Client script 1388 optimistically ticks the box on click; re-transmitting the
                 * varbit restores the real state through its onVarTransmit hook (script 2291).
                 */
                player.setVarbit(prayer.qpVarbit, 0)
                return@queue
            }
            /*
             * Same mutual-exclusion rule the live activation path uses: a quick-prayer set may not
             * contain two prayers that could never be active at the same time.
             */
            closes(prayer).forEach { other ->
                    if (isQuickPrayerSelected(player, other)) {
                        player.setVarbit(other.qpVarbit, 0)
                    }
                }
            player.setVarbit(prayer.qpVarbit, 1)
        }
    }

    fun toggleQuickPrayers(
        p: Player,
        option: Int,
    ) {
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                p, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.PRAYER,
            )
        ) {
            return
        }
        if (p.isDead() || !p.lock.canUsePrayer()) {
            p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
            return
        }

        if (option == QUICK_PRAYERS_TOGGLE_OPTION) {
            if (AncientCurses.getBook(p) == AncientCurses.PrayerBook.ANCIENT) {
                AncientCurses.toggleQuickCurses(p)
                return
            }
            if (AncientCurses.getBook(p) == AncientCurses.PrayerBook.RUINOUS) {
                RuinousPowers.toggleQuick(p)
                return
            }
            val quickPrayers = selectedQuickPrayers(p)
            val active = Prayer.values.filter { isActive(p, it) }
            when {
                quickPrayers.isEmpty() -> {
                    p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
                    p.message("You haven't selected any quick-prayers.")
                }
                p.skills.getCurrentLevel(Skills.PRAYER) <= 0 -> {
                    p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
                    p.message("You have run out of prayer points, you can recharge at an altar.")
                }
                active.toSet() == quickPrayers.toSet() -> {
                    /*
                     * All active prayers are quick-prayers - so we turn them off.
                     */
                    p.setVarp(ACTIVE_PRAYERS_VARP, 0)
                    p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 0)
                    setOverhead(p)
                }
                else -> {
                    /*
                     * Every active-prayer varbit lives in varp 1395, so clearing the varp clears
                     * them all in one transmission before the quick set is applied on top.
                     */
                    p.setVarp(ACTIVE_PRAYERS_VARP, 0)
                    quickPrayers.forEach { p.setVarbit(it.varbit, 1) }
                    p.setVarc(QUICK_PRAYERS_ACTIVE_VARC, 1)
                    setOverhead(p)
                }
            }
        } else if (option == QUICK_PRAYERS_SELECT_OPTION) {
            setQuickPrayerSelectMode(p, !isSelectingQuickPrayers(p))
            p.focusTab(Tabs.PRAYER)
        }
    }

    /** Leaves selection mode, e.g. from 271:43 "Confirm Selection". */
    fun confirmQuickPrayerSelection(player: Player) {
        setQuickPrayerSelectMode(player, false)
    }

    fun isActive(
        p: Player,
        prayer: Prayer,
    ): Boolean = p.getVarbit(prayer.varbit) != 0

    /**
     * RuneScape Wiki "Piety" (2026-09-26): Prayer 70, Defence 70, King's Ransom and the Knight Waves Training Ground;
     * Chivalry: Prayer 60, Defence 65 and the same two. The Knight Waves are won when varbit 3909 reaches 8 (the value the
     * old commented-out check here used; Void quest.varbits "knights_waves"), which the short King's Ransom sets
     * (quests/foundation). Null when the prayer may be used.
     */
    fun knightWavesRefusal(p: Player, prayer: Prayer): String? {
        if (prayer != Prayer.CHIVALRY && prayer != Prayer.PIETY) return null
        if (p.getVarbit(KING_RANSOMS_QUEST_VARBIT) < 8) {
            return "You need to complete King's Ransom and the Knight Waves Training Ground to use ${prayer.named}."
        }
        val defence = if (prayer == Prayer.PIETY) 70 else 65
        if (p.skills.getMaxLevel(Skills.DEFENCE) < defence) return "You need a Defence level of $defence to use ${prayer.named}."
        return null
    }

    fun rechargePrayerPoints(player: Player) {
        player.skills.alterCurrentLevel(Skills.PRAYER, player.skills.getMaxLevel(Skills.PRAYER))
        player.setCurrentPrayerPoints(player.skills.getMaxLevel(Skills.PRAYER))
    }

    /** Cache enums of the prayer book's slot structs: 2279 normal prayers, 863 Ancient Curses (Void all.enums.toml). */
    private const val PRAYER_STRUCTS_ENUM = 2279
    private const val CURSE_STRUCTS_ENUM = 863

    /** Struct param 738, the prayer's own refusal text (Void Params.PRAYER_REQUIREMENT_TEXT). */
    private const val REQUIREMENT_TEXT_PARAM = 738

    /**
     * The 667 cache's own refusal line for a prayer-book slot ([curse]: the curse book), e.g. "You need a Prayer level of at
     * least 74 to use Leech Attack.", and Chivalry's "You need a Prayer level of 60, a Defence level of 65 and have completed
     * the King's Ransom quest's Knight Wave reward to use Chivalry." Void sends this struct text; Novite and Darkan send a chat
     * line of their own ("... at least N to use this prayer."), so the line is a chat message here too, never the dialogue box
     * this server showed for normal prayers (conform curses 2026-10-09: no refusal message for normal prayers). Null when the
     * cache has none.
     */
    fun requirementText(
        p: Player,
        curse: Boolean,
        slot: Int,
    ): String? {
        val defs = p.world.definitions
        return runCatching {
            val struct = defs.getNullable(gg.rsmod.game.fs.def.EnumDef::class.java, if (curse) CURSE_STRUCTS_ENUM else PRAYER_STRUCTS_ENUM)?.getInt(slot) ?: 0
            if (struct <= 0) null else defs.getNullable(gg.rsmod.game.fs.def.StructDef::class.java, struct)?.getString(REQUIREMENT_TEXT_PARAM)?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private suspend fun checkRequirements(
        it: QueueTask,
        prayer: Prayer,
    ): Boolean {
        val p = it.player

        // N503 D1: Protect Item does not work in Deadman Mode (OSRS High Risk), at any Prayer level - unless the Guardian Angel is
        // attuned (DOOD-HOUDEN-WENS/06, owner 06-12).
        if (prayer == Prayer.PROTECT_ITEM && !ProtectItemDisabled.allowed(p)) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            ProtectItemDisabled.refuse(p)
            return false
        }

        if (p.skills.getMaxLevel(Skills.PRAYER) < PrayerScrolls.levelOf(p, prayer)) {
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            refuseSound(p)
            // SPELER-20261210-9/04: the cache line of the slot names Eagle Eye / Mystic Might, not the prayer that replaced it.
            val cacheText = if (PrayerScrolls.upgraded(p, prayer)) null else requirementText(p, curse = false, slot = prayer.slot)
            p.message(cacheText ?: "You need a Prayer level of at least ${PrayerScrolls.levelOf(p, prayer)} to use ${PrayerScrolls.nameOf(p, prayer)}.")
            return false
        }

        knightWavesRefusal(p, prayer)?.let { refusal ->
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            refuseSound(p)
            it.messageBox(refusal)
            return false
        }

        // N98 (owner VRAGEN 29 = C): Rigour and Augury need 70 Defence and their prayer scroll, read once (PrayerScrolls).
        PrayerScrolls.refusal(p, prayer)?.let { refusal ->
            p.syncVarp(ACTIVE_PRAYERS_VARP)
            refuseSound(p)
            it.messageBox(refusal)
            return false
        }
        // Chivalry/Piety are enforced by knightWavesRefusal above (owner 2026-09-26, King's Ransom is playable now).
        /**
         if (prayer == Prayer.CHIVALRY && p.getVarbit(KING_RANSOMS_QUEST_VARBIT) < 8) {
         p.syncVarp(ACTIVE_PRAYERS_VARP)
         it.messageBox("You have not unlocked this prayer.")
         return false
         }

         if (prayer == Prayer.PIETY && p.getVarbit(KING_RANSOMS_QUEST_VARBIT) < 8) {
         p.syncVarp(ACTIVE_PRAYERS_VARP)
         it.messageBox("You have not unlocked this prayer.")
         return false
         }

         if (prayer == Prayer.RIGOUR && p.getVarbit(RIGOUR_UNLOCK_VARBIT) == 0) {
         p.syncVarp(ACTIVE_PRAYERS_VARP)
         it.messageBox("You have not unlocked this prayer.")
         return false
         }

         if (prayer == Prayer.AUGURY && p.getVarbit(AUGURY_UNLOCK_VARBIT) == 0) {
         p.syncVarp(ACTIVE_PRAYERS_VARP)
         it.messageBox("You have not unlocked this prayer.")
         return false
         }
         **/

        return true
    }

    /**
     * 2026-09-06: Protect from Summoning is not exclusive with the three combat protections, so
     * the old top-of-the-chain `PROTECT_FROM_SUMMONING` branch silently hid whichever combat
     * protection was also on. The decoded `headicons_prayer` sheet has a dedicated combined frame
     * for each of those pairings (8/9/10 - see [PrayerIcon]), which is what real RS renders.
     */
    private fun setOverhead(p: Player) {
        val combat =
            when {
                isActive(p, Prayer.PROTECT_FROM_MELEE) -> PrayerIcon.PROTECT_FROM_MELEE
                isActive(p, Prayer.PROTECT_FROM_MISSILES) -> PrayerIcon.PROTECT_FROM_MISSILES
                isActive(p, Prayer.PROTECT_FROM_MAGIC) -> PrayerIcon.PROTECT_FROM_MAGIC
                isActive(p, Prayer.RETRIBUTION) -> PrayerIcon.RETRIBUTION
                isActive(p, Prayer.SMITE) -> PrayerIcon.SMITE
                isActive(p, Prayer.REDEMPTION) -> PrayerIcon.REDEMPTION
                else -> PrayerIcon.NONE
            }
        val icon = PrayerIcon.combined(isActive(p, Prayer.PROTECT_FROM_SUMMONING), combat) ?: PrayerIcon.NONE

        if (p.prayerIcon != icon.id) {
            p.prayerIcon = icon.id
            p.addBlock(UpdateBlockType.APPEARANCE)
        }
    }

    /**
     * 2026-09-06: Ancient Curses now drain through this same counter instead of each running its
     * own `world.queue { while(...) wait(n); decreasePrayerPoints(...) }` loop.
     *
     * The old bespoke loops were the cause of the "Prayer/Curse drain remains FAR too fast" retest
     * report. `AncientCurse.secondsPerPoint` held values like 0.24 for the Saps, which the loop
     * read as "one whole Prayer point every 0.24 seconds" - about 4 points a second, draining a
     * level-99 account in roughly 25 seconds - and Turmoil's own loop spent 15 points every 3
     * seconds. Those numbers are the source's rate divided by ten; the corroboration is that the
     * same source's Deflect value converts to exactly 3.0 seconds per point, which is precisely
     * what a Protect prayer (`drainEffect = 120`) costs in this table.
     *
     * Routing everything through one counter also means curses finally respect prayer bonus, and
     * that stacking a curse with Protect Item costs what stacking two prayers costs.
     */
    private fun calculateDrainRate(p: Player): Int {
        // A prayer switched on this tick does not drain this tick (OSRS Wiki "Prayer flicking").
        var rate = Prayer.values.filter { isActive(p, it) && !activatedThisTick(p, it) }.sumOf { it.drainEffect }
        rate += AncientCurses.activeCurseDrainEffect(p)
        rate += RuinousPowers.drainEffect(p)
        return rate
    }
}
