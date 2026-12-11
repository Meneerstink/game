package gg.rsmod.game.message.impl

import gg.rsmod.game.message.Message

/**
 * 667 IF_SETPLAYERMODEL_SELF (client ServerProt 18, size 4): turns model component [hash] (interface shl 16 or component)
 * into the player's OWN model (Component.OBJ_TYPE_PLAYERMODEL, client ServerConnectionReader). INTRO-NIEUW/18: the
 * Character Creator doll; with Player.creatorPreview that model shows the look being tried on.
 */
data class IfSetPlayerModelSelfMessage(
    val hash: Int,
) : Message
