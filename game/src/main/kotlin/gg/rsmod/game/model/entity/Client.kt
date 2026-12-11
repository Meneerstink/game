package gg.rsmod.game.model.entity

import com.google.common.base.MoreObjects
import gg.rsmod.game.message.Message
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.BotTelemetryLog
import gg.rsmod.game.model.BotTelemetrySession
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.LAST_LOGOUT_DATE
import gg.rsmod.game.service.login.LoginService
import gg.rsmod.game.service.serializer.PlayerSerializerService
import gg.rsmod.game.system.GameSystem
import gg.rsmod.net.codec.login.LoginRequest
import io.netty.channel.Channel

/**
 * A [Player] that is controlled by a human. A [Client] is responsible for
 * handling any network related job.
 *
 * Anything other than network logic should be added to [Player] instead.
 *
 * @param channel
 * The [Channel] used to write and read [Message]s to and from the client.
 *
 * @param world
 * The [World] that this client is registered to.
 *
 * @author Tom <rspsmods@gmail.com>
 */
class Client(
    val channel: Channel,
    world: World,
) : Player(world) {
    /** Keep the address until unregister, including while a disconnected avatar is still in the world. */
    val ipAddress = LoginService.remoteIp(channel)

    /**
     * The [System] that will handle [Message]s, write [Message]s and flush the
     * [Channel].
     */
    lateinit var gameSystem: GameSystem
    internal val botTelemetry = BotTelemetrySession()

    /**
     * The username that was used to register the [Player]. This username should
     * never be changed through the player's end.
     */
    lateinit var loginUsername: String

    /**
     * The encrypted password.
     */
    lateinit var passwordHash: String

    /**
     * The client's cache UID192, empty when unknown.
     */
    var uuid: String = ""

    /**
     * The xteas for the current log-in session.
     */
    lateinit var currentXteaKeys: IntArray

    /**
     * Is the applet focused on the player's computer?
     */
    var appletFocused = true

    /**
     * The applet's current width.
     */
    var clientWidth = 765

    /**
     * The applet's current height.
     */
    var clientHeight = 503

    /**
     * The pitch of the camera in the client's game UI.
     */
    var cameraPitch = 0

    /**
     * The yaw of the camera in the client's game UI.
     */
    var cameraYaw = 0

    /**
     * A flag which indicates that the client will have their incoming packets
     * ([gg.rsmod.game.message.Message]s) logged.
     */
    var logPackets = false

    override val entityType: EntityType = EntityType.CLIENT

    override fun handleLogout() {
        try {
            // N56: the logout save runs even when the logout itself failed (2009scape DisconnectionQueue.kt:70-89:
            // finishClear under a Throwable net, then removePlayer, then the save). It used to be skipped, so a
            // failed logout lost the session's progress on top of leaving the player online.
            try {
                super.handleLogout()
            } finally {
                attr[LAST_LOGOUT_DATE] = System.currentTimeMillis()
                world.getService(PlayerSerializerService::class.java, searchSubclasses = true)?.saveClientData(this)
            }
        } finally {
            // Audit S-03: the account stays claimed until its logout save is on disk, so a new
            // login in the same tick is refused instead of loading the previous save.
            try {
                world.getService(LoginService::class.java)?.sessions?.release(loginUsername)
            } finally {
                if (::loginUsername.isInitialized) {
                    botTelemetry.finish()?.let { BotTelemetryLog.append(loginUsername, it) }
                }
            }
        }
    }

    override fun handleMessages() {
        gameSystem.handleMessages()
    }

    override fun write(vararg messages: Message) {
        messages.forEach { m -> gameSystem.write(m) }
    }

    override fun write(vararg messages: Any) {
        messages.forEach { m -> channel.write(m) }
    }

    override fun channelFlush() {
        gameSystem.flush()
    }

    override fun channelClose() {
        gameSystem.close()
    }

    override fun toString(): String =
        MoreObjects
            .toStringHelper(this)
            .add("login_username", loginUsername)
            .add("username", username)
            .add("channel", channel)
            .toString()

    companion object {
        /**
         * Constructs a [Client] based on the [LoginRequest].
         */
        fun fromRequest(
            world: World,
            request: LoginRequest,
        ): Client {
            val client = Client(request.channel, world)
            client.clientWidth = request.clientWidth
            client.clientHeight = request.clientHeight
            client.loginUsername = request.username
            client.username = request.username
            client.uuid = request.uuid
            client.currentXteaKeys = request.xteaKeys
            client.resizableClient = request.resizableClient
            return client
        }
    }
}
