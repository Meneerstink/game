package gg.rsmod.game.model

import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Server actions only. An action follows its hits and callbacks independently of the attacker's current equipment. */
object GearTrace {
    private const val MAX_TICKS = 3000
    private const val MAX_EVENTS = 100_000
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    private val sessions = mutableListOf<Session>() // Game thread only.
    private val intentKey = AttributeKey<Intent>()
    private var nextId = 0L
    private var active: Action? = null

    class Action internal constructor(
        val id: Long,
        internal val owner: Pawn,
        internal val target: Pawn?,
        internal val sessions: List<Session>,
    )

    private data class Intent(val action: Action, val tick: Int)

    internal class Session(
        val owner: Player,
        val target: Pawn?,
        val items: Set<Int>,
        val file: File,
        val writer: BufferedWriter,
    ) {
        val started = owner.world.currentCycle
        val nanoTime = System.nanoTime()
        var written = 0
        var closed = false
        var error: String? = null
    }

    fun start(owner: Player, target: Pawn?, items: Set<Int>, output: File? = null): String {
        if (sessions.any { it.owner === owner }) return "Gear trace already active. Use ::traces gear status or stop."
        if (sessions.size >= 4) return "All four gear trace slots are occupied."
        val file = output ?: File(RspsPaths.root("bugs/gear-trace"),
            "gear-${LocalDateTime.now().format(stamp)}-${UUID.randomUUID()}.tsv")
        try {
            Files.createDirectories(file.toPath().parent)
            val writer = Files.newBufferedWriter(file.toPath(), java.nio.file.StandardOpenOption.CREATE_NEW,
                java.nio.file.StandardOpenOption.WRITE)
            val session = Session(owner, target, items.toSet(), file, writer)
            sessions += session
            write(session, "tick\telapsed_ms\taction_id\tevent\tactor\ttarget\tdetail")
            row(session, null, owner, "START", target, "filter=${items.sorted()} ${snapshot(owner)}")
            if (session.closed) return "Could not write gear trace: ${session.error}"
        } catch (e: IOException) {
            return "Could not open gear trace: ${e.message}"
        }
        return "Gear trace active: ${file.path}"
    }

    fun status(owner: Player): String {
        val session = sessions.firstOrNull { it.owner === owner } ?: return "No active gear trace."
        return "Gear trace: ${session.written} rows, ${owner.world.currentCycle - session.started} ticks, ${session.file.path}"
    }

    fun stop(owner: Player): String {
        val session = sessions.firstOrNull { it.owner === owner } ?: return "No active gear trace."
        close(session, "manual stop")
        return "Gear trace ${if (session.error == null) "saved" else "incomplete: ${session.error}"}: ${session.file.path}"
    }

    fun cycle(world: World) {
        if (sessions.isEmpty()) return
        for (session in sessions.toList()) {
            if (session.owner.world !== world) continue
            val elapsed = world.currentCycle - session.started
            if (!session.owner.isOnline || elapsed !in 0 until MAX_TICKS) close(session, "logout or tick limit")
        }
    }

    fun intent(from: Pawn, to: Pawn, origin: String): Action? {
        val action = begin(from, to) ?: return null
        from.attr[intentKey] = Intent(action, from.world.currentCycle)
        event(action, "ATTACK_INPUT", from, to) { "origin=$origin" }
        return action
    }

    fun refusal(from: Pawn, to: Pawn, action: Action?, reason: String) {
        if (action == null) return
        if (from.attr[intentKey]?.action === action) from.attr.remove(intentKey)
        event(action, "REFUSED", from, to) { reason }
    }

    fun attack(from: Pawn, to: Pawn, kind: String, detail: () -> String): Action? {
        if (sessions.isEmpty()) return null
        val pending = from.attr[intentKey]
        from.attr.remove(intentKey)
        val valid = pending?.takeIf {
            it.action.target === to && it.action.sessions.any { session -> !session.closed } &&
                from.world.currentCycle - it.tick in 0 until MAX_TICKS
        }
        val action = valid?.action ?: begin(from, to) ?: return null
        event(action, "ATTACK_PROCESS", from, to) { "kind=$kind ${detail()} ${snapshot(from)}" }
        return action
    }

    fun equip(player: Player, item: Int, kind: String): Action? =
        begin(player, null, item)?.also {
            event(it, "EQUIP_INPUT", player) { "kind=$kind item=$item ${snapshot(player)}" }
        }

