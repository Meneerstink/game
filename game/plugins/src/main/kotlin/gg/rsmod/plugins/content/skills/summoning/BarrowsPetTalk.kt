package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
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

    private fun n(
        text: String,
        face: FacialExpression = FacialExpression.CALM_TALK,
    ) = Line(true, text, face)

    private fun p(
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

    /** Everything one brother can say; the overhead lines are short because everyone nearby reads them. */
    class Script(
        val chats: List<List<Line>>,
        val hurt: List<Line>,
        val barrows: List<Line>,
        val wearing: List<Line>,
        val stranger: Line,
        val weapon: List<Line>,
        val appears: List<String>,
        val fights: List<String>,
        val wins: List<String>,
        val weak: String,
        val effect: String,
        val greets: String,
    )

    val SCRIPTS: Map<Brother, Script> =
        mapOf(
            Brother.AHRIM to
                Script(
                    chats = listOf(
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
                            n("He whispered, you know. The stranger. As if the night itself were listening."),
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
                            n("No. That is just you."),
                        ),
                    ),
                    hurt = listOf(n("My robes are torn, my concentration is gone, and I appear to be leaking.", WORRIED), p("Do you need a rest?"), n("I rested for an entire Age. Finish the fight first.")),
                    barrows = listOf(n("Six mounds. Six days of digging. They gave me the one with the draught.", SAD), p("Would you like to go inside?"), n("And tidy up after a thousand treasure hunters? No, thank you.")),
                    wearing = listOf(n("Those robes suit you. On me they reached the floor."), p("On you a sock would reach the floor."), n("I am going to remember that.", ANGRY)),
                    stranger = n("I don't discuss magic with people who haven't dug me up personally."),
                    weapon = listOf(n("My staff! Give it here."), p("It's three times your size."), n("...Then hold it up and look impressive. For both of us.")),
                    appears = listOf("Who opened the lid?", "I was reading."),
                    fights = listOf("Stand back. Further back.", "This will sting."),
                    wins = listOf("Elementary.", "Next."),
                    weak = "My spells... they miss...",
                    effect = "Feel your strength fade.",
                    greets = "Stand up straight, brother.",
                ),
            Brother.DHAROK to
                Script(
                    chats = listOf(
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
                            n("I think about fighting."),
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
                    barrows = listOf(n("That one is mine. The biggest."), p("They're all the same size."), n("Mine is the biggest on the INSIDE.", ANGRY)),
                    wearing = listOf(n("My armour! Now all you need is to be almost dead."), p("I'd rather not be."), n("Then why did you put it on?", CONFUSED)),
                    stranger = n("Not my human. Go and be impressive somewhere else.", ANGRY),
                    weapon = listOf(n("Ohhh. Hello, beautiful.", LAUGH), p("I can leave you two alone."), n("Just... let me hold the handle. A bit of the handle.", SAD)),
                    appears = listOf("Who disturbs my rest?", "WHERE IS MY AXE?"),
                    fights = listOf("ME FIRST!", "Come closer!"),
                    wins = listOf("Too easy!", "Did you see that?"),
                    weak = "NOW I'M ANGRY!",
                    effect = "Harder!",
                    greets = "I could still beat you, brother!",
                ),
            Brother.GUTHAN to
                Script(
                    chats = listOf(
                        listOf(
                            n("I'm hungry."),
                            p("You're dead. You don't need food."),
                            n("I didn't say I needed it. I said I'm hungry.", ANGRY),
                        ),
                        listOf(
                            p("Is it true you heal when you hurt others?"),
                            n("My mother said sharing is caring."),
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
                            n("Our wounds would not close, at the end. Everyone's but mine."),
                            p("So why did you die too?"),
                            n("All my brothers were going. I wasn't going to stay behind and do the farm alone.", SAD),
                        ),
                        listOf(
                            n("What's in your backpack?"),
                            p("Nothing. Why?"),
                            n("It smells like shark.", THINK),
                            p("...It's not for you."),
                        ),
                    ),
                    hurt = listOf(n("I need a bite. Just one. Of anybody.", WORRIED), p("Not me."), n("I wasn't going to ask. I was going to surprise you.", EVIL)),
                    barrows = listOf(n("Smell that? Damp earth, old stone, and a hint of rat."), p("Do you miss it?"), n("I miss the rats. They were excellent company, and then lunch.")),
                    wearing = listOf(n("My armour! It patches you up while you fight."), p("I know, it saves me a fortune in food."), n("You could spend that fortune on food for me.", THINK)),
                    stranger = n("Have you got any food? No? Then we have nothing to talk about."),
                    weapon = listOf(n("My warspear! Do you know how many people I had for dinner with that?"), p("You mean, invited?", WORRIED), n("...Yes. Invited.", EVIL)),
                    appears = listOf("Is it dinner yet?", "Something smells alive."),
                    fights = listOf("Lunch!", "I call the leg!"),
                    wins = listOf("Tasted like chicken.", "Still hungry."),
                    weak = "Need... a bite...",
                    effect = "Mmm. Better.",
                    greets = "Brother! Did you bring food?",
                ),
            Brother.KARIL to
                Script(
                    chats = listOf(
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
                            n("I saw the stranger's face, you know. Under the hood. I have good eyes."),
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
                            n("I could hit you from the far side of Morytania with my eyes shut."),
                            p("...Thank you?"),
                            n("It was a compliment. More or less.", LAUGH),
                        ),
                    ),
                    hurt = listOf(n("They got close. They are not supposed to get close.", WORRIED), p("I'll keep them away from you."), n("Do that. I'll be behind you. A long way behind you.")),
                    barrows = listOf(n("I counted the footsteps above my crypt. Yours are the loudest."), p("How many people came by?"), n("All of them. And every one of them wanted my skirt.", ANGRY)),
                    wearing = listOf(n("My leathers. Turn around... No. You're wearing it backwards."), p("Am I?", CONFUSED), n("No. But you looked, didn't you?", LAUGH)),
                    stranger = n("I saw you coming a long time ago. I was hoping you would walk past."),
                    weapon = listOf(n("Careful. It pulls slightly to the right."), p("Couldn't you fix that?"), n("I aim slightly to the left.")),
                    appears = listOf("Quiet.", "...What?"),
                    fights = listOf("I see it.", "Don't move."),
                    wins = listOf("One bolt too many.", "Hm."),
                    weak = "Too close. Too close!",
                    effect = "Steady your hand. Oh. You can't.",
                    greets = "Brother. You're still loud.",
                ),
            Brother.TORAG to
                Script(
                    chats = listOf(
                        listOf(
                            n("This one is Left. This one is Right."),
                            p("You named your hammers?"),
                            n("Right was named first. Left was very upset about it."),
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
                            n("They put us under six hills. One each. We always shared a room before that."),
                            p("Was it lonely?"),
                            n("I knocked on the wall. For a hundred years."),
                            n("Then somebody knocked back.", FacialExpression.HAPPY),
                        ),
                        listOf(
                            p("Is that armour heavy?"),
                            n("Yes."),
                            p("Don't you want to take it off?"),
                            n("Last time I took it off, I was a farmer. This is better for hitting.", THINK),
                        ),
                    ),
                    hurt = listOf(n("There is a dent in me."), p("I can see that. Does it hurt?", WORRIED), n("No. But I liked that part.", SAD)),
                    barrows = listOf(n("Home."), p("Are you happy to be back?"), n("The door is broken again. You people never use the handle.", ANGRY)),
                    wearing = listOf(n("Good armour. Heavy. You're walking wrong."), p("How should I walk?"), n("Like nobody told you there was a door.", LAUGH)),
                    stranger = n("I don't know you. Left doesn't know you. Right is thinking about it.", THINK),
                    weapon = listOf(n("Left! Right! You're so BIG!", LAUGH), p("Would you like to say something to them?"), n("Be good. Hit hard. I'll visit.", SAD)),
                    appears = listOf("Left. Right. We're up.", "Who knocked?"),
                    fights = listOf("Hold still.", "Left! Right!"),
                    wins = listOf("Flat.", "Good hammers."),
                    weak = "Slowing... down...",
                    effect = "Cracked it.",
                    greets = "Brother. You look small.",
                ),
            Brother.VERAC to
                Script(
                    chats = listOf(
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
                            n("They stopped fearing me, near the end. You can see it in their eyes."),
                            p("That must have hurt."),
                            n("It hurt them more. I had stopped being careful.", EVIL),
                        ),
                        listOf(
                            n("I remember a purple light. It dripped into my grave like wine."),
                            p("What happened then?"),
                            n("I opened my eyes. I had not planned on doing that again.", SAD),
                        ),
                        listOf(
                            p("Nice skirt."),
                            n("It is a plateskirt.", ANGRY),
                            p("It's a very nice plateskirt."),
                            n("...Thank you. Nobody ever says so."),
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
                    weapon = listOf(n("My flail! Swing it. Go on."), p("Here? In front of all these people?", WORRIED), n("ESPECIALLY here.", EVIL)),
                    appears = listOf("Amen. Now, who's first?", "Did somebody pray?"),
                    fights = listOf("Where is your god now?", "Pray!"),
                    wins = listOf("Bless you.", "No one was listening."),
                    weak = "They don't fear me...",
                    effect = "Straight through!",
                    greets = "Brother! Still cursed, I see.",
                ),
        )

    /** The spade every brother remembers: six barrows, and an old man who tells everybody to dig. */
    val SPADE: List<Line> =
        listOf(
            n("Put. The spade. Down.", ANGRY),
            p("It's only a spade."),
            n("That is what the last hundred thousand people said. Right above my head.", WORRIED),
        )

    /** Surface and crypts of the Barrows (map squares 55,51 and 55,151). */
    val BARROWS_REGIONS = setOf(14131, 14231)

    /** Below this share of his hitpoints a brother talks (and shouts) about it. */
    const val HURT_PERCENT = 35

    fun hurt(
        current: Int,
        max: Int,
    ): Boolean = max > 0 && current * 100 < max * HURT_PERCENT

    /** The next conversation: in order from a random start, so none repeats before all of them were heard. */
    private val NEXT_CHAT = AttributeKey<Map<Brother, Int>>()

    /** What moved a brother to speak of it last (each once until it changes), so the ordinary conversations stay reachable. */
    private val LAST_TOPIC = AttributeKey<String>()

    internal fun wearsArmourOf(
        player: Player,
        brother: Brother,
    ): Boolean {
        val name = brother.petName.removePrefix("Lil' ")
        return player.equipment.rawItems.filterNotNull().count { worn ->
            player.world.definitions.getNullable(ItemDef::class.java, worn.id)?.name?.startsWith("$name's") == true
        } >= 3
    }

    private fun topic(
        player: Player,
        pet: Npc,
        brother: Brother,
    ): Pair<String, List<Line>>? {
        val script = SCRIPTS.getValue(brother)
        return when {
            hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) -> "hurt" to script.hurt
            player.tile.regionId in BARROWS_REGIONS -> "barrows" to script.barrows
            wearsArmourOf(player, brother) -> "wearing" to script.wearing
            else -> null
        }
    }

    private fun next(
        player: Player,
        pet: Npc,
        brother: Brother,
    ): List<Line> {
        val topic = topic(player, pet, brother)
        val key = topic?.let { "$brother:${it.first}" }
        if (topic != null && player.attr[LAST_TOPIC] != key) {
            player.attr[LAST_TOPIC] = key!!
            return topic.second
        }
        if (topic == null) player.attr.remove(LAST_TOPIC)
        val chats = SCRIPTS.getValue(brother).chats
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

    /** Another player's follower; a brother who walks around in a menagerie follows nobody and simply talks. */
    private fun someoneElses(
        player: Player,
        pet: Npc,
    ): Boolean = Pets.current(player) !== pet && player.world.players.any { it !== player && Pets.current(it) === pet }

    /** Talk-to: his voice, then a conversation; somebody else's brother has one line for you. */
    suspend fun QueueTask.talk(
        pet: Npc,
        brother: Brother,
    ) {
        PetVoices.play(player, pet)
        if (someoneElses(player, pet)) {
            say(pet, listOf(SCRIPTS.getValue(brother).stranger))
            return
        }
        say(pet, next(player, pet, brother))
    }

    /** A spade or his own weapon used on him. */
    suspend fun QueueTask.shown(
        pet: Npc,
        brother: Brother,
        weapon: Boolean,
    ) {
        PetVoices.play(player, pet)
        when {
            someoneElses(player, pet) -> say(pet, listOf(SCRIPTS.getValue(brother).stranger))
            else -> say(pet, if (weapon) SCRIPTS.getValue(brother).weapon else SPADE)
        }
    }

    // ---- overhead lines ---------------------------------------------------------------------------------------------

    enum class Moment { APPEARS, FIGHTS, WINS, WEAK, EFFECT }

    /** A pet that fights all day must not shout all day: this many cycles between two lines (30 seconds). */
    const val SHOUT_COOLDOWN = 50
    private val QUIET_UNTIL = AttributeKey<Int>()

    fun linesOf(
        brother: Brother,
        moment: Moment,
    ): List<String> =
        SCRIPTS.getValue(brother).let {
            when (moment) {
                Moment.APPEARS -> it.appears
                Moment.FIGHTS -> it.fights
                Moment.WINS -> it.wins
                Moment.WEAK -> listOf(it.weak)
                Moment.EFFECT -> listOf(it.effect)
            }
        }

    /** One overhead line for [moment], unless he spoke less than [SHOUT_COOLDOWN] cycles ago. */
    fun shout(
        pet: Npc,
        brother: Brother,
        moment: Moment,
    ): Boolean {
        val now = pet.world.currentCycle
        if (moment != Moment.APPEARS && now < (pet.attr[QUIET_UNTIL] ?: 0)) return false
        val lines = linesOf(brother, moment)
        pet.forceChat(lines[pet.world.random(lines.indices)])
        pet.attr[QUIET_UNTIL] = now + SHOUT_COOLDOWN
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
        brother: Brother,
    ) {
        val world = player.world
        val now = world.currentCycle
        if ((now + pet.index) % MEET_EVERY != 0 || now < (pet.attr[MET_UNTIL] ?: 0) || !BarrowsPets.idle(pet)) return
        for (other in world.players.entries) {
            if (other == null || other === player || other.tile.height != pet.tile.height || !other.tile.isWithinRadius(pet.tile, MEET_RANGE * 2)) continue
            val his = Pets.current(other) ?: continue
            val otherBrother = Brother.of(his.id) ?: continue
            if (otherBrother == brother || !his.tile.isWithinRadius(pet.tile, MEET_RANGE) || now < (his.attr[MET_UNTIL] ?: 0) || !BarrowsPets.idle(his)) continue
            for ((one, two, who) in listOf(Triple(pet, his, brother), Triple(his, pet, otherBrother))) {
                one.facePawn(two)
                one.forceChat(SCRIPTS.getValue(who).greets)
                one.attr[MET_UNTIL] = now + MEET_COOLDOWN
            }
            return
        }
    }
}
