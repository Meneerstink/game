package gg.rsmod.game.message.handler

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.LAST_HIT_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.priv.Privilege
import java.lang.ref.WeakReference

/**
 * A click on "Attack", whichever slot the cache puts it in. The client sends the slot number: nearly every npc has it second, but the chompy
 * and jubbly bird have it fifth, Grindxplox third and some guards, goblins and Risen knights first. Only the second one attacked; the others
 * ended in "Nothing interesting happens" (27-12: Big Chompy Bird Hunting could not be finished).
 */
object NpcAttackOption {
    fun isAttack(option: String?): Boolean = option.equals("Attack", ignoreCase = true)

    /** For the slots 1, 3, 4 and 5: attacks and returns true when [slot] of this npc is its "Attack" option. */
    fun handled(client: Client, world: World, npc: Npc, slot: Int, movementType: Int): Boolean {
        if (!isAttack(npc.def.options.getOrNull(slot - 1))) return false
        attack(client, world, npc, movementType)
        return true
    }

    fun attack(client: Client, world: World, npc: Npc, movementType: Int) {
        if (!client.lock.canAttack()) {
            return
        }

        if (movementType == 1 && world.privileges.isEligible(client.privilege, Privilege.ADMIN_POWER)) {
            client.moveTo(world.findRandomTileAround(npc.tile, 1) ?: npc.tile)
        }

        client.closeInterfaceModal()
        client.fullInterruption(movement = true, interactions = true, queue = true)

        client.attack(npc)
        npc.attr[LAST_HIT_ATTR] = WeakReference(client as Pawn)
    }
}
