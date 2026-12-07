package gg.rsmod.plugins.content.mechanics.death

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * DOOD-GEREEDSCHAP (meetgereedschap audit DOOD, nachtrun 06-12): the death matrix - for every item kind the fate on every kind of
 * death (monster unskulled / monster skulled / PvP <= 20 wildy / PvP > 20 wildy), through the same resolver and PvP split the real
 * death uses. Writes build/reports/dood-matrix.md (the table for the DOOD card) and checks the owner's rules of DOOD-HOUDEN-WENS:
 * pets, burden trinkets, ornament kits and the Deadman's skull are kept on every death; every carried sigil, loot key and emblem
 * is lost on every death; a plain valuable item is kept only on an unskulled monster death (3 kept).
 */
class DeathMatrixTests {
    private enum class Death(val label: String, val context: DeathContext, val skulled: Boolean, val deep: Boolean) {
        PVM("monster, unskulled", DeathContext.PVM_SAFE, false, false),
        PVM_SKULL("monster, skulled", DeathContext.PVM_SAFE, true, false),
        PVP("PvP <= 20 wildy", DeathContext.WILDERNESS_PVP, true, false),
        PVP_DEEP("PvP > 20 wildy", DeathContext.WILDERNESS_PVP, true, true),
    }

    private fun kinds(): List<Pair<String, Int>> =
        listOf(
            "pet (Beef)" to gg.rsmod.plugins.content.skills.summoning.Pets.baseItem("Beef")!!,
            "burden trinket (Pack yak)" to 24236,
            "ornament kit" to gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.KITS.first(),
            "Deadman's skull" to Items.DEADMANS_SKULL,
            "sigil attuned" to Sigil.CONSISTENCY.attunedId,
            "sigil unattuned" to Sigil.CONSISTENCY.unattunedId,
            "loot key" to gg.rsmod.plugins.content.mechanics.pvp.LootKeys.KEY_IDS.first(),
            "Deadman emblem t1" to gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.emblemId(1),
            "tradeable (Abyssal whip)" to Items.ABYSSAL_WHIP,
        )

    /** KEPT / LOST / KEPT(broken etc.) as the death would do it, for [itemId] carried alone. */
    private fun fate(itemId: Int, death: Death): String {
        val player = newPlayer()
        player.inventory[0] = Item(itemId)
        val resolved =
            DeathResolver.resolve(player, null, death.skulled, ItemRiskValueProvider { 1_000_000L }, contextOverride = death.context, guardianKeep = 0)
        if (resolved.itemRisk.protected.any { it.item.id == itemId }) return "KEPT"
        if (death.context == DeathContext.PVM_SAFE) {
            return when {
                gg.rsmod.plugins.content.mechanics.pvp.LootKeys.isKey(itemId) -> "LOST (key removed)"
                DeathRules.isEmblem(itemId) || DeathRules.destroyInWilderness(player, itemId) -> "LOST (destroyed)"
                else -> "LOST (gravestone)"
            }
        }
        val (_, untradeables) = UntradeableDeathProtection.splitPvp(DEFINITIONS, resolved, death.deep)
        val outcome = untradeables.firstOrNull { it.slotItem.item.id == itemId }
        return if (outcome != null) "LOST (${outcome.fate.name.lowercase()})" else "LOST (killer)"
    }

    @Test
    fun `death matrix - every item kind on every kind of death matches the owner's rules`() {
        val problems = mutableListOf<String>()
        val table = StringBuilder("| item | " + Death.values().joinToString(" | ") { it.label } + " |\n|---|" + Death.values().joinToString("") { "---|" } + "\n")
        for ((name, id) in kinds()) {
            val row = Death.values().map { fate(id, it) }
            table.append("| $name ($id) | ").append(row.joinToString(" | ")).append(" |\n")
            val expectKept: (Death) -> Boolean =
                when {
                    name.startsWith("pet") || name.startsWith("burden") || name.startsWith("ornament") || name.startsWith("Deadman's skull") -> { _ -> true }
                    name.startsWith("sigil") || name.startsWith("loot key") || name.startsWith("Deadman emblem") -> { _ -> false }
                    else -> { d -> d == Death.PVM }
                }
            Death.values().forEachIndexed { i, d ->
                val kept = row[i] == "KEPT"
                if (kept != expectKept(d)) problems += "$name on '${d.label}': ${row[i]} (expected ${if (expectKept(d)) "KEPT" else "LOST"})"
            }
            val pvmFate = when (name) {
                "loot key" -> "LOST (key removed)"
                "Deadman emblem t1" -> "LOST (destroyed)"
                else -> null
            }
            if (pvmFate != null) {
                Death.values().forEachIndexed { i, death ->
                    if (death.context == DeathContext.PVM_SAFE && row[i] != pvmFate) {
                        problems += "$name on '${death.label}': ${row[i]} (expected $pvmFate)"
                    }
                }
            }
            if (name.startsWith("sigil") && row.any { it.contains("unchanged") || it.contains("coins") }) problems += "$name: the killer must get the sigil itself ($row)"
        }
        val out = File("build/reports/dood-matrix.md")
        out.parentFile.mkdirs()
        out.writeText("# Dood-matrix (DOOD-GEREEDSCHAP, DeathMatrixTests)\n\n$table")
        println(table)
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.tile } returns Tile(3200, 3200, 0)
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.bank } returns ItemContainer(DEFINITIONS, BANK_KEY)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { player.world } returns world
        return player
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun load() {
            DEFINITIONS.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toString()))
            // The server sets tradeable from data/cfg/items.yml (ItemMetadataService), not from the cache.
            var id = -1
            File("../../data/cfg/items.yml").forEachLine { line ->
                if (line.startsWith("- id: ")) {
                    id = line.removePrefix("- id: ").trim().toIntOrNull() ?: -1
                } else if (line.startsWith("  tradeable: ") && id >= 0) {
                    DEFINITIONS.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id)?.tradeable = line.endsWith("true")
                }
            }
            val dir = Paths.get("..", "..", "data", "cfg", "pets").toFile()
            gg.rsmod.plugins.content.skills.summoning.Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"), File(dir, "pets_667.tsv"))
        }
    }
}
