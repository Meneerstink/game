package gg.rsmod.plugins.content.areas.poh

/** The games room: prize chest and games - see [PohGames]. */

PohGames.PRIZE_CHESTS.keys.forEach { chest ->
    on_item_on_obj(obj = chest, item = Items.COINS_995) {
        PohGames.fillPrize(player, chest)
    }
}

PohGames.StoneKind.values().forEach { kind ->
    set_combat_def(kind.whole) {
        configs {
            attackSpeed = 4
            respawnDelay = 0
        }
        stats {
            hitpoints = kind.hitpoints * 10 // this builder counts in tenths
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        // No sequences of their own: the broken stone is a form, not a death.
        anims {
            death = -1
        }
    }
    on_npc_death(kind.whole) {
        npc.damageMap.getMostDamage()?.let { it as? Player }?.let { PohGames.stoneBroke(it, npc) }
    }
}

PohGames.BalanceKind.values().forEach { kind ->
    set_combat_def(kind.white) {
        configs {
            attackSpeed = 4
            respawnDelay = 0
        }
        stats {
            hitpoints = 1_000
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        // No sequences of their own: the broken stone is a form, not a death.
        anims {
            death = -1
        }
    }
}

PohGames.StoneKind.values().forEach { kind ->
    on_npc_option(npc = kind.whole, option = "hit") {
        player.attack(player.getInteractingNpc())
    }
}

(PohGames.BalanceKind.values().map { it.white } + PohGames.MANNEQUINS.first + PohGames.JESTER_NPC).forEach { id ->
    on_npc_option(npc = id, option = "banish") {
        val npc = player.getInteractingNpc()
        player.queue { PohGames.banish(this, npc) }
    }
}

on_npc_option(npc = PohGames.MANNEQUINS.first, option = "guess-letter") {
    PohGames.guessLetter(player)
}

on_item_option(PohGames.TREASURE_STONE, "feel") {
    PohGames.feel(player)
}

((0..25) + PohGames.GUESS_BUTTON).forEach { component ->
    on_button(PohGames.HANGMAN_SCREEN, component) {
        PohGames.board(player, component)
    }
}
