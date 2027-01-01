package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.mechanics.store.UsefulItems

/* HANDIG-0101: Gertrude's kittens ([Gertrude]). */
on_npc_option(npc = Npcs.GERTRUDE, option = "talk-to") {
    player.queue {
        if (gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, Npcs.GERTRUDE)) return@queue
        chatNpc("Hello, dear. My cat has had kittens again. Would you like one? I ask ${UsefulItems.PET_KITTEN} coins for it.")
        if (options("Yes, please.", "No, thanks.") != 1) return@queue
        val picked = options(*Gertrude.KITTENS.map { it.first }.toTypedArray(), title = "Which colour?")
        val kitten = Gertrude.KITTENS.getOrNull(picked - 1)?.second ?: return@queue
        when (Gertrude.buy(player, kitten)) {
            Gertrude.Result.OK -> chatNpc("Take good care of it.")
            Gertrude.Result.OWNED -> chatNpc("You already have a kitten, dear. Look after that one first.")
            Gertrude.Result.NO_COINS -> chatNpc("You don't have ${UsefulItems.PET_KITTEN} coins with you.")
            Gertrude.Result.NO_SPACE -> player.message("You don't have enough inventory or bank space.")
        }
    }
}
