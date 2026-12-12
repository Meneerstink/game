package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Independent break test for NACHT-SCEPTRE-DISMANTLE: walks every chain of instant conversions (free Swap, upgrade, Dismantle) of the
 * revenant sceptres and chainmaces, buys the start from the house and sells the end to it (minus the fee), at shifted hourly prices.
 */
class RevenantWeaponHouseRoundTripTests {
    private val osrs =
        mapOf(
            Items.THAMMARONS_SCEPTRE_U to 22552,
            Items.THAMMARONS_SCEPTRE_AU to 27785,
            Items.ACCURSED_SCEPTRE_U to 27662,
            Items.ACCURSED_SCEPTRE_AU to 27676,
            Items.SKULL_OF_VETION to 27673,
        )
    private val chainmace =
        mapOf(Items.VIGGORAS_CHAINMACE_U to 22542, Items.URSINE_CHAINMACE_U to 27657, Items.CLAWS_OF_CALLISTO to 27667)

    /** Profit of the best chain per start bundle; a state is a sorted list of item ids. */
    private fun gains(
        moves: List<Pair<List<Int>, List<Int>>>,
        starts: List<List<Int>>,
        prices: Map<Int, Int>,
    ): List<String> {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        try {
            val definitions = DefinitionSet()
            definitions.load(library, ItemDef::class.java)
            val book = OsrsPriceBook.checkedIn().withHourly(prices, "test")
            fun def(id: Int) = definitions.get(ItemDef::class.java, id)
            fun base(id: Int): GeHouseQuote? = book.price(def(id))?.let { GeHousePricing.quote(it, def(id).cost) }
            fun quote(id: Int) = GeHouseLoops.bound(id, base(id)!!, ::base)
            val found = mutableListOf<String>()
            for (start in starts) {
                val cost = start.sumOf { quote(it).ask.toLong() }
                val seen = hashSetOf(start.sorted())
                val todo = ArrayDeque(listOf(start.sorted()))
                while (todo.isNotEmpty()) {
                    val state = todo.removeFirst()
                    val net = state.sumOf { id -> quote(id).bid.toLong().let { it - GeTax.perItem(it.toInt()) } }
                    if (net > cost) found += "buy $start for $cost, end $state sells for $net: +${net - cost}"
                    for ((from, to) in moves) {
                        val rest = state.toMutableList()
                        if (from.all { rest.remove(it) }) (rest + to).sorted().let { if (seen.add(it)) todo += it }
                    }
                }
            }
            return found
        } finally {
            library.close()
        }
    }

    private fun both(
        a: List<Int>,
        b: List<Int>,
    ) = listOf(a to b, b to a)

    private val sceptreMoves =
        both(listOf(Items.THAMMARONS_SCEPTRE_U), listOf(Items.THAMMARONS_SCEPTRE_AU)) +
            both(listOf(Items.ACCURSED_SCEPTRE_U), listOf(Items.ACCURSED_SCEPTRE_AU)) +
            both(listOf(Items.THAMMARONS_SCEPTRE_U, Items.SKULL_OF_VETION), listOf(Items.ACCURSED_SCEPTRE_U)) +
            both(listOf(Items.THAMMARONS_SCEPTRE_AU, Items.SKULL_OF_VETION), listOf(Items.ACCURSED_SCEPTRE_AU))
    private val accursedStarts = listOf(listOf(Items.ACCURSED_SCEPTRE_U), listOf(Items.ACCURSED_SCEPTRE_AU))
    private val thammaronStarts = listOf(listOf(Items.THAMMARONS_SCEPTRE_U), listOf(Items.THAMMARONS_SCEPTRE_AU))

    /** Each price moved 10 % down or up, every combination: the hourly averages of these rarely traded items differ that much. */
    private fun shifted(ids: Map<Int, Int>, start: Map<Int, Int>): List<Map<Int, Int>> =
        ids.entries.fold(listOf(emptyMap())) { all, (id, osrsId) ->
            all.flatMap { m -> listOf(90, 110).map { m + (osrsId to start.getValue(id) / 100 * it) } }
        }

    private val night =
        mapOf(
            Items.THAMMARONS_SCEPTRE_U to 1_659_055,
            Items.THAMMARONS_SCEPTRE_AU to 1_881_151,
            Items.ACCURSED_SCEPTRE_U to 1_836_106,
            Items.ACCURSED_SCEPTRE_AU to 1_751_503,
            Items.SKULL_OF_VETION to 47_333,
        )
    private val mace =
        mapOf(Items.VIGGORAS_CHAINMACE_U to 2_967_000, Items.URSINE_CHAINMACE_U to 3_142_637, Items.CLAWS_OF_CALLISTO to 46_881)
    private val webweaver = mapOf(Items.CRAWS_BOW_U to 22547, Items.WEBWEAVER_BOW_U to 27652, Items.FANGS_OF_VENENATIS to 27670)
    private val bow = mapOf(Items.CRAWS_BOW_U to 12_353_510, Items.WEBWEAVER_BOW_U to 12_714_308, Items.FANGS_OF_VENENATIS to 56_333)

    private fun check(
        moves: List<Pair<List<Int>, List<Int>>>,
        starts: List<List<Int>>,
        books: List<Map<Int, Int>>,
    ) {
        val all = books.flatMap { gains(moves, starts, it) }
        assertTrue(all.isEmpty(), "${all.size} gains, e.g. " + all.take(3).joinToString(" | "))
    }

    @Test
    fun `accursed sceptre bought whole never pays`() = check(sceptreMoves, accursedStarts, shifted(osrs, night))

    @Test
    fun `accursed sceptre made from parts never pays`() =
        check(sceptreMoves.filter { it.first != listOf(Items.THAMMARONS_SCEPTRE_U) && it.first != listOf(Items.THAMMARONS_SCEPTRE_AU) },
            thammaronStarts.map { it + Items.SKULL_OF_VETION }, shifted(osrs, night))

    @Test
    fun `swapping an uncharged Thammaron sceptre never pays at the night prices`() =
        check(sceptreMoves, thammaronStarts, listOf(osrs.entries.associate { (id, osrsId) -> osrsId to night.getValue(id) }))

    @Test
    fun `ursine chainmace round trips never pay`() =
        check(both(listOf(Items.VIGGORAS_CHAINMACE_U, Items.CLAWS_OF_CALLISTO), listOf(Items.URSINE_CHAINMACE_U)),
            listOf(listOf(Items.URSINE_CHAINMACE_U), listOf(Items.VIGGORAS_CHAINMACE_U, Items.CLAWS_OF_CALLISTO)), shifted(chainmace, mace))

    @Test
    fun `webweaver bow round trips never pay`() =
        check(both(listOf(Items.CRAWS_BOW_U, Items.FANGS_OF_VENENATIS), listOf(Items.WEBWEAVER_BOW_U)),
            listOf(listOf(Items.WEBWEAVER_BOW_U), listOf(Items.CRAWS_BOW_U, Items.FANGS_OF_VENENATIS)), shifted(webweaver, bow))
}
