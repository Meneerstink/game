package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderMystery.Suspect

/**
 * QUESTS-VOLLEDIG 21: every conversation of Murder Mystery (donor: Darkan quests/murdermystery/dialogues, checked against the OSRS Wiki
 * "Transcript:Murder Mystery" of 25-12-2026). A line is the npc's own, ">" the player's, "#" a message box.
 */
object MurderTalk {
    /** The answers of one of the six Sinclairs; [match] = the thread has the colour of their trousers, null = nobody's business (David). */
    private class Family(
        val greeting: List<String>,
        val responsible: List<String>,
        val where: List<String>,
        val shown: String,
        val match: List<String>,
        val other: List<String>,
        val poison: List<String>,
    )

    private val FAMILY =
        mapOf(
            Suspect.ANNA to Family(
                listOf("Oh really? What do you want to know then?"),
                listOf("It was clearly an intruder.", ">Well, I don't think it was.", "It was one of our lazy servants then."),
                listOf("In the library. No one else was there so you'll just have to take my word for it."),
                "You show Anna the thread from the study.",
                listOf("It's some Green thread. It's not exactly uncommon is it? My trousers are made of the same material."),
                listOf("Not really, no. Thread is fairly common."),
                listOf("That useless Gardener Stanford has let his compost heap fester. It's an eyesore to the garden! So I bought some poison from a travelling salesman so that I could kill off some of the wildlife living in it."),
            ),
            Suspect.BOB to Family(
                listOf("I suppose I had better talk to you then."),
                listOf("I don't really care as long as no one thinks it's me. Maybe it was that strange poison seller who headed towards the seers village."),
                listOf("I was walking by myself in the garden.", ">And can anyone vouch for that?", "No. But I was."),
                "You show him the thread you discovered.",
                listOf("It's some red thread. I suppose you think that's some kind of clue? It looks like the material my trousers are made of."),
                listOf("It's some thread. Great clue. No, really."),
                listOf(
                    "What's it to you anyway?",
                    "If you absolutely must know, we had a problem with the beehive in the garden, and as all of our servants are so pathetically useless, I decided I would deal with it myself. So I did.",
                ),
            ),
            Suspect.CAROL to Family(
                listOf("Well, ask what you want to know then."),
                listOf("I don't know. I think it's very convenient that you have arrived here so soon after it happened. Maybe it was you."),
                listOf("Why? Are you accusing me of something? You seem to have a very high opinion of yourself. I was in my room if you must know, alone."),
                "You show Carol the thread found at the crime scene.",
                listOf("It's some red thread... it kind of looks like the same material as my trousers. But obviously it's not."),
                listOf("It's some thread. Sorry, do you have a point here? Or do you just enjoy wasting peoples time?"),
                listOf("I don't see what on earth it has to do with you, but the drain outside was blocked, and as nobody else here has the intelligence to even unblock a simple drain I felt I had to do it myself."),
            ),
            Suspect.DAVID to Family(
                listOf("And? Make this quick, I have better things to do than be interrogated by halfwits all day."),
                listOf(
                    "I don't really know or care. Frankly, the old man deserved to die.",
                    "There was a suspicious red headed man who came to the house the other day selling poison now I think about it. Last I saw he was headed towards the tavern in the Seers village.",
                ),
                listOf("That is none of your business. Are we finished now, or are you just going to stand there irritating me with your idiotic questions all day?"),
                "You show him the thread you found on the study window.",
                listOf("No. Can I go yet? Your face irritates me."),
                listOf("No. Can I go yet? Your face irritates me."),
                listOf(
                    "There was a nest of spiders upstairs between the two servants' quarters. Obviously I had to kill them before our pathetic servants whined at my father some more.",
                    "Honestly, it's like they expect to be treated like royalty! If I had my way I would fire the whole workshy lot of them!",
                ),
            ),
            Suspect.ELIZABETH to Family(
                listOf("What's so important you need to bother me with then?"),
                listOf("Could have been anyone. The old man was an idiot. He's been asking for it for years."),
                listOf(
                    "I was out.",
                    ">Care to be any more specific?",
                    "Not really. I don't have to justify myself to the likes of you, you know. I know the King personally you know. Now are we finished here?",
                ),
                "You show her the thread from the study window.",
                listOf(
                    "Looks like Blue thread to me. If you can't work that out for yourself I don't hold much hope of you solving this crime.",
                    ">It looks a lot like the material your trousers are made of doesn't it?",
                    "I suppose it does. So what?",
                ),
                listOf("It's some thread. You're not very good at this whole investigation thing are you?"),
                listOf(
                    "There was a nest of mosquitos under the fountain in the garden, which I killed with poison the other day. You can see for yourself if you're capable of managing that, which I somehow doubt.",
                    ">I hate mosquitos!",
                    "Doesn't everyone?",
                ),
            ),
            Suspect.FRANK to Family(
                listOf("Good for you. Now what do you want?", "...And can you spare me any money? I'm a little short..."),
                listOf("I don't know.", "You don't know how long it takes an inheritance to come through do you? I could really use that money pretty soon..."),
                listOf(
                    "I don't know, somewhere around here probably.",
                    "Could you spare me a few coins? I'll be able to pay you double tomorrow it's just there's this poker night tonight in town...",
                ),
                "Frank examines the thread from the crime scene.",
                listOf("It kind of looks like the same material as my trousers are made of... same colour anyway. Think it's worth anything? Can I have it? Or just some money?"),
                listOf("It looks like thread to me, but I'm not exactly an expert. Is it worth something? Can I have it? Actually, can you spare me a few gold?"),
                listOf(
                    "Would you like to buy some? I'm kind of strapped for cash right now, I'll sell it to you cheap, it's hardly been used at all.",
                    "I just used a bit to clean that family crest outside up a bit. Do you think I can get much money for the family crest, actually? It's cleaned up a bit now.",
                ),
            ),
        )

