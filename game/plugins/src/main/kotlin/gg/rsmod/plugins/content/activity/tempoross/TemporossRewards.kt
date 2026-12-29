package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.doubleItemMessageBox
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.scrolls.ClueContainers
import gg.rsmod.plugins.content.scrolls.ClueScrollTier
import gg.rsmod.plugins.content.skills.fishing.FishingItems
import gg.rsmod.plugins.content.skills.summoning.Pets
import kotlin.random.Random

/**
 * The reward pool in the Ruins of Unkah, the casket that comes out of it and the Spirit Anglers' trades. Tables: OSRS Wiki "Reward pool" and
 * "Casket (Reward pool)" through donor TSPS-241 `data/tempoross.json`; the Drop Viewer reads the same lists ([lines]).
 */
object TemporossRewards {
    /** The key of the Drop Viewer entry and of the Collection Log page. */
    const val SOURCE = "tempoross"
    const val PET = "Tiny tempor"
    const val POOL = 41299
    const val POOL_ANGLER = 10605

    val PERMITS_USED = AttributeKey<Int>(persistenceKey = "tempoross_permits_used")

    class Loot(val item: Int, val min: Int, val max: Int, val weight: Int)

    private const val FLAKES_WEIGHT = 40
    private const val CASKET_WEIGHT = 8
    private const val FISH_WEIGHT = 90

    /** Out of 160. The fish line is [fishFor]. */
    val MAIN = listOf(
        Loot(FishingItems.SPIRIT_FLAKES, 32, 64, FLAKES_WEIGHT), Loot(Tempoross.CASKET, 1, 1, CASKET_WEIGHT),
        Loot(Items.PLANK, 20, 30, 7), Loot(Items.OAK_PLANK, 15, 25, 5), Loot(Items.SEAWEED, 20, 60, 4),
        Loot(Items.STEEL_NAILS, 300, 500, 2), Loot(Items.FEATHER, 800, 1600, 2), Loot(Items.FISHING_BAIT, 800, 1600, 2),
    )

    /** Five fish by Fishing level, the common ones first. */
    private val FISH_TIERS = listOf(
        81 to listOf(Items.RAW_BASS, Items.RAW_SWORDFISH, Items.RAW_SHARK, Items.RAW_SEA_TURTLE, Items.RAW_MANTA_RAY),
        79 to listOf(Items.RAW_LOBSTER, Items.RAW_BASS, Items.RAW_SWORDFISH, Items.RAW_SHARK, Items.RAW_SEA_TURTLE),
        76 to listOf(Items.RAW_TUNA, Items.RAW_LOBSTER, Items.RAW_BASS, Items.RAW_SWORDFISH, Items.RAW_SHARK),
        50 to listOf(Items.RAW_SALMON, Items.RAW_TUNA, Items.RAW_LOBSTER, Items.RAW_BASS, Items.RAW_SWORDFISH),
        46 to listOf(Items.RAW_PIKE, Items.RAW_SALMON, Items.RAW_TUNA, Items.RAW_LOBSTER, Items.RAW_BASS),
        40 to listOf(Items.RAW_MACKEREL, Items.RAW_PIKE, Items.RAW_SALMON, Items.RAW_TUNA, Items.RAW_LOBSTER),
        1 to listOf(Items.RAW_HERRING, Items.RAW_MACKEREL, Items.RAW_PIKE, Items.RAW_SALMON, Items.RAW_TUNA),
    )
    private val FISH_AMOUNTS = listOf(30 to 40, 20 to 30, 10 to 20, 7 to 12, 5 to 10)
    private val FISH_WEIGHTS = listOf(900, 810, 720, 630, 540)

    fun fishFor(level: Int): List<Loot> = (FISH_TIERS.firstOrNull { level >= it.first } ?: FISH_TIERS.last()).second.mapIndexed { i, fish -> Loot(fish, FISH_AMOUNTS[i].first, FISH_AMOUNTS[i].second, FISH_WEIGHTS[i]) }

    /** Rolled before the main table, each on its own; a second barrel or tackle box is 25 soaked pages. */
    class Unique(val item: Int, val chance: Int, val once: Boolean = false)

    val UNIQUES = listOf(
        Unique(KourendItems.DRAGON_HARPOON, 8000), Unique(Items.TOME_OF_WATER_EMPTY, 1600), Unique(Tempoross.BIG_HARPOONFISH, 1600),
        Unique(FishingItems.FISH_BARREL, 400, once = true), Unique(Tempoross.TACKLE_BOX, 400, once = true),
    )
    const val PET_CHANCE = 8000

    /** XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29 "3x"): the [UNIQUES]; the pet, the pages and the casket stay OSRS. */
    const val UNIQUE_RATE = 3.0
    private const val PAGES = 25
    private const val PAGES_CHANCE = 149.0 / 8000

