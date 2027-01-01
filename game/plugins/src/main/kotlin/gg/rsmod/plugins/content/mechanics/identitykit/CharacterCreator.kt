package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.fs.def.StructDef
import gg.rsmod.game.message.impl.IfSetAngleMessage
import gg.rsmod.game.message.impl.IfSetPlayerModelSelfMessage
import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.BareKits
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.armParam
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.fullBodyStyle
import gg.rsmod.plugins.api.ext.lookupStyle
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.api.ext.setComponentAnim
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.topParam
import gg.rsmod.plugins.api.ext.wristParam
import gg.rsmod.plugins.content.inter.gameframe.AccountManagement
import gg.rsmod.plugins.content.skills.summoning.PetColours
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorUi as Ui

/**
 * INTRO-NIEUW/18-19: the Character Creator v3.1 (GOEDGEKEURDE-ONTWERPEN blok CHARACTER-CREATOR-V31 (A)-(K)), Void-634 pattern
 * (modal/CharacterCreation.kt): every choice lives in a [State] attribute (not saved) and is shown on the player's own model
 * through [Player.creatorPreview] (only his own client sees it); [play] decides what he keeps (CharacterCreatorRules.finalize)
 * and is the only place that changes and saves the appearance. Interface [Ui.INTERFACE] uses the main gameframe modal.
 * Since 26-12-2026 the client draws it as the approved design "OPTIE B" (client: CharacterCreatorView/-Painter/-Layout); the
 * components here still carry the state and the clicks, the client gives them their place and look.
 *
 * Choices of the agent (owner to review, INTRO-NIEUW punten): Beard/Arms/Hands use the Top/Hair layout (list + colours);
 * a full-body top keeps its own sleeves (Arms/Hands rows do nothing, info line says so); women have no beard; Randomise
 * also tries a Legendary Look 1 in 5 clicks; the 12 normal skins are named 'Skin 1'..'Skin 12' (makeover mage order).
 */
object CharacterCreator {
    const val PART_SKIN = 0
    const val PART_HAIR = 1
    const val PART_BEARD = 2
    const val PART_TOP = 3
    const val PART_ARMS = 4
    const val PART_HANDS = 5
    const val PART_LEGS = 6

    /** makeover mage skin order (button i -> palette index): the 12 normal skins of the 'free' row */
    const val MAGE_SKIN_ENUM = 748
    const val HAIR_COLOUR_ENUM = 2345
    const val TOP_COLOUR_ENUM = 3282
    const val LEGS_COLOUR_ENUM = 3284
    const val READY_ANIM = 808
    private const val NO_ANIM = -1

    /** doll camera (IF_SETANGLE): measured against the design in the testclient (INTRO-NIEUW logboek) */
    var dollZoom = 525
    var dollPitch = 0
    private const val SELECTED_TEXT = "0b4fb0"
    private const val NORMAL_TEXT = "161d21"
    private const val GREEN = "0c5a1c"
    private const val TRY_ON = "6b0a12"
    private const val UNDO_EMPTY = "6e7d83"

    /** INTRO-NIEUW/60: names of the twelve plain skin tones in the order of the free row (the design calls the fourth 'Warm tan') */
    /**
     * INTRO-NIEUW/61 (eigenaar 12-12: 'standaard randomized ... korte shorts korte mouwen zodat je makkelijk de skincolours kunt zien'):
     * every random look (first login, opening later and Randomise look) is picked from these styles.
     * Chosen by the skin-coloured surface of the kit models.
     */
    val START_STYLES =
        mapOf(
            "top_m" to listOf("Plain top", "Shirt", "Stitching", "Ragged top", "Two-toned"),
            "top_f" to listOf("Plain top", "Simple top", "Crop-top", "Ragged top"),
            "arms_m" to listOf("Regular", "Musclebound"),
            "arms_f" to listOf("Short sleeves", "Muscly", "Bare arms"),
            "hands_m" to listOf("Bare arms"),
            "hands_f" to listOf("Bare arms"),
            "legs_m" to listOf("Shorts", "Torn trousers", "Ragged breeches"),
            "legs_f" to listOf("Shorts", "Short skirt", "Skirt", "Layered skirt"),
        )

    val PLAIN_SKIN_NAMES =
        listOf(
            "Porcelain", "Fair", "Peach", "Warm tan", "Tan", "Honey",
            "Bronze", "Chestnut", "Umber", "Olive brown", "Espresso", "Ebony",
        )

    class State(
        var female: Boolean,
        val looks: IntArray,
        val colours: IntArray,
        val firstLogin: Boolean,
        val origin: Tile,
        var displayMode: DisplayMode,
    ) {
        var part = PART_SKIN
        var memberTab = false
        var legendaryLook = -1
        var yaw = 0
        var random = false

        /** He just clicked Save with something he may not keep: the status line says so once. */
        var refused = false

        /** INTRO-NIEUW/45: the last free skin he clicked here (-1 = none) and the skin he had when it opened */
        var lastFreeSkin = -1
        val ownSkin = colours.getOrElse(CharacterCreatorRules.SKIN_COLOUR) { -1 }

        /** per list key: the row shown yellow + radio on (client state since the window opened) */
        val highlighted = HashMap<String, Int>()
        val shownColour = HashMap<String, Int>()

        /**
         * CHARCUST-TERUGKNOP-1812 (eigenaar 18-12: 'niet echt een knop om terug te gaan naar de kleuren'): every change pushes the
         * look it replaces; Undo steps back, down to the look he had before the window opened (opening starts random).
         */
        val history = ArrayDeque<Snapshot>()

        /** He changed his own character himself (not just the random look it opens with). */
        var touched = false

        /** The battle pet beside him (owner 2026-12-29), and whether the window now shows that pet; its colours per [PetColours.Part]. */
        var pet: String? = null
        var petMode = false
        var petPart = PetColours.Part.SKIN
        var petColours = IntArray(PetColours.Part.values().size) { PetColours.ORIGINAL }
        var petTouched = false
        val petHistory = ArrayDeque<IntArray>()
    }