    private class Servant(val responsible: List<String>, val where: List<String>, val noises: List<String>, val poison: List<String>)

    private val SERVANTS =
        mapOf(
            Npcs.DONOVAN_THE_FAMILY_HANDYMAN to Servant(
                listOf(
                    "Oh... I really couldn't say. I wouldn't really want to point any fingers at anybody. If I had to make a guess I'd have to say it was probably Bob though.",
                    "I saw him arguing with Lord Sinclair about some missing silverware from the Kitchen. It was a very heated argument.",
                ),
                listOf("Me? I was sound asleep here in the servants Quarters. It's very hard work as a handyman around here. There's always something to do!"),
                listOf(
                    "Hmmm..... No, I didn't, but I sleep very soundly at night.",
                    ">So you didn't hear any sounds of a struggle or any barking from the guard dog next to his study window?",
                    "Now you mention it, no. It is odd I didn't hear anything like that. But I do sleep very soundly as I said and wouldn't necessarily have heard it if there was any such noise.",
                ),
                listOf(
                    "Well, I do know Frank bought some poison recently to clean the family crest that's outside.",
                    "It's very old and rusty, and I couldn't clean it myself, so he said he would buy some cleaner and clean it himself. He probably just got some from that Poison Salesman who came to the door the other day...",
                    "You'd really have to ask him though.",
                ),
            ),
            Npcs.HOBBES to Servant(
                listOf(
                    "Well, in my considered opinion it must be David. The man is nothing more than a bully. And I happen to know that poor Lord Sinclair and David had a massive argument in the living room about the way he treats the staff, the other day.",
                    "I did not intend to overhear their conversation, but they were shouting so loudly I could not help but overhear it. David definitely used the words 'I am going to kill you!' as well. I think he should be the prime suspect. He has a nasty temper that one.",
                ),
                listOf("I was assisting the cook with the evening meal. I gave Mary His Lordships' dinner, and sent her to take it to him, then heard the scream as she found the body."),
                listOf(
                    "How do you mean 'suspicious'?",
                    ">Any sounds of a struggle with Lord Sinclair?",
                    "No, I definitely didn't hear anything like that.",
                    ">How about the guard dog barking at all?",
                    "You know, now you come to mention it I don't believe I did. I suppose that is proof enough that it could not have been an intruder who is responsible.",
                ),
                listOf(
                    "Well, I do know that Elizabeth was extremely annoyed by the mosquito nest under the fountain in the garden, and was going to do something about it. I suspect any poison she bought would have been enough to get rid of it.",
                    "A good job too, I hate mosquitos.",
                    ">Yeah, so do I.",
                    "You'd really have to ask her though.",
                ),
            ),
            Npcs.LOUISA to Servant(
                listOf(
                    "Elizabeth.",
                    "Her father confronted her about her constant petty thieving, and was devastated to find she had stolen a silver needle which had meant a lot to him.",
                    "You could hear their argument from Lumbridge!",
                ),
                listOf("I was right here with Hobbes and Mary. You can't suspect me surely!"),
                listOf(
                    "Suspicious? What do you mean suspicious?",
                    ">Any sounds of a struggle with an intruder for example?",
                    "No, I'm sure I don't recall any such thing.",
                    ">How about the guard dog barking at an intruder?",
                    "No, I didn't. If you don't have anything else to ask can you go and leave me alone now? I have a lot of cooking to do for this evening.",
                ),
                listOf(
                    "I told Carol to buy some from that strange poison salesman and clean the drains before they began to smell any worse.",
                    "She was the one who blocked them in the first place with a load of beans that she bought for some reason. There were far too many to eat, and they were almost rotten when she bought them anyway! You'd really have to ask her though.",
                ),
            ),
            Npcs.MARY to Servant(
                listOf(
                    "Oh I don't know... Frank was acting kind of funny... After that big argument him and the Lord had the other day by the beehive...",
                    "so I guess maybe him... but it's really scary to think someone here might have been responsible. I actually hope it was a burglar...",
                ),
                listOf(
                    "I was with Hobbes and Louisa in the Kitchen helping to prepare Lord Sinclair's meal, and then when I took it to his study... I saw... oh, it was horrible... he was....",
                    "#She seems to be on the verge of crying. You decide not to push her anymore for details.",
                ),
                listOf(
                    "I don't really remember hearing anything out of the ordinary.",
                    ">No sounds of a struggle then?",
                    "No, I don't remember hearing anything like that.",
                    ">How about the guard dog barking?",
                    "Oh that horrible dog is always barking at nothing but I don't think I did...",
                ),
                listOf(
                    "I overheard Anna saying to Stanford that if he didn't do something about the state of his compost heap, she was going to.",
                    "She really doesn't get on well with Stanford. I really have no idea why. You'd really have to ask her though.",
                ),
            ),
            Npcs.PIERRE to Servant(
                listOf(
                    "Honestly? I think it was Carol.",
                    "I saw her in a huge argument with Lord Sinclair in the library the other day. It was something to do with stolen books. She definitely seemed upset enough to have done it afterwards.",
                ),
                listOf("I was in town at the Inn. When I got back the house was swarming with guards who told me what had happened. Sorry."),
                listOf(
                    "Well, like what?",
                    ">Any sounds of a struggle with Lord Sinclair?",
                    "No, I don't remember hearing anything like that.",
                    ">How about the guard dog barking at all?",
                    "I hear him bark all the time. It's one of his favourite things to do. I can't say I did the night of the murder though as I wasn't close enough to hear either way.",
                ),
                listOf(
                    "Well, I know David said that he was going to do something about the spiders' nest that's between the two servants' quarters upstairs.",
                    "He made a big deal about it to Mary the Maid, calling her useless and incompetent. I felt quite sorry for her actually. You'd really have to ask him though.",
                ),
            ),
            Npcs.STANFORD to Servant(
                listOf(
                    "It was Anna. She is seriously unbalanced. She trashed the garden once then tried to blame it on me! I bet it was her. It's just the kind of thing she'd do!",
                    "She really hates me and was arguing with Lord Sinclair about trashing the garden a few days ago.",
                ),
                listOf("Right here, by my little shed. It's very cosy to sit and think in."),
                listOf(
                    "Not that I remember.",
                    ">So no sounds of a struggle between Lord Sinclair and an intruder?",
                    "Not to the best of my recollection.",
                    ">How about the guard dog barking?",
                    "Not that I can recall.",
                ),
                listOf(
                    "Well, Bob mentioned to me the other day he wanted to get rid of the bees in that hive over there. I think I saw him buying poison from that poison salesman the other day.",
                    "I assume it was to sort out those bees. You'd really have to ask him though.",
                ),
            ),
        )