    val CASKET_LOOT: List<Loot> = run {
        val single = listOf(Items.RUNE_MED_HELM, Items.RUNE_FULL_HELM, Items.RUNE_CHAINBODY).map { Loot(it, 1, 1, 9) }
        val pairs = listOf(Items.RUNE_PLATEBODY, Items.RUNE_PLATELEGS, Items.RUNE_PLATESKIRT).map { Loot(it, 2, 3, 1) }
        val shields = listOf(Items.RUNE_SQ_SHIELD, Items.RUNE_KITESHIELD).map { Loot(it, 3, 5, 1) }
        fun jewels(sapphire: Int, emerald: Int, ruby: Int, diamond: Int, most: Pair<Int, Int>) = listOf(
            Loot(sapphire, 10, 14, 9), Loot(emerald, 7, 11, 9), Loot(ruby, 6, 8, 9), Loot(diamond, 3, 4, 9),
            Loot(sapphire, 20, 28, 1), Loot(emerald, 14, 22, 1), Loot(ruby, 12, 16, 1), Loot(diamond, most.first, most.second, 1),
        )
        single + pairs + shields + jewels(Items.SAPPHIRE_RING, Items.EMERALD_RING, Items.RUBY_RING, Items.DIAMOND_RING, 6 to 8) +
            jewels(Items.SAPPHIRE_NECKLACE, Items.EMERALD_NECKLACE, Items.RUBY_NECKLACE, Items.DIAMOND_NECKLACE, 4 to 8) +
            jewels(Items.SAPPHIRE_BRACELET, Items.EMERALD_BRACELET, Items.RUBY_BRACELET, Items.DIAMOND_BRACELET, 3 to 8) +
            listOf(
                Loot(Items.SILVER_BAR, 50, 100, 9), Loot(Items.GOLD_BAR, 50, 100, 9), Loot(Items.UNCUT_OPAL, 25, 50, 9), Loot(Items.UNCUT_JADE, 25, 50, 9),
                Loot(Items.UNCUT_RED_TOPAZ, 10, 15, 9), Loot(Items.UNCUT_SAPPHIRE, 20, 30, 1), Loot(Items.UNCUT_EMERALD, 15, 25, 1),
                Loot(Items.UNCUT_RUBY, 10, 20, 1), Loot(Items.UNCUT_DIAMOND, 8, 13, 1), Loot(Items.UNCUT_DRAGONSTONE, 2, 3, 1),
                Loot(Items.COINS_995, 4000, 6000, 9), Loot(Items.COINS_995, 25_000, 50_000, 1),
                Loot(Items.LOOP_HALF_OF_A_KEY, 1, 1, 9), Loot(Items.TOOTH_HALF_OF_A_KEY, 1, 1, 9),
            )
    }
    private val CLUES = listOf(ClueScrollTier.EASY to 5, ClueScrollTier.MEDIUM to 3, ClueScrollTier.HARD to 2)

    val LOG_ITEMS: List<Int> get() = listOfNotNull(Pets.baseItem(PET)) + listOf(Tempoross.BIG_HARPOONFISH) + Tempoross.SPIRIT_ANGLER +
        listOf(Items.TOME_OF_WATER_EMPTY, Items.TOME_SOAKED_PAGE, Tempoross.TACKLE_BOX, FishingItems.FISH_BARREL, KourendItems.DRAGON_HARPOON, FishingItems.SPIRIT_FLAKES)

    private fun pick(table: List<Loot>, random: Random): Loot {
        var at = random.nextInt(table.sumOf { it.weight })
        return table.first {
            at -= it.weight
            at < 0
        }
    }

    private fun Loot.roll(random: Random): Item = Item(item, random.nextInt(min, max + 1))

    /** One search; null = the pet. [owns]: he already has this unique somewhere. */
    fun roll(level: Int, owns: (Int) -> Boolean, random: Random = Random.Default): Item? {
        if (random.nextInt(PET_CHANCE) == 0) return null
        for (unique in UNIQUES) {
            if (random.nextDouble() >= UNIQUE_RATE / unique.chance) continue
            return if (unique.once && owns(unique.item)) Item(Items.TOME_SOAKED_PAGE, PAGES) else Item(unique.item)
        }
        if (random.nextDouble() < PAGES_CHANCE) return Item(Items.TOME_SOAKED_PAGE, random.nextInt(5, 10))
        return pick(MAIN + Loot(-1, 0, 0, FISH_WEIGHT), random).let { if (it.item == -1) pick(fishFor(level), random) else it }.roll(random)
    }

