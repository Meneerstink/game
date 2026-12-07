package gg.rsmod.game.sync.block

import gg.rsmod.net.packet.GamePacketBuilder

/**
 * The colour-tint update block ([UpdateBlockType.RECOL], DONATOR-WAPENS-CHECK/13), shared by the player and npc encoders.
 *
 * 667 `PlayerList` (0x20000) and `NPCList` (0x200) both read six values in this order - hue, saturation, lightness (signed
 * bytes), amount (unsigned byte), start and end (client-cycle offsets, unsigned shorts) - each with its own byte transform,
 * which `data/blocks.yml` describes per entity type.
 */
object RecolourBlock {
    fun write(
        buf: GamePacketBuilder,
        structure: UpdateBlockStructure,
        recolour: UpdateBlockBuffer.Recolour,
    ) {
        val v = structure.values
        check(v.size == 6) { "RECOL needs 6 fields in blocks.yml, found ${v.size}" }
        val values = listOf(recolour.hue, recolour.saturation, recolour.lightness, recolour.amount, recolour.startCycles, recolour.endCycles)
        values.forEachIndexed { i, value -> buf.put(v[i].type, v[i].order, v[i].transformation, value) }
    }
}
