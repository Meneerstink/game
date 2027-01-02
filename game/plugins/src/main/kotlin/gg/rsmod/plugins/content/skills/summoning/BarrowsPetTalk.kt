package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.filmChat
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother

/**
 * BARROWS-PETS-2512 (owner 2026-12-25: "barrows pets interact sounds interessante dialogen maak ze echt zo goed mogelijk"): what the
 * six Lil' brothers say. Every brother has his own character and his own conversations, picked in turn so none repeats before all
 * have been heard; a wounded brother, one back at the Barrows and one whose owner wears his armour say something about that first.
 *
 * The story is the one of the game's own books (OSRS Wiki, read 2026-12-25: "Crumbling tome", 9 May 2005, and "The Fall of Six"):
 * six farming brothers from a small township in Misthalin, Ahrim the eldest, then Dharok and Guthan; a robed stranger with a raspy
 * whisper who gave them their weapons and armour; the war in Morytania, back to back; wounds that would not close; dead together at
 * a campfire at sunset; six barrows dug in six days; a purple light. The jokes and the conversations themselves are ours.
 */
object BarrowsPetTalk {
    class Line(
        val pet: Boolean,
        val text: String,
        val face: FacialExpression,
    )

    internal fun n(
        text: String,
        face: FacialExpression = FacialExpression.CALM_TALK,
    ) = Line(true, text, face)

    internal fun p(
        text: String,
        face: FacialExpression = FacialExpression.HAPPY_TALKING,
    ) = Line(false, text, face)

    private val ANGRY = FacialExpression.ANGRY
    private val SAD = FacialExpression.SAD
    private val LAUGH = FacialExpression.LAUGH
    private val THINK = FacialExpression.THINK
    private val EVIL = FacialExpression.EVIL
    private val WORRIED = FacialExpression.WORRIED
    private val CONFUSED = FacialExpression.CONFUSED
    private val HAPPY = FacialExpression.HAPPY

    /** Everything one brother can say in a conversation, and his hello; what he shouts above his head is in [BarrowsPetLines]. */
    class Script(
        val chats: List<List<Line>>,
        val hurt: List<Line>,
        val barrows: List<Line>,
        val wearing: List<Line>,
        val stranger: Line,
        val weapon: List<Line>,
        val greets: String,
        /** What he says to the first of [FightingPet.props]; [weapon] is for the last. */
        val prop: List<Line> = SPADE,
        /** Where [barrows] is said, and the start of the names of the armour [wearing] is about. */
        val home: Set<Int> = BARROWS_REGIONS,
        val worn: List<String> = emptyList(),
        /** Asked to stop shouting, and allowed again. */
        val hushed: Line,
        val loud: Line,
    )

    /** The spade every brother remembers: six barrows, and an old man who tells everybody to dig. */
    val SPADE: List<Line> =
        listOf(
            n("Put. The spade. Down.", ANGRY),
            p("It's only a spade."),
            n("That is what the last hundred thousand people said. Right above my head.", WORRIED),
        )

    /** Surface and crypts of the Barrows (map squares 55,51 and 55,151; 63,89 = Verac's and Akrisae's crypt). */
    val BARROWS_REGIONS = setOf(14131, 14231, 16217)

