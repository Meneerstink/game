package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.inputString
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool as Controls
import gg.rsmod.game.tools.importer.QuestListSettingsInterfaceImportTool as Ui

/**
 * QUEST-FILTER-KNOP (owner 05-12: 'OSRS Settings-venster importeren' / 'de filterknop precieze keuzemenu van osrs'): the Filter
 * button of the quest list opens the OSRS Settings window on Quest List ([Ui], interface 1259) and the list follows its 15 settings
 * (OSRS Wiki Settings#Quest_List; hide rules 1-op-1 from OSRS script 3238 [proc,questlist_hide_quest]).
 *
 * Agent choices (owner to check, register/bugs/QUEST-FILTER-KNOP.txt): 'lack the requirements' = a bracket not reached yet or a
 * quest of [QuestTab.REQUIREMENTS] not done, default 'Show as unavailable' (the grey the list always had); 'recommended stats' = the
 * OSRS Wiki recommended levels ([RECOMMENDED], default 'Show as normal'); Storyline sorts like Classic (the brackets are our storylines); Large = b12.
 */
object QuestListSettings {
    /** All values in one saved line: index = [Ui.SETTINGS] index (dropdown option, check 0/1, colour rgb). */
    private val STORE = AttributeKey<String>(persistenceKey = "quest_list_settings")
    private val OPEN_ROW = AttributeKey<Int>()

    const val SORT = 0
    const val LACK_REQS = 1
    const val LACK_STATS = 2
    const val HIDE_UNSTARTED = 3
    const val HIDE_IN_PROGRESS = 4
    const val HIDE_COMPLETED = 5
    const val HIDE_MINI = 6
    const val HIDE_QUESTS = 7
    const val TEXT_SIZE = 8
    const val HIDE_HEADERS = 9
    const val NO_SHADOWS = 10
    const val COLOUR_UNSTARTED = 11
    const val COLOUR_IN_PROGRESS = 12
    const val COLOUR_COMPLETED = 13
    const val COLOUR_UNAVAILABLE = 14

    const val SORT_CLASSIC = 0
    const val SORT_ALPHA = 1
    const val SORT_STATUS = 2
    const val SORT_DIFFICULTY = 3
    const val SORT_LENGTH = 4
    const val SORT_STORYLINE = 5

    const val SHOW_NORMAL = 0
    const val SHOW_UNAVAILABLE = 1
    const val SHOW_HIDE = 2

    /** OSRS default colours: unstarted, in progress, completed, unavailable. */
    val DEFAULT_COLOURS = intArrayOf(0xFF0000, 0xFFFF00, 0x0DC10D, 0x9F9F9F)

    private const val OP1 = 0x2

    fun defaults(): IntArray =
        IntArray(Ui.SETTINGS.size).also {
            it[LACK_REQS] = SHOW_UNAVAILABLE
            for (k in 0 until 4) it[COLOUR_UNSTARTED + k] = DEFAULT_COLOURS[k]
        }

    fun values(player: Player): IntArray {
        val out = defaults()
        val saved = player.attr[STORE]
        if (saved == null) {
            // the old Filter toggle (before 06-12) hid completed quests
            if (player.attr[QuestTab.HIDE_DONE] == true) out[HIDE_COMPLETED] = 1
            return out
        }
        saved.split(',').forEachIndexed { i, v -> if (i < out.size) v.toIntOrNull()?.let { out[i] = it } }
        return out
    }

    fun get(player: Player, setting: Int): Int = values(player)[setting]

    fun set(player: Player, setting: Int, value: Int) {
        val v = values(player)
        v[setting] = value
        player.attr[STORE] = v.joinToString(",")
        player.attr.remove(QuestTab.HIDE_DONE)
    }

    fun on(player: Player, setting: Int) = get(player, setting) != 0

    fun colour(values: IntArray, state: QuestStatus.State): Int =
        when (state) {
            QuestStatus.State.NOT_STARTED -> values[COLOUR_UNSTARTED]
            QuestStatus.State.IN_PROGRESS -> values[COLOUR_IN_PROGRESS]
            QuestStatus.State.COMPLETED -> values[COLOUR_COMPLETED]
        }

