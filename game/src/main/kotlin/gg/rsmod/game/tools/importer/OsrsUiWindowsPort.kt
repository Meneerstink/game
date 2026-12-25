package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.ByteArrayOutputStream

/**
 * INTERFACES-OSRS-GROOTTE (08-12): the parts of ordinary OSRS windows that OSRS builds with its own clientscripts (which the 667
 * client cannot run), rebuilt as STATIC components after the ported ones - the same way OsrsInterfacePortTool rebuilds
 * [proc,steelborder]. The server fills texts/items (IF_SETTEXT / IF_SETOBJECT) and shows/hides; ids are appended, so OSRS
 * component N stays N. Source for every number: Joshua-F/osrs-dumps (import-source/donors/github-2811/Joshua-F_osrs-dumps/script).
 *
 * 125 farming_tools (Tool Leprechaun store) - [clientscript,farming_tools_main_init] 1055:
 *  - per tool layer 8..19 (108x60) [proc,farming_tools_main_recreate] 2749: [proc,v2_stone_button_out_filled] 208 (tradebacking_light
 *    + 9-slice), a p11 name text (0,3 centre/top, size 0/16 minus/abs, centre/top), a p11 count text (10,0 centre/bottom, size 10/0
 *    minus/minus, left/centre) and a 36x32 object graphic (10,20 right/top, outline 1, shadow 0x333333) -> 4 new components per tool:
 *    frame first, then name, count, item = [toolChildren].
 *  - quantity_selection 3: steelborder2,0 (0,-10 centre/top, 0/20 minus/abs, tiling) + "Withdrawal / Storage<br>Quantity" (p12
 *    0xff981f, 20,5 rel_left/centre, 140x36).
 *  - quantity buttons 4 "1" / 5 "5" / 6 "X" / 7 "All" ([proc,storage_main_create_quantitybutton] 2004): options_button_off (835, grey
 *    9-slice) always, options_button_on (836, red 9-slice) in a hidden layer the server shows for the selected one, text p12 0xff981f;
 *    op 1 "Default quantity: <col=ff9040>n</col>".
 * 126 farming_tools_side - [proc,farming_tools_side_recreate] 2751 per layer 1..12 (95x43): same frame, name (0,2 centre/top, 10/16
 *    minus/abs), count (10,3 centre/centre, 5/20 minus/minus, left/centre), item (5,1 right/bottom).
 * Ops (OSRS sets them per refresh, [proc,farming_tools_main_update] 1060 / side_update 1062): static defaults here, the server
 *    re-sets op 1..4 with [SETOPS_SCRIPT] when the quantity changes (667 IF_SETOP = 2300, ScriptRunner CC_IF_SETOP). Examine = op 10.
 * NOT rebuilt (REPORT): the mouse-over swap to v2_stone_button_in (onMouseRepeat/onMouseLeave), cc_settrans_temporarily on op.
 */
object OsrsUiWindowsPort {
    /**
     * INTERFACES-OSRS-GROOTTE/12-13 (08-12): OSRS models of the osrsui windows that our cache holds as the SAME mesh under the same
     * id (vertex/face counts equal to openrs2 2686; 4862 has one face more in OSRS): the Castle Wars status overlays 58/59 - main
     * door 4855, side door 4859, tunnel 4861, catapult 4853, flags 4858 (Saradomin) / 4862 (Zamorak); 14 the King's Ransom
     * address form paper 27220 (kr_address_form 586:0).
     */
    val MODELS_SAME = listOf(4853, 4855, 4858, 4859, 4861, 4862, 27220)

    /**
     * Models our cache does not have (or holds a different mesh under the id): converted from OSRS into free model ids by the port
     * tool (table rows "model"). 14205 = the Castle Wars barricade of 58:14/59:14 (ours is a 6-vertex quad); 24206/24207 = the
     * skulls of the wilderness warning 475:6-9 (INTERFACES-OSRS-GROOTTE/37); 3485 / 2348 = the grave monument 272:4/6/8 (35);
     * 1868 / 3039 = the ships and islands and the whirlpool on the little map of 437 (Tempoross).
     */
    val MODELS_IMPORT = listOf(14205, 24206, 24207, 3485, 2348, 15271, 1868, 3039)

    /**
     * INTERFACES-OSRS-GROOTTE/36 (10-12) chatchannel_setup 94: OSRS builds the friend list with its own clientscripts; the 667 client
     * has 1108's (1892 onLoad -> 1895 rows, 1893 on a friend-list change, 197 = a row's op). Those four are copied (table keys -> 667
     * originals) with 1108's components mapped onto 94's ([FRIENDLIST_COMPONENTS]) and their calls to each other onto the copies.
     * Ranks are still set with ClientProt FRIEND_SETRANK from 197 (game module FriendsChat), not through the interface id; the server
     * opens the row ops with IF_SETEVENTS on 94:28 (friends_chat.plugin).
     */
    val FRIENDLIST_SOURCES = linkedMapOf(94001 to 1892, 94002 to 1893, 94003 to 1895, 94004 to 197)

    /**
     * 1108 component -> 94 component in the copied scripts. 1895 places the rank column at IF_GETX(12) + IF_GETX(7) + 14 - space -
     * IF_GETX(13): 1108's list header and its column divider -> 94's sortarea 24 and sort_rank 26; list 13 -> 28; tooltip layer 34 ->
     * 30. 22/27 (prefix option and its label) are only touched for quick-chat accounts: -> opt_prefix 10 / com_11 11.
     */
    val FRIENDLIST_COMPONENTS = mapOf(7 to 26, 12 to 24, 13 to 28, 34 to 30, 22 to 10, 27 to 11)

    /** 94: prefix/enter/talk/kick_gfx (stone buttons) and opt_prefix/enter/talk/kick (the white value texts with the ops). */
    val FC_BUTTON_LAYERS = listOf(9, 12, 15, 18)
    val FC_VALUE_TEXTS = listOf(10, 13, 16, 19)

    /** The LootShare row's ops, the same order as 1108:26 (op1 No-one .. op8 General+; the server maps op - 2 to the rank). */
    val FC_LOOT_OPS = listOf("No-one", "Any friends", "Recruit+", "Corporal+", "Sergeant+", "Lieutenant+", "Captain+", "General+")

    /** CLAN-OF-FC-WEG/06 (owner 10-12): who may challenge for the channel in Clan Wars; op1 Any friends (0) .. op8 Only me (7). */
    val FC_WAR_OPS = listOf("Any friends", "Recruit+", "Corporal+", "Sergeant+", "Lieutenant+", "Captain+", "General+", "Only me")

    /** 94 appended components the server uses (append checks them): close button, LootShare, CoinShare and Clan Wars texts. */
    const val FC_CLOSE = 50
    const val FC_LOOT = 97
    const val FC_COIN = 108
    const val FC_WAR = 119

    private const val GOSUB_WITH_PARAMS = 40

    /** The copied friend-list scripts for interface [iface] (see [FRIENDLIST_SOURCES]); [ids] = table key -> local script id. */
    fun friendListScripts(lib: com.displee.cache.CacheLibrary, iface: Int, ids: Map<Int, Int>): Map<Int, ByteArray> {
        val local = FRIENDLIST_SOURCES.entries.associate { (key, original) -> original to ids.getValue(key) }
        return FRIENDLIST_SOURCES.mapValues { (_, original) ->
            val e = ClientScriptEditor.decode(lib.data(12, original, 0) ?: error("667 clientscript $original missing"))
            for (ins in e.code) {
                when {
                    ins.opcode == ClientScriptEditor.PUSH_CONSTANT_INT && ins.int ushr 16 == 1108 -> {
                        val comp = ins.int and 0xFFFF
                        ins.int = (iface shl 16) or (FRIENDLIST_COMPONENTS[comp] ?: error("script $original uses 1108:$comp, not mapped"))
                    }
                    ins.opcode == GOSUB_WITH_PARAMS && ins.int in local -> ins.int = local.getValue(ins.int)
                    // 1892 hands 1893 to if_setonfriendtransmit as a pushed script id.
                    original == 1892 && ins.opcode == ClientScriptEditor.PUSH_CONSTANT_INT && ins.int == 1893 -> ins.int = local.getValue(1893)
                    // 1895 hands 197 (op on a friend row: friend_setrank, then cc_find(1108:13) for the new rank text) to cc_setonop;
                    // 197 is pushed once in 1895 (decoded 10-12).
                    original == 1895 && ins.opcode == ClientScriptEditor.PUSH_CONSTANT_INT && ins.int == 197 -> ins.int = local.getValue(197)
                }
            }
            e.encode()
        }
    }

    /** Table key ("script" row in data/cfg/osrsui/interfaces.tsv) of [setOpsScript]. */
    const val SETOPS_SOURCE = 125001

    /** Table key of [itemSetScript] (451 item sets: trans + op 1 per set). */
    const val ITEMSET_SOURCE = 451001

    /** 451 itemsets: static set slots (the GE has 115 sets; GeItemSetPortTests keeps them within this). */
    const val ITEMSET_SLOTS = 120

    /** Table key of [barScript] (402 Collection Box status bar). */
    const val BAR_SOURCE = 402001

    /** 402 ge_collect: OSRS slot layers collect_0..7 and the components appended per slot (see append 402). */
    val COLLECT_SLOTS = (5..12).toList()
    const val COLLECT_PER_SLOT = 23
    const val GE_ITEMBACKDROP = 1120
    const val GE_SMALLICONS_BUY = 1118
    const val GE_SMALLICONS_SELL = 1119
    val BORDERS_SLIM = (987..994).toList()
    const val COMBATBOXESMED = 812

    const val TRADEBACKING_LIGHT = 1040
    val STONE_OUT = intArrayOf(929, 930, 931, 932, 933, 934, 935, 936)
    const val STEELBORDER2_0 = 314
    /** miscgraphics_buttontile nw, nc, ne, cw, cc, ce, sw, sc, se (graphic.sym 1141-1149 grey, 1150-1158 red). */
    val BUTTON_GREY = (1141..1149).toList()
    val BUTTON_RED = (1150..1158).toList()

    /** OSRS main tool layers in order; multi = stores more than one (ops Remove-1/5/X/All), else op "Remove". */
    val MAIN_TOOLS = (8..19).toList()
    val SIDE_TOOLS = (1..12).toList()
    /** Quantity button component -> label ([proc,storage_create_quantitybuttons]: 4 = 1, 5 = 5, 6 = X, 7 = All). */
    val QUANTITY = linkedMapOf(4 to "1", 5 to "5", 6 to "X", 7 to "All")

    /** [clientscript,reportabuse_init] 5084 rule list (a normal world: without the two Deadman Tournament rules). */
    val RULES = listOf(
        "Macroing or use of bots", "Seriously offensive language", "Advertising websites", "Scamming", "Breaking real-world laws",
        "Real-life threats", "Real-world trading", "Offensive display name", "Buying/selling accounts and services",
        "Asking for or providing contact information", "Solicitation", "Encouraging rule breaking", "Player-run Games of Chance",
        "Exploiting a bug", "Disruptive behaviour", "Staff impersonation", "Deathmatching", "PvP Cheating",
    )

    /**
     * 243 pest_rewardshop rows. OSRS [proc,pest_rewards_draw] 2776: 2 per row in the options list (450 wide: x 0 / 225, row 32 + 3),
     * a divider ([proc,pest_rewards_divider] 475: y + 8, two 1 px lines, y + 8) between the groups. [key] = the server's reward
     * (PestControlRewards.Reward name). OSRS rows 0..31 first; ours after them (keuze agent, kaart F): elite top/robe + deflector
     * (owner 2026-10-10) and the 4 summoning charms (667) - in OSRS's row style. STAT/CHARM: icon, name, 3 cost buttons; ITEM: click
     * rect, item, name, cost.
     */
    enum class PestKind(val size: Int) { STAT(5), ITEM(4), CHARM(5) }

    /** [label] = OSRS enum_2285 / enum_680 name (ours for the extra rows); [costs] = the points per option (enum_2286; charms 2/28/56). */
    class PestSlot(val key: String, val kind: PestKind, val x: Int, val y: Int, val sprite: Int, val label: String, val costs: IntArray) {
        /** Op 1 of option [k] (0-based): OSRS "<stat> XP: n points" / the reward name; charms "<name> x<n>: n points". */
        fun op(k: Int): String = when (kind) {
            PestKind.STAT -> "$label XP: ${points(costs[k])}"
            PestKind.CHARM -> "$label x${CHARM_AMOUNTS[k]}: ${points(costs[k])}"
            PestKind.ITEM -> label
        }
    }

    val CHARM_AMOUNTS = intArrayOf(1, 14, 28)

    /** [proc,pest_rewards_costpoints] 2784. */
    fun points(n: Int) = if (n == 1) "1 point" else "$n points"

    /** [proc,pest_rewards_costpts] 2785. */
    fun pts(n: Int) = if (n == 1) "1 Pt" else "$n Pts"

    /** First appended component of 243: 9 OSRS + steelborder 9..20 (on 1) + thinbox 21..22 (on 2). */
    const val PEST_FIRST = 23
    const val PEST_OPTIONS = 3
    const val PEST_SCROLLBAR = 4
    const val PEST_CONFIRM = 6
    const val PEST_TOTAL = 8
    private const val PEST_HALF = 225

    val PEST_DIVIDERS = mutableListOf<Int>()
    val PEST_SLOTS: List<PestSlot> = run {
        val out = ArrayList<PestSlot>()
        var y = 3
        fun row(vararg s: Triple<String, Int, String>, kind: PestKind) {
            s.forEachIndexed { k, (key, cost, label) ->
                val costs = when (kind) { PestKind.STAT -> intArrayOf(1, 10, 100); PestKind.CHARM -> intArrayOf(2, 28, 56); else -> intArrayOf(cost) }
                out += PestSlot(key, kind, k * PEST_HALF, y, if (kind == PestKind.STAT) cost else -1, label, costs)
            }
            y += 32 + 3
        }
        fun st(key: String, sprite: Int, label: String) = Triple(key, sprite, label)
        fun divider() { y -= 3; PEST_DIVIDERS += y + 8; y += 16 }
        // enum_255 staticons,n = graphic 197 + n: attack 0, strength 1, defence 2, ranged 3, prayer 4, magic 5, hitpoints 6.
        row(st("ATTACK", 197, "Attack"), st("STRENGTH", 198, "Strength"), kind = PestKind.STAT)
        row(st("DEFENCE", 199, "Defence"), st("RANGED", 200, "Ranged"), kind = PestKind.STAT)
        row(st("MAGIC", 202, "Magic"), st("CONSTITUTION", 203, "Hitpoints"), kind = PestKind.STAT)
        row(st("PRAYER", 201, "Prayer"), kind = PestKind.STAT)
        divider()
        row(st("HERB_PACK", 30, "Herb Pack"), st("MINERAL_PACK", 15, "Mineral Pack"), kind = PestKind.ITEM)
        row(st("SEED_PACK", 15, "Seed Pack"), kind = PestKind.ITEM)
        divider()
        row(st("VOID_MACE", 250, "Void Knight Mace"), st("VOID_TOP", 250, "Void Knight Top"), kind = PestKind.ITEM)
        row(st("VOID_ROBE", 250, "Void Knight Robes"), st("VOID_GLOVES", 150, "Void Knight Gloves"), kind = PestKind.ITEM)
        row(st("VOID_MAGE_HELM", 200, "Void Mage Helm"), st("VOID_RANGER_HELM", 200, "Void Ranger Helm"), kind = PestKind.ITEM)
        row(st("VOID_MELEE_HELM", 200, "Void Melee Helm"), st("VOID_SEAL", 10, "Void Knight Seal"), kind = PestKind.ITEM)
        row(st("ELITE_VOID_TOP", 200, "Elite Void Top"), st("ELITE_VOID_ROBE", 200, "Elite Void Robe"), kind = PestKind.ITEM)
        row(st("VOID_DEFLECTOR", 150, "Void Knight Deflector"), kind = PestKind.ITEM)
        divider()
        row(st("SPINNER_CHARM", 0, "Spinner Charm"), st("RAVAGER_CHARM", 0, "Ravager Charm"), kind = PestKind.CHARM)
        row(st("TORCHER_CHARM", 0, "Torcher Charm"), st("SHIFTER_CHARM", 0, "Shifter Charm"), kind = PestKind.CHARM)
        out
    }

