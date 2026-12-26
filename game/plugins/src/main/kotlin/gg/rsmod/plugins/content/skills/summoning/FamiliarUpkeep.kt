package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message

/**
 * What a summoned familiar does by itself (owner 2026-12-26 "wegaan alles doen 1 tot 6", points 1-3 of the donor round):
 * every half minute it calls out ([FamiliarOverheads]) and a forager looks for something ([FORAGE]); one minute and half a
 * minute before it leaves, its owner is warned (Void SummoningTimers, Darkan and Novite Familiar: the same two lines).
 */
object FamiliarUpkeep {
    const val ONE_MINUTE_LEFT = "<col=ff0000>You have 1 minute before your familiar vanishes.</col>"
    const val HALF_MINUTE_LEFT = "<col=ff0000>You have 30 seconds before your familiar vanishes.</col>"
    const val FORAGED = "Your familiar has produced an item."

    /** One catch in [outOf] rolls (a roll per half minute); the item is picked by [items] (id to weight). */
    data class Forage(val outOf: Int, val items: List<Pair<Int, Int>>) {
        constructor(outOf: Int, vararg ids: Int) : this(outOf, ids.map { it to 1 })

        /** The item for [roll], 0 until the total weight. */
        fun pick(roll: Int): Int {
            var left = roll
            for ((id, weight) in items) {
                if (left < weight) return id
                left -= weight
            }
            return items.last().first
        }

        val totalWeight: Int get() = items.sumOf { it.second }
    }

    private val COCKATRICE_EGGS = Forage(12, Items.COCKATRICE_EGG)

    /**
     * Void `summoning.drops.toml` (`forage_<familiar>`), the macaw's herbs from Void `herb_drop_table`. The albino rat is left
     * out on purpose: the 2011 Knowledge Base has it store cheese "after scroll use" only (Cheese Feast).
     */
    val FORAGE: Map<SummoningPouchData, Forage> =
        mapOf(
            SummoningPouchData.MAGPIE to
                Forage(
                    9, Items.UNCUT_DIAMOND, Items.UNCUT_RUBY, Items.UNCUT_EMERALD, Items.UNCUT_SAPPHIRE, Items.UNCUT_OPAL, Items.UNCUT_JADE,
                    Items.UNCUT_RED_TOPAZ, Items.GOLD_RING, Items.SAPPHIRE_RING, Items.EMERALD_RING, Items.RUBY_RING, Items.DIAMOND_RING,
                ),
            SummoningPouchData.BEAVER to
                Forage(6, Items.LOGS, Items.OAK_LOGS, Items.WILLOW_LOGS, Items.MAPLE_LOGS, Items.YEW_LOGS, Items.OAK_PLANK, Items.PLANK),
            SummoningPouchData.COMPOST_MOUND to
                Forage(
                    6, Items.COMPOST, Items.SUPERCOMPOST, Items.GUAM_SEED, Items.SWEETCORN_SEED, Items.NASTURTIUM_SEED, Items.WERGALI_SEED,
                    Items.LIMPWURT_SEED, Items.REDBERRY_SEED,
                ),
            SummoningPouchData.FRUIT_BAT to
                Forage(
                    12, Items.STRAWBERRY, Items.WATERMELON, Items.PINEAPPLE, Items.PAPAYA_FRUIT, Items.COCONUT, Items.STRAWBERRY_SEED,
                    Items.WATERMELON_SEED,
                ),
            SummoningPouchData.GRANITE_CRAB to Forage(5, Items.RAW_COD, Items.RAW_PIKE, Items.SEAWEED, Items.OYSTER),
            SummoningPouchData.GRANITE_LOBSTER to Forage(12, Items.RAW_SWORDFISH, Items.RAW_SHARK),
            SummoningPouchData.IBIS to Forage(12, Items.RAW_TUNA, Items.RAW_SWORDFISH),
            SummoningPouchData.VOID_RAVAGER to
                Forage(6, Items.CLAY, Items.IRON_ORE, Items.SILVER_ORE, Items.GOLD_ORE, Items.MITHRIL_ORE, Items.COAL),
            SummoningPouchData.MACAW to
                Forage(
                    20,
                    listOf(
                        Items.GRIMY_GUAM to 32, Items.GRIMY_MARRENTILL to 24, Items.GRIMY_TARROMIN to 18, Items.GRIMY_HARRALANDER to 14,
                        Items.GRIMY_RANARR to 11, Items.GRIMY_IRIT to 8, Items.GRIMY_AVANTOE to 6, Items.GRIMY_KWUARM to 5,
                        Items.GRIMY_CADANTINE to 4, Items.GRIMY_LANTADYME to 3, Items.GRIMY_DWARF_WEED to 3,
                    ),
                ),
            SummoningPouchData.SPIRIT_SPIDER to Forage(6, Items.RED_SPIDERS_EGGS),
            SummoningPouchData.GIANT_ENT to Forage(7, Items.OAK_LOGS),
            SummoningPouchData.STRANGER_PLANT to Forage(12, Items.STRANGE_FRUIT),
            SummoningPouchData.EVIL_TURNIP to Forage(12, Items._23_EVIL_TURNIP),
            SummoningPouchData.SPIRIT_COCKATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_GUTHATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_SARATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_ZAMATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_PENGATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_CORAXATRICE to COCKATRICE_EGGS,
            SummoningPouchData.SPIRIT_VULATRICE to COCKATRICE_EGGS,
        )

