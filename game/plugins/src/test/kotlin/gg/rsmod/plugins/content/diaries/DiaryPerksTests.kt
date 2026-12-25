package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.barbarianoutpost.OttoHastae
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.skills.fishing.Fish
import io.mockk.every
import io.mockk.mockk
import kotlin.test.*

/** DIARIES-OSRS 68, 69, 79, 81, 82, 83, 86. */
class DiaryPerksTests {
    private fun player(diary: Diary, tier: Int): Player {
        val defs = mockk<DefinitionSet>()
        every { defs.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg<Int>()).apply { stacks = id == Items.COINS_995 } }
        val p = mockk<Player>(relaxed = true)
        val inv = ItemContainer(defs, INVENTORY_KEY)
        val attr = AttributeMap()
        every { p.inventory } returns inv
        every { p.attr } returns attr
        if (tier > 0) Diaries.setClaimed(p, diary, tier)
        return p
    }

    @Test fun `the Fanatic buys ecumenical keys for 61500 each from the hard diary on`() {
        val p = player(Diary.WILDERNESS, 3)
        p.inventory.add(Items.ECUMENICAL_KEY, 4)
        assertEquals(3, DiaryItems.sellEcumenicalKeys(p, 3))
        assertEquals(1, p.inventory.getItemCount(Items.ECUMENICAL_KEY))
        assertEquals(184_500, p.inventory.getItemCount(Items.COINS_995))
        assertEquals(1, DiaryItems.sellEcumenicalKeys(p, 99), "never more than carried")
        assertEquals(246_000, p.inventory.getItemCount(Items.COINS_995))
        assertEquals(0, DiaryItems.sellEcumenicalKeys(p, 1))

        val q = player(Diary.WILDERNESS, 2)
        q.inventory.add(Items.ECUMENICAL_KEY, 2)
        assertEquals(0, DiaryItems.sellEcumenicalKeys(q, 2))
        assertEquals(2, q.inventory.getItemCount(Items.ECUMENICAL_KEY))
    }

    @Test fun `a sale of nothing or one that overflows the coins changes nothing`() {
        val p = player(Diary.WILDERNESS, 4)
        p.inventory.add(Items.ECUMENICAL_KEY, 2)
        p.inventory.add(Items.COINS_995, Int.MAX_VALUE - 61_500)
        for (amount in listOf(-1, 0, 2)) assertEquals(0, DiaryItems.sellEcumenicalKeys(p, amount))
        assertEquals(2, p.inventory.getItemCount(Items.ECUMENICAL_KEY))
        assertEquals(1, DiaryItems.sellEcumenicalKeys(p, 1))
        assertEquals(Int.MAX_VALUE, p.inventory.getItemCount(Items.COINS_995))
    }

    @Test fun `only the wine of the Chaos Temple is noted and only with the hard diary`() {
        val p = player(Diary.WILDERNESS, 3)
        assertTrue(DiaryItems.notedWine(p, Items.WINE_OF_ZAMORAK, DiaryItems.WINE_SPAWN))
        assertFalse(DiaryItems.notedWine(p, Items.WINE_OF_ZAMORAK, Tile(2930, 3515, 0)))
        assertFalse(DiaryItems.notedWine(p, Items.JUG_OF_WINE, DiaryItems.WINE_SPAWN))
        assertFalse(DiaryItems.notedWine(player(Diary.WILDERNESS, 2), Items.WINE_OF_ZAMORAK, DiaryItems.WINE_SPAWN))
    }

    @Test fun `dragon bones in the Wilderness are noted until the player switches it off`() {
        val p = player(Diary.WILDERNESS, 4)
        val wild = Tile(3200, 3700, 0)
        val drop = { DiaryItems.wildyDragonBones(p, wild, listOf(Item(Items.DRAGON_BONES))).single().id }
        assertEquals(Items.DRAGON_BONES_NOTED, drop())
        p.attr[DiaryItems.UNNOTED_DRAGON_BONES] = true
        assertEquals(Items.DRAGON_BONES, drop())
        p.attr.remove(DiaryItems.UNNOTED_DRAGON_BONES)
        assertEquals(Items.DRAGON_BONES_NOTED, drop())
    }

    @Test fun `dark crabs get their extra roll only from the elite diary`() {
        assertFalse(DiaryItems.darkCrabBonus(player(Diary.WILDERNESS, 3)))
        assertTrue(DiaryItems.darkCrabBonus(player(Diary.WILDERNESS, 4)))
        // 13-55 / 255 at 99 Fishing = 56 of 256 (21.9%).
        val hits = (1..200_000).count { Fish.DARK_CRAB.rollDarkCrabBonus(99) } / 200_000.0
        assertEquals(56 / 256.0, hits, 0.006)
    }

    @Test fun `explorer's ring 1 pays low alchemy and not high`() {
        val p = player(Diary.LUMBRIDGE, 1)
        every { p.equipment } returns p.inventory
        p.inventory.add(Items.EXPLORERS_RING_1)
        assertTrue(DiaryItems.explorerAlchCovers(p, high = false))
        assertFalse(DiaryItems.explorerAlchCovers(p, high = true))
    }

    @Test fun `Otto asks 300000 per spear and half with the elite Kandarin diary, all or nothing`() {
        for ((tier, price) in listOf(0 to 300_000, 3 to 300_000, 4 to 150_000)) {
            val p = player(Diary.KANDARIN, tier)
            p.inventory.add(Items.ZAMORAKIAN_SPEAR, 2)
            p.inventory.add(Items.COINS_995, 2 * price - 1)
            assertEquals(0, OttoHastae.toHasta(p))
            assertEquals(2, p.inventory.getItemCount(Items.ZAMORAKIAN_SPEAR))
            assertEquals(2 * price - 1, p.inventory.getItemCount(Items.COINS_995))
            p.inventory.add(Items.COINS_995, 2)
            assertEquals(2, OttoHastae.toHasta(p))
            assertEquals(2, p.inventory.getItemCount(OttoHastae.HASTA))
            assertEquals(1, p.inventory.getItemCount(Items.COINS_995))
            assertEquals(0, OttoHastae.toHasta(p), "no spear left")
            assertEquals(2, OttoHastae.toSpear(p))
            assertEquals(2, p.inventory.getItemCount(Items.ZAMORAKIAN_SPEAR))
            assertEquals(1, p.inventory.getItemCount(Items.COINS_995), "back is free")
        }
    }
}
