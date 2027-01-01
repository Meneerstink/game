package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.skills.woodcutting.UndeadTrees

private val AVA_POST = Tile(3099, 3355)
private val WITCH_POST = Tile(3099, 3369)
private val CHICKEN_FARM = Tile(3625, 3523)
private val ALICE_POST = Tile(3627, 3526)
private val CRONE_POST = Tile(3461, 3558)
private val IRON_MINE = Tile(2978, 3240)
private val TREE = Tile(3103, 3347)
private val TURAEL_POST = Tile(2931, 3536)

object AnimalMagnetism : ShortQuest(
    name = "Animal Magnetism",
    startPoint = "Speak to Ava in Draynor Manor (search the bookcase in the west wing).",
    rewards = "1 Quest Point, 1,000 Crafting/Fletching/Slayer XP, 2,500 Woodcutting XP, Ava's attractor or accumulator.",
    pointReward = 1,
    questId = Varbits.ANIMAL_MAGNETISM_PROGRESS,
    slot = 18,
    completedValue = 7,
    usesVarbits = true,
    startNpc = Npcs.AVA,
    startNpcName = "Ava",
    startPlace = "Draynor Manor",
    startLocation = AVA_POST,
) {
    private enum class Progress {
        ALICE, MALCOLM, ALICE_BANK, MALCOLM_BANK, ALICE_CRONE, CRONE, CRONE_MAKE, AMULET, CHASE, CHICKENS,
        WITCH_INTRO, WITCH_IRON, SELECTED_IRON, MAGNET, TEST_TREE, TURAEL_INTRO, TURAEL, TWIGS, ASK_NOTES, NOTES, PATTERN, CONTAINER,
    }

    private val progressKey = AttributeKey<String>(persistenceKey = "animal_magnetism_progress")
    private val notesMask = AttributeKey<Int>(persistenceKey = "animal_magnetism_notes")
    private val chaseActors = AttributeKey<List<Npc>>()
    private const val ALL_NOTES = 0x1ff
    private const val TRANSLATION = 0x112 // Lines 2, 5 and 9.
    const val NOTES_INTERFACE = 480
    const val TURAEL_STEP = 5

    override val ownSteps = true
    override val needs = QuestRequirements(
        skills = listOf(Skills.SLAYER to 18, Skills.CRAFTING to 19, Skills.RANGED to 30, Skills.WOODCUTTING to 35),
        quests = listOf("The Restless Ghost", "Ernest the Chicken", "Priest in Peril"),
    )
    override val reward = QuestReward(
        icon = Items.AVAS_ATTRACTOR,
        xp = listOf(Skills.CRAFTING to 1_000.0, Skills.FLETCHING to 1_000.0, Skills.SLAYER to 1_000.0, Skills.WOODCUTTING to 2_500.0),
        lines = listOf("1,000 Crafting, Fletching and Slayer XP", "2,500 Woodcutting XP", "Ava's attractor (accumulator at 50 Ranged)", "Ava's shop"),
        unlock = { player -> FoundationRewards.grant(player, device(player.skills.getMaxLevel(Skills.RANGED)), 1) },
    )

    fun device(ranged: Int) = if (ranged >= 50) Items.AVAS_ACCUMULATOR else Items.AVAS_ATTRACTOR

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Can you help me make this draughty old manor a little more comfortable?")
        if (options("I'll help you, Ava.", "Not right now.", title = "Start Animal Magnetism?") != 1) return false
        chatNpc("I need two undead chickens. Ask Alice at the farm west of the Ectofuntus.", "Take a ghostspeak amulet and twenty ecto-tokens.")
        return true
    }

    override val steps = listOf(
        QuestStep(Npcs.ALICES_HUSBAND, listOf("Buy two chickens for 20 ecto-tokens."), listOf("I bought two undead chickens."), "the undead chicken farm", CHICKEN_FARM,
            gives = listOf(Items.UNDEAD_CHICKEN to 2), talk = { buyChickens() }),
        QuestStep(Npcs.AVA, listOf("Take the chickens to Ava."), listOf("Ava has the chickens."), "Draynor Manor", AVA_POST,
            talk = {
                if (player.inventory.getItemCount(Items.UNDEAD_CHICKEN) < 2) {
                    chatNpc("Bring me both undead chickens.")
                    false
                } else {
                    val given = FoundationRewards.handOver(this, Items.UNDEAD_CHICKEN to 2) {
                        chatNpc("One for the bed and one for your reward. I'll need a magnet too.", "The witch in the north-west room can help.")
                    }
                    if (given) player.attr[progressKey] = Progress.WITCH_INTRO.name
                    given
                }
            }),
        QuestStep(Npcs.WITCH_5200, listOf("Take five iron bars to the witch."), listOf("The witch picked out a bar of iron."), "Draynor Manor", WITCH_POST,
            gives = listOf(Items.SELECTED_IRON to 1), talk = {
                if (player.inventory.getItemCount(Items.IRON_BAR) < 5) {
                    chatNpc("Bring me five ordinary iron bars to choose from.")
                    false
                } else {
                    val given = FoundationRewards.handOver(this, Items.IRON_BAR to 5) {
                        chatNpc("This bar will do. In the middle of Rimmington mine, face north and tap it with a hammer.")
                    }
                    if (given) {
                        giveOnce(player, Items.SELECTED_IRON)
                        player.attr[progressKey] = Progress.SELECTED_IRON.name
                    }
                    given
                }
            }),
        QuestStep(Npcs.AVA, listOf("Bring the bar magnet to Ava."), listOf("Ava has the magnet."), "Draynor Manor", AVA_POST,
            talk = {
                if (!player.inventory.contains(Items.BAR_MAGNET)) {
                    chatNpc("I still need the finished magnet.")
                    false
                } else {
                    val given = FoundationRewards.handOver(this, Items.BAR_MAGNET to 1) {
                        chatNpc("The magnet works. Now try to cut a twig from one of the undead trees outside.")
                    }
                    if (given) {
                        UndeadTrees.showChoppableTrees(player)
                        player.attr[progressKey] = Progress.TEST_TREE.name
                    }
                    given
                }
            }),
        QuestStep(Npcs.TURAEL, listOf("Take a mithril axe and holy symbol to Turael."), listOf("Turael blessed a mithril axe."), "Burthorpe", TURAEL_POST,
            gives = listOf(Items.BLESSED_HATCHET to 1), talk = {
                if (!hasAxe(player) && !UndeadTrees.blessAxe(player)) {
                    chatNpc("Bring a mithril axe and a holy symbol. Together they'll give you the edge you need.")
                    false
                } else {
                    UndeadTrees.showChoppableTrees(player)
                    chatNpc("Try that axe on an undead tree at the manor. Take the twigs back to Ava.")
                    player.attr[progressKey] = Progress.TWIGS.name
                    true
                }
            }),
        QuestStep(Npcs.AVA, listOf("Give Ava the finished container."), listOf("Ava made a device to recover my ammunition."), "Draynor Manor", AVA_POST,
            talk = {
                if (!player.inventory.contains(Items.A_CONTAINER)) {
                    chatNpc("I'll need the finished container to put your device together.")
                    false
                } else {
                    FoundationRewards.handOver(this, Items.A_CONTAINER to 1) {
                        chatNpc("It all fits! Take this with you and it'll pick up some of the ammunition you fire.")
                    }
                }
            }),
    )

    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1 until completedValue) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            1 -> Progress.ALICE
            2 -> Progress.CHICKENS
            3 -> Progress.WITCH_INTRO
            4 -> if (Possessions.count(player, Items.BAR_MAGNET) > 0) Progress.MAGNET else Progress.SELECTED_IRON
            5 -> Progress.TURAEL
            else -> Progress.TWIGS
        }
    }

    private fun advance(player: Player, next: Progress) {
        player.attr[progressKey] = next.name
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(notesMask)
        dismissChase(player)
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.ALICE -> hint(Npcs.ALICE, "Speak to Alice at the undead chicken farm.", "the farm", ALICE_POST)
            Progress.MALCOLM, Progress.MALCOLM_BANK -> hint(Npcs.ALICES_HUSBAND, "Wear ghostspeak and speak to Malcolm.", "the farm", CHICKEN_FARM)
            Progress.ALICE_BANK, Progress.ALICE_CRONE -> hint(Npcs.ALICE, "Tell Alice what Malcolm said.", "the farm", ALICE_POST)
            Progress.CRONE, Progress.CRONE_MAKE -> hint(Npcs.OLD_CRONE, "Ask the old crone about a ghostspeak amulet.", "the old crone's house", CRONE_POST)
            Progress.AMULET -> hint(Npcs.ALICES_HUSBAND, "Give Malcolm the crone-made amulet.", "the farm", CHICKEN_FARM)
            Progress.CHASE -> hint(Npcs.ALICES_HUSBAND, "Ask Malcolm to catch the chickens.", "the farm", CHICKEN_FARM)
            Progress.CHICKENS -> if (stage == 1) steps.first() else steps[1]
            Progress.WITCH_INTRO, Progress.WITCH_IRON -> steps[2]
            Progress.SELECTED_IRON -> if (Possessions.count(player, Items.SELECTED_IRON) == 0) steps[2]
                else hint(-1, "Face north in Rimmington mine. Hammer the iron.", "Rimmington mine", IRON_MINE)
            Progress.MAGNET -> if (Possessions.count(player, Items.BAR_MAGNET) > 0) steps[3] else steps[2]
            Progress.TEST_TREE -> hint(-1, "Try chopping an undead tree at Draynor Manor.", "Draynor Manor grounds", TREE)
            Progress.TURAEL_INTRO, Progress.TURAEL -> steps[4]
            Progress.TWIGS -> when {
                Possessions.count(player, Items.UNDEAD_TWIGS) > 0 -> hint(Npcs.AVA, "Take the undead twigs to Ava.", "Draynor Manor", AVA_POST)
                hasAxe(player) -> hint(-1, "Use the blessed axe to chop an undead tree.", "Draynor Manor grounds", TREE)
                else -> steps[4]
            }
            Progress.ASK_NOTES -> hint(Npcs.AVA, "Ask Ava for her research notes.", "Draynor Manor", AVA_POST)
            Progress.NOTES -> if (Possessions.count(player, Items.TRANSLATED_NOTES) > 0) {
                hint(Npcs.AVA, "Bring the translated notes to Ava.", "Draynor Manor", AVA_POST)
            } else hint(Npcs.AVA, "Translate Ava's research notes.", "Draynor Manor", AVA_POST)
            Progress.PATTERN -> hint(Npcs.AVA, "Use hard leather and polished buttons on the pattern.", "Draynor Manor", AVA_POST)
            Progress.CONTAINER -> steps[5]
            null -> super.helperStep(player, stage)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) {
            QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty())
        } else super.getObjective(player, stage)

    private fun hint(npc: Int, line: String, place: String, tile: Tile) = QuestStep(npc, listOf(line), emptyList(), place, tile)

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val current = progress(player, stage) ?: return null
        return when {
            npc == Npcs.ALICE && current in setOf(Progress.ALICE, Progress.ALICE_BANK, Progress.ALICE_CRONE) -> ({ talkToAlice(current) })
            npc == Npcs.OLD_CRONE && current in setOf(Progress.CRONE, Progress.CRONE_MAKE, Progress.AMULET) -> ({ talkToCrone(current) })
            npc == Npcs.ALICES_HUSBAND && stage == 1 && current != Progress.CHICKENS -> ({ talkToMalcolm(current) })
            npc == Npcs.ALICES_HUSBAND && stage == 2 && player.inventory.getItemCount(Items.UNDEAD_CHICKEN) < 2 ->
                ({ buyChickens(2 - this.player.inventory.getItemCount(Items.UNDEAD_CHICKEN)) })
            npc == Npcs.WITCH_5200 && current == Progress.WITCH_INTRO -> ({
                chatNpc("Ava wants iron that'll hold a good strong pull. Fetch five bars and I'll find one that will work.")
                advance(this.player, Progress.WITCH_IRON)
            })
            npc == Npcs.WITCH_5200 && stage == 4 -> ({
                if (Possessions.count(this.player, Items.BAR_MAGNET) > 0) chatNpc("The magnet is ready for Ava.")
                else {
                    giveOnce(this.player, Items.SELECTED_IRON)
                    advance(this.player, Progress.SELECTED_IRON)
                    chatNpc("If you lose your iron, I'll set aside another. Hammer it in Rimmington mine, facing north.")
                }
            })
            npc == Npcs.AVA && current == Progress.SELECTED_IRON -> ({ chatNpc("Try hammering the selected iron in Rimmington mine while facing north.") })
            npc == Npcs.TURAEL && current == Progress.TEST_TREE -> ({ chatNpc("Try cutting one of the trees first and tell me what happens.") })
            npc == Npcs.TURAEL && current == Progress.TURAEL_INTRO -> ({
                chatNpc("The tree keeps moving away from a normal blade. I can make an axe it won't shy away from.")
                advance(this.player, Progress.TURAEL)
            })
            npc == Npcs.TURAEL && current == Progress.TWIGS -> ({
                if (hasAxe(this.player)) chatNpc("That axe is ready to cut the undead trees.")
                else if (UndeadTrees.blessAxe(this.player)) chatNpc("I've made you another axe. Try it on an undead tree.")
                else chatNpc("Bring a mithril axe and a holy symbol for another blessed axe.")
            })
            npc == Npcs.AVA && stage == 6 && current != Progress.CONTAINER -> ({ talkToAva(current) })
            npc == Npcs.AVA && current == Progress.CONTAINER && Possessions.count(player, Items.A_CONTAINER) == 0 -> ({
                giveOnce(this.player, Items.A_PATTERN)
                advance(this.player, Progress.PATTERN)
                chatNpc("Here's another pattern if you lost your container.")
            })
            else -> null
        }
    }

    private suspend fun QueueTask.talkToAlice(current: Progress) {
        when (current) {
            Progress.ALICE -> {
                chatNpc("My husband takes care of the chickens. Could you ask how he's been? I haven't heard his voice in years.")
                advance(player, Progress.MALCOLM)
            }
            Progress.ALICE_BANK -> {
                chatNpc("Tell him I moved our savings to a safe place. I thought he'd lost them.")
                advance(player, Progress.MALCOLM_BANK)
            }
            else -> {
                chatNpc("An old woman east of the Slayer Tower knows about ghosts. Ask her how we can talk directly.")
                advance(player, Progress.CRONE)
            }
        }
    }

    private suspend fun QueueTask.talkToCrone(current: Progress) {
        if (!gg.rsmod.plugins.content.diaries.DiaryItems.ghostspeak(player) && gg.rsmod.plugins.content.diaries.DiaryItems.AMULETS.none { player.inventory.contains(it) }) {
            chatNpc("Bring a ghostspeak amulet so I can see how yours was made.")
            return
        }
        if (current == Progress.CRONE) {
            chatNpc("A ghost who wants to talk to the living? I can make something that will work for him.")
            advance(player, Progress.CRONE_MAKE)
            return
        }
        giveOnce(player, Items.CRONEMADE_AMULET)
        chatNpc("Take this to the farmer. It was made for him, so keep your own amulet.")
        advance(player, Progress.AMULET)
    }

    private suspend fun QueueTask.talkToMalcolm(current: Progress) {
        if (!gg.rsmod.plugins.content.diaries.DiaryItems.ghostspeak(player)) {
            chatNpc("Woo... woo...", "Wear an amulet of ghostspeak to understand him.")
            return
        }
        when (current) {
            Progress.ALICE -> chatNpc("My wife deals with visitors. Try Alice first.")
            Progress.MALCOLM -> {
                chatNpc("I'm doing fine. Could you ask Alice what happened to the money we kept at the farm?")
                advance(player, Progress.ALICE_BANK)
            }
            Progress.MALCOLM_BANK -> {
                chatNpc("That's a relief. I wish we could talk without sending you back and forth.")
                advance(player, Progress.ALICE_CRONE)
            }
            Progress.AMULET -> {
                if (!player.inventory.contains(Items.CRONEMADE_AMULET)) {
                    chatNpc("Come back after the old crone has made my amulet.")
                    return
                }
                chatNpc("Is that amulet for me? Can I try it?")
                if (options("Yes, take it.", "I'll hold on to it for now.") != 1) return
                if (player.inventory.remove(Items.CRONEMADE_AMULET).hasSucceeded()) {
                    chatNpc("Thank you. Come back in a moment and I'll catch those chickens.")
                    advance(player, Progress.CHASE)
                }
            }
            Progress.CHASE -> chickenChase()
            else -> chatNpc("Let me know how you get on with Alice and the old crone.")
        }
    }

    private suspend fun QueueTask.buyChickens(amount: Int = 2): Boolean {
        if (!gg.rsmod.plugins.content.diaries.DiaryItems.ghostspeak(player)) {
            chatNpc("Woo... woo...", "Wear an amulet of ghostspeak to understand him.")
            return false
        }
        if (amount <= 0) return true
        val cost = amount * 10
        chatNpc("Undead chickens are ten ecto-tokens each.")
        if (options("Buy $amount for $cost ecto-tokens.", "Maybe later.") != 1) return false
        if (!player.inventory.remove(Items.ECTOTOKEN, cost, assureFullRemoval = true).hasSucceeded()) {
            chatNpc("You need $cost ecto-tokens.")
            return false
        }
        FoundationRewards.grant(player, Items.UNDEAD_CHICKEN, amount)
        chatNpc("Here you go. Hold them tightly.")
        return true
    }

    private suspend fun QueueTask.chickenChase() {
        if (player.attr[chaseActors] != null) return
        val bank = Tile(3628, 3529)
        val farmer = Npc(player, Npcs.ALICES_HUSBAND_5205, bank, player.world)
        val bird = Npc(player, Npcs.UNDEAD_CHICKEN, bank.transform(1, 0), player.world)
        val alice = Npc(player, Npcs.ALICE_5212, bank.transform(1, -1), player.world)
        val hunter = Npc(player, Npcs.COW1337KILLR, bank.transform(3, 0), player.world)
        val cow = Npc(player, Npcs.UNDEAD_COW_5211, bank.transform(2, 0), player.world)
        val cast = listOf(farmer, bird, alice, hunter, cow)
        player.attr[chaseActors] = cast
        try {
            cast.forEach {
                it.respawnOverride = false
                if (!player.world.spawn(it)) return
            }
            player.faceTile(bank)
            farmer.forceChat("Come here, you feathered nuisance!")
            farmer.animate(5377)
            bird.animate(5380)
            bird.walkTo(bank.transform(2, 1))
            farmer.walkTo(bank.transform(1, 0))
            wait(4)
            alice.forceChat("Malcolm! Someone's after the cow!")
            hunter.faceTile(cow.tile)
            hunter.animate(2066)
            wait(2)
            player.world.remove(cow)
            hunter.forceChat("Those feathers will do, too.")
            hunter.faceTile(bird.tile)
            hunter.animate(2066)
            bird.animate(5380)
            bird.walkTo(farmer.tile.transform(0, 1))
            wait(3)
            farmer.faceTile(bird.tile)
            farmer.animate(5376)
            farmer.graphic(973)
            player.world.remove(bird)
            wait(3)
            chatNpc("Got it! I'll have a pair ready for you. Come and see me when you want to buy them.")
            advance(player, Progress.CHICKENS)
        } finally {
            dismissChase(player)
        }
    }

    fun dismissChase(player: Player) {
        player.attr[chaseActors]?.forEach { if (it.isSpawned()) player.world.remove(it) }
        player.attr.remove(chaseActors)
    }

    fun hammerIron(player: Player) {
        if (progress(player) != Progress.SELECTED_IRON || !player.inventory.contains(Items.HAMMER)) return
        val tile = player.tile
        if (tile.height != 0 || tile.x !in 2971..2987 || tile.z !in 3234..3248) {
            player.message("Try making the magnet in Rimmington mine.")
            return
        }
        if (player.faceDirection != Direction.NORTH) {
            player.message("Face north before striking the iron.")
            return
        }
        if (!player.inventory.remove(Items.SELECTED_IRON).hasSucceeded()) return
        player.animate(Anims.HAMMER_FIX_SHIELD)
        FoundationRewards.grant(player, Items.BAR_MAGNET, 1)
        advance(player, Progress.MAGNET)
        player.message("The iron is now a bar magnet.")
    }

    fun tryUndeadTree(player: Player): Boolean {
        if (progress(player) != Progress.TEST_TREE) return false
        player.animate(Anims.CHOP_MITHRIL_HATCHET)
        player.message("The branches twist out of the way. Ask Turael how to cut this tree.")
        advance(player, Progress.TURAEL_INTRO)
        return true
    }

    fun canBlessAxe(player: Player) = isFinished(player) || progress(player) in setOf(Progress.TURAEL, Progress.TWIGS)

    fun showUndeadTrees(player: Player) {
        if (stage(player) >= TURAEL_STEP) UndeadTrees.showChoppableTrees(player)
    }

    private fun hasAxe(player: Player) = Possessions.count(player, Items.BLESSED_HATCHET) > 0

    private suspend fun QueueTask.talkToAva(current: Progress) {
        when (current) {
            Progress.TWIGS -> {
                if (!player.inventory.remove(Items.UNDEAD_TWIGS).hasSucceeded()) {
                    chatNpc("Bring me some undead twigs cut with Turael's axe.")
                    return
                }
                chatNpc("The twigs are just what I needed. There's one hitch. Some of my notes make no sense yet.")
                advance(player, Progress.ASK_NOTES)
            }
            Progress.ASK_NOTES -> {
                giveOnce(player, Items.RESEARCH_NOTES_10492)
                chatNpc("See if you can translate these notes by changing which lines are shown.")
                advance(player, Progress.NOTES)
            }
            Progress.NOTES -> {
                if (!player.inventory.remove(Items.TRANSLATED_NOTES).hasSucceeded()) {
                    if (Possessions.count(player, Items.TRANSLATED_NOTES) == 0) giveOnce(player, Items.RESEARCH_NOTES_10492)
                    chatNpc("I can finish the design when you bring the translated notes.")
                    return
                }
                giveOnce(player, Items.A_PATTERN)
                chatNpc("That's the missing piece. Use this pattern with hard leather and polished buttons to make a container.")
                advance(player, Progress.PATTERN)
            }
            Progress.PATTERN -> {
                giveOnce(player, Items.A_PATTERN)
                chatNpc("Hard leather, polished buttons and the pattern will make a container.")
            }
            else -> Unit
        }
    }

    fun openNotes(player: Player) {
        if (progress(player) != Progress.NOTES || !player.inventory.contains(Items.RESEARCH_NOTES_10492)) return
        player.openInterface(NOTES_INTERFACE, InterfaceDestination.MAIN_SCREEN)
        for (index in 0..8) {
            player.setInterfaceEvents(NOTES_INTERFACE, 39 + index * 2, -1..-1, 2)
            player.setInterfaceEvents(NOTES_INTERFACE, 40 + index * 2, -1..-1, 2)
        }
        player.setInterfaceEvents(NOTES_INTERFACE, 2, -1..-1, 2)
        showNotes(player, player.attr[notesMask] ?: ALL_NOTES)
    }

    private fun showNotes(player: Player, mask: Int) {
        val linePanes = intArrayOf(6, 3, 7, 8, 4, 9, 10, 11, 5)
        for (index in linePanes.indices) {
            val selected = mask and (1 shl index) != 0
            player.setComponentHidden(NOTES_INTERFACE, 12 + index, !selected)
            player.setComponentHidden(NOTES_INTERFACE, 21 + index, selected)
            player.setComponentHidden(NOTES_INTERFACE, linePanes[index], !selected)
        }
    }

    fun toggleNote(player: Player, index: Int) {
        if (index !in 0..8 || progress(player) != Progress.NOTES || !player.inventory.contains(Items.RESEARCH_NOTES_10492)) return
        val mask = (player.attr[notesMask] ?: ALL_NOTES) xor (1 shl index)
        player.attr[notesMask] = mask
        showNotes(player, mask)
        if (mask != TRANSLATION || !player.inventory.remove(Items.RESEARCH_NOTES_10492).hasSucceeded()) return
        FoundationRewards.grant(player, Items.TRANSLATED_NOTES, 1)
        player.message("The notes finally make sense.")
        QuestHelper.start(player)
    }

    fun sewContainer(player: Player) {
        if (progress(player) != Progress.PATTERN) return
        val materials = listOf(Items.A_PATTERN, Items.HARD_LEATHER, Items.POLISHED_BUTTONS)
        if (!materials.all { player.inventory.contains(it) }) {
            player.message("You need the pattern, hard leather and polished buttons.")
            return
        }
        materials.forEach { player.inventory.remove(it) }
        FoundationRewards.grant(player, Items.A_CONTAINER, 1)
        advance(player, Progress.CONTAINER)
        player.message("You make the container for Ava.")
    }

    private fun giveOnce(player: Player, item: Int) {
        if (Possessions.count(player, item) == 0) FoundationRewards.grant(player, item, 1)
    }
}