    /** Void Forager `FORAGE_CONDITIONS`: these two spear their fish beside their owner, so only while he is fishing. */
    val ONLY_WHILE_FISHING = setOf(SummoningPouchData.IBIS, SummoningPouchData.GRANITE_LOBSTER)

    /** Void Forager `FORAGE_FISHING_XP`: a tenth of the catch experience for a fish the familiar caught. */
    private val FISHING_XP =
        mapOf(
            SummoningPouchData.IBIS to mapOf(Items.RAW_TUNA to 8.0, Items.RAW_SWORDFISH to 10.0),
            SummoningPouchData.GRANITE_LOBSTER to mapOf(Items.RAW_SWORDFISH to 10.0, Items.RAW_SHARK to 11.0),
        )

    /** The world cycle of the player's last fishing cast (Fishing.fish): a cast comes round every 5-6 cycles. */
    private val LAST_FISHING_CYCLE = AttributeKey<Int>()
    private const val STILL_FISHING_CYCLES = 10

    private val HALF_MINUTE_CYCLES = AttributeKey<Int>()

    fun fishing(player: Player) {
        player.attr[LAST_FISHING_CYCLE] = player.world.currentCycle
    }

    private fun isFishing(player: Player): Boolean =
        player.attr[LAST_FISHING_CYCLE]?.let { player.world.currentCycle - it <= STILL_FISHING_CYCLES } == true

    /** The line that belongs to a familiar with [cyclesLeft] to live, or null. */
    fun warning(
        cyclesLeft: Int,
        cycleTime: Int,
    ): String? =
        when (cyclesLeft) {
            60_000 / cycleTime -> ONE_MINUTE_LEFT
            30_000 / cycleTime -> HALF_MINUTE_LEFT
            else -> null
        }

    /** Once a cycle per summoned familiar, from [Familiar.tick]; [cyclesLeft] is what is left of its lifetime. */
    fun tick(
        player: Player,
        npc: Npc,
        pouch: SummoningPouchData,
        cyclesLeft: Int,
    ) {
        val cycleTime = player.world.gameContext.cycleTime
        warning(cyclesLeft, cycleTime)?.let { player.message(it) }
        val cycles = (player.attr[HALF_MINUTE_CYCLES] ?: 0) + 1
        if (cycles < 30_000 / cycleTime) {
            player.attr[HALF_MINUTE_CYCLES] = cycles
            return
        }
        player.attr[HALF_MINUTE_CYCLES] = 0
        if (npc.isDead()) return
        FamiliarOverheads.LINES[pouch]?.let { npc.forceChat(it[player.world.random(it.indices)]) }
        forage(player, pouch)
    }

    private fun forage(
        player: Player,
        pouch: SummoningPouchData,
    ) {
        val table = FORAGE[pouch] ?: return
        if (pouch in ONLY_WHILE_FISHING && !isFishing(player)) return
        if (player.world.random(1..table.outOf) != 1) return
        val item = table.pick(player.world.random(0 until table.totalWeight))
        if (BeastOfBurden.grant(player, Item(item)) <= 0) return // its pack is full
        FISHING_XP[pouch]?.get(item)?.let { player.addXp(Skills.FISHING, it) }
        player.filterableMessage(FORAGED)
        FamiliarAudio.play(player, 4153) // lore_creature_create_item
    }
}
