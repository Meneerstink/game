package gg.rsmod.plugins.content.areas.alkharid

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*

/** Osman after Prince Ali Rescue: he pays Thieving experience for sq'irk juice (OSRS Wiki "Sorceress's Garden"; words: Void Osman.kt, darkan Osman.kt). */
object SqirkJuiceTrade {
    val EXPERIENCE =
        mapOf(
            Items.WINTER_SQIRKJUICE to 350.0,
            Items.SPRING_SQIRKJUICE to 1350.0,
            Items.AUTUMN_SQIRKJUICE to 2350.0,
            Items.SUMMER_SQIRKJUICE to 3000.0,
        )

    /** Takes all the juice in the backpack; the Thieving experience it is worth. */
    fun handIn(player: Player): Double =
        EXPERIENCE.entries.sumOf { (juice, experience) ->
            val held = player.inventory.getItemCount(juice)
            if (held == 0) 0.0 else player.inventory.remove(juice, held, assureFullRemoval = false).completed * experience
        }

    private val QUESTIONS = listOf(
        "Where do I get sq'irks?",
        "How should I squeeze the fruit?",
        "Is there a reward for getting these sq'irks?",
        "What's so good about sq'irk juice?",
        "I should go.",
    )

    suspend fun talk(it: QueueTask) {
        val player = it.player
        it.chatNpc("Well done. A great rescue. I will remember you if I have anything dangerous to do.")
        if (it.options("I'd like to talk about sq'irks.", "Goodbye.") != 1) return
        if (EXPERIENCE.keys.any { juice -> player.inventory.contains(juice) }) {
            it.chatPlayer("I have some sq'irk juice for you.")
            val experience = handIn(player)
            if (experience > 0) {
                player.addXp(Skills.THIEVING, experience)
                it.messageBox("Osman imparts some Thieving advice to you as a reward for the sq'irk juice.")
                it.chatNpc("Thank you very much. If you get some more sq'irks be sure to come back.")
                it.chatPlayer("I will. It's been a pleasure doing business with you.")
            }
        }
        while (true) {
            val choice = it.options(*QUESTIONS.toTypedArray())
            if (choice !in 1..4) return
            it.chatPlayer(QUESTIONS[choice - 1])
            when (choice) {
                1 -> {
                    it.chatNpc("There is a sorceress near the south eastern edge of Al Kharid who grows them. Once upon a time we considered each other friends.")
                    it.chatPlayer("What happened?")
                    it.chatNpc("We fell out, and now she won't give me any more fruit.")
                    it.chatPlayer("So all I have to do is ask her for some fruit for you?")
                    it.chatNpc("I doubt it will be that easy. She is not renowned for her generosity and is very secretive about her garden's location.")
                }
                2 -> it.chatNpc("Use a pestle and mortar. Make sure you have an empty glass with you to collect the juice.")
                3 -> {
                    it.chatNpc("Of course there is. I'll teach you the art of Thieving for your troubles.")
                    it.chatPlayer("How much training will you give?")
                    it.chatNpc("That depends on the quantity and ripeness of the sq'irks you put into the juice.")
                }
                4 -> it.chatNpc("It is a sweet nectar for a thief or spy. It makes light fingers lighter, fleet feet flightier and comes in four different colours for those who are easily amused.")
            }
        }
    }
}
