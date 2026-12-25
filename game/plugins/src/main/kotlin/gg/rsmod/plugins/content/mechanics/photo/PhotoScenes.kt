package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.Area
import gg.rsmod.plugins.api.cfg.Items

/**
 * FOTO-SCENES-2512 (owner 25-12 'optie 2'): ready-made photo scenes. One button brings the director to a good-looking spot (or stays where
 * he is), takes the old bots away and puts down a new cast that is dressed for it and busy.
 * The key list is what the client's Photo Studio sends (`hud photo scene <key> [go]`).
 */
object PhotoScenes {
    enum class Action { SKILL, TEAMS, EMOTE, STROLL, BOSS }

    /** [area] on height [level] is where the director lands; [outfit] replaces those slots of the bots' own gear. */
    class PhotoScene(val key: String, val label: String, val area: Area, val level: Int, val bots: Int, val action: Action,
        val tier: String = "mix", val budget: String = "mix", val outfit: IntArray = intArrayOf(), val skill: PhotoSkills.Skill? = null,
        val formation: String = "circle", val emote: String = "")

    private fun around(x: Int, z: Int, radius: Int = 2) = Area(x - radius, z - radius, x + radius, z + radius)

    private val ANGLER = intArrayOf(26405, 26406, 26407, 26408) // Spirit angler headband, top, waders, boots (items.yml)
    private val LUMBERJACK = intArrayOf(Items.LUMBERJACK_HAT, Items.LUMBERJACK_TOP, Items.LUMBERJACK_LEGS, Items.LUMBERJACK_BOOTS)
    private val MINER = intArrayOf(Items.GOLDEN_MINING_HELMET, Items.GOLDEN_MINING_TOP, Items.GOLDEN_MINING_TROUSERS, Items.GOLDEN_MINING_GLOVES, Items.GOLDEN_MINING_BOOTS)

    val ALL = listOf(
        PhotoScene("fishcave", "Fishing in the Living Rock Caverns", around(3655, 5143, 4), 0, 8, Action.SKILL,
            outfit = ANGLER + Items.FISHING_CAPE_T, skill = PhotoSkills.Skill.FISHING),
        PhotoScene("fishvillage", "Fishing at Catherby", around(2845, 3433), 0, 10, Action.SKILL, skill = PhotoSkills.Skill.FISHING),
        PhotoScene("woodcut", "Woodcutting at Draynor", around(3087, 3234), 0, 8, Action.SKILL,
            outfit = LUMBERJACK + Items.WOODCUTTING_CAPE, skill = PhotoSkills.Skill.WOODCUTTING),
        PhotoScene("mine", "Mining at Varrock east", around(3285, 3365), 0, 8, Action.SKILL,
            outfit = MINER + Items.MINING_CAPE_T, skill = PhotoSkills.Skill.MINING),
        PhotoScene("smith", "Smithing at Varrock west", around(3188, 3425), 0, 6, Action.SKILL,
            outfit = intArrayOf(Items.SMITHING_CAPE_T), skill = PhotoSkills.Skill.SMITHING),
        PhotoScene("pvp", "PvP war at the Lava Maze", around(3028, 3842), 0, 16, Action.TEAMS, tier = "max", budget = "high"),
        PhotoScene("bank", "Busy Grand Exchange", around(3164, 3487), 0, 20, Action.STROLL),
        PhotoScene("clan", "Clan photo in Falador park", around(2965, 3380), 0, 15, Action.EMOTE, tier = "max", budget = "high", formation = "wedge", emote = "CHEER"),
        PhotoScene("christmas", "Christmas party on the iceberg", around(2499, 3894), 0, 8, Action.EMOTE,
            outfit = intArrayOf(Items.SANTA_HAT), emote = "DANCE"),
        PhotoScene("boss", "Corporeal Beast fight", around(2978, 4383, 1), 2, 10, Action.BOSS, tier = "max", budget = "high"),
    )

    fun scene(key: String?): PhotoScene? = ALL.firstOrNull { it.key.equals(key, ignoreCase = true) }
}
