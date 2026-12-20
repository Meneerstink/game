package gg.rsmod.plugins.content.skills.construction.mahogany

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys

/**
 * SPELER-20261220-3 (eigenaar 20-12 'phials npc checken op bug abuse in onze dmm server ... geen noted food ... ook niet met onze
 * geimporte dingen'): which banknotes Phials exchanges.
 *
 * Deadman: noted food may only become food at a bank, with the eat delay of [gg.rsmod.plugins.content.objs.bank_locs.NotedFoodOnBank]
 * (OSRS Deadman: Armageddon); Phials stands in the open, so he never hands out food or potions - neither the 2011 tables nor
 * anything the cache marks "Eat" / "Drink" (OSRS-imported food, brews, divine potions: [LootKeys.isFoodOrPotion]).
 * A banknote must also be a real one: its unnoted item exists, is not itself a note and links back to this note (a broken link
 * in an imported item could otherwise turn a cheap note into another item).
 */
object PhialsExchange {
    /** What Phials says instead of exchanging [noteId], or null when he exchanges it (then [unnoted] gives the item). */
    fun refusal(
        definitions: DefinitionSet,
        noteId: Int,
    ): String? {
        val def = definitions.getNullable(ItemDef::class.java, noteId) ?: return NOT_A_NOTE
        if (!def.noted) return NOT_A_NOTE
        val real = unnoted(definitions, noteId) ?: return NOT_A_NOTE
        if (LootKeys.isFoodOrPotion(definitions, real)) return NO_FOOD
        return null
    }

    /** The item a real banknote [noteId] stands for, or null when the note link is broken. */
    fun unnoted(
        definitions: DefinitionSet,
        noteId: Int,
    ): Int? {
        val def = definitions.getNullable(ItemDef::class.java, noteId) ?: return null
        if (!def.noted) return null
        val real = def.noteLinkId
        if (real <= 0 || real == noteId) return null
        val realDef = definitions.getNullable(ItemDef::class.java, real) ?: return null
        if (realDef.noted || realDef.noteLinkId != noteId) return null
        return real
    }

    const val NOT_A_NOTE = "Sorry, I only exchange banknotes."
    const val NO_FOOD = "Sorry, I don't exchange food or potions - this is Deadman, take them to a bank."
}
