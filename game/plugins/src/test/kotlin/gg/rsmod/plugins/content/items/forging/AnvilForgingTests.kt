package gg.rsmod.plugins.content.items.forging

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * BOSSES-BARROWS-GWD 27 (bot 02-12: shard on shard 'Nothing interesting happens.'). OSRS Wiki: Godsword blade = any two shards, then
 * the third, at an anvil with a hammer, 80 Smithing, 100 xp per join; sigil spirit shields = sigil + blessed spirit shield at an anvil
 * with a hammer, 90 Prayer + 85 Smithing, 1,800 xp.
 */
class AnvilForgingTests {
    private fun carrying(vararg items: Int): (Int) -> Boolean = { it in items }

    @Test fun `every order of the three shards ends in a godsword blade`() {
        val s1 = Items.GODSWORD_SHARD_1
        val s2 = Items.GODSWORD_SHARD_2
        val s3 = Items.GODSWORD_SHARD_3
        for ((a, b, c) in listOf(Triple(s1, s2, s3), Triple(s1, s3, s2), Triple(s2, s3, s1))) {
            val pair = assertNotNull(AnvilForging.recipeFor(a, carrying(a, b)))
            val blade = assertNotNull(AnvilForging.recipeFor(c, carrying(pair.product, c)), "pair ${pair.product} + $c")
            assertEquals(Items.GODSWORD_BLADE, blade.product)
            assertEquals(200.0, pair.xp + blade.xp)
        }
    }

    @Test fun `the pair ids match the cache names (Void god_wars_dungeon items)`() {
        assertEquals(11686, AnvilForging.recipeFor(Items.GODSWORD_SHARD_1, carrying(Items.GODSWORD_SHARD_1, Items.GODSWORD_SHARD_2))!!.product)
        assertEquals(11688, AnvilForging.recipeFor(Items.GODSWORD_SHARD_1, carrying(Items.GODSWORD_SHARD_1, Items.GODSWORD_SHARD_3))!!.product)
        assertEquals(11692, AnvilForging.recipeFor(Items.GODSWORD_SHARD_2, carrying(Items.GODSWORD_SHARD_2, Items.GODSWORD_SHARD_3))!!.product)
    }

    @Test fun `an aquanite tendon and a mithril bar make a hopper, and a bar alone stays ordinary smithing`() {
        val r = assertNotNull(AnvilForging.recipeFor(Items.AQUANITE_TENDON, carrying(Items.AQUANITE_TENDON, Items.MITHRIL_BAR)))
        assertEquals(Items.AQUANITE_HOPPER, r.product)
        assertEquals(350.0, r.xp)
        assertNotNull(AnvilForging.refusal(r, smithing = 59, prayer = 1, hasHammer = true))
        assertNull(AnvilForging.refusal(r, smithing = 60, prayer = 1, hasHammer = true))
        assertTrue(Items.MITHRIL_BAR !in AnvilForging.INPUTS)
    }

    @Test fun `a single shard has nothing to join`() {
        assertNull(AnvilForging.recipeFor(Items.GODSWORD_SHARD_1, carrying(Items.GODSWORD_SHARD_1)))
    }

    @Test fun `the three sigils make their spirit shields with 90 Prayer and 85 Smithing`() {
        mapOf(
            Items.SPECTRAL_SIGIL to Items.SPECTRAL_SPIRIT_SHIELD,
            Items.ARCANE_SIGIL to Items.ARCANE_SPIRIT_SHIELD,
            Items.ELYSIAN_SIGIL to Items.ELYSIAN_SPIRIT_SHIELD,
        ).forEach { (sigil, shield) ->
            val r = assertNotNull(AnvilForging.recipeFor(sigil, carrying(sigil, Items.BLESSED_SPIRIT_SHIELD)))
            assertEquals(shield, r.product)
            assertEquals(1800.0, r.xp)
            assertNull(AnvilForging.refusal(r, smithing = 85, prayer = 90, hasHammer = true))
            assertNotNull(AnvilForging.refusal(r, smithing = 85, prayer = 89, hasHammer = true))
            assertNotNull(AnvilForging.refusal(r, smithing = 84, prayer = 90, hasHammer = true))
        }
    }

    @Test fun `holy elixir blesses a spirit shield at 85 base Prayer, not below`() {
        fun player(): gg.rsmod.game.model.entity.Player {
            val inv = gg.rsmod.game.model.container.ItemContainer(
                gg.rsmod.plugins.content.skills.summoning.SummoningTestCache.definitions, 28,
                gg.rsmod.game.model.container.ContainerStackType.NORMAL,
            )
            inv.add(Items.HOLY_ELIXIR)
            inv.add(Items.SPIRIT_SHIELD)
            return io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true).also {
                io.mockk.every { it.inventory } returns inv
            }
        }
        val low = player()
        kotlin.test.assertFalse(AnvilForging.bless(low, basePrayer = 84))
        assertTrue(low.inventory.contains(Items.SPIRIT_SHIELD))
        val ok = player()
        assertTrue(AnvilForging.bless(ok, basePrayer = 85))
        assertTrue(ok.inventory.contains(Items.BLESSED_SPIRIT_SHIELD))
        kotlin.test.assertFalse(ok.inventory.contains(Items.HOLY_ELIXIR) || ok.inventory.contains(Items.SPIRIT_SHIELD))
    }

    @Test fun `no hammer or under 80 Smithing refuses the shards`() {
        val r = AnvilForging.recipeFor(Items.GODSWORD_SHARD_1, carrying(Items.GODSWORD_SHARD_1, Items.GODSWORD_SHARD_2))!!
        assertTrue(AnvilForging.refusal(r, 99, 99, hasHammer = false)!!.contains("hammer"))
        assertTrue(AnvilForging.refusal(r, 79, 99, hasHammer = true)!!.contains("80"))
        assertNull(AnvilForging.refusal(r, 80, 1, hasHammer = true))
    }
}