    /** What the Drop Viewer lists: item, amounts and the chance per search at Fishing [level]. */
    fun lines(level: Int, uniqueRate: Double = UNIQUE_RATE): List<Triple<Int, String, Double>> {
        val main = MAIN.sumOf { it.weight } + FISH_WEIGHT.toDouble()
        val fish = fishFor(level)
        val fishTotal = fish.sumOf { it.weight }.toDouble()
        fun amounts(loot: Loot) = if (loot.min == loot.max) "${loot.min}" else "${loot.min}-${loot.max}"
        var left = 1 - 1.0 / PET_CHANCE
        val out = mutableListOf<Triple<Int, String, Double>>()
        for (unique in UNIQUES) {
            out += Triple(unique.item, "1", left * uniqueRate / unique.chance)
            left -= left * uniqueRate / unique.chance
        }
        out += Triple(Items.TOME_SOAKED_PAGE, "5-9", left * PAGES_CHANCE)
        left *= 1 - PAGES_CHANCE
        MAIN.mapTo(out) { Triple(it.item, amounts(it), left * it.weight / main) }
        fish.mapTo(out) { Triple(it.item, amounts(it), left * FISH_WEIGHT / main * it.weight / fishTotal) }
        return out
    }

    fun noted(world: World, item: Int): Int {
        val def = world.definitions.getNullable(ItemDef::class.java, item) ?: return item
        return if (!def.stackable && !def.noted && def.noteLinkId > 0) def.noteLinkId else item
    }

    private fun owned(player: Player, item: Int): Boolean {
        val same = if (item == FishingItems.FISH_BARREL) listOf(item, FishingItems.OPEN_FISH_BARREL) else listOf(item)
        return same.any { player.inventory.contains(it) || player.bank.contains(it) || player.equipment.contains(it) }
    }

    /** Main table loot and casket loot come noted; a unique and a lone casket as they are. */
    private fun form(world: World, item: Item): Item =
        if (item.id == Tempoross.CASKET || UNIQUES.any { it.item == item.id }) item else Item(noted(world, item.id), item.amount)

    // ---- the pool ----

    fun check(player: Player) {
        val count = Tempoross.permits(player)
        player.message("There are <col=ef1020>$count reward${if (count == 1) "" else "s"}</col> for you to find in the reward pool.")
    }

    fun hasNet(player: Player): Boolean = player.inventory.contains(Items.SMALL_FISHING_NET) || player.inventory.contains(Items.BIG_FISHING_NET)

    /** [each]: permits spent per haul, 1 with Net and 5 with Big-search. */
    fun search(player: Player, pool: GameObject, each: Int) {
        if (Tempoross.permits(player) <= 0) return player.message("There are no rewards for you to find in the reward pool.")
        if (!hasNet(player)) return player.queue { chatNpc("A net may be of use to you. Speak to me if you need one.", npc = BossIds.npc(POOL_ANGLER) ?: -1) }
        TemporossStations.act(player) {
            player.faceTile(pool.tile.transform(2, 2))
            while (Tempoross.permits(player) > 0) {
                player.animate(NETTING)
                wait(3)
                repeat(each) {
                    if (Tempoross.permits(player) > 0 && !haul(player)) return@act
                }
            }
        }
    }

    /** False when it does not fit; the permit is kept then. */
    private fun haul(player: Player): Boolean {
        val world = player.world
        val reward = roll(player.skills.getMaxLevel(Skills.FISHING), { owned(player, it) })?.let { form(world, it) }
        if (reward != null && !player.inventory.add(reward).hasSucceeded()) {
            player.message("You don't have enough inventory space.")
            return false
        }
        player.attr[Tempoross.PERMITS] = Tempoross.permits(player) - 1
        player.attr[PERMITS_USED] = (player.attr[PERMITS_USED] ?: 0) + 1
        player.addXp(Skills.FISHING, 10.0)
        if (reward == null) {
            Pets.award(player, PET, source = SOURCE)
            return true
        }
        val name = gg.rsmod.plugins.content.quests.tab.DropSources.itemName(world, reward.id).removeSuffix(" (noted)")
        val text = if (reward.amount > 1) "${"%,d".format(reward.amount)} x $name" else name
        if (reward.id == Items.TOME_SOAKED_PAGE || UNIQUES.any { it.item == reward.id }) player.message("You found some loot: <col=ef1020>$text</col>")
        else player.filterableMessage("You found some loot: $text")
        CollectionLog.record(player, SOURCE, listOf(reward.id to reward.amount))
        return true
    }

    fun takeNet(player: Player) {
        if (player.inventory.contains(Items.SMALL_FISHING_NET)) return player.message("You already have a small fishing net.")
        if (!player.inventory.add(Items.SMALL_FISHING_NET).hasSucceeded()) player.message("You don't have enough inventory space.")
    }

