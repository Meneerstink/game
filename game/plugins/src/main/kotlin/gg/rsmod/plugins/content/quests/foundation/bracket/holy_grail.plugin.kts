package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

for (id in listOf(Npcs.MERLIN, Npcs.HIGH_PRIEST, Npcs.FISHERMAN, Npcs.THE_FISHER_KING, Npcs.SIR_PERCIVAL)) {
    on_npc_option(id, "Talk-to") {
        player.queue {
            if (!FoundationQuests.talk(this, id)) {
                when (id) {
                    Npcs.MERLIN -> chatNpc("There is much to learn about magic here.")
                    Npcs.HIGH_PRIEST -> chatNpc("Welcome to the chapel of Entrana.")
                    Npcs.FISHERMAN -> chatNpc("The river has been quiet today.")
                    Npcs.THE_FISHER_KING -> chatNpc("My castle is open to travellers.")
                    else -> chatNpc("Good day to you.")
                }
            }
        }
    }
}

val merlinRoom = SimplePolygonArea(arrayOf(Tile(2765, 3496), Tile(2768, 3505)))
on_enter_simple_polygon_area(merlinRoom) { HolyGrail.revealMerlin(player) }
on_exit_region(HolyGrail.merlinRoom.regionId) { HolyGrail.dismissMerlin(player) }
on_exit_region(HolyGrail.percivalSack.regionId) { HolyGrail.dismissPercival(player) }

for (bounds in listOf(
    arrayOf(Tile(3104, 3357), Tile(3112, 3361)),
    arrayOf(Tile(2759, 4694), Tile(2767, 4698)),
    arrayOf(Tile(2647, 4682), Tile(2651, 4686)),
)) {
    on_enter_simple_polygon_area(SimplePolygonArea(bounds)) { HolyGrail.revealRoomItems(player) }
}
on_login {
    if (merlinRoom.containsTile(player.tile)) HolyGrail.revealMerlin(player)
    HolyGrail.revealRoomItems(player)
}
on_logout {
    HolyGrail.dismissMerlin(player)
    HolyGrail.dismissPercival(player)
}

on_item_option(Items.MAGIC_WHISTLE, "Blow") { HolyGrail.blowWhistle(player) }
on_item_option(Items.MAGIC_GOLD_FEATHER, "Blow-on") { HolyGrail.blowFeather(player) }
on_item_option(Items.GRAIL_BELL, "Ring") { player.queue { HolyGrail.run { ringBell() } } }
on_obj_option(Objs.SACKS, "Prod") { HolyGrail.openSack(player, player.getInteractingGameObj().tile, open = false) }
on_obj_option(Objs.SACKS, "Open") { HolyGrail.openSack(player, player.getInteractingGameObj().tile, open = true) }

on_npc_spawn(Npcs.BLACK_KNIGHT_TITAN) {
    val titan = npc
    titan.hitModifier = { HolyGrail.modifyTitanHit(titan, it) }
}
on_npc_killed { killer, npc ->
    if (npc.id == Npcs.BLACK_KNIGHT_TITAN) HolyGrail.titanDefeated(killer)
}

on_npc_combat(*intArrayOf(Npcs.BLACK_KNIGHT_TITAN)) {
    npc.queue {
        val titan = npc
        var target = titan.getCombatTarget()
        while (target != null && titan.canEngageCombat(target)) {
            titan.facePawn(target)
            if (titan.tile.isWithinRadius(target.tile, 1) && titan.isAttackDelayReady()) {
                titan.prepareAttack(CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.AGGRESSIVE)
                MeleeCombatStrategy.attack(titan, target)
                titan.postAttackLogic(target)
            }
            wait(1)
            target = titan.getCombatTarget()
        }
        titan.resetFacePawn()
        titan.removeCombatTarget()
    }
}
