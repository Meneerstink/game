package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.items.store.StoreBoxConfig.Box
import gg.rsmod.plugins.content.items.store.StoreBoxConfig.Prize
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import gg.rsmod.plugins.content.mechanics.prayer.RuinousUnlocks
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.PetAccess
import gg.rsmod.plugins.content.skills.summoning.Pets
import kotlin.random.Random

/**
 * STORE-INHOUD-2912: opens the two keys and three boxes of the 78 Store. What is in them comes from [StoreBoxConfig]; this only draws and
 * hands over. The box goes first and the prize follows in the same tick, then the save is written: no way to get a prize twice or to lose
 * one. Room is asked for before anything is drawn, so a full backpack can never be used to refuse a prize.
 */
object StoreBoxes {
    /** What came out: [items] together, or a [pet] (with a trinket in [items] when it is an Upgraded one). */
    class Drawn(
        val prize: Prize,
        val items: List<Item> = emptyList(),
        val pet: String? = null,
    )

    enum class Result { OPENED, NO_BOX, SHUT, NO_ROOM }

    /** Item of the box -> how many he opened in a row without a jackpot ("26505=3;26508=1"). */
    val DRY = AttributeKey<String>(persistenceKey = "store_box_dry")

    fun decodeDry(text: String?): Map<Int, Int> =
        text.orEmpty().split(';').mapNotNull { part ->
            val (item, count) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            (item.toIntOrNull() ?: return@mapNotNull null) to (count.toIntOrNull() ?: return@mapNotNull null)
        }.toMap()

    fun dry(
        player: Player,
        box: Int,
    ): Int = decodeDry(player.attr[DRY])[box] ?: 0

