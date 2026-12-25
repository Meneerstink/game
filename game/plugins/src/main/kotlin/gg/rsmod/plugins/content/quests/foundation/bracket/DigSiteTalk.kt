package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.digsite.Panning
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.pick
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.play
import gg.rsmod.plugins.content.quests.foundation.bracket.TheDigSite.Student

/**
 * QUESTS-VOLLEDIG 11: every conversation of The Dig Site (donors: Darkan quests/dig_site/dialogue and 2009scape misthalin/digsite; the right exam answers
 * as RuneLite's OSRS Quest Helper has them). Line marks: see [GrandTreeTalk.play].
 */
object DigSiteTalk {
    private const val EXAMINER = Npcs.EXAMINER
    private const val CURATOR = Npcs.CURATOR_HAIG_HALEN
    private const val EXPERT = Npcs.ARCHAEOLOGICAL_EXPERT
    private const val WORKMAN = Npcs.DIGSITE_WORKMAN
    private const val DOUG = Npcs.DOUG_DEEPING
    private const val GUIDE = Npcs.PANNING_GUIDE

    private fun QueueTask.owns(item: Int) = Possessions.owns(player, setOf(item))

    // ------------------------------------------------------------------------------------------------ the examiners

    suspend fun QueueTask.examinerIntro(): Boolean {
        play(
            EXAMINER,
            ">Hello.",
            "Ah hello there! I am the resident lecturer on antiquities and artefacts. I also set the Earth Sciences exams.",
            ">Earth Sciences?",
            "That is right dear, the world of Gielinor holds many wonders beneath its surface. Students come to me to take exams so that they may join in on the archaeological dig going on just north of here.",
            ">So if they don't pass the exams they can't dig at all?",
            "That's right! We have to make sure that students know enough to be able to dig safely and not damage the artefacts.",
        )
        if (pick("Can I take an exam?", "Interesting...") != 1) {
            play(EXAMINER, "You could gain much with an understanding of the world below.")
            return false
        }
        if (options("Yes.", "No.", title = "Start The Dig Site quest?") != 1) return false
        play(EXAMINER, "You can if you get this letter stamped by the Curator of Varrock's museum.")
        TheDigSite.give(player, Items.UNSTAMPED_LETTER)
        play(
            EXAMINER,
            ">Why's that then?",
            "Because he is a very knowledgeable man and employs our archaeological expert. I'm sure he knows a lot about your exploits and can judge whether you'd make a good archaeologist or not.",
            "Besides, the museum contributes funds to the dig.",
            ">But why are you writing the letter? Shouldn't he?",
            "He's also a very busy man, so I write the letters and he just stamps them if he approves.",
            ">Oh, I see. I'll ask him if he'll approve me, and bring my stamped letter back here. Thanks.",
        )
        return true
    }

    /** An examiner on a step that is not hers: the letter that has not come back yet, or a lost trowel. */
    suspend fun QueueTask.examinerWaits(stage: Int) {
        if (stage == TheDigSite.LETTER) return examinerWantsLetter()
        if (owns(Items.TROWEL)) return play(EXAMINER, "Well, what are you doing here? Get digging!")
        lostTrowel()
    }

    private suspend fun QueueTask.examinerWantsLetter() {
        play(EXAMINER, ">Hello.", "Hello again.", "I am still waiting for your letter of recommendation.")
        if (pick("I have lost the letter you gave me.", "Alright I'll try and get it.") != 1) {
            return play(EXAMINER, "I am sure you won't get any problems. Speak to the Curator of Varrock's museum.")
        }
        when {
            player.inventory.contains(Items.UNSTAMPED_LETTER) -> play(EXAMINER, "Oh now come on. You have it with you!")
            owns(Items.UNSTAMPED_LETTER) -> play(EXAMINER, "You already have the letter in your bank.")
            else -> {
                play(EXAMINER, "That was foolish. Take this one and don't lose it!")
                TheDigSite.give(player, Items.UNSTAMPED_LETTER)
            }
        }
    }

    private suspend fun QueueTask.lostTrowel() {
        play(EXAMINER, ">I have lost my trowel.")
        if (owns(Items.TROWEL)) return play(EXAMINER, "Really? Look in your backpack and make sure first.")
        play(EXAMINER, "Deary me. That was a good one as well. It's a good job I have another. Here you go...")
        TheDigSite.give(player, Items.TROWEL)
    }

    suspend fun QueueTask.examinerAfter() {
        play(EXAMINER, "Hello there! My colleague tells me you helped to uncover a hidden altar to the god Zaros.", "A great scholar and archaeologist indeed! Good health and prosperity to you.")
        if (pick("Thanks.", "I have lost my trowel.", said = mapOf("Thanks." to "Thanks!"), silent = "I have lost my trowel.") == 2) lostTrowel()
    }

    /** Stage RETURN: the letter, and the first exam in the same breath; true when only the letter was accepted. */
    suspend fun QueueTask.examinerLetter(): Boolean {
        if (!player.inventory.contains(Items.SEALED_LETTER)) {
            play(EXAMINER, ">Hello.", "Hello again.", "I am still waiting for your letter of recommendation. The Curator of Varrock's museum has to stamp it.")
            return false
        }
        play(EXAMINER, ">Hello.", "Hello again.", ">Here is the stamped letter you asked for.")
        if (!player.inventory.remove(Items.SEALED_LETTER).hasSucceeded()) return false
        play(EXAMINER, "Good, good. We will begin the exam...")
        if (!TheDigSite.complete(player, TheDigSite.RETURN)) return false
        if (exam(1)) TheDigSite.complete(player, TheDigSite.EXAM_1)
        return false
    }

