package gg.rsmod.plugins.content.items.drop

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import gg.rsmod.plugins.content.skills.cooking.CookingData

/**
 * What a player drops by hand in the Wilderness. OSRS Wiki "Drop": "Items dropped in the Wilderness become visible to other players
 * immediately, except for consumables (e.g., food, potions) and raw food. Consumables dropped in the Wilderness despawn after 15
 * seconds." OSRS Wiki "Wilderness": "Cooked foods and potions never appear to other players", "Raw food no longer appears to other
 * players when dropped in the Wilderness", "Noted items will now appear in the wilderness instantly for all players if manually
 * dropped. This does not affect their behaviour if dropped on death."
 * An untradeable item never turns public (World.cycle), here as anywhere else.
 */
object WildernessDrops {
    /** 15 seconds. */
    const val CONSUMABLE_CYCLES = 25

    private val rawFood: Set<Int> by lazy { CookingData.values().map { it.raw }.toSet() }

    fun configure(
        definitions: DefinitionSet,
        floor: GroundItem,
    ) {
        if (floor.tile.getWildernessLevel() <= 0) return
        val def = definitions.getNullable(ItemDef::class.java, floor.item) ?: return
        when {
            def.noted -> floor.publicCycles = 0
            LootKeys.isFoodOrPotion(definitions, floor.item) -> {
                floor.staysPrivate = true
                floor.despawnCycles = CONSUMABLE_CYCLES
            }
            floor.item in rawFood || def.name.startsWith("Raw ", ignoreCase = true) -> floor.staysPrivate = true
            else -> floor.publicCycles = 0
        }
    }
}
