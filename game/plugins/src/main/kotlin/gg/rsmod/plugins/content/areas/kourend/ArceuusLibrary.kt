package gg.rsmod.plugins.content.areas.kourend

import com.google.gson.Gson
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import java.util.concurrent.ThreadLocalRandom

/**
 * The Arceuus Library (OSRS Wiki "Arceuus Library", 25-12-2026): Sam, Villia and Professor Gracklebone each want a book, the shelves hold them,
 * and a Book of Arcane Knowledge is the thanks. Donor: TSPS-241 `world/ArceuusLibrary.plugin.js` with RuneLite's Kourend Library data (353
 * shelves, five orders of sixteen books, a book on every 22nd shelf), copied to data/cfg/kourend/arceuus-library.json.
 *
 * The books move every 80 to 100 minutes. A search takes a copy: the same shelf gives another one until the books move.
 * The Varlamore Envoy needs The Depths of Despair, a quest this world does not have, so it is neither asked for nor found.
 */
object ArceuusLibrary {
    const val SAM = 15769
    const val GRACKLEBONE = 15768
    const val VILLIA = 15767
    const val BIBLIA = 15765
    val CUSTOMERS = listOf(SAM, GRACKLEBONE, VILLIA)

    const val EMPTY = "You don't find anything useful here."
    const val SHIFT = "<col=ef1020>You hear the shifting of books due to a mysterious force...or are you just hearing things?</col>"
    const val MAGIC_XP_PER_LEVEL = 15
    const val RUNECRAFT_XP_PER_LEVEL = 5

    /** The Varlamore Envoy (OSRS 21756). */
    const val ENVOY = 21756

    class Book(val itemId: Int = -1, val shortName: String = "", val description: String = "")

    private class Data(
        val step: Int = 22,
        val books: List<Book> = emptyList(),
        val bookcases: List<List<Int>> = emptyList(),
        val sequences: List<List<Int>> = emptyList(),
    )

    private val data: Data by lazy { kourendData("kourend/arceuus-library.json").reader().use { Gson().fromJson(it, Data::class.java) } }

    /** Shelf number -> tile; a few tiles carry two numbers. */
    val shelves: Map<Int, Tile> by lazy { data.bookcases.associate { (x, z, height, index) -> index to Tile(x, z, height) } }

    private val numbers: Map<Tile, List<Int>> by lazy { shelves.entries.groupBy({ it.value }, { it.key }) }

    /** OSRS item id -> book, without the Envoy. */
    val books: Map<Int, Book> by lazy { data.books.filter { it.itemId != ENVOY }.associateBy { it.itemId } }

    val orders: List<List<Int>> get() = data.sequences

    /** First shelves that never put two books on one tile. */
    val starts: List<Int> by lazy {
        shelves.keys.sorted().filter { zero -> data.sequences[0].indices.map { shelfAt(zero, it) }.toSet().size == data.sequences[0].size }
    }

    private fun shelfAt(zero: Int, position: Int): Tile? = shelves[(zero + position * data.step) % shelves.size]

    class Layout(val order: List<Int>, val zero: Int)

    @Volatile
    var layout: Layout? = null

    @Volatile
    private var movesAt = 0L

    fun shuffle(now: Long = System.currentTimeMillis()) {
        val random = ThreadLocalRandom.current()
        layout = Layout(orders[random.nextInt(orders.size)], starts[random.nextInt(starts.size)])
        movesAt = now + random.nextLong(80, 101) * 60_000
    }

    fun due(now: Long = System.currentTimeMillis()): Boolean = now >= movesAt

    /** The OSRS id of the book on the shelf at [tile], or null. */
    fun bookAt(tile: Tile): Int? {
        val now = layout ?: return null
        return numbers[tile].orEmpty().firstNotNullOfOrNull { number ->
            val offset = Math.floorMod(number - now.zero, shelves.size)
            if (offset % data.step == 0) now.order.getOrNull(offset / data.step) else null
        }?.takeIf { it in books }
    }

