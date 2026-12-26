package gg.rsmod.plugins.content.skills.smithing

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.hasItem
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.produceItemBox

/**
 * AUDIT-2612: spears and hastae on the barbarian anvils (OSRS Wiki "Barbarian Training#Smithing" and the recipe tables, 26-12-2026): one bar
 * and one log, a hammer, 4 ticks. Nobody could make them, so the hard and the elite Kandarin diary (adamant spear and rune hasta at Otto's
 * Grotto) could not be done. Otto teaches the spears after his fishing lesson and the hastae once a spear is made.
 * ADAPTED: Tai Bwo Wannai Trio cannot be played here and is not asked for; bars without logs still open the normal smithing window.
 */
object BarbarianSmithing {
    data class Metal(val bar: Int, val log: Int, val spear: Int, val hasta: Int, val level: Int, val xp: Double)

    val METALS =
        listOf(
            Metal(Items.BRONZE_BAR, Items.LOGS, Items.BRONZE_SPEAR, Items.BRONZE_HASTA, 5, 25.0),
            Metal(Items.IRON_BAR, Items.OAK_LOGS, Items.IRON_SPEAR, Items.IRON_HASTA, 20, 50.0),
            Metal(Items.STEEL_BAR, Items.WILLOW_LOGS, Items.STEEL_SPEAR, Items.STEEL_HASTA, 35, 75.0),
            Metal(Items.MITHRIL_BAR, Items.MAPLE_LOGS, Items.MITHRIL_SPEAR, Items.MITHRIL_HASTA, 55, 100.0),
            Metal(Items.ADAMANT_BAR, Items.YEW_LOGS, Items.ADAMANT_SPEAR, Items.ADAMANT_HASTA, 75, 125.0),
            Metal(Items.RUNE_BAR, Items.MAGIC_LOGS, Items.RUNE_SPEAR, Items.RUNE_HASTA, 90, 150.0),
        )

    /** 0 = not taught, 1 = spears taught, 2 = a spear made, 3 = hastae taught, 4 = a hasta made. */
    val STAGE = AttributeKey<Int>(persistenceKey = "barbarian_smithing")
    const val SPEARS_TAUGHT = 1
    const val SPEAR_MADE = 2
    const val HASTAE_TAUGHT = 3
    const val HASTA_MADE = 4

    fun stage(player: Player): Int = player.attr[STAGE] ?: 0

    /** The metals of [bar] (or of every bar) the player carries a bar and the right logs for, the best one he can work first. */
    fun carried(player: Player, bar: Int? = null): Metal? {
        val ready = METALS.filter { (bar == null || it.bar == bar) && player.inventory.contains(it.bar) && player.inventory.contains(it.log) }
        return ready.lastOrNull { player.skills.getCurrentLevel(Skills.SMITHING) >= it.level } ?: ready.firstOrNull()
    }

    fun products(player: Player, metal: Metal): List<Int> = if (stage(player) >= HASTAE_TAUGHT) listOf(metal.spear, metal.hasta) else listOf(metal.spear)

    /** Opens the choice of spear and hasta; false = nothing for this anvil in the pack, the caller goes on with normal smithing. */
    fun open(player: Player, bar: Int? = null): Boolean {
        val metal = carried(player, bar) ?: return false
        if (stage(player) < SPEARS_TAUGHT) {
            player.filterableMessage("Otto Godblessed could teach you how to forge a spear from this.")
            return false
        }
        if (!canWork(player, metal)) return true
        player.queue {
            val most = minOf(player.inventory.getItemCount(metal.bar), player.inventory.getItemCount(metal.log))
            produceItemBox(*products(player, metal).toIntArray(), maxItems = most) { item, amount ->
                queue { make(this, metal, item, amount) }
            }
        }
        return true
    }

    fun canWork(player: Player, metal: Metal): Boolean {
        if (!player.inventory.contains(Items.HAMMER)) {
            player.message("You need a hammer to work the metal with.")
            return false
        }
        if (player.skills.getCurrentLevel(Skills.SMITHING) < metal.level) {
            player.message("You need a Smithing level of ${metal.level} to forge this.")
            return false
        }
        return true
    }

    /** One [item] ([Metal.spear] or [Metal.hasta]) of one bar and one log; false (and nothing changed) when that cannot be done. */
    fun forge(player: Player, metal: Metal, item: Int): Boolean {
        val inventory = player.inventory
        if (item !in products(player, metal) || !canWork(player, metal) || !inventory.contains(metal.bar) || !inventory.contains(metal.log)) return false
        inventory.remove(metal.bar, 1)
        inventory.remove(metal.log, 1)
        inventory.add(item, 1) // two slots came free
        player.addXp(Skills.SMITHING, metal.xp, checkBrawlingGloves = true)
        val made = if (item == metal.hasta) HASTA_MADE else SPEAR_MADE
        if (stage(player) == made - 1) player.attr[STAGE] = made
        player.filterableMessage("You forge ${player.world.definitions.get(ItemDef::class.java, item).name.lowercase().let { if (it.firstOrNull() in setOf('a', 'e', 'i', 'o', 'u')) "an $it" else "a $it" }}.")
        return true
    }

    private suspend fun make(task: QueueTask, metal: Metal, item: Int, amount: Int) {
        val player = task.player
        repeat(amount) {
            if (!player.inventory.contains(metal.bar) || !player.inventory.contains(metal.log)) return
            player.animate(Anims.SMITH_ANVIL)
            task.wait(2)
            if (!forge(player, metal, item)) return
            task.wait(2)
        }
    }
}

/**
 * AUDIT-2612, OSRS Wiki "Gold helmet": three gold bars and a hammer on any anvil, 50 Smithing, 30 experience, not while you own one. Nobody
 * could make it, so the medium Wilderness diary ("Smith a Gold helmet") could not be done. ADAPTED: Between a Rock... is not asked for.
 */
object GoldHelmet {
    const val BARS = 3
    const val LEVEL = 50
    const val XP = 30.0

    fun refusal(player: Player): String? =
        when {
            !player.inventory.contains(Items.HAMMER) -> "You need a hammer to work the metal with."
            player.skills.getCurrentLevel(Skills.SMITHING) < LEVEL -> "You need a Smithing level of $LEVEL to make a gold helmet."
            player.inventory.getItemCount(Items.GOLD_BAR) < BARS -> "You need $BARS gold bars to make a gold helmet."
            player.hasItem(Items.GOLD_HELMET) -> "You already have a gold helmet."
            else -> null
        }

    fun make(player: Player): Boolean {
        refusal(player)?.let {
            player.message(it)
            return false
        }
        player.inventory.remove(Items.GOLD_BAR, BARS)
        player.inventory.add(Items.GOLD_HELMET, 1)
        player.addXp(Skills.SMITHING, XP, checkBrawlingGloves = true)
        player.filterableMessage("You hammer the gold bars into a helmet.")
        return true
    }
}
