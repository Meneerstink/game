package gg.rsmod.plugins.content.quests

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test

/**
 * LANCERING-TESTPLAN punt 45 (soort 1, data naast OSRS) - kolom quests: the quest points of every quest of [QuestList]
 * that also exists in OSRS, next to the OSRS Wiki (Quests/Free-to-play + Quests/Members, QP column, fetched 2026-12-16;
 * full list in reference/osrs-wiki-questpoints-20261216.json, OSRS total 357 = 47 f2p + 310 members).
 * Quests that only exist in RS2 (Gunnar's Ground, the summer quests, ...) have no OSRS value and are not checked here.
 * [KNOWN_667] are the quests whose value deliberately comes from the 667 cache or the owner's RS Wiki choice
 * (QuestList sources comment, owner 2026-09-27); this test pins them so a change - or a decision to use OSRS - is visible.
 */
class QuestPointsOsrsAuditTests {

    /** List slot -> OSRS Wiki quest points (comment = OSRS Wiki name). */
    private val osrs: Map<Int, Int> = mapOf(
        1 to 1, // Cook's Assistant
        2 to 3, // Demon Slayer
        3 to 1, // Doric's Quest
        4 to 2, // Dragon Slayer I
        5 to 4, // Ernest the Chicken
        6 to 5, // Goblin Diplomacy
        7 to 1, // Imp Catcher
        8 to 1, // The Knight's Sword
        9 to 2, // Pirate's Treasure
        10 to 3, // Prince Ali Rescue
        11 to 1, // The Restless Ghost
        13 to 1, // Rune Mysteries
        15 to 1, // Shield of Arrav
        16 to 3, // Vampyre Slayer
        18 to 1, // Animal Magnetism
        19 to 2, // Between a Rock...
        20 to 2, // Big Chompy Bird Hunting
        21 to 3, // Biohazard
        22 to 2, // Cabin Fever
        23 to 1, // Clock Tower
        24 to 1, // Contact!
        25 to 1, // Zogre Flesh Eaters
        26 to 2, // Creature of Fenkenstrain
        27 to 2, // Darkness of Hallowvale
        28 to 1, // Death to the Dorgeshuun
        29 to 1, // Death Plateau
        30 to 3, // Desert Treasure I
        31 to 1, // Devious Minds
        32 to 2, // The Dig Site
        33 to 4, // Druidic Ritual
        34 to 1, // Dwarf Cannon
        35 to 1, // Eadgar's Ruse
        36 to 2, // Eagles' Peak
        37 to 1, // Elemental Workshop I
        38 to 1, // Elemental Workshop II
        39 to 2, // Enakhra's Lament
        40 to 1, // Enlightened Journey
        41 to 2, // The Eyes of Glouphrie
        42 to 2, // Fairytale I - Growing Pains
        43 to 2, // Fairytale II - Cure a Queen
        44 to 1, // Family Crest
        45 to 1, // The Feud
        46 to 2, // Fight Arena
        47 to 1, // Fishing Contest
        48 to 2, // Forgettable Tale...
        49 to 3, // The Fremennik Trials
        50 to 1, // Waterfall Quest
        51 to 2, // Garden of Tranquillity
        52 to 1, // Gertrude's Cat
        53 to 2, // Ghosts Ahoy
        54 to 2, // The Giant Dwarf
        55 to 1, // The Golem
        56 to 5, // The Grand Tree
        57 to 1, // The Hand in the Sand
        58 to 2, // Haunted Mine
        59 to 1, // Hazeel Cult
        60 to 1, // Heroes' Quest
        61 to 2, // Holy Grail
        62 to 2, // Horror from the Deep
        63 to 2, // Icthlarin's Little Helper
        64 to 2, // In Aid of the Myreque
        65 to 2, // In Search of the Myreque
        66 to 1, // Jungle Potion
        67 to 4, // Legends' Quest
        68 to 3, // Lost City
        69 to 1, // The Lost Tribe
        70 to 2, // Lunar Diplomacy
        71 to 3, // Making History
        72 to 6, // Merlin's Crystal
        73 to 3, // Monkey Madness I
        74 to 1, // Monk's Friend
        75 to 2, // Mountain Daughter
        76 to 2, // Mourning's End Part I
        77 to 2, // Mourning's End Part II
        78 to 3, // Murder Mystery
        79 to 1, // My Arm's Big Adventure
        80 to 2, // Nature Spirit
        81 to 2, // Observatory Quest
        82 to 2, // One Small Favour
        83 to 1, // Plague City
        84 to 1, // Priest in Peril
        85 to 1, // Rag and Bone Man I
        86 to 2, // Ratcatchers
        87 to 10, // Recipe for Disaster
        88 to 1, // Recruitment Drive
        89 to 3, // Regicide
        90 to 1, // Roving Elves
        91 to 1, // Royal Trouble
        92 to 2, // Rum Deal
        93 to 1, // Scorpion Catcher
        94 to 1, // Sea Slug
        95 to 1, // The Slug Menace
        96 to 3, // Shades of Mort'ton
        97 to 1, // Shadow of the Storm
        98 to 4, // Sheep Herder
        99 to 2, // Shilo Village
        100 to 1, // A Soul's Bane
        101 to 2, // Spirits of the Elid
        102 to 2, // Swan Song
        103 to 2, // Tai Bwo Wannai Trio
        104 to 2, // A Tail of Two Cats
        105 to 1, // Tears of Guthix
        106 to 1, // Temple of Ikov
        107 to 1, // Throne of Miscellania
        108 to 2, // The Tourist Trap
        109 to 4, // Witch's House
        110 to 2, // Tree Gnome Village
        111 to 1, // Tribal Totem
        112 to 2, // Troll Romance
        113 to 1, // Troll Stronghold
        114 to 5, // Underground Pass
        115 to 1, // Wanted!
        116 to 4, // Watchtower
        117 to 1, // Cold War
        118 to 1, // The Fremennik Isles
        119 to 2, // Tower of Life
        120 to 2, // The Great Brain Robbery
        121 to 1, // What Lies Below
        122 to 1, // Olaf's Quest
        123 to 1, // Another Slice of H.A.M.
        124 to 2, // Dream Mentor
        125 to 1, // Grim Tales
        126 to 1, // King's Ransom
        127 to 2, // The Path of Glouphrie
        129 to 2, // Land of the Goblins
        144 to 2, // Defender of Varrock
        145 to 5, // While Guthix Sleeps
        156 to 2, // The Curse of Arrav
        159 to 3, // Black Knights' Fortress
        185 to 5, // Dragon Slayer II
        186 to 4, // Song of the Elves
        187 to 5, // Desert Treasure II - The Fallen Empire
        188 to 4, // Monkey Madness II
        189 to 2, // Sins of the Father
        190 to 1, // Children of the Sun
        191 to 2, // Secrets of the North
        192 to 1, // Bone Voyage
        194 to 2, // Beneath Cursed Sands
        195 to 2, // The Fremennik Exiles
        196 to 1, // A Taste of Hope
        197 to 2, // A Night at the Theatre
        198 to 2, // Making Friends with My Arm
    )