    /** OSRS returns the last row + 32 + 5 as the scroll height. */
    val PEST_SCROLL_HEIGHT = PEST_SLOTS.maxOf { it.y } + 32 + 5

    /** First component of each slot (key -> id), in [PEST_SLOTS] order from [PEST_FIRST]. */
    val PEST_BASE: Map<String, Int> = run {
        var id = PEST_FIRST
        PEST_SLOTS.associate { s -> (s.key to id).also { id += s.kind.size } }
    }

    /** After the slots: 2 per divider, then the confirm parts ([PEST_CONFIRM_IN] layer, [PEST_CONFIRM_OUT] layer, its texts, click rect). */
    val PEST_AFTER_SLOTS = PEST_FIRST + PEST_SLOTS.sumOf { it.kind.size }
    val PEST_CONFIRM_IN = PEST_AFTER_SLOTS + 2 * PEST_DIVIDERS.size
    /** in layer: 9 graphics + grey text = 11 components; out layer: 9 graphics + "Confirm" + reward name. */
    val PEST_CONFIRM_OUT = PEST_CONFIRM_IN + 11
    val PEST_CONFIRM_NAME = PEST_CONFIRM_OUT + 11
    val PEST_CONFIRM_CLICK = PEST_CONFIRM_NAME + 1

    // ---- 675 poh_costumes (500 x screen-10, [clientscript,poh_costumes_init] 3532 / [proc,poh_costumes_build] 3534) ----
    /** OSRS 675 components: items_container 3 (thinbox), items 4 (420 wide), scrollbar 5, buttons tier 7 / mode 8 / search 9 / depositall 10. */
    const val COSTUME_ITEMS = 4
    const val COSTUME_SCROLLBAR = 5
    const val COSTUME_TIER = 7
    const val COSTUME_MODE = 8
    const val COSTUME_SEARCH = 9
    const val COSTUME_DEPOSITALL = 10
    /** thinbox 11..12 (items_container onload), then the steelborder of frame 2 (13..24, title 14, close last). */
    const val COSTUME_TITLE = 14
    const val COSTUME_CLOSE = 24
    const val COSTUME_FIRST = 25
    /** items 420 wide: [proc,poh_costumes_draw_small] column = 420 / 2. */
    const val COSTUME_WIDTH = 420
    const val COSTUME_HALF = COSTUME_WIDTH / 2
    /** 2 stone buttons (frame 9 + icon) for search 9 and depositall 10, then the bottom filler. */
    const val COSTUME_FILLER = COSTUME_FIRST + 20

    /**
     * A static pool of set blocks (the server positions and hides them; 667 has no server IF_SETSIZE): [cols] x [rows] item slots,
     * [width] wide. Per block: layer +0, tradebacking_dark +1, tradebacking_light (trans 120) +2, green arrow +3, separator +4,
     * right border +5 (small left only), name p12 +6, name p11 +7, items +8 ...
     */
    class CostumeKind(val base: Int, val count: Int, val cols: Int, val rows: Int, val width: Int) {
        val size = 8 + cols * rows
        val height = 20 + 37 * rows
        fun block(i: Int) = base + i * size
        val end = base + count * size
    }

    val COSTUME_SMALL = CostumeKind(COSTUME_FILLER + 1, 96, 4, 1, COSTUME_HALF)
    val COSTUME_BIG1 = CostumeKind(COSTUME_SMALL.end, 32, 10, 1, COSTUME_WIDTH)
    val COSTUME_BIG2 = CostumeKind(COSTUME_BIG1.end, 4, 10, 2, COSTUME_WIDTH)
    val COSTUME_KINDS = listOf(COSTUME_SMALL, COSTUME_BIG1, COSTUME_BIG2)
    const val TRADEBACKING_DARK = 897
    /** v2_stone_button_in,0..7 (RuneLite gameval SpriteID.V2StoneButtonIn). */
    val STONE_IN = intArrayOf(921, 922, 923, 924, 925, 926, 927, 928)

    // ---- 446 crafting_gold (492x300, [clientscript,crafting_init] 6124; INTERFACES-OSRS-GROOTTE/30) ----
    const val GOLD_GROUP = 446
    /** makex 59 ([proc,skillmain_init] 3599, step 40): make_1 60 / make_5 61 / make_10 62 / make_x 63 / make_all 64 / make_some 65. */
    val GOLD_MAKE = linkedMapOf(60 to "1", 61 to "5", 62 to "10", 63 to "X", 64 to "All", 65 to "")
    const val GOLD_MAKEX = 59
    /** The steelborder of frame 1 is 66..77 (title 67, close last). */
    const val GOLD_CLOSE = 77
    const val GOLD_FIRST = 78
    /** Per make button (k = index in [GOLD_MAKE]): out layer, 9 sprites, in layer (hidden), 9 sprites, text = 21 components. */
    fun goldOut(k: Int) = GOLD_FIRST + 21 * k
    fun goldIn(k: Int) = GOLD_FIRST + 21 * k + 10
    fun goldText(k: Int) = GOLD_FIRST + 21 * k + 20
    const val BANKBUTTON_ARROW_GREEN = 2496
    const val BORDERS_SLIM_RIGHT = 988
    const val BORDERS_SLIM_BOTTOM = 995
    const val BANKBUTTONS_DEPOSIT = 1041
    const val BANKBUTTONS_SEARCH = 1043

    // ---- 312 smithing (500x320, [clientscript,smithing_init] 415 + [proc,smithing_item] 431; INTERFACES-OSRS-GROOTTE/27) ----
    const val SMITH_GROUP = 312
    /** makex 2 ([proc,skillmain_init] 3599, args 0/45 = a column with step 45): make_1 3 / 5 4 / 10 5 / X 6 / All 7 / make_some 8. */
    val SMITH_MAKE = linkedMapOf(3 to "1", 4 to "5", 5 to "10", 6 to "X", 7 to "All", 8 to "")
    const val SMITH_MAKEX = 2
    const val SMITH_STEP = 45
    /** The steelborder of frame 1 is 39..50 (title 40, close last). */
    const val SMITH_CLOSE = 50
    const val SMITH_FIRST = 51
    fun smithOut(k: Int) = SMITH_FIRST + 21 * k
    fun smithIn(k: Int) = SMITH_FIRST + 21 * k + 10
    fun smithText(k: Int) = SMITH_FIRST + 21 * k + 20
    /** OSRS slot layers dagger 9 .. other_6 38 (smithing.if3 order); per slot appended: item 36x32, name text, bars text. */
    val SMITH_SLOTS = (9..38).toList()
    const val SMITH_SLOT_FIRST = SMITH_FIRST + 21 * 6
    fun smithItem(slot: Int) = SMITH_SLOT_FIRST + 3 * (slot - 9)
    fun smithName(slot: Int) = smithItem(slot) + 1
    fun smithBars(slot: Int) = smithItem(slot) + 2
    const val SMITH_END = SMITH_SLOT_FIRST + 3 * 30

    // ---- 49 aluft_cooking (gnome cocktails, 490x320, [clientscript,gnome_cuisine_init] 3779; INTERFACES-OSRS-GROOTTE/63) ----
    const val GNOME_GROUP = 49
    const val GNOME_FRAME = 1
    /** cuisine 3 (468x160: the 4x2 grid), cuisine_clickzone 4, ingredients 8 (325x115), confirmation 9 (80x50, op 1 "Create"). */
    const val GNOME_CUISINE = 3
    const val GNOME_CLICK = 4
    const val GNOME_INGREDIENTS = 8
    const val GNOME_CREATE = 9
    /** The steelborder of frame 1 is 10..21 (title 11, close last). */
    const val GNOME_TITLE = 11
    const val GNOME_CLOSE = 21
    const val GNOME_FIRST = 22
    /** Create button: out layer + 9, in layer (hidden) + 9, text = 21 components. */
    const val GNOME_CREATE_OUT = GNOME_FIRST
    const val GNOME_CREATE_IN = GNOME_FIRST + 10
    const val GNOME_CREATE_TEXT = GNOME_FIRST + 20
    /** enum_2323 (struct_594..600, in the order of param 1056): the seven cocktails with their OSRS names (param 1055). */
    val GNOME_COCKTAILS = listOf("Fruit blast", "Pineapple punch", "Wizard blizzard", "Short green guy", "Drunk dragon",
        "Chocolate saturday", "Blurberry special")
    const val GNOME_CELL_FIRST = GNOME_FIRST + 21
    /** Per cocktail k ([proc,gnome_show_cuisine] 3785): item and name in cuisine 3, the click zone (op 1 Select) in 4. */
    fun gnomeItem(k: Int) = GNOME_CELL_FIRST + 3 * k
    fun gnomeName(k: Int) = gnomeItem(k) + 1
    fun gnomeClick(k: Int) = gnomeItem(k) + 2
    /** [proc,gnome_show_ingredients] 3787: the chosen name (left) and "Level n" (right), then five ingredient slots. */
    const val GNOME_CHOSEN_NAME = GNOME_CELL_FIRST + 3 * 7
    const val GNOME_CHOSEN_LEVEL = GNOME_CHOSEN_NAME + 1
    const val GNOME_SLOT_FIRST = GNOME_CHOSEN_LEVEL + 1
    /** Ingredient slot i ([proc,gnome_create_ingredient] 3788): a layer 63x115 (the server moves it), item, "have/need", name. */
    fun gnomeSlot(i: Int) = GNOME_SLOT_FIRST + 4 * i
    fun gnomeSlotItem(i: Int) = gnomeSlot(i) + 1
    fun gnomeSlotCount(i: Int) = gnomeSlot(i) + 2
    fun gnomeSlotName(i: Int) = gnomeSlot(i) + 3
    const val GNOME_END = GNOME_SLOT_FIRST + 4 * 5
    /** Slot width = width of the black rectangle 49:6 (318) / 5; x of slot i with n ingredients = 63 i + 63 / 2 * (5 - n). */
    const val GNOME_SLOT_W = 63
    fun gnomeSlotX(i: Int, n: Int) = GNOME_SLOT_W * i + GNOME_SLOT_W / 2 * (5 - n)

    // ---- 240 xpreward (genie lamp, 508x314, [clientscript,xpreward_init] 3804 + [proc,xpreward_update]; INTERFACES-OSRS-GROOTTE/20) ----
    const val LAMP_GROUP = 240
    const val LAMP_TITLE = 26
    const val LAMP_CONFIRM = 27
    const val LAMP_CLOSE = 28
    const val LAMP_FIRST = 29
    /** A sprite at or above this is a sprite of OUR cache (no OSRS import): sprite - LOCAL_SPRITE. */
    const val LOCAL_SPRITE = 1 shl 24
    /** Slot component -> (op = stat name, staticon) in enum_421 / enum_681 / enum_255 order (graphic.sym staticons,n = 197 + n,
     *  staticons2,n = 215 + n). OSRS slot 7 is Sailing (staticons2,13 = 228); here it carries Summoning = our 667 staticons2,7 (222,
     *  the icon of the 667 skill tab 320) - keuze agent. */
    val LAMP_SLOTS = linkedMapOf(
        2 to ("Attack" to 197), 3 to ("Strength" to 198), 4 to ("Ranged" to 200), 5 to ("Magic" to 202), 6 to ("Defence" to 199),
        7 to ("Summoning" to LOCAL_SPRITE + 222), 8 to ("Hitpoints" to 203), 9 to ("Prayer" to 201), 10 to ("Agility" to 204),
        11 to ("Herblore" to 205), 12 to ("Thieving" to 206), 13 to ("Crafting" to 207), 14 to ("Runecraft" to 215), 15 to ("Slayer" to 216),
        16 to ("Farming" to 217), 17 to ("Mining" to 209), 18 to ("Smithing" to 210), 19 to ("Fishing" to 211), 20 to ("Cooking" to 212),
        21 to ("Firemaking" to 213), 22 to ("Woodcutting" to 214), 23 to ("Fletching" to 208), 24 to ("Construction" to 221),
        25 to ("Hunter" to 220))
    /** Per slot k (LAMP_SLOTS order): grey layer + 9 tiles (options_button_off), red layer (hidden) + 9 tiles (options_button_on), icon. */
    fun lampGrey(k: Int) = LAMP_FIRST + 21 * k
    fun lampRed(k: Int) = LAMP_FIRST + 21 * k + 10
    fun lampIcon(k: Int) = LAMP_FIRST + 21 * k + 20
    /** confirm 27: 9 grey tiles, then the p12 text. */
    const val LAMP_CONFIRM_TEXT = LAMP_FIRST + 21 * 24 + 9
    const val LAMP_END = LAMP_CONFIRM_TEXT + 1

    // ---- 192 bank_depositbox (425x311, [clientscript,bank_depositbox_init] 144) ----
    /** OSRS 192: worn 4, the worn slot layers 10..20 (enum_2737), quiver 21, inventory 24, deposit buttons worn 30 / inv 31 /
     *  lootingbag 32, quantity_buttons 33, lock_menu 34, quantity 1 35 / 5 36 / 10 37 / X 38 / All 39, menu button 2. */
    const val DEPOSIT_INVENTORY = 24
    const val DEPOSIT_QUIVER = 21
    const val DEPOSIT_MENU_BUTTON = 2
    const val DEPOSIT_LOCK_MENU = 34
    const val DEPOSIT_WORN_BUTTON = 30
    const val DEPOSIT_INV_BUTTON = 31
    const val DEPOSIT_CONTAINERS_BUTTON = 32
    /** OSRS worn inventory slot -> slot layer (enum_2737) and its empty-slot icon (enum_904 wornicons,n = sprite 156 + n). */
    val DEPOSIT_WORN = linkedMapOf(0 to 10, 1 to 11, 2 to 12, 3 to 13, 4 to 14, 5 to 15, 7 to 16, 9 to 17, 10 to 18, 12 to 19, 13 to 20)
    val DEPOSIT_WORN_ICON = mapOf(0 to 0, 1 to 1, 2 to 2, 3 to 3, 4 to 5, 5 to 6, 7 to 7, 9 to 8, 10 to 9, 12 to 4, 13 to 10)
    const val WORNICONS = 156
    const val MISCGRAPHICS_0 = 170
    const val BANKBUTTONS_WORN = 1042
    const val BANKBUTTONS_CONTAINERS = 1074
    /** Quantity button -> OSRS %depositbox_mode ([proc,storage_create_quantitybuttons]: 1 = 0, 5 = 1, 10 = 4, All = 2, X = 3). */
    val DEPOSIT_QUANTITY = linkedMapOf(35 to 0, 36 to 1, 37 to 4, 38 to 3, 39 to 2)
    val DEPOSIT_QUANTITY_LABEL = mapOf(35 to "1", 36 to "5", 37 to "10", 38 to "X", 39 to "All")
    /** The steelborder of frame 1 (43..54, title 44, close last). */
    const val DEPOSIT_CLOSE = 54
    const val DEPOSIT_FIRST = 55
    /** Per worn slot (in [DEPOSIT_WORN] order): background +0, item +1, empty-slot icon +2. */
    fun depositWornItem(k: Int) = DEPOSIT_FIRST + 3 * k + 1
    fun depositWornIcon(k: Int) = DEPOSIT_FIRST + 3 * k + 2
    /** The 4x7 inventory grid layer (667 script 150 / 153: 162x248 = OSRS 42 x 36 cells) at (16, 8) in inventory 24. */
    const val DEPOSIT_GRID = DEPOSIT_FIRST + 33
    /** Deposit buttons 30 / 31 / 32: 9 grey tiles + the bankbuttons icon each. */
    const val DEPOSIT_QUANTITY_FIRST = DEPOSIT_GRID + 1 + 30
    /** The red "on" layer of quantity button [button] (35..39): 21 components each, as 125. */
    fun depositQuantityOn(button: Int) = DEPOSIT_QUANTITY_FIRST + 21 * (button - 35) + 10
    const val DEPOSIT_END = DEPOSIT_QUANTITY_FIRST + 21 * 5

    // ---- 430 itemsets_side (190x261, the inventory tab beside 451): slot i = SIDE_SETS_FIRST + i ----
    const val SIDE_SETS_FIRST = 1

