package gg.rsmod.plugins.content.quests.foundation

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import java.io.File

/**
 * QUESTS-VOLLEDIG: plays the literal OSRS Wiki transcripts of a quest (donor TSPS-241 npc-dialogues.json, see data/cfg/quests/transcripts).
 * Every condition, action and message has a fixed id; [Hooks] answers them from the quest's state. The flow is the donor's:
 * in a run of sibling conditions the first true one plays, else the first unanswered one; all false = nothing.
 */
class QuestTranscript(private val file: String) {
    interface Hooks {
        /** null = not ours: plays as if true when no sibling is true. */
        fun condition(player: Player, id: String, text: String): Boolean? = null

        /** A condition was chosen, before its steps play: what is handed over there happens now. */
        fun entered(player: Player, id: String) {}

        /** A picked option, before its steps play. */
        fun choice(player: Player, option: String) {}

        /** An action or message step; true = done here, a message is then not shown again. */
        suspend fun action(task: QueueTask, player: Player, id: String, text: String): Boolean = false

        /** After the player clicked through [text]. */
        suspend fun line(task: QueueTask, player: Player, speaker: String, text: String) {}

        fun words(player: Player, text: String): String = text

        /** The chathead for [speaker], when it is not the npc being talked to. */
        fun speaker(player: Player, speaker: String): Int? = null
    }

    private val root: JsonObject by lazy {
        // The tests run from game/plugins.
        val source = File(PATH, file).takeIf { it.isFile } ?: File("../../$PATH", file)
        source.reader(Charsets.UTF_8).use { JsonParser().parse(it).asJsonObject }
    }

    val variants: Set<String> get() = root.getAsJsonObject("variants").keySet()

    /** Every id of a condition, action or message: a test checks that a quest answers them all. */
    fun ids(type: String): Map<String, String> {
        val found = linkedMapOf<String, String>()

        fun walk(steps: JsonArray) {
            steps.forEach { element ->
                val step = element.asJsonObject
                if (step.string("type") == type) step.string("id")?.let { found[it] = step.string("text") ?: "" }
                step.getAsJsonArray("steps")?.let(::walk)
                step.getAsJsonArray("options")?.let(::walk)
            }
        }
        root.getAsJsonObject("variants").entrySet().forEach { walk(it.value.asJsonArray) }
        root.getAsJsonObject("branches").entrySet().forEach { walk(it.value.asJsonArray) }
        return found
    }

    suspend fun play(
        task: QueueTask,
        npcId: Int,
        variant: String,
        hooks: Hooks,
        from: Int = 0,
    ) {
        val steps = root.getAsJsonObject("variants").getAsJsonArray(variant) ?: error("no transcript '$variant' in $file")
        Run(task, npcId, hooks).start(steps.toList().drop(from).map { it.asJsonObject })
    }

