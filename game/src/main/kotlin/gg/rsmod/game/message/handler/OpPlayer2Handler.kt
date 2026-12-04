package gg.rsmod.game.message.handler

import gg.rsmod.game.message.MessageHandler
import gg.rsmod.game.message.impl.OpPlayer2Message
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.INTERACTING_OPT_ATTR
import gg.rsmod.game.model.attr.INTERACTING_PLAYER_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import java.lang.ref.WeakReference

/**
 * @author Triston Plummer ("Dread")
 */
class OpPlayer2Handler : MessageHandler<OpPlayer2Message> {
    override fun handle(
        client: Client,
        world: World,
        message: OpPlayer2Message,
    ) {
        val index = message.index
        // The interaction option id.
        val option = 2
        // The index of the option in the player's option array.
        val optionIndex = option - 1

        if (!client.lock.canPlayerInteract()) {
            return
        }

        val other = world.players[index] ?: return
        if (other != client && consumePlayerOption?.invoke(client, other) == true) return

        if (client.options[optionIndex] == null || other == client) {
            return
        }

        log(client, "Player option: name=%s, opt=%d", other.username, option)

        client.closeInterfaceModal()
        client.fullInterruption(movement = true, interactions = true, queue = true)

        client.attr[INTERACTING_PLAYER_ATTR] = WeakReference(other)
        client.attr[INTERACTING_OPT_ATTR] = option
        if (beforeAttack?.invoke(client, other) == false) return
        client.attack(other)
    }

    companion object {
        var consumePlayerOption: ((Client, Player) -> Boolean)? = null

        /**
         * Runs before a player's Attack click on another player (set by the combat plugin): a manual spell still queued is
         * dropped, so the click attacks with the weapon instead of firing that spell (intro scene 2026-10-08). False = the plugin
         * took the click over (N23: a protected player is asked first whether he gives up his beginner protection).
         */
        var beforeAttack: ((Client, Player) -> Boolean)? = null
    }
}
