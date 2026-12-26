package gg.rsmod.plugins.content.items.potion

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBank

/**
 * WENS-POTION-BARREL-2412: the OSRS Chugging barrel (OSRS Wiki + its transcript, read 26-12; item batch 'chugging-barrel').
 * - Up to [KINDS] different potions, [MAX_DOSES] doses each; barbarian mixes yes, hunter's mixes no; the empty vials are given back.
 * - Drink takes one dose of every potion, in the order of the barrel. Only in or next to a bank.
 * - The contents live on the PLAYER ("Its contents are also preserved even when the barrel is lost", also read after assembling a new
 *   one); an unprotected PvP death deletes them ([clear]) and drops the disassembled barrel.
 * ADAPTED: the bank window of this server is not the OSRS one, so filling, emptying and the order go through the Open option and
 * the four saved load-outs of OSRS are absent.
 */
object ChuggingBarrel {
    const val LOOSE = 26426 // OSRS 30002
    const val ASSEMBLED = 26428 // OSRS 30000

    const val KINDS = 5
    const val MAX_DOSES = 100

    val CONTENTS = AttributeKey<String>(persistenceKey = "osrs_chugging_barrel")

    /** One potion of the barrel: [items] = the dose items, most doses first; [sips] = the matching [Potion] rows. */
    class Kind(val sips: List<Potion>) {
        val items: List<Int> = sips.map { it.item }
        val key: Int get() = items.first()

        fun doses(item: Int): Int = items.size - items.indexOf(item)

        fun item(doses: Int): Int = items[items.size - doses]
    }

    /** Every potion that ends in an empty vial: four-dose potions and two-dose barbarian mixes, no hunter's mixes. */
    val kinds: List<Kind> by lazy {
        val byItem = Potion.values().associateBy { it.item }
        val followUps = Potion.values().map { it.replacement }.toSet()
        Potion.values()
            .filter { it.item !in followUps && it.potionType !in SkillPotions.HUNTER_MIXES }
            .map { first -> generateSequence(first) { byItem[it.replacement] }.toList() }
            .filter { it.last().replacement == Items.VIAL && (it.size == 4 || it.size == 2) }
            .map { Kind(it) }
    }

    private val kindByItem: Map<Int, Kind> by lazy { kinds.flatMap { k -> k.items.map { it to k } }.toMap() }

    fun kindOf(item: Int): Kind? = kindByItem[item]

    fun name(world: World, kind: Kind): String =
        world.definitions.get(ItemDef::class.java, kind.key).name.replace(Regex(" ?\\([1-4]\\)$"), "")

    /** The stored doses in drinking order. */
    fun contents(player: Player): LinkedHashMap<Kind, Int> {
        val map = LinkedHashMap<Kind, Int>()
        player.attr[CONTENTS]?.split(',')?.forEach {
            val (id, doses) = it.split(':').mapNotNull(String::toIntOrNull).takeIf { p -> p.size == 2 } ?: return@forEach
            val kind = kindOf(id) ?: return@forEach
            if (doses > 0) map[kind] = doses
        }
        return map
    }

    private fun save(player: Player, map: Map<Kind, Int>) {
        val text = map.filter { it.value > 0 }.entries.joinToString(",") { "${it.key.key}:${it.value}" }
        if (text.isEmpty()) player.attr.remove(CONTENTS) else player.attr[CONTENTS] = text
    }

    fun clear(player: Player) = player.attr.remove(CONTENTS)

    /** The OSRS bank rule for every use of the barrel. */
    fun atBank(player: Player): Boolean {
        if (SigilBank.atBank(player)) return true
        player.message("You can only use the chugging barrel at a bank.")
        return false
    }

    /** Swaps the item in [slot] between the two states. */
    fun swap(player: Player, slot: Int, from: Int, to: Int): Boolean {
        if (player.inventory[slot]?.id != from) return false
        player.inventory[slot] = Item(to)
        player.animate(Anims.PESTLE_MORTAR_GRIND)
        player.playSound(Sfx.GRIND)
        return true
    }

