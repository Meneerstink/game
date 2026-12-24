package gg.rsmod.plugins.content.bosses

import gg.rsmod.plugins.content.bosses.giants.GiantLairs
import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages
import gg.rsmod.plugins.content.quests.tab.DropSources
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** DONOR-2312-BAZEN-KLEIN: the compiled boss scripts, their stats, and every line of their drop tables against the OSRS Wiki. */
class DonorBossDropsTests {
    /** [chances] = the chance per kill of a few telling lines (local or OSRS ids already resolved). */
    private class Boss(val osrs: Int, val hitpoints: Int, val speed: Int, val levels: List<Int>, val chances: Map<Int, Double>, val script: String? = null)

    private val bosses by lazy {
        fun osrs(id: Int) = BossIds.item(id) ?: error("item $id is not in the import table")
        mapOf(
            "zulrah" to Boss(2042, 500, 3, listOf(1, 1, 300, 300, 300), mapOf(
                Items.TANZANITE_FANG to 2.0 / 1024, Items.SERPENTINE_VISAGE to 2.0 / 1024, Items.PALM_TREE_SEED to 12.0 / 249, osrs(12938) to 30.0 / 249,
                osrs(13200) to 2.0 * 10 / 249 * 10 / 5264, osrs(12936) to 1.0 / 3000)),
            "vorkath" to Boss(8061, 750, 5, listOf(560, 308, 214, 150, 308), mapOf(
                Items.DRAGON_BATTLEAXE to 4.0 / 150, Items.WRATH_RUNE to 6.0 / 150, osrs(22111) to 1.0 / 1000, osrs(22006) to 1.0 / 5000,
                Items.VORKATHS_HEAD to 1.0 / 50, osrs(22106) to 1.0 / 3000)),
            "cerberus" to Boss(5862, 600, 6, listOf(220, 220, 100, 220, 220), mapOf(
                Items.PRIMORDIAL_CRYSTAL to 1.0 / 520, osrs(13233) to 1.0 / 520, Items.RUNE_PLATEBODY to 5.0 / 130, osrs(13249) to 2.0 / 130, osrs(13245) to 1.0 / 2000)),
            "kraken" to Boss(494, 255, 4, listOf(1, 1, 1, 1, 1), mapOf(
                Items.TRIDENT_OF_THE_SEAS_FULL to 1.0 / 512, Items.KRAKEN_TENTACLE to 1.0 / 400, Items.WATER_RUNE to 40.0 / 512, osrs(12007) to 1.0 / 1000)),
            "thermonuclear smoke devil" to Boss(499, 240, 2, listOf(230, 220, 360, 1, 310), mapOf(
                Items.OCCULT_NECKLACE to 1.0 / 350, Items.SMOKE_BATTLESTAFF to 1.0 / 512, Items.DRAGON_CHAINBODY_3140 to 1.0 / 2000, Items.SMOKE_RUNE to 10.0 / 107,
                Items.RAW_SHARK_NOTED to 5.0 / 856, osrs(30900) to 3.0 / 856, osrs(25524) to 1.0 / 2000), script = "smokedevil.Smoke_devil_plugin"),
            "dusk" to Boss(7851, 450, 6, listOf(200, 140, 100, 140, 140), mapOf(
                Items.GRANITE_MAUL to 1.0 / 125, osrs(21736) to 1.0 / 250, osrs(21730) to 1.0 / 500, Items.RUNE_PICKAXE to 24.0 / 284,
                osrs(21745) to 1.0 / 5000), script = "guardians.Guardians_plugin"),
            "abyssal sire" to Boss(5886, 425, 6, listOf(180, 136, 250, 200, 1), mapOf(
                osrs(13273) to 1.0 / 100, Items.CLUE_SCROLL_ELITE to 1.0 / 180, Items.CHILLI_POTATO to 7.0 / 139), script = "sire.Abyssal_sire_plugin"),
            "demonic gorilla" to Boss(7144, 380, 5, listOf(205, 195, 200, 195, 195), mapOf(
                Items.ZENYTE_SHARD to 1.0 / 300, Items.BALLISTA_LIMBS to 1.0 / 500, Items.LIGHT_FRAME to 1.0 / 750, Items.HEAVY_FRAME to 1.0 / 1500,
                Items.MONKEY_TAIL to 1.0 / 1500, Items.RUNE_PLATELEGS to 35.0 / 500, Items.GRIMY_KWUARM_NOTED to 18.0 / 500 * 40 / 128,
                Items.CLUE_SCROLL_ELITE to 1.0 / 500), script = "gorillas.Demonic_gorillas_plugin"),
            "tortured gorilla" to Boss(7150, 210, 5, listOf(105, 95, 95, 95, 95), mapOf(
                Items.ZENYTE_SHARD to 1.0 / 3000, Items.RUNE_MED_HELM to 41.0 / 1000, Items.GRIMY_LANTADYME_NOTED to 61.0 / 1000 * 24 / 128,
                Items.CURVED_BONE to 1.0 / 5013), script = "gorillas.Demonic_gorillas_plugin"),
            "obor" to Boss(7416, 120, 6, listOf(90, 100, 60, 1, 120), mapOf(
                Items.IRON_FULL_HELM to 5.0 / 135, Items.LIMPWURT_ROOT to 11.0 / 135, osrs(20754) to 1.0 / 16), script = "giants.Giants_plugin"),
            "bryophyta" to Boss(8195, 115, 6, listOf(130, 100, 100, 90, 1), mapOf(
                Items.BLACK_SQ_SHIELD to 5.0 / 128, Items.STEEL_BAR to 6.0 / 128, osrs(22374) to 1.0 / 16), script = "giants.Giants_plugin"),
            "rune dragon" to Boss(8031, 330, 4, listOf(284, 284, 276, 196, 246), mapOf(
                Items.RUNE_PLATEBODY to 9.0 / 127, Items.DRAGON_LIMBS to 1.0 / 800, osrs(22103) to 1.0 / 5000, Items.DRACONIC_VISAGE to 1.0 / 8000,
                Items.CLUE_SCROLL_ELITE to 1.0 / 300), script = "vault.Vault_plugin"),
            "adamant dragon" to Boss(8030, 295, 4, listOf(280, 280, 272, 186, 186), mapOf(
                Items.ADAMANT_PLATEBODY to 9.0 / 110, Items.DRAGON_LIMBS to 1.0 / 1000, osrs(22100) to 1.0 / 5000, Items.DRACONIC_VISAGE to 1.0 / 9000,
                Items.CLUE_SCROLL_ELITE to 1.0 / 320), script = "vault.Vault_plugin"),
        )
    }