    fun openCasket(player: Player, slot: Int) {
        if (player.inventory[slot]?.id != Tempoross.CASKET || !player.inventory.remove(Tempoross.CASKET, beginSlot = slot).hasSucceeded()) return
        player.playSound(52)
        val loot = pick(CASKET_LOOT, Random).roll(Random)
        player.inventory.add(if (loot.id == Items.COINS_995) loot else Item(noted(player.world, loot.id), loot.amount))
        for ((tier, percent) in CLUES) if (Random.nextInt(100) < percent && player.inventory.hasSpace) ClueContainers.rewardId(player, tier)?.let { player.inventory.add(it) }
    }

    // ---- the Retired sailor ----

    private val TRADES = listOf(
        Triple(FishingItems.FISH_BARREL, "Fish barrel", "barrel"), Triple(Tempoross.TACKLE_BOX, "Tackle box", "tackle box"),
        Triple(Items.TOME_OF_WATER_EMPTY, "Tome of water (empty)", "tome"), Triple(Tempoross.BIG_HARPOONFISH, "Big harpoonfish", "big harpoonfish"),
    )

    suspend fun QueueTask.exchange() {
        messageBox("The sailor will exchange certain reward items for 25 soaked pages each.")
        val (item, name, short) = TRADES.getOrNull(options(*TRADES.map { it.second }.toTypedArray(), "Cancel", title = "What will you exchange?") - 1) ?: return
        val slot = player.inventory.getItemIndex(item, skipAttrItems = false)
        if (slot == -1) return messageBox("You don't have any ${name.lowercase()} to exchange.")
        if (!player.inventory.remove(item, beginSlot = slot).hasSucceeded()) return
        gg.rsmod.plugins.api.ext.giveOrDrop(player, Item(Items.TOME_SOAKED_PAGE, PAGES))
        CollectionLog.record(player, SOURCE, listOf(Items.TOME_SOAKED_PAGE to PAGES))
        doubleItemMessageBox("You exchange a $short for 25 soaked pages.", item1 = item, item2 = Items.TOME_SOAKED_PAGE)
    }

    // ---- Gita Prymes ----

    /** Which pieces he paid the 1,200 flakes for (a bit each): turning those into spirit angler kit again is free. */
    private val CONVERTED = AttributeKey<Int>(persistenceKey = "tempoross_spirit_angler_paid")
    private const val FLAKES = 1_200
    val ANGLER = listOf(FishingItems.ANGLER_HAT, FishingItems.ANGLER_TOP, FishingItems.ANGLER_WADERS, FishingItems.ANGLER_BOOTS)
    private val PIECES = listOf("Angler hat", "Angler top", "Angler waders", "Angler boots")

    fun hasAngler(player: Player): Boolean = ANGLER.any { player.inventory.contains(it) }

    fun hasSpiritAngler(player: Player): Boolean = Tempoross.SPIRIT_ANGLER.any { player.inventory.contains(it) }

    /** Every piece in the pack, one after another. */
    suspend fun QueueTask.toSpiritAngler() {
        for (i in ANGLER.indices) {
            if (!player.inventory.contains(ANGLER[i])) continue
            val paid = ((player.attr[CONVERTED] ?: 0) shr i) and 1 == 1
            if (paid) messageBox("Gita Prymes will upgrade your ${PIECES[i]} for free, as you have already paid the conversion fee. Spirit Angler kit gives the same Fishing XP bonus as the regular Angler kit.")
            else messageBox("Gita Prymes wants 1,200 spirit flakes to upgrade your ${PIECES[i]}. Spirit Angler kit gives the same Fishing XP bonus as the regular Angler kit. If you change it back later, you will not get your spirit flakes back.")
            if (options("Proceed", "Cancel", title = "Upgrade your ${PIECES[i]}?") != 1) return
            if (!paid && player.inventory.getItemCount(FishingItems.SPIRIT_FLAKES) < FLAKES) return messageBox("You don't have enough spirit flakes.")
            if (!player.inventory.remove(ANGLER[i]).hasSucceeded()) return
            if (!paid) player.inventory.remove(FishingItems.SPIRIT_FLAKES, FLAKES)
            player.attr[CONVERTED] = (player.attr[CONVERTED] ?: 0) or (1 shl i)
            player.inventory.add(Tempoross.SPIRIT_ANGLER[i])
            CollectionLog.record(player, SOURCE, listOf(Tempoross.SPIRIT_ANGLER[i] to 1))
            messageBox("Gita Prymes exchanges your ${PIECES[i]} for Spirit Angler kit.")
        }
    }

    fun toAngler(player: Player) {
        for (i in ANGLER.indices) if (player.inventory.remove(Tempoross.SPIRIT_ANGLER[i]).hasSucceeded()) player.inventory.add(ANGLER[i])
    }

    private const val NETTING = 621
}
