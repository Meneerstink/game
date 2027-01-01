package gg.rsmod.plugins.content.mechanics.objteleports

/*
 * Npc options of content we do not have (owner 31-12-2026, minigames he did not choose: 'Nette melding' - the option stays and says so).
 */
UnavailableNpcs.OPTIONS.forEach { (npc, options) ->
    options.filter { if_npc_has_option(npc, it) }.forEach { option ->
        on_npc_option(npc = npc, option = option) {
            player.message(UnavailableNpcs.messageFor(npc))
        }
    }
}
