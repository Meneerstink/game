package gg.rsmod.game.message.handler

import gg.rsmod.game.message.MessageHandler
import gg.rsmod.game.message.impl.OpObj4Message
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.GroundItem

/**
 * @author Tom <rspsmods@gmail.com>
 */
class OpObj4Handler : MessageHandler<OpObj4Message> {
    override fun handle(
        client: Client,
        world: World,
        message: OpObj4Message,
    ) {
        /*
         * If tile is too far away, don't process it.
         */
        val tile = Tile(message.x, message.z, client.tile.height)
        if (!client.inBuildArea(tile)) {
            return
        }

        if (!client.lock.canGroundItemInteract()) {
            return
        }

        log(
            client,
            "Ground Item action 4: item=%d, x=%d, z=%d, movement=%d",
            message.item,
            message.x,
            message.z,
            message.movementType,
        )
        val item = world.chunks.getOrCreate(tile).getEntities<GroundItem>(tile, EntityType.GROUND_ITEM).firstOrNull {
            it.item == message.item && it.canBeViewedBy(client)
        }
        world.sendExamine(client, message.item, ExamineEntityType.ITEM, item?.amount ?: 1)
    }
}