    /** Everybody in the mansion who can be questioned. */
    val INHABITANTS: Set<Int> = FAMILY.keys.map { it.npc }.toSet() + SERVANTS.keys

    /** What they say to somebody who is not on the case (OSRS transcript, "Before starting"). */
    private val BEFORE =
        mapOf(
            Npcs.HOBBES to "This is private property! Please leave!",
            Npcs.LOUISA to "I'm far too upset to talk to random people right now.",
            Npcs.DONOVAN_THE_FAMILY_HANDYMAN to "I have no interest in talking to gawkers.",
            Npcs.PIERRE to "The guards told me not to talk to anyone.",
            Npcs.STANFORD to "Have you no shame? We are all grieving at the moment.",
        )

    /** Plays [lines] with the npc the player is talking to. */
    suspend fun QueueTask.play(lines: List<String>, face: FacialExpression = FacialExpression.CALM_TALK) {
        for (line in lines) {
            when (line.first()) {
                '>' -> chatPlayer(line.drop(1), facialExpression = FacialExpression.CALM_TALK)
                '#' -> messageBox(line.drop(1))
                else -> chatNpc(line, facialExpression = face)
            }
        }
    }

    /** A menu whose picked option the player says out loud, followed by [answers]' lines; the picked index, or -1. */
    private suspend fun QueueTask.ask(vararg answers: Pair<String, List<String>>, say: Boolean = true): Int {
        val pick = options(*answers.map { it.first }.toTypedArray()) - 1
        val (question, lines) = answers.getOrNull(pick) ?: return -1
        if (say) chatPlayer(question, facialExpression = FacialExpression.CALM_TALK)
        play(lines)
        return pick
    }

