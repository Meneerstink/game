package gg.rsmod.game.message

import gg.rsmod.game.message.decoder.*
import gg.rsmod.game.message.handler.*
import gg.rsmod.game.message.impl.*

/**
 * Stores all the [MessageDecoder]s that are used on the
 * [gg.rsmod.game.service.GameService].
 *
 * @author Tom <rspsmods@gmail.com>
 */
class MessageDecoderSet {
    /**
     * The [MessageDecoder]s stored in respect to their opcode.
     */
    private val decoders = arrayOfNulls<MessageDecoder<*>>(256)

    /**
     * The [MessageHandler]s stored in respect to their opcode.
     */
    private val handlers = arrayOfNulls<MessageHandler<out Message>>(256)

    /**
     * Links [Message]s to their respective [MessageDecoder]s and [MessageHandler].
     */
    fun init(structures: MessageStructureSet) {
        put(MoveGameClickMessage::class.java, MoveGameClickDecoder(), ClickMapHandler(), structures)
        put(MoveMinimapClickMessage::class.java, MoveMinimapClickDecoder(), ClickMinimapHandler(), structures)
        put(IfButtonMessage::class.java, IfButton1Decoder(), IfButton1Handler(), structures)
        put(IfButtonDMessage::class.java, IfButtonDDecoder(), IfButtonDHandler(), structures)
        put(ClientCheatMessage::class.java, ClientCheatDecoder(), ClientCheatHandler(), structures)
        put(CloseModalMessage::class.java, CloseModalDecoder(), CloseMainComponentHandler(), structures)
        put(MessagePublicMessage::class.java, MessagePublicDecoder(), MessagePublicHandler(), structures)
        put(ResumePauseButtonMessage::class.java, ResumePauseButtonDecoder(), ResumePauseButtonHandler(), structures)
        put(ResumePCountDialogMessage::class.java, ResumePCountDialogDecoder(), ResumePCountDialogHandler(), structures)
        put(ResumeObjDialogMessage::class.java, ResumeObjDialogDecoder(), ResumeObjDialogHandler(), structures)
        put(ResumePStringDialogMessage::class.java, ResumePStringDialogDecoder(), ResumePStringDialogHandler(), structures)
        put(ResumePNameDialogMessage::class.java, ResumePNameDialogDecoder(), ResumePNameDialogHandler(), structures)
        put(WindowStatusMessage::class.java, WindowStatusDecoder(), WindowStatusHandler(), structures)
        put(MapBuildCompleteMessage::class.java, MapBuildCompleteDecoder(), MapBuildCompleteHandler(), structures)
        put(DetectModifiedClientMessage::class.java, DetectModifiedClientDecoder(), DetectModifiedClientHandler(), structures)
        put(EventMouseClickMessage::class.java, EventMouseClickDecoder(), BotTelemetryHandler(), structures)
        put(EventMouseMoveMessage::class.java, EventMouseMoveDecoder(), BotTelemetryHandler(), structures)
        put(EventCameraPositionMessage::class.java, EventCameraPositionDecoder(), BotTelemetryHandler(), structures)
        put(EventAppletFocusMessage::class.java, EventAppletFocusDecoder(), BotTelemetryHandler(), structures)
        // T2: the 78 client's bug-report screenshot pieces (GameSystem hands them to BugShotUploads without queueing them).
        put(BugShotChunkMessage::class.java, BugShotChunkDecoder(), BugShotChunkHandler(), structures)

        put(OpLoc1Message::class.java, OpLoc1Decoder(), OpLoc1Handler(), structures)
        put(OpLoc2Message::class.java, OpLoc2Decoder(), OpLoc2Handler(), structures)
        put(OpLoc3Message::class.java, OpLoc3Decoder(), OpLoc3Handler(), structures)
        put(OpLoc4Message::class.java, OpLoc4Decoder(), OpLoc4Handler(), structures)
        // ClientProt OPLOCT (42): item on object AND spell / familiar special on object (PKT: one owner per opcode).
        put(OpLocTMessage::class.java, OpLocTDecoder(), OpLocTHandler(), structures)
        put(OpPlayerExtraMessage::class.java, OpPlayerExtraDecoder(), OpPlayerExtraHandler(), structures)
        put(OpLoc5Message::class.java, OpLoc5Decoder(), OpLoc5Handler(), structures)
        put(OpLoc6Message::class.java, OpLoc6Decoder(), OpLoc6Handler(), structures)

        put(OpObj1Message::class.java, OpObj1Decoder(), OpObj1Handler(), structures)
        put(OpObj2Message::class.java, OpObj2Decoder(), OpObj2Handler(), structures)
        put(OpObj4Message::class.java, OpObj4Decoder(), OpObj4Handler(), structures)

        put(OpNpc1Message::class.java, OpNpc1Decoder(), OpNpc1Handler(), structures)
        put(OpNpc2Message::class.java, OpNpc2Decoder(), OpNpc2Handler(), structures)
        put(OpNpc3Message::class.java, OpNpc3Decoder(), OpNpc3Handler(), structures)
        put(OpNpc4Message::class.java, OpNpc4Decoder(), OpNpc4Handler(), structures)
        put(OpNpc5Message::class.java, OpNpc5Decoder(), OpNpc5Handler(), structures)
        put(OpNpc6Message::class.java, OpNpc6Decoder(), OpNpc6Handler(), structures)

        put(OpHeldUMessage::class.java, OpHeldUDecoder(), OpHeldUHandler(), structures)
        put(OpObjUMessage::class.java, OpObjUDecoder(), OpObjUHandler(), structures)
        put(OpNpcTMessage::class.java, OpNpcTDecoder(), OpNpcTHandler(), structures)

        put(OpPlayer2Message::class.java, OpPlayer2Decoder(), OpPlayer2Handler(), structures)
        put(OpPlayer3Message::class.java, OpPlayer3Decoder(), OpPlayer3Handler(), structures)
        put(OpPlayer4Message::class.java, OpPlayer4Decoder(), OpPlayer4Handler(), structures)
        put(OpPlayer9Message::class.java, OpPlayer9Decoder(), OpPlayer9Handler(), structures)
        put(ResumeHslDialogMessage::class.java, ResumeHslDialogDecoder(), ResumeHslDialogHandler(), structures)
        put(OpPlayerTMessage::class.java, OpPlayerTDecoder(), OpPlayerTHandler(), structures)

        put(WorldMapCloseMessage::class.java, WorldMapCloseDecoder(), WorldMapCloseHandler(), structures)
        put(KeyTypedMessage::class.java, KeyTypedDecoder(), KeyTypedHandler(), structures)

        put(FriendListAddMessage::class.java, FriendListAddDecoder(), FriendListAddHandler(), structures)
        put(FriendListDeleteMessage::class.java, FriendListDeleteDecoder(), FriendListDeleteHandler(), structures)
        put(MessagePrivateMessage::class.java, MessagePrivateDecoder(), MessagePrivateHandler(), structures)
        put(ChatFilterMessage::class.java, ChatFilterDecoder(), ChatFilterHandler(), structures)
        put(gg.rsmod.game.message.impl.ChatSetModeMessage::class.java, gg.rsmod.game.message.decoder.ChatSetModeDecoder(), gg.rsmod.game.message.handler.ChatSetModeHandler(), structures)
        put(IgnoreListAddMessage::class.java, IgnoreListAddDecoder(), IgnoreListAddHandler(), structures)
        put(ReportAbuseMessage::class.java, ReportAbuseDecoder(), ReportAbuseHandler(), structures)
        put(IgnoreListDeleteMessage::class.java, IgnoreListDeleteDecoder(), IgnoreListDeleteHandler(), structures)
        put(ClanJoinChatLeaveChatMessage::class.java, ClanJoinChatLeaveChatDecoder(), ClanJoinChatLeaveHandler(), structures)
        put(gg.rsmod.game.message.impl.FriendsChatKickMessage::class.java, gg.rsmod.game.message.decoder.FriendsChatKickDecoder(), gg.rsmod.game.message.handler.FriendsChatKickHandler(), structures)
        put(gg.rsmod.game.message.impl.FriendSetRankMessage::class.java, gg.rsmod.game.message.decoder.FriendSetRankDecoder(), gg.rsmod.game.message.handler.FriendSetRankHandler(), structures)
        put(gg.rsmod.game.message.impl.ClanChannelKickMessage::class.java, gg.rsmod.game.message.decoder.ClanChannelKickDecoder(), gg.rsmod.game.message.handler.ClanChannelKickHandler(), structures)
        put(gg.rsmod.game.message.impl.ClanBanFromChannelMessage::class.java, gg.rsmod.game.message.decoder.ClanBanFromChannelDecoder(), gg.rsmod.game.message.handler.ClanBanFromChannelHandler(), structures)
        put(MessageQuickChatPublicMessage::class.java, MessageQuickChatPublicDecoder(), MessageQuickChatPublicHandler(), structures)
        put(MessageQuickChatPrivateMessage::class.java, MessageQuickChatPrivateDecoder(), MessageQuickChatPrivateHandler(), structures)
        
        put(SoundSongEndMessage::class.java, SoundSongEndDecoder(), SoundSongEndHandler(), structures)
    }

    private fun <T : Message> put(
        messageType: Class<T>,
        decoderType: MessageDecoder<T>,
        handlerType: MessageHandler<T>,
        structures: MessageStructureSet,
    ) {
        val structure =
            structures.get(messageType)
                ?: throw RuntimeException("Message structure has not been set in packets file. [message=$messageType]")
        structure.opcodes.firstOrNull()?.let { byType[messageType] = it }
        structure.opcodes.forEach { opcode ->
            decoders[opcode] = decoderType
            handlers[opcode] = handlerType
        }
    }

    /** Conformance suite: the first opcode of each incoming message type (bots inject real input messages by type). */
    private val byType = HashMap<Class<*>, Int>()

    fun opcodeFor(type: Class<*>): Int? = byType[type]

    fun get(opcode: Int): MessageDecoder<*>? {
        return decoders[opcode]
    }

    @Suppress("UNCHECKED_CAST")
    fun getHandler(opcode: Int): MessageHandler<Message>? {
        return handlers[opcode] as MessageHandler<Message>?
    }
}
