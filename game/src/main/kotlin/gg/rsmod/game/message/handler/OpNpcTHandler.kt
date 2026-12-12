package gg.rsmod.game.message.handler

import gg.rsmod.game.action.PawnPathAction
import gg.rsmod.game.message.MessageHandler
import gg.rsmod.game.message.impl.OpNpcTMessage
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Entity
import gg.rsmod.game.model.priv.Privilege
import java.lang.ref.WeakReference

/**
 * @author Tom <rspsmods@gmail.com>
 */
class OpNpcTHandler : MessageHandler<OpNpcTMessage> {
    override fun handle(
        client: Client,
        world: World,
        message: OpNpcTMessage,
    ) {
        val npc = world.npcs[message.npcIndex] ?: return
        val parent = message.componentHash shr 16
        val child = message.componentHash and 0xFFFF

        if (!client.lock.canNpcInteract()) {
            return
        }

        // Audit S-02: only a component of an interface the player really has open (active
        // spellbook, inventory, Summoning panel/orb) may target an npc; see OpPlayerTHandler.
        if (!client.interfaces.isVisible(parent)) {
            return
        }

        log(
            client,
            "Spell on npc: npc=%d. index=%d, component=[%d:%d], movement=%d",
            npc.id,
            message.npcIndex,
            parent,
            child,
            message.movementType,
        )
        // Audit S-12: interaction traces are for staff only.
        if (client.seesDebugOutput()) {
            client.writeConsoleMessage("Interface on NPC: [$message], parent=$parent, child=$child")
        }

        if (message.movementType == 1 && world.privileges.isEligible(client.privilege, Privilege.ADMIN_POWER)) {
            client.moveTo(world.findRandomTileAround(npc.tile, 1) ?: npc.tile)
        }

        client.closeInterfaceModal()
        // RC-1: using an inventory item on the npc walks to it - a new interaction that ends
        // combat. A spell/interface target (familiar attack command, familiar special move, Lunar
        // spell) does not; combat spells retarget through Pawn.attack, which interrupts fully.
        client.fullInterruption(movement = true, interactions = true, queue = true, preserveCombat = parent != 679)

        client.attr[INTERACTING_NPC_ATTR] = WeakReference(npc)
        client.attr[INTERACTING_COMPONENT_PARENT] = parent
        client.attr[INTERACTING_COMPONENT_CHILD] = child

        if (parent == 679) {
            val item = client.inventory[message.componentSlot] ?: return
            client.attr[INTERACTING_ITEM] = WeakReference(item)
            client.attr[INTERACTING_ITEM_ID] = item.id
            // N251: the slot too - plugins read it (getInteractingItemSlot); without it an item-on-npc/player crashed or used a stale slot.
            client.attr[INTERACTING_ITEM_SLOT] = message.componentSlot
            client.executePlugin(PawnPathAction.itemUsePlugin)
            return
        }

        if (!world.plugins.executeSpellOnNpc(client, parent, child)) {
            client.writeMessage(Entity.NOTHING_INTERESTING_HAPPENS)
            if (world.devContext.debugMagicSpells && client.seesDebugOutput()) {
                client.writeConsoleMessage("Unhandled magic spell: [$parent, $child]")
            }
        }
    }
}