    private val f = WildernessBossTestSupport.Fixture()

    init {
        bosses.map { (name, boss) -> "gg.rsmod.plugins.content.bosses." + (boss.script ?: "$name.${name.replaceFirstChar(Char::uppercase)}_plugin") }
            .distinct().forEach { WildernessBossTestSupport.script(it, f.repo, f.world) }
        DropSources.reset()
        CollectionLogPages.reset()
    }

    /** Chance per kill of each item, over all tables and rolls. */
    private fun chances(tables: List<DropTable>): Map<Int, Double> {
        val out = HashMap<Int, Double>()
        fun walk(table: DropTable, share: Double) {
            DropTableFactory.lineChances(table, 1.0).forEachIndexed { i, chance ->
                when (val drop = table.entries[i].drop) {
                    is DropEntry.TableDrop -> walk(drop.table, share * chance * drop.rolls)
                    is DropEntry.ItemDrop -> out.merge(drop.item.id, share * chance, Double::plus)
                    is DropEntry.ItemRangeDrop -> out.merge(drop.item.id, share * chance, Double::plus)
                    else -> {}
                }
            }
        }
        tables.forEach { walk(it, 1.0) }
        return out
    }

    @Test fun `every table fits its declared total and the telling lines match the wiki`() {
        for ((name, boss) in bosses) {
            val id = BossIds.npc(boss.osrs)!!
            val tables = assertNotNull(DropTableFactory.tables(f.player, id), "$name has no table")
            for (t in tables.filter { it.totalSlots > 0 && it.entries.isNotEmpty() })
                assertTrue(t.entries.last().index <= t.totalSlots, "$name ${t.name}: ${t.entries.last().index} of ${t.totalSlots} slots")
            val got = chances(tables)
            for ((item, chance) in boss.chances) assertEquals(chance, got[item] ?: 0.0, chance * 0.001, "$name item $item")
        }
    }

    @Test fun `stats and attack speed are the wiki's`() {
        for ((name, boss) in bosses) {
            val id = BossIds.npc(boss.osrs)!!
            val def = f.repo.allNpcCombatDefs().getValue(id)
            assertEquals(boss.hitpoints, def.lifepoints, "$name hitpoints")
            assertEquals(boss.speed, def.attackSpeed, "$name speed")
            assertEquals(boss.levels, listOf(NpcSkills.ATTACK, NpcSkills.STRENGTH, NpcSkills.DEFENCE, NpcSkills.MAGIC, NpcSkills.RANGED).map { def.stats[it] }, "$name levels")
        }
    }

    @Test fun `the giants' chests fit 118 slots, hold the unique and stand in the drop viewer and on the boss's log page`() {
        for ((key, unique) in listOf(20754 to 20756, 22374 to 22372)) {
            val tables = assertNotNull(DropTableFactory.tables(f.player, BossIds.item(key)!!, DropTableType.CHEST), "chest of key $key")
            val main = tables.first { it.name == "main" }
            assertEquals(118, main.totalSlots)
            assertEquals(118, main.entries.last().index, "chest of key $key fills its slots")
            val got = chances(tables)
            assertEquals(1.0 / 118, got[BossIds.item(unique)!!] ?: 0.0, 1e-9, "unique of key $key")
            assertEquals(1.0 / 16, got[BossIds.item(key)!!] ?: 0.0, 1e-9, "key in its own chest")
        }
        for (lair in GiantLairs.ALL) {
            val chest = assertNotNull(DropSources.byKey(f.player, lair.chestKey), lair.chestKey)
            assertTrue(DropSources.view(f.player, chest, 1.0).lines.isNotEmpty(), "${lair.chestKey} has no lines")
            val boss = assertNotNull(DropSources.forNpc(f.player, BossIds.npc(lair.npc)!!), lair.boss)
            assertTrue(CollectionLogPages.logPagesFor(f.player, lair.chestKey).any { it.key == boss.key }, "${lair.chestKey} fills ${lair.boss}'s page")
        }
    }

    @Test fun `each boss is in the drop viewer and has a collection log page`() {
        for ((name, boss) in bosses) {
            val id = BossIds.npc(boss.osrs)!!
            val source = assertNotNull(DropSources.forNpc(f.player, id), "$name drop viewer")
            assertTrue(CollectionLogPages.logPagesFor(f.player, source.key).isNotEmpty(), "$name has no collection log page")
            assertTrue(DropSources.view(f.player, source, 1.0).lines.isNotEmpty(), "$name has no lines")
            val def = WildernessBossTestSupport.definitions.get(NpcDef::class.java, id)
            assertTrue(def.name.contains(name, ignoreCase = true), "$name is npc '${def.name}'")
        }
    }
}