    fun shelfOf(book: Int): Tile? {
        val now = layout ?: return null
        val position = now.order.indexOf(book)
        return if (position < 0) null else shelfAt(now.zero, position)
    }

    fun inside(tile: Tile): Boolean = tile.x in 1600..1665 && tile.z in 3780..3835 && tile.height in 0..2

    /** What Biblia says: "bottom floor, north-eastern bay". The middle is the room between the two rows of shelves. */
    fun place(tile: Tile): String {
        val floor = listOf("bottom", "middle", "top").getOrElse(tile.height) { "top" }
        val middle = kotlin.math.abs(tile.x - 1632.5) <= 7 && kotlin.math.abs(tile.z - 3807.5) <= 7
        val bay = if (middle) "central area" else "${if (tile.z > 3807) "north" else "south"}-${if (tile.x > 1632) "eastern" else "western"} bay"
        return "$floor floor, $bay"
    }

    /** "npc:osrs book id" of the running request. */
    val REQUEST = AttributeKey<String>(persistenceKey = "arceuus_library_request")

    class Request(val customer: Int, val book: Book)

    fun request(player: Player): Request? {
        val (customer, book) = player.attr[REQUEST]?.split(':')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } ?: return null
        return Request(customer, books[book] ?: return null)
    }

    fun ask(player: Player, customer: Int): Book {
        val book = books.values.random()
        player.attr[REQUEST] = "$customer:${book.itemId}"
        return book
    }

    /** One customer's lines (OSRS Wiki Transcript:Sam / Villia / Professor Gracklebone). */
    class Lines(
        val hello: String,
        val wants: String,
        val who: List<String>,
        val found: String,
        val waiting: String,
        val busy: String,
        val wrong: String,
        val thanks: String,
    )

    val LINES: Map<Int, Lines> =
        mapOf(
            SAM to Lines(
                "Can you help me find a book I want? That snotty Arceuus Librarian won't even say hello, never mind actually helping me.",
                "I think I'd like to read:",
                listOf(
                    "I'm about to join the crew of a cargo ship, trading goods with the eastern lands. I hear our voyages can last for weeks, especially if the winds are slack.",
                    "I don't want to run out of stuff to talk about with the other sailors, so I'm doing plenty of background reading before we sail. Will you find my book, please?",
                ),
                "Have you found my book yet?",
                "It's just typical of the Arceuus snobs that their Librarian's too good to help customers like me. They ought to be grateful to you for doing her job for her.",
                "I'll grab you later when you're not busy helping someone else.",
                "Hey, human, I didn't ask for that.",
                "Thanks, I'll get on with reading it. Meanwhile, you can have this other book of mine - I won't be wanting to read it again.",
            ),
            GRACKLEBONE to Lines(
                "Hey, human, can you do me a favour? That Librarian won't help me find a book.",
                "I'm looking for:",
                listOf(
                    "I'm from the Stronghold. Mostly I teach magic, and stuff like that. Anyway, I heard they'd got magic here unlike anything I'd ever seen, so I came to learn what I could.",
                    "It'd really help with my learning if you'd find my book for me. Will you?",
                ),
                "Have you found my book, human?",
                "If you do, I bet the Arceuus citizens will be grateful for you helping their customers. They must know their Librarian's useless.",
                "Aren't you helping someone else at the moment? Don't let me interrupt.",
                "Hey, human, I didn't ask for that.",
                "Thanks, human. You can have this other book that I don't want.",
            ),
            VILLIA to Lines(
                "Traveller, will you assist me? I seek a certain book, but the Librarian seems unwilling to find it for me. The Arceuus people will be grateful for any help you provide to the customers here.",
                "You are very kind. Please find:",
                listOf("Just a historian. Will you find the book that I seek?"),
                "Do you have the book I require, traveller?",
                "I am sure the people of Arceuus will be very grateful for any help you provide to the customers here. They will most certainly be aware of the Librarian's deficiencies.",
                "I believe you are currently assisting another customer of this Library. I shall not trouble you with my needs at this time.",
                "Thank you, traveller, but I did not ask for that.",
                "Thank you very much. In return, please accept a token of my thanks.",
            ),
        )
}