    class Snapshot(val female: Boolean, val looks: IntArray, val colours: IntArray, val legendaryLook: Int)

    const val UNDO_STEPS = 50

    fun remember(s: State) {
        s.history.addLast(Snapshot(s.female, s.looks.copyOf(), s.colours.copyOf(), s.legendaryLook))
        while (s.history.size > UNDO_STEPS) s.history.removeFirst()
        s.touched = true
    }

    /** Back to the look before the last change; false when there is nothing left to undo. */
    fun undo(s: State): Boolean {
        val last = s.history.removeLastOrNull() ?: return false
        s.female = last.female
        last.looks.copyInto(s.looks)
        last.colours.copyInto(s.colours)
        s.legendaryLook = last.legendaryLook
        s.random = false
        return true
    }

    fun undo(player: Player) {
        val s = state(player) ?: return
        if (s.petMode) {
            val last = s.petHistory.removeLastOrNull()
            if (last == null) player.message("There is nothing to undo.") else s.petColours = last
            refreshAll(player, s)
            return
        }
        if (!undo(s)) {
            player.message("There is nothing to undo.")
            return
        }
        refreshAll(player, s)
    }

    val STATE = AttributeKey<State>()
    val POSITION_CHECK = TimerKey()

    fun state(player: Player): State? = player.attr[STATE]

    fun isOpen(player: Player): Boolean = player.attr[STATE] != null

    // ------------------------------------------------------------------ tables (cache enums)

    private fun enumDef(player: Player, id: Int) = player.world.definitions.get(EnumDef::class.java, id)

    /** The twelve plain skins, Periwinkle, Bubblegum and Goblin. */
    fun freeSkins(player: Player): IntArray = plainSkins(player) + freeExtras.toIntArray()

    private fun plainSkins(player: Player): IntArray = enumDef(player, MAGE_SKIN_ENUM).let { mage -> IntArray(12) { mage.getInt(it) } }

    val freeExtras: List<Int> =
        SkinColours.indicesOf(SkinColours.Tier.FREE).filter { it >= SkinColours.FIRST_EXTRA }.sortedBy { it == SkinColours.GOBLIN }

    /**
     * The click areas of the window in the order of its components (the order the client counts in): twelve plain skins, Periwinkle and
     * Bubblegum, ten Special ones, 22-27 (Goblin stayed on its own component when it became free), then the six Special ones of 1-1-2027.
     */
    fun windowSkins(player: Player): List<Int> =
        plainSkins(player).toList() + freeExtras.filter { it !in SkinColours.UNLOCK_BITS } + memberSkins.take(Ui.SKIN_MEMBER_CLICK.size) +
            SkinColours.UNLOCK_BITS + memberSkins.drop(Ui.SKIN_MEMBER_CLICK.size)

    val memberSkins: List<Int> get() = SkinColours.indicesOf(SkinColours.Tier.MEMBER)
    val unlockSkins: List<Int> get() = SkinColours.indicesOf(SkinColours.Tier.UNLOCK)

    fun skinName(
        player: Player,
        index: Int,
    ): String {
        SkinColours.byIndex(index)?.let { return it.name }
        val pos = freeSkins(player).indexOf(index)
        return PLAIN_SKIN_NAMES.getOrNull(pos) ?: "Skin ${index + 1}"
    }

    fun colourValues(
        player: Player,
        part: String,
    ): IntArray {
        val e = enumDef(player, when (part) { "hair" -> HAIR_COLOUR_ENUM; "legs" -> LEGS_COLOUR_ENUM; else -> TOP_COLOUR_ENUM })
        return IntArray(16) { e.getInt(colourKey(part, it)) }
    }

    /**
     * INTRO-NIEUW/35 (11-12, kleurcheck): the 16 swatches of the design are NOT keys 0-15 of the colour enums. Hair = enum 2345
     * keys 0-15 (the hairdresser grid), but the top/legs rows were taken from the Thessalia grid further down enum 3282/3284
     * (228 keys): top = keys 164-179 (greys/purples), legs = keys 180-195 (browns/greys). Keys 0-15 are all reds: a player who
     * picked a grey swatch got a red top. Measured: palette_match.py (GraphicsDefaults recol_d per key vs the swatch pixels,
     * every swatch distance <= 3).
     */
    val COLOUR_FIRST_KEY = mapOf("hair" to 0, "top" to 164, "legs" to 180)

    fun colourKey(
        set: String,
        index: Int,
    ): Int = (COLOUR_FIRST_KEY[set] ?: 0) + index

    /** look slot (Appearance.looks), colour slot and colour set of a part */
    fun lookSlot(part: Int) =
        when (part) {
            PART_HAIR -> 0
            PART_BEARD -> 1
            PART_TOP -> 2
            PART_ARMS -> 3
            PART_HANDS -> 4
            PART_LEGS -> 5
            else -> -1
        }

    fun colourSet(part: Int) =
        when (part) {
            PART_HAIR, PART_BEARD -> "hair"
            PART_LEGS -> "legs"
            PART_TOP, PART_ARMS, PART_HANDS -> "top"
            else -> null
        }

    fun colourSlot(set: String) =
        when (set) {
            "hair" -> CharacterCreatorRules.HAIR_COLOUR
            "legs" -> CharacterCreatorRules.LEGS_COLOUR
            else -> CharacterCreatorRules.TOP_COLOUR
        }

    fun listKey(
        part: Int,
        female: Boolean,
    ): String? {
        val g = if (female) "f" else "m"
        return when (part) {
            PART_HAIR -> "hair_$g"
            PART_BEARD -> if (female) null else "beard_m"
            PART_TOP -> "top_$g"
            PART_ARMS -> "arms_$g"
            PART_HANDS -> "hands_$g"
            PART_LEGS -> "legs_$g"
            else -> null
        }
    }

    fun styleList(key: String) = Ui.LISTS.first { it.key == key }

