package gg.rsmod.plugins.content.items.holidayitems

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.items.books.Book
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import kotlin.math.abs

/**
 * Audit 30-12-2026: Faruq's Tools for Games in Al Kharid sold twelve tools of which every button was dead. Behaviour from the RuneScape
 * Wiki pages of each tool (Ticker, Timepiece, Starting horn, Marker seeds, Orb of counting, Magic skullball, Voting hat, Empty bag
 * caller; all released 15 July 2009) and Faruq's toolonomicon. "Friends" = the members of the friends chat the player is in.
 */
object FaruqTools {
    /** OSRS Crier bell. */
    const val CRIER_BELL = 25340

    val TICKS = AttributeKey<Int>(persistenceKey = "faruq_ticker")
    val TIME_TOTAL = AttributeKey<Int>(persistenceKey = "faruq_timepiece")
    /** World cycle the running timepiece was started on; it does not run on while its owner is away. */
    val TIME_SINCE = AttributeKey<Int>()
    private val NEXT_PLANT = AttributeKey<Int>()
    private val NEXT_CALL = AttributeKey<Int>()
    private val NEXT_RACE = AttributeKey<Int>()
    private val PLANT_OWNER = AttributeKey<String>()

    /** Wiki: "up to 1000. The next tick after 1000 resets to 0". */
    fun nextTick(count: Int): Int = if (count >= 1000) 0 else count + 1

    /** Days, hours, minutes and seconds, only the ones that count. */
    fun duration(ticks: Int): String {
        val seconds = ticks.toLong() * 600 / 1000
        val parts = listOf(seconds / 86_400 to "day", seconds / 3600 % 24 to "hour", seconds / 60 % 60 to "minute", seconds % 60 to "second")
        return parts.filter { it.first > 0 }.ifEmpty { listOf(0L to "second") }
            .joinToString(", ") { (n, name) -> "$n $name${if (n == 1L) "" else "s"}" }
    }

    fun elapsed(player: Player): Int =
        (player.attr[TIME_TOTAL] ?: 0) + (player.attr[TIME_SINCE]?.let { player.world.currentCycle - it } ?: 0)

    /** The friends chat members, or null with a message when there is no channel. */
    fun friends(player: Player): List<Player>? =
        player.world.friendsChat.channelOf(player)?.members() ?: run {
            player.message("You need to be in a Friends Chat channel to do that.")
            null
        }

    fun swap(player: Player, slot: Int, from: Int, to: Int) {
        if (player.inventory[slot]?.id == from) player.inventory[slot] = Item(to)
    }

    // ---- Ring of seeking (hide 15078, seek 15080, both 15082)
    /** Wiki: "Every 15 ticks" a seeking ring tells whether a hiding one is within "a 21x21 tile area centred on the seeker". */
    const val SEEK_TICKS = 15
    private const val SEEK_RADIUS = 10
    val SEEKING = intArrayOf(Items.RING_OF_SEEKING_SEEK, Items.RING_OF_SEEKING_BOTH)
    val HIDING = intArrayOf(Items.RING_OF_SEEKING_HIDE, Items.RING_OF_SEEKING_BOTH)

    fun wearsRing(player: Player, rings: IntArray): Boolean = player.equipment[EquipmentType.RING.id]?.id in rings.toList()

    fun inReach(seeker: Tile, hider: Tile): Boolean =
        seeker.height == hider.height && maxOf(abs(seeker.x - hider.x), abs(seeker.z - hider.z)) <= SEEK_RADIUS

    /** Only members of the seeker's own friends chat are found. */
    fun seek(player: Player) {
        val near = player.world.friendsChat.channelOf(player)?.members().orEmpty()
            .any { it !== player && wearsRing(it, HIDING) && inReach(player.tile, it.tile) }
        player.message(if (near) "The ring of seeking shakes gently." else "The ring of seeking remains still and silent.")
    }

    // ---- Empty bag caller
    enum class Check(val label: String) { PACK("an empty backpack"), WORN("no worn equipment"), BOTH("an empty backpack and no worn equipment") }

    /** The bag caller itself is in the pack, so it does not count. */
    fun proves(player: Player, check: Check): Boolean {
        val pack = player.inventory.rawItems.none { it != null && it.id != Items.EMPTY_BAG_CALLER }
        val worn = player.equipment.rawItems.none { it != null }
        return when (check) { Check.PACK -> pack; Check.WORN -> worn; Check.BOTH -> pack && worn }
    }

