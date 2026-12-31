package gg.rsmod.plugins.content.areas.poh

/** The house dungeon's guards, traps, locked doors and treasure - see [PohDungeon]. */

PohDungeon.ANIMS.forEach { (npc, anims) ->
    edit_combat_def(npc) { def ->
        def.copy(
            attackAnimation = anims.first,
            blockAnimation = if (anims.second >= 0) anims.second else def.blockAnimation,
            deathAnimation = if (anims.third >= 0) listOf(anims.third) else def.deathAnimation,
        )
    }
}

on_timer(PohDungeon.TICK) {
    PohDungeon.tick(player)
}

PohDungeon.CHESTS.keys.forEach { chest ->
    on_item_on_obj(obj = chest, item = Items.COINS_995) {
        PohDungeon.fillChest(player, chest)
    }
}