    /** slot -> (our 667 value, OSRS value). */
    private val known667: Map<Int, Pair<Int, Int>> = mapOf(
        85 to (2 to 1), // Rag and Bone Man (667: one quest) vs OSRS Rag and Bone Man I
        127 to (1 to 2), // The Path of Glouphrie
        129 to (1 to 2), // Land of the Goblins
        156 to (1 to 2), // The Curse of Arrav (RS Wiki value, owner 2026-09-27)
    )

    private val bySlot = QuestList.ENTRIES.associateBy { it.slot }

    @Test
    fun `every OSRS quest of the list exists in the quest tab`() {
        val missing = osrs.keys.filter { it !in bySlot }
        assertTrue(missing.isEmpty(), "slots without a QuestList entry: $missing")
    }

    @Test
    fun `quest points match the OSRS Wiki`() {
        val wrong = osrs.filter { (slot, qp) -> slot !in known667 && bySlot[slot]?.points != qp }
            .map { (slot, qp) -> "${bySlot[slot]?.name} (slot $slot): ours ${bySlot[slot]?.points}, OSRS $qp" }
        assertTrue(wrong.isEmpty(), "quest points differ from OSRS: $wrong")
    }

    @Test
    fun `the known 667 deviations are still the recorded values`() {
        known667.forEach { (slot, values) ->
            val (ours, wiki) = values
            assertEquals(wiki, osrs[slot], "OSRS value of slot $slot")
            assertEquals(ours, bySlot[slot]?.points, "${bySlot[slot]?.name}: 667 value changed - update known667 (or drop it if it now matches OSRS)")
        }
    }

    @Test
    fun `Recipe for Disaster is 10 and Mage Arena II is a miniquest`() {
        assertEquals(10, QuestList.ENTRIES.single { it.name == "Recipe for Disaster" }.points)
        assertEquals(0, QuestList.ENTRIES.single { it.name == "Mage Arena II" }.points)
    }
}