    fun hex(rgb: Int) = "%06x".format(rgb and 0xFFFFFF)

    // ------------------------------------------------------------------ the window

    fun isOpen(player: Player) = player.interfaces.isVisible(Ui.INTERFACE_ID)

    fun open(player: Player) {
        player.openInterface(Ui.INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, Ui.INTERFACE_ID)
        val hits =
            listOf(Ui.CLOSE) + Ui.SETTINGS.indices.map { Ui.row(it) } + (0 until Ui.LIST_OPTIONS).map { Ui.option(it) } +
                Ui.CATEGORIES.indices.filter { Ui.CATEGORIES[it] in Ui.CLICKABLE_CATEGORIES }.map { Ui.category(it) }
        hits.forEach { player.setInterfaceEvents(Ui.INTERFACE_ID, it, -1..-1, OP1) }
        closeList(player)
        draw(player)
        N108Ui.scroll(player, Ui.INTERFACE_ID, Ui.CONTENT, Ui.SCROLLBAR, Ui.SCROLL_HEIGHT)
    }

    fun close(player: Player) {
        if (isOpen(player)) player.closeInterface(Ui.INTERFACE_ID)
    }

    fun draw(player: Player) {
        val v = values(player)
        Ui.SETTINGS.forEachIndexed { i, s ->
            val r = Ui.row(i)
            when (s.kind) {
                Ui.Kind.CHECK -> player.setComponentSprite(Ui.INTERFACE_ID, r + Ui.R_CHECK, if (v[i] != 0) Controls.CHECK_ON else Controls.CHECK_OFF)
                Ui.Kind.DROPDOWN -> N108Ui.text(player, Ui.INTERFACE_ID, r + Ui.R_VALUE, s.options.getOrElse(v[i]) { s.options[0] })
                Ui.Kind.COLOUR -> N108Ui.colour(player, Ui.INTERFACE_ID, r + Ui.R_SWATCH, v[i])
            }
        }
    }

    /** A click on setting row [row]. */
    fun click(player: Player, row: Int) {
        if (!isOpen(player)) return
        val s = Ui.SETTINGS.getOrNull(row) ?: return
        when (s.kind) {
            Ui.Kind.CHECK -> {
                closeList(player)
                set(player, row, if (on(player, row)) 0 else 1)
                changed(player)
            }
            Ui.Kind.DROPDOWN -> toggleList(player, row)
            Ui.Kind.COLOUR -> pickColour(player, row)
        }
    }