    suspend fun QueueTask.inhabitant(npc: Int) {
        chatPlayer("I'm here to help the guards with their investigation.", facialExpression = FacialExpression.CALM_TALK)
        val suspect = Suspect.values().firstOrNull { it.npc == npc }
        val poison = MurderMystery.knowsBuyers(player)
        if (suspect == null) {
            val servant = SERVANTS.getValue(npc)
            play(listOf("How can I help?"))
            ask(
                *listOfNotNull(
                    "Who do you think is responsible?" to servant.responsible,
                    "Where were you at the time of the murder?" to servant.where,
                    "Did you hear any suspicious noises at all?" to servant.noises,
                    ("Do you know why so much poison was bought recently?" to servant.poison).takeIf { poison },
                ).toTypedArray(),
            )
            return
        }
        val family = FAMILY.getValue(suspect)
        play(family.greeting)
        val carried = MurderMystery.THREADS.firstOrNull { player.inventory.contains(it) }
        val asked =
            listOfNotNull(
                "Who do you think was responsible?" to family.responsible,
                "Where were you when the murder happened?" to family.where,
                carried?.let { "Do you recognise this thread?" to listOf("#${family.shown}") + if (it == suspect.thread) family.match else family.other },
                (WHY_POISON to family.poison).takeIf { poison },
            )
        val pick = ask(*asked.toTypedArray())
        if (asked.getOrNull(pick)?.first == WHY_POISON) MurderMystery.heardClaim(player, suspect)
    }

    private const val WHY_POISON = "Why'd you buy poison the other day?"

    /** True when the npc had something to say to a player without the case (before or after it). */
    suspend fun QueueTask.idle(npc: Int): Boolean {
        if (MurderMystery.isFinished(player)) {
            if (npc in SERVANTS) chatNpc("Thank you for all your help in solving the murder.") else play(listOf("Apparently you aren't as stupid as you look."))
            return true
        }
        val line = BEFORE[npc]
        if (line != null) {
            play(listOf(line))
        } else {
            player.message(if (npc in intArrayOf(Suspect.BOB.npc, Suspect.DAVID.npc, Suspect.FRANK.npc)) "He is ignoring you." else "She is ignoring you.")
        }
        return true
    }

    // ------------------------------------------------------------------------------------------------ the Gossip

