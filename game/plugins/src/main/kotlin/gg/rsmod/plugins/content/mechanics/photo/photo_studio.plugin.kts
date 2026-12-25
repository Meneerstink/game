package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.message.handler.ClickMapHandler
import gg.rsmod.game.message.handler.OpPlayer2Handler
import gg.rsmod.game.message.handler.OpPlayer8Handler

on_world_init {
    ClickMapHandler.consumeTileClick = PhotoStudio::clickTile
    OpPlayer2Handler.consumePlayerOption = { player, target -> PhotoStudio.clickActor(player, target, attack = true) }
    OpPlayer8Handler.consumePlayerOption = { player, target -> PhotoStudio.clickActor(player, target, attack = false) }
    gg.rsmod.game.message.handler.NpcClickConsumer.consume = { player, npc -> PhotoStudio.clickNpc(player, npc) }
}

on_login {
    PhotoStudio.login(player)
    gg.rsmod.plugins.content.mechanics.moderation.AdminItems.login(player)
}
on_logout { PhotoStudio.logout(player) }
on_timer(PhotoStudio.upkeepTimer) { PhotoStudio.upkeep(player) }
can_attack(PhotoStudio::canAttack)
