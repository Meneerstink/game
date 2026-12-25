package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.hasItem
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.quests.QuestStatus

/**
 * The champion's scrolls (OSRS Wiki "Champion's scroll"): 1/5,000 from every monster of the champion's race, for players with 32 quest points. The
 * table is always in the drop table (so the Drop Viewer shows it); [filter] takes the scroll away when the player may not get it.
 */
object ChampionScrolls {
    const val TABLE = "champion_scroll"
    const val ROLL = 5_000
    const val QUEST_POINTS = 32

    /** Monster names per champion: the "Sources" column of the OSRS Wiki. The Warriors' Guild cyclopes are not in it. */
    val SOURCES: Map<Champion, Set<String>> =
        mapOf(
            Champion.IMP to setOf("imp", "reanimated imp", "revenant imp"),
            Champion.GOBLIN to
                setOf(
                    "goblin", "cave goblin", "cave goblin guard", "goblin guard", "reanimated goblin", "revenant goblin", "sergeant grimspike",
                    "sergeant steelwill", "sergeant strongstack",
                ),
            Champion.SKELETON to
                setOf(
                    "skeleton", "calvar'ion", "vet'ion", "giant skeleton", "greater skeleton hellhound", "skeleton hellhound", "nazastarool",
                    "skeleton brute", "skeleton heavy", "skeleton hero", "skeleton mage", "skeleton thug", "skeleton warlord", "skogre", "undead one",
                ),
            Champion.ZOMBIE to
                setOf(
                    "zombie", "afflicted", "armoured zombie", "monkey zombie", "nazastarool", "skogre", "slash bash", "sorebones", "undead druid",
                    "undead lumberjack", "undead one", "undead zealot", "zogre", "zombie pirate", "zombie swab",
                ),
            Champion.GIANT to
                setOf("hill giant", "moss giant", "ice giant", "fire giant", "obor", "bryophyta", "black knight titan", "reanimated giant"),
            Champion.HOBGOBLIN to setOf("hobgoblin", "revenant hobgoblin"),
            Champion.GHOUL to setOf("ghoul"),
            Champion.EARTH_WARRIOR to setOf("earth warrior"),
            Champion.JOGRE to setOf("jogre"),
            Champion.LESSER_DEMON to setOf("lesser demon", "zakl'n gritch"),
        )

    fun championsOf(monster: String): List<Champion> = monster.trim().lowercase().let { name -> SOURCES.filterValues { name in it }.keys.toList() }

    /** Adds the scroll roll(s) of [npcId] to its drop table. */
    fun addTo(builder: DropTableBuilder, player: Player, npcId: Int) {
        val name = player.world.definitions.getNullable(NpcDef::class.java, npcId)?.name ?: return
        championsOf(name).forEachIndexed { i, champion ->
            builder.table(if (i == 0) TABLE else "${TABLE}_$i") {
                total(ROLL)
                obj(champion.scroll, slots = 1)
                nothing(ROLL - 1)
            }
        }
    }

    private const val DROPPED = "<col=ff0000>A Champion's scroll falls to the ground as you slay your opponent.</col>"
    private const val HAD_IT = "<col=ff0000>You have a funny feeling that you would have received a Champion's scroll...</col>"

    /** The rolled [items] without a scroll the player may not get: too few quest points, that champion beaten, or the scroll still in his possession. */
    fun filter(player: Player, items: List<Item>): List<Item> {
        if (items.none { it.id in Champion.BY_SCROLL }) return items
        return items.filter { item ->
            val champion = Champion.BY_SCROLL[item.id] ?: return@filter true
            when {
                QuestStatus.points(player) < QUEST_POINTS -> false
                ChampionsChallenge.hasDefeated(player, champion) || player.hasItem(champion.scroll) -> {
                    player.message(HAD_IT)
                    false
                }
                else -> {
                    player.message(DROPPED)
                    true
                }
            }
        }
    }
}
