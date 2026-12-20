package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarpDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.PohTeleportInterfaceImportTool
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.setVarp

/** OSRS jewellery boxes repeat one previous destination. Store a stable name, never a UI row number. */
object JewelleryBoxRecent {
    val LAST = AttributeKey<String>(persistenceKey = "poh_jewellery_last_destination")
    const val OPTION = "Last-destination"

    fun destinations(): List<PohTeleports.Leaf> =
        PohTeleportInterfaceImportTool.BOXES.flatMapIndexed { i, box ->
            box.destinations.indices.mapNotNull { d -> PohTeleportUi.jewelleryLeaf(PohTeleportInterfaceImportTool.Box.button(i, d)) }
        }

    fun remember(player: Player, leaf: PohTeleports.Leaf) {
        if (leaf in destinations()) player.attr[LAST] = leaf.name
        sync(player)
    }

    /**
     * SPELER-20261220-6: the box's op3 shows the last destination by name, as OSRS (37540 'Grand Exchange'). The cache box is a
     * multiloc over a private varp (JewelleryBoxLastTool); the value is the child whose op3 is that name, 0 = none yet. Varp and
     * children come from the cache itself; before the tool has run the box is no multiloc and nothing is sent.
     */
    fun sync(player: Player) {
        val defs = player.world.definitions
        val box = defs.getNullable(ObjectDef::class.java, PlayerHouse.JEWELLERY_BOX) ?: return
        val varp = box.varp
        val children = box.transforms ?: return
        if (varp < 0 || varp !in defs.getAllKeys(VarpDef::class.java)) return
        val value = valueFor(player.attr[LAST], children.toList()) { id -> defs.getNullable(ObjectDef::class.java, id)?.options?.getOrNull(2) }
        if (player.getVarp(varp) != value) player.setVarp(varp, value)
    }

    /** The index of the child whose op3 is [last] (the transforms' trailing fallback never counts), else 0. */
    fun valueFor(last: String?, children: List<Int>, op3: (Int) -> String?): Int {
        if (last == null) return 0
        return children.dropLast(1).indexOfFirst { it >= 0 && op3(it) == last }.coerceAtLeast(0)
    }

    /** A missing/removed destination must never become an arbitrary teleport. */
    fun last(player: Player, available: List<PohTeleports.Leaf> = destinations()): PohTeleports.Leaf? =
        player.attr[LAST]?.let { name -> available.firstOrNull { it.name == name } }

    fun repeat(player: Player) {
        val leaf = last(player)
        if (leaf == null) PohTeleportUi.openJewelleryBox(player)
        else PohTeleportUi.go(player, PohTeleportUi.JEWELLERY_BOX, leaf)
    }
}