    /** Stages EXAM_1..EXAM_3. */
    suspend fun QueueTask.examinerExam(level: Int): Boolean {
        play(EXAMINER, ">Hello.")
        if (level == 1) {
            play(EXAMINER, "Hello again. Are you ready for another shot at the exam?")
            when (pick("Yes, I certainly am.", "No, not at the moment.")) {
                1 -> Unit
                2 -> return false.also { play(EXAMINER, "Okay, take your time if you wish.") }
                else -> return false
            }
            return exam(1)
        }
        play(EXAMINER, if (level == 2) "Hello again." else "Ah, hello again.")
        val ready = if (level == 2) "I am ready for the next exam." else "I am ready for the last exam..."
        when (pick(ready, "I am stuck on a question.", "Sorry, I didn't mean to disturb you.", "I have lost my trowel.", silent = "I have lost my trowel.")) {
            1 -> return exam(level)
            2 -> play(EXAMINER, "Well, well, have you not been doing any studies? I am not giving you the answers, talk to the other students and remember the answers.")
            3 -> play(EXAMINER, "Oh, no problem at all.")
            4 -> lostTrowel()
        }
        return false
    }

    /**
     * One question: [options] with the right answer on [right]. As in the donors the right answer only stands in the list when [student] told it;
     * else [instead] takes its place.
     */
    class Question(val text: String, val student: Student, val right: Int, val instead: String, vararg val options: String)

    val EXAMS: Map<Int, List<Question>> =
        mapOf(
            1 to
                listOf(
                    Question(
                        "Question 1 - Earth Sciences overview. Can you tell me what Earth Sciences is?",
                        Student.GREEN, 0, "The study of gardening, planting and fruiting vegetation.",
                        "The study of the earth, its contents and history.", "The study of planets and the history of worlds.", "The combination of archaeology and vegetarianism.",
                    ),
                    Question(
                        "Earth Sciences level 1, question 2 - Eligibility. Can you tell me which people are allowed to use the digsite?",
                        Student.ORANGE, 2, "Magic users, miners and their escorts.",
                        "Professors, students and workmen only.", "Local residents, contractors and small pink fish.", "All that have passed the appropriate Earth Sciences exam.",
                    ),
                    Question(
                        "Earth Sciences level 1, question 3 - Health and safety. Can you tell me the proper safety points when working on a digsite?",
                        Student.PURPLE, 1, "Heat-resistant clothing to be worn at all times.",
                        "Rubber chickens to be worn on the head at all times.", "Gloves and boots to be worn at all times; proper tools must be used.", "Protective clothing to be worn; tools kept away from site.",
                    ),
                ),
            2 to
                listOf(
                    Question(
                        "Question 1 - Sample transportation. Can you tell me how we transport samples?",
                        Student.ORANGE, 2, "Samples cut and cleaned before transportation.",
                        "Samples ground and suspended in an acid solution.", "Samples to be given to the melon-collecting monkey.", "Samples taken in rough form; kept only in sealed containers.",
                    ),
                    Question(
                        "Earth Sciences level 2, question 2 - Handling of finds. What is the proper way to handle finds?",
                        Student.PURPLE, 0, "Finds must not be handled by anyone.",
                        "Finds must be carefully handled, and gloves worn.", "Finds to be given to the site workmen.", "Drop them on the floor and jump on them.",
                    ),
                    Question(
                        "Earth Sciences level 2, question 3 - Rock pick usage. Can you tell me the proper use for a rock pick?",
                        Student.GREEN, 1, "Strike rock repeatedly until powdered.",
                        "Rock pick must be used flat and with strong force.", "Always handle with care; strike cleanly on its cleaving point.", "Protective clothing to be worn; tools kept away from site.",
                    ),
                ),
            3 to
                listOf(
                    Question(
                        "Question 1 - Sample preparation. Can you tell me how we prepare samples?",
                        Student.PURPLE, 0, "Samples may be mixed together safely.",
                        "Samples cleaned, and carried only in specimen jars.", "Sample types catalogued and carried by hand only.", "Samples to be spread thickly with mashed banana.",
                    ),
                    Question(
                        "Earth Sciences level 3, question 2 - Specimen brush use. What is the proper way to use a specimen brush?",
                        Student.GREEN, 0, "Brush quickly using a wet brush.",
                        "Brush carefully and slowly using short strokes.", "Dipped in glue and stuck to a sheep's back.", "Brush quickly and with force.",
                    ),
                    Question(
                        "Earth Sciences level 3, question 3 - Advanced techniques. Can you describe the technique for handling bones?",
                        Student.ORANGE, 2, "Bones must not be taken from the site.",
                        "Feed to hungry dogs.", "Bones to be ground and tested for mineral content.", "Handle bones very carefully and keep them away from other samples.",
                    ),
                ),
        )

    /** The answers on the screen for a player who did ([known]) or did not hear the right one. */
    fun answers(question: Question, known: Boolean): List<String> = question.options.mapIndexed { index, text -> if (index == question.right && !known) question.instead else text }