    /** kit (identity kit id) of row [row] of list [list] */
    fun kitOf(
        player: Player,
        list: Ui.StyleList,
        row: Int,
    ): Int {
        val e = enumDef(player, list.kitEnum)
        return if (list.key.startsWith("hair")) {
            player.world.definitions.get(StructDef::class.java, e.getInt(row)).getInt(788)
        } else {
            e.getInt(row)
        }
    }

    fun rowOf(
        player: Player,
        list: Ui.StyleList,
        kit: Int,
    ): Int = list.names.indices.firstOrNull { kitOf(player, list, it) == kit } ?: -1

    // ------------------------------------------------------------------ open / close

    /**
     * Opens the creator with a random look in short clothes, on a new account ([firstLogin]) and later.
     * Nothing is saved until Enter 78 Deadman.
     */
    fun open(
        player: Player,
        firstLogin: Boolean,
    ) {
        closeWithoutSaving(player)
        val a = player.appearance
        val state =
            State(a.gender == Gender.FEMALE, a.looks.copyOf(), a.colors.copyOf(), firstLogin, player.tile, player.interfaces.displayMode)
        LegendaryLooks.lookOf(a.looks, state.female)?.let { look ->
            // wearing a Legendary Look: the creator edits his plain kits underneath - fall back to the defaults
            state.legendaryLook = look.index
            val base = if (state.female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT
            base.looks.copyInto(state.looks)
        }
        player.attr[STATE] = state
        // INTRO-NIEUW/61 (eigenaar 12-12): opening later starts random too; the X keeps the player's real look.
        randomise(player, state, refresh = false)
        state.touched = false
        if (!firstLogin) findPet(player, state)
        mount(player, state)
        player.timers[POSITION_CHECK] = 1
    }

    private fun mount(player: Player, state: State) {
        player.openInterface(Ui.INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.write(IfSetPlayerModelSelfMessage(hash(Ui.DOLL)))
        player.setComponentAnim(Ui.INTERFACE, Ui.DOLL, READY_ANIM)
        sendCamera(player, state)
        refreshAll(player, state)
    }

    /**
     * Opening later (blok (I), punt 25-27): Account Management 'Character customization', the Makeover Mage and Thessalia
     * all open this same window with his current look, free. INTRO-NIEUW/32 (besluit eigenaar 11-12): only in a Deadman
     * safe zone (guarded city, POH, ...) and never in a fight.
     */
    // INTRO-NIEUW/44 (T4 11-12): NOT GuardedZones.contains - that also counts the ToA/CoX raid tiles, Pest Control games and the
    // Mimic as 'safe' (no PvP there), but npcs keep hitting while this window covers the whole screen. Only places where
    // nothing fights you: a guarded city, the player's house, Death's Office, the AFK basement and the raid gathering lobbies.
    fun laterAllowedAt(tile: Tile): Boolean =
        gg.rsmod.plugins.content.mechanics.pvp.GuardedZones.zoneAt(tile) != null ||
            gg.rsmod.plugins.content.areas.poh.PlayerHouse.isSafeTile(tile) ||
            gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea.inOffice(tile) ||
            gg.rsmod.plugins.content.newplayer.AfkArea.contains(tile) ||
            gg.rsmod.plugins.content.activity.cox.CoxRaids.inLobby(tile) ||
            gg.rsmod.plugins.content.activity.toa.ToaMap.inLobby(tile)

    fun openLater(player: Player): Boolean {
        if (isOpen(player)) return false
        // INTRO-NIEUW/32 (besluit eigenaar 11-12): later alleen in een Deadman-safezone (guarded city), nooit midden in een gevecht.
        if (!laterAllowedAt(player.tile)) {
            player.message("You can only change your look in a safe zone.")
            return false
        }
        if (player.timers.has(ACTIVE_COMBAT_TIMER)) {
            player.message("You can't change your look during a fight.")
            return false
        }
        open(player, firstLogin = false)
        return true
    }

    /** Leaves without Play! (logout, disconnect, death...): nothing was saved, the real look comes back. */
    fun discard(player: Player) {
        if (player.attr[STATE] == null) return
        player.attr.remove(STATE)
        player.timers.remove(POSITION_CHECK)
        player.creatorPreview = null
        player.addBlock(UpdateBlockType.APPEARANCE)
    }

    /**
     * INTRO-NIEUW/43 (T4 11-12): dying with the window open - it stayed over the whole screen after the death (only logout
     * discarded), the try-on preview with it, and his next click pressed Play!. Now: nothing saved, the game screen back.
     * A first-login creator (CREATOR_PENDING) simply opens again at the next login.
     */
    fun closeWithoutSaving(player: Player) {
        if (!isOpen(player)) return
        discard(player)
        if (player.isInterfaceVisible(Ui.INTERFACE)) player.closeInterface(Ui.INTERFACE)
    }

    /** The X of the window. A new player first has to confirm a look: there is no earlier look to go back to (INTRO-NIEUW/60). */
    fun clickExit(player: Player) {
        val state = state(player) ?: return
        if (state.firstLogin) {
            player.message("Click 'Enter 78 Deadman' to confirm your character and start playing.")
        } else {
            closeWithoutSaving(player)
        }
    }

    /** The Store button in the title bar opens the store page of the website (owner 2026-12-26); this window stays open. */
    fun openStore(player: Player) {
        if (!isOpen(player)) return
        AccountManagement.link(player, "Store", AccountManagement.STORE)
        ClientHud.send(player, "openstore")
    }

    fun onClosed(player: Player) {
        val state = state(player) ?: return
        // A mode switch clears the old modal before its new destination is available.
        // On first login, only Play, death, a teleport or logout may end the session.
        if (!state.firstLogin && state.displayMode == player.interfaces.displayMode) discard(player)
    }

    fun checkPosition(player: Player) {
        val state = state(player) ?: return
        if (player.tile != state.origin) {
            closeWithoutSaving(player)
            return
        }
        val mode = player.interfaces.displayMode
        if (state.displayMode != mode || state.firstLogin && !player.isInterfaceVisible(Ui.INTERFACE)) {
            state.displayMode = mode
            state.highlighted.clear()
            state.shownColour.clear()
            mount(player, state)
        }
        if (!state.firstLogin && PetColours.following(player) != state.pet) {
            findPet(player, state)
            if (!state.petMode) showCharacter(player, state)
            refreshAll(player, state)
        }
        player.timers[POSITION_CHECK] = 1
    }

    // ------------------------------------------------------------------ the battle pet (owner 2026-12-29)

    /** The pet that follows him now, with the colours he saved for it; another pet (or none) ends what he was choosing for the last one. */
    private fun findPet(
        player: Player,
        s: State,
    ) {
        s.pet = PetColours.following(player)
        s.petHistory.clear()
        s.petTouched = false
        val pet = s.pet
        if (pet == null) {
            s.petMode = false
            return
        }
        s.petColours = PetColours.choices(player, pet)
        val parts = PetColours.look(pet)!!.parts
        if (s.petPart !in parts) s.petPart = parts.keys.first()
    }

    /**
     * The Battle pet button. The window opens with a random look on the character: who comes for his pet only, keeps the look he has, also when he
     * presses Save.
     */
    fun selectPet(player: Player) {
        val s = state(player) ?: return
        if (s.pet == null || s.petMode) return
        if (!s.touched) while (undo(s)) Unit
        s.petMode = true
        s.memberTab = false
        s.petPart = PetColours.look(s.pet!!)!!.parts.keys.first()
        player.setComponentAnim(Ui.INTERFACE, Ui.DOLL, NO_ANIM)
        refreshAll(player, s)
    }

    private fun showCharacter(
        player: Player,
        s: State,
    ) {
        s.petMode = false
        player.setComponentAnim(Ui.INTERFACE, Ui.DOLL, READY_ANIM)
    }

    /** From the pet back to his own character; under Skin the other tab, Colours or Looks (owner 1-1-2027). */
    fun backToColours(player: Player) {
        val s = state(player) ?: return
        if (!s.petMode && s.part == PART_SKIN) {
            s.memberTab = !s.memberTab
            refreshAll(player, s)
            return
        }
        if (s.petMode) showCharacter(player, s)
        selectPart(player, PART_SKIN)
    }

    fun selectPetColour(
        player: Player,
        choice: Int,
    ) {
        val s = state(player) ?: return
        if (!s.petMode) return
        if (choice != PetColours.ORIGINAL && PetColours.colour(choice) == null || choice >= PetColours.HAIR_FIRST && s.petPart == PetColours.Part.SKIN) return
        if (s.petColours[s.petPart.ordinal] == choice) return
        rememberPet(s)
        s.petColours[s.petPart.ordinal] = choice
        refreshAll(player, s)
    }

    private fun rememberPet(s: State) {
        s.petHistory.addLast(s.petColours.copyOf())
        while (s.petHistory.size > UNDO_STEPS) s.petHistory.removeFirst()
        s.petTouched = true
    }

    /** Randomise for the pet: every part another colour, only colours he may keep. */
    private fun randomisePet(
        player: Player,
        s: State,
    ) {
        val rights = CharacterCreatorRules.rights(player)
        val skins = CharacterCreatorRules.randomSkins(freeSkins(player).toList(), rights)
        val hairs = PetColours.HAIR_COLOURS.indices.map { PetColours.HAIR_FIRST + it } + skins.filter { it >= SkinColours.FIRST_EXTRA }
        rememberPet(s)
        PetColours.look(s.pet!!)!!.parts.keys.forEach { part ->
            s.petColours[part.ordinal] = (if (part == PetColours.Part.SKIN) skins else hairs).filter { it != s.petColours[part.ordinal] }.random()
        }
        refreshAll(player, s)
    }

    /** Save for the pet; [refusal] has already stopped a colour he may not use. */
    private fun savePet(
        player: Player,
        s: State,
    ) {
        val pet = s.pet ?: return
        if (!s.petTouched) return
        PetColours.save(player, pet, s.petColours.copyOf())
    }

    // ------------------------------------------------------------------ no top, no trousers (owner 2026-12-29)

    /** The first row of Top ("No top") and Legs ("No trousers"). */
    fun selectBare(player: Player) {
        val s = state(player) ?: return
        if (s.petMode || s.part != PART_TOP && s.part != PART_LEGS || isBare(s, s.part)) return
        remember(s)
        if (s.part == PART_TOP) bareTop(player, s) else s.looks[lookSlot(PART_LEGS)] = BareKits.legs(s.female)
        s.legendaryLook = -1
        s.random = false
        refreshAll(player, s)
    }

    private fun bareTop(
        player: Player,
        s: State,
    ) {
        s.looks[lookSlot(PART_TOP)] = BareKits.top(s.female)
        s.looks[lookSlot(PART_ARMS)] = BareKits.arms(s.female)
        val hands = styleList(listKey(PART_HANDS, s.female)!!)
        s.looks[lookSlot(PART_HANDS)] = kitOf(player, hands, hands.names.indexOf("Bare arms").coerceAtLeast(0))
    }

    fun isBare(
        s: State,
        part: Int,
    ): Boolean =
        when (part) {
            PART_TOP -> BareKits.isTop(s.looks[2])
            PART_LEGS -> BareKits.isLegs(s.looks[5])
            else -> false
        }

    /** Arms and Hands have nothing to choose: the top has sleeves of its own, or there is no top. */
    private fun fixedArms(s: State): Boolean = fullBodyStyle(s.looks[2], gender(s)) || BareKits.isTop(s.looks[2])

    private fun hash(component: Int) = (Ui.INTERFACE shl 16) or component

    // ------------------------------------------------------------------ actions

    fun selectPart(
        player: Player,
        part: Int,
    ) {
        val s = state(player) ?: return
        if (s.petMode) {
            // Skin, Hair and Beard are now those of the pet; the rest of the list is greyed out
            val wanted = PetColours.Part.values().getOrNull(part) ?: return
            if (wanted !in PetColours.look(s.pet!!)!!.parts) return
            s.petPart = wanted
            refreshAll(player, s)
            return
        }
        s.part = part
        s.memberTab = false
        s.random = false
        refreshAll(player, s)
    }

    fun selectGender(
        player: Player,
        female: Boolean,
    ) {
        val s = state(player) ?: return
        if (s.petMode || s.female == female) return
        val bareTop = isBare(s, PART_TOP)
        val bareLegs = isBare(s, PART_LEGS)
        remember(s)
        // keep every list position (clamped), like the makeover mage keeps the clothing close (swapLook)
        val rows = IntArray(7) { -1 }
        for (part in PART_HAIR..PART_LEGS) {
            val key = listKey(part, s.female) ?: continue
            rows[lookSlot(part)] = rowOf(player, styleList(key), s.looks[lookSlot(part)])
        }
        s.female = female
        val base = if (female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT
        base.looks.copyInto(s.looks)
        for (part in PART_HAIR..PART_LEGS) {
            val key = listKey(part, female) ?: continue
            val list = styleList(key)
            val row = rows[lookSlot(part)]
            if (row >= 0) s.looks[lookSlot(part)] = kitOf(player, list, row.coerceAtMost(list.names.size - 1))
        }
        fixSleeves(player, s)
        if (bareTop) bareTop(player, s)
        if (bareLegs) s.looks[lookSlot(PART_LEGS)] = BareKits.legs(female)
        s.random = false
        refreshAll(player, s)
    }

    fun selectRow(
        player: Player,
        key: String,
        row: Int,
    ) {
        val s = state(player) ?: return
        if (s.petMode) return
        val part = (PART_HAIR..PART_LEGS).firstOrNull { listKey(it, s.female) == key } ?: return
        val list = styleList(key)
        if (row !in list.names.indices) return
        if ((part == PART_ARMS || part == PART_HANDS) && fixedArms(s)) return
        remember(s)
        s.looks[lookSlot(part)] = kitOf(player, list, row)
        if (part == PART_TOP) fixSleeves(player, s)
        s.legendaryLook = -1
        s.random = false
        refreshAll(player, s)
    }

    fun selectColour(
        player: Player,
        set: String,
        index: Int,
    ) {
        val s = state(player) ?: return
        if (index !in 0 until 16) return
        if (s.petMode) {
            if (set == "hair") selectPetColour(player, PetColours.HAIR_FIRST + index)
            return
        }
        remember(s)
        s.colours[colourSlot(set)] = colourValues(player, set)[index]
        s.legendaryLook = -1
        s.random = false
        refreshAll(player, s)
    }

    fun selectSkin(
        player: Player,
        index: Int,
    ) {
        val s = state(player) ?: return
        if (SkinColours.tierOf(index) == null || SkinColours.tierOf(index) == SkinColours.Tier.CANDIDATE) return
        if (s.petMode) return selectPetColour(player, index)
        remember(s)
        s.colours[CharacterCreatorRules.SKIN_COLOUR] = index
        if (CharacterCreatorRules.skinAllowed(index, CharacterCreatorRules.Rights(member = false, legendary = false, unlockedMask = 0))) {
            s.lastFreeSkin = index
        }
        // INTRO-NIEUW/34 (11-12, ontwerpscherm 6): a skin click shows that skin - the Legendary Look goes off, like a row or
        // colour click (it stayed on: Bubblegum was picked but the doll kept Toxic Ankou)
        s.legendaryLook = -1
        s.random = false
        refreshAll(player, s)
    }

    fun selectLook(
        player: Player,
        look: Int,
    ) {
        val s = state(player) ?: return
        if (look !in LegendaryLooks.LOOKS.indices) return
        remember(s)
        s.legendaryLook = if (s.legendaryLook == look) -1 else look
        s.random = false
        refreshAll(player, s)
    }

    /** A random look out of [skins] and (1 in 5) [looks]: in the window only what this player may really keep. */
    fun randomise(
        player: Player,
        s: State = state(player)!!,
        skins: List<Int> = CharacterCreatorRules.randomSkins(freeSkins(player).toList(), CharacterCreatorRules.rights(player)),
        looks: List<Int> = CharacterCreatorRules.randomLooks(CharacterCreatorRules.rights(player)),
        refresh: Boolean = true,
    ) {
        if (s.petMode) return randomisePet(player, s)
        val rnd = java.util.concurrent.ThreadLocalRandom.current()
        remember(s)
        val oldLook = s.legendaryLook
        val oldSkin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        s.female = rnd.nextBoolean()
        val base = if (s.female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT
        base.looks.copyInto(s.looks)
        for (part in PART_HAIR..PART_LEGS) {
            if ((part == PART_ARMS || part == PART_HANDS) && fullBodyStyle(s.looks[2], gender(s))) continue
            val key = listKey(part, s.female) ?: continue
            val list = styleList(key)
            val row = START_STYLES[key]?.let { list.names.indexOf(it.random()) } ?: rnd.nextInt(list.names.size)
            s.looks[lookSlot(part)] = kitOf(player, list, row)
        }
        fixSleeves(player, s)
        for (set in listOf("hair", "top", "legs")) s.colours[colourSlot(set)] = colourValues(player, set).random()
        s.colours[CharacterCreatorRules.SKIN_COLOUR] = skins.filter { it != oldSkin }.random()
        s.legendaryLook = if (rnd.nextInt(5) == 0) looks.filter { it != oldLook }.randomOrNull() ?: -1 else -1
        // A random avatar replaces the whole draft. Show its skin or Ankou selection even if the previous part had no options for this gender.
        s.part = PART_SKIN
        s.memberTab = s.legendaryLook >= 0
        s.random = true
        if (player.attr[STATE] === s && refresh) refreshAll(player, s)
    }

    /**
     * INTRO-NIEUW/45 (T4 11-12, keuze agent - eigenaar nakijken): a tried skin he may not keep fell back to colour 0 ('Skin 4')
     * - the design says Skin 1, and a player who had picked Skin 8 (or opened later with his own skin) lost it. Now: his last
     * clicked free skin in this window, else (opened later) the skin he had, else Skin 1 (first of the free row).
     */
    fun fallbackSkin(
        player: Player,
        s: State,
        rights: CharacterCreatorRules.Rights,
    ): Int {
        if (s.lastFreeSkin >= 0) return s.lastFreeSkin
        val own = s.ownSkin
        if (!s.firstLogin && own >= 0 && CharacterCreatorRules.skinAllowed(own, rights)) return own
        return freeSkins(player).firstOrNull() ?: CharacterCreatorRules.FREE_FALLBACK_SKIN
    }

    /**
     * CUSTOMIZER-PREMIUM-SAVE (owner 31-12 'kan dan saven met premium kleur dan pakt ie em niet maar dan is de customizer weg'): why this
     * look can't be saved (a member colour, a locked colour or a Legendary Look he may only try on), or null when everything is his.
     * The window then stays open with all he chose, instead of closing with another colour than he picked.
     */
    private fun refusal(
        player: Player,
        s: State,
        rights: CharacterCreatorRules.Rights,
        result: CharacterCreatorRules.Result,
    ): String? {
        if (!result.keptLook) return "${LegendaryLooks.LOOKS[s.legendaryLook].name} is ${CharacterCreatorRules.lookBlockReason(s.legendaryLook, rights) ?: "for 78 Legendary Members"}"
        if (!result.keptSkin) return colourRefusal(player, s.colours[CharacterCreatorRules.SKIN_COLOUR])
        val part = refusedPetPart(player, s, rights) ?: return null
        return "${colourRefusal(player, s.petColours[part.ordinal])} (the ${part.label} of ${s.pet})"
    }

    private fun isSpecial(colour: Int) = SkinColours.tierOf(colour) == SkinColours.Tier.MEMBER

    /** The refused colour of his pet is one of the website, not one of the game. */
    private fun petWantsSpecial(
        player: Player,
        s: State,
        rights: CharacterCreatorRules.Rights,
    ): Boolean = refusedPetPart(player, s, rights)?.let { isSpecial(s.petColours[it.ordinal]) } == true

    private fun refusedPetPart(
        player: Player,
        s: State,
        rights: CharacterCreatorRules.Rights,
    ): PetColours.Part? {
        val before = PetColours.choices(player, s.pet?.takeIf { s.petTouched } ?: return null)
        return PetColours.Part.values().firstOrNull { s.petColours[it.ordinal] != before[it.ordinal] && !PetColours.allowed(it, s.petColours[it.ordinal], rights) }
    }

    private fun colourRefusal(
        player: Player,
        colour: Int,
    ): String = "${skinName(player, colour)} " + if (SkinColours.tierOf(colour) == SkinColours.Tier.UNLOCK) "is unlocked in game" else "is a 78 Member colour"

    /** Play!: only a look he may keep ([refusal]); saves it, closes, and (first login) hands over to Death's Delegate. */
    fun play(player: Player): CharacterCreatorRules.Result? {
        val s = state(player) ?: return null
        if (player.tile != s.origin) {
            closeWithoutSaving(player)
            return null
        }
        val rights = CharacterCreatorRules.rights(player)
        val result =
            CharacterCreatorRules.finalize(
                CharacterCreatorRules.Choice(s.female, s.looks.copyOf(), s.colours.copyOf(), s.legendaryLook),
                rights,
                fallbackSkin(player, s, rights),
            )
        refusal(player, s, rights, result)?.let { why ->
            if (!result.keptLook || !result.keptSkin && isSpecial(s.colours[CharacterCreatorRules.SKIN_COLOUR]) || result.keptSkin && petWantsSpecial(player, s, rights)) {
                openStore(player) // the button said "Get it" (owner 1-1-2027)
            }
            player.message("$why: choose something else and click '${CharacterCreatorRules.playText(s.firstLogin)}' again.")
            s.refused = true
            refreshAll(player, s)
            s.refused = false
            return null
        }
        savePet(player, s)
        discard(player)
        val renderAnim = player.appearance.renderAnim
        player.appearance = Appearance(result.looks, result.colours, gender(s)).also { it.renderAnim = renderAnim }
        player.addBlock(UpdateBlockType.APPEARANCE)
        player.closeInterface(Ui.INTERFACE)
        return result
    }

    private fun gender(s: State) = if (s.female) Gender.FEMALE else Gender.MALE

    /** a full-body top brings its own arms and wrists (Thessalia 729:12 / MakeoverExt.lookupStyle); otherwise the defaults */
    private fun fixSleeves(
        player: Player,
        s: State,
    ) {
        val top = s.looks[2]
        if (fullBodyStyle(top, gender(s))) {
            var arms = -1
            var wrists = -1
            lookupStyle(top, player.world) {
                arms = it.getInt(armParam).let { a -> if (a == -1) it.getInt(topParam) else a }
                wrists = it.getInt(wristParam)
            }
            if (arms >= 0) s.looks[3] = arms
            if (wrists >= 0) s.looks[4] = wrists
        } else if (fullBodyStyle(s.looks[3], gender(s)) || s.looks[3] < 0 || s.looks[3] == BareKits.arms(s.female)) {
            s.looks[3] = if (s.female) 61 else 26
            s.looks[4] = if (s.female) 68 else 34
        }
    }

    // ------------------------------------------------------------------ drawing

    fun preview(s: State): Appearance {
        val looks = if (s.legendaryLook >= 0) LegendaryLooks.looksFor(s.legendaryLook, s.female) else s.looks.copyOf()
        return Appearance(looks, s.colours.copyOf(), gender(s))
    }

    private fun sendCamera(
        player: Player,
        s: State,
    ) = player.write(IfSetAngleMessage(hash = hash(Ui.DOLL), zoom = dollZoom, xan = dollPitch, yan = s.yaw))

    private fun hide(
        player: Player,
        component: Int,
        hidden: Boolean,
    ) = player.setComponentHidden(interfaceId = Ui.INTERFACE, component = component, hidden = hidden)

    private fun text(
        player: Player,
        component: Int,
        text: String,
    ) = player.setComponentText(interfaceId = Ui.INTERFACE, component = component, text = text)

    private fun col(
        colour: String,
        s: String,
    ) = if (s.isEmpty()) "" else "<col=$colour>$s</col>"

    fun refreshAll(
        player: Player,
        s: State,
    ) {
        player.creatorPreview = preview(s)
        player.addBlock(UpdateBlockType.APPEARANCE)
        tellWindow(player, s)
        // parts
        Ui.PARTS.indices.forEach { i ->
            val selected = i == s.part && !s.petMode
            hide(player, Ui.PART_ON[i], !selected)
            hide(player, Ui.PART_OFF[i], selected)
            text(player, Ui.PART_TEXT[i], col(NORMAL_TEXT, Ui.PARTS[i]))
        }
        hide(player, Ui.RADIO_MALE_ON, s.female)
        hide(player, Ui.RADIO_MALE_OFF, !s.female)
        hide(player, Ui.RADIO_FEMALE_ON, !s.female)
        hide(player, Ui.RADIO_FEMALE_OFF, s.female)
        val petHair = s.petMode && s.petPart != PetColours.Part.SKIN
        val skinPanel = s.part == PART_SKIN || s.petMode
        hide(player, Ui.APPEARANCE_TAB_MARKER, s.memberTab)
        hide(player, Ui.MEMBER_TAB_MARKER, !s.memberTab)
        hide(player, Ui.PANEL_SKIN, s.memberTab || !skinPanel)
        hide(player, Ui.PANEL_LIST, s.memberTab || skinPanel && !petHair)
        // Under hair and beard of a pet the sixteen hair colours take the place of the twelve plain skins; the three others stay.
        Ui.SKIN_FREE_CLICK.forEachIndexed { i, click -> hide(player, click, petHair && i < 12) }
        if (petHair) {
            Ui.LISTS.forEach { hide(player, it.layer, true) }
            Ui.COLOURS.forEach { (set, colours) -> hide(player, colours.layer, set != "hair") }
        }
        val petParts = s.pet?.takeIf { s.petMode }?.let { PetColours.look(it)?.parts?.keys }.orEmpty()
        Ui.PART_CLICK.forEachIndexed { i, click -> hide(player, click, s.petMode && PetColours.Part.values().getOrNull(i) !in petParts) }
        hide(player, Ui.CLICK_GENDER_MALE, s.petMode)
        hide(player, Ui.CLICK_GENDER_FEMALE, s.petMode)
        hide(player, Ui.CLICK_BARE, !s.petMode && s.part != PART_TOP && s.part != PART_LEGS)
        hide(player, Ui.CLICK_COLOURS, !s.petMode && s.part != PART_SKIN)
        hide(player, Ui.CLICK_PART_PET, s.pet == null)
        hide(player, Ui.PANEL_LOOKS, !s.memberTab)
        when {
            s.memberTab -> drawMemberLooks(player, s)
            skinPanel -> drawSkin(player, s)
            else -> drawList(player, s)
        }
        drawPlay(player, s)
        text(player, Ui.UNDO_TEXT, col(if (if (s.petMode) s.petHistory.isEmpty() else s.history.isEmpty()) UNDO_EMPTY else NORMAL_TEXT, "Undo"))
    }

    /**
     * What the components can not say: whether top or trousers are off, and the battle pet - its npc, whether the window shows it, the part, which parts it has
     * (bits), the chosen colour as the client counts them ([windowSkins], 100 + hair colour; -1 its own) and, apart, the colours on the model. At the end his
     * right to the Looks, the Look he tries on (-1 = none) and the chosen skin, counted like the colour of the pet.
     */
    private fun tellWindow(
        player: Player,
        s: State,
    ) {
        val pet = s.pet
        val npc = if (pet == null) null else Pets.current(player)
        val parts = pet?.let { PetColours.look(it)?.parts?.keys }.orEmpty().sumOf { 1 shl it.ordinal }
        val choice = s.petColours[s.petPart.ordinal]
        val shown = if (choice >= PetColours.HAIR_FIRST) choice else windowSkins(player).indexOf(choice)
        ClientHud.send(
            player,
            "creator|${if (!s.petMode && isBare(s, s.part)) 1 else 0}|${if (npc == null) "" else pet}|${npc?.id ?: -1}|${if (s.petMode) 1 else 0}|${s.petPart.ordinal}|$parts|$shown|" +
                "${pet?.let { PetColours.look(it)?.parts?.get(s.petPart)?.words?.first() } ?: 0}|" +
                PetColours.Part.values().joinToString("|") { part ->
                    pet?.let { PetColours.look(it)?.parts?.get(part) }?.let { it.words.joinToString(",") + if (it.below > 0) "@${it.below}" else "" }.orEmpty()
                } + "|${if (CharacterCreatorRules.rights(player).legendary) 1 else 0}|${s.legendaryLook}|${windowSkins(player).indexOf(s.colours[CharacterCreatorRules.SKIN_COLOUR])}",
        )
        if (npc != null) {
            // His face on the button too: what he wears, or what is being tried on.
            val worn = if (s.petMode || s.petTouched) PetColours.changes(pet!!, s.petColours) else PetColours.worn(player, pet!!)
            ClientHud.send(player, "creatorcol|" + worn.joinToString(";") { "${it.source}:${it.target}:${it.beardBelow}" })
        }
    }

    /** A new player enters the game with this button; everybody else only saves a look (owner 2026-12-26). */
    private fun drawPlay(
        player: Player,
        s: State,
    ) {
        hide(player, Ui.PLAY_SINGLE, false)
        hide(player, Ui.PLAY_LINE_1, true)
        hide(player, Ui.PLAY_LINE_2, true)
        text(player, Ui.PLAY_SINGLE, CharacterCreatorRules.playText(s.firstLogin))
    }

    private fun listStatus(
        player: Player,
        name: String,
        status: String,
    ) {
        text(player, Ui.LIST_SEL_1, col(NORMAL_TEXT, name))
        text(player, Ui.LIST_SEL_2, col(NORMAL_TEXT, status))
    }

    private fun drawSkin(
        player: Player,
        s: State,
    ) {
        val skin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        val selectedSkin = skin.takeIf { s.legendaryLook < 0 && !s.petMode }
        val skins = windowSkins(player)
        Ui.SKIN_FREE_ON.forEachIndexed { i, on ->
            hide(player, on, skins[i] != selectedSkin)
            hide(player, Ui.SKIN_FREE_OFF[i], skins[i] == selectedSkin)
        }
        (Ui.SKIN_MEMBER_SEL + Ui.SKIN_UNLOCK_SEL).forEachIndexed { i, mark -> hide(player, mark, skins[Ui.SKIN_FREE_ON.size + i] != selectedSkin) }
        val rights = CharacterCreatorRules.rights(player)
        // The client draws a tick or a lock from these: the (empty) layer of each unlock skin is visible when it is his.
        SkinColours.UNLOCK_BITS.forEach { hide(player, Ui.PODIUM_SKIN.getValue(it), !CharacterCreatorRules.skinAllowed(it, rights)) }
        hide(player, Ui.ICON_LOCK_MEMBER, rights.memberColours)
        text(player, Ui.UNLOCK_COUNT, CharacterCreatorRules.unlockProgress(rights))
        val name = skinName(player, skin)
        when {
            s.refused -> skinStatus(player, if (s.legendaryLook >= 0) LegendaryLooks.LOOKS[s.legendaryLook].name else name, "Not saved, choose another", TRY_ON)
            s.legendaryLook >= 0 -> skinStatus(player, LegendaryLooks.LOOKS[s.legendaryLook].name, "Legendary look", NORMAL_TEXT)
            CharacterCreatorRules.skinAllowed(skin, rights) -> skinStatus(player, name, "Available now", NORMAL_TEXT)
            SkinColours.tierOf(skin) == SkinColours.Tier.MEMBER -> skinStatus(player, name, "78 Member", TRY_ON)
            else -> skinStatus(player, name, "Locked", TRY_ON)
        }
    }

    /** The one status line in its own box: 'Warm tan · Available now' (the middle dot is written by its Latin-1 code). */
    private fun skinStatus(
        player: Player,
        name: String,
        status: String,
        statusColour: String,
    ) = text(player, Ui.SKIN_SEL_1, col(NORMAL_TEXT, "$name \u00B7 ") + col(statusColour, status))

    private fun drawMemberLooks(
        player: Player,
        s: State,
    ) {
        val index = s.legendaryLook
        Ui.LOOK_SEL.forEachIndexed { i, comp -> hide(player, comp, i != index) }
        Ui.LOOK_TEXT.forEachIndexed { i, label ->
            text(player, label, col(if (i == index) SELECTED_TEXT else NORMAL_TEXT, LegendaryLooks.LOOKS[i].tile))
        }
        if (index < 0) {
            text(player, Ui.LOOKS_SEL_1, "Choose a Legendary look")
            text(player, Ui.LOOKS_SEL_2, "")
            return
        }
        val look = LegendaryLooks.LOOKS[index]
        val mine = CharacterCreatorRules.lookAllowed(index, CharacterCreatorRules.rights(player))
        text(player, Ui.LOOKS_SEL_1, col(SELECTED_TEXT, look.name))
        text(player, Ui.LOOKS_SEL_2, col(if (mine) GREEN else TRY_ON,
            when {
                mine -> "Yours with 78 Legendary Member"
                look.candidate -> "Coming soon: try on only"
                else -> "78 Legendary Member: try on"
            }))
    }

    private fun drawList(
        player: Player,
        s: State,
    ) {
        val part = s.part
        val partName = Ui.PARTS[part]
        text(player, Ui.LIST_TITLE, "$partName style")
        val key = listKey(part, s.female)
        Ui.LISTS.forEach { hide(player, it.layer, it.key != key) }
        val set = colourSet(part)!!
        text(player, Ui.LIST_COLOUR_TITLE, "${if (set == "hair") "Hair" else if (set == "legs") "Legs" else "Top"} colour")
        Ui.COLOURS.forEach { (k, c) -> hide(player, c.layer, k != set) }
        val values = colourValues(player, set)
        val ci = values.indexOf(s.colours[colourSlot(set)])
        val c = Ui.COLOURS.getValue(set)
        val before = s.shownColour[set]
        if (before != ci) {
            if (before != null && before >= 0) {
                hide(player, c.on[before], true)
                hide(player, c.off[before], false)
            }
            if (ci >= 0) {
                hide(player, c.on[ci], false)
                hide(player, c.off[ci], true)
            }
            s.shownColour[set] = ci
        }
        if (key == null) {
            listStatus(player, "No beard", "Beards are for male characters")
            return
        }
        val list = styleList(key)
        val row = rowOf(player, list, s.looks[lookSlot(part)])
        val old = s.highlighted[key]
        if (old != row) {
            if (old != null && old >= 0) {
                text(player, list.text[old], list.names[old])
                player.setComponentSprite(Ui.INTERFACE, list.radio[old], Ui.RADIO_OFF)
            }
            if (row >= 0) {
                // the client scrolls the chosen row into view (CharacterCreatorView): it knows how tall its rows are
                text(player, list.text[row], col(SELECTED_TEXT, list.names[row]))
                player.setComponentSprite(Ui.INTERFACE, list.radio[row], Ui.RADIO_ON)
            }
            s.highlighted[key] = row
        }
        val sleeves = (part == PART_ARMS || part == PART_HANDS) && fixedArms(s)
        val note = if (BareKits.isTop(s.looks[2])) "This top is off: bare arms" else "This top has its own sleeves"
        listStatus(player, if (row >= 0) list.names[row] else "-", if (sleeves) note else "Available now")
    }
}
