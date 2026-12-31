package gg.rsmod.plugins.content.areas.poh

/** The study's crystal balls change elemental staffs - see [PohRoomExtras]. */

PohRoomExtras.BALLS.keys.forEach { ball ->
    PohRoomExtras.STAFF_IDS.forEach { staff ->
        on_item_on_obj(obj = ball, item = staff) {
            player.queue { PohRoomExtras.changeStaff(this, ball, staff) }
        }
    }
}
