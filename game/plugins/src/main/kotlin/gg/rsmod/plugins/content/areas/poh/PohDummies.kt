package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.player

/**
 * SPELER-20261229-21 (owner 29-12: 'je kunt geen combat dummy aanmaken in de combat dummy space'): the dummies a player builds in the
 * combat room's dummy space, OSRS Wiki "Combat dummy" (48), "Undead combat dummy" (53) and "Ornate undead combat dummy" (58). They
 * are npcs, as in OSRS; the saved piece places no loc. They work like the dummy of the PvP/PvM room ([PlayerHouse.spawnDummy]): every
 * attack hits its maximum, no experience, fired ammunition is lost. The ornate one can be swapped to every variant.
 */
object PohDummies {
    /** OSRS 2668 "Combat dummy" and 7413 "Undead combat dummy" (OsrsNpcImportTool batch "poh-dummy-2"). */
    const val COMBAT_NPC = 16208
    const val UNDEAD_NPC = 16209

    const val COMBAT = "COMBAT_DUMMY"
    const val UNDEAD = "UNDEAD_DUMMY"
    const val ORNATE = "ORNATE_DUMMY"

    /** OSRS Wiki: what the next dummy costs when it is built on the one before it. */
    val UPGRADES: Map<String, PohBuild.Piece> =
        mapOf(
            UNDEAD to PohBuild.Piece(0, "Undead combat dummy", 53, 220.0, listOf(8921 to 1, 4286 to 4)),
            ORNATE to PohBuild.Piece(0, "Ornate undead combat dummy", 58, 300.0, listOf(8784 to 1)),
        )

    /** The dummies standing in the player's house now, each with the room and spot it was built on. */
    private class Placed(val npc: Npc, val room: PohRooms.Built, val spot: PohRooms.Spot)

    private val PLACED = AttributeKey<List<Placed>>()

    private fun npcOf(
        player: Player,
        key: String,
    ): Int? =
        when (key) {
            COMBAT -> COMBAT_NPC
            UNDEAD -> UNDEAD_NPC
            ORNATE -> PlayerHouse.dummyOf(player).npc
            else -> null
        }

    /** Puts every built dummy of the owner's house in place again: after entering, building, upgrading, swapping or removing one. */
    fun refresh(player: Player) {
        val world = player.world
        player.attr[PLACED]?.forEach { if (it.npc.isSpawned()) world.remove(it.npc) }
        player.attr.remove(PLACED)
        if (!PlayerHouse.ownsHouseAt(player)) return
        val built = PohRooms.furniture(player)
        if (built.values.none { npcOf(player, PohRooms.decoKey(it)) != null }) return
        val area = PlayerHouse.houseAreaOf(player) ?: return
        val style = PlayerHouse.styleOf(player)
        player.attr[PLACED] =
            PohRooms.rooms(player).filter { it.type == PohRooms.RoomType.COMBAT_ROOM }.flatMap { room ->
                val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
                PohRooms.spots(world, style, room, corner).mapNotNull { spot ->
                    val npc = built[spot.key(room)]?.let { npcOf(player, PohRooms.decoKey(it)) } ?: return@mapNotNull null
                    Placed(PlayerHouse.spawnDummy(world, npc, spot.tile, facing(spot.houseRot)), room, spot)
                }
            }
    }

    /**
     * SPELER-20261231-24 (owner 'combat dummy poh wrdt verkeerd geplaatst als je em bouwd'): the space is a loc with a rotation, turned with
     * the room, but the dummy npc always looked south, its post through the wall. A loc's rotation 0 looks south, 1 west, 2 north, 3 east.
     */
    internal fun facing(rot: Int): gg.rsmod.game.model.Direction =
        when (rot and 3) {
            0 -> gg.rsmod.game.model.Direction.SOUTH
            1 -> gg.rsmod.game.model.Direction.WEST
            2 -> gg.rsmod.game.model.Direction.NORTH
            else -> gg.rsmod.game.model.Direction.EAST
        }

    /** The room and spot of [npc] when it is a dummy the player built. */
    fun spotOf(
        player: Player,
        npc: Npc,
    ): Pair<PohRooms.Built, PohRooms.Spot>? = player.attr[PLACED]?.firstOrNull { it.npc === npc }?.let { it.room to it.spot }

    suspend fun upgrade(
        task: QueueTask,
        npc: Npc,
    ) {
        val (room, spot) = spotOf(task.player, npc) ?: return
        PohConstruct.upgradeAt(task, room, spot)
    }

    suspend fun remove(
        task: QueueTask,
        npc: Npc,
    ) {
        val (room, spot) = spotOf(task.player, npc) ?: return
        PohConstruct.removeFurniture(task, room, spot)
    }
}