    private val BROTHERS: Map<FightingPet, Script> =
        mapOf(
            Brother.AHRIM to
                Script(
                    chats = listOf(
                        listOf(
                            n("Master, I have prepared a list of your mistakes."),
                            p("How long is it?"),
                            n("I had to start a second book. It has chapters.", ANGRY),
                        ),
                        listOf(
                            p("Why do you keep resigning?"),
                            n("Because it is the only thing in this job I do well.", SAD),
                            p("You always come back."),
                            n("The other job offers were from Guthan. As lunch."),
                        ),
                        listOf(
                            n("I cast Fire Surge now. Forty years of study."),
                            p("Impressive!"),
                            n("I set my own sleeve on fire twice today. Say nothing.", WORRIED),
                        ),
                        listOf(
                            p("Which brother is your favourite?"),
                            n("The quiet one."),
                            p("Which one is that?"),
                            n("We never had one.", SAD),
                        ),
                        listOf(
                            n("I am the eldest. Whatever goes wrong with this family is my fault. Ask any of them."),
                            p("And whose idea was it to accept gifts from a stranger in a robe?"),
                            n("...It was a very well-made staff.", SAD),
                        ),
                        listOf(
                            p("Can you teach me a spell?"),
                            n("Certainly. Step one: die in a foreign land."),
                            p("What's step two?"),
                            n("Most students never ask.", EVIL),
                        ),
                        listOf(
                            n("Did you know we were farmers? Turnips, mostly."),
                            p("From turnips to dark magic. That's quite a career."),
                            n("You have clearly never tried to grow turnips.", LAUGH),
                        ),
                        listOf(
                            n("He whispered, you know. The stranger. As if the night itself were listening.", WORRIED),
                            p("What did he promise you?"),
                            n("That we would never be forgotten."),
                            n("He kept that promise. I should have asked for the small print.", SAD),
                        ),
                        listOf(
                            p("Why are you so small now?"),
                            n("Power is not measured in feet."),
                            p("What is it measured in?"),
                            n("In how many brothers do as you say. So, none.", ANGRY),
                        ),
                        listOf(
                            n("My aura drains the strength from a man's arms."),
                            p("Is that why I never feel like doing the dishes?"),
                            n("No. That is just you.", EVIL),
                        ),
                    ),
                    hurt = listOf(n("My robes are torn, my concentration is gone, and I appear to be leaking.", WORRIED), p("Do you need a rest?"), n("I rested for an entire Age. Finish the fight first.")),
                    barrows = listOf(n("Six mounds. Six days of digging. They gave me the one with the draught.", SAD), p("Would you like to go inside?"), n("And tidy up after a thousand treasure hunters? No, thank you.")),
                    wearing = listOf(n("Those robes suit you. On me they reached the floor."), p("On you a sock would reach the floor."), n("I am going to remember that.", ANGRY)),
                    stranger = n("I don't discuss magic with people who haven't dug me up personally."),
                    weapon = listOf(n("My staff! Give it here."), p("It's three times your size."), n("...Then hold it up and look impressive. For both of us.")),
                    greets = "Stand up straight, brother.",
                    worn = listOf("Ahrim's"),
                    hushed = n("Silence? In THIS family? I accept."),
                    loud = n("Good. I have been saving up complaints."),
                ),
            Brother.DHAROK to
                Script(
                    chats = listOf(
                        listOf(
                            n("MASTER! I FEEL TERRIBLE!", WORRIED),
                            p("Oh no, are you hurt?", WORRIED),
                            n("NO! THAT IS THE PROBLEM!", ANGRY),
                        ),
                        listOf(
                            p("Have you ever tried not getting hit?"),
                            n("ONCE.", ANGRY),
                            p("And?"),
                            n("WORST TUESDAY OF MY LIFE.", SAD),
                        ),
                        listOf(
                            n("I met a healer today!", HAPPY),
                            p("What did you say?"),
                            n("I SAID GOODBYE.", EVIL),
                        ),
                        listOf(
                            p("Could you speak a little softer?"),
                            n("I AM WHISPERING!", ANGRY),
                            p("People in Varrock can hear you."),
                            n("GOOD! TELL THEM I SAID HELLO!", LAUGH),
                        ),
                        listOf(
                            n("Hit me."),
                            p("What?", CONFUSED),
                            n("Hit me! I'm no use to anyone when I'm healthy!", ANGRY),
                        ),
                        listOf(
                            p("Do your brothers admire you?"),
                            n("Everybody admires me. I had the biggest axe."),
                            p("Had?"),
                            n("It is still the biggest axe. I am just standing further away from it.", ANGRY),
                        ),
                        listOf(
                            n("The stranger asked me what I wanted most. I said: to be the greatest warrior alive."),
                            p("And what did he say?"),
                            n("He laughed at the word 'alive'. I thought he had a cough.", SAD),
                        ),
                        listOf(
                            n("You eat too much in a fight. Food is for people who plan to lose slowly."),
                            p("It keeps me from dying."),
                            n("Dying is overrated. I did it once and nobody even clapped.", LAUGH),
                        ),
                        listOf(
                            p("What do you do when you're not fighting?"),
                            n("I think about fighting.", EVIL),
                            p("And when you're not thinking about fighting?"),
                            n("I don't understand the question.", CONFUSED),
                        ),
                        listOf(
                            n("We stood back to back, my brothers and I. Six against thousands."),
                            p("Were you ever afraid?"),
                            n("Once. Torag had been eating onions.", LAUGH),
                        ),
                    ),
                    hurt = listOf(n("Look at me! I'm nearly dead! I feel WONDERFUL!", LAUGH), p("You should really sit down."), n("Sit down? NOW I'm dangerous! Point me at something!", EVIL)),
                    barrows = listOf(n("That one is mine. The biggest.", HAPPY), p("They're all the same size."), n("Mine is the biggest on the INSIDE.", ANGRY)),
                    wearing = listOf(n("My armour! Now all you need is to be almost dead.", HAPPY), p("I'd rather not be."), n("Then why did you put it on?", CONFUSED)),
                    stranger = n("Not my human. Go and be impressive somewhere else.", ANGRY),
                    weapon = listOf(n("Ohhh. Hello, beautiful.", LAUGH), p("I can leave you two alone."), n("Just... let me hold the handle. A bit of the handle.", SAD)),
                    greets = "I could still beat you, brother!",
                    worn = listOf("Dharok's"),
                    hushed = n("...okay.", SAD),
                    loud = n("FINALLY!", LAUGH),
                ),
            Brother.GUTHAN to
                Script(
                    chats = listOf(
                        listOf(
                            n("Master, somebody ate your lunch."),
                            p("Was it you?"),
                            n("I would like to speak to Verac before I answer that.", WORRIED),
                        ),
                        listOf(
                            p("You are a ghost. Where does all the food go?"),
                            n("That is a very personal question.", ANGRY),
                            p("Sorry."),
                            n("...Have you looked in your boots?", WORRIED),
                        ),
                        listOf(
                            n("I invented a new dish. Shark, inside a shark.", HAPPY),
                            p("That is just two sharks."),
                            n("Not for long.", EVIL),
                        ),
                        listOf(
                            p("What would you do with a million coins?"),
                            n("Is that a lot of pies?", THINK),
                            p("A great many pies."),
                            n("Then I would like to change my answer to everything I ever said.", LAUGH),
                        ),
                        listOf(
                            n("I'm hungry."),
                            p("You're dead. You don't need food."),
                            n("I didn't say I needed it. I said I'm hungry.", ANGRY),
                        ),
                        listOf(
                            p("Is it true you heal when you hurt others?"),
                            n("My mother said sharing is caring.", HAPPY),
                            p("I don't think that's what she meant.", WORRIED),
                            n("She never saw me with a spear.", EVIL),
                        ),
                        listOf(
                            n("Do you know what they ate at our last campfire? Stew."),
                            p("That sounds nice."),
                            n("I died before it was ready. I think about that stew every single day.", SAD),
                        ),
                        listOf(
                            p("Why do they call you 'the Infested'?"),
                            n("You sleep in a crypt for an Age and see what moves in."),
                            p("Is anything living in there right now?", WORRIED),
                            n("Only Gerald. He's quiet.", LAUGH),
                        ),
                        listOf(
                            n("Our wounds would not close, at the end. Everyone's but mine.", SAD),
                            p("So why did you die too?"),
                            n("All my brothers were going. I wasn't going to stay behind and do the farm alone.", SAD),
                        ),
                        listOf(
                            n("What's in your backpack?", THINK),
                            p("Nothing. Why?"),
                            n("It smells like shark.", THINK),
                            p("...It's not for you."),
                        ),
                    ),
                    hurt = listOf(n("I need a bite. Just one. Of anybody.", WORRIED), p("Not me."), n("I wasn't going to ask. I was going to surprise you.", EVIL)),
                    barrows = listOf(n("Smell that? Damp earth, old stone, and a hint of rat."), p("Do you miss it?"), n("I miss the rats. They were excellent company, and then lunch.")),
                    wearing = listOf(n("My armour! It patches you up while you fight.", HAPPY), p("I know, it saves me a fortune in food."), n("You could spend that fortune on food for me.", THINK)),
                    stranger = n("Have you got any food? No? Then we have nothing to talk about."),
                    weapon = listOf(n("My warspear! Do you know how many people I had for dinner with that?", HAPPY), p("You mean, invited?", WORRIED), n("...Yes. Invited.", EVIL)),
                    greets = "Brother! Did you bring food?",
                    worn = listOf("Guthan's"),
                    hushed = n("My mouth was full anyway."),
                    loud = n("First: I am hungry."),
                ),
            Brother.KARIL to
                Script(
                    chats = listOf(
                        listOf(
                            p("Karil, there is a bolt in my door."),
                            n("You're welcome.", HAPPY),
                            p("Why is there a bolt in my door?", ANGRY),
                            n("It was open. Now it isn't."),
                        ),
                        listOf(
                            n("I can hit a fly from two hundred paces."),
                            p("Really? Show me!"),
                            n("It moved.", WORRIED),
                            p("You haven't fired yet.", CONFUSED),
                            n("I know. That's how fast it was."),
                        ),
                        listOf(
                            p("What was your best shot ever?"),
                            n("A noob. Moonlight. Three hundred paces.", THINK),
                            p("And you hit him?"),
                            n("I hit the moonlight.", SAD),
                        ),
                        listOf(
                            n("Everyone wants my armour. Nobody asks how I am.", SAD),
                            p("How are you?"),
                            n("Busy."),
                        ),
                        listOf(
                            n("Shh."),
                            p("What is it?"),
                            n("Nothing. I just like it when you're quiet."),
                        ),
                        listOf(
                            p("Why a crossbow?"),
                            n("My brothers ran at the enemy. Screaming. With axes."),
                            n("Somebody had to be the clever one."),
                        ),
                        listOf(
                            n("Four thousand, two hundred and seven."),
                            p("Enemies?"),
                            n("Bolts I never got back.", SAD),
                        ),
                        listOf(
                            n("I saw the stranger's face, you know. Under the hood. I have good eyes.", WORRIED),
                            p("What did he look like?"),
                            n("No eyelids. You never quite get used to being looked at like that.", WORRIED),
                            p("Did you warn the others?"),
                            n("Dharok was already holding the axe. You try getting it back."),
                        ),
                        listOf(
                            p("You don't talk as much as your brothers."),
                            n("There were six of us in one small farmhouse. I used up my words asking for the bread."),
                        ),
                        listOf(
                            n("You drag your left foot when you walk."),
                            p("Do I?", CONFUSED),
                            n("I could hit you from the far side of Morytania with my eyes shut.", EVIL),
                            p("...Thank you?"),
                            n("It was a compliment. More or less.", LAUGH),
                        ),
                    ),
                    hurt = listOf(n("They got close. They are not supposed to get close.", WORRIED), p("I'll keep them away from you."), n("Do that. I'll be behind you. A long way behind you.")),
                    barrows = listOf(n("I counted the footsteps above my crypt. Yours are the loudest."), p("How many people came by?"), n("All of them. And every one of them wanted my skirt.", ANGRY)),
                    wearing = listOf(n("My leathers. Turn around... No. You're wearing it backwards."), p("Am I?", CONFUSED), n("No. But you looked, didn't you?", LAUGH)),
                    stranger = n("I saw you coming a long time ago. I was hoping you would walk past."),
                    weapon = listOf(n("Careful. It pulls slightly to the right."), p("Couldn't you fix that?"), n("I aim slightly to the left.")),
                    greets = "Brother. You're still loud.",
                    worn = listOf("Karil's"),
                    hushed = n("A sniper is always silent. Starting now."),
                    loud = n("I missed that. The talking. Not the target."),
                ),
            Brother.TORAG to
                Script(
                    chats = listOf(
                        listOf(
                            n("Master, can Hammer One sit at the table tonight?"),
                            p("And Hammer Two?"),
                            n("They had a fight. It got loud.", SAD),
                        ),
                        listOf(
                            p("I got your hammers from the chest once."),
                            n("Really?! Were you happy?", LAUGH),
                            p("...Very.", CONFUSED),
                            n("You blinked twice, master. I saw you blink twice.", SAD),
                        ),
                        listOf(
                            n("I wrote a poem. It is called \"Hammers\"."),
                            p("Let me hear it."),
                            n("Hammers, hammers. Hammers, hammers. Hammers."),
                            p("It has a strong ending."),
                            n("Hammer Two wrote the ending.", LAUGH),
                        ),
                        listOf(
                            p("What do you want for your birthday?"),
                            n("A nail."),
                            p("Just one?"),
                            n("I don't want to look greedy.", WORRIED),
                        ),
                        listOf(
                            n("This one is Left. This one is Right."),
                            p("You named your hammers?"),
                            n("Right was named first. Left was very upset about it.", WORRIED),
                        ),
                        listOf(
                            p("What did you do on the farm?"),
                            n("Fence posts."),
                            p("With two hammers?"),
                            n("We had a lot of fence.", LAUGH),
                        ),
                        listOf(
                            n("Ahrim thinks. Dharok shouts. Karil counts. Verac prays to nobody."),
                            p("And you?"),
                            n("I carry them home.", SAD),
                        ),
                        listOf(
                            n("People run from me. Then they get tired. Then I arrive."),
                            p("That's oddly patient of you."),
                            n("Everything stops running in the end.", EVIL),
                        ),
                        listOf(
                            n("They put us under six hills. One each. We always shared a room before that.", SAD),
                            p("Was it lonely?"),
                            n("I knocked on the wall. For a hundred years.", SAD),
                            n("Then somebody knocked back.", HAPPY),
                        ),
                        listOf(
                            p("Is that armour heavy?"),
                            n("Yes."),
                            p("Don't you want to take it off?"),
                            n("Last time I took it off, I was a farmer. This is better for hitting.", THINK),
                        ),
                    ),
                    hurt = listOf(n("There is a dent in me.", WORRIED), p("I can see that. Does it hurt?", WORRIED), n("No. But I liked that part.", SAD)),
                    barrows = listOf(n("Home."), p("Are you happy to be back?"), n("The door is broken again. You people never use the handle.", ANGRY)),
                    wearing = listOf(n("Good armour. Heavy. You're walking wrong.", THINK), p("How should I walk?"), n("Like nobody told you there was a door.", LAUGH)),
                    stranger = n("I don't know you. Left doesn't know you. Right is thinking about it.", THINK),
                    weapon = listOf(n("Left! Right! You're so BIG!", LAUGH), p("Would you like to say something to them?"), n("Be good. Hit hard. I'll visit.", SAD)),
                    greets = "Brother. You look small.",
                    worn = listOf("Torag's"),
                    hushed = n("Can I still whisper to my hammers?", WORRIED),
                    loud = n("Hammer One, Hammer Two! We're allowed again!", LAUGH),
                ),
            Brother.VERAC to
                Script(
                    chats = listOf(
                        listOf(
                            n("The gods and I are not speaking.", ANGRY),
                            p("What happened?"),
                            n("They blocked me. All of them. In one afternoon.", EVIL),
                        ),
                        listOf(
                            p("Can you bless my sword?"),
                            n("Certainly. Hold it still."),
                            p("...You just hit it with a flail.", CONFUSED),
                            n("Amen.", HAPPY),
                        ),
                        listOf(
                            n("I confessed all my sins once."),
                            p("How did it go?"),
                            n("The priest asked for a break. Then for a transfer.", LAUGH),
                        ),
                        listOf(
                            p("What is it like on the other side?"),
                            n("Lovely garden. Terrible queue."),
                            p("Did you get in?"),
                            n("I was asked to leave the queue.", ANGRY),
                        ),
                        listOf(
                            n("Pray all you like. I hit through it."),
                            p("Isn't that rather rude?"),
                            n("Whose god do you see down here complaining?", EVIL),
                        ),
                        listOf(
                            p("Do you believe in anything?"),
                            n("I believe in chain."),
                            n("Chain with a spiked ball at the end of it.", LAUGH),
                        ),
                        listOf(
                            n("They stopped fearing me, near the end. You can see it in their eyes.", THINK),
                            p("That must have hurt."),
                            n("It hurt them more. I had stopped being careful.", EVIL),
                        ),
                        listOf(
                            n("I remember a purple light. It dripped into my grave like wine.", WORRIED),
                            p("What happened then?"),
                            n("I opened my eyes. I had not planned on doing that again.", SAD),
                        ),
                        listOf(
                            p("Nice skirt."),
                            n("It is a plateskirt.", ANGRY),
                            p("It's a very nice plateskirt."),
                            n("...Thank you. Nobody ever says so.", HAPPY),
                        ),
                        listOf(
                            n("I knew a priest who said no blow could reach him while he prayed."),
                            p("And?"),
                            n("He was a very good priest. Terrible judge of distance.", LAUGH),
                        ),
                    ),
                    hurt = listOf(n("I would pray for my wounds, but I have a reputation.", WORRIED), p("I could say a prayer for you."), n("Quietly, then. And don't tell my brothers.")),
                    barrows = listOf(n("Here they laid me down with holy words."), p("Did it help?"), n("I woke up in the middle of a sentence. The rest I made up myself.", LAUGH)),
                    wearing = listOf(n("My armour, and you still hide behind your prayers?"), p("It gives a prayer bonus."), n("I KNOW. It is the great shame of my life.", ANGRY)),
                    stranger = n("Say your prayers. Not because of me. It is just good advice."),
                    weapon = listOf(n("My flail! Swing it. Go on.", HAPPY), p("Here? In front of all these people?", WORRIED), n("ESPECIALLY here.", EVIL)),
                    greets = "Brother! Still cursed, I see.",
                    worn = listOf("Verac's"),
                    hushed = n("A vow of silence. How holy of me."),
                    loud = n("Hallelujah. Where were we?"),
                ),
        )

