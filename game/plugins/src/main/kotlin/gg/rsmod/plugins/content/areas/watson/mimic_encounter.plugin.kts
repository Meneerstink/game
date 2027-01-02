package gg.rsmod.plugins.content.areas.watson

import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.scrolls.ClueCasketRewards
import gg.rsmod.plugins.content.scrolls.ClueInterfaces

val mimicTimer = TimerKey()
on_world_init {
    world.timers[mimicTimer] = 1
    world.plugins.bindCanAttack { attacker,target -> MimicMinions.canAttack(attacker,target) }
}
// SPELER-20261205-8/-9 (owner 06-12: 667 sounds may stand in, 'zeker voor de minions'; keuze agent, eigenaar nakijken): the Mimic
// bites like a giant and thuds/creaks like a chest; its three minions (also the Third-age clue guardians) use 667 humans of their
// style - warrior = Black Knight (178), mage = Infernal Mage (1643), ranger = the city guards' ranged row (2700 / hit / death).
listOf(Npcs.THE_MIMIC, Npcs.THE_MIMIC_14402).forEach {
    gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.register(gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.Row(
        id = it, name = "The Mimic", attack = listOf(gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.Sound(id = Sfx.GIANT_ATTACK)),
        defend = Sfx.CHEST_CLOSE, death = Sfx.CHEST_OPEN))
}
gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.alias(Npcs.THIRD_AGE_WARRIOR, 178)
gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.alias(Npcs.THIRD_AGE_MAGE, 1643)
gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.register(gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.Row(
    id = Npcs.THIRD_AGE_RANGER, name = "Third-age ranger", attack = listOf(gg.rsmod.plugins.content.combat.audio.NpcCombatAudio.Sound(id = 2700)),
    defend = 513, death = 512))
on_timer(mimicTimer) { MimicEncounter.cycle(world); world.timers[mimicTimer] = 1 }
on_npc_option(Npcs.THE_MIMIC, "challenge") { MimicEncounter.challenge(player, player.getInteractingNpc()) }
on_npc_pre_death(Npcs.THE_MIMIC_14402) { MimicEncounter.victory(npc) }
MimicEncounter.assets.keyhole?.let { keyhole ->
    on_obj_option(keyhole, "use") { MimicEncounter.leave(player) }
    on_obj_option(keyhole, "exit") { MimicEncounter.leave(player) }
}
on_logout { MimicEncounter.leave(player, moveOutside = false) }
on_player_death { MimicEncounter.leave(player, moveOutside = false) }
on_login {
    MimicEncounter.recover(player)
    // SPELER-20261205-5: OSRS tells a player with items in a retrieval service at login.
    if (MimicRecovery.items(player).isNotEmpty()) player.message(MimicRecovery.WHERE_MESSAGE)
}

// One opening route for the casket, before/inside/after the encounter.
on_item_option(Items.MIMIC, "open") {
    val source = player.getInteractingItem()
    val slot = player.getInteractingItemSlot()
    when {
        MimicEncounter.inArena(player) -> player.message("It'd be bad taste to try opening that in here.")
        !MimicChallenge.defeated(source) -> {
            player.message(StrangeCasket.OPEN_BEFORE_FIGHT)
            // Owner 2027-01-02 (SPELER-20270102-17): the Mimic asks whether you want to teleport there; the normal teleport rules count.
            player.queue {
                if (options("Yes", "No", title = "Teleport to the Strange Casket?") == 1) {
                    player.canTeleport(TeleportType.MODERN) {
                        player.queue(TaskPriority.STRONG) { player.teleport(MimicEncounter.OUTSIDE, TeleportType.MODERN) }
                    }
                }
            }
        }
        else -> {
            if (!ClueInterfaces.requireRewardScreen(player)) return@on_item_option
            val plan = MimicCaskets.rewards(player, source) ?: return@on_item_option
            val award = ClueCasketRewards.award(player, slot, source, plan) ?: return@on_item_option
            ClueInterfaces.rewards(player, award.rewards)
        }
    }
}

on_world_init { MimicArenaScenery.install(world) }