    /** Moves the potions of [kind] from [source] into the barrel, whole vials only; returns the doses that went in. */
    private fun move(player: Player, source: ItemContainer, kind: Kind): Int {
        val map = contents(player)
        var stored = map[kind] ?: 0
        if (stored == 0 && map.size >= KINDS) return 0
        var moved = 0
        for (item in kind.items) {
            val doses = kind.doses(item)
            val want = minOf(source.getItemCount(item), (MAX_DOSES - stored) / doses)
            if (want <= 0) continue
            val taken = source.remove(item, want).completed
            if (taken <= 0) continue
            source.add(Items.VIAL, taken, assureFullInsertion = false)
            stored += taken * doses
            moved += taken * doses
        }
        if (moved > 0) {
            map[kind] = stored
            save(player, map)
        }
        return moved
    }

    /** A potion used on the barrel: all carried potions of that kind go in. */
    fun fill(player: Player, item: Int) {
        if (!atBank(player)) return
        val kind = kindOf(item) ?: return player.message("You can't store that in the chugging barrel.")
        val name = name(player.world, kind)
        val moved = move(player, player.inventory, kind)
        if (moved > 0) player.playSound(Sfx.VIAL_POUR)
        player.message(filled(moved, name))
    }

    private fun filled(doses: Int, name: String) =
        if (doses > 0) "Your chugging barrel has been filled with $doses doses of $name." else "Your chugging barrel doesn't have space to store any more $name."

    /** Tops every stored potion up to [MAX_DOSES] from the bank. */
    fun refill(player: Player) {
        if (!atBank(player)) return
        var any = false
        for (kind in contents(player).keys) {
            val moved = move(player, player.bank, kind)
            if (moved > 0) {
                any = true
                player.message(filled(moved, name(player.world, kind)))
            }
        }
        if (!any) player.message("There is nothing in your bank to add to the chugging barrel.")
    }

    /** Puts the doses of [kind] back in the bank as potions; what does not fit stays in the barrel. */
    fun empty(player: Player, kind: Kind) {
        if (!atBank(player)) return
        val map = contents(player)
        var left = map[kind] ?: return
        val full = kind.items.size
        if (left >= full) left -= full * player.bank.add(kind.key, left / full, assureFullInsertion = false).completed
        if (left in 1 until full && player.bank.add(kind.item(left), 1).hasSucceeded()) left = 0
        map[kind] = left
        save(player, map)
        val name = name(player.world, kind)
        player.message(if (left == 0) "Your $name has been put in your bank." else "Your bank has no room for all of your $name.")
    }

    fun drinkFirst(player: Player, kind: Kind) {
        val map = contents(player)
        val doses = map.remove(kind) ?: return
        save(player, linkedMapOf(kind to doses).also { it.putAll(map) })
    }

    /** One dose of every potion in the barrel, in order. A potion that cannot be drunk now keeps its dose. */
    fun drink(player: Player) {
        if (!Potions.canDrink(player) || !atBank(player)) return
        var drunk = 0
        for (kind in contents(player).keys) {
            val map = contents(player)
            val doses = map[kind] ?: continue
            val potion = kind.sips.last()
            if (Potions.refuses(player, potion)) continue
            map[kind] = doses - 1
            save(player, map) // first the dose, then the effect: a failing effect never gives a free dose
            Potions.effect(player, potion)
            if (potion.mixHeal > 0) player.heal(potion.mixHeal)
            drunk++
            val name = name(player.world, kind).lowercase()
            player.filterableMessage(if (doses > 1) "You drink some of your $name." else "You have finished all your doses of $name in your barrel.")
        }
        if (drunk == 0) return player.message("You have no options in your barrel that you can drink.")
        player.animate(Anims.EAT_FOOD)
        player.playSound(Sfx.LIQUID)
    }
}
