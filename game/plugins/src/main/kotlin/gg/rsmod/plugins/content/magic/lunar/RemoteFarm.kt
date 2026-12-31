package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.skills.farming.data.CompostBin
import gg.rsmod.plugins.content.skills.farming.data.CompostBinState
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.farming.logic.PatchState

/**
 * Remote Farm (Lunar, 78 Magic, 667): the native window 1082 "Farming Patch Status" with every patch, its status and "Cure patch"
 * (night run 26-12; the button answered "This spell is not available yet."). Donor: Darkan world-server RemoteFarm.kt (window, cast
 * animation 529 / spotanim 748, 79 XP, status texts, curing costs nothing extra). The rows are filled with the patches that exist here:
 * the Herblore Habitat and evil turnip patches of the donor do not, the Hosidius patches do. The three spirit tree patches have the
 * rows of the last block that no compost bin uses.
 */
object RemoteFarm {
    const val INTERFACE = 1082
    const val ANIMATION = 529
    const val GRAPHIC = 748
    const val XP = 79.0
    const val NOT_DISEASED = "This patch isn't diseased."
    private val CAST = TimerKey()

    private val HOSIDIUS = listOf(Patch.HosidiusHerb, Patch.HosidiusFlower, Patch.HosidiusAllotmentNorth, Patch.HosidiusAllotmentSouth)

    private fun of(type: SeedType) = Patch.values().filter { type in it.seedTypes && it !in HOSIDIUS }

    /** Name components per section of the window, top to bottom; the status text of a row is the next component. */
    private val SECTIONS: List<Pair<List<Int>, List<Patch>>> =
        listOf(
            listOf(30, 32, 34, 36, 38) to of(SeedType.Tree),
            listOf(49, 51, 53, 55, 57, 59) to of(SeedType.FruitTree) + of(SeedType.Calquat),
            listOf(62, 64, 66, 68, 70, 72, 74, 76) to of(SeedType.Allotment),
            listOf(79, 81, 83, 85) to of(SeedType.Hops),
            listOf(88, 90, 92, 94) to of(SeedType.Flower),
            listOf(97, 99, 101) to of(SeedType.Mushroom) + of(SeedType.Belladonna) + of(SeedType.Cactus),
            listOf(104, 106, 108, 110) to of(SeedType.Bush),
            listOf(115, 117, 119, 121) to HOSIDIUS,
            listOf(123, 125, 131, 127, 129) to of(SeedType.Herb),
            listOf(184, 186, 188) to of(SeedType.SpiritTree),
        )

    /** Status component -> patch. */
    val ROWS: Map<Int, Patch> = SECTIONS.flatMap { (components, patches) -> components.zip(patches).map { (c, p) -> c + 1 to p } }.toMap()

    private val BIN_COMPONENTS = listOf(2, 173, 175, 177, 182)

    /** Status component -> compost bin. */
    val BINS: Map<Int, CompostBin> get() = BIN_COMPONENTS.zip(CompostBin.values().filter { it.usable }).associate { (c, b) -> c + 1 to b }

    /** Every status component of the window. */
    val STATUS_COMPONENTS: List<Int> = (SECTIONS.flatMap { it.first } + BIN_COMPONENTS).map { it + 1 }

    private fun words(name: String) = name.replace(Regex("([a-z])([A-Z])"), "$1 $2").lowercase().replaceFirstChar { it.uppercase() }

    fun name(patch: Patch) = words(if (patch == Patch.Calquat) "KaramjaCalquat" else patch.name)

    fun status(state: PatchState): String =
        when {
            state.isDead -> "<col=8f13b5>Is dead!"
            state.isDiseased -> "<col=ff0000>Is diseased!"
            state.seed != null && state.isPlantFullyGrown -> "<col=00ff00>Is fully grown"
            state.seed != null -> "Is growing healthy."
            state.isWeedy -> "Full of weeds"
            else -> "Is empty"
        }

    fun cast(player: Player): Boolean {
        if (player.isInterfaceVisible(INTERFACE)) return false
        if (player.timers.has(CAST) || player.isDead() || !player.lock.canItemInteract()) return false
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(player,
                gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL)) return false
        if (!MagicSpells.isLoaded()) MagicSpells.loadSpellRequirements()
        val data = MagicSpells.getMetadata(SpellbookData.REMOTE_FARM.uniqueId) ?: return false
        if (!MagicSpells.canCast(player, data.lvl, data.runes, data.sprite)) return false
        player.timers[CAST] = 1
        MagicSpells.removeRunes(player, data.runes, data.sprite)
        player.addXp(Skills.MAGIC, XP, checkBrawlingGloves = true)
        player.animate(ANIMATION)
        player.graphic(GRAPHIC, 100)
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        refresh(player)
        return true
    }

    fun refresh(player: Player) {
        if (!player.isInterfaceVisible(INTERFACE)) return
        val bins = BINS
        for (component in STATUS_COMPONENTS) {
            val patch = ROWS[component]
            val bin = bins[component]
            val (label, status) =
                when {
                    patch != null -> name(patch) to status(player.farmingManager().getPatchManager(patch).state)
                    bin != null -> "${words(bin.name)} compost bin" to binStatus(player, bin)
                    else -> "" to ""
                }
            player.setComponentText(INTERFACE, component - 1, label)
            player.setComponentText(INTERFACE, component, status)
            if (patch != null) player.setInterfaceEvents(INTERFACE, component, -1..-1, 2) else player.setComponentHidden(INTERFACE, component, label.isEmpty())
        }
    }

    private fun binStatus(player: Player, bin: CompostBin): String {
        val raw = player.getVarbit(bin.varbit)
        return when (CompostBinState.values().firstOrNull { raw in it.varbits }) {
            CompostBinState.Empty -> "Is empty"
            CompostBinState.FillingCompost, CompostBinState.FillingSuperCompost, CompostBinState.FillingTomatoes -> "Is being filled"
            CompostBinState.ClosedFermentingCompost, CompostBinState.ClosedFermentingSupercompost, CompostBinState.ClosedFermentingTomatoes -> "Is rotting"
            null -> ""
            else -> "<col=00ff00>Is ready"
        }
    }

    /** "Cure patch" on the row with status [component]. */
    fun cure(player: Player, component: Int) {
        if (!player.isInterfaceVisible(INTERFACE)) return
        val state = ROWS[component]?.let { player.farmingManager().getPatchManager(it).state }
        if (state == null || !state.isDiseased) {
            player.message(NOT_DISEASED)
            return
        }
        state.cure()
        refresh(player)
    }
}
