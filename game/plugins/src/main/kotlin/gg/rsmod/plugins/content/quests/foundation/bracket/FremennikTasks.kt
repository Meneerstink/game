package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.items.EnchantedLyre
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.QuestFights
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikCouncil.Trial
import java.util.concurrent.ThreadLocalRandom

/** The work behind the seven votes: the keg, the lyre, the talisman, the maze, the seer's house and the cellar. */
object FremennikTasks {
    val KOSCHEI_LANDING = Tile(2671, 10099, 2)
    internal val DRAUGEN_SPOT = Tile(2672, 3640, 0)

    suspend fun QueueTask.task(trial: Trial) {
        when (trial) {
            Trial.MANNI -> drinkingContest()
            Trial.OLAF -> chatNpc(
                "Cut a branch from the swaying tree in the south-east and carve it with a knife. Lalli the troll has the golden fleece; spin it for the strings. Then play on the stage behind the longhall.",
                npc = Npcs.OLAF_THE_BARD, facialExpression = FacialExpression.CALM_TALK,
            )
            Trial.SIGMUND -> sigmund()
            Trial.SIGLI -> sigli()
            Trial.SWENSEN -> chatNpc("The ladder is in my house. My own name shows the way, one letter for each room: south, west, east, north, south, east, north.", npc = Npcs.SWENSEN_THE_NAVIGATOR, facialExpression = FacialExpression.CALM_TALK)
            Trial.PEER -> chatNpc("Bring nothing with you: no items, nothing worn. I can put it all in the bank for you. The west door has a lock with a riddle.", npc = Npcs.PEER_THE_SEER, facialExpression = FacialExpression.CALM_TALK)
            Trial.THORVALD -> chatNpc("The ladder is behind me. Leave weapons, armour and runes behind.", npc = Npcs.THORVALD_THE_WARRIOR, facialExpression = FacialExpression.ANGRY)
        }
    }

    /** Takes all of [take] and gives all of [give], or nothing at all. */
    internal fun swap(player: Player, take: List<Int>, give: List<Int>): Boolean {
        val inventory = player.inventory
        if (take.groupingBy { it }.eachCount().any { (item, amount) -> inventory.getItemCount(item) < amount }) return false
        if (inventory.freeSlotCount + take.size < give.size) {
            player.message("You don't have enough inventory space.")
            return false
        }
        take.forEach { inventory.remove(it) }
        give.forEach { inventory.add(it) }
        return true
    }

