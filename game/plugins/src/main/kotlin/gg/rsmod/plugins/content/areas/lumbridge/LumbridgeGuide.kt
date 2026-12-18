package gg.rsmod.plugins.content.areas.lumbridge

/**
 * NPC-OPTIES-TELLING/17: data of Phileas, the Lumbridge Guide (lumbridge_guide.plugin.kts), from the donor OpenRune-Server
 * content/areas/city/lumbridge/.../npcs/LumbridgeGuide.kt (companion object). The quest line keeps the donor order but only
 * the quests this server has (X Marks the Spot, Sheep Shearer and Misthalin Mystery do not exist here).
 */
object LumbridgeGuide {
    /** OSRS npc 306 Lumbridge Guide, imported as 15321 (data/cfg/clue/npcs.tsv). */
    const val NPC = 15321

    const val SELF_SUFFICIENT_COMBAT = 30
    const val EXPERIENCED_LEVEL = 20

    // OSRS dummy items holding the minimap icon models (same ids; the models are in our cache).
    const val BANK_ICON = 5080
    const val MINING_ICON = 5082
    const val FISHING_ICON = 5088
    const val RANGE_ICON = 5090
    const val QUEST_ICON = 5092
    const val SECURITY_BOOK = 9003
    const val SMALL_NET = 303

    val QUEST_LINE: List<Pair<String, String>> =
        listOf(
            "Cook's Assistant" to
                "Well, I've heard my friend the cook is in need of a spot of help. He'll be in the " +
                "kitchen of this here castle. Just talk to him and he'll set you off.",
            "The Restless Ghost" to
                "Well, I heard that Father Aereck could use a hand. You'll find him in the church " +
                "just here. Talk to him and he'll give you the details.",
            "Rune Mysteries" to
                "Well, I believe the Duke of Lumbridge requires an errand running for him. You can " +
                "find him upstairs in the castle. Just talk to him to get the details.",
        )

    /** The donor's pick: the advice for the first quest of the line not completed, or null when all are done. */
    fun suggestion(completed: (String) -> Boolean): String? = QUEST_LINE.firstOrNull { !completed(it.first) }?.second
}
