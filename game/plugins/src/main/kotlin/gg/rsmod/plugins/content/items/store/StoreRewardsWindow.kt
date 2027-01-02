package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.items.store.StoreBoxConfig.Prize
import gg.rsmod.plugins.content.skills.summoning.Pets

/**
 * SPELER-20270102-13 (owner 2-1-2027: "akkoord !"): the "Rewards" option of the three chests in a window of the client (RspsRewardsWindow): every
 * prize of [StoreBoxConfig] with its chance and what it can be. It goes out once, as one text on the component of [StoreChestWindow.INTERFACE]
 * that is not drawn; the player looks through the three chests without the server.
 */
object StoreRewardsWindow {
    /** The hud message that says the interface is about to open as this window. */
    const val MESSAGE = "rewards78|1"
    private const val WORDS = 1

    /** The chests in the order of the window. */
    val CHESTS = listOf(StoreItems.DEADMAN_KEY, StoreItems.DEADMANS_FORTUNE_KEY, StoreItems.DEAD_COLD_CHEST)

    /** List of a prize -> the item that stands for it in the approved drawing; any other prize shows the first thing it can be. */
    private val ICONS =
        mapOf(
            "gear_10_17" to 22341, "gear_25_45" to 22356, "deadman_gear" to 26059, "handy" to 26384, "deadman_looks" to 24984,
            "deadman_weapons" to 24981, "deadman_top" to 26040, "scythes" to 26043, "sigils" to 25502, "trinkets" to 23823,
            "prayer_scrolls" to 24127, "ornament_kits" to 22348, "burden_trinkets" to 24236, "lamps" to 26500, "slayer_helmets" to 25981,
            "jackpot_deadman_key" to 24936,
        )
    private val POT_ICONS = mapOf("deadman" to 26043, "bonus" to 26500)

    /** The pet of the drawing. */
    private const val DEATH = "Death"

    fun shows(box: Int): Boolean = box in CHESTS

    fun open(
        player: Player,
        config: StoreBoxConfig,
        box: Int,
    ) {
        ClientHud.send(player, MESSAGE)
        player.openInterface(StoreChestWindow.INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(StoreChestWindow.INTERFACE, StoreChestWindow.CLOSE, -1..-1, 2)
        player.setComponentText(StoreChestWindow.INTERFACE, WORDS, words(config, box) { StoreBoxes.dry(player, it) })
    }

    /** open chest | three chests | the pots. A chest is guarantee~dry and its prizes, a pot its prizes, all between ^. */
    internal fun words(
        config: StoreBoxConfig,
        box: Int,
        dry: (Int) -> Int,
    ): String {
        val pots = config.pots.keys.toList()
        val chests =
            CHESTS.map { item ->
                val chest = config.boxes.getValue(item)
                val prizes = chest.prizes.sortedWith(compareBy({ !it.jackpot }, { -it.chance }))
                (listOf("${chest.guarantee}~${dry(item)}") + prizes.map { line(config, it, pots) }).joinToString("^")
            }
        val inside = pots.map { pot -> config.pots.getValue(pot).sortedByDescending { it.chance }.joinToString("^") { line(config, it, pots) } }
        return (listOf("${CHESTS.indexOf(box)}") + chests + inside).joinToString("|")
    }

    /** chance ~ name ~ jackpot ~ icon ~ pot ~ how many different ones ~ the items */
    private fun line(
        config: StoreBoxConfig,
        prize: Prize,
        pots: List<String>,
    ): String {
        val choices = choices(config, prize)
        val items = choices.flatten().distinct()
        val icon =
            when {
                prize.pot != null -> POT_ICONS[prize.pot]
                prize.trinket -> ICONS.getValue(StoreBoxConfig.BURDEN_TRINKETS)
                prize.pet == StoreBoxConfig.FIGHTING -> Pets.baseItem(DEATH)
                else -> ICONS[prize.list]?.takeIf { it in items }
            } ?: items.firstOrNull() ?: Items.COINS_995
        return listOf(prize.chance, prize.name, if (prize.jackpot) 1 else 0, icon, prize.pot?.let { pots.indexOf(it) } ?: -1, choices.size, items.joinToString(","))
            .joinToString("~")
    }

    /** Everything a prize can be; more than one item in a choice are given together. Empty for a pot: that has its own list. */
    private fun choices(
        config: StoreBoxConfig,
        prize: Prize,
    ): List<List<Int>> =
        when {
            prize.pot != null -> emptyList()
            prize.coins != null -> listOf(listOf(Items.COINS_995))
            prize.pet != null ->
                (if (prize.pet == StoreBoxConfig.FIGHTING) StoreBoxes.fightingPets().mapNotNull { it.variant?.pet } else config.pets.getValue(prize.pet))
                    .mapNotNull { Pets.baseItem(it) }.map { listOf(it) }
            prize.item != null -> listOf(listOf(prize.item))
            else -> config.lists.getValue(prize.list!!).distinct()
        }
}