    // ---- Sigmund and Sigli -----------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.sigmund() {
        if (swap(player, listOf(Items.EXOTIC_FLOWER), emptyList())) {
            chatPlayer("Here is your flower.")
            chatNpc("Incredible! You have the heart of a merchant. You have my vote.", npc = Npcs.SIGMUND_THE_MERCHANT, facialExpression = FacialExpression.HAPPY)
            FremennikCouncil.vote(player, Trial.SIGMUND)
        } else {
            chatNpc("I heard that the sailor on our docks came back with a rare flower. He will want something for it, and so will everyone after him.", npc = Npcs.SIGMUND_THE_MERCHANT, facialExpression = FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.sigli() {
        if (FremennikCouncil.has(player, "DRAUGEN_SLAIN")) {
            player.inventory.remove(Items.HUNTERS_TALISMAN_3697)
            chatPlayer("The Draugen is dead.")
            chatNpc("I felt its spirit leave. You are a true hunter; you have my vote.", npc = Npcs.SIGLI_THE_HUNTSMAN, facialExpression = FacialExpression.HAPPY)
            FremennikCouncil.vote(player, Trial.SIGLI)
            return
        }
        if (!FremennikCouncil.owns(player, Items.HUNTERS_TALISMAN) && !FremennikCouncil.give(player, Items.HUNTERS_TALISMAN)) return
        chatNpc("This talisman is bound to the beast. Use it to locate the Draugen; when it is near, be ready to fight.", npc = Npcs.SIGLI_THE_HUNTSMAN, facialExpression = FacialExpression.CALM_TALK)
    }

    fun locate(player: Player) {
        if (!FremennikCouncil.started(player, Trial.SIGLI) || FremennikCouncil.has(player, "DRAUGEN_SLAIN")) {
            player.message("The talisman is silent.")
            return
        }
        if (player.tile.height == 0 && player.tile.isWithinRadius(DRAUGEN_SPOT, 5)) {
            player.message("The Draugen is nearby, be careful!")
            FremennikTrials.setStage(player, 2)
            QuestFights.start(player, FremennikTrials, 2)
            return
        }
        player.message("The talisman pulls you to the ${direction(player.tile, DRAUGEN_SPOT)}.")
    }

    internal fun direction(from: Tile, to: Tile): String {
        val dx = to.x - from.x
        val dz = to.z - from.z
        val ns = if (dz > 0) "north" else "south"
        val ew = if (dx > 0) "east" else "west"
        return when {
            Math.abs(dz) > 2 * Math.abs(dx) -> ns
            Math.abs(dx) > 2 * Math.abs(dz) -> ew
            else -> "$ns-$ew"
        }
    }

    // ---- Manni ------------------------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.drinkingContest() {
        val manni = Npcs.MANNI_THE_REVELLER
        if (!player.inventory.contains(Items.KEG_OF_BEER)) {
            chatNpc("Take a keg of beer from a table here in the longhall and we can begin.", npc = manni, facialExpression = FacialExpression.HAPPY)
            return
        }
        chatNpc("You have your keg. Ready?", npc = manni, facialExpression = FacialExpression.HAPPY)
        if (options("Yes, let's drink.", "Not yet.") != 1 || !swap(player, listOf(Items.KEG_OF_BEER), emptyList())) return
        val swapped = FremennikCouncil.has(player, "KEG_SWAPPED")
        FremennikCouncil.clear(player, "KEG_SWAPPED")
        player.animate(1330)
        wait(4)
        if (swapped) {
            chatPlayer("Ish that all? I hardly feel it.", facialExpression = FacialExpression.HAPPY)
            chatNpc("I can hardly... shtand. You win, outerlander! You have my vote.", npc = manni, facialExpression = FacialExpression.HAPPY)
            FremennikCouncil.vote(player, Trial.MANNI)
        } else {
            chatPlayer("I don't feel sho good...", facialExpression = FacialExpression.WORRIED)
            chatNpc("Ha! No outerlander can beat a Fremennik that way. Come back when you can hold your drink.", npc = manni, facialExpression = FacialExpression.HAPPY)
            player.message("There must be another way. Perhaps with a weaker beer, while everybody looks the other way.")
        }
    }

    suspend fun QueueTask.workman() {
        val npc = Npcs.COUNCIL_WORKMAN
        chatNpc("Phew, thirsty work. I would give anything for a beer.", npc = npc, facialExpression = FacialExpression.CALM_TALK)
        val beer = listOf(Items.BEER, Items.BEER_3803).firstOrNull { player.inventory.contains(it) } ?: return
        if (options("Give him your beer.", "Keep it.") != 1) return
        if (swap(player, listOf(beer), listOf(Items.STRANGE_OBJECT))) {
            chatNpc("You are a hero! Here, take one of these. It burns, and then it bangs. I use them to scare the birds.", npc = npc, facialExpression = FacialExpression.HAPPY)
        }
    }

    suspend fun QueueTask.salesman() {
        val npc = Npcs.POISON_SALESMAN
        chatPlayer("I need to win a drinking contest against a Fremennik.")
        chatNpc("Then you need my low alcohol beer. Looks like beer, tastes a bit like beer. A keg is 250 coins.", npc = npc, facialExpression = FacialExpression.HAPPY)
        if (options("Buy a keg (250 coins).", "No thanks.") != 1) return
        when {
            player.inventory.getItemCount(Items.COINS_995) < 250 -> chatPlayer("I don't have enough coins.", facialExpression = FacialExpression.SAD)
            FremennikCouncil.give(player, Items.LOW_ALCOHOL_KEG) -> player.inventory.remove(Items.COINS_995, 250)
        }
    }

    fun lightObject(player: Player) {
        if (swap(player, listOf(Items.STRANGE_OBJECT), listOf(Items.LIT_STRANGE_OBJECT))) player.message("You light the fuse. You had better put it somewhere quickly.")
    }

    fun distract(player: Player) {
        if (!swap(player, listOf(Items.LIT_STRANGE_OBJECT), emptyList())) return
        player.message("You put the lit object in the pipe. BANG! Everybody looks up from their drink.")
        FremennikCouncil.set(player, "DISTRACTED")
    }

    fun swapKeg(player: Player) {
        when {
            !FremennikCouncil.started(player, Trial.MANNI) -> player.message("You have no reason to do that.")
            FremennikCouncil.has(player, "KEG_SWAPPED") -> player.message("You already swapped the beer in a keg.")
            !FremennikCouncil.has(player, "DISTRACTED") -> player.message("People would see you do that. You need to distract them first.")
            swap(player, listOf(Items.KEG_OF_BEER, Items.LOW_ALCOHOL_KEG), listOf(Items.KEG_OF_BEER)) -> {
                FremennikCouncil.clear(player, "DISTRACTED")
                FremennikCouncil.set(player, "KEG_SWAPPED")
                player.message("You empty the keg and fill it with the low alcohol beer.")
            }
        }
    }

    // ---- Olaf: the lyre ---------------------------------------------------------------------------------------------------------

    fun cutBranch(player: Player) {
        if (!player.inventory.contains(Items.KNIFE)) {
            player.message("You need a knife to cut a branch from this tree.")
            return
        }
        player.queue {
            player.animate(1248)
            wait(3)
            if (FremennikCouncil.give(player, Items.BRANCH)) player.message("You cut a branch from the strangely musical tree.")
        }
    }

    private fun canCraft(player: Player, skill: Int, level: Int, what: String): Boolean {
        if (player.skills.getCurrentLevel(skill) >= level) return true
        player.message("You need a ${if (skill == Skills.CRAFTING) "Crafting" else "Fletching"} level of $level to $what.")
        return false
    }

    fun carve(player: Player) {
        if (!canCraft(player, Skills.CRAFTING, 40, "carve this branch")) return
        player.animate(1248)
        if (swap(player, listOf(Items.BRANCH), listOf(Items.UNSTRUNG_LYRE))) player.message("You carve the branch into the shape of a lyre.")
    }

    fun spinFleece(player: Player) {
        player.animate(896)
        if (swap(player, listOf(Items.GOLDEN_FLEECE), listOf(Items.GOLDEN_WOOL))) player.message("You spin the golden fleece into golden wool.")
    }

    fun string(player: Player) {
        if (!canCraft(player, Skills.FLETCHING, 25, "string this lyre")) return
        if (swap(player, listOf(Items.UNSTRUNG_LYRE, Items.GOLDEN_WOOL), listOf(Items.LYRE))) player.message("You string the lyre with the golden wool.")
    }

    fun enchant(player: Player, fish: Int) {
        // After the trials the offering charges the lyre for the Rellekka teleport (EnchantedLyre).
        if (FremennikTrials.isFinished(player)) {
            val answer = EnchantedLyre.offerOne(player, EnchantedLyre.Fish.values().first { it.raw == fish })
            if (!answer.startsWith("I offer")) player.message(answer)
            return
        }
        if (swap(player, listOf(Items.LYRE, fish), listOf(Items.ENCHANTED_LYRE))) player.message("The altar takes your offering. Your lyre feels different.")
        else player.message("The Fossegrimen wants a fish, and a lyre to bless.")
    }

    private val STEW = linkedMapOf(Items.ONION to "an onion", Items.POTATO to "a potato", Items.CABBAGE to "a cabbage", Items.PET_ROCK to "your pet rock")

    val stewItems: Set<Int> get() = STEW.keys

    suspend fun QueueTask.lalli() {
        val npc = Npcs.LALLI
        FremennikCouncil.set(player, "LALLI_MET")
        when {
            FremennikCouncil.has(player, "FLEECE") -> {
                val lost = listOf(Items.GOLDEN_FLEECE, Items.GOLDEN_WOOL, Items.LYRE, Items.ENCHANTED_LYRE).none { FremennikCouncil.owns(player, it) }
                if (!lost) {
                    chatNpc("Human make good soup. Lalli happy.", npc = npc, facialExpression = FacialExpression.HAPPY)
                    return
                }
                chatNpc("Human lose golden wool? Lalli sell more. One thousand coins.", npc = npc, facialExpression = FacialExpression.THINKING)
                if (options("Pay 1,000 coins.", "No thanks.") != 1) return
                if (player.inventory.getItemCount(Items.COINS_995) < 1_000) chatPlayer("I don't have enough coins.", facialExpression = FacialExpression.SAD)
                else if (FremennikCouncil.give(player, Items.GOLDEN_FLEECE)) player.inventory.remove(Items.COINS_995, 1_000)
            }
            STEW.keys.all { FremennikCouncil.has(player, "STEW_$it") } -> {
                chatNpc("Mmm! Stone soup best soup Lalli ever taste! Human take golden fleece.", npc = npc, facialExpression = FacialExpression.HAPPY)
                if (FremennikCouncil.give(player, Items.GOLDEN_FLEECE)) FremennikCouncil.set(player, "FLEECE")
            }
            else -> {
                chatPlayer("May I have some golden wool from your sheep?")
                chatNpc("No! Humans always want to steal from Lalli. The other human said so, the one with the pet rock.", npc = npc, facialExpression = FacialExpression.ANGRY)
                val missing = STEW.filterKeys { !FremennikCouncil.has(player, "STEW_$it") }.values.joinToString(", ")
                chatPlayer("What if I make you soup from a stone?")
                chatNpc("Soup from stone? Stew pot is there. Show Lalli!", npc = npc, facialExpression = FacialExpression.THINKING)
                player.message("The stew still needs: $missing.")
            }
        }
    }

    suspend fun QueueTask.petRock() {
        if (FremennikCouncil.owns(player, Items.PET_ROCK) || FremennikCouncil.has(player, "STEW_${Items.PET_ROCK}")) {
            chatNpc("Put the rock in Lalli's stew with an onion, a potato and a cabbage. He will believe anything.", npc = Npcs.ASKELADDEN, facialExpression = FacialExpression.HAPPY)
            return
        }
        chatPlayer("Lalli does not want to give me his golden wool.")
        chatNpc("Trolls are not clever. Take my pet rock and tell him you can make soup from it.", npc = Npcs.ASKELADDEN, facialExpression = FacialExpression.HAPPY)
        FremennikCouncil.give(player, Items.PET_ROCK)
    }

    fun addToStew(player: Player, item: Int) {
        if (!FremennikCouncil.started(player, Trial.OLAF) || FremennikCouncil.has(player, "FLEECE") || FremennikCouncil.has(player, "STEW_$item")) {
            player.message("The stew does not need that.")
            return
        }
        if (!swap(player, listOf(item), emptyList())) return
        FremennikCouncil.set(player, "STEW_$item")
        player.message("You put ${STEW.getValue(item)} in the stew.")
        if (STEW.keys.all { FremennikCouncil.has(player, "STEW_$it") }) player.message("The stew is ready. Tell Lalli about it.")
    }

    /** The stage at the back of the longhall (the floor of tiles 2656-2662, 3682-3685). */
    internal fun onStage(tile: Tile): Boolean = tile.height == 0 && tile.x in 2656..2664 && tile.z in 3682..3685

    suspend fun QueueTask.stageDoor(door: GameObject) {
        val allowed = FremennikTrials.isFinished(player) || FremennikCouncil.voted(player, Trial.OLAF) || player.inventory.contains(Items.LYRE) || player.inventory.contains(Items.ENCHANTED_LYRE)
        if (player.tile.x >= door.tile.x && !allowed) {
            chatNpc("Only musicians may use the stage door. Where is your lyre?", npc = Npcs.OLAF_THE_BARD, facialExpression = FacialExpression.ANGRY)
            return
        }
        DoorCrossing.enter(this, player, door)
    }

    fun play(player: Player) {
        if (!onStage(player.tile) || !FremennikCouncil.started(player, Trial.OLAF)) {
            player.animate(1320)
            player.message("You play a short tune on the lyre.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            for (line in listOf("I will sing of a stranger from over the sea,", "who came to Rellekka, a Fremennik to be.", "With courage and music and friends at the side,", "the trials are won with the turn of the tide.")) {
                player.animate(1320)
                player.forceChat(line)
                wait(4)
            }
            FremennikCouncil.vote(player, Trial.OLAF)
        }
    }

    // ---- Swensen and Thorvald ---------------------------------------------------------------------------------------------------

    fun mazeSolved(player: Player) {
        if (FremennikCouncil.started(player, Trial.SWENSEN)) FremennikCouncil.vote(player, Trial.SWENSEN)
    }

    fun enterCellar(player: Player) {
        if (!FremennikCouncil.started(player, Trial.THORVALD)) {
            player.message(if (FremennikCouncil.voted(player, Trial.THORVALD)) "You have already passed this trial." else "Only those who take Thorvald's trial may go down there.")
            return
        }
        if (WaterfallDungeon.carriesWar(player)) {
            player.queue { chatNpc("No weapons, no armour, no runes. Koschei is fought with courage.", npc = Npcs.THORVALD_THE_WARRIOR, facialExpression = FacialExpression.ANGRY) }
            return
        }
        // The saved state first: without it stage 4 would read as an account of the old short version.
        FremennikCouncil.set(player, "CELLAR")
        FremennikTrials.setStage(player, 4)
        player.moveTo(KOSCHEI_LANDING) // NOT-QUEST-TRAVEL: the ladder to Koschei's cellar
        player.queue {
            wait(3)
            if (FremennikTrials.stage(player) == 4 && player.tile.height == KOSCHEI_LANDING.height) QuestFights.start(player, FremennikTrials, 4)
        }
    }

    // ---- Peer: the house --------------------------------------------------------------------------------------------------------

    private val BUCKETS = listOf(Items.EMPTY_BUCKET, Items._15THS_FULL_BUCKET, Items._25THS_FULL_BUCKET, Items._35THS_FULL_BUCKET, Items._45THS_FULL_BUCKET, Items.FULL_BUCKET)
    private val JUGS = listOf(Items.EMPTY_JUG, Items._13RDS_FULL_JUG, Items._23RDS_FULL_JUG, Items.FULL_JUG)
    val buckets: List<Int> get() = BUCKETS
    val jugs: List<Int> get() = JUGS

    val HOUSE_ITEMS: Set<Int> =
        setOf(Items.MAGNET_3718, Items.THREAD_3719, Items.PICK, Items.SHIP_TOY, Items.OLD_RED_DISK) + (Items.FULL_BUCKET..Items.STICKY_RED_GOOP)

    private val ANSWERS = listOf("LIFE", "MIND", "TIME", "WIND")
    private val RIDDLES =
        listOf(
            listOf("My first is in the well, but not at sea.", "My second in 'I', but not in 'me'.", "My third is in flies, but insects not found.", "My last is in earth, but not in the ground.", "My whole when stolen from you, caused you death.", "What am I?"),
            listOf("My first is in mage, but not in wizard.", "My second in goblin, and also in lizard.", "My third is in night, but not in the day.", "My last is in fields, but not in the hay.", "My whole is the most powerful tool you will ever possess.", "What am I?"),
            listOf("My first is in water, and also in tea.", "My second in fish, but not in the sea.", "My third in mountains, but not underground.", "My last is in strike, but not in pound.", "My whole crushes mountains, drains rivers, and destroys", "civilisations. All that live fear my passing. What am I?"),
            listOf("My first is in wizard, but not in a mage.", "My second in jail, but not in a cage.", "My third is in anger, but not in a rage.", "My last in a drawing, but not on a page.", "My whole helps to make bread, let birds fly and boats sail.", "What am I?"),
        )

    const val LOCK = 298
    private val lettersKey = AttributeKey<IntArray>()

    private fun riddle(player: Player): Int {
        RIDDLES.indices.firstOrNull { FremennikCouncil.has(player, "RIDDLE_$it") }?.let { return it }
        return ThreadLocalRandom.current().nextInt(RIDDLES.size).also { FremennikCouncil.set(player, "RIDDLE_$it") }
    }

    suspend fun QueueTask.westDoor(door: GameObject) {
        val inside = player.tile.z < door.tile.z
        if (inside) {
            if (DoorCrossing.enter(this, player, door)) clearHouse(player)
            return
        }
        if (!FremennikCouncil.started(player, Trial.PEER)) {
            player.message("This door is locked tightly shut.")
            return
        }
        if (!FremennikCouncil.has(player, "RIDDLE_SOLVED")) {
            messageBox("There is a combination lock on this door. Above the lock you can see that there is a metal plaque with a riddle on it.")
            when (options("Read the riddle", "Solve the riddle", "Forget it")) {
                1 -> RIDDLES[riddle(player)].chunked(3).forEach { messageBox(*it.toTypedArray()) }
                2 -> openLock(player)
            }
            return
        }
        if (!player.inventory.isEmpty || !player.equipment.isEmpty) {
            chatNpc("You may take nothing into my house. I can deposit your belongings in the bank for you.", npc = Npcs.PEER_THE_SEER, facialExpression = FacialExpression.CALM_TALK)
            return
        }
        DoorCrossing.enter(this, player, door)
    }

    suspend fun QueueTask.eastDoor(door: GameObject) {
        if (player.tile.z >= door.tile.z || !player.inventory.contains(Items.SEERS_KEY)) {
            player.message("This door is locked tightly shut.")
            return
        }
        if (!DoorCrossing.enter(this, player, door)) return
        clearHouse(player)
        FremennikCouncil.vote(player, Trial.PEER)
        chatNpc("Incredible! To have solved my puzzle so quickly! I have no choice but to vote in your favour!", npc = Npcs.PEER_THE_SEER, facialExpression = FacialExpression.HAPPY)
    }

    internal fun clearHouse(player: Player) {
        for (item in HOUSE_ITEMS) while (player.inventory.contains(item)) if (!player.inventory.remove(item).hasSucceeded()) break
    }

    private fun openLock(player: Player) {
        player.attr[lettersKey] = IntArray(4)
        for (varc in 618..621) player.setVarc(varc, 0)
        player.openInterface(LOCK, InterfaceDestination.MAIN_SCREEN)
    }

    /** The client turns its own letters; the server keeps the same count. */
    fun turn(player: Player, letter: Int, by: Int) {
        val letters = player.attr[lettersKey] ?: return
        letters[letter] = Math.floorMod(letters[letter] + by, 26)
    }

    fun enterLock(player: Player) {
        val letters = player.attr[lettersKey] ?: return
        val word = letters.map { 'A' + it }.joinToString("")
        closeLock(player)
        if (word == ANSWERS[riddle(player)]) {
            FremennikCouncil.set(player, "RIDDLE_SOLVED")
            player.message("You have solved the riddle!")
        } else {
            player.message("You have failed to solve the riddle.")
        }
    }

    fun closeLock(player: Player) {
        player.attr.remove(lettersKey)
        player.closeInterface(LOCK)
    }

    fun search(player: Player, item: Int, found: String) {
        when {
            !FremennikCouncil.started(player, Trial.PEER) || player.inventory.contains(item) -> player.message("You find nothing of interest.")
            FremennikCouncil.give(player, item) -> player.message(found)
        }
    }

    /** The cupboard and the chest hold the bucket and the jug as long as the player carries none, full or empty. */
    fun searchVessel(player: Player, vessels: List<Int>, name: String) =
        if (vessels.any { player.inventory.contains(it) }) player.message("You find nothing of interest.") else search(player, vessels.first(), "You find $name.")

    fun fill(player: Player, item: Int) {
        val row = if (item in BUCKETS) BUCKETS else JUGS
        if (item == row.last()) player.message("It is already full.")
        else if (swap(player, listOf(item), listOf(row.last()))) player.message("You fill the ${if (row === BUCKETS) "bucket" else "jug"} from the tap.")
    }

    fun empty(player: Player, item: Int) {
        val row = if (item in BUCKETS) BUCKETS else JUGS
        if (item != row.first() && swap(player, listOf(item), listOf(row.first()))) player.message("You empty the ${if (row === BUCKETS) "bucket" else "jug"} down the drain.")
    }

    /** What stays in the first and arrives in the second vessel. */
    internal fun poured(from: Int, to: Int, room: Int): Pair<Int, Int> = minOf(from, room - to).let { from - it to to + it }

    internal fun pour(player: Player, bucket: Int, jug: Int, bucketIntoJug: Boolean): Boolean {
        val b = BUCKETS.indexOf(bucket)
        val j = JUGS.indexOf(jug)
        val (newBucket, newJug) = if (bucketIntoJug) poured(b, j, 3) else poured(j, b, 5).let { it.second to it.first }
        if (newBucket == b && newJug == j) return false
        return swap(player, listOf(bucket, jug), listOf(BUCKETS[newBucket], JUGS[newJug]))
    }

    fun combineVessels(player: Player, bucket: Int, jug: Int) {
        val toJug = BUCKETS.indexOf(bucket) > 0 && jug != JUGS.last()
        val toBucket = JUGS.indexOf(jug) > 0 && bucket != BUCKETS.last()
        when {
            toJug && toBucket ->
                player.queue {
                    val choice = options("Pour the bucket into the jug.", "Pour the jug into the bucket.")
                    if (choice in 1..2) pour(player, bucket, jug, bucketIntoJug = choice == 1)
                }
            toJug || toBucket -> pour(player, bucket, jug, bucketIntoJug = toJug)
            else -> player.message("There is nothing to pour.")
        }
    }

    fun weigh(player: Player, bucket: Int) {
        if (bucket != Items._45THS_FULL_BUCKET) {
            player.message("The bucket is the wrong weight. The chest stays shut.")
        } else if (!FremennikCouncil.started(player, Trial.PEER) || listOf(Items.VASE_3734, Items.VASE_OF_WATER, Items.FROZEN_VASE, Items.SEALED_VASE, Items.SEALED_VASE_3739, Items.FROZEN_KEY, Items.SEERS_KEY).any { player.inventory.contains(it) }) {
            player.message("The chest is empty.")
        } else if (swap(player, listOf(bucket), listOf(Items.EMPTY_BUCKET, Items.VASE_3734))) {
            player.message("The bucket has exactly the right weight. The chest opens and you find a strange vase.")
        }
    }

    fun mural(player: Player) {
        if (swap(player, listOf(Items.RED_DISK, Items.OLD_RED_DISK), listOf(Items.VASE_LID))) player.message("You put the two red disks in the mural. Something falls out: the lid of a vase.")
        else player.message("You need two matching disks for the holes in this mural.")
    }

    /** (item used, what it becomes, message) on the range and on the frozen table. */
    val RANGE =
        mapOf(
            Items.RED_HERRING to (Items.STICKY_RED_GOOP to "The herring was painted. The heat melts it into a sticky red goop."),
            Items.FROZEN_BUCKET to (Items.EMPTY_BUCKET to "The ice turns to steam."),
            Items.FROZEN_JUG to (Items.EMPTY_JUG to "The ice turns to steam."),
            Items.FROZEN_VASE to (Items.VASE_3734 to "The ice turns to steam."),
            Items.FROZEN_KEY to (Items.SEERS_KEY to "The heat of the range melts the ice around the key."),
        )
    val FREEZE =
        mapOf(
            Items.FULL_BUCKET to (Items.FROZEN_BUCKET to "The icy table immediately freezes the water in your bucket."),
            Items.FULL_JUG to (Items.FROZEN_JUG to "The icy table immediately freezes the water in your jug."),
            Items.VASE_OF_WATER to (Items.FROZEN_VASE to "The icy table immediately freezes the water in your vase."),
            Items.SEALED_VASE_3739 to (Items.FROZEN_KEY to "The water expands as it freezes and shatters the vase. You are left with a key encased in ice."),
        )

    fun change(player: Player, item: Int, result: Pair<Int, String>) {
        player.animate(883)
        if (swap(player, listOf(item), listOf(result.first))) player.message(result.second)
    }

    fun combine(player: Player, take: List<Int>, give: List<Int>, message: String) {
        if (swap(player, take, give)) player.message(message)
    }
}
