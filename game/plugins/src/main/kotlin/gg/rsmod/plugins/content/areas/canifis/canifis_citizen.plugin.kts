package gg.rsmod.plugins.content.areas.canifis

import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.npcs.TranscriptDialogue

val citizens =
    listOf(
        Npcs.EDUARD,
        Npcs.LEV,
        Npcs.YURI,
        Npcs.BORIS,
        Npcs.GEORGY,
        Npcs.JOSEPH,
        Npcs.NIKOLAI,
        Npcs.IMRE,
        Npcs.VERA,
        Npcs.MILLA,
        Npcs.SOFIYA,
        Npcs.IRINA,
        Npcs.SVETLANA,
        Npcs.ZOJA,
        Npcs.YADVIGA,
        Npcs.NIKITA,
        Npcs.LILIYA,
        Npcs.ALEXIS,
        Npcs.KSENIA,
        Npcs.GALINA,
    )

// NPC-PRATEN-FOUT-8: the ten lines of "Transcript:<name>" (one at random); the old copy here never said the tenth.
citizens.forEach { citizen ->
    on_npc_option(citizen, option = "talk-to") {
        if (!player.isAttacking()) {
            player.queue { TranscriptDialogue.play(this, player.getInteractingNpc()) }
        }
    }
}
