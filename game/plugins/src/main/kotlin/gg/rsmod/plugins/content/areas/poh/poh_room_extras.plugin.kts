package gg.rsmod.plugins.content.areas.poh

/** The study's crystal balls change elemental staffs - see [PohRoomExtras]. */

PohRoomExtras.BALLS.keys.forEach { ball ->
    PohRoomExtras.STAFF_IDS.forEach { staff ->
        on_item_on_obj(obj = ball, item = staff) {
            player.queue { PohRoomExtras.changeStaff(this, ball, staff) }
        }
    }
}

// The achievement gallery's cape hanger: a cape or its hood used on it.
PohCapeHanger.MOUNTED.flatMap { listOfNotNull(it.cape, it.hood) }.distinct().forEach { cape ->
    on_item_on_obj(obj = PohCapeHanger.HANGER, item = cape) {
        PohCapeHanger.mount(player, player.getInteractingGameObj(), cape)
    }
}
