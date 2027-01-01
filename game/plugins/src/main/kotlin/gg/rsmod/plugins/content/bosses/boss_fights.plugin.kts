package gg.rsmod.plugins.content.bosses

import gg.rsmod.plugins.content.areas.godwars.GodWarsPrivateChambers
import gg.rsmod.plugins.content.areas.kourend.catacombs.Skotizo
import gg.rsmod.plugins.content.areas.kourend.forthos.Sarachnis
import gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra

/** The shared clock, attack rule and ways out of every private boss room (DONOR-2312-BAZEN-KLEIN, see [BossFights]). */
val bossFightTimer = TimerKey()

// Vorkath's Zombified Spawn: OSRS Wiki infobox "freezeresistance = 100" (read 1-1-2027).
BossIds.npc(8063)?.let { gg.rsmod.plugins.api.ext.FREEZE_RESISTANT_NPCS += it }

// Bork: the same infobox value. All 94 Wiki pages with a freeze resistance were laid next to our monsters on 1-1-2027; he was the only one left.
gg.rsmod.plugins.api.ext.FREEZE_RESISTANT_NPCS += Npcs.BORK

on_world_init {
    world.timers[bossFightTimer] = 1
    world.plugins.bindCanAttack { attacker, target -> BossFights.canAttack(attacker, target) }
}

on_timer(bossFightTimer) {
    BossFights.cycle(world)
    world.timers[bossFightTimer] = 1
}

on_player_death {
    // The Hydra, Skotizo, Sarachnis and a rented God Wars room are outside [BossFights]: their door is a hot floor or a dungeon full of monsters, and a second death
    // there loses what the first one left at the retrieval npc.
    val ownRoom = listOf(AlchemicalHydra.died(player), Skotizo.died(player), Sarachnis.died(player), GodWarsPrivateChambers.died(player)).any { it }
    val died = BossFights.of(player) != null || ownRoom
    BossFights.leave(player, moveOutside = false)
    // SPELER-20261224-34/-36 (owner: "doodgaan bij vorkath spawnde me weer ernaast"): the death action sends a player who dies in an
    // instance to that instance's exit tile, which for a boss room is its door (Zulrah's pier, Ungael beside Vorkath). OSRS: a death
    // at a boss respawns at the respawn point like any other death; the items wait at the retrieval npc.
    if (died) {
        val chosen = player.attr[gg.rsmod.game.model.attr.RESPAWN_TILE_ATTR]?.let { gg.rsmod.game.model.Tile.from30BitHash(it) }
        player.teleportTo(chosen ?: world.gameContext.home.transform(0, -1))
    }
}

on_logout { BossFights.leave(player, moveOutside = false) }

on_login {
    BossFights.recover(player)
    BossRetrieval.holder(player)?.let { player.message(it.reminder) }
}
