package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.KourendTeleports
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * 30-12 (owner 'spelers moeten alles kunnen bouwen'): the OSRS Portal Nexus room ([PohRooms.RoomType.PORTAL_NEXUS]) and the menagerie's
 * pet list. A built nexus of any tier is the nexus of the portal chamber: it holds every teleport ([PohTeleportUi]), so the tiers differ
 * in looks only. The mounted Xeric's talisman never runs out (OSRS Wiki "Mounted Xeric's talisman"); Xeric's Honour needs the ancient
 * tablet, as on the talisman itself.
 */
object PohNexusRoom {
    /** OSRS 33408 / 33409 / 33419 / 26868 (OsrsLocImportTool batches "poh-build-3012" and "poh-build-3012-mounted"); 62925 is the portal chamber's. */
    val NEXUSES = setOf(74307, 74308, PlayerHouse.NEXUS)
    const val TALISMAN = 74314
    const val PET_LIST = 74313

    /** Used an ancient tablet on the talisman: it knows Xeric's Honour. */
    val HONOUR = AttributeKey<Boolean>(persistenceKey = "xerics_talisman_honour")

    /** OSRS Wiki: what the next nexus costs when it is built on the one before it. */
    val UPGRADES: Map<String, PohBuild.Piece> =
        mapOf(
            "GILDED_NEXUS" to PohBuild.Piece(74308, "Gilded portal nexus", 82, 2600.0, listOf(8786 to 4, 8784 to 2)),
            "CRYSTALLINE_NEXUS" to PohBuild.Piece(PlayerHouse.NEXUS, "Crystalline portal nexus", 92, 2600.0, listOf(8788 to 2, 8784 to 2)),
        )

    fun handles(id: Int): Boolean = id in NEXUSES || id == TALISMAN || id == PET_LIST

    fun handle(
        player: Player,
        obj: GameObject,
        option: String,
    ): Boolean {
        when {
            obj.id == TALISMAN && option == "teleport menu" -> talisman(player)
            obj.id == PET_LIST && option == "read" -> petList(player)
            obj.id !in NEXUSES -> return false
            option == "teleport" -> PohNexusLeftClick.teleport(player)
            option == "teleport menu" -> PohTeleportUi.openNexus(player)
            option == "configuration" -> PohNexusLeftClick.configure(player)
            option == "upgrade" -> player.queue { PohConstruct.upgradePiece(this, obj) }
            else -> return false
        }
        return true
    }

    private fun talisman(player: Player) {
        player.queue {
            val places = KourendTeleports.XERIC
            val place = places.getOrNull(options(*places.map { it.name }.toTypedArray(), title = "Where would you like to teleport to?") - 1) ?: return@queue
            if (place === KourendTeleports.HONOUR && player.attr[HONOUR] != true) {
                player.message("You need to use an ancient tablet on a talisman before it can take you there.")
                return@queue
            }
            player.canTeleport(TeleportType.JEWELRY) { player.teleport(place.tile, TeleportType.JEWELRY) }
        }
    }

    private fun petList(player: Player) {
        val stored = PohMenagerie.stored(player)
        player.message(if (stored == 0) "There are no pets in your menagerie." else "There ${if (stored == 1) "is 1 pet" else "are $stored pets"} in your menagerie. The pet house holds them.")
    }
}