    /** Takes the exam; true when every answer is right. */
    private suspend fun QueueTask.exam(level: Int): Boolean {
        play(
            EXAMINER,
            when (level) {
                1 -> "Okay, we will start with the first exam: Earth Sciences level 1 - Beginner."
                2 -> "Okay, this is the next part of the Earth Sciences exam: Earth Sciences level 2 - Intermediate."
                else -> "Attention, this is the final part of the Earth Sciences exam: Earth Sciences level 3 - Advanced."
            },
        )
        var correct = 0
        EXAMS.getValue(level).forEachIndexed { index, question ->
            if (index > 0) play(EXAMINER, "Okay, next question...")
            play(EXAMINER, question.text)
            val known = TheDigSite.learned(player, question.student, level)
            if (pick(*answers(question, known).toTypedArray()) - 1 == question.right && known) correct++
        }
        play(EXAMINER, if (level == 3) "Okay, that concludes the level 3 Earth Sciences exam." else "Okay, that covers the level $level Earth Sciences exam.")
        play(EXAMINER, listOf("Let's see how you did...", "Let me add up your total...", "Let me add up the results...")[level - 1])
        if (correct < 3) {
            failed(level, correct)
            return false
        }
        passed(level)
        return true
    }

    private suspend fun QueueTask.failed(level: Int, correct: Int) {
        when (level * 10 + correct) {
            10 -> play(
                EXAMINER,
                "!Oh dear me! This is appalling, none correct at all! I suggest you go and study properly.",
                ">Oh dear...",
                "Why don't you use the resources here? There are books and the researchers... and you could even ask other students who are also studying for these exams.",
            )
            11 -> play(EXAMINER, "You got one question correct. Better luck next time.", ">Oh bother!", "Do some more research. I'm sure other students could help you out.")
            12 -> play(EXAMINER, "You got two questions correct. Not bad, just a little more revision needed.", ">Oh well...")
            20 -> play(EXAMINER, "!No, no, no! This will not do. They are all wrong. Start again!", ">Oh no!", "More studying for you, my ${if (player.appearance.gender.isMale()) "boy" else "girl"}.")
            21 -> play(EXAMINER, "You got one question correct. At least it's a start.", ">Oh well...", "Get out and explore the site, talk to people and learn!")
            22 -> play(EXAMINER, "You got two questions correct. Not too bad, but you can do better...", ">Nearly got it.")
            30 -> play(EXAMINER, "!I cannot believe this! Absolutely none right at all. I doubt you did any research before you took this exam...", ">Ah... Yes... Erm.... I think I had better go and revise first!")
            31 -> play(EXAMINER, "You got one question correct. Try harder!", ">Oh bother!")
            else -> play(EXAMINER, "You got two questions correct. A little more study and you will pass it.", ">I'm nearly there...")
        }
    }

    private suspend fun QueueTask.passed(level: Int) {
        val certificate = TheDigSite.CERTIFICATES[level - 1]
        when (level) {
            1 -> {
                play(EXAMINER, "You got all the questions correct. Well done!", ">Hey! Excellent!")
                TheDigSite.give(player, Items.TROWEL)
                TheDigSite.give(player, certificate)
                play(EXAMINER, "You have now passed the Earth Sciences level 1 general exam. Here is your certificate to prove it. You also get a decent trowel to dig with. Of course, you'll want to get studying for your next exam now!")
            }
            2 -> {
                play(EXAMINER, "You got all the questions correct, well done!", ">Great, I'm getting good at this.")
                TheDigSite.give(player, certificate)
                play(EXAMINER, "You have now passed the Earth Sciences level 2 intermediate exam. Here is your certificate. Of course, you'll want to get studying for your next exam now!")
            }
            else -> {
                play(EXAMINER, "You got all the questions correct, well done!", ">Hooray!")
                TheDigSite.give(player, certificate)
                play(
                    EXAMINER,
                    "Congratulations! You have now passed the Earth Sciences level 3 exam. Here is your level 3 certificate.",
                    ">I can dig wherever I want now!",
                    "Perhaps you should use your newfound skills to find an artefact on the digsite that will impress the archaeological expert.",
                )
            }
        }
        showCertificate(certificate)
    }

    private val CERTIFICATE_WINDOWS = mapOf(Items.LEVEL_1_CERTIFICATE to 440, Items.LEVEL_2_CERTIFICATE to 441, Items.LEVEL_3_CERTIFICATE to 444)

    fun QueueTask.showCertificate(item: Int) {
        val window = CERTIFICATE_WINDOWS[item] ?: return
        player.openInterface(window, InterfaceDestination.MAIN_SCREEN)
        player.setComponentText(interfaceId = window, component = 5, text = player.username)
    }

    // ------------------------------------------------------------------------------------------------ the curator

    suspend fun QueueTask.curatorStamp(): Boolean {
        if (!player.inventory.contains(Items.UNSTAMPED_LETTER)) {
            play(CURATOR, "Welcome to the museum of Varrock.", ">I was supposed to have a letter from an examiner at the Digsite. I'll be back when I have it.")
            return false
        }
        play(
            CURATOR,
            ">I've been given this letter by an examiner at the Dig Site. Can you stamp this for me?",
            "What have we here? A letter of recommendation indeed...",
            "The letter here says your name is ${player.username}. Well, ${player.username}, you appear to be fit for the task to me, and I like your proactive approach.",
            "Run this letter back to the Examiner to begin your adventure into the world of Earth Sciences. Enjoy your studies, Student!",
        )
        if (!player.inventory.remove(Items.UNSTAMPED_LETTER).hasSucceeded()) return false
        TheDigSite.give(player, Items.SEALED_LETTER)
        play(CURATOR, "There you go, good luck student... Be sure to come back and show me your certificates. I would like to see how you get on.", ">Okay, I will. Thanks, see you later.")
        return true
    }

