package gg.rsmod.plugins.content.activity.tempoross

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.openShop
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import java.io.File

/**
 * Everybody's words in the Ruins of Unkah and in the cove, played from `data/cfg/tempoross/talk.json` (OSRS Wiki transcripts by way of
 * donor TSPS-241). A conversation is a list of steps:
 *  - npc / me / box: a line; choice: a menu, whose options hold steps; random: one of several lists;
 *  - if + do: the steps when that is true; call: the steps of another entry; back: the first menu of the conversation again; end: stop;
 *  - action: what comes of it (a shop, a boat, a trade).
 */
object UnkahTalk {
    const val FLAKES_SHOP = "Flakes 'n' Flotsam"
    const val FISH_SHOP = "Ishmael's Fish He Sells"

    internal val talks: JsonObject by lazy { JsonParser().parse(File(RspsPaths.data("cfg/tempoross/talk.json")).readText()).asJsonObject }

    private enum class Next { ON, BACK, END }

    fun start(player: Player, key: String, npc: Int) = player.queue {
        Talk(this, npc).steps(talks.getAsJsonArray(key) ?: return@queue)
    }

    /** First time and later differ for most people: "[name].first" and "[name].again". */
    fun startMet(player: Player, name: String, npc: Int) = start(player, if (player.attr[Tempoross.MET_PUDI] == true) "$name.again" else "$name.first", npc)

    fun isTrue(player: Player, condition: String): Boolean = when (condition) {
        "level" -> player.skills.getMaxLevel(Skills.FISHING) >= Tempoross.FISHING_LEVEL
        "noLevel" -> !isTrue(player, "level")
        "met" -> player.attr[Tempoross.MET_PUDI] == true
        "notMet" -> !isTrue(player, "met")
        "noAngler" -> !TemporossRewards.hasAngler(player)
        "anglerFirst" -> TemporossRewards.hasAngler(player)
        "spirit" -> TemporossRewards.hasSpiritAngler(player)
        "noSpirit" -> !isTrue(player, "spirit")
        "net" -> player.inventory.contains(Items.SMALL_FISHING_NET)
        "noNet" -> !isTrue(player, "net")
        // Gita's free conversions are part of [TemporossRewards.toSpiritAngler], which knows it per piece.
        else -> false
    }

    private class Talk(val task: QueueTask, val npc: Int) {
        val player = task.player
        private var menus = 0

        suspend fun steps(steps: JsonArray): Next {
            for (step in steps) {
                val next = step(step.asJsonObject)
                if (next != Next.ON) return next
            }
            return Next.ON
        }

        private suspend fun step(step: JsonObject): Next {
            fun text(key: String) = step[key].asString.replace("%person%", if (player.appearance.gender == Gender.FEMALE) "woman" else "man")
            when {
                step.has("npc") -> task.chatNpc(text("npc"), npc = npc)
                step.has("me") -> task.chatPlayer(text("me"))
                step.has("box") -> {
                    val box = text("box")
                    if (box.startsWith("Without turning his head, the man holds")) TemporossRewards.takeNet(player)
                    task.messageBox(box)
                }
                step.has("choice") -> return choice(step)
                step.has("random") -> return steps(step.getAsJsonArray("random").toList().random().asJsonArray)
                step.has("call") -> return steps(talks.getAsJsonArray(step["call"].asString) ?: return Next.END)
                step.has("back") -> return Next.BACK
                step.has("end") -> return Next.END
                step.has("if") -> return condition(step)
                step.has("action") -> {
                    action(step["action"].asString)
                    return Next.END
                }
            }
            return Next.ON
        }

        private suspend fun condition(step: JsonObject): Next {
            val condition = step["if"].asString
            if (!isTrue(player, condition)) return Next.ON
            when (condition) {
                // He has now heard what the Spirit Anglers do.
                "level" -> player.attr[Tempoross.MET_PUDI] = true
                "anglerFirst" -> {
                    with(TemporossRewards) { task.toSpiritAngler() }
                    return Next.END
                }
                "spirit" -> {
                    task.messageBox("Gita Prymes can exchange your Spirit Angler kit for regular Angler kit, but will not return your spirit flakes. You can convert it back to the Spirit Angler version for free.")
                    if (task.options("Cancel", "Proceed") != 2) return Next.END
                    TemporossRewards.toAngler(player)
                    task.messageBox("Gita Prymes exchanges your Spirit Angler kit for regular Angler kit.")
                    return Next.END
                }
            }
            return steps(step.getAsJsonArray("do"))
        }

        /** "Back" goes to the first menu of the conversation, not to the one inside it. */
        private suspend fun choice(step: JsonObject): Next {
            val entries = step.getAsJsonArray("choice").map { it.asJsonObject }
            val title = step["title"]?.asString ?: "Select an Option"
            val first = menus++ == 0
            while (true) {
                val picked = entries.getOrNull(task.options(*entries.map { it["text"].asString }.toTypedArray(), title = title) - 1) ?: return Next.END
                val next = steps(picked.getAsJsonArray("do"))
                if (next != Next.BACK) return next
                if (!first) return Next.BACK
            }
        }

        private suspend fun action(name: String) {
            when (name) {
                "leave" -> Tempoross.coveOf(player)?.fight?.sendHome(player)
                "south" -> TemporossLobby.toUnkah(player)
                "north" -> TemporossLobby.toAlKharid(player)
                "flakes" -> player.openShop(FLAKES_SHOP)
                "fish" -> player.openShop(FISH_SHOP)
                "exchange" -> with(TemporossRewards) { task.exchange() }
            }
        }
    }
}
