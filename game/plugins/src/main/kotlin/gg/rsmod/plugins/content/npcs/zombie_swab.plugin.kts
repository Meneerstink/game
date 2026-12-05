package gg.rsmod.plugins.content.npcs

// OSRS cache 2686, DEAL_PIRATE_A..F (619..624); Transcript:Rum Deal, "Intimidating the Zombie swabs".
on_npc_option(Npcs.ZOMBIE_SWAB, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB) }
on_npc_option(Npcs.ZOMBIE_SWAB_2844, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB_2844) }
on_npc_option(Npcs.ZOMBIE_SWAB_2845, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB_2845) }
on_npc_option(Npcs.ZOMBIE_SWAB_2846, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB_2846) }
on_npc_option(Npcs.ZOMBIE_SWAB_2847, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB_2847) }
on_npc_option(Npcs.ZOMBIE_SWAB_2848, "Intimidate") { intimidateSwab(player, Npcs.ZOMBIE_SWAB_2848) }

fun intimidateSwab(player: Player, npc: Int) {
    if (ZombieSwabs.intimidate(player.attr, npc)) {
        player.queue {
            chatNpc(
                "That be the most intimidatin' thing I've ever heard! I'm not messin' with you!",
                npc = npc,
                facialExpression = FacialExpression.AFRAID,
            )
        }
    } else {
        player.message("I don't think he will be causing any more trouble.")
    }
}