    fun call(player: Player, check: Check) {
        if (tooSoon(player, NEXT_CALL, 17)) return
        val members = friends(player) ?: return
        if (!proves(player, check)) {
            player.message("The bag caller can't prove that you don't have ${if (check == Check.PACK) "items" else "equipment"} when you do.")
            return
        }
        members.forEach { it.message("${name(player)}'s bag caller proves: ${check.label}.") }
    }

    // ---- Orb of counting
    data class Count(val red: Int, val blue: Int, val none: Int, val away: Int)

    fun count(player: Player, members: List<Player>, nearby: Boolean): Count {
        val (here, away) = members.partition { !nearby || (it.tile.height == player.tile.height && maxOf(Math.abs(it.tile.x - player.tile.x), Math.abs(it.tile.z - player.tile.z)) <= 10) }
        val hats = here.map { it.equipment[EquipmentType.HEAD.id]?.id }
        val red = hats.count { it == Items.VOTING_HAT_RED }
        val blue = hats.count { it == Items.VOTING_HAT_BLUE }
        return Count(red, blue, here.size - red - blue, away.size)
    }

    fun vote(player: Player, nearby: Boolean) {
        if (tooSoon(player, NEXT_CALL, 17)) return
        val members = friends(player) ?: return
        val c = count(player, members, nearby)
        val won = if (c.red > c.blue) "Red wins." else if (c.blue > c.red) "Blue wins." else "It is a draw."
        members.forEach {
            it.message("${name(player)} calls a vote. Red: ${c.red}, blue: ${c.blue}. $won")
            it.message("Not wearing a hat: ${c.none}." + if (nearby) " Too far away: ${c.away}." else "")
        }
    }

    // ---- Magic skullball (Wiki: twelve long answers, the activities and the colours)
    val YES_NO = listOf("Yes.", "No.")
    val LONG = listOf(
        "Absolutely.", "Ask again another time.", "Certainly.", "Definitely not.", "Doubtful.", "Highly likely.", "It could happen.", "Maybe.",
        "Not a chance.", "Surely not.", "Without a doubt.", "You already know the answer.",
    )
    val ACTIVITIES = listOf(
        "Go fishing.", "Go mining.", "Cook something tasty.", "Chop some trees.", "Train your combat skills.", "Do a Slayer assignment.", "Go hunting.",
        "Visit the Barrows.", "Tend to your farm.", "Run some laps of an Agility course.", "Do a quest.", "Play Castle Wars.", "Craft some runes.", "Solve a clue scroll.",
    )
    val COLOURS = listOf("Black.", "Blue.", "Green.", "Orange.", "Red.", "Yellow.", "Purple.", "White.")
    val ANSWERS = mapOf(
        Items.MAGIC_SKULLBALL_YESNO to YES_NO, Items.MAGIC_SKULLBALL_LONG to LONG,
        Items.MAGIC_SKULLBALL_ACTIVITIES to ACTIVITIES, Items.MAGIC_SKULLBALL_COLOURS to COLOURS,
    )

    fun ask(player: Player, item: Int, friends: Boolean) {
        val answer = ANSWERS[item]?.random() ?: return
        if (!friends) {
            player.message("The skullball says: $answer")
            return
        }
        if (tooSoon(player, NEXT_CALL, 8)) return
        friends(player)?.forEach { it.message("${name(player)}'s skullball says: $answer") }
    }

    suspend fun chooseAnswers(task: QueueTask, player: Player, slot: Int, item: Int) {
        val pick = task.options("Yes or no", "Long answers", "Activities", "Colours", title = "What should the skullball answer with?")
        val to = when (pick) {
            1 -> Items.MAGIC_SKULLBALL_YESNO
            2 -> Items.MAGIC_SKULLBALL_LONG
            3 -> Items.MAGIC_SKULLBALL_ACTIVITIES
            4 -> Items.MAGIC_SKULLBALL_COLOURS
            else -> return
        }
        swap(player, slot, item, to)
    }

    // ---- Marker seeds: a plant every 10 seconds, none within 10 squares of another, 6 minutes or until the planter logs out
    const val PLANT_TICKS = 600
    const val PLANT_WAIT = 17
    val PLANTS = mapOf(
        Direction.NORTH to Npcs.MARKER_PLANT_N, Direction.NORTH_EAST to Npcs.MARKER_PLANT_NE, Direction.EAST to Npcs.MARKER_PLANT_E,
        Direction.SOUTH_EAST to Npcs.MARKER_PLANT_SE, Direction.SOUTH to Npcs.MARKER_PLANT_S, Direction.SOUTH_WEST to Npcs.MARKER_PLANT_SW,
        Direction.WEST to Npcs.MARKER_PLANT_W, Direction.NORTH_WEST to Npcs.MARKER_PLANT_NW,
    )
    val PLANT_IDS = PLANTS.values.toSet() + Npcs.MARKER_PLANT