    // ---- 14 bankpin_settings (488x322; steelborder 227 on 1, steelbox 392 on 3 / 11 / 16 / 28 / 31 / 34) ----
    /** OSRS 14: settings view 0, status 6, recovery 8, login line 9/10, message 14; layers 18 (no PIN: 19 set, 20 recovery),
     *  21 (PIN: 22 change, 23 delete, 24 recovery, 25 logout), 26 (pending: 27 cancel); confirm view 28: question 30, yes 31 (text
     *  33), no 34 (text 36). */
    const val PIN_VIEW = 0
    const val PIN_CONFIRM = 28
    val PIN_BUTTONS = listOf(19, 20, 22, 23, 24, 25, 27, 31, 34)
    /** The steelborder of frame 1 (37..48, close last), then 6 steelboxes of 8 = 49..96. */
    const val PIN_CLOSE = 48
    const val PIN_END = 97

    // ---- 464 ge_pricechecker (480x314, [clientscript,ge_pricechecker_init] 784 / [proc,ge_pricechecker_redraw] 787) ----
    /** OSRS 464: items 2 (444x222), scrollbar 3, search button 5 ("Search for item", its item 8, icon 9), "Add all" 10, output 12. */
    const val PRICE_ITEMS = 2
    const val PRICE_SCROLLBAR = 3
    const val PRICE_SEARCH = 5
    const val PRICE_SEARCH_ITEM = 8
    const val PRICE_SEARCH_ICON = 9
    const val PRICE_ADD_ALL = 10
    const val PRICE_OUTPUT = 12
    /** The steelborder of frame 1 (13..24, close last). */
    const val PRICE_CLOSE = 24
    const val PRICE_FIRST = 25
    const val PRICE_SLOTS = 28
    const val PRICE_STEP = 89
    const val PRICE_ROW = 67
    /** Slot [i]'s item graphic and its price text. */
    fun priceItem(i: Int) = PRICE_FIRST + i
    fun priceText(i: Int) = PRICE_FIRST + PRICE_SLOTS + i
    const val PRICE_END = PRICE_FIRST + 2 * PRICE_SLOTS

    // ---- 728 popout + 894 hiscores (DMM-OSRS-GELIJK 03, 10-12): the OSRS in-game Hiscores panel ----
    // OSRS opens hiscores 894 into popout:container (728:9); the popout frame (728:5, tradebacking + v2_stone_borders) and its
    // tab buttons (728:6) are drawn by [clientscript,popout_init]-family scripts. Here: content_desktop 4 shown, content_mobile 7
    // hidden, the universe a fixed 312 wide (894 content 264 + the 48 of container 9) docked on the right of the main screen.
    const val POPOUT_GROUP = 728
    const val POPOUT_CONTAINER = 9
    const val POPOUT_WIDTH = 264 + 48
    const val HISC_GROUP = 894
    /** 894 layers: scrollbar 5, container 6, skills 7, activities 8, bosses 9, type dropdown 10, name input 13, lookup toggle 18. */
    const val HISC_SCROLLBAR = 5
    const val HISC_CONTAINER = 6
    const val HISC_SKILLS = 7
    const val HISC_DROPDOWN = 10
    const val HISC_INPUT = 13
    const val HISC_TOGGLE = 18
    /** [proc,hiscores_content_position]: the sections start at 126; skills = header 33 + 10, 8 rows of 30, combat/overall 41 + 10. */
    const val HISC_SKILLS_Y = 126
    const val HISC_SKILLS_H = 43 + 8 * 30 + 41 + 10
    const val HISC_FIRST = 35 // 31..34 = the thinboxes ([proc,thinbox] 714) of the hidden dropdown panels 20 and 28
    /** Dropdown 10: backing, 2 rectangles, arrow, type text, type icon. */
    const val HISC_TYPE_TEXT = HISC_FIRST + 4
    /** Name input 13: 2 rectangles, then the text the 667 client shows instead of the OSRS input field. */
    const val HISC_NAME_TEXT = HISC_FIRST + 8
    /** Lookup toggle 18: the stone button (9), then its text. */
    const val HISC_TOGGLE_TEXT = HISC_FIRST + 18
    /** Skills header (graphic, 2 rectangles, "Skills", arrow icon) + body (graphic, 2 rectangles) = 8. */
    const val HISC_HEADER_FIRST = HISC_TOGGLE_TEXT + 1
    const val HISC_ENTRY_FIRST = HISC_HEADER_FIRST + 8
    /** OSRS enum_5624 order (hiscores_skill_info) -> (name, staticon sprite). Slot 23 Sailing = our Summoning (local sprite 222). */
    val HISC_SKILLS_ORDER = listOf(
        "Attack" to 197, "Hitpoints" to 203, "Mining" to 209, "Strength" to 198, "Agility" to 204, "Smithing" to 210,
        "Defence" to 199, "Herblore" to 205, "Fishing" to 211, "Ranged" to 200, "Thieving" to 206, "Cooking" to 212,
        "Prayer" to 201, "Crafting" to 207, "Firemaking" to 213, "Magic" to 202, "Fletching" to 208, "Woodcutting" to 214,
        "Runecraft" to 215, "Slayer" to 216, "Farming" to 217, "Construction" to 221, "Hunter" to 220, "Summoning" to LOCAL_SPRITE + 222)
    /** Per skill k: icon, level text, hit layer (op 1 = the OSRS tooltip line, set by the server). */
    fun hiscIcon(k: Int) = HISC_ENTRY_FIRST + 3 * k
    fun hiscLevel(k: Int) = HISC_ENTRY_FIRST + 3 * k + 1
    fun hiscHit(k: Int) = HISC_ENTRY_FIRST + 3 * k + 2
    /** Combat (k = 24) and Overall (k = 25) use the same three. */
    const val HISC_COMBAT = 24
    const val HISC_OVERALL = 25
    const val HISC_END = HISC_ENTRY_FIRST + 3 * 26
    // DMM-OSRS-GELIJK 46 (10-12): Activities 8 ([proc,hiscores_activities_setup] 7478, enum_5625) and Bosses 9 ([proc,
    // hiscores_bosses_setup], enum_5626): the same header (8) + per entry icon / score text / hit layer (3) in 3 columns of 78.
    const val HISC_ACTIVITIES = 8
    const val HISC_BOSSES = 9
    /** enum_5625 (hiscores_activity_info: activityname, activityicon = icon_activities_25x25,n). */
    val HISC_ACTIVITIES_ORDER = listOf(
        "Clues" to 5853, "Colosseum Glory" to 5862, "Collections Logged" to 6390, "League Points" to 5857, "LMS - Rank" to 5856,
        "Soul Wars Zeal" to 5858, "Rifts Closed" to 5860, "Bounty Hunter - Rogue" to 5855, "Bounty Hunter - Hunter" to 5854,
        "PvP Arena - Rank" to 5859)
    /** enum_5626 (hiscores_bosses_info: bossname, bossicon = icon_boss_25x25,n). */
    val HISC_BOSSES_ORDER = listOf(
        "Abyssal Sire" to 4276, "Alchemical Hydra" to 4289, "Amoxliatl" to 5639, "Araxxor" to 5638, "Artio" to 5622,
        "Barrows Chests" to 4267, "Bryophyta chests opened" to 4262, "Callisto" to 5622, "Calvar'ion" to 5623,
        "Cerberus" to 4280, "Brutus" to 6352, "Chambers of Xeric" to 4288, "Chambers of Xeric: Challenge Mode" to 4296,
        "Chaos Elemental" to 5621, "Chaos Fanatic" to 5625, "Commander Zilyana" to 4284, "Corporeal Beast" to 4287,
        "Crazy Archaeologist" to 5626, "Dagannoth Prime" to 4294, "Dagannoth Rex" to 4293, "Dagannoth Supreme" to 4292,
        "Deranged Archaeologist" to 5627, "Doom of Mokhaiotl: Deep delves" to 6347, "Duke Sucellus" to 5632,
        "The Fractured Archive" to 8360, "General Graardor" to 4282, "Giant Mole" to 4263, "Grotesque Guardians" to 4264,
        "Hespori" to 4271, "Kalphite Queen" to 4270, "King Black Dragon" to 4274, "Kraken" to 4275, "Kree'Arra" to 4285,
        "K'ril Tsutsaroth" to 4283, "Lunar Chests" to 5637, "Mad Angel" to 8359, "Maggot King" to 8358, "Mimic" to 4260,
        "Nex" to 4291, "Nightmare" to 4286, "Phosani's Nightmare" to 4286, "Obor chests opened" to 4261,
        "Phantom Muspah" to 4299, "Sarachnis" to 4269, "Scorpia" to 5628, "Scurrius" to 5635, "Shellbane Gryphon" to 6349,
        "Skotizo" to 4272, "Sol Heredit" to 5636, "Spindel" to 5624, "Tempoross" to 4265, "The Gauntlet" to 4278,
        "The Corrupted Gauntlet" to 4295, "The Hueycoatl" to 5640, "The Leviathan" to 5633, "The Royal Titans" to 6345,
        "The Whisperer" to 5631, "Theatre of Blood" to 4290, "Theatre of Blood: Hard Mode" to 4290,
        "Thermonuclear Smoke Devil" to 4277, "Tombs of Amascut" to 4297, "Tombs of Amascut: Expert Mode" to 4298,
        "TzKal-Zuk" to 5630, "TzTok-Jad" to 5629, "Vardorvis" to 5634, "Venenatis" to 5624, "Vet'ion" to 5623, "Vorkath" to 4281,
        "Wintertodt" to 4266, "Yama" to 6346, "Zalcano" to 4273, "Zulrah" to 4279)
    /** Section height: header 43, full rows of 30, a part row 30, then 10 ([proc,hiscores_activities_setup]). */
    fun hiscSectionH(n: Int) = 43 + (n + 2) / 3 * 30 + 10
    val HISC_ACTIVITIES_H = hiscSectionH(10)
    val HISC_BOSSES_H = hiscSectionH(72)
    const val HISC_ACT_FIRST = HISC_END + 8
    const val HISC_ACT_END = HISC_ACT_FIRST + 3 * 10
    const val HISC_BOSS_FIRST = HISC_ACT_END + 8
    const val HISC_BOSS_END = HISC_BOSS_FIRST + 3 * 72
    /** Activity / boss k: icon, score text, hit layer. */
    fun hiscActText(k: Int) = HISC_ACT_FIRST + 3 * k + 1
    fun hiscActHit(k: Int) = HISC_ACT_FIRST + 3 * k + 2
    fun hiscBossText(k: Int) = HISC_BOSS_FIRST + 3 * k + 1
    fun hiscBossHit(k: Int) = HISC_BOSS_FIRST + 3 * k + 2
    const val SIDE_ICONS_0 = 168
    const val SIDE_ICONS_1 = 898
    const val HISCORES_ICON_DEADMAN = 5686
    const val SCROLLBAR_V2_1 = 788
    const val ICON_TRACKER_OPEN = 4917

