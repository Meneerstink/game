package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.World
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildDefenders
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.guardians.GuardiansFight
import gg.rsmod.plugins.content.skills.slayer.BrimstoneChest
import gg.rsmod.plugins.content.skills.slayer.Konar
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.LarransChests
import gg.rsmod.plugins.content.skills.slayer.SlayersStaffE

/**
 * GIDSEN-DROPS-LOG-2812: drops that are rolled beside the drop table, so the Drop Viewer never showed them and a search for the item found
 * nothing: the Brimstone key (Konar's task), Larran's key and the Slayer's enchantment (Krystilia's task), the defenders of the Warriors'
 * Guild and the Brittle key. The chances are the roll's own functions; only the defenders are boosted (4x).
 */
object DropSourcesExtra {
    const val KONAR = "Only on Konar's task"
    const val KRYSTILIA = "Only on Krystilia's task"
    const val GUILD = "Top floor of the Warriors' Guild"
    const val GARGOYLE = "On a gargoyle task, until the roof is open"

    fun lines(world: World, source: DropSources.Source): List<DropSources.Line> {
        val npc = source.tableNpc
        val combat = world.plugins.allNpcCombatDefs()[npc]
        val name = source.name.lowercase()
        val slayerMonster = (combat?.slayerReq ?: 1) > 1
        val out = ArrayList<DropSources.Line>()
        fun line(key: String, item: Int, denominator: Int, sub: String) {
            val chance = 1.0 / denominator
            out += DropSources.Line("extra:$key", item, DropSources.itemName(world, item), "1", chance, chance, sub = sub)
        }
        fun defender(item: Int) {
            out += DropSources.Line("extra:defender:$item", item, DropSources.itemName(world, item), "1", WarriorsGuildDefenders.chance(item), WarriorsGuildDefenders.normalChance(item), sub = GUILD)
        }
        if (combat?.slayerAssignment?.let { it in Konar.LOCATIONS } == true) line("brimstone", BrimstoneChest.KEY, BrimstoneChest.denominator(source.level, slayerMonster), KONAR)
        val boss = Krystilia.BOSS_TASKS.any { name in it.names }
        if (boss || Krystilia.TASKS.any { name in it.names }) {
            if (LarransChests.ENABLED) line("larran", LarransChests.KEY, LarransChests.keyDenominator(source.level, slayerMonster), KRYSTILIA)
            line("enchantment", SlayersStaffE.ENCHANTMENT, SlayersStaffE.denominator((combat?.lifepoints ?: 0) / 10, boss), KRYSTILIA)
        }
        if (source.npcs.any { it in WarriorsGuildDefenders.CYCLOPES }) {
            WarriorsGuildDefenders.ORDER.filter { it != Items.DRAGON_DEFENDER || source.npcs.any { npc -> npc in WarriorsGuildDefenders.STRONG_CYCLOPES } }
                .forEach(::defender)
        }
        if (name == "gargoyle") BossIds.item(GuardiansFight.ITEM_KEY)?.let { line("brittle", it, GuardiansFight.KEY_ONE_IN, GARGOYLE) }
        return out
    }
}