    fun equipResult(player: Player, action: Action?, result: String) {
        event(action, "EQUIP_RESULT", player) { "result=$result ${snapshot(player)}" }
    }

    /** Marks an actual modifier/roll outcome before any substitution by immunity or a hitsplat. */
    fun event(kind: String, actor: Pawn, target: Pawn? = null, detail: () -> String) =
        event(active, kind, actor, target, detail)

    fun event(action: Action?, kind: String, actor: Pawn, target: Pawn? = null, detail: () -> String) {
        if (action == null || action.sessions.all(Session::closed)) return
        val text = detail()
        for (session in action.sessions) {
            row(session, action.id, actor, kind, target, text)
            if (session.written >= MAX_EVENTS) close(session, "row limit")
        }
    }

    fun projectile(world: World, projectile: Projectile) {
        val action = active ?: return
        if (action.owner.world !== world) return
        event(action, "PROJECTILE_QUEUED", action.owner, projectile.targetPawn) {
            "id=${projectile.gfx} from=${projectile.tile} to=${projectile.targetTile}"
        }
    }

    fun areaSound(world: World, sound: AreaSound) {
        val action = active ?: return
        if (action.owner.world !== world) return
        event(action, "AREA_SOUND_QUEUED", action.owner) {
            "id=${sound.id} radius=${sound.radius} delay=${sound.delay} tile=${sound.tile}"
        }
    }

    fun resources(actor: Pawn, target: Pawn, detail: () -> String) {
        event(active, "RESOURCES_AFTER", actor, target) { "${detail()} ${snapshot(actor)}" }
    }

    fun current(): Action? = active

    fun switch(action: Action?): Action? = active.also { active = action }

    fun <T> within(action: Action?, body: () -> T): T {
        val previous = switch(action)
        return try {
            body()
        } finally {
            active = previous
        }
    }

    private fun begin(actor: Pawn, target: Pawn?, item: Int? = null): Action? {
        if (sessions.isEmpty()) return null
        val matching = sessions.filter { session ->
            if (session.owner === actor) {
                val targetMatches = target == null || session.target == null || session.target === target
                targetMatches && (session.items.isEmpty() || item in session.items ||
                    (0 until session.owner.equipment.capacity).any { session.owner.equipment[it]?.id in session.items })
            } else session.owner === target && (session.target == null || session.target === actor)
        }
        return matching.takeIf { it.isNotEmpty() }?.let { Action(++nextId, actor, target, it) }
    }

    private fun snapshot(pawn: Pawn): String {
        if (pawn !is Player) return "tile=${pawn.tile} hp=${pawn.getCurrentLifepoints()}"
        val gear = (0 until pawn.equipment.capacity).mapNotNull { slot ->
            pawn.equipment[slot]?.let { "$slot:${it.id}:${it.amount}:${it.attr.toSortedMap()}" }
        }
        val skills = (0 until pawn.skills.maxSkills).joinToString(",") { pawn.skills.getCurrentLevel(it).toString() }
        return "tile=${pawn.tile} hp=${pawn.getCurrentLifepoints()} gear=$gear levels=$skills bonuses=${pawn.equipmentBonuses.toList()}"
    }

    private fun label(pawn: Pawn?): String = when (pawn) {
        is Player -> "player:${pawn.username}"
        is Npc -> "npc:${pawn.id}#${pawn.index}"
        null -> "-"
        else -> "${pawn.entityType}#${pawn.index}"
    }

    private fun row(session: Session, id: Long?, actor: Pawn, kind: String, target: Pawn?, detail: String) {
        if (session.closed) return
        val elapsed = (System.nanoTime() - session.nanoTime) / 1_000_000
        val clean = detail.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ')
        write(session, "${actor.world.currentCycle}\t$elapsed\t${id ?: "-"}\t$kind\t${label(actor)}\t${label(target)}\t$clean")
    }

    private fun write(session: Session, line: String) {
        try {
            session.writer.appendLine(line)
            if (session.written++ % 32 == 1) session.writer.flush()
        } catch (e: IOException) {
            session.error = e.message ?: "I/O error"
            finish(session)
        }
    }

    private fun close(session: Session, reason: String) {
        row(session, null, session.owner, "END", session.target, reason)
        finish(session)
    }

    private fun finish(session: Session) {
        if (session.closed) return
        session.closed = true
        sessions.remove(session)
        try {
            session.writer.close()
        } catch (e: IOException) {
            session.error = e.message ?: "I/O error"
        }
    }
}
