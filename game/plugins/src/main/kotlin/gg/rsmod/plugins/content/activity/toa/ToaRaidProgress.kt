package gg.rsmod.plugins.content.activity.toa

/** OSRS Wiki ToA, Strategies, 01-route.tsv and 21-supplies-dood.tsv. Tick values are game cycles, never wall time. */
class ToaRaidProgress(
    val settings: ToaRaidSettings,
    private val event: (ToaRoomEvent, ToaRoomRun) -> Unit = { _, _ -> },
) {
    private val cleared = linkedSetOf<ToaPath>()
    val completedPaths: Set<ToaPath> get() = cleared.toSet()
    private val challenges = mutableSetOf<ToaPath>()
    var activePath: ToaPath? = null
        private set
    var current: ToaRoomRun? = null
        private set
    var failedAttempts = 0
        private set
    var failed = false
        private set
    var finished = false
        private set
    var startCycle: Int? = null
        private set
    var finishCycle: Int? = null
        private set
    private var generation = 0
    private var pendingWipe: Pair<ToaRoomRun, Int>? = null
    private var closed = false
    val wardensUnlocked: Boolean get() = cleared.size == ToaPath.values().size

    /** TOA-INVOCATIONS 1b, OSRS param 1299 / Wiki: Pathseeker/Pathfinder/Pathmaster level every path up 1/2/3 times on entering the
     *  raid; Walk the Path levels the other paths up once per completed path. Max 6 (Wiki path level 0..6). */
    fun pathLevel(path: ToaPath): Int {
        val initial = settings.invocations.mapNotNull { gg.rsmod.plugins.content.activity.toa.ui.ToaInvocationTable.byName(it)
            ?.takeIf { e -> e.category == 6 }?.let { e -> gg.rsmod.plugins.content.activity.toa.ui.ToaInvocationTable.value(e.name) } }.maxOrNull() ?: 0
        val walked = if ("Walk the Path" in settings.invocations) cleared.count { it != path } else 0
        return (initial + walked).coerceIn(0, 6)
    }
    fun challengeCleared(path: ToaPath): Boolean = path in challenges

    fun elapsedCycles(cycle: Int): Int = startCycle?.let { ((finishCycle ?: cycle) - it).coerceAtLeast(0) } ?: 0

    /** TOA-INVOCATIONS Time Limit (Wiki): timer = first path entered .. final Warden at 0 hp (finishCycle). Too slow = the raid level
     *  drops by twice the invocation's level; combat already ran at the chosen level, only the rewards/count use this one. */
    val timeLimit = gg.rsmod.plugins.content.activity.toa.ui.ToaInvocationTable.timeLimit(settings.invocations)
    fun timeLimitFailed(cycle: Int): Boolean = timeLimit?.let { elapsedCycles(cycle) > it.ticks } ?: false
    fun rewardRaidLevel(cycle: Int): Int =
        if (timeLimitFailed(cycle)) (settings.raidLevel - timeLimit!!.penalty).coerceAtLeast(0) else settings.raidLevel

    fun challenge(path: ToaPath, cycle: Int): ToaRoomRun? {
        if (closed || failed || finished || path in cleared || (activePath != null && activePath != path)) return null
        val key = ToaRoomKey(path, false)
        val previous = current
        if (previous?.key == key && previous.status == ToaRoomStatus.RUNNING) return previous
        if (path in challenges) return null
        activePath = path
        if (startCycle == null) startCycle = cycle
        return start(key)
    }

    fun boss(path: ToaPath): ToaRoomRun? {
        if (closed || failed || finished || activePath != path || path !in challenges || path in cleared) return null
        val key = ToaRoomKey(path, true)
        if (current?.key == key && current?.status == ToaRoomStatus.RUNNING) return current
        return start(key)
    }

    /**
     * SPELER-20261220-8 (Photo Studio, staff only): open [target]'s boss room - or the Wardens when null - by settling every room in
     * the way exactly like `::toatest clear` does (a path already in progress is finished first, then the target's puzzle is cleared).
     * Without this the boss room stayed shut behind its unsolved puzzle and the photographer stood outside it.
     */
    fun photoOpen(target: ToaPath?, cycle: Int) {
        fun finish(p: ToaPath) {
            if (p in cleared) return
            if (p !in challenges) challenge(p, cycle)?.clear(cycle)
            boss(p)?.clear(cycle)
        }
        activePath?.takeIf { it != target }?.let(::finish)
        if (target == null) ToaPath.values().forEach(::finish)
        else if (target !in challenges && target !in cleared) challenge(target, cycle)?.clear(cycle)
    }

    fun wardens(): ToaRoomRun? {
        if (closed || !wardensUnlocked || failed || finished) return null
        val key = ToaRoomKey(null, true)
        if (current?.key == key && current?.status == ToaRoomStatus.RUNNING) return current
        return start(key)
    }

    /** Final Warden 0HP stops time immediately; the room/loot still wait for its complete death animation.
     * Tombs of Amascut?oldid=15391794 changelog 8 September 2022 (01-route.tsv). */
    fun freezeWardensClock(cycle: Int): Boolean {
        val run = current ?: return false
        if (closed || failed || finished || !run.key.wardens || run.status != ToaRoomStatus.RUNNING || finishCycle != null) return false
        if (pendingWipe?.let { it.first === run && it.second < cycle } == true) return false
        finishCycle = cycle
        pendingWipe = null // A simultaneous final kill wins over a queued team wipe.
        return true
    }

    private fun start(key: ToaRoomKey): ToaRoomRun {
        val run = ToaRoomRun(key, ++generation, this)
        current = run
        event(ToaRoomEvent.START, run)
        return run
    }

    fun clear(run: ToaRoomRun, cycle: Int): Boolean {
        if (current !== run || run.status != ToaRoomStatus.RUNNING || failed || finished) return false
        if (pendingWipe?.let { it.first === run && it.second < cycle } == true) return false
        run.status = ToaRoomStatus.CLEARED
        pendingWipe = null
        val path = run.key.path
        when {
            path == null -> { finished = true; if (finishCycle == null) finishCycle = cycle }
            run.key.boss -> { cleared += path; activePath = null }
            else -> challenges += path
        }
        event(ToaRoomEvent.CLEAR, run)
        return true
    }

    /** Settle only after the whole death/clear tick; clear wins in either callback order. */
    fun wipe(run: ToaRoomRun, cycle: Int): Boolean {
        if (current !== run || run.status != ToaRoomStatus.RUNNING || failed || finished || finishCycle != null || pendingWipe != null) return false
        pendingWipe = run to cycle
        return true
    }

    fun cycle(cycle: Int): Boolean {
        val (run, at) = pendingWipe ?: return false
        if (cycle <= at) return false
        pendingWipe = null
        if (current !== run || run.status != ToaRoomStatus.RUNNING) return false
        failedAttempts++
        failed = settings.maximumAttempts?.let { failedAttempts >= it } ?: false
        run.status = ToaRoomStatus.RESET
        event(ToaRoomEvent.WIPE, run)
        event(ToaRoomEvent.RESET, run)
        current = null
        return true
    }

    fun close() {
        if (closed) return
        closed = true
        current?.takeIf { it.status == ToaRoomStatus.RUNNING }?.status = ToaRoomStatus.RESET
        current = null
        pendingWipe = null
    }
}

data class ToaRoomKey(val path: ToaPath?, val boss: Boolean) {
    init { require(path != null || boss) }
    val wardens: Boolean get() = path == null
}

enum class ToaRoomStatus { RUNNING, CLEARED, RESET }
enum class ToaRoomEvent { START, CLEAR, WIPE, RESET }

/** A generation token prevents a delayed projectile/death from completing or wiping a later retry. */
class ToaRoomRun internal constructor(val key: ToaRoomKey, val generation: Int, private val progress: ToaRaidProgress) {
    var status = ToaRoomStatus.RUNNING
        internal set
    fun clear(cycle: Int): Boolean = progress.clear(this, cycle)
    fun wipe(cycle: Int): Boolean = progress.wipe(this, cycle)
}

/** Later puzzle/boss cards implement this contract. Empty rooms never award clears or spawn pretend bosses. */
interface ToaRoom {
    fun start(run: ToaRoomRun) {}
    fun clear(run: ToaRoomRun) {}
    fun wipe(run: ToaRoomRun) {}
    fun reset(run: ToaRoomRun) {}
}
