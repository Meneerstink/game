package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player

/** The other villagers of Zul-Andra (OSRS transcripts, Wiki). They speak differently once the player has taken the gnome's place. */
object ZulAndraVillagers {
    /** One question of the player and the answer. */
    private class Topic(val question: String, vararg val answer: String, val thanks: String? = null)

    private suspend fun QueueTask.talk(opening: String, vararg topics: Topic, last: String = "I'm off.") {
        chatNpc(opening)
        val choice = options(*topics.map { it.question }.toTypedArray(), last)
        val topic = topics.getOrNull(choice - 1) ?: return if (choice > 0) chatPlayer(last) else Unit
        chatPlayer(topic.question)
        for (line in topic.answer) chatNpc(line)
        topic.thanks?.let { chatPlayer(it) }
    }

    private fun QueueTask.offered() = ZulrahShrine.stage(player) >= ZulrahShrine.ACCEPTED

    suspend fun sacrifice(it: QueueTask) = if (it.offered()) it.talk(
        "The High Priestess says you're to be the sacrifice instead of me. I was so looking forward to meeting Zulrah.",
        Topic("Don't you understand that I've saved your life?",
            "In death, the nutrients of my lowly body were destined to nourish the mighty Zulrah. I would have become one with my god.",
            "Still, it is nice to live a little longer. Thank you for what you have done."),
        Topic("I'm sorry.", "While I am saddened that my destiny has not been fulfilled, it is nice to live a little longer. Thank you for what you have done."),
    ) else it.talk(
        "I am the chosen one. Soon I shall meet Zulrah face-to-face, and my sacrifice shall fulfil the sacred contract that protects our tribe.",
        Topic("Don't you care that you're going to die?", "In death, the nutrients of my lowly body shall nourish the mighty Zulrah. I shall become one with my god."),
        Topic("Can I go and confront Zulrah myself?", "The High Priestess has chosen me. I don't know how she decides these things, but perhaps you should ask her."),
    )

    suspend fun soldier(it: QueueTask) = it.talk(
        "It's not often that we see more humans in this place.",
        Topic("How did you come to be here?",
            "General Hining sent us out in a scouting party. We got separated from the rest, and became completely lost. Soon we ran out of rations.",
            "Eventually we stumbled upon this place. They saw we were starving, and allowed us to eat of their sacred eels if we vowed to serve Zulrah.",
            "Since then, we've settled here. We went back up north once, to see how the king's campaign was going, but they drove us out of the camp, calling us unclean.",
            "It's probably the sacred eels that did it. They change you, you know. Once you've tasted them, you're part of the tribe forever.",
            thanks = "Thanks."),
    )

    suspend fun cheray(it: QueueTask) {
        if (it.offered()) return it.talk(
            "You queue-jumper! My eldest son was chosen as a sacrifice to Zulrah, but now the priests say you're going to sacrifice yourself first.",
            Topic("You're angry that I've saved your son's life?",
                "The sacrifice is the greatest honour to which any of us can aspire! He was so excited to be coming face-to-face with Zulrah, and offering himself on behalf of the tribe.",
                "Also, I won't get the extra large ration of sacred swamp eels if my son doesn't make the sacrifice. Shame on you!", thanks = "I see."),
            Topic("I'm sorry.", "Quite right. Now get on with sacrificing yourself."),
        )
        it.chatNpc("Have you heard? My eldest son has been chosen as a sacrifice to the mighty Zulrah!")
        if (it.options("How do you feel about that?", "I'm off.") != 1) return it.chatPlayer("I'm off.")
        it.chatPlayer("How do you feel about that?")
        it.chatNpc("Oh, it's such an honour. He's so excited to be coming face-to-face with Zulrah, and offering himself on behalf of the tribe.")
        it.talk("Also, when the sacrifice is made, his brother and I will get an extra large ration of the sacred swamp eels that Zul-Onan catches. I can't wait!",
            Topic("Don't you mind that your son will die?",
                "It's the greatest honour to which any of us can aspire! I only hope that the High Priestess will one day choose me.",
                "The extra large ration of sacred swamp eels will be nice too."))
    }

    suspend fun gutusolly(it: QueueTask) = if (it.offered()) it.talk(
        "My brother was chosen as a sacrifice to Zulrah, but now the priests say you're going to sacrifice yourself first. You ruined everything!",
        Topic("You're angry that I've saved your brother's life?",
            "You don't get it, do you? He'd been looking forward to this for ages, and you ruined it. Now we won't even get the extra ration of sacred swamp eels.",
            "I hope Zulrah chews you slowly when you sacrifice yourself."),
        Topic("I'm sorry.", "I hope Zulrah chews you slowly when you sacrifice yourself."),
    ) else it.talk(
        "Have you heard? My brother has been chosen as a sacrifice to the mighty Zulrah!",
        Topic("How do you feel about that?", "I'm jealous! I want to see Zulrah face-to-face too. Maybe next year they'll let me go.",
            "Also, when the sacrifice is made, our mother and I will get an extra large ration of the sacred swamp eels that Zul-Onan catches. I can't wait!"),
    )

    /** OSRS Wiki "Transcript:Zul-Onan": what he says about catching them yourself depends on having offered yourself as a sacrifice. */
    suspend fun onan(it: QueueTask) = it.talk(
        "Shhh! Don't disturb the sacred eels.",
        Topic("Tell me about the sacred eels.",
            "As Zulrah's skin is shed, the scales fall to the bottom of the swamp, where I believe the eels are permitted to consume them. Thus the eels become sacred, dumb though they are.",
            "Then the mighty Zulrah sends the eels to us. Once you eat of them, and absorb their sacred properties yourself, you become part of our tribe forever - no other community will let you in."),
        Topic("Can you give me any eels?",
            "Zul-Cheray and her younger son are due for an extra large ration of eels when her older son is sacrificed, so I can't spare any for you."),
        Topic("Can I catch some eels myself?",
            if (it.offered()) {
                "The mighty Zulrah sends us the eels as part of a sacred contract with our tribe, as the High Priestess told you. Although you are not of our tribe, Zulrah may be willing to grant you eels too. You may try."
            } else {
                "Ignorant tourist! The mighty Zulrah sends us the eels as part of a sacred contract with our tribe - you know nothing of these matters. Ask the High Priestess to educate you about Zulrah first."
            }),
    )

    suspend fun urgish(it: QueueTask) = if (it.offered()) it.chatNpc("Human agreed to sacrifice ${if (it.player.appearance.gender == gg.rsmod.game.model.Gender.MALE) "himself" else "herself"} to mighty Zulrah! We all most grateful.")
    else it.talk("Puny human show respect to Zulrah or I smash you head.",
        Topic("Tell me about Zulrah.", "Zulrah the great god. He mighty. You go see High Priestess, she tell you lots and lots."))

    suspend fun handz(it: QueueTask) = it.talk(
        "If you'd like to see someone fighting Zulrah, feel free to borrow my telescope.",
        Topic("What do you mean?", "Zulrah, the giant snake. Its lair is deep in the swamp, so I've set up a telescope so I can watch people fighting it.", thanks = "Thanks."),
        last = "Thanks.",
    )
}
