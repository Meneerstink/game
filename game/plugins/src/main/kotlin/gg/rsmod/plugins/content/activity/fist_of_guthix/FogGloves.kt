package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.message

/** The ten pairs of gloves that help with a skill; [uses] until they crumble, [target] the rune, fish or herb they are for. */
enum class FogGlove(val item: Int, val uses: Int, val target: Int) {
    IRIT(12856, 100, Items.GRIMY_IRIT),
    AVANTOE(12857, 100, Items.GRIMY_AVANTOE),
    KWUARM(12858, 100, Items.GRIMY_KWUARM),
    CADANTINE(12859, 100, Items.GRIMY_CADANTINE),
    SWORDFISH(12860, 1000, Items.RAW_SWORDFISH),
    SHARK(12861, 1000, Items.RAW_SHARK),
    DRAGON_SLAYER(12862, 1000, -1),
    AIR(12863, 1000, Items.AIR_RUNE),
    WATER(12864, 1000, Items.WATER_RUNE),
    EARTH(12865, 1000, Items.EARTH_RUNE),
    ;

    companion object {
        val BY_ITEM = values().associateBy { it.item }
        val HERBS = setOf(IRIT, AVANTOE, KWUARM, CADANTINE)
    }
}

/**
 * RuneScape Wiki "Irit gloves" (half of the herb drops becomes irit, 100 drops), "Swordfish gloves"/"Shark gloves" (100 more xp per fish,
 * 1,000 fish), "Air runecrafting gloves" (double xp, 1,000 essence) and "Dragon slayer gloves" (15% more Slayer xp and 10% accuracy
 * against dragons on a task, a charge every other kill). The uses are kept on the pair itself.
 */
object FogGloves {
    private const val FISH_XP = 100.0
    private const val SLAYER_BONUS = 0.15
    private const val DRAGON_ACCURACY = 1.10

    fun worn(player: Player): FogGlove? = player.equipment[EquipmentType.GLOVES.id]?.let { FogGlove.BY_ITEM[it.id] }

    fun usesLeft(item: Item): Int = item.attr[ItemAttribute.CHARGES] ?: (FogGlove.BY_ITEM[item.id]?.uses ?: 0)

    /** Uses up at most [amount] and returns how many were left for it. */
    internal fun use(player: Player, amount: Int = 1): Int {
        val slot = EquipmentType.GLOVES.id
        val item = player.equipment[slot] ?: return 0
        val left = usesLeft(item)
        val used = minOf(amount, left)
        if (left - used > 0) {
            item.attr[ItemAttribute.CHARGES] = left - used
        } else {
            player.equipment[slot] = null
            gg.rsmod.game.action.EquipAction.onItemUnequip(player, item.id, slot)
            player.addBlock(UpdateBlockType.APPEARANCE)
            player.message("The charges in your gloves have been used up and they crumble to dust.")
        }
        return used
    }

    /** [essence] pieces became [rune] at [xp] each: the gloves give the same once more. */
    fun runecrafted(player: Player, rune: Int, xp: Double, essence: Int) {
        val glove = worn(player) ?: return
        if (essence > 0 && glove.target == rune) player.addXp(Skills.RUNECRAFTING, xp * use(player, essence))
    }

    fun caught(player: Player, fish: Int) {
        val glove = worn(player) ?: return
        if (glove.target == fish) player.addXp(Skills.FISHING, FISH_XP * use(player))
    }

    /** The rolled [items] of a kill: a grimy herb has a 50% chance of being the herb of the gloves. */
    fun herbs(player: Player, items: List<Item>, roll: () -> Boolean = { player.world.random(1) == 0 }): List<Item> {
        val glove = worn(player)?.takeIf { it in FogGlove.HERBS } ?: return items
        return items.map { item ->
            if (item.id !in GRIMY) return@map item
            val result = if (item.id != glove.target && roll()) Item(glove.target, item.amount) else item
            if (result.id == glove.target && worn(player) == glove) use(player)
            result
        }
    }

    private val GRIMY =
        setOf(
            Items.GRIMY_GUAM, Items.GRIMY_MARRENTILL, Items.GRIMY_TARROMIN, Items.GRIMY_HARRALANDER, Items.GRIMY_RANARR, Items.GRIMY_IRIT,
            Items.GRIMY_AVANTOE, Items.GRIMY_KWUARM, Items.GRIMY_CADANTINE, Items.GRIMY_LANTADYME, Items.GRIMY_DWARF_WEED,
        )

    private fun isDragon(npc: Npc): Boolean =
        npc.world.definitions.getNullable(NpcDef::class.java, npc.id)?.name?.lowercase()?.let { "dragon" in it && "wyvern" !in it } == true

    /** Extra Slayer xp for a dragon killed on a task that gave [xp]. */
    fun slayerXp(player: Player, npc: Npc, xp: Double): Double {
        if (worn(player) != FogGlove.DRAGON_SLAYER || !isDragon(npc)) return 0.0
        if (player.world.random(1) == 0) use(player)
        return xp * SLAYER_BONUS
    }

    fun dragonAccuracy(attacker: Pawn, target: Pawn): Double {
        if (attacker !is Player || target !is Npc || worn(attacker) != FogGlove.DRAGON_SLAYER || !isDragon(target)) return 1.0
        if ((attacker.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] ?: 0) <= 0) return 1.0
        return if (gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.matches(attacker, target)) DRAGON_ACCURACY else 1.0
    }
}