    /** Of every fighting pet; the unique pets' are in [UniquePetTalk]. */
    val SCRIPTS: Map<FightingPet, Script> by lazy { BROTHERS + UniquePetTalk.SCRIPTS }

    fun scriptOf(pet: FightingPet): Script = SCRIPTS.getValue(pet)

    /** What Examine says (the Upgraded copy examines as its pet). */
    fun examineOf(pet: FightingPet): String = BarrowsPetLines.EXAMINES[pet] ?: UniquePetLines.EXAMINES.getValue(pet)

    /** Below this share of his hitpoints a brother talks (and shouts) about it. */
    const val HURT_PERCENT = 35

    fun hurt(
        current: Int,
        max: Int,
    ): Boolean = max > 0 && current * 100 < max * HURT_PERCENT

    /** The next conversation: in order from a random start, so none repeats before all of them were heard. */
    private val NEXT_CHAT = AttributeKey<Map<FightingPet, Int>>()

    /** What moved a brother to speak of it last (each once until it changes), so the ordinary conversations stay reachable. */
    private val LAST_TOPIC = AttributeKey<String>()

    internal fun wearsArmourOf(
        player: Player,
        brother: FightingPet,
    ): Boolean {
        val his = scriptOf(brother).worn
        if (his.isEmpty()) return false
        val count =
            player.equipment.rawItems.filterNotNull().count { worn ->
                val name = player.world.definitions.getNullable(ItemDef::class.java, worn.id)?.name ?: return@count false
                his.any { name.startsWith(it, ignoreCase = true) }
            }
        // A brother's own set; of a unique pet one piece is enough to notice.
        return count >= if (brother is Brother) 3 else 1
    }

