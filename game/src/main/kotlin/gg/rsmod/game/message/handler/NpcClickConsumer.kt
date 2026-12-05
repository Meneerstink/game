package gg.rsmod.game.message.handler

import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc

/**
 * FOTOBOTS 05-12 (owner 'focussen per bot op welke monster ik wil'): any npc click (op 1-6) is offered here first. The Photo Studio
 * uses it while the director picks a target for a photo bot; true = the click was taken over and does nothing else.
 */
object NpcClickConsumer {
    @JvmStatic
    var consume: ((Client, Npc) -> Boolean)? = null
}
