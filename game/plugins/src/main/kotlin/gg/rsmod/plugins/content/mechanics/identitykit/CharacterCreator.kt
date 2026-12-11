package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.fs.def.StructDef
import gg.rsmod.game.message.impl.IfSetAngleMessage
import gg.rsmod.game.message.impl.IfSetPlayerModelSelfMessage
import gg.rsmod.game.message.impl.IfSetScrollVerticalMessage
import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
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
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.topParam
import gg.rsmod.plugins.api.ext.wristParam
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorUi as Ui

/**
 * INTRO-NIEUW/18-19: the Character Creator v3.1 (GOEDGEKEURDE-ONTWERPEN blok CHARACTER-CREATOR-V31 (A)-(K)), Void-634 pattern
 * (modal/CharacterCreation.kt): every choice lives in a [State] attribute (not saved) and is shown on the player's own model
 * through [Player.creatorPreview] (only his own client sees it); [play] decides what he keeps (CharacterCreatorRules.finalize)
 * and is the only place that changes and saves the appearance. Interface [Ui.INTERFACE] uses the main gameframe modal.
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

    /** doll camera (IF_SETANGLE): measured against the design in the testclient (INTRO-NIEUW logboek) */
    var dollZoom = 710
    var dollPitch = 0
    const val YAW_STEP = 256

    private const val YELLOW = "ffff00"
    private const val GREY = "aaa08c"
    private const val PURPLE = "c878ff"
    private const val ORANGE = "ff981f"
    private const val WHITE = "ffffff"
    private const val GREEN = "78d26e"
    private const val TRY_ON = "ffc878"
    private const val LOOK_HEAD = "d2a0ff"

    class State(
        var female: Boolean,
        val looks: IntArray,
        val colours: IntArray,
        val firstLogin: Boolean,
        val origin: Tile,
        var displayMode: DisplayMode,
    ) {
        var part = PART_SKIN
        var legendaryLook = -1
        var yaw = 0
        var random = false

        /** INTRO-NIEUW/45: the last free skin he clicked here (-1 = none) and the skin he had when it opened */
        var lastFreeSkin = -1
        val ownSkin = colours.getOrElse(CharacterCreatorRules.SKIN_COLOUR) { -1 }

        /** a row click by the player: that row is in view already, the list must not jump under his mouse */
        var clickedRow = false

        /** per list key: the row shown yellow + radio on (client state since the window opened) */
        val highlighted = HashMap<String, Int>()
        val shownColour = HashMap<String, Int>()
    }

    val STATE = AttributeKey<State>()
    val POSITION_CHECK = TimerKey()

    fun state(player: Player): State? = player.attr[STATE]

    fun isOpen(player: Player): Boolean = player.attr[STATE] != null

    // ------------------------------------------------------------------ tables (cache enums)

    private fun enumDef(player: Player, id: Int) = player.world.definitions.get(EnumDef::class.java, id)

    fun freeSkins(player: Player): IntArray {
        val mage = enumDef(player, MAGE_SKIN_ENUM)
        val crazy = SkinColours.indicesOf(SkinColours.Tier.FREE).filter { it >= SkinColours.FIRST_EXTRA }
        return IntArray(12) { mage.getInt(it) } + crazy.toIntArray()
    }

    val memberSkins: List<Int> get() = SkinColours.indicesOf(SkinColours.Tier.MEMBER)
    val unlockSkins: List<Int> get() = SkinColours.indicesOf(SkinColours.Tier.UNLOCK)

    fun skinName(
        player: Player,
        index: Int,
    ): String {
        SkinColours.byIndex(index)?.let { return it.name }
        val pos = freeSkins(player).indexOf(index)
        return "Skin ${if (pos >= 0) pos + 1 else index + 1}"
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
     * Opens the creator. [firstLogin] = a new account (blok (A)/(E)): starts with a random crazy look; otherwise the
     * player's current look (blok (I)/(27)).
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
        if (firstLogin) randomise(player, state, memberSkinStart = true)
        mount(player, state)
        player.timers[POSITION_CHECK] = 1
    }

    private fun mount(player: Player, state: State) {
        player.openInterface(Ui.INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.write(IfSetPlayerModelSelfMessage(hash(Ui.DOLL)))
        player.setComponentAnim(Ui.INTERFACE, Ui.DOLL, READY_ANIM)
        hide(player, Ui.EXIT_TEXT, state.firstLogin)
        hide(player, Ui.CLICK_EXIT, state.firstLogin)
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
            inMakeoverMageHouse(tile) ||
            gg.rsmod.plugins.content.areas.poh.PlayerHouse.isSafeTile(tile) ||
            gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea.inOffice(tile) ||
            gg.rsmod.plugins.content.newplayer.AfkArea.contains(tile) ||
            gg.rsmod.plugins.content.activity.cox.CoxRaids.inLobby(tile) ||
            gg.rsmod.plugins.content.activity.toa.ToaMap.inLobby(tile)

    /** Ground-floor footprint of the house (667 map square 11571), including the east doorway. */
    private fun inMakeoverMageHouse(tile: Tile): Boolean =
        tile.height == 0 &&
            (tile.x in 2914..2919 && tile.z in 3321..3324 ||
                tile.x in 2916..2918 && tile.z in 3318..3320 ||
                tile.x in 2920..2921 && tile.z in 3322..3324 ||
                tile.x == 2922 && tile.z == 3323)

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
        player.timers[POSITION_CHECK] = 1
    }

    private fun hash(component: Int) = (Ui.INTERFACE shl 16) or component

    // ------------------------------------------------------------------ actions

    fun selectPart(
        player: Player,
        part: Int,
    ) {
        val s = state(player) ?: return
        s.part = part
        s.random = false
        refreshAll(player, s)
    }

    fun selectGender(
        player: Player,
        female: Boolean,
    ) {
        val s = state(player) ?: return
        if (s.female == female) return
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
        s.random = false
        refreshAll(player, s)
    }

    fun selectRow(
        player: Player,
        key: String,
        row: Int,
    ) {
        val s = state(player) ?: return
        val part = (PART_HAIR..PART_LEGS).firstOrNull { listKey(it, s.female) == key } ?: return
        val list = styleList(key)
        if (row !in list.names.indices) return
        if ((part == PART_ARMS || part == PART_HANDS) && fullBodyStyle(s.looks[2], gender(s))) return
        s.looks[lookSlot(part)] = kitOf(player, list, row)
        s.clickedRow = true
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
        s.legendaryLook = if (s.legendaryLook == look) -1 else look
        s.random = false
        refreshAll(player, s)
    }

    fun rotate(
        player: Player,
        dir: Int,
    ) {
        val s = state(player) ?: return
        s.yaw = (s.yaw + dir * YAW_STEP) and 0x7FF
        sendCamera(player, s)
    }

    fun randomise(
        player: Player,
        s: State = state(player)!!,
        memberSkinStart: Boolean = false,
    ) {
        val rnd = java.util.concurrent.ThreadLocalRandom.current()
        val oldLook = s.legendaryLook
        val oldSkin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        s.female = rnd.nextBoolean()
        val base = if (s.female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT
        base.looks.copyInto(s.looks)
        for (part in PART_HAIR..PART_LEGS) {
            if ((part == PART_ARMS || part == PART_HANDS) && fullBodyStyle(s.looks[2], gender(s))) continue
            val key = listKey(part, s.female) ?: continue
            val list = styleList(key)
            s.looks[lookSlot(part)] = kitOf(player, list, rnd.nextInt(list.names.size))
        }
        fixSleeves(player, s)
        for (set in listOf("hair", "top", "legs")) s.colours[colourSlot(set)] = colourValues(player, set).random()
        val skins = if (memberSkinStart) memberSkins else freeSkins(player).toList().drop(12) + memberSkins + unlockSkins
        s.colours[CharacterCreatorRules.SKIN_COLOUR] = skins.filter { it != oldSkin }.random()
        s.legendaryLook =
            if (!memberSkinStart && rnd.nextInt(5) == 0) LegendaryLooks.LOOKS.indices.filter { it != oldLook }.random() else -1
        // A random avatar replaces the whole draft. Show its skin or Ankou selection even if the previous part had no options for this gender.
        s.part = PART_SKIN
        s.random = true
        if (player.attr[STATE] === s && !memberSkinStart) refreshAll(player, s)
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

    /** Play!: keep what he may keep, close, and (first login) hand over to Death's Delegate. */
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
        discard(player)
        val renderAnim = player.appearance.renderAnim
        player.appearance = Appearance(result.looks, result.colours, gender(s)).also { it.renderAnim = renderAnim }
        player.addBlock(UpdateBlockType.APPEARANCE)
        player.closeInterface(Ui.INTERFACE)
        if (!result.keptSkin) {
            val tried = s.colours[CharacterCreatorRules.SKIN_COLOUR]
            // INTRO-NIEUW/34 (11-12): an unlock-in-game skin (Deadman Crimson, Revenant, ...) is not a member colour - a member
            // who Randomised one was told 'is a 78 Member colour'; same words as the Play! button (refreshPlay)
            val why = if (SkinColours.tierOf(tried) == SkinColours.Tier.UNLOCK) "is unlocked in game" else "is a 78 Member colour"
            player.message("${skinName(player, tried)} $why: you play with ${skinName(player, result.colours[CharacterCreatorRules.SKIN_COLOUR])}.")
        }
        if (!result.keptLook && s.legendaryLook >= 0) {
            val why = CharacterCreatorRules.lookBlockReason(s.legendaryLook, CharacterCreatorRules.rights(player)) ?: "for 78 Legendary Members"
            player.message("${LegendaryLooks.LOOKS[s.legendaryLook].name} is $why: you keep your own look.")
        }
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
        } else if (fullBodyStyle(s.looks[3], gender(s)) || s.looks[3] < 0) {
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
        // parts
        Ui.PARTS.indices.forEach { i ->
            hide(player, Ui.PART_ON[i], i != s.part)
            hide(player, Ui.PART_OFF[i], i == s.part)
            val c = if (i == s.part) YELLOW else GREY
            text(player, Ui.PART_TEXT[i], col(c, Ui.PARTS[i]))
        }
        hide(player, Ui.RADIO_MALE_ON, s.female)
        hide(player, Ui.RADIO_MALE_OFF, !s.female)
        hide(player, Ui.RADIO_FEMALE_ON, !s.female)
        hide(player, Ui.RADIO_FEMALE_OFF, s.female)
        // podium spotlight in the colour of the skin / look
        val skin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        Ui.PODIUM_SKIN.forEach { (index, comp) -> hide(player, comp, !(s.legendaryLook < 0 && index == skin)) }
        Ui.PODIUM_LOOK.forEachIndexed { i, comp -> hide(player, comp, i != s.legendaryLook) }
        // panels
        hide(player, Ui.PANEL_SKIN, s.part != PART_SKIN)
        hide(player, Ui.PANEL_LIST, s.part == PART_SKIN)
        if (s.part == PART_SKIN) drawSkin(player, s) else drawList(player, s)
        drawHeader(player, s)
        drawPlay(player, s)
    }

    private fun drawHeader(
        player: Player,
        s: State,
    ) {
        val skin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        var h1 = if (s.random) "Your random look!" else "Your character"
        var h2 = ""
        var h2col = WHITE
        var lock = false
        // INTRO-NIEUW/46 (T4 11-12, keuze agent - eigenaar nakijken): the lock + 'try it on' only for what he does NOT own; a
        // Legendary player wearing Toxic Ankou read 'Preview ... try it on!' with a lock (the panel said 'Yours').
        val rights = CharacterCreatorRules.rights(player)
        when {
            s.legendaryLook >= 0 && CharacterCreatorRules.lookAllowed(s.legendaryLook, rights) -> {
                h1 = "Your look: ${LegendaryLooks.LOOKS[s.legendaryLook].name}"
                h2 = "78 Legendary Member"
                h2col = GREEN
            }
            s.legendaryLook >= 0 -> {
                h1 = "Preview: ${LegendaryLooks.LOOKS[s.legendaryLook].name}"
                h2 = "Legendary try-on"
                h2col = LOOK_HEAD
                lock = true
            }
            SkinColours.tierOf(skin) == SkinColours.Tier.MEMBER -> {
                h2 = "${skinName(player, skin)} - 78 Member"
                lock = !CharacterCreatorRules.skinAllowed(skin, rights)
            }
            SkinColours.tierOf(skin) == SkinColours.Tier.UNLOCK -> {
                val mine = CharacterCreatorRules.skinAllowed(skin, rights)
                h2 = "${skinName(player, skin)} - ${if (mine) "unlocked" else "locked"}"
                if (mine) h2col = GREEN
                lock = !mine
            }
            skin >= SkinColours.FIRST_EXTRA -> {
                h2 = "${skinName(player, skin)} - free"
                h2col = GREEN
            }
        }
        text(player, Ui.HEAD_1, col(if (h2.isNotEmpty()) YELLOW else ORANGE, h1))
        text(player, Ui.HEAD_2, col(h2col, h2))
        // design: [lock 9px][5px][text] centred as one group (lock at text - 14, text 7px right of the centre)
        player.setComponentPosition(Ui.INTERFACE, Ui.HEAD_2, Ui.HEAD_2_X + if (lock) 7 else 0, Ui.HEAD_2_Y)
        hide(player, Ui.HEAD_LOCK, !lock)
        if (lock) {
            val tw = Ui.H2_WIDTH[h2] ?: (h2.length * 5)
            player.setComponentPosition(Ui.INTERFACE, Ui.HEAD_LOCK, Ui.CENTRE_X + (Ui.CENTRE_W - tw - 14) / 2, Ui.HEAD_LOCK_Y)
        }
    }

    private fun drawPlay(
        player: Player,
        s: State,
    ) {
        val rights = CharacterCreatorRules.rights(player)
        val skin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        val lostLook = s.legendaryLook >= 0 && !CharacterCreatorRules.lookAllowed(s.legendaryLook, rights)
        val lostSkin = !CharacterCreatorRules.skinAllowed(skin, rights)
        val (b1, b2) =
            when {
                lostLook -> "Keep my look & Play" to
                    if (LegendaryLooks.LOOKS[s.legendaryLook].candidate) "(${LegendaryLooks.LOOKS[s.legendaryLook].name}: coming soon)"
                    else "(${LegendaryLooks.LOOKS[s.legendaryLook].name} is Legendary)"
                lostSkin && SkinColours.tierOf(skin) == SkinColours.Tier.UNLOCK ->
                    "Play! (with a free skin)" to "(${skinName(player, skin)} is unlocked in game)"
                lostSkin -> "Play! (with a free skin)" to "(${skinName(player, skin)} is for 78 Members)"
                else -> "Play!" to ""
            }
        hide(player, Ui.PLAY_SINGLE, b2.isNotEmpty())
        hide(player, Ui.PLAY_LINE_1, b2.isEmpty())
        hide(player, Ui.PLAY_LINE_2, b2.isEmpty())
        if (b2.isEmpty()) {
            text(player, Ui.PLAY_SINGLE, b1)
        } else {
            text(player, Ui.PLAY_LINE_1, b1)
            text(player, Ui.PLAY_LINE_2, b2)
        }
    }

    private fun selection(
        player: Player,
        tag: Int,
        s1: String,
        s2: String,
        s2col: String,
        info: List<String>,
    ) {
        val comps =
            when (tag) {
                PART_SKIN -> intArrayOf(Ui.SKIN_SEL_1, Ui.SKIN_SEL_2, Ui.SKIN_INFO_1, Ui.SKIN_INFO_2)
                else -> intArrayOf(Ui.LIST_SEL_1, Ui.LIST_SEL_2, Ui.LIST_INFO_1, Ui.LIST_INFO_2)
            }
        text(player, comps[0], col(if (s2col != GREY) YELLOW else ORANGE, s1))
        text(player, comps[1], col(s2col, s2))
        text(player, comps[2], info.getOrElse(0) { "" })
        text(player, comps[3], info.getOrElse(1) { "" })
    }

    private fun drawSkin(
        player: Player,
        s: State,
    ) {
        val skin = s.colours[CharacterCreatorRules.SKIN_COLOUR]
        val selectedSkin = skin.takeIf { s.legendaryLook < 0 }
        val free = freeSkins(player)
        free.forEachIndexed { i, idx ->
            hide(player, Ui.SKIN_FREE_ON[i], idx != selectedSkin)
            hide(player, Ui.SKIN_FREE_OFF[i], idx == selectedSkin)
        }
        memberSkins.forEachIndexed { i, idx -> hide(player, Ui.SKIN_MEMBER_SEL[i], idx != selectedSkin) }
        unlockSkins.forEachIndexed { i, idx -> hide(player, Ui.SKIN_UNLOCK_SEL[i], idx != selectedSkin) }
        Ui.LOOK_SEL.forEachIndexed { i, comp -> hide(player, comp, i != s.legendaryLook) }
        val rights = CharacterCreatorRules.rights(player)
        LegendaryLooks.LOOKS.forEachIndexed { i, look ->
            val colour = if (i == s.legendaryLook) YELLOW else if (look.candidate) GREY else ORANGE
            text(player, Ui.LOOK_TEXT[i], col(colour, look.name))
        }
        if (s.legendaryLook >= 0) {
            drawLookSelection(player, s.legendaryLook, rights)
            return
        }
        val name = skinName(player, skin)
        when (SkinColours.tierOf(skin)) {
            SkinColours.Tier.MEMBER ->
                if (rights.memberColours) {
                    selection(player, PART_SKIN, "Selected: $name", "Yours with 78 Member", GREEN, emptyList())
                } else {
                    selection(player, PART_SKIN, "Selected: $name", "Try-on only - keep it with 78 Member", TRY_ON,
                        if (s.random) listOf("Randomise = a new crazy look.", "Pick a free colour to keep it free.") else listOf("Pick a free colour to keep it free."))
                }
            SkinColours.Tier.UNLOCK ->
                if (CharacterCreatorRules.skinAllowed(skin, rights)) {
                    selection(player, PART_SKIN, "Selected: $name", "Unlocked - yours to keep", GREEN, emptyList())
                } else {
                    selection(player, PART_SKIN, "Selected: $name", "Try-on only - unlock it in game", TRY_ON, listOf("Pick a free colour to keep it free."))
                }
            else ->
                if (skin >= SkinColours.FIRST_EXTRA) {
                    selection(player, PART_SKIN, "Selected: $name", "Free for everyone", GREY, listOf("2 crazy colours are free for all."))
                } else {
                    selection(player, PART_SKIN, "Selected: $name", "Free for everyone", GREY, listOf("All normal colours are free."))
                }
        }
    }

    private fun drawLookSelection(
        player: Player,
        index: Int,
        rights: CharacterCreatorRules.Rights,
    ) {
        val look = LegendaryLooks.LOOKS[index]
        val mine = CharacterCreatorRules.lookAllowed(index, rights)
        selection(player, PART_SKIN, "Selected: ${look.name}",
            when {
                mine -> "Yours with 78 Legendary Member"
                look.candidate -> "Coming soon: try on only"
                else -> "78 Legendary Member: try on"
            }, if (mine) GREEN else PURPLE,
            listOf("Armour and weapons still show", "on top: PvP stays fair."))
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
            selection(player, part, "Selected: none", "Beards are for male characters", GREY, emptyList())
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
                text(player, list.text[row], col(YELLOW, list.names[row]))
                player.setComponentSprite(Ui.INTERFACE, list.radio[row], Ui.RADIO_ON)
                if (!s.clickedRow) {
                    // design v3.1 (panel_style first = chosen - 6): the chosen row is the lowest of the 7 rows in view
                    val max = (list.names.size - 7).coerceAtLeast(0) * Ui.ROW_H
                    player.write(IfSetScrollVerticalMessage(hash(list.layer), ((row - 6) * Ui.ROW_H).coerceIn(0, max)))
                }
            }
            s.highlighted[key] = row
        }
        s.clickedRow = false
        val sleeves = (part == PART_ARMS || part == PART_HANDS) && fullBodyStyle(s.looks[2], gender(s))
        val info =
            when {
                sleeves -> listOf("This top has its own sleeves.", "Pick another top to change them.")
                part == PART_HAIR && !s.female -> listOf("Beard: the next part (men).")
                else -> listOf("All styles and colours are free.")
            }
        selection(player, part, "Selected: ${if (row >= 0) list.names[row] else "-"}", "Free for everyone", GREY, info)
    }
}
