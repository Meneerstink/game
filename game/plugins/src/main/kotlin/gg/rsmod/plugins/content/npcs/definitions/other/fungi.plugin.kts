package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.api.ext.getInteractingNpc

Fungi.forms.keys.forEach { fungus ->
    on_npc_option(npc = fungus, option = "Pick") {
        Fungi.pick(player, player.getInteractingNpc())
    }
}
