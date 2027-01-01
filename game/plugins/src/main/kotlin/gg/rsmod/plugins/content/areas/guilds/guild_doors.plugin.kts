package gg.rsmod.plugins.content.areas.guilds

import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

// Before the general door and gate scripts: the door opens for one crossing and shuts behind the player.
world.plugins.bindObjectOverride { player, obj, opt ->
    val guild = GuildDoors.IDS[obj.id]
    if (opt != 1 || guild == null) return@bindObjectOverride false
    // The leaf of somebody else's crossing: shut again within two seconds.
    if (guild.doors[obj.tile] != obj.id) return@bindObjectOverride true
    if (guild.refuses(player.tile, obj.tile, player.skills.getCurrentLevel(guild.skill))) {
        player.message(guild.refusal)
        return@bindObjectOverride true
    }
    player.lockingQueue(lockState = LockState.FULL) {
        DoorCrossing.enter(this, player, obj, open = { DoorCrossing.swingOpenFor(player, obj, guild.opened.getValue(obj.id), ticks = 2, otherLeaves = guild.opened) })
    }
    true
}
