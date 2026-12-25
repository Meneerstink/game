package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 25-12: pouches and scrolls only come from what the player holds at that moment, and need the level. */
class SummoningInfusingTests {
    private val wolf = SummoningPouchData.SPIRIT_WOLF

    private fun player(sets: Int) =
        BacklogBundleWorld.player().also {
            if (sets > 0) {
                it.inventory[0] = Item(wolf.charm, sets)
                it.inventory[1] = Item(Items.SPIRIT_SHARDS, sets * wolf.shards)
                for (i in 0 until sets) {
                    it.inventory[2 + i] = Item(wolf.tertiaries.single())
                    it.inventory[10 + i] = Item(Items.POUCH)
                }
            }
        }

    @Test
    fun `more than the materials allow makes only what they allow`() {
        val player = player(sets = 3)
        assertEquals(3, SummoningInfusing.infuse(player, 10, wolf))
        assertEquals(3, player.inventory.getItemCount(wolf.pouch))
        assertEquals(0, player.inventory.getItemCount(wolf.charm))
        assertEquals(0, player.inventory.getItemCount(Items.SPIRIT_SHARDS))
    }

    @Test
    fun `materials dropped while the prompt was open make nothing`() {
        val player = player(sets = 0)
        val xp = player.skills.getCurrentXp(Skills.SUMMONING)
        assertEquals(0, SummoningInfusing.infuse(player, 5, wolf))
        assertEquals(0, player.inventory.getItemCount(wolf.pouch))
        assertEquals(xp, player.skills.getCurrentXp(Skills.SUMMONING))
    }

    @Test
    fun `pouches and scrolls need their Summoning level`() {
        val yak = SummoningPouchData.PACK_YAK
        val player = BacklogBundleWorld.player()
        player.skills.setBaseLevel(Skills.SUMMONING, yak.level - 1)
        player.inventory[0] = Item(yak.charm)
        player.inventory[1] = Item(Items.SPIRIT_SHARDS, yak.shards)
        player.inventory[2] = Item(yak.tertiaries.single())
        player.inventory[3] = Item(Items.POUCH)
        assertEquals(0, SummoningInfusing.infuse(player, 1, yak))
        assertEquals(yak.shards, player.inventory.getItemCount(Items.SPIRIT_SHARDS))
        player.skills.setBaseLevel(Skills.SUMMONING, yak.level)
        assertEquals(1, SummoningInfusing.infuse(player, 1, yak))
    }

    @Test
    fun `scrolls come ten to a pouch and only for the pouches still there`() {
        val scroll = SummoningScrollData.values().first { wolf.pouch in it.pouches }
        val player = BacklogBundleWorld.player()
        player.inventory[0] = Item(wolf.pouch)
        player.inventory[1] = Item(wolf.pouch)
        assertEquals(2, SummoningInfusing.infuse(player, 9, scroll))
        assertEquals(20, player.inventory.getItemCount(scroll.scroll))
        assertEquals(0, SummoningInfusing.infuse(player, 9, scroll))
        assertEquals(20, player.inventory.getItemCount(scroll.scroll))
    }
}