    fun plant(player: Player, npc: Int) {
        val world = player.world
        if (player.isDead()) return
        if (tooSoon(player, NEXT_PLANT, PLANT_WAIT)) return
        var close = false
        world.npcs.forEach { if (it.id in PLANT_IDS && it.tile.isWithinRadius(player.tile, 10)) close = true }
        if (close) {
            player.message("There is already a marker plant close by.")
            return
        }
        val plant = Npc(npc, player.tile, world)
        plant.respawns = false
        plant.walkRadius = 0
        plant.attr[PLANT_OWNER] = player.username
        world.spawn(plant)
        world.queue {
            var left = PLANT_TICKS
            while (left > 0 && player.isOnline && plant.isSpawned()) {
                wait(10)
                left -= 10
            }
            if (plant.isSpawned()) world.remove(plant)
        }
    }

    /** The planter may pull it up. */
    fun removePlant(player: Player, plant: Npc) {
        if (plant.attr[PLANT_OWNER] == player.username) player.world.remove(plant) else player.message("This isn't your marker plant.")
    }

    // ---- Starting horn: the Master of Races holds everybody of the friends chat who wears racing boots, and lets them go together
    const val RACE_RANGE = 10

    fun racers(player: Player, members: List<Player>): List<Player> = members.filter {
        it.tile.isWithinRadius(player.tile, RACE_RANGE) && it.equipment[EquipmentType.BOOTS.id]?.id == Items.RACING_BOOTS && !it.isDead() &&
            safe(it)
    }

    private fun safe(player: Player) = AreaState.isSafe(player.tile, player.world.gameContext.home)

    fun race(player: Player) {
        val world = player.world
        if (!safe(player)) {
            player.message("A race can only be started in a safe area.")
            return
        }
        val members = friends(player) ?: return
        if (tooSoon(player, NEXT_RACE, 25)) return
        val racers = racers(player, members)
        val imp = Npc(Npcs.MASTER_OF_RACES, player.tile.transform(0, 1), world)
        imp.respawns = false
        imp.walkRadius = 0
        world.spawn(imp)
        world.queue {
            // Held by standing them still each tick: a freeze would leave its immunity behind, a free pass against ice spells.
            for (tick in 0..6) {
                if (tick == 0) imp.forceChat("Ready!") else if (tick == 3) imp.forceChat("Set!") else if (tick == 6) imp.forceChat("Go!")
                if (tick < 6) racers.forEach { if (it.isOnline && safe(it)) it.stopMovement() }
                wait(1)
            }
            wait(3)
            if (imp.isSpawned()) world.remove(imp)
        }
    }

    private fun tooSoon(player: Player, key: AttributeKey<Int>, ticks: Int): Boolean {
        val now = player.world.currentCycle
        if ((player.attr[key] ?: 0) > now) {
            player.message("You cannot do that yet.")
            return true
        }
        player.attr[key] = now + ticks
        return false
    }

    fun name(player: Player): String = gg.rsmod.util.Misc.formatForDisplay(player.username)

    // ---- Faruq's toolonomicon, the entries of the book in its own order
    val TOOLONOMICON: Book by lazy {
        Book.fromText(
            "Faruq's toolonomicon",
            """
            Being the book of the names for the Tools for Games.

            Magic skullball

            The skullball predicts the future, suggests what to do today or recommends a colour. Choose the kind of answers first, then ask it for yourself or for your friends chat.

            Voting hat and Orb of counting

            A voting hat turns from red to blue and back. Agree on a colour for each choice, put the hats on and let the orb count them, nearby or in the whole world.

            Racing boots and Starting horn

            Everybody who wants to race wears racing boots. Blow the horn and the Master of Races holds the racers until he lets them all go together.

            Marker seeds

            Plants to mark a place or a direction. They cannot be grown too close together or too often, and they wither when you leave.

            Empty bag caller

            Proves to your friends that you carry nothing, wear nothing, or both. It does not stop anybody from handing you something afterwards, so ask for a new check often.

            Timepiece

            Keeps track of the time. Start it, pause it, read it, or tell your friends.

            Ticker

            Counts to any number up to a thousand. Tick it, read it, or tell your friends.
            """.trimIndent(),
        )
    }
}
