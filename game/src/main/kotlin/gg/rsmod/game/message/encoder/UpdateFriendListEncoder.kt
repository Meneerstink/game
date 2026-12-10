package gg.rsmod.game.message.encoder

import gg.rsmod.game.message.MessageEncoder
import gg.rsmod.game.message.impl.UpdateFriendListMessage
import io.netty.buffer.Unpooled

class UpdateFriendListEncoder : MessageEncoder<UpdateFriendListMessage>() {
    override fun extractBytes(
        message: UpdateFriendListMessage,
        key: String,
    ): ByteArray =
        when (key) {
            "friends" -> {
                val buf = Unpooled.buffer()
                message.friends.forEach { friend ->
                    // Building the string bytes for username
                    val usernameData = ByteArray(friend.username.length + 1)
                    System.arraycopy(friend.username.toByteArray(gg.rsmod.util.io.BufferUtils.JAGEX_CHARSET), 0, usernameData, 0, usernameData.size - 1)
                    usernameData[usernameData.size - 1] = 0

                    // Building the stream bytes for oldUsername
                    val oldUsernameData = ByteArray(friend.oldUsername.length + 1)
                    System.arraycopy(friend.oldUsername.toByteArray(gg.rsmod.util.io.BufferUtils.JAGEX_CHARSET), 0, oldUsernameData, 0, oldUsernameData.size - 1)
                    oldUsernameData[oldUsernameData.size - 1] = 0

                    // Building the string bytes for worldName
                    // TAB-SUMMONING-CLANCHAT (design v4, 10-12): every world is shown as the DMM star (name icon 4) + 'DMM 345';
                    // friend.world itself stays the real world id (the client compares it with its own world).
                    val worldNameString = DMM_WORLD_LABEL
                    val worldNameData = ByteArray(worldNameString.length + 1)
                    System.arraycopy(worldNameString.toByteArray(gg.rsmod.util.io.BufferUtils.JAGEX_CHARSET), 0, worldNameData, 0, worldNameData.size - 1)
                    worldNameData[worldNameData.size - 1] = 0

                    // The client reads this byte as "useFormerName" (ServerConnectionReader UPDATE_FRIENDLIST): 1 makes it look up
                    // the former name to rename an existing row. A newly added friend has no former name, so 1 with "" could
                    // rename a wrong (blank) row or duplicate the friend - only a real rename sends 1.
                    buf.writeByte(if (friend.oldUsername.isNotEmpty()) 1 else 0)
                    buf.writeBytes(usernameData)
                    buf.writeBytes(oldUsernameData)
                    buf.writeShort(friend.world)
                    buf.writeByte(friend.friendChatRank)
                    buf.writeByte(friend.getReferredAsInt())
                    if (friend.world > 0) {
                        buf.writeBytes(worldNameData)
                        // The client reads this byte as "same game" (ServerConnectionReader UPDATE_FRIENDLIST ->
                        // FriendsList.sameGameFlags -> CS2 FRIEND_SAME_GAME), not as a referrer flag. Every online friend
                        // here is on this RuneScape server, so it is always 1; sending 0 presented friends as being in a
                        // different game (owner 2026-09-18: messages to friends did not work).
                        buf.writeByte(1)
                    }
                }

                val data = ByteArray(buf.readableBytes())
                buf.readBytes(data)
                data
            }
            else -> throw Exception("Unhandled value key.")
        }

    override fun extract(
        message: UpdateFriendListMessage,
        key: String,
    ): Number {
        TODO("Not yet implemented")
    }

    companion object {
        /** Friends List world column: name icon 4 (DMM star, client Sprites.DMM_STAR_GROUP) + 'DMM 345' (DmmWorldLabels). */
        const val DMM_WORLD_LABEL = "<img=4>DMM 345"
    }
}
