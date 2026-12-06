package gg.rsmod.plugins.content.mechanics.hud

/** RUNELITE-PLUGINS-12/54: RuneLite Slayer '!task' in public chat (SlayerHud.taskCommand). */
world.socialHooks.publicChatRewrite = { player, text -> SlayerHud.taskCommand(player, text) }
