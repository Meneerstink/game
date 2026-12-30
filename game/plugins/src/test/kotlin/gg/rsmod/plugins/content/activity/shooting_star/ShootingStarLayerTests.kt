package gg.rsmod.plugins.content.activity.shooting_star

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.plugins.api.cfg.Npcs
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Audit 30-12: a star was one layer of 120 stardust that paid 800 experience each at Mining level 1. */
class ShootingStarLayerTests {
    @AfterTest fun clear() = ShootingStarState.reset()

    @Test fun `every star object has its layer, the biggest first`() {
        assertEquals(ShootingStarTierObjects.size, StarLayer.values().size)
        assertEquals((9 downTo 1).toList(), StarLayer.values().map { it.size })
        assertEquals(90, StarLayer.SIZE_9.miningLevel)
        assertEquals(10, StarLayer.SIZE_1.miningLevel)
    }

    @Test fun `an empty layer makes the star one size smaller and the last one frees the sprite`() {
        val world = mockk<World>(relaxed = true)
        every { world.definitions.get(NpcDef::class.java, Npcs.STAR_SPRITE) } returns NpcDef(Npcs.STAR_SPRITE)
        ShootingStarState.tile = Tile(3276, 3174)
        ShootingStarState.tierIndex = StarLayer.SIZE_2.ordinal
        repeat(StarLayer.SIZE_2.stardust - 1) { ShootingStarHandler.onOreCollected(world) }
        assertEquals(StarLayer.SIZE_2, ShootingStarState.layer)
        ShootingStarHandler.onOreCollected(world)
        assertEquals(StarLayer.SIZE_1, ShootingStarState.layer)
        assertEquals("100", ShootingStarState.percentageRemaining())
        repeat(StarLayer.SIZE_1.stardust) { ShootingStarHandler.onOreCollected(world) }
        assertNull(ShootingStarState.layer)
    }
}