    private fun topic(
        player: Player,
        pet: Npc,
        brother: FightingPet,
    ): Pair<String, List<Line>>? {
        val script = scriptOf(brother)
        return when {
            hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) -> "hurt" to script.hurt
            player.tile.regionId in script.home -> "barrows" to script.barrows
            wearsArmourOf(player, brother) -> "wearing" to script.wearing
            else -> null
        }
    }

    private fun next(
        player: Player,
        pet: Npc,
        brother: FightingPet,
    ): List<Line> {
        val topic = topic(player, pet, brother)
        val key = topic?.let { "$brother:${it.first}" }
        if (topic != null && player.attr[LAST_TOPIC] != key) {
            player.attr[LAST_TOPIC] = key!!
            return topic.second
        }
        if (topic == null) player.attr.remove(LAST_TOPIC)
        val chats = scriptOf(brother).chats
        val seen = player.attr[NEXT_CHAT].orEmpty()
        val index = seen[brother] ?: player.world.random(chats.indices)
        player.attr[NEXT_CHAT] = seen + (brother to (index + 1) % chats.size)
        return chats[index]
    }

    private suspend fun QueueTask.say(
        pet: Npc,
        lines: List<Line>,
    ) {
        for (line in lines) {
            if (line.pet) chatNpc(line.text, npc = pet.id, facialExpression = line.face) else chatPlayer(line.text, facialExpression = line.face)
        }
    }

    /** PRAATFILM-2712: one line of a conversation in a film; it stays until the next ([filmChat]). */
    internal fun sayForFilm(
        player: Player,
        pet: Npc,
        line: Line,
    ) = player.filmChat(line.text, if (line.pet) pet.id else -1, line.face)

    /** Another player's follower; a brother who walks around in a menagerie follows nobody and simply talks. */
    private fun someoneElses(
        player: Player,
        pet: Npc,
    ): Boolean = Pets.current(player) !== pet && player.world.players.any { it !== player && Pets.current(it) === pet }

    /** Talk-to: his voice, then a conversation; somebody else's brother has one line for you. */
    suspend fun QueueTask.talk(
        pet: Npc,
        brother: FightingPet,
    ) {
        PetVoices.play(player, pet)
        if (someoneElses(player, pet)) {
            say(pet, listOf(scriptOf(brother).stranger))
            return
        }
        val quiet = player.attr[QUIET] == true
        val locked = player.attr[BarrowsPets.XP_LOCK] == true
        val auto = player.attr[BarrowsPets.AUTO_SPECIAL] == true
        val menu =
            arrayOf(
                "Talk.", if (quiet) "You may shout again." else "Stop shouting.", if (locked) "Unlock combat experience." else "Lock combat experience.",
                if (auto) "Auto special: on" else "Auto special: off",
            )
        when (options(*menu, title = brother.petName)) {
            1 -> say(pet, next(player, pet, brother))
            2 -> {
                player.attr[QUIET] = !quiet
                say(pet, listOf(if (quiet) p("You may shout again.") else p("Could you stop shouting?"), if (quiet) scriptOf(brother).loud else scriptOf(brother).hushed))
            }
            3 -> {
                player.attr[BarrowsPets.XP_LOCK] = !locked
                messageBox(if (locked) BarrowsPets.XP_UNLOCKED else BarrowsPets.XP_LOCKED)
            }
            4 -> {
                player.attr[BarrowsPets.AUTO_SPECIAL] = !auto
                messageBox(if (auto) BarrowsPets.SPECIAL_ON_CLICK else BarrowsPets.SPECIAL_BY_ITSELF)
            }
        }
    }

    /** One of [FightingPet.props] used on him: a spade or his own weapon for a brother. */
    suspend fun QueueTask.shown(
        pet: Npc,
        brother: FightingPet,
        item: Int,
    ) {
        PetVoices.play(player, pet)
        when {
            someoneElses(player, pet) -> say(pet, listOf(scriptOf(brother).stranger))
            else -> say(pet, if (item == brother.props.last()) scriptOf(brother).weapon else scriptOf(brother).prop)
        }
    }

    // ---- overhead lines ---------------------------------------------------------------------------------------------

    /**
     * What a brother comments on. [urgent]: said at once, even when he spoke a moment ago (his master is dying); the others wait
     * for [mayTalk]. [again]: at least this many cycles before the same moment comes back. [chance]: in percent.
     * [inOrder]: the lines are one story, told from the start in every fight.
     */
    enum class Moment(
        val urgent: Boolean = false,
        val again: Int = 0,
        val chance: Int = 100,
        val inOrder: Boolean = false,
    ) {
        APPEARS(urgent = true),
        PUT_AWAY(urgent = true),
        DEFEATED(urgent = true),
        OWNER_DIES(urgent = true),
        OWNER_DIES_PLAYER(urgent = true),
        OWNER_DIES_WEAK(urgent = true),
        BOTH_LOW(urgent = true, again = 50),
        NO_FOOD(again = 60),
        OWNER_LOW(urgent = true, again = 50, inOrder = true),
        PLAYER_ATTACKS(again = 50),
        KILL_PLAYER,
        SPECIAL,
        SKULL(again = 100),
        GOOD_DROP(again = 10),
        LEVEL(again = 50),
        BOSS(again = 500),
        FIGHTS_PLAYER,
        FIGHTS(chance = 60),
        NPC_ATTACKS(again = 100, chance = 60),
        OWNER_ZERO(again = 12, inOrder = true),
        OWNER_BIG_HIT(again = 40),
        OWNER_HURT(again = 12, inOrder = true),
        OWNER_EATS(again = 12, inOrder = true),
        ENEMY_EATS(again = 40),
        ENEMY_PRAYS(again = 100),
        ENEMY_RUNS(again = 60),
        PET_MISSES(again = 30, chance = 60, inOrder = true),
        EFFECT(again = 60, chance = 60),
        WEAK(again = 60),
        WINS(again = 60, chance = 40),
        TELEPORT(again = 50),
        PRAYER_OUT(again = 100),
        RUN_OUT(again = 300),
        BAD_DROP(again = 200, chance = 40),
        BANK(again = 500, chance = 40),
        AFK(again = 1000),
        SKILL(again = 500),
        CARRY,
        RANDOM,

        /**
         * DUOPETS-2912 (owner 2026-12-29: "de dingen die ze random zeggen boven het hoofd echt super hilarisch als ze in gevecht zijn"): in the middle
         * of a fight, when nothing else was said. Only pets with such jokes have them; looked at every five cycles.
         */
        FIGHT_JOKE(again = 40, chance = 50),
    }

    /** An ordinary line never comes this soon after another one of any kind (15 seconds). */
    const val SHOUT_COOLDOWN = 25

    /**
     * PETS-TIERS-3012 (owner 2026-12-30: "Als ze in gevecht zijn of de owner is in gevecht mogen ze om de 2.5 minuut iets zeggen. als ze niet in gevecht zijn
     * gemiddeld om de 11 minuten"): the cycles between two ordinary lines, jokes and talk with another pet included. The urgent ones do not count.
     */
    const val FIGHT_TALK = 250
    val IDLE_TALK = 900..1300

    /** Of the owner, so that another pet or the same one again is no reason to talk: when the last ordinary line was, and when the next one comes out of a fight. */
    private val TALKED = AttributeKey<Int>()
    private val TALKS_AT = AttributeKey<Int>()

    /** Whether an ordinary line may be said now. */
    fun mayTalk(pet: Npc): Boolean {
        val owner = pet.owner ?: return true
        val now = pet.world.currentCycle
        if (BarrowsPets.fighting(pet) || owner.timers.has(ACTIVE_COMBAT_TIMER)) return owner.attr[TALKED]?.let { now - it >= FIGHT_TALK } != false
        return now >= (owner.attr[TALKS_AT] ?: (now + pet.world.random(IDLE_TALK)).also { owner.attr[TALKS_AT] = it })
    }

    private fun talked(pet: Npc) {
        val owner = pet.owner ?: return
        val now = pet.world.currentCycle
        owner.attr[TALKED] = now
        owner.attr[TALKS_AT] = now + pet.world.random(IDLE_TALK)
    }

    /** Two lines, even urgent ones, never closer than this: the client shows one for 5 cycles. */
    const val SHOUT_READ = 5
    private val LAST_SHOUT = AttributeKey<Int>()
    private val LAST_OF = AttributeKey<Map<Moment, Int>>()
    private val NEXT_LINE = AttributeKey<Map<Moment, Int>>()

    /** What a pet with jokes ([Moment.FIGHT_JOKE]) says about the fight half the time only; the other half is a joke. */
    private val REMARKS = setOf(Moment.OWNER_ZERO, Moment.OWNER_HURT, Moment.OWNER_BIG_HIT, Moment.PET_MISSES, Moment.NPC_ATTACKS)

    /** The owner asked for quiet (Talk-to; owner's plan of 2026-12-26: "stil kunnen zetten"). Kept with the account. */
    val QUIET = AttributeKey<Boolean>(persistenceKey = "barrows_pet_quiet")

    fun linesOf(
        brother: FightingPet,
        moment: Moment,
    ): List<String> = BarrowsPetLines.of(brother).let { if (moment == Moment.FIGHT_JOKE) it[moment].orEmpty() else it.getValue(moment) }

    /** A new fight: the stories told in order start again. */
    fun newFight(pet: Npc) {
        pet.attr[NEXT_LINE] = pet.attr[NEXT_LINE].orEmpty().filterKeys { !it.inOrder }
    }

    /**
     * One overhead line for [moment], unless he was told to be quiet or spoke too recently ([Moment]). [fits] keeps a line out that makes
     * no sense now; [food] fills in {food}.
     */
    fun shout(
        pet: Npc,
        brother: FightingPet,
        moment: Moment,
        food: Int = 0,
        fits: (String) -> Boolean = { true },
    ): Boolean {
        PetFilm.of(pet.owner)?.let { film ->
            pet.forceChat(film.says(moment) ?: return false)
            return true
        }
        if (pet.owner?.attr?.get(QUIET) == true) return false
        val world = pet.world
        val now = world.currentCycle
        val last = pet.attr[LAST_SHOUT]
        val farewell = moment == Moment.APPEARS || moment == Moment.PUT_AWAY || moment == Moment.DEFEATED || moment.name.startsWith("OWNER_DIES")
        if (last != null && !farewell && now - last < (if (moment.urgent) SHOUT_READ else SHOUT_COOLDOWN)) return false
        if (!moment.urgent && !mayTalk(pet)) return false
        val lastOf = pet.attr[LAST_OF].orEmpty()
        // His master almost dead is one thing, however it is said.
        val same = if (moment == Moment.OWNER_LOW || moment == Moment.BOTH_LOW) listOf(Moment.OWNER_LOW, Moment.BOTH_LOW) else listOf(moment)
        if (moment.again > 0 && same.any { last -> lastOf[last]?.let { now - it < moment.again } == true }) return false
        if (moment.chance < 100 && world.random(99) >= moment.chance) return false
        val said = if (moment in REMARKS && linesOf(brother, Moment.FIGHT_JOKE).isNotEmpty() && world.random(1) == 0) Moment.FIGHT_JOKE else moment
        val lines = linesOf(brother, said).filter(fits)
        if (lines.isEmpty()) return false
        val next = pet.attr[NEXT_LINE].orEmpty()
        val index = next[said] ?: if (said.inOrder) 0 else world.random(lines.indices)
        pet.forceChat(lines[index % lines.size].replace("{food}", food.toString()))
        pet.attr[NEXT_LINE] = next + (said to index + 1)
        pet.attr[LAST_SHOUT] = now
        if (!moment.urgent) talked(pet)
        pet.attr[LAST_OF] = lastOf + (moment to now)
        return true
    }

    // ---- brothers meet ----------------------------------------------------------------------------------------------

    /** How often a brother looks around for another player's brother, how near that one must be, and how long until they greet again. */
    const val MEET_EVERY = 25
    const val MEET_RANGE = 5
    const val MEET_COOLDOWN = 500
    private val MET_UNTIL = AttributeKey<Int>()

    /** Two brothers of different players near each other turn to each other and say hello. */
    fun meet(
        player: Player,
        pet: Npc,
        brother: FightingPet,
    ) {
        val world = player.world
        val now = world.currentCycle
        if ((now + pet.index) % MEET_EVERY != 0 || now < (pet.attr[MET_UNTIL] ?: 0) || !BarrowsPets.idle(pet) || !mayTalk(pet)) return
        for (other in world.players.entries) {
            if (other == null || other === player || other.tile.height != pet.tile.height || !other.tile.isWithinRadius(pet.tile, MEET_RANGE * 2)) continue
            val his = Pets.current(other) ?: continue
            val otherBrother = FightingPet.of(his.id) ?: continue
            if (otherBrother == brother || !his.tile.isWithinRadius(pet.tile, MEET_RANGE) || now < (his.attr[MET_UNTIL] ?: 0) || !BarrowsPets.idle(his)) continue
            for ((one, two) in listOf(pet to his, his to pet)) {
                one.facePawn(two)
                one.attr[MET_UNTIL] = now + MEET_COOLDOWN
                talked(one)
            }
            val together = if (brother is Brother) gathering(player, pet) else emptyMap()
            if (together.size >= BarrowsPetLines.FAMILY) {
                together.values.forEach { it.attr[MET_UNTIL] = now + MEET_COOLDOWN }
                converse(BarrowsPetLines.FAMILY_PHOTO.mapNotNull { (who, text) -> together[who]?.let { it to text } })
                return
            }
            val quarrel = BarrowsPetLines.quarrel(brother, otherBrother)
            converse(
                quarrel?.lines?.map { (who, text) -> (if (who == brother) pet else his) to text }
                    ?: listOf(pet to scriptOf(brother).greets, his to scriptOf(otherBrother).greets),
            )
            return
        }
    }

    /** One of each brother out near [pet], himself included, that has nothing better to do. */
    private fun gathering(
        player: Player,
        pet: Npc,
    ): Map<Brother, Npc> {
        val found = linkedMapOf<Brother, Npc>()
        Brother.of(pet.id)?.let { found[it] = pet }
        for (other in player.world.players.entries) {
            if (other == null || other.tile.height != pet.tile.height || !other.tile.isWithinRadius(pet.tile, MEET_RANGE * 2)) continue
            val his = Pets.current(other) ?: continue
            if (his.tile.isWithinRadius(pet.tile, MEET_RANGE) && BarrowsPets.idle(his)) Brother.of(his.id)?.let { found.putIfAbsent(it, his) }
        }
        return found
    }

    /** One line after the other, each long enough to read; ends when a speaker is gone, silenced or in a fight. */
    private fun converse(lines: List<Pair<Npc, String>>) {
        val world = lines.firstOrNull()?.first?.world ?: return
        world.queue {
            for ((who, text) in lines) {
                if (!world.npcs.contains(who) || who.owner?.attr?.get(QUIET) == true || !BarrowsPets.idle(who)) return@queue
                who.forceChat(text)
                who.attr[LAST_SHOUT] = world.currentCycle
                wait(SHOUT_READ)
            }
        }
    }
}
