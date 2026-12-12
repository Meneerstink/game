package gg.rsmod.game.service.serializer

import de.mkammerer.argon2.Argon2Factory
import gg.rsmod.game.Server
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.FIRST_LOGIN_SETUP
import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.attr.TEAM_TEST_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.service.Service
import gg.rsmod.net.codec.login.LoginRequest
import gg.rsmod.util.ServerProperties

/**
 * A [Service] that is responsible for encoding and decoding player data.
 *
 * @author Tom <rspsmods@gmail.com>
 */
abstract class PlayerSerializerService : Service {
    protected lateinit var startTile: Tile
        private set

    /**
     * Audit S-06: asked before an unknown name becomes a new account; false refuses it. The
     * [gg.rsmod.game.service.login.LoginService] installs its per-IP registration limit here.
     */
    @Volatile
    var registrationGate: (LoginRequest) -> Boolean = { true }

    final override fun init(
        server: Server,
        world: World,
        serviceProperties: ServerProperties,
    ) {
        // R14.5/HOME_DESIGN_2.png: arrival is offset from the exact centre tile (which is
        // inside the covered bank/GE pavilion) toward the south gate, matching the confirmed
        // design's "AANKOMST" marker - never spawning a new player inside/blocking the market
        // structure itself.
        // Ferox: arrival is one tile south of the configured plaza tile (0,-1) - the game
        // module can't depend on the plugins module, so this must stay numerically in sync with
        // HomeLayout.arrival in gg.rsmod.plugins.content.areas.home.HomeLayout.kt.
        startTile = Tile(world.gameContext.home).transform(0, -1)
        initSerializer(server, world, serviceProperties)
    }

    override fun postLoad(
        server: Server,
        world: World,
    ) {
    }

    override fun bindNet(
        server: Server,
        world: World,
    ) {
    }

    override fun terminate(
        server: Server,
        world: World,
    ) {
    }

    fun configureNewPlayer(
        client: Client,
        request: LoginRequest,
    ) {
        client.attr.put(NEW_ACCOUNT_ATTR, true)
        client.attr[FIRST_LOGIN_STAGE] = FIRST_LOGIN_SETUP

        client.passwordHash = Argon2Factory.create().hash(2, 65536, 1, request.password.toCharArray())
        // INTRO-NIEUW/04: placed here, before the first map is sent - a move in a login hook left the client on the old map
        // (black screen, testclient 04-12 18:30).
        client.tile = newPlayerTile ?: startTile
    }

    companion object {
        /**
         * Where a brand-new account is created (INTRO-NIEUW/04, owner 04-12: Lumbridge as in OSRS). Set by the plugins from
         * data/cfg/new_player.yml (first_login) - the game module cannot read the plugins' config; null = the home spawn.
         */
        @Volatile
        var newPlayerTile: Tile? = null
    }

    /**
     * T3: a fresh team test account ([TeamTestAccounts]) - home tile, owner rank, no NEW_ACCOUNT_ATTR (no intro, starter
     * kit or beginner protection, so the accounts can PvP each other at once). The test server never saves it.
     */
    fun configureTeamTestAccount(
        client: Client,
        request: LoginRequest,
    ) {
        client.attr.put(TEAM_TEST_ACCOUNT_ATTR, true)
        client.passwordHash = Argon2Factory.create().hash(2, 65536, 1, request.password.toCharArray())
        client.tile = startTile
        client.privilege = client.world.privileges.get(TeamTestAccounts.PRIVILEGE_ID) ?: client.privilege
    }

    abstract fun initSerializer(
        server: Server,
        world: World,
        serviceProperties: ServerProperties,
    )

    abstract fun loadClientData(
        client: Client,
        request: LoginRequest,
    ): PlayerLoadResult

    abstract fun saveClientData(client: Client): Boolean
}