    private val SONS =
        arrayOf(
            "Tell me about Bob." to listOf(
                "Bob is an odd character indeed... I'm not one to gossip, but I heard Bob is addicted to Tea. He can't make it through the day without having at least 20 cups!",
                "You might not think that's such a big thing, but he has spent thousands of gold to feed his habit!",
                "At one point he stole a lot of silverware from the kitchen and pawned it just so he could afford to buy his daily tea allowance.",
                "If his father ever found out, he would be in so much trouble... he might even get disowned!",
            ),
            "Tell me about David." to listOf(
                "David... oh David... not many people know this, but David really has an anger problem. He's always screaming and shouting at the household servants when he's angry,",
                "and they live in a state of fear, always walking on eggshells around him, but none of them have the courage to talk to his father about his behaviour.",
                "If they did, Lord Sinclair would almost certainly kick him out of the house, as some of the servants have been there longer than he has, and he definitely has no right to treat them like he does... but I'm not one to gossip about people.",
            ),
            "Tell me about Frank." to listOf(
                "I'm not one to talk ill of people behind their back, but Frank is a real piece of work. He is an absolutely terrible gambler... he can't pass 2 dogs in the street without putting a bet on which one will bark first!",
                "He has already squandered all of his allowance, and I heard he had stolen a number of paintings of his father's to sell to try and cover his debts, but he still owes a lot of people a lot of money.",
                "If his father ever found out, he would stop his income, and then he would be in serious trouble!",
            ),
        )

    private val DAUGHTERS =
        arrayOf(
            "Tell me about Anna." to listOf(
                "Anna... ah yes... Anna has 2 great loves: sewing and gardening. But one thing she has kept secret is that she once had an affair with Stanford the gardener,",
                "and tried to get him fired when they broke up, by killing all of the flowers in the garden. If her father ever found out she had done that he would be so furious he would probably disown her.",
            ),
            "Tell me about Carol." to listOf(
                "Oh Carol... she is such a fool. You didn't hear this from me, but I heard a while ago she was conned out of a lot of money by a travelling salesman who sold her a box full of beans by telling her they were magic. But they weren't.",
                "She sold some rare books from the library to cover her debts, but her father would be incredibly annoyed if he ever found out - he might even throw her out of the house!",
            ),
            "Tell me about Elizabeth." to listOf(
                "Elizabeth? Elizabeth has a strange problem... She cannot help herself, but is always stealing small objects - it's pretty sad that she is rich enough to afford to buy things, but would rather steal them instead.",
                "Now, I don't want to spread stories, but I heard she even stole a silver needle from her father that had great sentimental value for him. He was devastated when it was lost, and cried for a week thinking he had lost it!",
                "If he ever found out that it was her who had stolen it he would go absolutely mental, maybe even disowning her!",
            ),
        )

    /** The Gossip's hints ("I am so confused about who did it"), one at random. */
    private val HINTS =
        listOf(
            listOf(
                "I don't know how much help this is to you but my dad was in the guard once, and he told me that the marks on your hands are totally unique. He called them 'finger prints'.",
                "He said you can find them on any shiny metallic surface by using a fine powder to mark out where the marks are, and then using some sticky paper to lift the print from the object.",
                "I bet if you could find a way to get everyone's 'finger prints' you could solve the crime pretty easily!",
            ),
            listOf(
                "My father used to be in the guard. He always wrote himself notes on a piece of paper so he could keep track of information easily.",
                "Maybe you should try that? Don't forget to thank me if I help you solve the case!",
            ),
            listOf("Well, I don't know how much help this is, but I heard that their guard dog will bark loudly at anyone it doesn't recognise. Maybe you should find out if anyone heard anything suspicious?"),
            listOf("Well, I don't know if it's related, but I heard from that Poison Salesman in town that he sold some poison to one of the Sinclair family the other day. I don't think he has any stock left now though..."),
            listOf("Well, this might be of some help to you. My father was in the guards when he was younger, and he always said that there isn't a crime that can't be solved through careful examination of the crime scene and all surrounding areas."),
        )