    private inner class Run(val task: QueueTask, val npcId: Int, val hooks: Hooks) {
        val player: Player = task.player
        val menus = mutableListOf<JsonObject>()

        /** The menu [menu] was opened from. */
        val parents = mutableMapOf<JsonObject, JsonObject?>()
        var current: JsonObject? = null

        /** The options of [current] and the picked one, for "same as above". */
        var answers = emptyList<JsonObject>()
        var answer = 0

        suspend fun start(first: List<JsonObject>) {
            var next: List<JsonObject>? = first
            // A jump back to a menu starts over from here, so a long talk does not grow the stack.
            while (next != null) {
                next =
                    when (val end = steps(nest(next))) {
                        is End.Menu -> listOf(end.menu)
                        else -> null
                    }
            }
        }

        /** null = ran to the end of [steps]. */
        suspend fun steps(steps: List<JsonObject>): End? {
            var i = 0
            while (i < steps.size) {
                val step = steps[i]
                val end: End? =
                    when (step.string("type")) {
                        null -> {
                            val text = hooks.words(player, step["player"].asString)
                            task.chatPlayer(text, facialExpression = FacialExpression.CALM_TALK)
                            hooks.line(task, player, "", text)
                            null
                        }
                        "line" -> {
                            line(step)
                            null
                        }
                        "message" -> {
                            val text = hooks.words(player, step["text"].asString)
                            if (!hooks.action(task, player, step.string("id") ?: "", text)) task.messageBox(text)
                            null
                        }
                        "action" -> {
                            hooks.action(task, player, step.string("id") ?: "", step.string("text") ?: "")
                            null
                        }
                        "condition" -> {
                            val run = steps.drop(i).takeWhile { it.string("type") == "condition" }
                            i += run.size - 1
                            pick(run)?.let {
                                hooks.entered(player, it.string("id") ?: "")
                                steps(nest(it.list("steps")))
                            }
                        }
                        "choice" -> choice(step)
                        "random" -> steps(nest(step.list("options").random().list("steps")))
                        "call" -> branch(step.string("branch") ?: "")
                        "jump" -> jump(step)
                        else -> End.Stop // "end", "unavailable"
                    }
                if (end != null) return end
                i++
            }
            return null
        }

        private suspend fun line(step: JsonObject) {
            val text = hooks.words(player, step["text"].asString)
            val name = step.string("speaker") ?: ""
            val other = hooks.speaker(player, name)
            if (other == null) {
                task.chatNpc(text, npc = npcId, facialExpression = FacialExpression.CALM_TALK)
            } else {
                task.chatNpc(text, npc = other, facialExpression = FacialExpression.CALM_TALK, title = name)
            }
            hooks.line(task, player, name, text)
        }

        private fun pick(run: List<JsonObject>): JsonObject? {
            val answers = run.map { hooks.condition(player, it.string("id") ?: "", it.string("text") ?: "") }
            return run.getOrNull(answers.indexOf(true)) ?: run.getOrNull(answers.indexOf(null))
        }

        private suspend fun choice(menu: JsonObject): End? {
            parents.getOrPut(menu) { current }
            current = menu
            if (menu !in menus) menus += menu
            val options =
                menu.list("options").filter { option ->
                    val condition = option.string("condition") ?: return@filter true
                    hooks.condition(player, option.string("id") ?: "", condition) ?: true
                }
            if (options.isEmpty()) return null
            val texts = options.map { hooks.words(player, it["text"].asString) }
            val title = menu.string("prompt") ?: "Select an Option"
            val picked =
                if (texts.size <= PAGE) {
                    task.options(*texts.toTypedArray(), title = title)
                } else {
                    paged(texts, title)
                }
            val option = options.getOrNull(picked - 1) ?: return End.Stop
            answers = menu.list("options")
            answer = answers.indexOf(option)
            hooks.choice(player, option["text"].asString)
            return steps(nest(option.list("steps")))
        }

        private suspend fun paged(
            texts: List<String>,
            title: String,
        ): Int {
            val pages = texts.chunked(PAGE - 1)
            var page = 0
            while (true) {
                val shown = pages[page] + "More..."
                val picked = task.options(*shown.toTypedArray(), title = title)
                if (picked != shown.size) return page * (PAGE - 1) + picked
                page = (page + 1) % pages.size
            }
        }

        private suspend fun branch(name: String): End? =
            root.getAsJsonObject("branches").getAsJsonArray(name)?.let { steps(nest(it.map { s -> s.asJsonObject })) }

        private suspend fun jump(step: JsonObject): End? {
            step.getAsJsonArray("steps")?.let { return steps(nest(it.map { s -> s.asJsonObject })) }
            val reference = step.string("reference")?.lowercase() ?: return branch(step.string("id") ?: "") ?: End.Stop
            if (reference.startsWith("continue")) return null
            if (reference == "above" || reference == "below") return sameAs(if (reference == "above") -1 else 1)
            val menu =
                when {
                    reference.startsWith("initial") -> menus.firstOrNull()
                    reference.startsWith("previous") -> {
                        var back = current
                        repeat(reference.removePrefix("previous").toIntOrNull() ?: 1) { back = back?.let { parents[it] ?: it } }
                        back
                    }
                    else -> current // "other"
                } ?: return End.Stop
            return End.Menu(menu)
        }

        /** The answer to the option above or below; what the player says there was already said with this option's own words. */
        private suspend fun sameAs(direction: Int): End? {
            var i = answer + direction
            while (i in answers.indices) {
                val steps = answers[i].list("steps").dropWhile { it.has("player") }
                if (steps.isNotEmpty() && steps.first().string("reference") !in SAME) return steps(nest(steps))
                i += direction
            }
            return End.Stop
        }
    }

    private sealed class End {
        object Stop : End()

        class Menu(val menu: JsonObject) : End()
    }

    companion object {
        const val PATH = "./data/cfg/quests/transcripts"
        private const val PAGE = 5
        private val SAME = setOf("above", "below")

        private fun JsonObject.string(key: String): String? = this[key]?.takeIf { it.isJsonPrimitive }?.asString

        private fun JsonObject.list(key: String): List<JsonObject> = getAsJsonArray(key)?.map { it.asJsonObject } ?: emptyList()

        /** A condition without steps guards the steps after it, up to the next condition. */
        private fun nest(steps: List<JsonObject>): List<JsonObject> {
            val flat = mutableListOf<JsonObject>()
            var i = 0
            while (i < steps.size) {
                val step = steps[i++]
                if (step.string("type") != "condition" || step.list("steps").isNotEmpty()) {
                    flat += step
                    continue
                }
                val guarded = JsonArray()
                while (i < steps.size && steps[i].string("type") != "condition") guarded.add(steps[i++])
                flat += JsonObject().apply { step.entrySet().forEach { (k, v) -> add(k, v) }; add("steps", guarded) }
            }
            return flat
        }
    }
}
