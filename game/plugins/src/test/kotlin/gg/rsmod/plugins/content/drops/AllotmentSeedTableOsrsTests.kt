package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.global.Seeds
import io.mockk.every
import io.mockk.mockk
import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DROPS-ALLOTMENT-SEED-TABEL (18-12): the fixed OSRS allotment seed table = Zenyte AllotmentSeedTable.java (x/263:
 * potato 96, onion 72, cabbage 48 x4; tomato 24, sweetcorn 12 x3; strawberry 6, watermelon 3 x2; snape grass 2, AUDIT-2612).
 */
class AllotmentSeedTableOsrsTests {
    private val factory = DropTableFactory
    private val random: SecureRandom = mockk()

    init {
        factory.prng = random
    }

    private fun player(): Player {
        val equipment = mockk<ItemContainer>()
        every { equipment[EquipmentType.RING.id] } returns null as Item?
        return mockk<Player>().also {
            every { it.equipment } returns equipment
            every { it.tile } returns Tile(3200, 3200)
        }.asDropPlayer()
    }

    @Test
    fun `fixed allotment seed table rolls the OSRS weights out of 263`() {
        val npcId = 910201
        factory.register(factory.build { main { total(1); table(Seeds.allotmentSeedTable, slots = 1) } }, npcId)
        every { random.nextInt(1) } returns 0
        val rolls = listOf(0, 95, 96, 167, 168, 215, 216, 239, 240, 251, 252, 257, 258, 260, 261, 262)
        every { random.nextInt(263) } returnsMany rolls
        val p = player()
        val got = rolls.map { factory.getDrop(p, npcId)!!.singleOrNull()?.let { it.id to it.amount } }
        val potato = Items.POTATO_SEED to 4
        val onion = Items.ONION_SEED to 4
        val cabbage = Items.CABBAGE_SEED to 4
        val tomato = Items.TOMATO_SEED to 3
        val corn = Items.SWEETCORN_SEED to 3
        val straw = Items.STRAWBERRY_SEED to 2
        val melon = Items.WATERMELON_SEED to 2
        val snape = Seeds.SNAPE_GRASS_SEED to 2
        assertEquals(
            listOf(potato, potato, onion, onion, cabbage, cabbage, tomato, tomato, corn, corn, straw, straw, melon, melon, snape, snape),
            got,
        )
    }
}
