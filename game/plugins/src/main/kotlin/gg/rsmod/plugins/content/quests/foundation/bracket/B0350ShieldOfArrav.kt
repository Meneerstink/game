package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestLamp
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

private val RELDO_POST = Tile(3208, 3496)
private val BARAEK_POST = Tile(3217, 3435)
private val CHARLIE_POST = Tile(3207, 3392)
private val KATRINE_POST = Tile(3185, 3385)
private val BLUE_MOON_INN = Tile(3223, 3401)
private val PHOENIX_HQ = Tile(3246, 9781)
private val KING_POST = Tile(3220, 3471)
private val MUSEUM = Tile(3257, 3447)

/** Gang initiation and certificate exchange adapted from Darkan's shieldofarrav package. */
object ShieldOfArrav : ShortQuest(
    name = "Shield of Arrav",
    startPoint = "Speak to Reldo in Varrock Palace's library.",
    rewards = "1 Quest Point, 600 coins, an antique lamp (500 XP in a skill of your choice).",
    pointReward = 1,
    questId = Varps.SHIELD_OF_ARRAV_PROGRESS_1,
    slot = 15,
    completedValue = 5,
    usesVarbits = false,
    startNpc = Npcs.RELDO,
    startNpcName = "Reldo",
    startPlace = "Varrock Palace's library",
    startLocation = RELDO_POST,
) {
    private enum class Progress {
        FIND_BOOK, READ_BOOK, ASK_RELDO, LEADS, BARAEK_PAID, PHOENIX_TEST,
        CHARLIE_MET, BLACK_ARM_TEST, PHOENIX_MEMBER, BLACK_ARM_MEMBER,
        PHOENIX_CERTIFICATE, BLACK_ARM_CERTIFICATE, LEGACY_HAND_IN,
    }

    private val progressKey = AttributeKey<String>(persistenceKey = "arrav_progress")
    val bookcase = Tile(3212, 3493)
    val phoenixChest = Tile(3235, 9761)
    val blackArmCupboard = Tile(3189, 3385, 1)

    override val ownSteps = true
    override val reward = QuestReward(
        icon = Items.BROKEN_SHIELD,
        lamps = listOf(QuestLamp(500, FoundationRewards.ALL_SKILLS, 1, "Shield of Arrav")),
        items = listOf(Items.COINS_995 to 600),
        lines = listOf("600 coins", "An antique lamp (500 XP in any skill)"),
    )

    // The existing save numbers still correspond to investigation, Jonny, Straven and hand-in.
    override val steps = listOf(
        clue(-1, "Follow the leads to one of the two gangs.", "Varrock", RELDO_POST),
        clue(-1, "Defeat Jonny in the Blue Moon Inn.", "the Blue Moon Inn", BLUE_MOON_INN),
        clue(-1, "Take the intel report to Straven.", "the Phoenix Gang hideout", PHOENIX_HQ),
        QuestStep(
            npc = Npcs.KING_ROALD,
            journal = listOf("Take the completed certificate to King Roald."),
            done = listOf("King Roald rewarded me for returning the shield."),
            place = "Varrock Palace",
            location = KING_POST,
            talk = { finishAtKing() },
        ),
    )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Someone stole Varrock's famous shield years ago.", "Look for a blue book about it on the library shelves.")
        if (options("I'll look into it.", "Not right now.", title = "Start Shield of Arrav?") != 1) return false
        player.attr[progressKey] = Progress.FIND_BOOK.name
        return true
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
    }

    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..completedValue) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            1 -> Progress.LEADS
            2, 3 -> Progress.PHOENIX_TEST
            4 -> Progress.LEGACY_HAND_IN
            else -> null
        }
    }

    private fun advance(player: Player, progress: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = progress.name
        if (step != stage(player)) setStage(player, step)
        player.message("Your quest journal has been updated: Shield of Arrav.")
        QuestHelper.start(player)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val progress = progress(player, stage)
        return when {
            npc == Npcs.RELDO && stage == 1 -> ({ followUpWithReldo() })
            npc == Npcs.BARAEK && progress == Progress.LEADS -> ({ payBaraek() })
            npc == Npcs.CHARLIE_THE_TRAMP && progress in listOf(Progress.LEADS, Progress.BARAEK_PAID) -> ({ askCharlie() })
            npc == Npcs.KATRINE && progress in listOf(Progress.CHARLIE_MET, Progress.BLACK_ARM_TEST) -> ({ talkToKatrine() })
            npc == Npcs.STRAVEN && (progress == Progress.BARAEK_PAID || stage in 2..3 || isPhoenix(player)) -> ({ talkToStraven() })
            npc == Npcs.CURATOR_HAIG_HALEN && stage == 4 && progress != Progress.LEGACY_HAND_IN -> ({ talkToCurator() })
            else -> null
        }
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.FIND_BOOK -> clue(-1, "Search the blue book's shelf.", "Varrock Palace library", bookcase)
            Progress.READ_BOOK -> clue(-1, "Read the book about the shield.", "Varrock Palace library", bookcase)
            Progress.ASK_RELDO -> clue(Npcs.RELDO, "Ask Reldo about the gangs.", "Varrock Palace library", RELDO_POST)
            Progress.LEADS -> clue(Npcs.BARAEK, "Ask Baraek or Charlie the Tramp.", "Varrock Square", BARAEK_POST)
            Progress.BARAEK_PAID -> clue(Npcs.STRAVEN, "Ask Straven to join the Phoenix Gang.", "the Phoenix Gang hideout", PHOENIX_HQ)
            Progress.PHOENIX_TEST -> if (stage == 2) steps[1] else clue(Npcs.STRAVEN, "Bring Straven Jonny's intel report.", "the Phoenix Gang hideout", PHOENIX_HQ)
            Progress.CHARLIE_MET -> clue(Npcs.KATRINE, "Ask Katrine to join the Black Arm Gang.", "the Black Arm hideout", KATRINE_POST)
            Progress.BLACK_ARM_TEST -> when {
                player.inventory.getItemCount(Items.PHOENIX_CROSSBOW) >= 2 ->
                    clue(Npcs.KATRINE, "Bring two Phoenix crossbows to Katrine.", "the Black Arm hideout", KATRINE_POST)
                player.inventory.contains(Items.WEAPON_STORE_KEY) ->
                    clue(-1, "Take two bows from the weapon store.", "the weapon store", Tile(3251, 3386))
                else -> clue(-1, "Ask a Phoenix member for a store key.", "Varrock", CHARLIE_POST)
            }
            Progress.PHOENIX_MEMBER, Progress.BLACK_ARM_MEMBER -> {
                val phoenix = isPhoenix(player)
                if (owns(player, shieldHalf(player))) {
                    clue(Npcs.CURATOR_HAIG_HALEN, "Take your shield half to the curator.", "Varrock Museum", MUSEUM)
                } else if (phoenix) {
                    clue(-1, "Search the Phoenix Gang chest.", "the Phoenix Gang hideout", phoenixChest)
                } else {
                    clue(-1, "Search the upstairs cupboard.", "the Black Arm hideout", blackArmCupboard)
                }
            }
            Progress.PHOENIX_CERTIFICATE, Progress.BLACK_ARM_CERTIFICATE -> when {
                player.inventory.contains(Items.CERTIFICATE) -> steps[3]
                player.inventory.contains(Items.HALF_CERTIFICATE) && player.inventory.contains(Items.HALF_CERTIFICATE_11174) ->
                    clue(-1, "Use the two certificate halves together.", "Varrock Museum", MUSEUM)
                else -> clue(Npcs.CURATOR_HAIG_HALEN, "Swap a certificate half with your partner.", "Varrock Museum", MUSEUM)
            }
            Progress.LEGACY_HAND_IN -> clue(Npcs.KING_ROALD, "Bring both shield halves to King Roald.", "Varrock Palace", KING_POST)
            null -> super.helperStep(player, stage)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) QuestStage(helperStep(player, stage)?.journal.orEmpty())
        else super.getObjective(player, stage)

    private fun clue(npc: Int, text: String, place: String, location: Tile) =
        QuestStep(npc, listOf(text), emptyList(), place, location)

    fun searchShelf(player: Player) {
        if (progress(player) !in listOf(Progress.FIND_BOOK, Progress.READ_BOOK)) return
        if (!owns(player, Items.BOOK) && giveInInventory(player, Items.BOOK)) {
            player.message("You find a book about the Shield of Arrav.")
            advance(player, Progress.READ_BOOK)
        }
    }

    fun readBook(player: Player) {
        player.message("Two gangs divided the stolen shield between them.")
        if (progress(player) == Progress.READ_BOOK) advance(player, Progress.ASK_RELDO)
    }

    private suspend fun QueueTask.followUpWithReldo() {
        when (progress(player)) {
            Progress.ASK_RELDO -> {
                chatNpc("Baraek in the square knows the Phoenix Gang.", "Charlie by the south gate knows the other gang.", "You'll need someone on the other side.")
                advance(player, Progress.LEADS)
            }
            Progress.FIND_BOOK, Progress.READ_BOOK -> chatNpc("Look for the book with a blue spine and read it.")
            else -> chatNpc("Try Baraek in the square or Charlie by the south gate.")
        }
    }

    private suspend fun QueueTask.payBaraek() {
        chatNpc("I'll tell you about the Phoenix Gang for 20 coins.")
        if (options("Pay 20 coins.", "Keep my coins.") != 1) return
        if (!player.inventory.remove(Items.COINS_995, 20, assureFullRemoval = true).hasSucceeded()) {
            chatNpc("Come back with 20 coins.")
            return
        }
        advance(player, Progress.BARAEK_PAID)
        chatNpc("Find Straven below the streets of south-east Varrock.", "There's a ladder west of the Zamorakian temple.")
    }

    private suspend fun QueueTask.askCharlie() {
        chatNpc("Follow the alley west and ask Katrine about joining.", "She runs the Black Arm Gang.")
        advance(player, Progress.CHARLIE_MET)
    }

    private suspend fun QueueTask.talkToKatrine() {
        if (progress(player) == Progress.CHARLIE_MET) {
            chatNpc("Bring me two Phoenix crossbows if you want in.", "You'll need a Phoenix member to lend you a key.")
            if (options("I'll get the crossbows.", "I'll think about it.") == 1) advance(player, Progress.BLACK_ARM_TEST)
            return
        }
        if (!player.inventory.remove(Items.PHOENIX_CROSSBOW, 2, assureFullRemoval = true).hasSucceeded()) {
            chatNpc("Their weapon store has what I'm after.", "Come back with both crossbows.")
            return
        }
        advance(player, Progress.BLACK_ARM_MEMBER, 4)
        chatNpc("You're in. See what's in the upstairs cupboard.")
    }

    private suspend fun QueueTask.talkToStraven() {
        when (stage(player)) {
            1 -> {
                chatNpc("Jonny's been spying on us from the Blue Moon Inn.", "Bring me his report if you want to join.")
                if (options("I'll get the report.", "I'll think about it.") == 1) advance(player, Progress.PHOENIX_TEST, 2)
            }
            2 -> chatNpc("Jonny is still at the Blue Moon Inn.")
            3 -> {
                if (!player.inventory.remove(Items.INTEL_REPORT).hasSucceeded()) {
                    if (owns(player, Items.INTEL_REPORT)) chatNpc("Bring the report with you.")
                    else if (!reportOnGround(player) && giveInInventory(player, Items.INTEL_REPORT)) {
                        chatNpc("One of my people picked it up. Here it is.")
                    } else chatNpc("Bring me the report from the inn.")
                    return
                }
                advance(player, Progress.PHOENIX_MEMBER, 4)
                if (!owns(player, Items.WEAPON_STORE_KEY)) giveInInventory(player, Items.WEAPON_STORE_KEY)
                chatNpc("Welcome to the Phoenix Gang.", "Look for the shield in our chest.", "Give the store key to your Black Arm partner.")
            }
            else -> {
                if (!owns(player, Items.WEAPON_STORE_KEY) && giveInInventory(player, Items.WEAPON_STORE_KEY)) {
                    chatNpc("Here's another weapon store key.")
                } else chatNpc("You can pass the store key to a Black Arm recruit.")
            }
        }
    }

    fun jonnyDefeated(player: Player, tile: Tile) {
        if (stage(player) != 2) return
        advance(player, Progress.PHOENIX_TEST, 3)
        if (!owns(player, Items.INTEL_REPORT)) {
            player.world.spawn(GroundItem(Items.INTEL_REPORT, 1, tile, player).also { it.publicCycles = Int.MAX_VALUE })
        }
    }

    private fun reportOnGround(player: Player): Boolean =
        BLUE_MOON_INN.chunkCoords.getSurroundingCoords(1).any { coords ->
            player.world.chunks.get(coords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)
                ?.any { it.item == Items.INTEL_REPORT && it.isOwnedBy(player) } == true
        }

    fun mayTakeCrossbow(player: Player, tile: Tile, telekinetic: Boolean): Boolean {
        if (!tile.sameAs(Tile(3245, 3385, 1)) && !tile.sameAs(Tile(3243, 3383, 1))) return true
        if (progress(player) != Progress.BLACK_ARM_TEST) {
            player.message("You have no reason to take the Phoenix Gang's crossbows.")
            return false
        }
        if (!telekinetic && player.world.npcs.any {
                it.id == Npcs.WEAPONSMASTER && it.tile.height == 1 && it.tile.isWithinRadius(tile, 12) && it.isAlive()
            }) {
            player.message("The Weaponsmaster is guarding the crossbows.")
            return false
        }
        return Possessions.count(player, Items.PHOENIX_CROSSBOW) < 2
    }

    fun isPhoenix(player: Player): Boolean = progress(player) in listOf(Progress.PHOENIX_MEMBER, Progress.PHOENIX_CERTIFICATE)

    fun phoenixAccess(player: Player): Boolean = isPhoenix(player) || progress(player) == Progress.LEGACY_HAND_IN

    fun blackArmAccess(player: Player): Boolean =
        progress(player) in listOf(Progress.CHARLIE_MET, Progress.BLACK_ARM_TEST, Progress.BLACK_ARM_MEMBER,
            Progress.BLACK_ARM_CERTIFICATE, Progress.LEGACY_HAND_IN)

    private fun shieldHalf(player: Player) = if (isPhoenix(player)) Items.BROKEN_SHIELD else Items.BROKEN_SHIELD_765

    fun searchShieldContainer(player: Player, phoenix: Boolean) {
        val progress = progress(player)
        val item = if (phoenix) Items.BROKEN_SHIELD else Items.BROKEN_SHIELD_765
        val expected = if (phoenix) Progress.PHOENIX_MEMBER else Progress.BLACK_ARM_MEMBER
        if (progress != expected && progress != Progress.LEGACY_HAND_IN || owns(player, item)) {
            player.message("You find nothing else of interest.")
            return
        }
        if (giveInInventory(player, item)) player.message("You find half of the Shield of Arrav.")
    }

    private suspend fun QueueTask.talkToCurator() {
        val phoenix = isPhoenix(player)
        val certificateStage = if (phoenix) Progress.PHOENIX_CERTIFICATE else Progress.BLACK_ARM_CERTIFICATE
        val halfCertificate = if (phoenix) Items.HALF_CERTIFICATE else Items.HALF_CERTIFICATE_11174
        if (owns(player, Items.CERTIFICATE) || owns(player, halfCertificate)) {
            chatNpc("Once you have both halves, put them together and see King Roald.")
            return
        }
        val shield = shieldHalf(player)
        if (progress(player) != certificateStage && !player.inventory.contains(shield)) {
            chatNpc("Bring me your gang's half of the shield so I can certify it.")
            return
        }
        val firstIssue = progress(player) != certificateStage
        if (player.inventory.freeSlotCount < if (firstIssue) 1 else 2) {
            chatNpc("Make room for both copies of your certificate half.")
            return
        }
        if (firstIssue && !player.inventory.remove(shield).hasSucceeded()) return
        player.inventory.add(halfCertificate, 2)
        advance(player, certificateStage)
        chatNpc("Here's your half, in duplicate.", "Swap a copy with your partner and join the two halves.")
    }

    fun shareItem(sender: Player, recipient: Player, item: Int) {
        val target = progress(recipient)
        val allowed = when (item) {
            Items.WEAPON_STORE_KEY -> isPhoenix(sender) && target == Progress.BLACK_ARM_TEST
            Items.HALF_CERTIFICATE -> progress(sender) == Progress.PHOENIX_CERTIFICATE && target == Progress.BLACK_ARM_CERTIFICATE
            Items.HALF_CERTIFICATE_11174 -> progress(sender) == Progress.BLACK_ARM_CERTIFICATE && target == Progress.PHOENIX_CERTIFICATE
            else -> false
        }
        if (!allowed || owns(recipient, item) || item != Items.WEAPON_STORE_KEY && owns(recipient, Items.CERTIFICATE)) {
            sender.message("That player can't use this item for Shield of Arrav.")
            return
        }
        if (recipient.inventory.freeSlotCount == 0) {
            sender.message("That player needs a free inventory space.")
            return
        }
        if (!sender.inventory.remove(item).hasSucceeded()) return
        if (!recipient.inventory.add(item).hasSucceeded()) {
            sender.inventory.add(item)
            return
        }
        sender.message("You hand the quest item to your partner.")
        recipient.message("Your partner hands you a quest item.")
    }

    fun combineCertificate(player: Player): Boolean {
        if (stage(player) != 4 || progress(player) !in listOf(Progress.PHOENIX_CERTIFICATE, Progress.BLACK_ARM_CERTIFICATE)) return false
        if (!player.inventory.contains(Items.HALF_CERTIFICATE) || !player.inventory.contains(Items.HALF_CERTIFICATE_11174) ||
            owns(player, Items.CERTIFICATE)) return false
        player.inventory.remove(Items.HALF_CERTIFICATE)
        player.inventory.remove(Items.HALF_CERTIFICATE_11174)
        player.inventory.add(Items.CERTIFICATE)
        player.message("You join the two halves of the certificate.")
        return true
    }

    private suspend fun QueueTask.finishAtKing(): Boolean {
        if (progress(player) == Progress.LEGACY_HAND_IN) {
            if (!player.inventory.contains(Items.BROKEN_SHIELD) || !player.inventory.contains(Items.BROKEN_SHIELD_765)) {
                chatNpc("Bring both halves you recovered.")
                return false
            }
            player.inventory.remove(Items.BROKEN_SHIELD)
            player.inventory.remove(Items.BROKEN_SHIELD_765)
        } else if (!player.inventory.remove(Items.CERTIFICATE).hasSucceeded()) {
            chatNpc("I'll need the completed certificate from the museum.")
            return false
        }
        return true
    }

    private fun owns(player: Player, item: Int) = Possessions.owns(player, setOf(item))

    private fun giveInInventory(player: Player, item: Int): Boolean {
        if (player.inventory.add(item).hasSucceeded()) return true
        player.message("You need a free inventory space.")
        return false
    }
}