    suspend fun QueueTask.curatorAgain() {
        if (owns(Items.SEALED_LETTER)) {
            return play(CURATOR, "I see you still have that letter I stamped for you. Why don't you run it back to an examiner at the Exam Centre?")
        }
        play(CURATOR, ">I seem to have lost the letter of recommendation that you stamped for me.", "Yes, I saw you drop it as you walked off last time. Here it is.")
        TheDigSite.give(player, Items.SEALED_LETTER)
        play(CURATOR, ">Thanks!")
    }

    /** Showing the certificates; the third one earns a snack. */
    suspend fun QueueTask.curatorCertificates() {
        when (TheDigSite.CERTIFICATES.firstOrNull { player.inventory.contains(it) }) {
            Items.LEVEL_1_CERTIFICATE -> {
                play(CURATOR, ">Look what I have been awarded.", "Well that's great, well done. I'll take that for safekeeping; come and tell me when you are the next level.")
                player.inventory.remove(Items.LEVEL_1_CERTIFICATE)
            }
            Items.LEVEL_2_CERTIFICATE -> {
                play(CURATOR, ">Look, I am level 2 now...", "Excellent work! I'll take that for safekeeping. Remember to come and see me when you have graduated.")
                player.inventory.remove(Items.LEVEL_2_CERTIFICATE)
            }
            Items.LEVEL_3_CERTIFICATE -> {
                play(CURATOR, ">Look at this certificate, curator...", "Well, well - a level 3 graduate! I'll keep your certificate safe for you. I feel I must reward you for your work...", "What would you prefer: something to eat or drink?")
                val (line, snack) =
                    when (pick("Something to eat please.", "Something to drink please.")) {
                        1 -> "Very good! Come and eat this cake I baked!" to Items.CHOCOLATE_CAKE
                        2 -> "Very well! Come and drink this cocktail!" to Items.FRUIT_BLAST
                        else -> return
                    }
                play(CURATOR, line)
                if (player.inventory.remove(Items.LEVEL_3_CERTIFICATE).hasSucceeded()) TheDigSite.give(player, snack)
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the students

    suspend fun QueueTask.student(student: Student, stage: Int) {
        when {
            stage < TheDigSite.EXAM_1 -> studentIdle(student)
            stage == TheDigSite.EXAM_1 && !TheDigSite.learned(player, student, 1) -> studentLost(student)
            stage <= TheDigSite.EXAM_3 -> {
                val exam = TheDigSite.examOf(stage)
                if (exam == 3 && student == Student.PURPLE && !TheDigSite.learned(player, student, 3)) return studentOpal()
                studentAnswer(student, exam)
            }
            else -> play(student.npc, "Oh, hi again. News of your find has spread fast; you are quite famous around here now.")
        }
    }

    suspend fun QueueTask.studentIdle(student: Student) =
        when (student) {
            Student.GREEN -> play(student.npc, ">Hello there.", "Oh, hi. I'm studying hard for an exam.", ">What exam is that?", "It's the Earth Sciences exam.", ">Interesting....")
            Student.PURPLE -> play(student.npc, ">Hello there.", "Hi there. I'm studying for the Earth Sciences exam.", ">Interesting... This exam seems to be a popular one!")
            Student.ORANGE -> play(student.npc, ">Hello there.", "Hello there. As you can see, I am a student.", ">What are you doing here?", "I'm studying for the Earth Sciences exam.", ">Interesting... Perhaps I should study for it as well.")
        }

    /** What this student knows about [exam] (OSRS wording). */
    private fun answer(student: Student, exam: Int): String =
        when (student) {
            Student.GREEN ->
                listOf(
                    "The study of Earth Sciences is: The study of the earth, its contents and history.",
                    "Correct rock pick usage: Always handle with care; strike the rock cleanly on its cleaving point.",
                    "Specimen brush use: Brush carefully and slowly using short strokes.",
                )
            Student.ORANGE ->
                listOf(
                    "The people eligible to use the digsite are: All that have passed the appropriate Earth Sciences exam.",
                    "Correct sample transportation: Samples taken in rough form; kept only in sealed containers.",
                    "The proper technique for handling bones is: Handle bones carefully and keep them away from other samples.",
                )
            Student.PURPLE ->
                listOf(
                    "The proper health and safety points are: Leather gloves and boots to be worn at all times; proper tools must be used.",
                    "Finds handling: Finds must be carefully handled, and gloves worn.",
                    "Sample preparation: Samples cleaned, and carried only in specimen jars.",
                )
        }[exam - 1]

    private suspend fun QueueTask.studentAnswer(student: Student, exam: Int) {
        when (student) {
            Student.GREEN -> play(student.npc, ">Hello there.", "How's it going?", ">I need more help with the exam.", "Well, okay, this is what I have learned since I last spoke to you...", answer(student, exam), ">Okay, I'll remember that. Thanks for all your help.")
            Student.ORANGE -> play(student.npc, ">Hello there.", "How's it going?", ">There are more exam questions I'm stuck on.", "Hey, I'll tell you what I've learned. That may help.", answer(student, exam), ">Thanks for the information.")
            Student.PURPLE -> play(student.npc, ">Hello there.", "How's it going?", ">I am stuck on some more exam questions.", "Okay, I'll tell you my latest notes...", answer(student, exam), ">Great, thanks for your advice.")
        }
        TheDigSite.learn(player, student, exam)
    }

    /** The first exam: each student wants his lost thing back before he helps. */
    private suspend fun QueueTask.studentLost(student: Student) {
        val npc = student.npc
        if (!TheDigSite.asked(player, student)) {
            play(npc, ">Hello there. Can you help me with the Earth Sciences exams at all?")
            when (student) {
                Student.GREEN -> play(
                    npc, "Well... Maybe I will if you help me with something.", ">What's that?", "I have lost my recent good find.", ">What does it look like?", "Err... Like an animal skull!",
                    ">Well, that's not too helpful, there are lots of those around here. Can you remember where you last had it?", "It was around here for sure. Maybe one of the workmen picked it up?", ">Okay, I'll have a look for you.",
                )
                Student.PURPLE -> play(
                    npc, "I can if you help me...", ">How can I do that?", "I have lost my teddy bear. He was my lucky mascot.", ">Do you know where you dropped him?",
                    "Well, I was doing a lot of walking that day... Oh yes, that's right - a few of us were studying that funny looking relic in the centre of the campus. Maybe I lost my lucky mascot around there, perhaps in a bush?",
                    ">Leave it to me, I'll find it.", "Oh, great! Thanks!",
                )
                Student.ORANGE -> play(
                    npc, "I can't do anything unless I find my special cup.", ">Your what?", "My special cup. I won it for a particularly good find last month.", ">Oh, right. So if I find it, you'll help me?", "I sure will!",
                    ">Any ideas where it may be?", "All I remember is that I was working near the panning area when I lost it.", ">Okay, I'll see what I can do.", "Yeah, maybe the panning guide saw it? I hope I didn't lose it in the water!",
                )
            }
            return TheDigSite.ask(player, student)
        }
        val found = player.inventory.contains(student.lost)
        when (student) {
            Student.GREEN -> play(npc, ">Hello there. How's the study going?", "Very well, thanks. Have you found my animal skull yet?")
            Student.PURPLE -> play(npc, ">Hello there. How's the study going?", "Very well thanks. Have you found my lucky mascot yet?")
            Student.ORANGE -> play(npc, ">Hello there. How's the study going?", "I'm getting there. Have you found my special cup yet?")
        }
        if (!found || !player.inventory.remove(student.lost).hasSucceeded()) {
            play(npc, ">No, sorry, not yet.")
            return when (student) {
                Student.GREEN -> play(npc, "Oh well, I am sure it's been picked up. Couldn't you try looking through some pockets?")
                Student.PURPLE -> play(npc, "I'm sure it's just outside the site somewhere...")
                Student.ORANGE -> play(npc, "Oh dear, I hope it didn't fall into the river. I might never find it again.")
            }
        }
        when (student) {
            Student.GREEN -> play(npc, "Oh wow! You've found it! Thank you so much. I'll be glad to tell you what I know about the exam.")
            Student.PURPLE -> play(npc, ">Guess what I found.", "Hey! My lucky mascot! Thanks ever so much. Let me help you with those questions now.")
            Student.ORANGE -> play(npc, ">Look what I found!", "Excellent! I'm so happy. Let me now help you with your exams...")
        }
        play(npc, answer(student, 1), ">Great, thanks for your advice.")
        TheDigSite.learn(player, student, 1)
    }

    private suspend fun QueueTask.studentOpal() {
        val npc = Student.PURPLE.npc
        play(npc, ">Hello there.")
        if (!TheDigSite.opalAsked(player)) {
            play(
                npc, "What, you want more help?", ">Err... Yes please!", "Well... it's going to cost you...", ">Oh, well how much?",
                "I'll tell you what I would like: a precious stone. I don't find many of them. My favourite are opals; they are beautiful. Just like me! Tee hee hee!",
                ">Err... OK I'll see what I can do, but I'm not sure where I'd get one.", "Well, I have seen people get them from panning occasionally.", ">OK, I'll see what I can turn up for you.",
            )
            return TheDigSite.askOpal(player)
        }
        play(npc, "Oh, hi again. Did you bring me the opal?")
        val opal = listOf(Items.UNCUT_OPAL, Items.OPAL).firstOrNull { player.inventory.contains(it) }
        if (opal == null) {
            return play(npc, ">I haven't found one yet.", "Oh, well, tell me when you do. Remember that they can be found around the site; perhaps try panning the river.")
        }
        play(npc, ">Would an opal look like this by any chance?")
        if (!player.inventory.remove(opal).hasSucceeded()) return
        play(npc, "Wow, great, you've found one. This will look beautiful set in my necklace. Thanks for that; now I'll tell you what I know...", answer(Student.PURPLE, 3), ">Great, thanks for your advice.")
        TheDigSite.learn(player, Student.PURPLE, 3)
    }

    // ------------------------------------------------------------------------------------------------ the expert

    suspend fun QueueTask.expert() {
        play(
            EXPERT,
            ">Hello. Who are you?",
            "Good day to you. My name is Terry Balando, I am an expert archaeologist. I am employed by Varrock Museum to oversee all finds at this site. Anything you find must be reported to me.",
            ">Oh, okay. If I find anything of interest I will bring it here.",
            "Can I help you at all?",
        )
        val lost = TheDigSite.stageOf(player) == TheDigSite.INVITATION && !owns(Items.INVITATION_LETTER)
        val first = if (lost) "I lost the letter you gave me." else "I have something I need checking out."
        when (pick(first, "No thanks.", "Can you tell me anything about the digsite?", "Can you tell me more about the tools an archaeologist uses?")) {
            1 ->
                if (lost) {
                    play(EXPERT, "Luckily I have another here for you. Make sure you don't lose it this time.")
                    TheDigSite.give(player, Items.INVITATION_LETTER)
                    play(EXPERT, ">Thank you - I will try not to lose it again!")
                } else {
                    play(EXPERT, "Okay, give it to me and I'll have a look for you.")
                }
            2 -> play(EXPERT, "Good, let me know if you find anything unusual.")
            3 -> play(
                EXPERT,
                "Yes, indeed! I am studying the lives of the settlers. During the end of the Third Age, there used to be a great city at the site. Its inhabitants were humans, supporters of the god Saradomin.",
                "It's not recorded what happened to the community here. I suspect nobody has lived here for over a millennium!",
            )
            4 -> play(
                EXPERT,
                "Of course! Let's see now... Trowels are vital for fine digging work, so you can be careful to not damage or disturb any artefacts. Rock picks are for splitting rocks or scraping away soil.",
                ">What about specimen jars and brushes?",
                "Those are essential for carefully cleaning and storing smaller samples.",
                ">Where can I get any of these things?",
                "Well, we've come into a bit more funding of late, so there should be a stock of each of them in the Exam Centre's tools cupboard. We also hand out relevant tools as students complete each level of their Earth Sciences exams.",
                ">Ah, okay, thanks.",
            )
        }
    }

    suspend fun QueueTask.expertTalisman(): Boolean {
        if (!player.inventory.contains(Items.ANCIENT_TALISMAN)) return false.also { expert() }
        play(
            EXPERT,
            "Unusual... This object doesn't appear right...",
            "Hmmm...",
            "I wonder... Let me check my guide... Could it be? Surely not!",
            "From the markings on it, it seems to be a ceremonial ornament to a god named...",
            "...Zaros? I haven't heard much about him before. This is a great discovery; we know very little of the ancient gods that people worshipped.",
            "There is some strange writing embossed upon it - it says, 'Zaros will return and wreak his vengeance upon Zamorak the pretender.'",
            "I wonder what it means by that. Some silly superstition, probably.",
            "Still, I wonder what this is doing around here. I'll tell you what; as you have found this, I will allow you to use the private dig shafts.",
            "You obviously have a keen eye. Take this letter and give it to one of the workmen, and they will allow you to use them.",
        )
        if (!player.inventory.remove(Items.ANCIENT_TALISMAN).hasSucceeded()) return false
        TheDigSite.give(player, Items.INVITATION_LETTER)
        itemMessageBox("The expert hands you a letter.", Items.INVITATION_LETTER)
        return true
    }

    suspend fun QueueTask.expertTablet(): Boolean {
        if (!player.inventory.contains(Items.STONE_TABLET)) return false.also { expert() }
        play(
            EXPERT,
            ">I found this in a hidden cavern beneath the site.",
            "Incredible!",
            ">There is an altar down there. The place is crawling with skeletons!",
            "Yuck! This is an amazing discovery! All this while we were convinced that no other race had lived here.",
            "It seems the followers of Saradomin have tried to cover up the evidence of this Zaros altar. This whole city must have been built over it!",
            "Thanks for your help; your sharp eyes have spotted what many have missed. Here, take this gold as your reward.",
        )
        if (!player.inventory.remove(Items.STONE_TABLET).hasSucceeded()) return false
        itemMessageBox("The expert gives you two gold bars as payment.", Items.GOLD_BAR)
        return true
    }

    /** What the expert says about a find; the item stays with the player. */
    private val VERDICTS: Map<Int, List<String>> =
        mapOf(
            Items.NITROGLYCERIN to
                listOf(">Can you tell me any more about this?", "Nitroglycerin! This is a dangerous substance. This is normally mixed with other chemicals to produce a potent compound.", "Be sure not to drop it! That stuff is highly volatile..."),
            Items.NEEDLE to listOf(">I found a needle.", "Hmm, yes; I wondered why this race were so well dressed! It looks like they had mastery of needlework."),
            Items.ROTTEN_APPLE to listOf(">I found these...", "Ew! Throw them away this instant!"),
            Items.BROKEN_GLASS to listOf(">Have a look at this glass.", "Hey you should be careful of that. It might cut your fingers, throw it away!"),
            Items.BROKEN_ARROW to listOf(">Have a look at this arrow.", "No doubt this arrow was shot by a strong warrior - it's split in half! It is not a valuable object though."),
            Items.PANNING_TRAY to listOf("I have no need for panning trays!"),
            Items.PANNING_TRAY_678 to listOf("Have you searched this tray yet?", ">Not that I remember...", "It may contain something; I don't want to get my hands dirty.", "#The expert hands the tray back to you."),
            Items.PANNING_TRAY_679 to listOf("Have you searched this tray yet?", ">Not that I remember...", "It may contain something; I don't want to get my hands dirty.", "#The expert hands the tray back to you."),
            Items.BONES to listOf(">Have a look at these bones.", "Ah, yes - a fine bone example... no noticeable fractures... and in good condition. These are common cow bones, however; they have no archaeological value."),
            Items.BUTTONS to listOf(">I found these buttons.", "Let's have a look. Ah, I think these are from the nobility, perhaps a royal servant?"),
            Items.CRACKED_SAMPLE to listOf(">I found this rock...", "What a shame it's cracked; this looks like it would have been a good sample."),
            Items.OLD_TOOTH to listOf(">Hey look at this.", "Oh, an old tooth. It looks like it has come from a mighty being. Pity there are no tooth fairies around here!"),
            Items.RUSTY_SWORD to listOf(">I found an old sword.", "Oh, it's very rusty isn't it? I'm not sure this sword belongs here, it looks very out of place."),
            Items.BROKEN_STAFF to
                listOf(">Have a look at this staff.", "Look at this... Interesting... This appears to belong to a cleric of some kind; certainly not a follower of Saradomin, however.", "I wonder if there was another civilization here before the Saradominists?"),
            Items.BROKEN_ARMOUR to listOf(">I found some armour.", "It looks like the wearer of this fought a mighty battle."),
            Items.DAMAGED_ARMOUR to listOf(">I found some old armour.", "How unusual. This armour doesn't seem to match with the other finds. Keep looking."),
            Items.CERAMIC_REMAINS to
                listOf(">I found some pottery pieces.", "Yes, many parts are discovered. The inhabitants of these parts were great potters.", ">You mean they were good at using potions?", "No, no, silly. They were known for their skill with clay."),
            Items.BELT_BUCKLE to listOf(">Have a look at this unusual item...", "Let me see. This is a belt buckle. Not so unusual - I should imagine it came from a guard."),
            Items.ANIMAL_SKULL to listOf(">Have a look at this.", "Hmm, an interesting find; an animal skull for sure. Another student found one just like this today."),
            Items.SPECIAL_CUP to listOf(">Have a look at this.", "Looks like an award cup for some small find. Perhaps it belongs to one of the students?"),
            Items.TEDDY to listOf(">Have a look at this.", "Why, it looks like a teddy bear to me. Perhaps someone's lucky mascot!"),
            Items.STONE_TABLET to listOf(">Have a look at this.", "I don't need another tablet! One is enough, thank you."),
        )

    /** An item used on the expert. */
    suspend fun QueueTask.expertItem(item: Int) {
        val stage = TheDigSite.stageOf(player)
        when {
            item == Items.ANCIENT_TALISMAN && stage == TheDigSite.TALISMAN -> if (expertTalisman()) TheDigSite.complete(player, TheDigSite.TALISMAN)
            item == Items.STONE_TABLET && stage == TheDigSite.TABLET -> if (expertTablet()) TheDigSite.complete(player, TheDigSite.TABLET)
            item == Items.UNIDENTIFIED_LIQUID -> {
                play(EXPERT, ">Do you know what this is?", "Where did you get this?", ">From one of the barrels at the digsite.", "This is a VERY dangerous liquid called nitroglycerin. Be careful how you handle it. Don't drop it or it will explode!")
                identify(item, Items.NITROGLYCERIN)
            }
            item == Items.CHEMICAL_POWDER -> {
                play(EXPERT, ">Do you know what this powder is?", "Really, you do find the most unusual items. I know what this is - it's a strong chemical called ammonium nitrate. Why you want this I'll never know...")
                identify(item, Items.AMMONIUM_NITRATE)
            }
            item == Items.NUGGETS -> {
                play(EXPERT, ">I have these gold nuggets...")
                if (Panning.exchangeNuggets(player)) {
                    play(EXPERT, "Good - that's three; I can exchange them for normal gold now. You can get this refined and make a profit!", ">Excellent!")
                } else {
                    play(EXPERT, "I can't do much with these nuggets yet. Come back when you have 3 and I will exchange them for you.")
                }
            }
            else -> play(EXPERT, *(VERDICTS[item] ?: listOf("I don't think that has any archaeological significance.")).toTypedArray())
        }
    }

    private fun QueueTask.identify(from: Int, to: Int) {
        val amount = player.inventory.remove(from, player.inventory.getItemCount(from)).completed
        repeat(amount) { player.inventory.add(to) }
        gg.rsmod.plugins.content.quests.foundation.QuestHelper.start(player)
    }

    // ------------------------------------------------------------------------------------------------ the workmen and Doug

    suspend fun QueueTask.workman() {
        play(WORKMAN, ">Hello!", "Why hello there! What can I do you for?")
        when (pick("What do you do here?", "I'm not sure...", "Can I dig around here?")) {
            1 -> play(WORKMAN, "I am involved in various stages of the dig, from the initial investigation to the installation of the mine shafts.", ">Oh, okay, thanks.")
            2 -> play(WORKMAN, "Well, let me know when you are.")
            3 -> {
                play(WORKMAN, "You can only use a site you have the appropriate exam level for.")
                when (pick("Appropriate exam level?", "I am already skilled in digging.")) {
                    1 -> play(WORKMAN, "Yes, only persons with the correct Earth Sciences certificate can dig here. A level 1 certificate will let you dig in a level 1 site and so on.", ">Ah, yes; I understand.")
                    2 -> play(WORKMAN, "Well that's nice for you. You can't dig around here without a certificate though.")
                }
            }
        }
    }

    suspend fun QueueTask.workmanAfter() = play(WORKMAN, "Oh wow! You're the archaeologist who found that altar in the mines aren't you!", ">Um, yes.", "So glad to meet you! Well done!")

    suspend fun QueueTask.workmanInvitation(): Boolean {
        if (!player.inventory.contains(Items.INVITATION_LETTER)) return false.also { workman() }
        play(WORKMAN, ">Here, have a look at this...", "I give permission... blah de blah... etc. Okay, that's all in order; you may use the mineshaft now. I'll hang onto this scroll, shall I?")
        return player.inventory.remove(Items.INVITATION_LETTER).hasSucceeded()
    }

    suspend fun QueueTask.privateShaft() =
        play(
            WORKMAN,
            "Sorry; this area is private. The only way you'll get to use these is by impressing the archaeological expert up at the Exam Centre.",
            "Find something worthwhile and he might let you use the winches. Until then, get lost!",
        )

    suspend fun QueueTask.bucket() = chatPlayer("Hey, I think I could fit down here. I need something to help me get all the way down.", facialExpression = FacialExpression.THINKING)

    suspend fun QueueTask.bricks() =
        when (TheDigSite.stageOf(player)) {
            TheDigSite.SHAFT, TheDigSite.EXPLOSIVE -> {
                chatPlayer("Hmmm, there's a room past these bricks. If I could move them out of the way then I could find out what's inside. Maybe there's someone around here who can help...", facialExpression = FacialExpression.THINKING)
                TheDigSite.complete(player, TheDigSite.SHAFT)
                Unit
            }
            TheDigSite.IGNITE -> chatPlayer("The brick is covered with the chemicals I made.", facialExpression = FacialExpression.THINKING)
            else -> player.message("You search the bricks but find nothing of interest.")
        }

    suspend fun QueueTask.afterExplosion() =
        chatPlayer("Wow, that was a big explosion! What's that noise I can hear? Sounds like bones moving or something...", facialExpression = FacialExpression.WORRIED)

    suspend fun QueueTask.doug(stage: Int) {
        play(DOUG, ">Hello.", "Well, well... I have a visitor. What are you doing here?")
        val menu = listOf("I have been invited to research here.", "I'm not really sure.", "I'm here to get rich, rich, rich!") + if (stage == TheDigSite.EXPLOSIVE) listOf("How could I move a large pile of rocks?") else emptyList()
        when (pick(*menu.toTypedArray())) {
            1 -> {
                play(DOUG, "Indeed, you must be someone special to be allowed down here.")
                when (pick("Do you know where to find a specimen jar?", "I have things to do...")) {
                    1 -> play(DOUG, "Hmmm, let me think... Nope, can't help you there, I'm afraid. Try asking at the Exam Centre.")
                    2 -> play(DOUG, "Of course, don't let me keep you.")
                }
            }
            2 -> play(DOUG, "A miner without a clue - how funny!")
            3 -> play(DOUG, "Oh, well, don't forget that wealth and riches aren't everything.")
            4 -> {
                play(
                    DOUG,
                    "There used to be this chap that worked in the other shaft. He was working on an explosive chemical mixture to be used for clearing blocked areas underground.",
                    "He left in a hurry one day. Apparently, something in the shaft scared him to death, but he didn't say what.",
                    ">Oh?",
                    "Rumour has it he'd been writing a book on his chemical mixture. I'm not sure what was in it, but he left in such a hurry, he probably left something behind in the other dig shaft.",
                    "In fact, I still have a chest key he gave me to look after - perhaps it's more useful to you.",
                )
                if (owns(Items.CHEST_KEY_709)) return play(DOUG, ">It's okay, I already have one.")
                TheDigSite.give(player, Items.CHEST_KEY_709)
                itemMessageBox("Doug hands you a key.", Items.CHEST_KEY_709)
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the panning guide

    suspend fun QueueTask.panningGuide() {
        play(GUIDE, ">Hello, who are you?")
        if (player.attr[Panning.PERMISSION] != true) {
            play(
                GUIDE,
                "Hello, I am the panning guide. I teach students how to pan in these waters. They're not permitted to do so until after they've had training and, of course, they must be invited to pan here too.",
                ">So, how do I become invited?",
            )
            return askForTea()
        }
        play(
            GUIDE,
            "Hello, I am the panning guide. I'm here to teach you how to pan for gold.",
            ">Excellent!",
            "Let me explain how panning works. First, you need a panning tray. Use the tray in the panning points in the water and then search your tray.",
            "If you find any gold, take it to the archaeological expert up in the Exam Centre. He will calculate its value for you.",
        )
        if (pick("Can you tell me more about the tools an archaeologist uses?", "Thank you!") != 1) return
        play(
            GUIDE,
            "Of course! Let's see now... Rock picks are for splitting rocks or scraping away soil; you can get one from a cupboard in the Exam Centre.",
            ">What about sample jars?",
            "I think you'll find them scattered about pretty much everywhere, but I know you can get one from a cupboard somewhere in the Exam Centre, just like the rock pick!",
            ">Okay, what about a specimen brush?",
            "We have a bit of a shortage of those at the moment. You could try borrowing one from a workman on the site... but I don't think they'd give it willingly.",
            ">Sounds like I'll need to be sneaky to get one of those, then... Okay - trowel?",
            "Ahh... that you must earn by passing your exams! The examiner holds those.",
            ">Anything else?",
            "If you need something identified or are not sure about something, give it to the archaeological expert in the Exam Centre.",
            ">Ahh, ok thanks.",
        )
    }

    /** Panning without permission. */
    suspend fun QueueTask.panningRefused() {
        play(GUIDE, "!Hey! You can't pan yet!", ">Why not?", "We do not allow the uninvited to pan here.")
        if (pick("OK, forget it.", "So how do I become invited then?") == 2) askForTea()
    }

    private suspend fun QueueTask.askForTea() {
        play(
            GUIDE,
            "I'm not supposed to let people pan here unless they have permission. Mind you, I could let you have a go if you're willing to do me a favour...",
            ">What's that?",
            "Well, to be honest, what I would really like is a nice cup of tea!",
        )
        val slot = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id in Panning.TEA }
        val tea = slot?.let { player.inventory[it] }
        if (tea == null) {
            return play(
                GUIDE,
                ">Tea?",
                "Absolutely, I'm parched!",
                "If you could bring me one of those, I would be more than willing to let you pan here. I usually get some from the main campus building, but I'm busy at the moment.",
            )
        }
        play(GUIDE, ">I've some here that you can have.")
        if (Panning.bribe(player, slot, tea)) thanksForTea()
    }

    suspend fun QueueTask.thanksForTea() = play(GUIDE, "Ah! Lovely! You can't beat a good cuppa! You're free to pan all you want.")

    suspend fun QueueTask.researcher() =
        play(Npcs.RESEARCHER, "Hello there. What are you doing here?", ">Just looking around at the moment.", "Well, feel free to talk to me should you come across anything you can't figure out.")
}