    private fun setDry(
        player: Player,
        box: Int,
        count: Int,
    ) {
        player.attr[DRY] = (decodeDry(player.attr[DRY]) + (box to count)).entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }
    }

    /** The fighting pets a box can give: the ones that are not free or part of a membership. */
    fun fightingPets(): List<FightingPet> = FightingPet.ALL.filter { it.variant != null && PetAccess.of(it) in setOf(PetAccess.DICHT, PetAccess.LOS) }

    /** What he already has, as the draw asks it; a class of its own so a test can answer without a player. */
    interface Owned {
        fun pet(pet: String): Boolean

        fun item(item: Int): Boolean
    }

    private class OwnedBy(private val player: Player) : Owned {
        private val petsHad = Pets.ownedOnce(player)

        override fun pet(pet: String): Boolean = pet in petsHad || Pets.owns(player, pet)

        override fun item(item: Int): Boolean =
            when (item) {
                Items.RUINOUS_POWERS -> !RuinousUnlocks.eligibleForDrop(player)
                Items.DEXTEROUS_PRAYER_SCROLL, Items.ARCANE_PRAYER_SCROLL -> PrayerScrolls.knows(player, item) || Possessions.owns(player, setOf(item))
                Items.DEADEYE_PRAYER_SCROLL, Items.MYSTIC_VIGOUR_PRAYER_SCROLL ->
                    PrayerScrolls.Upgrade.values().any { it.scroll == item && it.learned(player) } || Possessions.owns(player, setOf(item))
                else -> Possessions.owns(player, setOf(item))
            }
    }

    /**
     * One prize of [prizes]. A prize that has nothing (left) for him falls out and the others are drawn again by their own chances;
     * [StoreBoxConfig] makes sure every table keeps a prize that can always be given.
     */
    internal fun drawFrom(
        config: StoreBoxConfig,
        prizes: List<Prize>,
        random: Random,
        owned: Owned,
    ): Drawn? {
        val left = prizes.toMutableList()
        while (left.isNotEmpty()) {
            var roll = random.nextInt(left.sumOf { it.chance })
            val prize = left.first { p -> (roll < p.chance).also { roll -= p.chance } }
            resolve(config, prize, random, owned)?.let { return it }
            left -= prize
        }
        return null
    }

    /** What [prize] turns into, or null when he has everything of it. The [Drawn.prize] of a pot is what came out of the pot. */
    private fun resolve(
        config: StoreBoxConfig,
        prize: Prize,
        random: Random,
        owned: Owned,
    ): Drawn? {
        prize.pot?.let { return drawFrom(config, config.pots.getValue(it), random, owned) }
        prize.coins?.let { return Drawn(prize, listOf(Item(Items.COINS_995, random.nextInt(it.first / COIN_STEP, it.last / COIN_STEP + 1) * COIN_STEP))) }
        prize.pet?.let { name ->
            val pets = if (name == StoreBoxConfig.FIGHTING) fightingPets().mapNotNull { it.variant?.pet } else config.pets.getValue(name)
            // A pet that is not loaded cannot be handed over: it is never drawn.
            val pet = pets.filter { Pets.baseItem(it) != null && !(prize.once && owned.pet(it)) }.randomOrNull(random) ?: return null
            val trinket = if (prize.trinket) config.lists.getValue(StoreBoxConfig.BURDEN_TRINKETS).random(random).map { Item(it) } else emptyList()
            return Drawn(prize, trinket, pet)
        }
        val entries = prize.item?.let { listOf(listOf(it)) } ?: config.lists.getValue(prize.list!!)
        val entry = entries.filterNot { prize.once && it.all(owned::item) }.randomOrNull(random) ?: return null
        return Drawn(prize, entry.map { Item(it) })
    }

    /** The draw of a whole [box] after [dry] of them without a jackpot; the guarantee gives the jackpot when there is one left for him. */
    internal fun draw(
        config: StoreBoxConfig,
        box: Box,
        dry: Int,
        random: Random,
        owned: Owned,
    ): Drawn {
        if (dry >= box.guarantee) drawFrom(config, box.prizes.filter { it.jackpot }, random, owned)?.let { return it }
        return checkNotNull(drawFrom(config, box.prizes, random, owned)) { "${box.name} had nothing to give" }
    }

    /** The most separate items one prize of this config can be: that much room he needs, whatever comes out. */
    fun roomNeeded(config: StoreBoxConfig): Int =
        maxOf(2, config.lists.values.maxOf { list -> list.maxOf { it.size } })

    /** The box makes one space itself. */
    fun hasRoom(
        player: Player,
        config: StoreBoxConfig,
    ): Boolean = player.inventory.freeSlotCount + 1 + player.bank.freeSlotCount >= roomNeeded(config)

    fun open(
        player: Player,
        slot: Int,
        random: Random = Random.Default,
        config: StoreBoxConfig? = StoreBoxConfig.current,
        onDrawn: (Drawn) -> Unit = {},
    ): Result {
        val held = player.inventory[slot] ?: return Result.NO_BOX
        if (config == null) return Result.SHUT
        val box = config.boxes[held.id] ?: return Result.NO_BOX
        if (!hasRoom(player, config)) return Result.NO_ROOM
        val dry = dry(player, box.item)
        val drawn = draw(config, box, dry, random, OwnedBy(player))
        if (!player.inventory.remove(box.item, 1, assureFullRemoval = true, beginSlot = slot).hasSucceeded()) return Result.NO_BOX
        setDry(player, box.item, if (drawn.prize.jackpot) 0 else dry + 1)
        val given = give(player, drawn)
        val found = given.first
        box.sounds.forEachIndexed { i, sound -> player.playSound(sound, delay = i * SOUND_GAP) }
        val opened = if (box.item in StoreItems.KEYS) "unlock the chest with your ${box.name}" else "open the ${box.name}"
        if (box.item in StoreItems.KEYS) {
            // SPELER-20270101-6 (owner 1-1-2027): the two Deadman chests have a line of their own, each in the colour of its key.
            val fortune = box.item == StoreItems.DEADMANS_FORTUNE_KEY
            player.message("<col=${if (fortune) "d08000" else "ef1020"}>${if (fortune) "Deadman's Fortune Chest" else "Deadman Chest"}:</col> <col=${DeadmanChestWorld.BROADCAST_COLOUR}>$found</col>")
        } else {
            player.message("<col=00ff00>You $opened and find: $found!</col>")
        }
        if (drawn.prize.jackpot) {
            val name = gg.rsmod.util.Misc.formatForDisplay(player.username)
            player.world.players.forEach { it.message("<col=${DeadmanChestWorld.BROADCAST_COLOUR}>$name hit the jackpot of a ${box.name}: $found!</col>") }
        }
        Trace.log(Trace.Cat.ITEM) { "store: ${player.username} opened a ${box.name} (dry $dry): $found ${drawn.items.map { it.id }}" }
        player.persistNow()
        StoreChestWindow.show(player, box.item, given.second)
        onDrawn(drawn)
        return Result.OPENED
    }

    /** Backpack first, then the bank; returns what he got in words and for the window of the chests. */
    private fun give(
        player: Player,
        drawn: Drawn,
    ): Pair<String, StoreChestWindow.Found> {
        val names = ArrayList<String>()
        val itemNames = ArrayList<String>()
        var award: Pets.Award? = null
        var petItem: Pair<Int, String>? = null
        drawn.pet?.let { pet ->
            award = Pets.award(player, pet, purchased = true)
            val item = Pets.baseItem(pet)
            val name = item?.let { player.world.definitions.get(ItemDef::class.java, it).name } ?: pet
            petItem = item?.let { it to name }
            names += name
        }
        var banked = false
        drawn.items.forEach { item ->
            val name = player.world.definitions.get(ItemDef::class.java, item.id).name
            itemNames += name
            names += if (item.amount > 1) "${String.format(java.util.Locale.US, "%,d", item.amount)} ${name.lowercase()}" else name
            if (player.inventory.add(item.id, item.amount, assureFullInsertion = true).hasSucceeded()) return@forEach
            if (player.bank.add(item.id, item.amount, assureFullInsertion = true).hasSucceeded()) {
                banked = true
            } else {
                Trace.problem(Trace.Cat.ITEM) { "store: no room for ${item.id} x${item.amount} of ${player.username} - give it back by hand" }
                player.message("<col=ff0000>There was no room for $name. Please report this: it is written down for you.</col>")
            }
        }
        if (banked) player.message("Your backpack is full, so it was sent to your bank.")
        return names.joinToString(", ") to StoreChestWindow.Found(drawn.prize.jackpot, drawn.items, itemNames, banked, petItem, award)
    }

    /** The odds as he can read them in the game: the same numbers as the config, so the same as the website. */
    fun odds(
        config: StoreBoxConfig,
        box: Box,
        dry: Int,
    ): List<String> =
        buildList {
            box.prizes.forEach { add("${it.chance}%  ${it.name}${if (it.jackpot) "  (jackpot)" else ""}") }
            add("")
            add("Guarantee: after ${box.guarantee} without a jackpot the next one is a jackpot.")
            add("You have opened $dry without one.")
            box.prizes.mapNotNull { it.pot }.distinct().forEach { pot ->
                add("")
                add("<col=ff981f>${pot.replaceFirstChar { it.uppercase() }} pot</col>")
                config.pots.getValue(pot).forEach { add("${it.chance}%  ${it.name}") }
            }
            add("")
            add("You never get a pet, scroll or look you already have:")
            add("another prize of the same list is drawn instead.")
        }

    private const val COIN_STEP = 10_000

    /** Client ticks between the sound of the lock and that of the lid. */
    private const val SOUND_GAP = 40
}
