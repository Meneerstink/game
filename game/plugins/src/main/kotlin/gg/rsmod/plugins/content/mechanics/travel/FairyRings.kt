package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * The fairy ring network (owner 2026-09-24: "Check alle donors Void en Novite voor dingen die onze rsps nog niet heeft ... port t
 * dan"). Only the Zanaris ring 12094 worked here (to the Lumbridge shed); the other 43 rings answered nothing.
 *
 * Sources: Void `fairy_ring_codes.toml` (codes, names, tiles - the same rev-634/667 map) and `fairy_ring.ifaces.toml` /
 * `fairy_ring.varbits.toml` (dial 734: Teleport 21, rotate clockwise/anticlockwise 23-28; the three dials are varbits 2341-2343 whose
 * values index the letters a d c b / i l k j / p s r q); OSRS Wiki "Fairy ring": every ring can dial every other ring, which needs a
 * dramen or lunar staff wielded.
 * ADAPTED: quests are not on this server, so the destinations Void gates behind a quest are open; an unknown or empty code lands in
 * Zanaris, as in Void.
 */
object FairyRings {
    const val DIAL_INTERFACE = 734
    const val TRAVEL_LOG_INTERFACE = 735
    const val TELEPORT_BUTTON = 21
    val DIAL_VARBITS = intArrayOf(2341, 2342, 2343)
    val DIAL_LETTERS = listOf(listOf('a', 'd', 'c', 'b'), listOf('i', 'l', 'k', 'j'), listOf('p', 's', 'r', 'q'))
    val ZANARIS: Tile = Tile(2412, 4434, 0)

    /**
     * [exact]: land on [tile] as given. TOA-1911 (eigenaar 19-11 'fairy ring akp eindig ik op water ... water is beloopbaar'): the rev-667
     * ring 14142 blocks its own tile, so Landing.resolve took the LARGEST pocket within 4 tiles - for AKP that is the open water around the
     * island (OSRS water interiors carry tile settings 0, only the shore ring is blocked: TileFloorProbeTool 13098), i.e. the player stood
     * in a sealed pond. OSRS arrives on the ring; the walkable island tile next to it is the closest match.
     */
    class Destination(val name: String, val tile: Tile, val exact: Boolean = false)

    val CODES: Map<String, Destination> =
        mapOf(
            "aiq" to Destination("Asgarnia: Mudskipper Point", Tile(2996, 3114, 0)),
            "air" to Destination("Islands: South of Witchaven", Tile(2700, 3247, 0)),
            "ajq" to Destination("Dungeons: Cave south of Dorgesh-Kaan", Tile(2735, 5221, 0)),
            "ajr" to Destination("Kandarin: Slayer cave south-east of Rellekka", Tile(2780, 3613, 0)),
            "ajs" to Destination("Islands: Penguins near Miscellania", Tile(2500, 3896, 0)),
            // N462: OSRS Wiki Fairy ring AKP "Kharidian Desert: Necropolis" - ring 29495 at 3284,2706 (cache 2686 square 13098,
            // imported by OsrsRegionImportTool 'necropolis-west'). OSRS unlocks it on entering the Necropolis early in Beneath Cursed
            // Sands; like every other code here it has no unlock check (ONZEKER, dossier N462).
            "akp" to Destination("Kharidian Desert: Necropolis", Tile(3284, 2705, 0), exact = true), // island tile S of the ring 3284,2706
            "akq" to Destination("Kandarin: Piscatoris Hunter area", Tile(2319, 3619, 0)),
            // DONOR-2312-KOUREND-MONSTERS: the OSRS rings of Great Kourend and the Kebos Lowlands (kourend_open.plugin.kts).
            "akr" to Destination("Great Kourend: Hosidius Vinery", Tile(1826, 3539, 0), exact = true),
            "aks" to Destination("Feldip Hills: Feldip Hunter area", Tile(2571, 2956, 0)),
            "alp" to Destination("Kandarin: Feldip Hills", Tile(2468, 4189, 0)),
            "alq" to Destination("Morytania: Haunted Woods east of Canifis", Tile(3597, 3495, 0)),
            "alr" to Destination("Other Realms: Abyssal Area", Tile(3059, 4875, 0)),
            "als" to Destination("Kandarin: McGrubor's Wood", Tile(2644, 3495, 0)),
            "bip" to Destination("Islands: South-west of Mort Myre", Tile(3410, 3324, 0)),
            "biq" to Destination("Kharidian Desert near Kalphite Hive", Tile(3251, 3095, 0)),
            "bir" to Destination("Other Realms: Sparse Plane", Tile(2455, 4396, 0)),
            "bis" to Destination("Kandarin: Ardougne Zoo - Unicorns", Tile(2635, 3266, 0)),
            "bjr" to Destination("Other Realms: Realm of the Fisher King", Tile(2650, 4730, 0)),
            "bkp" to Destination("Feldip Hills: South of Castle Wars", Tile(2385, 3035, 0)),
            "bkq" to Destination("Other Realms: Enchanted Valley", Tile(3041, 4532, 0)),
            "bkr" to Destination("Morytania: Mort Myre Swamp, south of Canifis", Tile(3469, 3431, 0)),
            "bks" to Destination("Other Realms: Zanaris", Tile(2412, 4434, 0)),
            "blp" to Destination("Dungeons: TzHaar area", Tile(2437, 5126, 0)),
            "blq" to Destination("Other Realms: Yu'biusk", Tile(2228, 4244, 1)),
            "blr" to Destination("Kandarin: Legends' Guild", Tile(2740, 3351, 0)),
            // CoX (dossier COX.txt TOEGANG): OSRS Wiki Fairy ring BLS "Kebos Lowlands: South of Mount Quidamortem" - ring at 1295,3493
            // (square 5174, imported in place by OsrsRegionImportTool 'cox-entrance'); the Wiki route to the Chambers of Xeric entrance
            // 1245,3557 is 'Run west, then take the path leading up the mountain in the north-west'. Landing = ring tile like 'akp'.
            "bls" to Destination("Kebos Lowlands: South of Mount Quidamortem", Tile(1295, 3492, 0), exact = true), // S of the ring 1295,3493
            "cip" to Destination("Islands: Miscellania", Tile(2513, 3884, 0)),
            "ciq" to Destination("Kandarin: North-west of Yanille", Tile(2528, 3127, 0)),
            "cir" to Destination("Kebos Lowlands: South of Mount Karuulm", Tile(1302, 3761, 0), exact = true),
            "cis" to Destination("Great Kourend: North of the Arceuus Library", Tile(1639, 3867, 0), exact = true),
            "cjr" to Destination("Kandarin: Sinclair Mansion (east)", Tile(2705, 3576, 0)),
            "ckp" to Destination("Other Realms: Cosmic entity's plane", Tile(2075, 4848, 0)),
            "ckr" to Destination("Karamja: South of Tai Bwo Wannai Village", Tile(2801, 3003, 0)),
            "cks" to Destination("Morytania: Canifis", Tile(3447, 3470, 0)),
            "clp" to Destination("Islands: South of Draynor Village", Tile(3082, 3206, 0)),
            "clr" to Destination("Islands: Ape Atoll", Tile(2735, 2742, 0)),
            "cls" to Destination("Islands: Hazelmere's home", Tile(2682, 3081, 0)),
            "dip" to Destination("Mos Le'Harmless: Isle on the coast of Mos Le'Harmless", Tile(3763, 2930, 0)),
            "dir" to Destination("Other Realms: Gorak's Plane", Tile(3038, 5348, 0)),
            "dis" to Destination("Misthalin: Wizards' Tower", Tile(3108, 3149, 0)),
            "djp" to Destination("Kandarin: Tower of Life", Tile(2658, 3230, 0)),
            // OSRS Wiki "Great Kourend": "The fairy ring DJR teleports players near the Chasm of Fire" (rev 667: Sinclair Mansion west; CJR
            // still goes to the mansion's east side).
            "djr" to Destination("Great Kourend: Chasm of Fire", Tile(1455, 3657, 0), exact = true),
            "dkp" to Destination("Karamja: South of Musa Point", Tile(2900, 3111, 0)),
            "dkr" to Destination("Misthalin: Edgeville", Tile(3129, 3496, 0)),
            "dks" to Destination("Kandarin: Polar Hunter area", Tile(2744, 3719, 0)),
            "dlq" to Destination("Kharidian Desert: North of Nardah", Tile(3423, 3016, 0)),
            "dlr" to Destination("Islands: Poison Waste south of Isafdar", Tile(2213, 3099, 0)),
            "dls" to Destination("Dungeons: Myreque hideout under The Hollows", Tile(3501, 9821, 3)),
        )

    /** Travel log "Re-sort list" (735:12) and its persisted varbit (Void fairy_ring.ifaces / travel_log_re_sort 4618). */
    const val RESORT_BUTTON = 12
    const val RESORT_VARBIT = 4618

    /** The code last travelled to (rings and the Trinket of fairies share it, as OSRS "Last-destination"). */
    val LAST_CODE = AttributeKey<String>(persistenceKey = "fairy_ring_last_code")

    /** Every code this player has travelled to, comma separated. */
    val TRAVEL_LOG = AttributeKey<String>(persistenceKey = "fairy_ring_travel_log")

    /** How the open dial was reached: at a ring, or through the Trinket of fairies (its own Wilderness limit). */
    enum class Source(val teleport: TeleportType) {
        RING(TeleportType.FAIRY),
        TRINKET(TeleportType.TRINKET_FAIRY),

        /**
         * The ring in a player-owned house's garden (owner 2026-10-02: house options are interfaces, not chat menus). Same dial and
         * travel log; no staff check - the house offers every teleport to every player (owner 2026-09-21), which is what its
         * former chat list did.
         */
        HOUSE(TeleportType.FAIRY),
    }

    val SOURCE = AttributeKey<Source>()

    /**
     * PROJECT48 ONTGR (Fairy Tale II - Cure a Queen): the ring network opens from step 2 of the quest (the Fairy Godfather's permission),
     * or once the quest is complete (played, given by the bracket, or a legacy account). The Trinket of fairies uses the same gate
 * (owner 21-11: it uses the same fairy-ring network); the house ring is exempt (the house offers every teleport).
     */
    fun ringsUnlocked(player: Player): Boolean =
        gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Fairy Tale II - Cure a Queen") ||
            gg.rsmod.plugins.content.quests.foundation.bracket.FairyTaleII.stage(player) >= 2

    fun wieldsFairyMagic(player: Player): Boolean =
        player.getEquipment(EquipmentType.WEAPON)?.id in setOf(Items.DRAMEN_STAFF, Items.LUNAR_STAFF) ||
            gg.rsmod.plugins.content.diaries.DiaryItems.fairyRingsWithoutStaff(player) // DIARIES-OSRS Lumbridge & Draynor elite

    fun travelLog(player: Player): List<String> = player.attr[TRAVEL_LOG]?.split(',')?.filter { it.length == 3 } ?: emptyList()

    /**
     * Travel log 735 entries (667 cache): components 14..77 are the 64 codes in alphabetical order (a-d, i-l, p-s; op names "A I P"
     * .. "D L S"), all with EMPTY text. The log's own client script 959 (run by 957 on load and on varp 816) shows only the entries
     * whose text is not empty and draws the code letters itself (enum 1466) over the first line - so the server sends "<br>" + the
     * destination name for every visited code (Void `TravelLog`: `sendText(id, code, "<br>${def.name}")`). Bug 2026-10-04 (owner,
     * Trinket of fairies): the visited codes were stored but never sent, so the log always came up empty.
     */
    const val LOG_FIRST_COMPONENT = 14
    const val LOG_LAST_COMPONENT = 77

    /** The travel log component of [code], or null for anything that is not a dialable code. */
    fun logComponent(code: String): Int? {
        if (code.length != 3) return null
        val a = code[0] - 'a'
        val b = code[1] - 'i'
        val c = code[2] - 'p'
        if (a !in 0..3 || b !in 0..3 || c !in 0..3) return null
        return LOG_FIRST_COMPONENT + a * 16 + b * 4 + c
    }

    /** The code of travel log [component], or null outside 14..77. */
    fun codeOfLogComponent(component: Int): String? {
        if (component !in LOG_FIRST_COMPONENT..LOG_LAST_COMPONENT) return null
        val n = component - LOG_FIRST_COMPONENT
        return "${'a' + n / 16}${'i' + (n / 4) % 4}${'p' + n % 4}"
    }

    /** Sends every visited code's entry to the open travel log (after the open, before varp 816 makes script 957 lay it out). */
    fun sendTravelLog(player: Player) {
        for (code in travelLog(player)) {
            val component = logComponent(code) ?: continue
            val destination = CODES[code] ?: continue
            player.setComponentText(TRAVEL_LOG_INTERFACE, component, "<br>${destination.name}")
        }
        // Script 957 (735:13 onLoad + varp 816 trigger) laid the log out when it opened - before these texts arrived - and hides every
        // entry with empty text, so the log stayed empty (owner 024316, seen 2026-10-05). Varp 816 again, now, re-runs that layout.
        val state = player.varps.getState(LOG_LAYOUT_VARP)
        player.write(
            if (state in -Byte.MAX_VALUE..Byte.MAX_VALUE) {
                gg.rsmod.game.message.impl.VarpSmallMessage(LOG_LAYOUT_VARP, state)
            } else {
                gg.rsmod.game.message.impl.VarpLargeMessage(LOG_LAYOUT_VARP, state)
            },
        )
    }

    /** The varp whose transmit makes the travel log's script 957 lay out the visited entries (holds the re-sort varbit 4618). */
    const val LOG_LAYOUT_VARP = 816

    /** Records a completed journey to [code]: the last destination (dials + Last-destination) and the persisted travel log. */
    fun record(
        player: Player,
        code: String,
    ) {
        if (CODES[code] == null) return
        player.attr[LAST_CODE] = code
        val log = travelLog(player)
        if (code !in log) player.attr[TRAVEL_LOG] = (log + code).joinToString(",")
    }

    /** Clicking a travel log entry puts its code on the dials (Void `TravelLog`: travel_log:* sets fairy_ring_code_1..3). */
    fun dialFromLog(
        player: Player,
        component: Int,
    ) {
        val dials = codeOfLogComponent(component)?.let(::dialsFor) ?: return
        DIAL_VARBITS.forEachIndexed { i, varbit -> player.setVarbit(varbit, dials[i]) }
    }

    /** The dial values that show [code], or null for anything that is not a dialable code. */
    fun dialsFor(code: String): IntArray? {
        if (code.length != 3) return null
        val values = IntArray(3) { DIAL_LETTERS[it].indexOf(code[it]) }
        return if (values.any { it < 0 }) null else values
    }

    /**
     * The one entry point of the network (owner 2026-09-30: one FairyRingService for rings and the Trinket of fairies): the real dial
     * 734 with the travel log 735 in the inventory tab (Void same-era `fairy_ring` + `travel_log`), dials set to the last destination.
     */
    fun open(
        player: Player,
        source: Source,
    ): Boolean {
        if (source != Source.HOUSE && !ringsUnlocked(player)) {
            player.message("The fairies have not yet told you how to use the rings. Finish Fairy Tale II - Cure a Queen first.")
            return false
        }
        if (source == Source.RING && !wieldsFairyMagic(player)) {
            player.message("The fairy ring only works for those who wield fairy magic.")
            return false
        }
        player.attr[SOURCE] = source
        val dials = player.attr[LAST_CODE]?.let(::dialsFor) ?: IntArray(3)
        DIAL_VARBITS.forEachIndexed { i, varbit -> player.setVarbit(varbit, dials[i]) }
        player.openInterface(DIAL_INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(TRAVEL_LOG_INTERFACE, InterfaceDestination.TAB_AREA)
        sendTravelLog(player)
        return true
    }

    /** The code on the dials now. */
    fun dialledCode(player: Player): String = code(DIAL_VARBITS.map { player.getVarbit(it) }.toIntArray())

    /**
     * Travels to [code] through the shared teleport gate (Tele Block, Deadman countdown, activity/instance locks and the source's
     * Wilderness limit: 20 for a ring, 30 for the trinket). A code without a destination lands in Zanaris, as Void's network does.
     */
    fun travel(
        player: Player,
        code: String,
        source: Source,
    ) {
        if (source != Source.HOUSE && !ringsUnlocked(player)) {
            player.message("The fairies have not yet told you how to use the rings. Finish Fairy Tale II - Cure a Queen first.")
            return
        }
        if (source == Source.RING && !wieldsFairyMagic(player)) {
            player.message("The fairy ring only works for those who wield fairy magic.")
            return
        }
        questLock(player, code)?.let { quest ->
            player.message("You need to complete $quest to travel there.")
            return
        }
        val destination = CODES[code]
        player.canTeleport(source.teleport) {
            player.teleport(destination?.tile ?: ZANARIS, source.teleport, exact = destination?.exact == true)
            record(player, code)
        }
    }

    /**
     * PROJECT48 ONTGR (OSRS Wiki "Fairy ring", code table): codes that need a quest - BJR "partial completion of Holy Grail" (from the
     * Fisher Realm step), CIP The Fremennik Trials, CLR Monkey Madness I, DLS In Search of the Myreque. BLQ (Land of the Goblins) and BJS
     * (Regicide, Zul-Andra: no destination here) have nothing to lock. Returns the quest still needed, or null. QuestStatus counts every
     * quest done for accounts outside the brackets. The refusal line has no OSRS source (BUGLIJST question).
     */
    fun questLock(
        player: Player,
        code: String,
    ): String? {
        val status = gg.rsmod.plugins.content.quests.QuestStatus
        val quest =
            when (code) {
                "bjr" -> "Holy Grail"
                "cip" -> "The Fremennik Trials"
                "clr" -> "Monkey Madness"
                "dls" -> "In Search of the Myreque"
                else -> return null
            }
        if (status.isCompleted(player, quest)) return null
        if (code == "bjr" && gg.rsmod.plugins.content.quests.foundation.bracket.HolyGrail.canUseFairyRing(player)) return null
        return quest
    }

    /** The dialled code from the three dial varbits. */
    fun code(dials: IntArray): String = dials.mapIndexed { i, v -> DIAL_LETTERS[i][v and 3] }.joinToString("")

    /** The dial value after one turn clockwise (+1) or anticlockwise (-1). */
    fun turn(value: Int, amount: Int): Int = (value + amount) and 3
}
