package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.util.Misc

/** What a player has already heard in the Fist of Guthix cave (Void-634 `fist_of_guthix.vars.toml`, all of it saved). */
object FogTalk {
    /** Fiara explained the game: "New players must talk to Fiara first before they are allowed to play the game" (RuneScape Wiki). */
    val TUTORIAL = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_tutorial_complete")
    val IDENTITY = AttributeKey<String>(persistenceKey = "fist_of_guthix_fiara_identity")
    val INTRODUCED = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_seen_fiara")
    val PLACE_EXPLAINED = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_place_explained")
    val MET_ALRAN = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_met_alran")
    val MET_GETORIX = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_met_getorix")
    val MET_PONTIMER = AttributeKey<Boolean>(persistenceKey = "fist_of_guthix_met_pontimer")
}

/** The player's name as the dialogues say it. */
internal val QueueTask.name: String get() = Misc.formatForDisplay(player.username)

internal class Choices {
    class Entry(val text: String, val expression: FacialExpression?, val block: suspend QueueTask.() -> Unit)

    val entries = mutableListOf<Entry>()

    /** An option that only runs [block]. */
    fun option(text: String, block: suspend QueueTask.() -> Unit) {
        entries += Entry(text, null, block)
    }

    /** An option the player also says out loud. */
    fun say(text: String, expression: FacialExpression, block: suspend QueueTask.() -> Unit = {}) {
        entries += Entry(text, expression, block)
    }
}

internal suspend fun QueueTask.choice(build: Choices.() -> Unit) {
    val entries = Choices().apply(build).entries
    val picked = entries.getOrNull(options(*entries.map { it.text }.toTypedArray()) - 1) ?: return
    picked.expression?.let { chatPlayer(picked.text, facialExpression = it) }
    picked.block(this)
}