    suspend fun QueueTask.gossip() {
        play(listOf(">I'm investigating the murder up at the Sinclair place.", "Murder is it? Well, I'm not really surprised..."))
        val pick =
            ask(
                "What can you tell me about the Sinclairs?" to listOf("Well, what do you want to know?"),
                "Who do you think was responsible?" to listOf(
                    "Well, I guess it could have been an intruder, but with that big guard dog of theirs I seriously doubt it. I suspect it was someone closer to home...",
                    "Especially as I heard that the poison salesman in the Seers' village made a big sale to one of the family the other day.",
                ),
                "I think the butler did it." to listOf("And I think you've been reading too many cheap detective novels. Hobbes is kind of uptight, but his loyalty to old Lord Sinclair is beyond question."),
                "I am so confused about who did it." to listOf(">Think you could give me any hints?") + HINTS.random(),
            )
        if (pick != 0) return
        when (
            ask(
                "Tell me about Lord Sinclair." to listOf(
                    "Old Lord Sinclair was a great man with a lot of respect in these parts. More than his worthless children have anyway.",
                    ">His children? They have something to gain by his death?",
                    "Yes. You could say that. Not that I'm one to gossip.",
                ),
                "Why do the Sinclairs live so far from town?" to listOf(
                    "Well, they used to live in the big castle, but old Lord Sinclair gave it up so that those strange knights could live there instead. So the king built him a new house to the North.",
                    "It's more cramped than his old place, but he seemed to like it. His children were furious at him for doing it though!",
                ),
                "What can you tell me about his sons?" to listOf("His sons eh? They all have their own skeletons in their cupboards. You'll have to be more specific. Who are you interested in exactly?"),
                "What can you tell me about his daughters?" to listOf("His daughters eh? They're all nasty pieces of work. Which of them specifically did you want to know about?"),
            )
        ) {
            2 -> ask(*SONS)
            3 -> ask(*DAUGHTERS)
        }
    }

    // ------------------------------------------------------------------------------------------------ the Poison Salesman

    suspend fun QueueTask.salesman() {
        play(
            listOf(
                ">I'm investigating the murder at the Sinclair house.",
                "There was a murder at the Sinclair House??? That's terrible! And I was only there the other day too! They bought the last of my Patented Multi Purpose Poison!",
            ),
        )
        val pot = player.inventory.contains(Items.PUNGENT_POT)
        while (true) {
            val answers =
                listOfNotNull(
                    "Patented Multi Purpose Poison?" to listOf(
                        "Aaaaah... a miracle of modern apothecaries! This exclusive concoction has been tested on all known forms of life and been proven to kill them all in varying dilutions from cockroaches to king dragons!",
                        "So incredibly versatile, it can be used as pest control, a cleansing agent, drain cleaner, metal polish and washes whiter than white, all with our uniquely fragrant concoction that is immediately recognisable across the land as",
                        "Peter Potter's Patented Poison potion!!!",
                        "#The salesman stops for breath.",
                        "I'd love to sell you some but I've sold out recently. That's just how good it is! Three hundred and twenty eight people in this area alone cannot be wrong! Nine out of Ten poisoners prefer it in controlled tests!",
                        "Can I help you with anything else? Perhaps I can take your name and add it to our mailing list of poison users? We will only send you information related to the use of poison and other Peter Potter Products!",
                        ">Uh... no, it's ok. Really.",
                    ),
                    WHO_BOUGHT to listOf(
                        "Well, Peter Potter's Patented Multi Purpose Poison is a product of such obvious quality that I am glad to say I managed to sell a bottle to each of the Sinclairs!",
                        "Anna, Bob, Carol, David, Elizabeth and Frank all bought a bottle! In fact they bought the last of my supplies!",
                        "Maybe I can take your name and address and I will personally come and visit you when stocks return?",
                        ">Uh... no, it's ok.",
                    ),
                    "Can I buy some Poison?" to listOf(
                        "I'm afraid I am totally out of stock at the moment after my successful trip to the Sinclairs' House the other day.",
                        "But don't worry! Our factories are working overtime to produce Peter Potter's Patented Multi Purpose Poison! Possibly the finest multi purpose poison and cleaner yet available to the general market.",
                        "And its unique fragrance makes it the number one choice for cleaners and exterminators the whole country over!",
                    ),
                    ("I have this pot I found at the murder scene..." to listOf(
                        "#You show the poison salesman the pot you found at the murder scene with the unusual smell.",
                        "Hmmm... yes, that smells exactly like my Patented Multi Purpose Poison, but I don't see how it could be. It quite clearly says on the label of all bottles 'Not to be taken internally - EXTREMELY POISONOUS'.",
                        ">Perhaps someone else put it in his wine?",
                        "Yes... I suppose that could have happened...",
                    )).takeIf { pot },
                )
            val pick = ask(*answers.toTypedArray())
            if (pick < 0) return
            if (answers[pick].first == WHO_BOUGHT) {
                MurderMystery.heardBuyers(player)
                return
            }
        }
    }

