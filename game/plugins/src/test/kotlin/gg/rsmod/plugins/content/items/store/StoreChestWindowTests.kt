package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.items.store.StoreChestWindow.Found
import gg.rsmod.plugins.content.items.store.StoreChestWindow.payload
import gg.rsmod.plugins.content.skills.summoning.Pets
import kotlin.test.Test
import kotlin.test.assertEquals

/** VENSTERS-667-STIJL-0101: the reward window of the three Store chests says what he got and where it is. */
class StoreChestWindowTests {
    @Test
    fun `the two keys and the Dead Cold Chest have a window, the crates do not`() {
        assertEquals(setOf(StoreItems.DEADMAN_KEY, StoreItems.DEADMANS_FORTUNE_KEY, StoreItems.DEAD_COLD_CHEST), StoreChestWindow.CHESTS.keys)
    }

    @Test
    fun `a set has one name and a label per piece`() {
        val set = Found(true, listOf(Item(22876), Item(22878), Item(22880)), listOf("Ancestral hat", "Ancestral robe top", "Ancestral robe bottom"), false)
        assertEquals("chest78|deadman|1|Ancestral set|Sent to your backpack|22876,1,Hat;22878,1,Robe top;22880,1,Robe bottom", payload("deadman", set))
    }

    @Test
    fun `coins show how many, an item its name, a full backpack the bank`() {
        assertEquals("chest78|deadman|0|4,250,000 coins|Sent to your backpack|995,4250000,", payload("deadman", Found(false, listOf(Item(995, 4_250_000)), listOf("Coins"), false)))
        assertEquals("chest78|fortune|1|Twisted bow|Sent to your bank|22326,1,", payload("fortune", Found(true, listOf(Item(22326)), listOf("Twisted bow"), true)))
    }

    @Test
    fun `a pet says where it is, an upgraded one comes with its trinket`() {
        val cub = 23949 to "Callisto cub"
        assertEquals("chest78|cold|0|Callisto cub|Now at your side|23949,1,", payload("cold", Found(false, emptyList(), emptyList(), false, cub, Pets.Award.FOLLOWER)))
        assertEquals("chest78|cold|0|Callisto cub|Sent to your bank|23949,1,", payload("cold", Found(false, emptyList(), emptyList(), false, cub, Pets.Award.BANK)))
        val upgraded = Found(true, listOf(Item(24236)), listOf("Burden of Death"), false, 26631 to "Death", Pets.Award.FOLLOWER)
        assertEquals("chest78|cold|1|Upgraded Death|Pet follows, trinket in backpack|26631,1,Combat pet;24236,1,Burden trinket", payload("cold", upgraded))
    }
}
