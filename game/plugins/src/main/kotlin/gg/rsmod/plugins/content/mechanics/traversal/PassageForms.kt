package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus

/**
 * Passages that a player only sees once a quest has opened them (SNELPLAN-3112 R3): the loc on the map shows a form without an option,
 * or nothing at all, until its varbit has the value of the quest. The landings are in data/cfg/object-teleports/batch-31.json.
 *
 * The short quests of this game never dig, hang a rope or kick in a floor, so the forms follow the quest itself: open once it is
 * completed, or for Meiyerditch once it is started (OSRS Wiki "Meiyerditch": "The player must begin the Darkness of Hallowvale quest
 * before they may travel to Meiyerditch"; Darkan Meiyerditch.java sets the boat and the floor at login).
 */
object PassageForms {
    class Form(val varbit: Int, val value: Int, val quest: String, val whenStarted: Boolean = false)

    private const val HALLOWVALE = "Darkness of Hallowvale"

    val FORMS =
        listOf(
            Form(2587, 1, HALLOWVALE, whenStarted = true), // the boat south of Burgh de Rott
            Form(2589, 1, HALLOWVALE, whenStarted = true), // the floor under the rocks, kicked in
            Form(2594, 1, HALLOWVALE, whenStarted = true), // the slashed tapestry
            Form(2599, 2, HALLOWVALE, whenStarted = true), // three walls pushed over as a floor
            Form(2600, 2, HALLOWVALE, whenStarted = true),
            Form(2601, 2, HALLOWVALE, whenStarted = true),
            Form(1766, 1, "Ernest the Chicken"), // the rift to the Killerwatt plane (2009scape ErnestTheChicken KILLERWATT_VARBIT)
            Form(496, 1, "Zogre Flesh Eaters"), // the barricade of Jiggig, crushed by the guard (2009scape varbitGateBashed)
            Form(2141, 130, "Royal Trouble"), // the hole on Etceteria and the light under it (their forms stand at 120 and 130)
            Form(2147, 1, "Royal Trouble"), // the rope over the gap in the dungeon of Miscellania
            Form(395, 1, "Icthlarin's Little Helper"), // the rock over the tunnel to Sophanem
            Form(4231, 1, "Dealing with Scabaras"), // the rope on the rock west of the necropolis
        )

    /** Every loc whose option waits for one of [FORMS] or for [ENAKHRA], for the tests: loc on the map to its varbit. */
    val LOCS =
        mapOf(
            12945 to 2587, 18122 to 2589, 18124 to 2589, 18125 to 2594, 18129 to 2599, 18130 to 2599, 18132 to 2600, 18133 to 2600, 18135 to 2601,
            18136 to 2601, 11355 to 1766, 6878 to 496, 6879 to 496, 15203 to 2141, 15193 to 2141, 15252 to 2147, 28494 to 4231, 28495 to 4231, 6621 to 395,
            11045 to 1598, 11046 to 1599, 11047 to 1600, 11048 to 1601,
        )

    /**
     * The four secret entrances of Enakhra's Temple (OSRS Wiki "Enakhra's Temple"): "The north-east entrance is opened as part of the
     * quest. Each of the other three entrances cannot be used to enter the temple from the surface world until the player has first used
     * it to leave the temple." Sand pile (10950) to the varbit of the boulder above it.
     */
    val ENAKHRA =
        mapOf(
            Tile(3087, 9333, 1) to 1598,
            Tile(3124, 9329, 1) to 1599,
            Tile(3120, 9289, 1) to 1600,
            Tile(3081, 9306, 1) to 1601,
        )
    const val ENAKHRA_QUEST_ENTRANCE = 1599
    private const val ENAKHRAS_LAMENT = "Enakhra's Lament"

    private fun state(player: Player, quest: String) = QuestStatus.state(player, QuestList.ENTRIES.first { it.name == quest }.slot)

    fun isOpen(form: Form, state: QuestStatus.State): Boolean =
        state == QuestStatus.State.COMPLETED || form.whenStarted && state == QuestStatus.State.IN_PROGRESS

    fun open(player: Player, varbit: Int, value: Int = 1) {
        if (player.getVarbit(varbit) < value) player.setVarbit(varbit, value)
    }

    /** At login and whenever a quest changes ([QuestStatus.sync]). A form that is open stays open. */
    fun refresh(player: Player) {
        FORMS.forEach { if (isOpen(it, state(player, it.quest))) open(player, it.varbit, it.value) }
        if (state(player, ENAKHRAS_LAMENT) != QuestStatus.State.NOT_STARTED) open(player, ENAKHRA_QUEST_ENTRANCE)
    }

    /**
     * The boat to Meiyerditch lands on a rock in the water, a tile no step leads to or from (Darkan Meiyerditch.java sets the player on the
     * same tile): the route to the rock and the boat beside it always failed there, so both act from this many tiles away.
     */
    val FROM_THE_ROCK = mapOf(17679 to 1, 17955 to 4)

    /** The pits under Sophanem are three tiles wide with a wall of their own on both edges: from the south bank to the north bank and back. */
    fun pitLanding(from: Tile, pit: Tile): Tile = Tile(pit.x, if (from.z <= 9193) 9197 else 9193, pit.height)

    /** Inside the sewer gate of East Ardougne (loc 2552 / 2553 on the east edge of x 2655) it just opens; from the west it is locked. */
    fun insideSewerGate(from: Tile, gate: Tile): Boolean = from.x > gate.x
}
