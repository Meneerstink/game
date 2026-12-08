package gg.rsmod.plugins.content.inter.osrsui

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.areas.poh.PohMenagerie
import gg.rsmod.plugins.content.skills.farming.FarmingToolStore

/**
 * INTERFACES-OSRS-GROOTTE (08-12) test command for the testclient scenarios (scenarios/Interface/INTERFACES-OSRS-GROOTTE-*.txt):
 * `::osrsui toolstore` opens the Tool Leprechaun store as "Exchange" does; `::osrsui pethouse [n]` opens the pet house window
 * without standing in an own house (test only) after putting the first [n] pets of the pet list in it.
 */
on_command("osrsui", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    when (args.getOrNull(0)) {
        "toolstore" -> FarmingToolStore.open(player)
        "pethouse" -> {
            val fill = args.getOrNull(1)?.toIntOrNull() ?: 0
            PohMenagerie.openForTest(player, fill)
        }
        // ::osrsui report [name] = the OSRS Report window (page 2 when a name is given).
        "report" -> gg.rsmod.plugins.content.inter.report.ReportAbuseOsrs.open(player, args.getOrNull(1))
        else -> player.message("::osrsui toolstore | pethouse [n] | report [name]")
    }
}
