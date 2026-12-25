package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.global.Gems
import io.mockk.every
import io.mockk.mockk
import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DROPS-OSRS-DIFF-REST (2): the shared gem drop table matches OSRS - out of 1024 (= 128 x 8):
 * nothing 504, sapphire 256, emerald 128, ruby 64, talisman 24 (chaos underground, nature above),
 * diamond 16, rune javelin/loop half/tooth half/mega-rare 8 each. A ring of wealth drops the nothing
 * slots (denominator 520). Bron: OpenRune-242 GemDropTable.kt.
 */
class GemDropTableOsrsTests {
    private val factory = DropTableFactory
    private val random: SecureRandom = mockk()

    init {
        factory.prng = random
    }

    private fun player(tile: Tile, ring: Int? = null): Player {
        val equipment = mockk<ItemContainer>()
        every { equipment[EquipmentType.RING.id] } returns ring?.let { Item(it) }
        return mockk<Player>().also {
            every { it.equipment } returns equipment
            every { it.tile } returns tile
        }.asDropPlayer()
    }

    private fun register(npcId: Int) =
        factory.register(
            factory.build {
                main {
                    total(1)
                    table(Gems.gemTable, slots = 1)
                }
            },
            npcId,
        )

    private fun roll(p: Player, npcId: Int): Int? = factory.getDrop(p, npcId)!!.singleOrNull()?.id

    @Test
    fun `gem table without a ring rolls OSRS weights out of 1024 above ground`() {
        val npcId = 910101
        register(npcId)
        every { random.nextInt(1) } returns 0
        val rolls = listOf(0, 503, 504, 759, 760, 887, 888, 951, 952, 975, 976, 991, 992, 999, 1000, 1007, 1008, 1015)
        every { random.nextInt(1024) } returnsMany rolls
        val p = player(Tile(3200, 3200))
        val got = rolls.map { roll(p, npcId) }
        assertEquals(
            listOf(
                null, null,
                Items.UNCUT_SAPPHIRE, Items.UNCUT_SAPPHIRE,
                Items.UNCUT_EMERALD, Items.UNCUT_EMERALD,
                Items.UNCUT_RUBY, Items.UNCUT_RUBY,
                Items.NATURE_TALISMAN, Items.NATURE_TALISMAN,
                Items.UNCUT_DIAMOND, Items.UNCUT_DIAMOND,
                Items.RUNE_JAVELIN, Items.RUNE_JAVELIN,
                Items.LOOP_HALF_OF_A_KEY, Items.LOOP_HALF_OF_A_KEY,
                Items.TOOTH_HALF_OF_A_KEY, Items.TOOTH_HALF_OF_A_KEY,
            ),
            got,
        )
    }

    @Test
    fun `underground the talisman is a chaos talisman`() {
        val npcId = 910102
        register(npcId)
        every { random.nextInt(1) } returns 0
        every { random.nextInt(1024) } returnsMany listOf(952, 975)
        val p = player(Tile(3100, 9900))
        assertEquals(listOf(Items.CHAOS_TALISMAN, Items.CHAOS_TALISMAN), (0 until 2).map { roll(p, npcId) })
    }

    @Test
    fun `a ring of wealth removes the nothing slots`() {
        val npcId = 910103
        register(npcId)
        every { random.nextInt(1) } returns 0
        every { random.nextInt(520) } returnsMany listOf(0, 255, 256, 383, 472, 488)
        val p = player(Tile(3200, 3200), ring = Items.RING_OF_WEALTH)
        assertEquals(
            listOf(Items.UNCUT_SAPPHIRE, Items.UNCUT_SAPPHIRE, Items.UNCUT_EMERALD, Items.UNCUT_EMERALD, Items.UNCUT_DIAMOND, Items.RUNE_JAVELIN),
            (0 until 6).map { roll(p, npcId) },
        )
    }
}