    fun append(group: Int, list: MutableList<C>, sprites: MutableSet<Int>, extras: MutableList<String>, reports: MutableList<String>,
               font: (Int) -> Int) {
        var next = list.maxOf { it.id } + 1
        fun add(c: C): Int { list += c; return c.id }
        fun frame(p: Int, w: Int, h: Int) {
            fun s(x: Int, y: Int, sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                sprites += sprite
                add(C(next++, 5, x, y, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
            }
            s(0, 0, 2, 2, 1, 1, 1, 1, TRADEBACKING_LIGHT)
            s(0, 0, 9, 9, 0, 0, 0, 0, STONE_OUT[0]); s(w - 9, 0, 9, 9, 0, 0, 0, 0, STONE_OUT[1])
            s(0, h - 9, 9, 9, 0, 0, 0, 0, STONE_OUT[2]); s(w - 9, h - 9, 9, 9, 0, 0, 0, 0, STONE_OUT[3])
            s(0, 9, 9, h - 18, 0, 0, 0, 0, STONE_OUT[4]); s(9, 0, w - 18, 9, 0, 0, 0, 0, STONE_OUT[5])
            s(w - 9, 9, 9, h - 18, 0, 0, 0, 0, STONE_OUT[6]); s(9, h - 9, w - 18, 9, 0, 0, 0, 0, STONE_OUT[7])
        }
        fun withOps(id: Int, ops: List<String>, opBase: String = "") {
            val index = list.indexOfFirst { it.id == id }
            val o = list[index]
            list[index] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, o.scrollW, o.scrollH,
                o.noClickThrough, ops = ops, opBase = opBase)
        }
        /** A ported component with another visibility / size / width mode, every other field kept (DMM-OSRS-GELIJK 03). */
        fun patch(id: Int, hidden: Boolean? = null, y: Int? = null, w: Int? = null, h: Int? = null, wMode: Int? = null) {
            val index = list.indexOfFirst { it.id == id }
            val o = list[index]
            list[index] = C(o.id, o.type, o.x, y ?: o.y, w ?: o.w, h ?: o.h, o.parent, wMode ?: o.wMode, o.hMode, o.xMode, o.yMode,
                hidden ?: o.hidden, o.scrollW, o.scrollH, o.noClickThrough, o.sprite, o.tiling, o.opacity, o.font, o.text, o.lineHeight,
                o.alignX, o.alignY, o.shadow, o.colour, o.filled, o.lineWidth, o.ops, o.opBase, o.model, o.originX, o.originY, o.xan,
                o.yan, o.zan, o.zoom, o.ortho, o.flipH, o.mouseOver, o.mouseLeave, o.scrollbarFor, o.outline, o.graphicShadow)
        }
        fun ops(verb: String, multi: Boolean) =
            (if (multi) listOf("$verb-1", "$verb-5", "$verb-X", "$verb-All") else listOf(verb, "", "", "")) + List(5) { "" } + "Examine"
        when (group) {
            94 -> {
                // chatchannel_setup (480x305), INTERFACES-OSRS-GROOTTE/36 (besluit eigenaar 09-12: 'OSRS-venster + LootShare/CoinShare').
                // [proc,stoneborder] on the frame 94:3 (title "Chat-channel Setup", int 0 = with close button): the same parts as 475.
                val w = 480; val h = 305
                fun s(x: Int, y: Int, sw: Int, sh: Int, sprite: Int, p: Int = 3, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0,
                      ops: List<String> = emptyList()) {
                    sprites += sprite
                    add(C(next++, 5, x, y, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true, ops = ops))
                }
                val frame = next
                s(1, 1, w - 2, h - 2, 297)
                add(C(next++, 4, 6, 6, w - 12, 23, 3, 0, 0, 0, 0, false, font = font(496), text = "Chat-channel Setup", alignX = 1, alignY = 1,
                    shadow = true, colour = 0xff981f))
                s(0, 0, 32, 32, 824); s(w - 32, 0, 32, 32, 825); s(0, h - 32, 32, 32, 826); s(w - 32, h - 32, 32, 32, 827)
                s(32, -13, w - 64, 32, 820); s(32, h - 20, w - 64, 32, 822); s(-13, 32, 32, h - 64, 821); s(w - 20, 32, 32, h - 64, 823)
                s(0, 17, 32, 32, 829); s(w - 32, 17, 32, 32, 830); s(11, 15, w - 22, 32, 828)
                val close = next
                s(w - 26, 10, 16, 16, 831, ops = listOf("Close"))
                // [proc,v2_stone_button_filled] 134 on prefix/enter/talk/kick_gfx (145x45) = tradebacking (297, size minus 2, centred) +
                // v2_stone_button,0..7 (913-920), as 451's filter button; the three extra rows (LootShare, CoinShare, Clan Wars: 145x19) the same.
                fun stoneButton(p: Int, bw: Int, bh: Int) {
                    s(0, 0, 2, 2, 297, p, 1, 1, 1, 1)
                    s(0, 0, 9, 9, 913, p); s(bw - 9, 0, 9, 9, 914, p)
                    s(0, bh - 9, 9, 9, 915, p); s(bw - 9, bh - 9, 9, 9, 916, p)
                    s(0, 9, 9, bh - 18, 917, p); s(9, 0, bw - 18, 9, 918, p)
                    s(bw - 9, 9, 9, bh - 18, 919, p); s(9, bh - 9, bw - 18, 9, 920, p)
                }
                val buttons = next
                for (b in FC_BUTTON_LAYERS) stoneButton(b, 145, 45)
                // The value texts (opt_*): [proc,chatchannel_setup_build] writes them white; the server sets the text (IF_SETTEXT).
                for (t in FC_VALUE_TEXTS) {
                    val i = list.indexOfFirst { it.id == t }
                    val o = list[i]
                    list[i] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, o.scrollW, o.scrollH,
                        o.noClickThrough, o.sprite, o.tiling, o.opacity, o.font, o.text, o.lineHeight, o.alignX, o.alignY, o.shadow, 0xffffff,
                        o.filled, o.lineWidth, o.ops, o.opBase)
                }
                // The extra rows in the place of the instructions text (94:8, hidden), one line '<label>: <value>' each: LootShare,
                // CoinShare (owner 09-12) and Clan Wars (CLAN-OF-FC-WEG/06, owner 10-12). Panel 7 is 256 high and the four OSRS
                // buttons end at 195, so three rows of 19 (199/218/237) fill the rest; p11 (494) fits one line in 19.
                patch(8, hidden = true)
                val extra = next
                for ((row, opsList) in listOf(199 to FC_LOOT_OPS, 218 to listOf("Toggle CoinShare"), 237 to FC_WAR_OPS)) {
                    val layer = next
                    add(C(next++, 0, 0, row, 0, 19, 7, 1, 0, 1, 0, false))
                    stoneButton(layer, 145, 19)
                    add(C(next++, 4, 0, row, 0, 19, 7, 1, 0, 1, 0, false, font = font(494), text = "", alignX = 1, alignY = 1, shadow = true,
                        colour = 0xffffff, ops = opsList))
                }
                // Sort header (94:25 Name / 94:26 Rank): static p11 labels; the sorting itself (chatchannel_setup_sortbutton) is not rebuilt.
                val sort = next
                for ((p, label) in listOf(25 to "Name", 26 to "Rank")) add(C(next++, 4, 0, 0, 0, 0, p, 1, 1, 1, 1, false, font = font(494),
                    text = label, alignX = 1, alignY = 1, shadow = true, colour = 0xff981f))
                // The friend list 94:28: the 667 friend list (1108's 1892 -> 1895, copied with 1108's components mapped onto 94's,
                // [FRIENDLIST_SOURCES]) runs as its onLoad with the scrollbar 94:29; 94:30 holds the hover tooltip (as 1108:34).
                list.first { it.id == 28 }.onLoad = listOf(FRIENDLIST_SOURCES.keys.first(), DeathsOfficeInterfaceImportTool.EVENT_COM,
                    OsrsInterfacePortTool.LOCAL_COMPONENT - 29)
                val t = list.indexOfFirst { it.id == 30 }
                list[t].let { o -> list[t] = C(o.id, 0, 0, 0, w, h, o.parent, 0, 0, 1, 1, false) }
                check(extra + 33 == sort) { "94 extra rows ${sort - extra}" }
                check(close == FC_CLOSE && extra + 10 == FC_LOOT && extra + 21 == FC_COIN && extra + 32 == FC_WAR) { "94 ids close=$close extra=$extra" }
                extras += "stoneborder frame=$frame..${close - 1} close=$close (op Close) | stone buttons $buttons..${extra - 1} | " +
                    "loot row layer=$extra text=${extra + 10} | coin row layer=${extra + 11} text=${extra + 21} | " +
                    "clan wars row layer=${extra + 22} text=${extra + 32} | sort labels $sort..${sort + 1} | " +
                    "list 28 onLoad friend list (scrollbar 29, tooltip 30)"
                reports += "94 stone button hover (v2_stone_button_out_filled), sort buttons and the instructions text (94:8, replaced by " +
                    "the LootShare/CoinShare rows) not rebuilt; the friend rows are 667's (1895)"
            }
            125 -> {
                val first = next
                for (t in MAIN_TOOLS) {
                    withOps(t, ops("Remove", t >= 14))
                    frame(t, 108, 60)
                    add(C(next++, 4, 0, 3, 0, 16, t, 1, 0, 1, 0, false, font = font(494), alignX = 1, alignY = 0, shadow = true, colour = 0xbb0000))
                    add(C(next++, 4, 10, 0, 10, 0, t, 1, 1, 1, 2, false, font = font(494), alignX = 0, alignY = 1, shadow = true, colour = 0xbb0000))
                    add(C(next++, 5, 10, 20, 36, 32, t, 0, 0, 2, 0, false, outline = 1, graphicShadow = 0x333333))
                }
                extras += "tools (2749) components=$first..${next - 1} (per OSRS layer 8+k: 9 frame, name, count, item = 12 each from $first + 12k)"
                val header = next
                sprites += STEELBORDER2_0
                add(C(next++, 5, 0, -10, 0, 20, 3, 1, 0, 1, 0, false, sprite = STEELBORDER2_0, tiling = true))
                add(C(next++, 4, 20, 5, 140, 36, 3, 0, 0, 3, 1, false, font = font(495), text = "Withdrawal / Storage<br>Quantity", alignX = 1,
                    alignY = 1, shadow = true, colour = 0xff981f))
                val buttons = next
                for ((b, label) in QUANTITY) {
                    withOps(b, listOf("Default quantity: <col=ff9040>$label</col>"))
                    for ((layerHidden, tiles) in listOf(false to BUTTON_GREY, true to BUTTON_RED)) {
                        val layer = add(C(next++, 0, 0, 0, 0, 0, b, 1, 1, 1, 1, layerHidden))
                        val pos = listOf(
                            intArrayOf(0, 0, 6, 6, 0, 0, 0, 0), intArrayOf(6, 0, 12, 6, 1, 0, 0, 0), intArrayOf(0, 0, 6, 6, 0, 0, 2, 0),
                            intArrayOf(0, 6, 6, 12, 0, 1, 0, 0), intArrayOf(6, 6, 12, 12, 1, 1, 0, 0), intArrayOf(0, 6, 6, 12, 0, 1, 2, 0),
                            intArrayOf(0, 0, 6, 6, 0, 0, 0, 2), intArrayOf(6, 0, 12, 6, 1, 0, 0, 2), intArrayOf(0, 0, 6, 6, 0, 0, 2, 2))
                        tiles.forEachIndexed { k, sprite ->
                            val q = pos[k]
                            sprites += sprite
                            add(C(next++, 5, q[0], q[1], q[2], q[3], layer, q[4], q[5], q[6], q[7], false, sprite = sprite, tiling = k % 2 == 1 || k == 4))
                        }
                    }
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 1, 1, false, font = font(495), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xff981f))
                }
                extras += "quantity header components=$header..${buttons - 1} | quantity buttons components=$buttons..${next - 1} " +
                    "(per button 4+k: off layer, 9 grey, on layer (hidden), 9 red, text = 21 each from $buttons + 21k; on layer = $buttons + 21k + 10)"
                reports += "125 stone buttons: mouse-over swap to v2_stone_button_in (2749 onMouseRepeat) not rebuilt"
            }
            211 -> {
                // [proc,poh_menagerie_drawlist] 641 / [proc,poh_menagerie_drawpet] 642: pet i of the list 211:7 (258 wide) at
                // ((258 - 6*36)/5 + 36 = 44) * (i % 6), 40 * (i / 6), 36x32, outline 1, shadow 0x333333, op 1 "Take", op 10 "Examine".
                // 72 slots (our pet house holds 72), hidden; the server sets the objects (IF_SETOBJECT + opbase) and shows them.
                val first = next
                for (i in 0 until 72) add(C(next++, 5, 44 * (i % 6), 40 * (i / 6), 36, 32, 7, 0, 0, 0, 0, true,
                    ops = listOf("Take") + List(8) { "" } + "Examine", outline = 1, graphicShadow = 0x333333))
                list.first { it.id == 7 }.scrollH = 12 * 40
                list.first { it.id == 8 }.scrollbarFor = 7
                // [clientscript,poh_menagerie_initroaming] 643 in 211:9 (280x20, op "Toggle"): radio 17x17 at (0, 3) - radio_buttons,1 (8379)
                // when %poh_menagerie_closed = 1, else ,2 (8380); "Allow pets to roam" p12 0xff981f left/centre at (22, 3) 258x17.
                val radio = next
                sprites += 8379; sprites += 8380
                add(C(next++, 5, 0, 3, 17, 17, 9, 0, 0, 0, 0, false, sprite = 8380))
                add(C(next++, 5, 0, 3, 17, 17, 9, 0, 0, 0, 0, true, sprite = 8379))
                add(C(next++, 4, 22, 3, 258, 17, 9, 0, 0, 0, 0, false, font = font(495), text = "Allow pets to roam", alignX = 0, alignY = 1,
                    colour = 0xff981f))
                extras += "pet slots (641/642) components=$first..${radio - 1} (pet i = $first + i) | roaming radio open=$radio closed=${radio + 1} " +
                    "text=${radio + 2} | scrollbar 8 -> list 7 (scrollHeight 480)"
                reports += "211 roaming text: hover colour swap to white not rebuilt; list scroll size fixed at 12 rows (OSRS: content height)"
            }
            875 -> {
                // [clientscript,reportabuse_init] 5084 (OSRS 'Report' in the chatbox, 519x142 parchment 1017).
                fun replace(id: Int, f: (C) -> C) { val i = list.indexOfFirst { it.id == id }; list[i] = f(list[i]) }
                fun text(id: Int, t: String) = replace(id) { o -> C(o.id, 4, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode,
                    o.hidden, font = o.font, text = t, lineHeight = o.lineHeight, alignX = o.alignX, alignY = o.alignY, shadow = o.shadow, colour = o.colour) }
                // [proc,reportabuse_hint_set](0), [proc,reportabuse_name_set] with an empty name.
                text(3, "This form is for reporting players who are breaking the game's rules.<br>Using it sends us a snapshot of the last " +
                    "minute of activity.<br>Enter the name of the offending player, then click <col=7f0000>Next</col>.")
                text(4, "<col=0000ff>|</col>")
                text(7, "<col=6f6f6f>Recent chat from the named player will be shown here.</col>")
                // [proc,beige_stone_button_init] / beige_stone_button_draw 5109 / beige_stone_button_out 2045: tradebacking_beige 1545 +
                // v2_stone_button_out,8..15 (1554-1561) + p12 0x403020 centred text (size minus 2); op 1 = the label.
                val beige = next
                for ((b, label) in listOf(5 to "Next", 6 to "Illegal / harmful content", 14 to "Check Name", 22 to "Illegal / harmful content")) {
                    withOps(b, listOf(label))
                    fun s(x: Int, y: Int, sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, x, y, sw, sh, b, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(0, 0, 2, 2, 1, 1, 1, 1, 1545)
                    s(0, 0, 9, 9, 0, 0, 0, 0, 1554); s(0, 0, 9, 9, 0, 0, 2, 0, 1555)
                    s(0, 0, 9, 9, 0, 0, 0, 2, 1556); s(0, 0, 9, 9, 0, 0, 2, 2, 1557)
                    s(0, 0, 9, 18, 0, 1, 0, 1, 1558); s(0, 0, 18, 9, 1, 0, 1, 0, 1559)
                    s(0, 0, 9, 18, 0, 1, 2, 1, 1560); s(0, 0, 18, 9, 1, 0, 1, 2, 1561)
                    add(C(next++, 4, 0, 0, 2, 2, b, 1, 1, 1, 1, false, font = font(495), text = label, alignX = 1, alignY = 1, colour = 0x403020))
                }
                // [proc,reportabuse_toggle_set] 5098 for 10 'Mute player' (moderators only, hidden) and 11 'Add player to Ignore list':
                // a white rect (trans 255), radio_buttons,6 (on, 8384) / ,5 (off, 8383) 17x17 trans 50 left/centre - both, the server
                // hides one - and the label (p12 0x403020, size minus 22, right/centre); op 1 "Change".
                val toggles = next
                for ((t, label) in listOf(10 to "Mute player", 11 to "Add player to Ignore list")) {
                    withOps(t, listOf("Change"), "<col=ff9040>$label</col>")
                    sprites += 8384; sprites += 8383
                    add(C(next++, 3, 0, 0, 0, 0, t, 1, 1, 1, 1, false, colour = 0xffffff, filled = true, opacity = 255))
                    add(C(next++, 5, 0, 0, 17, 17, t, 0, 0, 0, 1, false, sprite = 8384, opacity = 50))
                    add(C(next++, 5, 0, 0, 17, 17, t, 0, 0, 0, 1, true, sprite = 8383, opacity = 50))
                    add(C(next++, 4, 0, 0, 22, 0, t, 1, 1, 2, 1, false, font = font(495), text = label, alignX = 0, alignY = 1, colour = 0x403020))
                }
                // [proc,reportabuse_rule_init] 5103: rule r in 875:19, 19 high: a white filled rect (trans 240 even / 255 odd) with op 1
                // "Report for" + opbase the rule, the key (1-9, then enum_1401 A-I) 20 wide left p12 0x605040 and the rule right p12 0x302010.
                val rules = next
                RULES.forEachIndexed { r, rule ->
                    add(C(next++, 3, 0, r * 19, 0, 19, 19, 1, 0, 1, 0, false, colour = 0xffffff, filled = true, opacity = if (r % 2 == 0) 240 else 255,
                        ops = listOf("Report for"), opBase = "<col=ff9040>$rule</col>"))
                    add(C(next++, 4, 0, r * 19, 20, 19, 19, 0, 0, 0, 0, false, font = font(495), text = if (r < 9) "${r + 1}" else "${'A' + (r - 9)}",
                        alignX = 1, alignY = 1, colour = 0x605040))
                    add(C(next++, 4, 0, r * 19, 20, 19, 19, 1, 0, 2, 0, false, font = font(495), text = rule, alignX = 1, alignY = 1, colour = 0x302010))
                }
                list.first { it.id == 19 }.scrollH = RULES.size * 19
                list.first { it.id == 20 }.scrollbarFor = 19
                // [clientscript,reportabuse_closebutton] 5086: close_buttons,6 (541), op Close.
                sprites += 541
                replace(23) { o -> C(o.id, 5, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, sprite = 541, ops = listOf("Close")) }
                extras += "beige buttons components=$beige..${toggles - 1} (next 5, illegal1 6, back 14, illegal2 22: 10 each) | toggles=$toggles..${rules - 1} " +
                    "(mute 10, ignore 11: rect, on, off, text = 4 each) | rules=$rules..${next - 1} (rule r: rect $rules + 3r, key, text; ${RULES.size} rules)"
                reports += "875 name typing (onKey 5088), recent chat (onChatTransmit) and button/rule hover not rebuilt - the server asks the name and fills it"
            }
            402 -> {
                // ge_collect (Collection Box, 460x247) - [proc,ge_collect_initslot] 789 per slot layer 5..12 (100x74), in creation order:
                // tradebacking_light tile; ge_itembackdrop,0 (1120) 40x36 at (8, h-44) and (w-48, h-44); the two items 36x32 at (10, h-42)
                // and (w-46, h-42) (outline 1, shadow 0x333333; hidden until the server sets an object + ops, [proc,ge_collect_drawitem]);
                // [proc,stonepanel](-1) = v2_borders_slim,0..7 (987-994); the status bar ([proc,ge_status_drawbar] 812): black outline
                // (8,8 w-60 x 18), dark fill (9,9 w-62 x 16, trans 200), the bar (9,9 0 x 16, colour/width by [BAR_SOURCE]), two shadow
                // strips; the buy/sell icon box (w-50,8 20x18: dark fill + ge_smallicons,6/7 1118/1119) and the item model box (w-28,8).
                // collect_inv 3 / collect_bank 4 ([proc,ge_collect_all_init] 141): combatboxesmed,0 (812) + p11 centred text, op 1.
                val first = next
                for (slot in COLLECT_SLOTS) {
                    val w = 100; val h = 74; val bar = w - 60
                    fun g(x: Int, y: Int, gw: Int, gh: Int, sprite: Int = -1, tiling: Boolean = false, wm: Int = 0, hm: Int = 0,
                          hidden: Boolean = false, ops: List<String> = emptyList(), outline: Int = 0, shadow: Int = 0) {
                        if (sprite >= 0) sprites += sprite
                        add(C(next++, 5, x, y, gw, gh, slot, wm, hm, 0, 0, hidden, sprite = sprite, tiling = tiling, ops = ops,
                            outline = outline, graphicShadow = shadow))
                    }
                    fun r(x: Int, y: Int, rw: Int, rh: Int, filled: Boolean, opacity: Int, hidden: Boolean = false) =
                        add(C(next++, 3, x, y, rw, rh, slot, 0, 0, 0, 0, hidden, colour = 0, filled = filled, opacity = opacity))
                    g(0, 0, 0, 0, TRADEBACKING_LIGHT, tiling = true, wm = 1, hm = 1)
                    g(8, h - 44, 40, 36, GE_ITEMBACKDROP); g(w - 48, h - 44, 40, 36, GE_ITEMBACKDROP)
                    val itemOps = listOf("Collect", "", "Bank") + List(6) { "" } + "Examine"
                    g(10, h - 42, 36, 32, hidden = true, ops = itemOps, outline = 1, shadow = 0x333333)
                    g(w - 46, h - 42, 36, 32, hidden = true, ops = itemOps, outline = 1, shadow = 0x333333)
                    val iw = w - 32; val ih = h - 32
                    g(16, -13, iw, 32, BORDERS_SLIM[0], tiling = true); g(16, h - 20, iw, 32, BORDERS_SLIM[2], tiling = true)
                    g(-14, 16, 32, ih, BORDERS_SLIM[1], tiling = true); g(w - 20, 16, 32, ih, BORDERS_SLIM[3], tiling = true)
                    g(0, 0, 32, 32, BORDERS_SLIM[4]); g(iw, 0, 32, 32, BORDERS_SLIM[5])
                    g(0, ih, 32, 32, BORDERS_SLIM[6]); g(iw, ih, 32, 32, BORDERS_SLIM[7])
                    r(8, 8, bar, 18, false, 0)
                    r(9, 9, bar - 2, 16, true, 200)
                    r(9, 9, 0, 16, true, 0, hidden = true)
                    r(9, 9, bar - 2, 3, true, 200)
                    r(9, 12, 3, 13, true, 200)
                    r(w - 50, 8, 20, 18, true, 200)
                    g(w - 50, 8, 20, 18, GE_SMALLICONS_BUY, hidden = true)
                    g(w - 50, 8, 20, 18, GE_SMALLICONS_SELL, hidden = true)
                    r(w - 28, 8, 20, 18, true, 200)
                    add(C(next++, 6, w - 28, 8, 20, 18, slot, 0, 0, 0, 0, true))
                }
                check(next - first == COLLECT_SLOTS.size * COLLECT_PER_SLOT) { "402 slot components ${next - first}" }
                val buttons = next
                for ((b, pair) in listOf(3 to ("Inventory" to "Collect to inventory"), 4 to ("Bank" to "Collect to bank"))) {
                    withOps(b, listOf(pair.second))
                    sprites += COMBATBOXESMED
                    add(C(next++, 5, 0, 0, 0, 0, b, 1, 1, 0, 0, false, sprite = COMBATBOXESMED))
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 0, 0, false, font = font(494), text = pair.first, alignX = 1, alignY = 1, shadow = true,
                        colour = 0x7f7f7f))
                }
                extras += "collect slots (789) components=$first..${buttons - 1} (OSRS slot layer 5+s: $COLLECT_PER_SLOT each from $first + " +
                    "${COLLECT_PER_SLOT}s: +3 left item, +4 right item, +15 bar, +19 buy icon, +20 sell icon, +22 model) | buttons inv=$buttons..${buttons + 1} " +
                    "bank=${buttons + 2}..${buttons + 3} (graphic, text)"
                reports += "402 tooltip (Buying/Selling + n / total, tooltip_mouserepeat), item backdrop hover swap (ge_itembackdrop,1) and " +
                    "'Lots!' text not rebuilt; the server writes the offer line in the item op base"
            }
            475 -> {
                // wilderness_warningscreen (375x245). [proc,stoneborder] 711 on the frame 475:2 (title "", int 0 = with close button):
                // tradebacking (297) at 1,1 (w-2 x h-2), the title text, v2_stone_borders corners 4-7 (824-827), edges 0-3 (820-823),
                // the title bar 9/10/8 (829/830/828) and v2_stone_close_button,0 (831) 16x16 at (w-26, 10), op Close.
                val w = 375; val h = 245
                val frame = next
                fun s(x: Int, y: Int, sw: Int, sh: Int, sprite: Int, p: Int = 2, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0,
                      hidden: Boolean = false, ops: List<String> = emptyList()) {
                    sprites += sprite
                    add(C(next++, 5, x, y, sw, sh, p, wm, hm, xm, ym, hidden, sprite = sprite, tiling = true, ops = ops))
                }
                s(1, 1, w - 2, h - 2, 297)
                add(C(next++, 4, 6, 6, w - 12, 23, 2, 0, 0, 0, 0, false, font = font(496), text = "", alignX = 1, alignY = 1, shadow = true,
                    colour = 0xff981f))
                s(0, 0, 32, 32, 824); s(w - 32, 0, 32, 32, 825); s(0, h - 32, 32, 32, 826); s(w - 32, h - 32, 32, 32, 827)
                s(32, -13, w - 64, 32, 820); s(32, h - 20, w - 64, 32, 822); s(-13, 32, 32, h - 64, 821); s(w - 20, 32, 32, h - 64, 823)
                s(0, 17, 32, 32, 829); s(w - 32, 17, 32, 32, 830); s(11, 15, w - 22, 32, 828)
                val close = next
                s(w - 26, 10, 16, 16, 831, ops = listOf("Close"))
                // yes 475:11 / no 475:12 (90x56): [proc,cws_init_button] 1436 = wild_ditch_sign_button,0 (833, size minus 0, centred) +
                // b12 0xc8c8c8 shadowed centred text (size minus 6), op 1 = the label ("Enter Wilderness" / "Don't go", cws_init args).
                val buttons = next
                for ((b, label) in listOf(11 to "Enter Wilderness", 12 to "Don't go")) {
                    withOps(b, listOf(label))
                    s(0, 0, 0, 0, 833, p = b, wm = 1, hm = 1, xm = 1, ym = 1)
                    add(C(next++, 4, 0, 0, 6, 6, b, 1, 1, 1, 1, false, font = font(496), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xc8c8c8))
                }
                // toggle 475:13 ([clientscript,cws_init] 1435): a hidden rect, warning_icons,1 (941, warning on - op "Disable warning") or
                // ,2 (942, off - op "Enable warning") 19x19 left/centre ([proc,cws_set_toggle] 1439) - both, the server hides one - and
                // "Don't ask me this again" p12 0xff981f right/centre. Its width is parawidth + 26 at run time: fixed 160 here, centred.
                val t = list.indexOfFirst { it.id == 13 }
                list[t].let { o -> list[t] = C(o.id, 0, o.x, o.y, 160, o.h, o.parent, 0, o.hMode, 1, o.yMode, o.hidden) }
                val toggle = next
                add(C(next++, 3, 0, 0, 0, 0, 13, 1, 1, 0, 0, true, colour = 0xffffff, filled = true))
                s(0, 0, 19, 19, 941, p = 13, ym = 1)
                s(0, 0, 19, 19, 942, p = 13, ym = 1, hidden = true)
                add(C(next++, 4, 0, 0, 0, 0, 13, 1, 1, 2, 1, false, font = font(495), text = "Don't ask me this again", alignX = 2, alignY = 1,
                    shadow = true, colour = 0xff981f))
                extras += "stoneborder frame=$frame..${buttons - 1} close=$close (op Close) | buttons yes=$buttons..${buttons + 1} " +
                    "no=${buttons + 2}..${buttons + 3} (graphic, text) | toggle rect=$toggle on=${toggle + 1} off=${toggle + 2} text=${toggle + 3}"
                reports += "475 button/close/toggle hover swaps (wild_ditch_sign_button,1, cc_colour_swapper) not rebuilt; toggle width fixed 160"
            }
            451 -> {
                // itemsets (400x294). [proc,itemsets_build_sets] 8020: per set a graphic 36x32 in the itemlist 451:2 (364x214), outline 1,
                // shadow 0x333333, op 10 Examine; [proc,itemsets_draw] 8023 sets op 1 Pack / Contents and trans 0 / 130 ([ITEMSET_SOURCE]
                // from the server); [proc,script8024] lays them out 8 per row: x = (364 - 8*36)/7 + 36 = 46 per column, 48 per row,
                // scroll height = last row + 32. [ITEMSET_SLOTS] static slots, hidden; the server sets object, ops and position.
                val first = next
                for (i in 0 until ITEMSET_SLOTS) add(C(next++, 5, 46 * (i % 8), 48 * (i / 8), 36, 32, 2, 0, 0, 0, 0, true,
                    ops = listOf("Pack") + List(8) { "" } + "Examine", outline = 1, graphicShadow = 0x333333))
                list.first { it.id == 2 }.scrollH = 48 * ((ITEMSET_SLOTS - 1) / 8) + 32
                list.first { it.id == 3 }.scrollbarFor = 2
                // filter_button 451:7 (140x20): [proc,v2_stone_button_filled] 134 = tradebacking (297, size minus 2, centred) +
                // v2_stone_button,0..7 (913-920); then the p12 text, size minus 10, centred ([clientscript,itemsets_init] 822).
                val filter = next
                withOps(7, listOf("Filter"))
                fun s(x: Int, y: Int, sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                    sprites += sprite
                    add(C(next++, 5, x, y, sw, sh, 7, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                }
                val bw = 140; val bh = 20
                s(0, 0, 2, 2, 1, 1, 1, 1, 297)
                s(0, 0, 9, 9, 0, 0, 0, 0, 913); s(bw - 9, 0, 9, 9, 0, 0, 0, 0, 914)
                s(0, bh - 9, 9, 9, 0, 0, 0, 0, 915); s(bw - 9, bh - 9, 9, 9, 0, 0, 0, 0, 916)
                s(0, 9, 9, bh - 18, 0, 0, 0, 0, 917); s(9, 0, bw - 18, 9, 0, 0, 0, 0, 918)
                s(bw - 9, 9, 9, bh - 18, 0, 0, 0, 0, 919); s(9, bh - 9, bw - 18, 9, 0, 0, 0, 0, 920)
                add(C(next++, 4, 10, 0, 10, 0, 7, 1, 1, 1, 1, false, font = font(495), text = "Show <col=ffffff>craftable <col=ff981f>sets",
                    alignX = 1, alignY = 1, shadow = true, colour = 0xff981f))
                // [clientscript,itemsets_info_init] 2795 on 451:8.
                val info = list.indexOfFirst { it.id == 8 }
                list[info].let { o ->
                    list[info] = C(o.id, 4, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, font = o.font,
                        text = "Click on the sets above to pack your items into the set.<br>Click on sets in your inventory to unpack them.",
                        lineHeight = o.lineHeight, alignX = o.alignX, alignY = o.alignY, shadow = o.shadow, colour = o.colour)
                }
                extras += "item sets (8020) components=$first..${filter - 1} (set i = $first + i, $ITEMSET_SLOTS) | filter button 7: " +
                    "frame $filter..${next - 2}, text ${next - 1} | scrollbar 3 -> list 2"
                reports += "451 filter text hover swap (v2_stone_button_change_in) and pack click flash (cc_settrans_temporarily) not rebuilt; " +
                    "list scroll height fixed at $ITEMSET_SLOTS sets (OSRS: the shown sets)"
            }
            243 -> {
                // pest_rewardshop (490x320). Steelborder "Void Knights' Reward Options" (1) and thinbox (2) come from the port tool.
                check(next == PEST_FIRST) { "243 first appended component $next, expected $PEST_FIRST" }
                val p = PEST_OPTIONS
                fun t(x: Int, y: Int, w: Int, h: Int, f: Int, alignY: Int, ops: List<String> = emptyList()) =
                    add(C(next++, 4, x, y, w, h, p, 0, 0, 0, 0, false, font = font(f), alignX = 0, alignY = alignY, shadow = true,
                        colour = 0xff981f, ops = ops))
                for (s in PEST_SLOTS) {
                    check(next == PEST_BASE.getValue(s.key))
                    val nameW = PEST_HALF - 40
                    when (s.kind) {
                        PestKind.STAT, PestKind.CHARM -> {
                            // [proc,pest_rewards_statdraw] 2780: icon 25x25 at x + (36-25)/2; name p12 left/top at x + 40 (w - 40 x 32);
                            // [proc,pest_rewards_statbuttondraw] 2781 x3: p11 left/bottom, (w - 40) / 3 wide, op 1 set by the server.
                            if (s.kind == PestKind.STAT) {
                                sprites += s.sprite
                                add(C(next++, 5, s.x + 5, s.y, 25, 25, p, 0, 0, 0, 0, false, sprite = s.sprite))
                            } else {
                                add(C(next++, 5, s.x + 2, s.y, 36, 32, p, 0, 0, 0, 0, false, outline = 1, graphicShadow = 0x333333))
                            }
                            t(s.x + 40, s.y, nameW, 32, 495, 0)
                            val bw = nameW / 3
                            for (k in 0 until 3) t(s.x + 40 + k * bw, s.y, bw, 32, 494, 2, ops = listOf(s.op(k)))
                        }
                        PestKind.ITEM -> {
                            // [proc,pest_rewards_itemdraw] 2779: black rect (trans 255) w x 32 with op 1 = the reward name; the item 36x32 at
                            // x + 2 (outline 1, shadow 0x333333); name p12 left/top and cost p11 left/bottom at x + 40.
                            add(C(next++, 3, s.x, s.y, PEST_HALF, 32, p, 0, 0, 0, 0, false, colour = 0, filled = true, opacity = 255,
                                ops = listOf(s.op(0))))
                            add(C(next++, 5, s.x + 2, s.y, 36, 32, p, 0, 0, 0, 0, false, outline = 1, graphicShadow = 0x333333))
                            t(s.x + 40, s.y, nameW, 32, 495, 0)
                            t(s.x + 40, s.y, nameW, 32, 494, 2)
                        }
                    }
                }
                check(next == PEST_AFTER_SLOTS)
                for (y in PEST_DIVIDERS) {
                    add(C(next++, 3, 0, y, 10, 1, p, 1, 0, 1, 0, false, colour = 0x0e0e0c, filled = true))
                    add(C(next++, 3, 0, y + 1, 10, 1, p, 1, 0, 1, 0, false, colour = 0x474745, filled = true))
                }
                list.first { it.id == PEST_OPTIONS }.scrollH = PEST_SCROLL_HEIGHT
                list.first { it.id == PEST_SCROLLBAR }.scrollbarFor = PEST_OPTIONS
                // Confirm (buttongfx 7, 150x35): nothing chosen = [proc,v2_stone_button_in_filled] 198 (tradebacking_dark 897 +
                // v2_stone_button_in,0..7 921-928) + grey p12 "Confirm"; chosen = [proc,pest_rewards_confirmdraw] 2778 with
                // v2_stone_button_out_filled (tradebacking_light + 929-936), "Confirm" p12 centre/top and the reward p11 centre/bottom
                // (size minus 0/8, y -1). The click target = a rect in confirm 6 with op "Confirm" (hidden until a reward is chosen).
                check(next == PEST_CONFIRM_IN)
                fun nine(layer: Int, back: Int, tiles: IntArray) {
                    fun s(x: Int, y: Int, w: Int, h: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, x, y, w, h, layer, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(0, 0, 2, 2, 1, 1, 1, 1, back)
                    s(0, 0, 9, 9, 0, 0, 0, 0, tiles[0]); s(0, 0, 9, 9, 0, 0, 2, 0, tiles[1])
                    s(0, 0, 9, 9, 0, 0, 0, 2, tiles[2]); s(0, 0, 9, 9, 0, 0, 2, 2, tiles[3])
                    s(0, 0, 9, 18, 0, 1, 0, 1, tiles[4]); s(0, 0, 18, 9, 1, 0, 1, 0, tiles[5])
                    s(0, 0, 9, 18, 0, 1, 2, 1, tiles[6]); s(0, 0, 18, 9, 1, 0, 1, 2, tiles[7])
                }
                val inLayer = add(C(next++, 0, 0, 0, 0, 0, 7, 1, 1, 1, 1, false))
                nine(inLayer, 897, intArrayOf(921, 922, 923, 924, 925, 926, 927, 928))
                add(C(next++, 4, 0, 0, 0, 0, inLayer, 1, 1, 1, 1, false, font = font(495), text = "Confirm", alignX = 1, alignY = 1,
                    colour = 0x7f7f7f))
                check(inLayer + 11 == PEST_CONFIRM_OUT && next == PEST_CONFIRM_OUT)
                val outLayer = add(C(next++, 0, 0, 0, 0, 0, 7, 1, 1, 1, 1, true))
                nine(outLayer, TRADEBACKING_LIGHT, STONE_OUT)
                add(C(next++, 4, 0, -1, 0, 8, outLayer, 1, 1, 1, 1, false, font = font(495), text = "Confirm", alignX = 1, alignY = 0,
                    shadow = true, colour = 0xff981f))
                check(next == PEST_CONFIRM_NAME)
                add(C(next++, 4, 0, -1, 0, 8, outLayer, 1, 1, 1, 1, false, font = font(494), alignX = 1, alignY = 2, shadow = true,
                    colour = 0xff981f))
                add(C(next++, 3, 0, 0, 0, 0, PEST_CONFIRM, 1, 1, 1, 1, true, colour = 0, filled = true, opacity = 255,
                    ops = listOf("Confirm")))
                extras += "pest rewards (2776) slots=$PEST_FIRST..${PEST_AFTER_SLOTS - 1} (${PEST_SLOTS.size}: stat/charm = icon, name, " +
                    "3 buttons; item = rect, item, name, cost) | dividers=${PEST_AFTER_SLOTS}..${PEST_CONFIRM_IN - 1} | confirm in=$PEST_CONFIRM_IN " +
                    "out=$PEST_CONFIRM_OUT name=$PEST_CONFIRM_NAME click=$PEST_CONFIRM_CLICK | scrollbar 4 -> options 3 (scrollHeight $PEST_SCROLL_HEIGHT)"
                reports += "243 hover colour swaps (cc_colour_swapper), the confirm hover (stone in) and the client-side refuse/select are " +
                    "server-driven or not rebuilt; points (%if1) and texts are set by the server"
            }
            675 -> {
                // poh_costumes: steelborder of frame 2 (title "<name> (n / total)") and the thinbox of items_container 3 come from the
                // port tool. [clientscript,poh_costumes_init] 3532 creates per set 4 + 40 children at run time; here a static pool of
                // set blocks ([COSTUME_KINDS]) that the server positions, fills and hides ([proc,poh_costumes_build] 3534 layout).
                check(next == COSTUME_FIRST) { "675 first appended component $next, expected $COSTUME_FIRST" }
                fun hide(id: Int) {
                    val index = list.indexOfFirst { it.id == id }
                    val o = list[index]
                    list[index] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, true, o.scrollW, o.scrollH,
                        o.noClickThrough)
                }
                // tier 7 (treasure-trail tiers, %if2) and mode 8 (alternates deposit mode) have nothing to switch here.
                hide(COSTUME_TIER); hide(COSTUME_MODE)
                // [proc,poh_costumes_buttons_draw] 3551: v2_stone_button_out_filled + the bankbuttons icon 29x22 centred.
                withOps(COSTUME_SEARCH, listOf("Search"))
                withOps(COSTUME_DEPOSITALL, listOf("Deposit inventory"))
                for ((b, icon) in listOf(COSTUME_SEARCH to BANKBUTTONS_SEARCH, COSTUME_DEPOSITALL to BANKBUTTONS_DEPOSIT)) {
                    frame(b, 37, 37)
                    sprites += icon
                    add(C(next++, 5, 0, 0, 29, 22, b, 0, 0, 1, 1, false, sprite = icon))
                }
                check(next == COSTUME_FILLER)
                // [proc,poh_costumes_bottomfiller] 3545: v2_borders_slim,8 tiled, 20 high, full width.
                sprites += BORDERS_SLIM_BOTTOM; sprites += BORDERS_SLIM_RIGHT; sprites += TRADEBACKING_DARK; sprites += TRADEBACKING_LIGHT
                sprites += BANKBUTTON_ARROW_GREEN
                add(C(next++, 5, 0, 0, 0, 20, COSTUME_ITEMS, 1, 0, 0, 0, true, sprite = BORDERS_SLIM_BOTTOM, tiling = true))
                for (k in COSTUME_KINDS) {
                    check(next == k.base)
                    repeat(k.count) {
                        val h = k.height
                        val layer = add(C(next++, 0, 0, 0, k.width, h + 3, COSTUME_ITEMS, 0, 0, 0, 0, true))
                        // draw_big / draw_small: tradebacking_dark (trans 0) or tradebacking_light (trans 120), op 1 "Set" + the green
                        // arrow at (3, 5) from the right; the separator 20 high at h + 3 - 20; the left small block's right border.
                        add(C(next++, 5, 0, 0, k.width, h, layer, 0, 0, 0, 0, false, sprite = TRADEBACKING_DARK, tiling = true))
                        add(C(next++, 5, 0, 0, k.width, h, layer, 0, 0, 0, 0, true, sprite = TRADEBACKING_LIGHT, tiling = true, opacity = 120))
                        add(C(next++, 5, k.width - 15, 5, 12, 10, layer, 0, 0, 0, 0, true, sprite = BANKBUTTON_ARROW_GREEN, opacity = 50))
                        add(C(next++, 5, 0, h - 17, k.width, 20, layer, 0, 0, 0, 0, true, sprite = BORDERS_SLIM_BOTTOM, tiling = true))
                        add(C(next++, 5, k.width - 16, 0, 16, h, layer, 0, 0, 0, 0, true, sprite = BORDERS_SLIM_RIGHT, tiling = true))
                        // the name: p12, or p11 when a name of the family is too wide (poh_costumes_init), left / centre, shadow.
                        for (f in listOf(495, 494)) add(C(next++, 4, 3, 0, k.width - 3, 20, layer, 0, 0, 0, 0, f == 494, font = font(f),
                            alignX = 0, alignY = 1, shadow = true, colour = 0xff981f))
                        // [proc,poh_costumes_drawitem] 3538: 36x32 at (3 + 42 col, 20 + 37 row), outline 1, shadow 0x333333, op 10 Examine.
                        for (s in 0 until k.cols * k.rows) add(C(next++, 5, 3 + 42 * (s % k.cols), 20 + 37 * (s / k.cols), 36, 32, layer, 0, 0,
                            0, 0, true, outline = 1, graphicShadow = 0x333333, ops = List(9) { "" } + "Examine"))
                    }
                }
                check(next == COSTUME_BIG2.end)
                list.first { it.id == COSTUME_ITEMS }.scrollH = 270
                list.first { it.id == COSTUME_SCROLLBAR }.scrollbarFor = COSTUME_ITEMS
                extras += "poh costumes (3532/3534): search $COSTUME_FIRST.., deposit .., filler $COSTUME_FILLER | blocks " +
                    COSTUME_KINDS.joinToString { "${it.cols}x${it.rows} ${it.count} from ${it.base} (${it.size} each)" } +
                    " | scrollbar 5 -> items 4 (server sets the scroll height)"
                reports += "675 tier (treasure-trail tiers) and mode (alternates) buttons hidden; search = a chatbox prompt on the server " +
                    "(OSRS: live result list); the hover trans changes and the button press flash not rebuilt"
            }
            192 -> {
                // bank_depositbox: the steelborder of frame 1 comes from the port tool (43..54). Here what 144 makes at run time.
                check(next == DEPOSIT_FIRST) { "192 first appended component $next, expected $DEPOSIT_FIRST" }
                fun hide(id: Int) {
                    val index = list.indexOfFirst { it.id == id }
                    val o = list[index]
                    list[index] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, true, o.scrollW, o.scrollH,
                        o.noClickThrough)
                }
                // menu button 2 (settings menu: hide the worn button), lock_menu 34 (slot locks) and the quiver 21: not in 78legacy.
                hide(DEPOSIT_MENU_BUTTON); hide(DEPOSIT_LOCK_MENU); hide(DEPOSIT_QUIVER)
                // [proc,wear_initslot] 3282 per worn slot layer: miscgraphics,0 36x36 centred, the item 36x32 at (2, 2) (outline 1,
                // shadow 0x333333; the server sets object + ops Remove / Bank / Examine, [proc,wear_updateslot] boolean false), the
                // slot icon 32x32 centred (enum_904) shown while the slot is empty.
                sprites += MISCGRAPHICS_0
                for ((wornSlot, layer) in DEPOSIT_WORN) {
                    withOps(layer, emptyList())
                    add(C(next++, 5, 0, 0, 36, 36, layer, 0, 0, 1, 1, false, sprite = MISCGRAPHICS_0))
                    add(C(next++, 5, 2, 2, 36, 32, layer, 0, 0, 0, 0, true, outline = 1, graphicShadow = 0x333333))
                    val icon = WORNICONS + DEPOSIT_WORN_ICON.getValue(wornSlot)
                    sprites += icon
                    add(C(next++, 5, 0, 0, 32, 32, layer, 0, 0, 1, 1, false, sprite = icon))
                }
                check(next == DEPOSIT_GRID)
                add(C(next++, 0, 16, 8, 162, 248, DEPOSIT_INVENTORY, 0, 0, 0, 0, false))
                // [proc,fossil_driftnet_bottombutton_init] 2133: options_button_off (grey 9-slice) + the bankbuttons icon 29x22 centred.
                val pos = listOf(
                    intArrayOf(0, 0, 6, 6, 0, 0, 0, 0), intArrayOf(6, 0, 12, 6, 1, 0, 0, 0), intArrayOf(0, 0, 6, 6, 0, 0, 2, 0),
                    intArrayOf(0, 6, 6, 12, 0, 1, 0, 0), intArrayOf(6, 6, 12, 12, 1, 1, 0, 0), intArrayOf(0, 6, 6, 12, 0, 1, 2, 0),
                    intArrayOf(0, 0, 6, 6, 0, 0, 0, 2), intArrayOf(6, 0, 12, 6, 1, 0, 0, 2), intArrayOf(0, 0, 6, 6, 0, 0, 2, 2))
                fun tiles(parent: Int, tiles: List<Int>) = tiles.forEachIndexed { k, sprite ->
                    val q = pos[k]
                    sprites += sprite
                    add(C(next++, 5, q[0], q[1], q[2], q[3], parent, q[4], q[5], q[6], q[7], false, sprite = sprite, tiling = k % 2 == 1 || k == 4))
                }
                for ((b, pair) in listOf(DEPOSIT_WORN_BUTTON to (BANKBUTTONS_WORN to "Deposit worn items"),
                        DEPOSIT_INV_BUTTON to (BANKBUTTONS_DEPOSIT to "Deposit inventory"),
                        DEPOSIT_CONTAINERS_BUTTON to (BANKBUTTONS_CONTAINERS to "Deposit beast of burden inventory"))) {
                    withOps(b, listOf(pair.second))
                    tiles(b, BUTTON_GREY)
                    sprites += pair.first
                    add(C(next++, 5, 0, 0, 29, 22, b, 0, 0, 1, 1, false, sprite = pair.first))
                }
                check(next == DEPOSIT_QUANTITY_FIRST)
                // [proc,storage_main_create_quantitybutton] 2004, as 125: grey layer, red layer (hidden; the server shows the chosen
                // one), the p12 label.
                for ((b, label) in DEPOSIT_QUANTITY_LABEL) {
                    withOps(b, listOf("Default quantity: <col=ff9040>$label</col>") + if (label == "X") listOf("Set custom quantity") else emptyList())
                    for ((layerHidden, t) in listOf(false to BUTTON_GREY, true to BUTTON_RED)) {
                        val layer = add(C(next++, 0, 0, 0, 0, 0, b, 1, 1, 1, 1, layerHidden))
                        tiles(layer, t)
                    }
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 1, 1, false, font = font(495), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xff981f))
                }
                check(next == DEPOSIT_END)
                extras += "deposit box (144): worn slots $DEPOSIT_FIRST.. (bg, item, icon each) | grid $DEPOSIT_GRID | deposit buttons " +
                    "${DEPOSIT_GRID + 1}..${DEPOSIT_QUANTITY_FIRST - 1} | quantity $DEPOSIT_QUANTITY_FIRST..${DEPOSIT_END - 1} (21 each, on +10)"
                reports += "192 menu button + settings menu (hide 'Deposit worn items'), slot locks (lock_menu) and the quiver slot hidden; " +
                    "'Empty containers' = our beast of burden deposit (no looting bag in 78legacy); hover trans and drag-to-reorder not rebuilt"
            }
            464 -> {
                // ge_pricechecker: steelborder of frame 1 from the port tool (13..24). [proc,ge_pricechecker_redraw] 787 makes per
                // tradeoffer slot a graphic (all 28 first) and then a text per filled slot, in items 2 (444 wide): column width
                // 444 / 5 = 88, step (444 - 5*88) / 4 + 88 = 89, row 32 + 35 = 67, the item centred (88 - 36) / 2 = 26.
                check(next == PRICE_FIRST) { "464 first appended component $next, expected $PRICE_FIRST" }
                for (i in 0 until PRICE_SLOTS) add(C(next++, 5, i % 5 * PRICE_STEP + 26, i / 5 * PRICE_ROW, 36, 32, PRICE_ITEMS, 0, 0, 0, 0,
                    true, outline = 1, graphicShadow = 0x333333,
                    ops = listOf("Remove", "Remove-5", "Remove-10", "Remove-All", "Remove-X") + List(4) { "" } + "Examine"))
                for (i in 0 until PRICE_SLOTS) add(C(next++, 4, i % 5 * PRICE_STEP, i / 5 * PRICE_ROW + 32, 88, 35, PRICE_ITEMS, 0, 0, 0, 0,
                    true, font = font(494), alignX = 1, alignY = 0, shadow = true, colour = 0xffffff))
                check(next == PRICE_END)
                // The bottom line: OSRS servers set align centre/centre, line height 15 (OpenRune GuidePriceScript ifSetTextAlign).
                val out = list.indexOfFirst { it.id == PRICE_OUTPUT }
                val o = list[out]
                list[out] = C(o.id, 4, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, font = o.font,
                    text = "Total guide price:<br><col=ffffff>0</col>", lineHeight = 15, alignX = 1, alignY = 1, shadow = true, colour = o.colour)
                // 464:8 the searched item: border 1, shadow 0x333333 (the port drops them for an OSRS graphic).
                val g = list.indexOfFirst { it.id == PRICE_SEARCH_ITEM }
                val s = list[g]
                list[g] = C(s.id, 5, s.x, s.y, s.w, s.h, s.parent, s.wMode, s.hMode, s.xMode, s.yMode, s.hidden, outline = 1, graphicShadow = 0x333333)
                list.first { it.id == PRICE_ITEMS }.scrollH = 6 * PRICE_ROW
                list.first { it.id == PRICE_SCROLLBAR }.scrollbarFor = PRICE_ITEMS
                extras += "price checker (787): items $PRICE_FIRST..${PRICE_FIRST + PRICE_SLOTS - 1}, texts ${PRICE_FIRST + PRICE_SLOTS}..${PRICE_END - 1} " +
                    "| output $PRICE_OUTPUT lineHeight 15 | scrollbar 3 -> items 2 (scroll height 6 rows = 402)"
                reports += "464 scroll height fixed at 6 rows (OSRS: only when the filled rows pass 222); 'Add all' hover (44 -> 179) and the " +
                    "search-button flash (811) not rebuilt"
            }
            430 -> {
                // itemsets_side 190x261: [clientscript,itemsets_side_init] 825 makes per inv slot a graphic 36x32 at
                // ((42-36)*3-2 + i%4*42, (36-32)*2 + i/4*36), shadow 0x333333, outline 1; [proc,itemsets_side_draw] 827 sets the object,
                // trans 0 + op 1 "Unpack" for a set (130 without), op 10 "Examine".
                check(next == SIDE_SETS_FIRST) { "430 first appended component $next, expected $SIDE_SETS_FIRST" }
                for (i in 0 until 28) add(C(next++, 5, 16 + i % 4 * 42, 8 + i / 4 * 36, 36, 32, 0, 0, 0, 0, 0, true, outline = 1,
                    graphicShadow = 0x333333, ops = listOf("Unpack") + List(8) { "" } + "Examine"))
                extras += "itemsets side (825): slots $SIDE_SETS_FIRST..${next - 1}"
                reports += "430 Unpack click flash (cc_settrans_temporarily) not rebuilt"
            }
            GOLD_GROUP -> {
                // crafting_gold: [proc,skillmain_button_create] 2929 + [proc,skillmain_button_draw] 2932 per make button 37x37:
                // [proc,v2_stone_button_out_filled] 208 (tradebacking_light + v2_stone_button_out) or, for the selected one,
                // [proc,v2_stone_button_in_filled] 198 (tradebacking_dark + v2_stone_button_in) - both built, the server shows one -
                // and a p11 text 0xff981f centred (white when selected: the server sets it). Op 1 "Quantity:" with op base
                // "<col=ff9040>n</col>"; make_some gets its op from the server (the amount changes).
                check(next == GOLD_FIRST) { "446 first appended component $next, expected $GOLD_FIRST" }
                fun stone(p: Int, back: Int, t: IntArray) {
                    fun s(sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, 0, 0, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(2, 2, 1, 1, 1, 1, back)
                    s(9, 9, 0, 0, 0, 0, t[0]); s(9, 9, 0, 0, 2, 0, t[1]); s(9, 9, 0, 0, 0, 2, t[2]); s(9, 9, 0, 0, 2, 2, t[3])
                    s(9, 18, 0, 1, 0, 1, t[4]); s(18, 9, 1, 0, 1, 0, t[5]); s(9, 18, 0, 1, 2, 1, t[6]); s(18, 9, 1, 0, 1, 2, t[7])
                }
                for ((b, label) in GOLD_MAKE) {
                    withOps(b, listOf("Quantity:"), if (label.isEmpty()) "" else "<col=ff9040>$label</col>")
                    for ((hidden, back, tiles) in listOf(Triple(false, TRADEBACKING_LIGHT, STONE_OUT), Triple(true, TRADEBACKING_DARK, STONE_IN))) {
                        stone(add(C(next++, 0, 0, 0, 0, 0, b, 1, 1, 1, 1, hidden)), back, tiles)
                    }
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 1, 1, false, font = font(494), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xff981f))
                }
                extras += "crafting gold make buttons components=$GOLD_FIRST..${next - 1} (per button 60+k: out layer, 9, in layer (hidden), 9, " +
                    "text = 21 each from $GOLD_FIRST + 21k) | close $GOLD_CLOSE"
                reports += "446 checkgem/checkmould (428/429) are server-side (IF_SETOBJECT + hide); the last-made highlight rectangle " +
                    "(got_*_highlight, %crafting_gold_item_lasttype), the button hover (skillmain_button_draw mouse-over) and op key space not rebuilt"
            }
            SMITH_GROUP -> {
                // smithing: the quantity column is the same skillmain machinery as 446 (step 45 instead of 40); makex 2 is 37x37 in the
                // cache and OSRS stacks the buttons below it - the 667 client clips children to their layer, so the layer gets the
                // height of the full column (5 buttons + make_some = 37 + 5 x 45). Per slot [proc,smithing_item] 431 builds (cc_create):
                // the last-made highlight rectangle (0x9b8268, trans 150; not rebuilt), a 36x32 object at (11,2) with outline 1 and
                // shadow 0x333333, the name (p11_full, 7,31, width-7 x 13, white + shadow / black when the level is too low) and the bar
                // count (7,43, 0xff981f / green when enough bars). The server shows/hides the slot and sets object, texts and op 1.
                check(next == SMITH_FIRST) { "312 first appended component $next, expected $SMITH_FIRST" }
                list.first { it.id == SMITH_MAKEX }.h = 37 + 5 * SMITH_STEP
                fun stone(p: Int, back: Int, t: IntArray) {
                    fun s(sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, 0, 0, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(2, 2, 1, 1, 1, 1, back)
                    s(9, 9, 0, 0, 0, 0, t[0]); s(9, 9, 0, 0, 2, 0, t[1]); s(9, 9, 0, 0, 0, 2, t[2]); s(9, 9, 0, 0, 2, 2, t[3])
                    s(9, 18, 0, 1, 0, 1, t[4]); s(18, 9, 1, 0, 1, 0, t[5]); s(9, 18, 0, 1, 2, 1, t[6]); s(18, 9, 1, 0, 1, 2, t[7])
                }
                for ((b, label) in SMITH_MAKE) {
                    withOps(b, listOf("Quantity:"), if (label.isEmpty()) "" else "<col=ff9040>$label</col>")
                    for ((hidden, back, tiles) in listOf(Triple(false, TRADEBACKING_LIGHT, STONE_OUT), Triple(true, TRADEBACKING_DARK, STONE_IN))) {
                        stone(add(C(next++, 0, 0, 0, 0, 0, b, 1, 1, 1, 1, hidden)), back, tiles)
                    }
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 1, 1, false, font = font(494), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xff981f))
                }
                check(next == SMITH_SLOT_FIRST) { "312 slots start at $next, expected $SMITH_SLOT_FIRST" }
                for (slot in SMITH_SLOTS) {
                    val w = list.first { it.id == slot }.w
                    add(C(next++, 5, 11, 2, 36, 32, slot, 0, 0, 0, 0, false, outline = 1, graphicShadow = 0x333333))
                    add(C(next++, 4, 7, 31, w - 7, 13, slot, 0, 0, 0, 0, false, font = font(494), alignX = 0, alignY = 0, shadow = true,
                        colour = 0xffffff))
                    add(C(next++, 4, 7, 43, w - 7, 13, slot, 0, 0, 0, 0, false, font = font(494), alignX = 0, alignY = 0, shadow = true,
                        colour = 0xff981f))
                }
                extras += "smithing make buttons components=$SMITH_FIRST..${SMITH_SLOT_FIRST - 1} (per button 3+k: out layer, 9, in layer " +
                    "(hidden), 9, text = 21 each), slots $SMITH_SLOT_FIRST..${next - 1} (per OSRS slot 9+i: item, name, bars) | close $SMITH_CLOSE"
                reports += "312 last-made highlight rectangle (%smithing_item_lasttype), name text shadow off for a too-low level (server " +
                    "colours it black, the shadow stays), button hover and op key space not rebuilt"
            }
            GNOME_GROUP -> {
                // aluft_cooking: [clientscript,gnome_cuisine_init] 3779 draws the steelborder (the port tool: title "Gnome Cocktails",
                // [proc,gnome_cuisine_title] type 0) and the Create button ([proc,v2_stone_button_filled] + p12 0xff981f; the pressed
                // look of gnome_cuisine_confirmation_in is built hidden). [proc,gnome_show_cuisine] 3785: a 4-column grid of cells
                // 117x80 (468/4 x 160/2) - object 38x38 at (cell + 117/2 - 19, 5), name p12 117x32 at (0, 48) green 0x00ff00 with
                // everything in the inventory / 0x9f9f9f, and in the click zone a rectangle (cell + 3, 111x74) op 1 "Select <name>".
                // [proc,gnome_show_ingredients] 3787 + [proc,gnome_create_ingredient] 3788: name at (10,5) left, "Level n" at (10,5)
                // right, per ingredient an object 36x32 at (slot + 63/2 - 18, 26), "have/need" 63x16 at y 63 and its name 63x32 at
                // y 79 (0xff981f, top). The 667 client cannot run these: all parts are static and the server sets object, text,
                // colour and the slot position (the row is centred on the number of ingredients).
                check(next == GNOME_FIRST) { "49 first appended component $next, expected $GNOME_FIRST" }
                fun stone(p: Int, back: Int, t: IntArray) {
                    fun s(sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, 0, 0, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(2, 2, 1, 1, 1, 1, back)
                    s(9, 9, 0, 0, 0, 0, t[0]); s(9, 9, 0, 0, 2, 0, t[1]); s(9, 9, 0, 0, 0, 2, t[2]); s(9, 9, 0, 0, 2, 2, t[3])
                    s(9, 18, 0, 1, 0, 1, t[4]); s(18, 9, 1, 0, 1, 0, t[5]); s(9, 18, 0, 1, 2, 1, t[6]); s(18, 9, 1, 0, 1, 2, t[7])
                }
                for ((hidden, back, tiles) in listOf(Triple(false, TRADEBACKING_LIGHT, STONE_OUT), Triple(true, TRADEBACKING_DARK, STONE_IN))) {
                    stone(add(C(next++, 0, 0, 0, 0, 0, GNOME_CREATE, 1, 1, 1, 1, hidden)), back, tiles)
                }
                add(C(next++, 4, 0, 0, 0, 0, GNOME_CREATE, 1, 1, 1, 1, false, font = font(495), text = "Create", alignX = 1, alignY = 1,
                    shadow = true, colour = 0xff981f))
                check(next == GNOME_CELL_FIRST) { "49 cells start at $next, expected $GNOME_CELL_FIRST" }
                val cellW = list.first { it.id == GNOME_CLICK }.w / 4
                val cellH = list.first { it.id == GNOME_CLICK }.h / 2
                GNOME_COCKTAILS.forEachIndexed { k, name ->
                    val x = cellW * (k % 4)
                    val y = cellH * (k / 4)
                    // the 667 item sprite is 36x32: centred in the 38x38 object box of OSRS
                    add(C(next++, 5, x + cellW / 2 - 19 + 1, y + 5 + 3, 36, 32, GNOME_CUISINE, 0, 0, 0, 0, false, outline = 1,
                        graphicShadow = 0x333333))
                    add(C(next++, 4, x, y + 48, cellW, 32, GNOME_CUISINE, 0, 0, 0, 0, false, font = font(495), text = name, alignX = 1,
                        alignY = 1, shadow = true, colour = 0x9f9f9f))
                    add(C(next++, 0, x + 3, y + 3, cellW - 6, cellH - 6, GNOME_CLICK, 0, 0, 0, 0, false, ops = listOf("Select"),
                        opBase = "<col=ff9040>$name</col>"))
                }
                check(next == GNOME_CHOSEN_NAME) { "49 ingredient texts start at $next, expected $GNOME_CHOSEN_NAME" }
                add(C(next++, 4, 10, 5, 200, 16, GNOME_INGREDIENTS, 0, 0, 0, 0, false, font = font(495), alignX = 0, alignY = 1, shadow = true,
                    colour = 0xff981f))
                add(C(next++, 4, 10, 5, 100, 16, GNOME_INGREDIENTS, 0, 0, 2, 0, false, font = font(495), alignX = 2, alignY = 1, shadow = true,
                    colour = 0x9f9f9f))
                for (i in 0 until 5) {
                    val slot = add(C(next++, 0, GNOME_SLOT_W * i, 0, GNOME_SLOT_W, 115, GNOME_INGREDIENTS, 0, 0, 0, 0, true))
                    add(C(next++, 5, GNOME_SLOT_W / 2 - 36 / 2, 26, 36, 32, slot, 0, 0, 0, 0, false, outline = 1, graphicShadow = 0x333333))
                    add(C(next++, 4, 0, 31 + 32, GNOME_SLOT_W, 16, slot, 0, 0, 0, 0, false, font = font(495), alignX = 1, alignY = 1,
                        shadow = true, colour = 0x9f9f9f))
                    add(C(next++, 4, 0, 47 + 32, GNOME_SLOT_W, 32, slot, 0, 0, 0, 0, false, font = font(495), alignX = 1, alignY = 0,
                        shadow = true, colour = 0xff981f))
                }
                check(next == GNOME_END) { "49 ends at $next, expected $GNOME_END" }
                extras += "gnome cocktails: create button $GNOME_CREATE (out $GNOME_CREATE_OUT, in $GNOME_CREATE_IN hidden, text " +
                    "$GNOME_CREATE_TEXT) | cells $GNOME_CELL_FIRST..${GNOME_CHOSEN_NAME - 1} (per cocktail: item, name, click zone) | " +
                    "chosen name $GNOME_CHOSEN_NAME, level $GNOME_CHOSEN_LEVEL | slots $GNOME_SLOT_FIRST..${next - 1} (per ingredient: " +
                    "layer, item, have/need, name) | close $GNOME_CLOSE"
                reports += "49 only the cocktails (aluft_cooking_type 0); the name hover (cc_colour_swapper white) and the Create hover " +
                    "(the server swaps the pressed look on click) are not rebuilt; objects are 36x32 item sprites, not 38x38 models"
            }
            LAMP_GROUP -> {
                // xpreward: [proc,xpreward_update] per slot cc_deleteall + options_button_on (chosen) / _off (9-slice buttontile red /
                // grey, size minus 12 for the middles) + the staticon 25x25 centred (hunter / sailing / fishing 1 px left), op 1 = the
                // stat name. Here both buttons exist as layers (the red one hidden; the server swaps them) so nothing is rebuilt.
                // confirm 27: options_button_off + p12 text centre/centre with shadow: grey 0x9f9f9f "Confirm", or "Confirm: <stat>"
                // in 0xff981f once a stat is chosen (the server sets the text).
                check(next == LAMP_FIRST) { "240 first appended component $next, expected $LAMP_FIRST" }
                val tilePos = listOf(
                    intArrayOf(0, 0, 6, 6, 0, 0, 0, 0), intArrayOf(6, 0, 12, 6, 1, 0, 0, 0), intArrayOf(0, 0, 6, 6, 0, 0, 2, 0),
                    intArrayOf(0, 6, 6, 12, 0, 1, 0, 0), intArrayOf(6, 6, 12, 12, 1, 1, 0, 0), intArrayOf(0, 6, 6, 12, 0, 1, 2, 0),
                    intArrayOf(0, 0, 6, 6, 0, 0, 0, 2), intArrayOf(6, 0, 12, 6, 1, 0, 0, 2), intArrayOf(0, 0, 6, 6, 0, 0, 2, 2))
                fun nine(parent: Int, tiles: List<Int>) = tiles.forEachIndexed { k, sprite ->
                    val q = tilePos[k]
                    sprites += sprite
                    add(C(next++, 5, q[0], q[1], q[2], q[3], parent, q[4], q[5], q[6], q[7], false, sprite = sprite, tiling = k % 2 == 1 || k == 4))
                }
                for ((slot, stat) in LAMP_SLOTS) {
                    withOps(slot, listOf(stat.first))
                    for ((hidden, tiles) in listOf(false to BUTTON_GREY, true to BUTTON_RED)) {
                        val layer = add(C(next++, 0, 0, 0, 0, 0, slot, 1, 1, 1, 1, hidden))
                        nine(layer, tiles)
                    }
                    val icon = stat.second
                    if (icon < LOCAL_SPRITE) sprites += icon
                    val dx = if (stat.first == "Hunter" || stat.first == "Fishing") -1 else 0
                    add(C(next++, 5, dx, 0, 25, 25, slot, 0, 0, 1, 1, false, sprite = icon))
                }
                withOps(LAMP_CONFIRM, listOf("Confirm"))
                nine(LAMP_CONFIRM, BUTTON_GREY)
                check(next == LAMP_CONFIRM_TEXT)
                add(C(next++, 4, 0, 0, 0, 0, LAMP_CONFIRM, 1, 1, 1, 1, false, font = font(495), text = "Confirm", alignX = 1, alignY = 1,
                    shadow = true, colour = 0x9f9f9f))
                extras += "lamp slots ${LAMP_SLOTS.keys.first()}..${LAMP_SLOTS.keys.last()} (per slot k: grey layer $LAMP_FIRST+21k, red " +
                    "layer +10 hidden, icon +20; slot 7 = Summoning, local sprite 222) | title $LAMP_TITLE | confirm $LAMP_CONFIRM " +
                    "text $LAMP_CONFIRM_TEXT | close $LAMP_CLOSE"
                reports += "240 blocked stats (xpreward_permitstat: trans 150/220) and hover colour swap not rebuilt; the server " +
                    "refuses a blocked stat on Confirm"
            }
            14 -> {
                // bankpin_settings: steelborder of frame 1 (37..48) and the six steelboxes (392) from the port tool. The OSRS server
                // shows the settings view 0 or the confirm view 28 and one of the button layers 18 / 21 / 26; the button texts and
                // the yes/no layers get op 1 here (OSRS clicks them through IF_SETEVENTS; the 667 client needs an op to send one).
                check(next == PIN_END) { "14 first appended component $next, expected $PIN_END" }
                for (id in PIN_BUTTONS) {
                    val index = list.indexOfFirst { it.id == id }
                    val o = list[index]
                    list[index] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, o.scrollW, o.scrollH,
                        o.noClickThrough, font = o.font, text = o.text, lineHeight = o.lineHeight, alignX = o.alignX, alignY = o.alignY,
                        shadow = o.shadow, colour = o.colour, opacity = o.opacity, ops = listOf("Select"))
                }
                extras += "bank pin settings: view 0 / confirm 28 (both hidden), layers no PIN 18 / PIN 21 / pending 26, buttons " +
                    "${PIN_BUTTONS.joinToString()} (op 1 Select), close $PIN_CLOSE"
                reports += "14 button texts: hover colour (45) not rebuilt; op 1 'Select' added (OSRS: no op text)"
            }
            POPOUT_GROUP -> {
                // popout: the desktop frame is shown by [clientscript,popout_init]-family scripts (content_desktop 4 hide=yes in the
                // cache, content_mobile 7 visible); the 667 client cannot run them, so the static state of a desktop popout is baked
                // in. The universe gets the width OSRS gives it for hiscores (content 264 + container margins 48), docked right.
                patch(0, w = POPOUT_WIDTH, wMode = 0)
                patch(4, hidden = false)
                patch(7, hidden = true)
                extras += "popout universe 0 = ${POPOUT_WIDTH} wide (abs, right) | content_desktop 4 shown | content_mobile 7 hidden | " +
                    "container $POPOUT_CONTAINER = the sub-interface slot (894 hiscores)"
                reports += "728 tab buttons (popout:buttons 6, side_icons per popout panel) and the drag/resize/close of the desktop " +
                    "popout are script-built in OSRS and not rebuilt; the 667 modal closes it (walk / Esc)"
            }
            HISC_GROUP -> {
                // hiscores: every section is cc_create'd by [clientscript,hiscores_init] 7469. Rebuilt static, by the source:
                check(next == HISC_FIRST) { "894 first appended component $next, expected $HISC_FIRST" }
                fun g(p: Int, x: Int, y: Int, w: Int, h: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int, tiling: Boolean = false): Int {
                    if (sprite < LOCAL_SPRITE) sprites += sprite
                    return add(C(next++, 5, x, y, w, h, p, wm, hm, xm, ym, false, sprite = sprite, tiling = tiling))
                }
                fun r(p: Int, x: Int, y: Int, w: Int, h: Int, wm: Int, hm: Int, xm: Int, ym: Int, colour: Int, filled: Boolean = false,
                      opacity: Int = 0) = add(C(next++, 3, x, y, w, h, p, wm, hm, xm, ym, false, colour = colour, filled = filled, opacity = opacity))
                fun t(p: Int, x: Int, y: Int, w: Int, h: Int, wm: Int, hm: Int, xm: Int, ym: Int, text: String, f: Int = 495, ax: Int = 1,
                      colour: Int = 0xff981f) = add(C(next++, 4, x, y, w, h, p, wm, hm, xm, ym, false, font = font(f), text = text, alignX = ax,
                    alignY = 1, shadow = true, colour = colour))
                // [proc,hiscores_dropdown_setup] 7520: tradebacking_dark, 0x0e0e0c + 0x474745 boxes, scrollbar_v2,1 arrow, the type
                // name (enum_5622) with its icon (enum_5623). This world = %hiscores_type 3 "Deadman", hiscores_icons,9.
                g(HISC_DROPDOWN, 0, 0, 0, 0, 1, 1, 1, 1, TRADEBACKING_DARK, tiling = true)
                r(HISC_DROPDOWN, 0, 0, 0, 0, 1, 1, 1, 1, 0x0e0e0c)
                r(HISC_DROPDOWN, 0, 0, 2, 2, 1, 1, 1, 1, 0x474745)
                g(HISC_DROPDOWN, 2, 0, 16, 16, 0, 0, 2, 1, SCROLLBAR_V2_1)
                check(next == HISC_TYPE_TEXT)
                t(HISC_DROPDOWN, -10, 0, 60, 20, 0, 1, 1, 1, "Deadman")
                g(HISC_DROPDOWN, -54, 0, 13, 13, 0, 0, 1, 1, HISCORES_ICON_DEADMAN)
                // [proc,hiscores_inputfield_setup] 7525: black trans 192 filled + black trans 128 box + the p12 white input field.
                r(HISC_INPUT, 0, 0, 0, 0, 1, 1, 1, 1, 0, filled = true, opacity = 192)
                r(HISC_INPUT, 0, 0, 0, 0, 1, 1, 1, 1, 0, opacity = 128)
                check(next == HISC_NAME_TEXT)
                t(HISC_INPUT, 4, 0, 8, 0, 1, 1, 0, 1, "", ax = 0, colour = 0xffffff)
                withOps(HISC_INPUT, listOf("Look up"))
                // [proc,hiscores_lookup_toggle_update] 7544: ~stonebutton_draw + the p12 label; op 1 Enable/Disable (server).
                withOps(HISC_TOGGLE, listOf("Enable in-world lookup"))
                frame(HISC_TOGGLE, 223, 30)
                check(next == HISC_TOGGLE_TEXT)
                t(HISC_TOGGLE, 0, 0, 0, 0, 1, 1, 1, 1, "<col=ff981f>In-world lookup: </col><col=ff0000>Disabled</col>", colour = 0xff981f)
                // [proc,hiscores_create_header] 7512 ("Skills") at the top of hiscores_skills 7.
                patch(HISC_SKILLS, y = HISC_SKILLS_Y, h = HISC_SKILLS_H)
                check(next == HISC_HEADER_FIRST)
                g(HISC_SKILLS, 0, 0, 0, 33, 1, 0, 1, 0, TRADEBACKING_DARK, tiling = true)
                r(HISC_SKILLS, 0, 0, 0, 33, 1, 0, 1, 0, 0x0e0e0c)
                r(HISC_SKILLS, 0, 1, 2, 31, 1, 0, 1, 0, 0x474745)
                t(HISC_SKILLS, 0, 0, 12, 33, 1, 0, 2, 0, "Skills", f = 496, ax = 0)
                g(HISC_SKILLS, 2, 1, 30, 30, 0, 0, 2, 0, ICON_TRACKER_OPEN)
                g(HISC_SKILLS, 0, 33, 0, 43, 1, 1, 1, 0, TRADEBACKING_DARK, tiling = true)
                r(HISC_SKILLS, 0, 10, 0, 42, 1, 1, 1, 2, 0x0e0e0c)
                r(HISC_SKILLS, 0, 11, 2, 44, 1, 1, 1, 2, 0x474745)
                // [proc,hiscores_skills_setup] 7472 + [proc,hiscores_draw_entry] 7509: 3 columns of width/3 (234 / 3 = 78), icon 25x25
                // at col*78 + 39 - 25, the level "--" (p12 0xff981f, 36x25) at col*78 + 39, rows of 30 from y 43. The tooltip
                // (hiscores_set_tooltip) becomes op 1 of a hit layer over the entry (2 x 25 wide): the 667 mouse-over text.
                check(next == HISC_ENTRY_FIRST)
                for ((k, skill) in HISC_SKILLS_ORDER.withIndex()) {
                    val x = (k % 3) * 78 + 39
                    val y = 43 + (k / 3) * 30
                    g(HISC_SKILLS, x - 25, y, 25, 25, 0, 0, 0, 0, skill.second)
                    t(HISC_SKILLS, x, y, 36, 25, 0, 0, 0, 0, "--")
                    add(C(next++, 0, x - 25, y, 50, 25, HISC_SKILLS, 0, 0, 0, 0, false, ops = listOf(skill.first)))
                }
                // Combat (side_icons,0) and Overall (side_icons,1): width/2 = 117 halves, 33x36, at y 43 + 240.
                val y = 43 + 8 * 30
                g(HISC_SKILLS, 58 - 36, y, 33, 36, 0, 0, 0, 0, SIDE_ICONS_0, tiling = true)
                t(HISC_SKILLS, 58, y, 33, 36, 0, 0, 0, 0, "--")
                add(C(next++, 0, 58 - 36, y, 66, 36, HISC_SKILLS, 0, 0, 0, 0, false, ops = listOf("Combat")))
                g(HISC_SKILLS, 58, y, 33, 36, 0, 0, 2, 0, SIDE_ICONS_1, tiling = true)
                t(HISC_SKILLS, 58 - 36, y, 33, 36, 0, 0, 2, 0, "--")
                add(C(next++, 0, 58 - 36, y, 66, 36, HISC_SKILLS, 0, 0, 2, 0, false, ops = listOf("Overall")))
                check(next == HISC_END) { "894 ends at $next, expected $HISC_END" }
                // DMM-OSRS-GELIJK 46: Activities 8 and Bosses 9 under the skills ([proc,hiscores_content_position]: one after the
                // other from 126), the same header ([proc,hiscores_create_header]) and entries ([proc,hiscores_draw_entry]).
                fun section(layer: Int, title: String, rows: List<Pair<String, Int>>) {
                    g(layer, 0, 0, 0, 33, 1, 0, 1, 0, TRADEBACKING_DARK, tiling = true)
                    r(layer, 0, 0, 0, 33, 1, 0, 1, 0, 0x0e0e0c)
                    r(layer, 0, 1, 2, 31, 1, 0, 1, 0, 0x474745)
                    t(layer, 0, 0, 12, 33, 1, 0, 2, 0, title, f = 496, ax = 0)
                    g(layer, 2, 1, 30, 30, 0, 0, 2, 0, ICON_TRACKER_OPEN)
                    g(layer, 0, 33, 0, 43, 1, 1, 1, 0, TRADEBACKING_DARK, tiling = true)
                    r(layer, 0, 10, 0, 42, 1, 1, 1, 2, 0x0e0e0c)
                    r(layer, 0, 11, 2, 44, 1, 1, 1, 2, 0x474745)
                    for ((k, row) in rows.withIndex()) {
                        val x = (k % 3) * 78 + 39
                        val y = 43 + (k / 3) * 30
                        g(layer, x - 25, y, 25, 25, 0, 0, 0, 0, row.second)
                        t(layer, x, y, 36, 25, 0, 0, 0, 0, "--")
                        add(C(next++, 0, x - 25, y, 50, 25, layer, 0, 0, 0, 0, false, ops = listOf(row.first)))
                    }
                }
                val actY = HISC_SKILLS_Y + HISC_SKILLS_H
                patch(HISC_ACTIVITIES, hidden = false, y = actY, h = HISC_ACTIVITIES_H)
                section(HISC_ACTIVITIES, "Activities", HISC_ACTIVITIES_ORDER)
                check(next == HISC_ACT_END) { "894 activities end at $next, expected $HISC_ACT_END" }
                patch(HISC_BOSSES, hidden = false, y = actY + HISC_ACTIVITIES_H, h = HISC_BOSSES_H)
                section(HISC_BOSSES, "Bosses", HISC_BOSSES_ORDER)
                check(next == HISC_BOSS_END) { "894 bosses end at $next, expected $HISC_BOSS_END" }
                // The group (GIM) sections stay empty and hidden; the container scrolls skills, activities and bosses.
                for (id in listOf(19, 21, 23, 25)) patch(id, hidden = true)
                list.first { it.id == HISC_CONTAINER }.scrollH = actY + HISC_ACTIVITIES_H + HISC_BOSSES_H
                list.first { it.id == HISC_SCROLLBAR }.scrollbarFor = HISC_CONTAINER
                extras += "hiscores type text $HISC_TYPE_TEXT | name text $HISC_NAME_TEXT (op 1 Look up on $HISC_INPUT) | lookup toggle " +
                    "$HISC_TOGGLE text $HISC_TOGGLE_TEXT | skills header $HISC_HEADER_FIRST.., entries $HISC_ENTRY_FIRST..${HISC_END - 1} (per " +
                    "OSRS slot k: icon, level, hit layer; 24 Combat, 25 Overall) | activities $HISC_ACT_FIRST..${HISC_ACT_END - 1}, bosses " +
                    "$HISC_BOSS_FIRST..${HISC_BOSS_END - 1} (icon, score, hit layer) | scrollbar $HISC_SCROLLBAR -> container $HISC_CONTAINER"
                reports += "894 not rebuilt: the hiscores type dropdown (one type here), settings cog 11, the collapse of the Skills " +
                    "headers, the hover tooltip box (op 1 mouse-over text instead), the " +
                    "input field (the server asks the name), 'Lookup failed!' 15 is the server's"
            }
            126 -> {
                val first = next
                for (t in SIDE_TOOLS) {
                    withOps(t, ops("Store", t >= 7))
                    frame(t, 95, 43)
                    add(C(next++, 4, 0, 2, 10, 16, t, 1, 0, 1, 0, false, font = font(494), alignX = 1, alignY = 0, shadow = true, colour = 0xbb0000))
                    add(C(next++, 4, 10, 3, 5, 20, t, 1, 1, 1, 1, false, font = font(494), alignX = 0, alignY = 1, shadow = true, colour = 0xbb0000))
                    add(C(next++, 5, 5, 1, 36, 32, t, 0, 0, 2, 2, false, outline = 1, graphicShadow = 0x333333))
                }
                extras += "side tools (2751) components=$first..${next - 1} (per OSRS layer 1+k: 9 frame, name, count, item = 12 each from $first + 12k)"
                reports += "126 stone buttons: mouse-over swap to v2_stone_button_in (2751 onMouseRepeat) not rebuilt"
            }
        }
    }

    /**
     * [BAR_SOURCE] (int component, int width, int colour): IF_SETSIZE(width, 16, abs, abs) + IF_SETCOLOUR - [proc,ge_status_drawbar]
     * 812 (cc_setsize + cc_setcolour) for a static bar; 667 has no server IF_SETSIZE. Same encoding as [setOpsScript].
     */
    fun barScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val pushConstantInt = 0; val ret = 21; val pushIntLocal = 33; val ifSetSize = 2001; val ifSetColour = 2101
        out.write(0) // no name
        val ops = listOf(
            pushIntLocal to 1, pushConstantInt to 16, pushConstantInt to 0, pushConstantInt to 0, pushIntLocal to 0, ifSetSize to 0,
            pushIntLocal to 2, pushIntLocal to 0, ifSetColour to 0, ret to 0)
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(3); u16(0); u16(0) // int / string / long locals
        u16(3); u16(0); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }

    /**
     * [ITEMSET_SOURCE] (int component, int trans, string op1): IF_SETTRANS (2103) + IF_SETOP 1 - [proc,itemsets_draw] 8023
     * (cc_settrans 0 / 130 + cc_setop(1, "Pack" / "Contents")). Same encoding as [setOpsScript].
     */
    fun itemSetScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val pushConstantInt = 0; val ret = 21; val pushIntLocal = 33; val pushStringLocal = 35; val ifSetTrans = 2103; val ifSetOp = 2300
        out.write(0) // no name
        val ops = listOf(
            pushIntLocal to 1, pushIntLocal to 0, ifSetTrans to 0,
            pushStringLocal to 0, pushConstantInt to 1, pushIntLocal to 0, ifSetOp to 0, ret to 0)
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(2); u16(1); u16(0) // int / string / long locals
        u16(2); u16(1); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }

    /** Table key of [transScript]: [clientscript,4070] fades the wave of tempoross_hud (437:5); the server sends the steps. */
    const val TRANS_SOURCE = 437001

    /** [TRANS_SOURCE] (int component, int trans): IF_SETTRANS (2103). Same encoding as [setOpsScript]. */
    fun transScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val ret = 21; val pushIntLocal = 33; val ifSetTrans = 2103
        out.write(0) // no name
        val ops = listOf(pushIntLocal to 1, pushIntLocal to 0, ifSetTrans to 0, ret to 0)
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(2); u16(0); u16(0) // int / string / long locals
        u16(2); u16(0); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }

    /** Table key of [noNumScript] (OSRS cc_setobject_nonum, e.g. the 243 reward icons). */
    const val NONUM_SOURCE = 243001

    /**
     * [NONUM_SOURCE] (int component, int obj): IF_SETOBJECT_NONUM (2205 = cc 1205 on a component; pops component, then obj, num) -
     * the object without its count, as OSRS cc_setobject_nonum ([proc,pest_rewards_itemdraw]); IF_SETOBJECT draws "1" on a stackable.
     * Same encoding as [setOpsScript].
     */
    fun noNumScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val pushConstantInt = 0; val ret = 21; val pushIntLocal = 33; val ifSetObjectNoNum = 2205
        out.write(0) // no name
        val ops = listOf(pushIntLocal to 1, pushConstantInt to 1, pushIntLocal to 0, ifSetObjectNoNum to 0, ret to 0)
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(2); u16(0); u16(0) // int / string / long locals
        u16(2); u16(0); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }

    /** [SETOPS_SOURCE] (int component, string op1, string op2, string op3, string op4): IF_SETOP 1..4 (an empty op is not shown). */
    fun setOpsScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val pushConstantInt = 0; val ret = 21; val pushIntLocal = 33; val pushStringLocal = 35; val ifSetOp = 2300
        out.write(0) // no name
        val ops = ArrayList<Pair<Int, Int>>()
        for (k in 1..4) {
            ops += pushStringLocal to (k - 1); ops += pushConstantInt to k; ops += pushIntLocal to 0; ops += ifSetOp to 0
        }
        ops += ret to 0
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(1); u16(4); u16(0) // int / string / long locals
        u16(1); u16(4); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }
}