    private fun toggleList(player: Player, row: Int) {
        val wasOpen = player.attr[OPEN_ROW]
        closeList(player)
        if (wasOpen == row) return
        val options = Ui.SETTINGS[row].options
        player.attr[OPEN_ROW] = row
        val h = options.size * Ui.OPTION_H + 4
        val boxBottom = Ui.rowY(row) + (Ui.ROW_H + Ui.BOX_H) / 2
        // under the box; above it when the list would leave the scroll area
        val y = if (boxBottom + h > Ui.SCROLL_HEIGHT) Ui.rowY(row) + (Ui.ROW_H - Ui.BOX_H) / 2 - h else boxBottom
        N108Ui.pos(player, Ui.INTERFACE_ID, Ui.LIST, Ui.BOX_X, y)
        N108Ui.size(player, Ui.INTERFACE_ID, Ui.LIST, Ui.BOX_W, h)
        N108Ui.size(player, Ui.INTERFACE_ID, Ui.LIST + 1, Ui.BOX_W, h)
        N108Ui.size(player, Ui.INTERFACE_ID, Ui.LIST + 2, Ui.BOX_W, h)
        val current = get(player, row)
        for (k in 0 until Ui.LIST_OPTIONS) {
            val name = options.getOrNull(k)
            player.setComponentHidden(Ui.INTERFACE_ID, Ui.option(k), name == null)
            if (name != null) N108Ui.text(player, Ui.INTERFACE_ID, Ui.option(k) + 1, if (k == current) "<col=ffffff>$name</col>" else name)
        }
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.LIST, false)
    }

    fun closeList(player: Player) {
        player.attr.remove(OPEN_ROW)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.LIST, true)
    }

    /** An option of the open dropdown list. */
    fun choose(player: Player, option: Int) {
        if (!isOpen(player)) return
        val row = player.attr[OPEN_ROW] ?: return
        if (option !in Ui.SETTINGS[row].options.indices) return
        closeList(player)
        set(player, row, option)
        changed(player)
    }

    /**
     * OSRS opens a colour picker; the 667 client has none, so the colour is typed as hex (an empty answer = the OSRS default). A
     * STANDARD queue waits while a modal window is open, so the window closes for the question and opens again afterwards.
     */
    private fun pickColour(player: Player, row: Int) {
        closeList(player)
        close(player)
        player.queue {
            val typed = inputString("Enter a colour as hex, e.g. ff0000 (empty = default):").trim().removePrefix("#")
            val rgb = if (typed.isEmpty()) DEFAULT_COLOURS[row - COLOUR_UNSTARTED] else typed.toIntOrNull(16)?.takeIf { typed.length == 6 }
            if (rgb == null) {
                player.message("That is not a colour: type six hex digits, like ff0000.")
            } else {
                set(player, row, rgb)
                QuestTab.refresh(player)
            }
            open(player)
        }
    }

    private fun changed(player: Player) {
        draw(player)
        QuestTab.refresh(player)
    }

    // ------------------------------------------------------------------ the list rules

    /** OSRS difficulty (1 Novice .. 6 Special), length (1 Very Short .. 9 Very, Very Long) and miniquest flag per quest. */
    class Meta(val difficulty: Int, val length: Int, val mini: Boolean)

    /** OSRS Wiki Quests/Free-to-play, Quests/Members, Miniquests; the 667 quests from the RuneScape Wiki infobox (read 06-12). */
    val META: Map<String, Meta> =
        mapOf(
            "A Clockwork Syringe" to Meta(4, 6, false),
            "A Night at the Theatre" to Meta(4, 4, false),
            "A Soul's Bane" to Meta(2, 2, false),
            "A Tail of Two Cats" to Meta(2, 4, false),
            "A Taste of Hope" to Meta(3, 4, false),
            "A Void Dance" to Meta(3, 6, false),
            "All Fired Up" to Meta(2, 3, false),
            "Animal Magnetism" to Meta(2, 4, false),
            "Another Slice of H.A.M." to Meta(2, 2, false),
            "As a First Resort" to Meta(3, 6, false),
            "Back to my Roots" to Meta(4, 4, false),
            "Beneath Cursed Sands" to Meta(4, 4, false),
            "Between a Rock..." to Meta(3, 4, false),
            "Big Chompy Bird Hunting" to Meta(2, 2, false),
            "Biohazard" to Meta(1, 2, false),
            "Black Knights' Fortress" to Meta(2, 1, false),
            "Blood Runs Deep" to Meta(4, 6, false),
            "Bone Voyage" to Meta(2, 2, false),
            "Buyers and Cellars" to Meta(1, 3, false),
            "Cabin Fever" to Meta(3, 2, false),
            "Catapult Construction" to Meta(4, 3, false),
            "Children of the Sun" to Meta(1, 1, false),
            "Clock Tower" to Meta(1, 1, false),
            "Cold War" to Meta(2, 4, false),
            "Contact!" to Meta(3, 2, false),
            "Cook's Assistant" to Meta(1, 1, false),
            "Creature of Fenkenstrain" to Meta(2, 4, false),
            "Darkness of Hallowvale" to Meta(3, 6, false),
            "Deadliest Catch" to Meta(4, 3, false),
            "Dealing with Scabaras" to Meta(4, 6, false),
            "Death Plateau" to Meta(1, 2, false),
            "Death to the Dorgeshuun" to Meta(2, 4, false),
            "Defender of Varrock" to Meta(3, 4, false),
            "Demon Slayer" to Meta(1, 2, false),
            "Desert Treasure" to Meta(4, 6, false),
            "Desert Treasure II" to Meta(5, 8, false),
            "Devious Minds" to Meta(3, 2, false),
            "Do No Evil" to Meta(4, 8, false),
            "Doric's Quest" to Meta(1, 1, false),
            "Dragon Slayer" to Meta(3, 4, false),
            "Dragon Slayer II" to Meta(5, 8, false),
            "Dream Mentor" to Meta(4, 4, false),
            "Druidic Ritual" to Meta(1, 1, false),
            "Dwarf Cannon" to Meta(1, 2, false),
            "Eadgar's Ruse" to Meta(2, 4, false),
            "Eagles' Peak" to Meta(1, 2, false),
            "Elemental Workshop I" to Meta(1, 1, false),
            "Elemental Workshop II" to Meta(2, 2, false),
            "Elemental Workshop III" to Meta(2, 5, false),
            "Elemental Workshop IV" to Meta(2, 6, false),
            "Enakhra's Lament" to Meta(3, 4, false),
            "Enlightened Journey" to Meta(2, 2, false),
            "Ernest the Chicken" to Meta(1, 1, false),
            "Fairy Tale I - Growing Pains" to Meta(3, 4, false),
            "Fairy Tale II - Cure a Queen" to Meta(3, 4, false),
            "Fairy Tale III - Orks Rift" to Meta(3, 6, false),
            "Family Crest" to Meta(3, 4, false),
            "Fight Arena" to Meta(2, 2, false),
            "Fishing Contest" to Meta(1, 1, false),
            "Forgettable Tale..." to Meta(2, 6, false),
            "Forgiveness of a Chaos Dwarf" to Meta(4, 5, false),
            "Fur 'n' Seek" to Meta(1, 4, false),
            "Garden of Tranquillity" to Meta(2, 6, false),
            "Gertrude's Cat" to Meta(1, 1, false),
            "Ghosts Ahoy" to Meta(2, 4, false),
            "Glorious Memories" to Meta(4, 4, false),
            "Goblin Diplomacy" to Meta(1, 1, false),
            "Grim Tales" to Meta(4, 4, false),
            "Gunnar's Ground" to Meta(1, 3, false),
            "Haunted Mine" to Meta(3, 2, false),
            "Hazeel Cult" to Meta(1, 1, false),
            "Heroes' Quest" to Meta(3, 4, false),
            "His Faithful Servants" to Meta(3, 1, true),
            "Holy Grail" to Meta(2, 2, false),
            "Horror from the Deep" to Meta(2, 2, false),
            "Hunt for Red Raktuber" to Meta(2, 6, false),
            "Icthlarin's Little Helper" to Meta(2, 4, false),
            "Imp Catcher" to Meta(1, 2, false),
            "In Aid of the Myreque" to Meta(2, 4, false),
            "In Pyre Need" to Meta(3, 3, false),
            "In Search of the Myreque" to Meta(2, 2, false),
            "Jungle Potion" to Meta(1, 2, false),
            "Kennith's Concerns" to Meta(2, 5, false),
            "King of the Dwarves" to Meta(4, 5, false),
            "King's Ransom" to Meta(3, 4, false),
            "Land of the Goblins" to Meta(3, 4, false),
            "Legacy of Seergaze" to Meta(3, 7, false),
            "Legends' Quest" to Meta(4, 6, false),
            "Lost City" to Meta(2, 2, false),
            "Love Story" to Meta(4, 5, false),
            "Lunar Diplomacy" to Meta(3, 6, false),
            "Mage Arena II" to Meta(4, 4, true),
            "Making Friends with My Arm" to Meta(4, 4, false),
            "Making History" to Meta(2, 2, false),
            "Meeting History" to Meta(2, 4, false),
            "Merlin's Crystal" to Meta(2, 2, false),
            "Missing My Mummy" to Meta(2, 5, false),
            "Monk's Friend" to Meta(1, 1, false),
            "Monkey Madness" to Meta(4, 6, false),
            "Monkey Madness II" to Meta(5, 8, false),
            "Mountain Daughter" to Meta(2, 4, false),
            "Mourning's Ends Part I" to Meta(4, 4, false),
            "Mourning's Ends Part II" to Meta(4, 6, false),
            "Murder Mystery" to Meta(1, 2, false),
            "My Arm's Big Adventure" to Meta(3, 4, false),
            "Myths of the White Lands" to Meta(1, 4, false),
            "Nature Spirit" to Meta(2, 2, false),
            "Nomad's Requiem" to Meta(5, 4, false),
            "Observatory Quest" to Meta(2, 2, false),
            "Olaf's Quest" to Meta(2, 2, false),
            "One Small Favour" to Meta(3, 6, false),
            "Perils of Ice Mountain" to Meta(1, 4, false),
            "Pirate's Treasure" to Meta(1, 1, false),
            "Plague City" to Meta(1, 1, false),
            "Priest in Peril" to Meta(1, 2, false),
            "Prince Ali Rescue" to Meta(1, 2, false),
            "Quiet Before the Swarm" to Meta(2, 5, false),
            "Rag and Bone Man" to Meta(1, 5, false),
            "Ratcatchers" to Meta(2, 4, false),
            "Recipe for Disaster" to Meta(6, 8, false),
            "Recruitment Drive" to Meta(1, 2, false),
            "Regicide" to Meta(3, 6, false),
            "Ritual of the Mahjarrat" to Meta(5, 9, false),
            "Rocking Out" to Meta(4, 7, false),
            "Roving Elves" to Meta(3, 2, false),
            "Royal Trouble" to Meta(3, 4, false),
            "Rum Deal" to Meta(3, 4, false),
            "Rune Mechanics" to Meta(1, 2, false),
            "Rune Mysteries" to Meta(1, 2, false),
            "Salt in the Wound" to Meta(2, 6, false),
            "Scorpion Catcher" to Meta(2, 2, false),
            "Sea Slug" to Meta(2, 2, false),
            "Secrets of the North" to Meta(4, 4, false),
            "Shades of Mort'ton" to Meta(2, 2, false),
            "Shadow of the Storm" to Meta(2, 4, false),
            "Sheep Herder" to Meta(1, 2, false),
            "Shield of Arrav" to Meta(1, 2, false),
            "Shilo Village" to Meta(2, 4, false),
            "Sins of the Father" to Meta(4, 6, false),
            "Smoking Kills" to Meta(2, 2, false),
            "Song of the Elves" to Meta(5, 8, false),
            "Spirit of Summer" to Meta(2, 6, false),
            "Spirits of the Elid" to Meta(2, 2, false),
            "Summer's End" to Meta(3, 5, false),
            "Swan Song" to Meta(4, 4, false),
            "Swept Away" to Meta(1, 3, false),
            "Tai Bwo Wannai Trio" to Meta(2, 4, false),
            "Tears of Guthix" to Meta(2, 1, false),
            "Temple of Ikov" to Meta(2, 4, false),
            "The Blood Pact" to Meta(1, 2, false),
            "The Branches of Darkmeyer" to Meta(4, 6, false),
            "The Chosen Commander" to Meta(3, 7, false),
            "The Curse of Arrav" to Meta(4, 4, false),
            "The Dig Site" to Meta(2, 4, false),
            "The Eyes of Glouphrie" to Meta(2, 4, false),
            "The Feud" to Meta(2, 4, false),
            "The Fremennik Exiles" to Meta(4, 4, false),
            "The Fremennik Isles" to Meta(3, 4, false),
            "The Fremennik Trials" to Meta(2, 4, false),
            "The General's Shadow" to Meta(3, 4, true),
            "The Giant Dwarf" to Meta(2, 4, false),
            "The Golem" to Meta(2, 2, false),
            "The Grand Tree" to Meta(2, 4, false),
            "The Great Brain Robbery" to Meta(3, 4, false),
            "The Hand in the Sand" to Meta(2, 2, false),
            "The Knight's Sword" to Meta(2, 2, false),
            "The Lost Tribe" to Meta(2, 2, false),
            "The Path of Glouphrie" to Meta(3, 4, false),
            "The Prisoner of Glouphrie" to Meta(4, 4, false),
            "The Restless Ghost" to Meta(1, 2, false),
            "The Slug Menace" to Meta(2, 4, false),
            "The Tale of the Muspah" to Meta(1, 4, false),
            "The Temple at Senntisten" to Meta(4, 5, false),
            "The Tourist Trap" to Meta(2, 4, false),
            "The Void Stares Back" to Meta(5, 6, false),
            "Throne of Miscellania" to Meta(3, 4, false),
            "TokTz-Ket-Dill" to Meta(3, 7, false),
            "Tower of Life" to Meta(1, 4, false),
            "Tree Gnome Village" to Meta(2, 2, false),
            "Tribal Totem" to Meta(2, 1, false),
            "Troll Romance" to Meta(2, 2, false),
            "Troll Stronghold" to Meta(2, 2, false),
            "Underground Pass" to Meta(3, 6, false),
            "Unstable Foundations" to Meta(1, 4, false),
            "Vampyre Slayer" to Meta(2, 1, false),
            "Wanted!" to Meta(2, 4, false),
            "Watchtower" to Meta(2, 4, false),
            "Waterfall Quest" to Meta(2, 2, false),
            "What Lies Below" to Meta(2, 2, false),
            "While Guthix Sleeps" to Meta(5, 8, false),
            "Witch's House" to Meta(2, 1, false),
            "Within the Light" to Meta(4, 6, false),
            "Wolf Whistle" to Meta(1, 3, false),
            "Zogre Flesh Eaters" to Meta(2, 2, false),
        )

    fun isMini(name: String) = META[name]?.mini == true

    /**
     * OSRS recommended stats per quest (OSRS Wiki quest 'Details' |recommended=, read 06-12; skill id, -1 = combat level). Quests
     * without an entry recommend nothing, so they never lack the recommended stats.
     */
    val RECOMMENDED: Map<String, Map<Int, Int>> =
        mapOf(
            "A Night at the Theatre" to mapOf(-1 to 95),
            "A Soul's Bane" to mapOf(-1 to 30),
            "A Taste of Hope" to mapOf(-1 to 70),
            "Another Slice of H.A.M." to mapOf(-1 to 35),
            "Beneath Cursed Sands" to mapOf(-1 to 85),
            "Between a Rock..." to mapOf(-1 to 50),
            "Big Chompy Bird Hunting" to mapOf(-1 to 25),
            "Biohazard" to mapOf(-1 to 10),
            "Black Knights' Fortress" to mapOf(-1 to 15),
            "Cabin Fever" to mapOf(-1 to 35),
            "Clock Tower" to mapOf(-1 to 15),
            "Cold War" to mapOf(-1 to 30),
            "Contact!" to mapOf(-1 to 70, 16 to 50, 17 to 50, 5 to 40),
            "Creature of Fenkenstrain" to mapOf(-1 to 30),
            "Darkness of Hallowvale" to mapOf(-1 to 50, 5 to 43),
            "Death to the Dorgeshuun" to mapOf(-1 to 30),
            "Defender of Varrock" to mapOf(-1 to 65),
            "Demon Slayer" to mapOf(-1 to 15),
            "Desert Treasure" to mapOf(-1 to 70),
            "Desert Treasure II" to mapOf(-1 to 100),
            "Devious Minds" to mapOf(-1 to 30),
            "Doric's Quest" to mapOf(14 to 15),
            "Dragon Slayer" to mapOf(-1 to 45, 6 to 33, 5 to 37),
            "Dragon Slayer II" to mapOf(-1 to 100, 4 to 75),
            "Druidic Ritual" to mapOf(-1 to 10),
            "Eadgar's Ruse" to mapOf(-1 to 50, 16 to 47),
            "Eagles' Peak" to mapOf(-1 to 10, 16 to 25),
            "Elemental Workshop I" to mapOf(-1 to 15),
            "Elemental Workshop II" to mapOf(-1 to 15),
            "Enakhra's Lament" to mapOf(-1 to 25),
            "Enlightened Journey" to mapOf(11 to 60),
            "Family Crest" to mapOf(-1 to 55),
            "Fight Arena" to mapOf(-1 to 50),
            "Ghosts Ahoy" to mapOf(-1 to 15, 16 to 58),
            "Grim Tales" to mapOf(-1 to 55, 5 to 43),
            "Haunted Mine" to mapOf(-1 to 50, 16 to 50, 5 to 40, 14 to 55),
            "Hazeel Cult" to mapOf(-1 to 10),
            "Heroes' Quest" to mapOf(-1 to 50),
            "His Faithful Servants" to mapOf(-1 to 70),
            "Holy Grail" to mapOf(-1 to 50, 14 to 40),
            "Horror from the Deep" to mapOf(5 to 40, -1 to 50, 6 to 13),
            "Icthlarin's Little Helper" to mapOf(-1 to 50, 16 to 35),
            "In Aid of the Myreque" to mapOf(-1 to 45),
            "In Search of the Myreque" to mapOf(-1 to 45, 5 to 43),
            "Jungle Potion" to mapOf(-1 to 20),
            "Land of the Goblins" to mapOf(-1 to 65),
            "Legends' Quest" to mapOf(-1 to 65, 16 to 50, 17 to 50, 14 to 52, 2 to 50),
            "Lost City" to mapOf(-1 to 45, 6 to 39, 9 to 40),
            "Lunar Diplomacy" to mapOf(-1 to 50),
            "Mage Arena II" to mapOf(-1 to 80),
            "Making Friends with My Arm" to mapOf(-1 to 65),
            "Merlin's Crystal" to mapOf(-1 to 20),
            "Monkey Madness" to mapOf(-1 to 65, 5 to 43),
            "Monkey Madness II" to mapOf(-1 to 90),
            "Mountain Daughter" to mapOf(-1 to 40),
            "Mourning's Ends Part I" to mapOf(-1 to 60),
            "Mourning's Ends Part II" to mapOf(-1 to 65, 16 to 75, 5 to 43, 20 to 65),
            "My Arm's Big Adventure" to mapOf(-1 to 55, 5 to 43, 6 to 61),
            "Nature Spirit" to mapOf(-1 to 20),
            "Observatory Quest" to mapOf(-1 to 20, 16 to 23, 4 to 24, 2 to 28),
            "Olaf's Quest" to mapOf(-1 to 50, 16 to 50),
            "One Small Favour" to mapOf(-1 to 45),
            "Priest in Peril" to mapOf(-1 to 15),
            "Prince Ali Rescue" to mapOf(-1 to 10),
            "Recruitment Drive" to mapOf(-1 to 10, 2 to 5),
            "Regicide" to mapOf(-1 to 60),
            "Roving Elves" to mapOf(-1 to 60, 4 to 60, 17 to 50),
            "Royal Trouble" to mapOf(-1 to 50, 5 to 43),
            "Rum Deal" to mapOf(-1 to 50),
            "Scorpion Catcher" to mapOf(-1 to 40),
            "Secrets of the North" to mapOf(-1 to 85),
            "Shades of Mort'ton" to mapOf(-1 to 25),
            "Shadow of the Storm" to mapOf(-1 to 50),
            "Shield of Arrav" to mapOf(-1 to 10),
            "Shilo Village" to mapOf(-1 to 65, 5 to 43, 6 to 39),
            "Sins of the Father" to mapOf(-1 to 95),
            "Song of the Elves" to mapOf(-1 to 95, 6 to 80, 5 to 40),
            "Spirits of the Elid" to mapOf(-1 to 40),
            "Swan Song" to mapOf(-1 to 60),
            "Tai Bwo Wannai Trio" to mapOf(11 to 30, 4 to 42, 16 to 53, 2 to 21),
            "Temple of Ikov" to mapOf(-1 to 45, 5 to 37),
            "The Curse of Arrav" to mapOf(-1 to 85),
            "The Feud" to mapOf(-1 to 40),
            "The Fremennik Exiles" to mapOf(-1 to 80),
            "The Fremennik Isles" to mapOf(-1 to 50, 16 to 40, 5 to 43),
            "The Fremennik Trials" to mapOf(-1 to 40, 16 to 48),
            "The General's Shadow" to mapOf(-1 to 60),
            "The Giant Dwarf" to mapOf(13 to 50, 14 to 55),
            "The Golem" to mapOf(8 to 35, 21 to 5),
            "The Grand Tree" to mapOf(-1 to 50),
            "The Great Brain Robbery" to mapOf(-1 to 60),
            "The Knight's Sword" to mapOf(-1 to 20),
            "The Restless Ghost" to mapOf(-1 to 10),
            "The Slug Menace" to mapOf(-1 to 35),
            "The Tourist Trap" to mapOf(-1 to 20),
            "Tree Gnome Village" to mapOf(-1 to 45),
            "Troll Romance" to mapOf(-1 to 50),
            "Troll Stronghold" to mapOf(-1 to 50, 5 to 43, 17 to 30),
            "Underground Pass" to mapOf(-1 to 60, 16 to 50, 17 to 50, 5 to 43),
            "Vampyre Slayer" to mapOf(-1 to 20),
            "Wanted!" to mapOf(-1 to 15),
            "Watchtower" to mapOf(-1 to 35, 5 to 43, 16 to 39, 4 to 21, 2 to 38),
            "Waterfall Quest" to mapOf(-1 to 25),
            "What Lies Below" to mapOf(-1 to 30, 14 to 42),
            "While Guthix Sleeps" to mapOf(-1 to 95),
            "Witch's House" to mapOf(-1 to 35),
            "Zogre Flesh Eaters" to mapOf(-1 to 45, 5 to 40, 12 to 20, 2 to 10),
        )

    /** The player is below one of [name]'s recommended stats. */
    fun lacksStats(player: Player, name: String): Boolean =
        RECOMMENDED[name].orEmpty().any { (skill, level) -> (if (skill < 0) player.combatLevel else player.skills.getMaxLevel(skill)) < level }


    private fun sortName(name: String) = name.removePrefix("The ").removePrefix("RFD: ").lowercase()

    private fun statusRank(state: QuestStatus.State) =
        when (state) {
            QuestStatus.State.IN_PROGRESS -> 0
            QuestStatus.State.NOT_STARTED -> 1
            QuestStatus.State.COMPLETED -> 2
        }

    /** [names] in the order of the sorting setting; Classic and Storyline keep the given order. */
    fun <T> sort(sort: Int, items: List<T>, name: (T) -> String, state: (T) -> QuestStatus.State): List<T> =
        when (sort) {
            SORT_ALPHA -> items.sortedBy { sortName(name(it)) }
            SORT_STATUS -> items.sortedWith(compareBy<T>({ statusRank(state(it)) }, { sortName(name(it)) }))
            SORT_DIFFICULTY -> items.sortedWith(compareBy<T>({ META[name(it)]?.difficulty ?: 7 }, { sortName(name(it)) }))
            SORT_LENGTH -> items.sortedWith(compareBy<T>({ META[name(it)]?.length ?: 10 }, { sortName(name(it)) }))
            else -> items
        }

    /**
     * OSRS [proc,questlist_hide_quest] for one quest: hidden by its kind (miniquest / quest), its state, or (not started) the
     * lack-requirements setting. [lacking] = not started and its requirements are not met.
     */
    fun hidden(v: IntArray, name: String, state: QuestStatus.State, lacking: Boolean, lackingStats: Boolean = false): Boolean {
        if (isMini(name)) {
            if (v[HIDE_MINI] != 0) return true
        } else if (v[HIDE_QUESTS] != 0) {
            return true
        }
        return when (state) {
            QuestStatus.State.IN_PROGRESS -> v[HIDE_IN_PROGRESS] != 0
            QuestStatus.State.COMPLETED -> v[HIDE_COMPLETED] != 0
            QuestStatus.State.NOT_STARTED -> v[HIDE_UNSTARTED] != 0 || (lacking && v[LACK_REQS] == SHOW_HIDE) || (lackingStats && v[LACK_STATS] == SHOW_HIDE)
        }
    }

    /** The row colour: unavailable when not started, lacking and set to 'Show as unavailable'. */
    fun rowColour(v: IntArray, state: QuestStatus.State, lacking: Boolean, lackingStats: Boolean = false): Int =
        if (state == QuestStatus.State.NOT_STARTED &&
            ((lacking && v[LACK_REQS] == SHOW_UNAVAILABLE) || (lackingStats && v[LACK_STATS] == SHOW_UNAVAILABLE))
        ) {
            v[COLOUR_UNAVAILABLE]
        } else {
            colour(v, state)
        }
}
