package gg.rsmod.plugins.content.starter

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.newplayer.NewPlayerConfig

/** New-account rewards whose values are confirmed product requirements. */
object NewPlayerStart {
    fun sendWorldWelcome(player: Player) {
        if (player.attr[NEW_ACCOUNT_ATTR] == true) return
        player.message("Welcome to ${player.world.gameContext.name}.", ChatMessageType.GAME_MESSAGE)
    }

    /**
     * STARTERPACK-OSRS/04 (owner 06-12 klikvraag 'Alleen 50k, zoals OSRS'): 50k (was 1m since 10-10), once per IP address
     * ([StarterCashClaims]); the 100 house tablets are gone. Players who already had it keep what they have.
     */
    const val STARTER_CASH = 50_000

    /** The Deadman starter pack has been handed out (saved so it is only given once). */
    val STARTER_PACK_GIVEN = AttributeKey<Boolean>(persistenceKey = "deadman_starter_pack_given")

    /**
     * Owner 2026-10-08: a new player starts with an empty inventory and gets only the Deadman starter pack (OSRS item 22330,
     * here [NewPlayerConfig.starterChestItem]) on first login.
     */
    fun grantStarterPack(player: Player) {
        DeadmanStarterPack.migrate(player)
        if (player.attr[STARTER_PACK_GIVEN] == true) return
        val result = DeadmanStarterPack.reclaim(player)
        if (result != DeadmanStarterPack.Result.OK && result != DeadmanStarterPack.Result.ALREADY_OWNED) return
        player.attr[STARTER_PACK_GIVEN] = true
        DeadmanStarterPack.grantIntroductionReward(player)
        player.persistNow()
    }

    /** DMM2 V2: wiki equipment only; legacy config cash rows are no longer repeatable pack contents. */
    fun openStarterPack(player: Player) {
        when (DeadmanStarterPack.open(player)) {
            DeadmanStarterPack.Result.NO_SPACE -> player.message("You need 11 free inventory spaces to open this.")
            else -> Unit // NOT_READY deliberately leaves the pack intact until Claude installs the real cache mapping.
        }
    }
}