    private const val WHO_BOUGHT = "Who did you sell Poison to at the house?"

    // ------------------------------------------------------------------------------------------------ the guard

    private const val HELP = "Look around and investigate who might be responsible. The Sarge said every murder leaves clues to who done it, but frankly we're out of our depth here."

    suspend fun QueueTask.guardIntro(): Boolean {
        chatPlayer("What's going on here?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Oh, it's terrible! Lord Sinclair has been murdered and we don't have any clues as to who or why. We're totally baffled!", facialExpression = FacialExpression.SAD)
        play(listOf("If you can help us we will be very grateful."))
        if (options("Yes.", "No.", title = "Start the Murder Mystery quest?") != 1) {
            chatPlayer("You should do your own dirty work.", facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Get lost then, this is private property! ...Unless you'd like to be taken in for questioning yourself?", facialExpression = FacialExpression.ANGRY)
            return false
        }
        chatPlayer("Sure, I'll help!")
        chatNpc("Thanks a lot!")
        play(listOf(">What should I be doing to help?", HELP))
        return true
    }

    /** The guard while the case is open; true when all the evidence was handed over. */
    suspend fun QueueTask.guard(): Boolean {
        val pick =
            ask(
                "What should I be doing to help again?" to listOf(HELP),
                "How did Lord Sinclair die?" to listOf(
                    "Well, it's all very mysterious. Mary, the maid, found the body in the study next to his bedroom on the east wing of the ground floor.",
                    "The door was found locked from the inside, and he seemed to have been stabbed, but there was an odd smell in the room. Frankly, I'm stumped.",
                ),
                "I know who did it!" to emptyList(),
            )
        if (pick != 2) return false
        val thread = MurderMystery.hasThread(player)
        val poison = MurderMystery.foundPoisonLie(player)
        val prints = player.inventory.contains(Items.KILLERS_PRINT)
        if (thread && poison && prints) return conclusive()
        if (thread || poison || prints) partial(thread, poison, prints) else accuse()
        return false
    }

    private suspend fun QueueTask.partial(thread: Boolean, poison: Boolean, prints: Boolean) {
        val culprit = MurderMystery.culprit(player)
        val proofs =
            listOfNotNull(
                ("I have proof that it wasn't any of the servants." to listOf(
                    ">All the servants dress in black so it couldn't have been one of them.",
                    "That's some good work there. I guess it wasn't a servant. You still haven't proved who did do it though.",
                )).takeIf { thread },
                ("I have proof one of the family lied about the poison." to listOf(
                    ">I have proof that ${culprit.label} is lying about the poison.",
                    "Oh really? How did you get that?",
                    "#You tell the guard about the ${culprit.place}.",
                    "Hmm. That's some good detective work there. We need more evidence before we can close the case though. Keep up the good work!",
                )).takeIf { poison },
                ("I have the finger prints of the culprit." to listOf(
                    ">I have ${culprit.label}'s finger prints here. You can see for yourself they match the finger prints on the murder weapon exactly.",
                    "#You show the guard the finger prints evidence.",
                    "... I'm impressed. How on earth did you think of something like that? I've never heard of such a technique for finding criminals before!",
                    "This will come in very handy in the future but we can't arrest someone on just this. I'm afraid you'll still need to find more evidence before we can close this case completely.",
                )).takeIf { prints },
            )
        // OSRS: with only one piece of evidence the conversation goes straight to it.
        val single = proofs.singleOrNull()
        if (single == null) {
            ask(*proofs.toTypedArray())
        } else {
            play(listOf(">${single.first}") + single.second)
        }
    }

    private suspend fun QueueTask.conclusive(): Boolean {
        val culprit = MurderMystery.culprit(player)
        val name = culprit.label
        val him = if (culprit.woman) "her" else "him"
        play(
            listOf(
                ">I have conclusive proof who the killer was.",
                "You do? That's excellent work. Let's hear it then.",
                ">I don't think it was an intruder, and I don't think Lord Sinclair was killed by being stabbed.",
                "Hmmm? Really? Why not?",
                ">Nobody heard the guard dog barking, which it would have if it had been an intruder who was responsible.",
                ">Nobody heard any signs of a struggle either. I think the knife was there to throw suspicion away from the real culprit.",
                "Yes, that makes sense. But who did do it then?",
                "#You prove to the guard the thread matches $name's clothes.",
                "Yes, I'd have to agree with that... but we need more evidence!",
                "#You prove to the guard $name did not use poison on the ${culprit.place}.",
                "Excellent work - have you considered a career as a detective? But I'm afraid it's still not quite enough...",
                "#You match $name's finger prints with those on the dagger found in the body of Lord Sinclair.",
                "Yes. There's no doubt about it. It must have been $name who killed ${if (culprit.woman) "her" else "his"} father. All of the guards must congratulate you on your excellent work in helping us to solve this case.",
                "We don't have many murders here in Gielinor and I'm afraid we wouldn't have been able to solve it by ourselves. We will hold $him here under house arrest until such time as we bring $him to trial.",
                "You have our gratitude, and I'm sure the rest of the family's as well, in helping to apprehend the murderer. I'll just take the evidence from you now.",
                "#You hand over all the evidence.",
            ),
        )
        chatNpc("Please accept this reward from the family!")
        // The conversation suspends: the evidence has to be in the pack still.
        return MurderMystery.solved(player)
    }

    private val WOMEN = arrayOf("It was SO obviously Louisa the cook.", "It MUST have been Mary the maid.")
    private val MEN =
        arrayOf(
            "It can ONLY be Donovan the handyman.",
            "Pierre the dog handler. No question.",
            "Hobbes the butler. The butler ALWAYS did it.",
            "You MUST know it was Stanford The Gardener...",
        )
    private val DAUGHTERS_ACCUSED = arrayOf("I KNOW it was Anna.", "I am SO sure it was Carol.", "I'll bet you ANYTHING it was Elizabeth.")
    private val SONS_ACCUSED = arrayOf("I'm certain it was Bob.", "It was David. No doubt about it.", "If it wasn't Frank I'll eat my shoes!")

    /** "Really? That was quick work! Who?" - without a shred of evidence. */
    private suspend fun QueueTask.accuse() {
        play(listOf("Really? That was quick work! Who?"))
        val which = listOf("Oh really? Which one?")
        val pick =
            ask(
                "It was an intruder!" to listOf(
                    "That's what we were thinking too. That someone broke in to steal something, was discovered by Lord Sinclair, stabbed him and ran.",
                    "It's odd that apparently nothing was stolen though... Find out something has been stolen, and the case is closed, but the murdered man was a friend of the King, and it's more than my job's worth not to investigate fully.",
                ),
                "The butler did it!" to listOf(
                    "I hope you have proof to that effect. We have to arrest someone for this and it seems to me that only the actual murderer would gain by falsely accusing someone.",
                    "Although having said that the butler is kind of shifty looking...",
                ),
                "It was one of the servants!" to which,
                "It was one of his family!" to which,
            )
        if (pick < 2) return
        val sex = ask("It was one of the women..." to which, "It was one of the men..." to which)
        val names = when {
            sex < 0 -> return
            pick == 2 -> if (sex == 0) WOMEN else MEN
            else -> if (sex == 0) DAUGHTERS_ACCUSED else SONS_ACCUSED
        }
        if (options(*names) < 1) return
        play(
            listOf(
                "#You tell the guard who you suspect of the crime.",
                "Great work. Show me the evidence, and we'll take them to the dungeons.",
                "You DO have evidence of their crime, right?",
                ">Uh....",
                "Tch. You wouldn't last a day in the guards with sloppy thinking like that. Come see me when you have some proof of your accusations.",
            ),
        )
    }

    suspend fun QueueTask.guardAfter() {
        chatNpc("Excellent work on solving the murder! All of the guards I know are very impressed, and don't worry, we have the murderer under guard until they can be taken to trial.")
        play(listOf(">Is there anything else I can do?", "No, your work here is done."))
    }
}
