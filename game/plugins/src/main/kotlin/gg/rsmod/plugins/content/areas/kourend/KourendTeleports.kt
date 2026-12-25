package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.Tile

/** Local ids of npc batch 'kourend-veos'. */
object KourendNpcs {
    const val VEOS_PORT_SARIM = 16066 // OSRS 8630
    const val VEOS_PISCARILIUS = 16067 // OSRS 10727
    const val GAS_CLOUD = 16068 // OSRS 7070
}

/** Every teleport into Great Kourend and the Kebos Lowlands; used by the items, the portal nexus and the world map. */
object KourendTeleports {
    class Place(val name: String, val tile: Tile)

    val HONOUR = Place("Xeric's Honour", Tile(1254, 3563, 0))

    /** Xeric's talisman. */
    val XERIC =
        listOf(
            Place("Xeric's Lookout", Tile(1576, 3528, 0)),
            Place("Xeric's Glade", Tile(1754, 3564, 0)),
            Place("Xeric's Inferno", Tile(1504, 3819, 0)),
            Place("Xeric's Heart", Tile(1641, 3670, 0)),
            HONOUR,
        )

    /** Kharedst's memoirs / the Book of the Dead: one memory per city. */
    val MEMORIES =
        listOf(
            Place("Lunch by the Lancalliums", Tile(1713, 3612, 0)), // Hosidius
            Place("The Fisher's Flute", Tile(1802, 3748, 0)), // Port Piscarilius
            Place("History and Hearsay", Tile(1478, 3576, 0)), // Shayzien
            Place("Jewellery of Jubilation", Tile(1544, 3762, 0)), // Lovakengj
            Place("A Dark Disposition", Tile(1680, 3746, 0)), // Arceuus
        )

    val WOODCUTTING_GUILD = Tile(1662, 3505, 0)
    val FARMING_GUILD = Tile(1248, 3719, 0)

    /** The rows of the portal nexus: the towns by their own name. */
    val NEXUS =
        listOf(
            Place("Kourend Castle", Tile(1641, 3670, 0)),
            Place("Hosidius", Tile(1713, 3612, 0)),
            Place("Port Piscarilius", Tile(1802, 3748, 0)),
            Place("Shayzien", Tile(1478, 3576, 0)),
            Place("Lovakengj", Tile(1504, 3819, 0)),
            Place("Arceuus", Tile(1680, 3746, 0)),
            Place("Xeric's Lookout", Tile(1576, 3528, 0)),
            Place("Mount Quidamortem", Tile(1254, 3563, 0)),
            Place("Mount Karuulm", Tile(1311, 3805, 0)),
        )
}
