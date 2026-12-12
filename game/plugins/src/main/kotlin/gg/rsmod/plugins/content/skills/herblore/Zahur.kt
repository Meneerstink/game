package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.items.ItemContents

object Zahur {
    const val PRICE = 200
    const val NO_HERBS = "I didn't find anything that I could clean."
    const val JUNGLE_HERBS = "$NO_HERBS Unfortunately I'm not very good at cleaning jungle herbs."
    const val NOTED_LOCKED = "I can clean noted herbs after you complete the hard Desert Diary."

    val jungleHerbs = setOf(Items.GRIMY_ARDRIGAL, Items.GRIMY_ROGUES_PURSE, Items.GRIMY_SITO_FOIL,
        Items.GRIMY_SNAKE_WEED, Items.GRIMY_VOLENCIA_MOSS)

    // OSRS shared herbs. HerbData also contains Daemonheim, juju and other 667-only herbs.
    private val sharedHerbs = listOf(HerbData.GUAM, HerbData.MARRENTILL, HerbData.TARROMIN, HerbData.HARRALANDER,
        HerbData.RANARR, HerbData.TOADFLAX, HerbData.IRIT, HerbData.AVANTOE, HerbData.KWUARM, HerbData.SNAPDRAGON,
        HerbData.CADANTINE, HerbData.LANTADYME, HerbData.DWARF_WEED, HerbData.TORSTOL)

    fun recipes(definitions: DefinitionSet, noted: Boolean): Map<Int, Int> = buildMap {
        for (herb in sharedHerbs) {
            put(herb.grimy, herb.clean)
            if (noted) {
                val input = definitions.get(ItemDef::class.java, herb.grimy).noteLinkId
                val output = definitions.get(ItemDef::class.java, herb.clean).noteLinkId
                if (input > 0 && output > 0) put(input, output)
            }
        }
    }

    fun notedUnlocked(player: Player) = Diaries.tierDone(player, Diaries.Diary.DESERT, Diaries.Tier.HARD)

    fun offer(player: Player, selectedSlot: Int? = null): Map<Int, Int> {
        val allowed = recipes(player.inventory.definitions, notedUnlocked(player))
        if (selectedSlot != null) {
            val id = player.inventory[selectedSlot]?.id ?: return emptyMap()
            return if (id in allowed) mapOf(id to 1) else emptyMap()
        }
        return allowed.keys.associateWith(player.inventory::getItemCount).filterValues { it > 0 }
    }

    fun cost(offer: Map<Int, Int>): Long = offer.values.sumOf { it.toLong() } * PRICE

    fun unavailable(player: Player): String {
        val inventory = player.inventory
        val notedOnly = recipes(inventory.definitions, true).keys - recipes(inventory.definitions, false).keys
        return when {
            !notedUnlocked(player) && notedOnly.any(inventory::contains) -> NOTED_LOCKED
            jungleHerbs.any(inventory::contains) -> JUNGLE_HERBS
            else -> NO_HERBS
        }
    }

    fun clean(player: Player, confirmed: Map<Int, Int>, selectedSlot: Int? = null): String {
        if (confirmed.isEmpty() || confirmed != offer(player, selectedSlot)) return NO_HERBS
        val price = cost(confirmed)
        val inventory = player.inventory
        if (price > inventory.getItemCount(Items.COINS_995)) return "You don't have enough coins for me to clean your herbs."

        val staged = ItemContainer(inventory)
        val allowed = recipes(inventory.definitions, notedUnlocked(player))
        if (!staged.remove(Items.COINS_995, price.toInt()).hasSucceeded()) return NO_HERBS
        for ((id, count) in confirmed) {
            if (!staged.remove(id, count, beginSlot = selectedSlot ?: -1).hasSucceeded()) return NO_HERBS
        }
        for ((id, count) in confirmed) {
            if (!staged.add(allowed.getValue(id), count).hasSucceeded()) return ItemContents.NO_SPACE
        }
        for (slot in 0 until inventory.capacity) {
            if (inventory[slot]?.id != staged[slot]?.id || inventory[slot]?.amount != staged[slot]?.amount) {
                inventory[slot] = staged[slot]
            }
        }
        if (selectedSlot == null) Diaries.event(player, "zahur:clean")
        return "I've cleaned your herbs."
    }
}
