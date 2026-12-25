package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.KILLER_ATTR

/**
 * @author Alycia <https://github.com/alycii>
 */

set_slayer_logic {
    // Cast the pawn to an Npc and check if it has the KILLER_ATTR attribute
    val npc = pawn as Npc
    if (pawn.attr.has(KILLER_ATTR)) {
        // Get the most damaging entity from the npc's damageMap and cast it to a Player
        val player = npc.damageMap.getMostDamage() as? Player
        // If the entity is a Player and has the same slayer assignment as the NPC, decrese the amount
        if (player != null && player.getSlayerAssignment() != null) {
            if (player.attr[Krystilia.TASK] == true) {
                if (Krystilia.matches(player, npc)) player.handleDecrease(npc)
                else if (Krystilia.current(player)?.names?.contains(npc.def.name.lowercase()) == true && !Krystilia.wilderness(player, player.tile)) {
                    player.message("As your slayer task is from Krystilia, you can only perform it inside the Wilderness")
                }
            } else if (gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.matches(player, npc)) {
                player.handleDecrease(npc)
            } else if (!Konar.counts(player, npc) && gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.matches(player.getSlayerAssignment()!!, npc)) {
                player.message("You need to fight in ${Konar.area(player)!!.place} for this to count towards your Slayer task.") // CUSTOM wording
            }
        }
    }
}

// RUNELITE-PLUGINS-12/30 testtooling (nachtrun 06-12): '::slayertask <amount> <task name>' sets a plain task (admin only), e.g.
// '::slayertask 20 Cows' - for the Slayer plugin's infobox, Count on items and target highlights in a test client.
on_command("slayertask", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val amount = args.getOrNull(0)?.toIntOrNull()
    val name = args.drop(1).joinToString(" ")
    val assignment = gg.rsmod.game.model.combat.SlayerAssignment.values().firstOrNull { it.identifier.equals(name, ignoreCase = true) }
    if (amount == null || assignment == null) {
        player.message("Usage: ::slayertask <amount> <task name>, e.g. ::slayertask 20 Cows")
        return@on_command
    }
    player.removeSlayerAssignment()
    player.attr[gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT] = assignment.identifier
    player.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] = amount
    // A task always has a master (Block/Cancel in the Rewards window need one); Turael when none is known.
    if (!player.attr.has(gg.rsmod.game.model.attr.SLAYER_MASTER)) {
        player.attr[gg.rsmod.game.model.attr.SLAYER_MASTER] = gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.TURAEL.id
    }
    player.message("Slayer task set: $amount x ${assignment.identifier}.")
}
