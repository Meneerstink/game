package gg.rsmod.plugins.content.items.holidayitems

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*

val EMOTE_UNTIL = AttributeKey<Int>()

/** Plays [anim] (and [gfx]) unless the previous item emote is still running ([ticks] long). */
fun Player.itemEmote(anim: Int, ticks: Int, vararg gfx: Int) {
    if ((attr[EMOTE_UNTIL] ?: 0) > world.currentCycle) {
        message("Please wait till you've finished performing your current emote.")
        return
    }
    attr[EMOTE_UNTIL] = world.currentCycle + ticks
    animate(anim)
    gfx.forEach { graphic(it) }
}
