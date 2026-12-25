package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject

/*
 * DONOR-2312-KOUREND-MONSTERS (owner 23-12: "Kourend open voor monsters"): Great Kourend + Kebos Lowlands are open. Until 24-12 the
 * edges of the CoX island and Watson's island were blocked here (kourend_closed, owner answer 5A of 22-11); that block is gone, so
 * the land is walkable from fairy ring BLS, and the three OSRS fairy rings of the area work (FairyRings.kt: CIR, CIS, AKR).
 * The imported OSRS ring (loc 29495 and friends) has no model, name or options in this cache, so - exactly like BLS in
 * cox_entrance.plugin.kts - whatever stands on the ring tile is replaced by the rev-667 'Fairy ring' 14142.
 */
val RINGS =
    mapOf(
        "cir" to Tile(1302, 3762, 0), // Kebos Lowlands: south of Mount Karuulm
        "cis" to Tile(1639, 3868, 0), // Great Kourend: north of the Arceuus Library
        "akr" to Tile(1826, 3540, 0), // Great Kourend: Hosidius Vinery
        "djr" to Tile(1455, 3658, 0), // Great Kourend: Chasm of Fire
    )

/**
 * The flour bin of the Hosidius windmill came in without its shapes; the rev-667 one of the mill of Lumbridge has the same size and
 * fills with the same hopper (objs/mill).
 */
val FLOUR_BIN = 36880
val HOSIDIUS_BIN = Tile(1732, 3541, 0)

on_world_init {
    world.getObject(HOSIDIUS_BIN, ObjectType.INTERACTABLE)?.let { world.remove(it) }
    world.spawn(DynamicObject(FLOUR_BIN, 10, 0, HOSIDIUS_BIN))
    RINGS.forEach { (code, tile) ->
        val old = listOf(ObjectType.INTERACTABLE, ObjectType.FLOOR_DECORATION).mapNotNull { world.getObject(tile, it) }
        old.forEach { world.remove(it) }
        world.spawn(DynamicObject(14142, 22, 0, tile))
        logger.info("kourend_open: fairy ring {} at {},{} (replaced {})", code, tile.x, tile.z, old.map { it.id })
    }
}
