package gg.rsmod.plugins.content.items

import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.activity.pyramid_plunder.PlunderSceptre
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * Teleport items whose cache options had no handler (2026-09-22 item-option census, owner: "audit the complete teleport
 * system ... fix every discovered teleport"). One route for all of them: [itemTeleport] checks the teleport rules, uses
 * a charge (replacing the item with its next-lower charge, or removing it), then teleports.
 *
 * Destinations:
 * - Camulet, Digsite pendant, Pharaoh's sceptre: the Void donor's same-era areas (camulet_teleport, dig_site_teleport,
 *   jalsavrah/jaleustrophos/jaldraocht_teleport) and its charge rules (Camulet 4 charges; sceptre 3 charges).
 * - Void seal (8 charges, "Once its 8 charges are used, it dissolves"), Ardougne cloaks, Karamja gloves 3/4, Juju teleport
 *   spiritbag (single use), Witchdoctor mask, Drakan's medallion, Teleport crystal (2011: one-click Lletya, 4 charges,
 *   then the tiny elf crystal): RS Wiki `{{Teleport map}}` squares on each item's page.
 * ADAPTED: items with no sourced animation use TeleportType.JEWELRY. Quest requirements the cache has no quest system for
 * (Mourning's End, The Branches of Darkmeyer, ...) are not enforced, as with Ava's devices (owner decision).
 */
data class Dest(val name: String, val tile: Tile)

fun Player.itemTeleport(
    item: Int,
    worn: EquipmentType?,
    next: Int?,
    dest: Tile,
    type: TeleportType = TeleportType.JEWELRY,
    onUse: (() -> Unit)? = null,
) {
    canTeleport(type) {
        if (worn != null) {
            if (equipment[worn.id]?.id != item) return@canTeleport
            if (next != null) equipment[worn.id] = if (next > 0) Item(next) else null
        } else {
            val slot = inventory.getItemIndex(item, skipAttrItems = false)
            if (slot == -1) return@canTeleport
            if (next != null) {
                inventory.remove(item, beginSlot = slot)
                if (next > 0) inventory.add(next, beginSlot = slot)
            }
        }
        onUse?.invoke()
        queue(TaskPriority.STRONG) { teleport(dest, type) }
    }
}

/** Binds [option] (inventory or worn) of [item] to a menu of [dests] (one destination teleports straight away). */
fun bindTeleport(
    item: Int,
    option: String,
    worn: EquipmentType?,
    next: Int?,
    dests: List<Dest>,
    type: TeleportType = TeleportType.JEWELRY,
) {
    val logic: Plugin.() -> Unit = {
        if (dests.size == 1) {
            player.itemTeleport(item, worn, next, dests[0].tile, type)
        } else {
            player.queue {
                val choice = options(*dests.map { it.name }.toTypedArray(), "Nowhere.", title = "Where would you like to teleport to?")
                dests.getOrNull(choice - 1)?.let { player.itemTeleport(item, worn, next, it.tile, type) }
            }
        }
    }
    if (worn == null) on_item_option(item = item, option = option, logic = logic) else on_equipment_option(item, option = option, logic = logic)
}

fun bindChain(
    chain: IntArray,
    option: String,
    slot: EquipmentType,
    dests: List<Dest>,
    last: Int = -1,
) {
    chain.forEachIndexed { i, item ->
        val next = chain.getOrNull(i + 1) ?: last
        bindTeleport(item, option, null, next, dests)
        bindTeleport(item, option, slot, next, dests)
    }
}

// 667 ferocious ring: Kuradal only (RS Wiki; Void kuradals_teleport), five charges then disappears.
FerociousRing.ids.forEach { id ->
    val next = FerociousRing.next(id)!!
    val destination = listOf(Dest("Kuradal", FerociousRing.destination))
    bindTeleport(id, "Rub", null, next, destination, TeleportType.FEROCIOUS_RING)
    bindTeleport(id, "Kuradal", EquipmentType.RING, next, destination, TeleportType.FEROCIOUS_RING)
}

// Digsite pendant (5) -> (1), then gone.
bindChain(
    intArrayOf(Items.DIGSITE_PENDANT_5, Items.DIGSITE_PENDANT_4, Items.DIGSITE_PENDANT_3, Items.DIGSITE_PENDANT_2, Items.DIGSITE_PENDANT_1),
    "Rub",
    EquipmentType.AMULET,
    // The Lithkren Vault (rune and adamant dragons); its barriers ask for the Dragon Slayer II unlock, the landing does not.
    if (gg.rsmod.plugins.content.bosses.vault.VaultDragons.ready()) {
        listOf(Dest("Digsite.", Tile(3340, 3445)), Dest("Lithkren.", gg.rsmod.plugins.content.bosses.vault.LithkrenVault.arrival()))
    } else {
        listOf(Dest("Digsite.", Tile(3340, 3445)))
    },
)

// Void seal (8) -> (1), then it dissolves (RS Wiki "Void knight seal", {{Teleport map|2658,2660}}).
bindChain(
    intArrayOf(
        Items.VOID_SEAL_8, Items.VOID_SEAL_7, Items.VOID_SEAL_6, Items.VOID_SEAL_5,
        Items.VOID_SEAL_4, Items.VOID_SEAL_3, Items.VOID_SEAL_2, Items.VOID_SEAL_1,
    ),
    "Rub",
    EquipmentType.AMULET,
    listOf(Dest("Void Knights' Outpost.", Tile(2658, 2660))),
)

// Teleport crystal (4) -> (1), then the tiny elf crystal. 2011: one-click teleport to Lletya ({{Teleport map|2332,3170}}).
listOf(Items.TELEPORT_CRYSTAL_4, Items.TELEPORT_CRYSTAL_3, Items.TELEPORT_CRYSTAL_2, Items.TELEPORT_CRYSTAL_1).let { chain ->
    chain.forEachIndexed { i, item ->
        bindTeleport(item, "Activate", null, chain.getOrNull(i + 1) ?: Items.TINY_ELF_CRYSTAL, listOf(Dest("Lletya.", Tile(2332, 3170))))
    }
}

// Camulet: 4 charges kept on the player (Void Camulet.kt), recharged with ugthanki dung.
val CAMULET_CHARGES = AttributeKey<Int>("camulet_charges")
// OSRS Wiki 'Camulet': inside the temple near Lazim; with the hard Desert Diary also the entrance near the quarry (DIARIES-OSRS 87).
val CAMULET_INSIDE = Tile(3105, 9315)
val CAMULET_ENTRANCE = Tile(3191, 2924)

fun Player.camuletCharges(): Int = attr[CAMULET_CHARGES] ?: 4

fun Plugin.rubCamulet(worn: EquipmentType?) {
    if (player.camuletCharges() <= 0) {
        player.message("Your Camulet has run out of teleport charges. You can renew them by applying camel dung.")
        return
    }
    fun go(dest: Tile) = player.itemTeleport(Items.CAMULET, worn, null, dest) {
        player.attr[CAMULET_CHARGES] = player.camuletCharges() - 1
        player.message("You rub the amulet...")
    }
    if (!Diaries.hasClaimed(player, Diaries.Diary.DESERT, Diaries.Tier.HARD)) {
        go(CAMULET_INSIDE)
        return
    }
    player.queue {
        when (options("Inside Enakhra's Temple.", "Enakhra's Temple entrance.", "Nowhere.", title = "Where would you like to teleport to?")) {
            1 -> go(CAMULET_INSIDE)
            2 -> go(CAMULET_ENTRANCE)
        }
    }
}

on_item_option(item = Items.CAMULET, option = "Rub") { rubCamulet(null) }
on_equipment_option(Items.CAMULET, option = "Rub") { rubCamulet(EquipmentType.AMULET) }
on_item_option(item = Items.CAMULET, option = "Check-charge") {
    val charges = player.camuletCharges()
    player.message("Your Camulet has $charges ${if (charges == 1) "charge" else "charges"} left.")
    if (charges == 0) player.message("You can recharge it by applying camel dung.")
}
// PROJECT48 run 4 O20 (Enakhra's Lament ONTGR): a bucket of Ugthanki dung on the Camulet = 4 charges again (OSRS Wiki 'Camulet';
// lines + bucket back: Void Camulet.kt itemOnItem ugthanki_dung).
on_item_on_item(item1 = Items.UGTHANKI_DUNG, item2 = Items.CAMULET) {
    if (player.camuletCharges() >= 4) {
        player.message("Your Camulet already has 4 charges.")
        return@on_item_on_item
    }
    if (player.inventory.remove(Items.UGTHANKI_DUNG, 1).hasSucceeded()) {
        player.inventory.add(Items.BUCKET, 1)
        player.message("You recharge the Camulet using camel dung. Yuck!")
        player.attr[CAMULET_CHARGES] = 4
    }
}

// Pharaoh's sceptre (3) -> (1), then the uncharged sceptre.
val SCEPTRE_DESTS =
    listOf(
        Dest("Jalsavrah", Tile(1934, 4428, 3)),
        Dest("Jaleustrophos", Tile(3341, 2827)),
        Dest("Jaldraocht", Tile(3232, 2897)),
    )
/*
 * N462: OSRS Wiki Pharaoh's sceptre - "Jaltevas, the Tomb of the Father. Teleports players next to the obelisk in the necropolis";
 * "Players must commune with the obelisk with the sceptre in your inventory before being able to teleport here" (uncharged works).
 * Obelisk = OSRS necropolis_obelisk 44296 (Commune) at 3316,2718 rot 1 (cache 2686 square 13098). Landing tile: 3313,2718 (Skretzo's shortest-path plugin, teleportation_items.tsv). It was 3317,2716, a blocked tile: you stood fast.
 */
val JALTEVAS = Dest("Jaltevas", Tile(3313, 2718, 0))
val JALTEVAS_UNLOCKED = gg.rsmod.game.model.attr.AttributeKey<Boolean>("sceptre_jaltevas")

/** One charge less on the sceptre that was used; above 3 the number is on the item itself (PlunderSceptre, DIARIES-OSRS 46-48). */
fun Player.sceptreTeleport(item: Int, worn: EquipmentType?, dest: Tile) {
    itemTeleport(item, worn, null, dest) {
        val container = if (worn == null) inventory else equipment
        val slot = worn?.id ?: container.getItemIndex(item, skipAttrItems = false)
        val left = PlunderSceptre.charges(container[slot]!!) - 1
        container[slot] = PlunderSceptre.of(left)
        if (left >= 3) message("Your sceptre has $left charges left.")
    }
}
PlunderSceptre.CHARGED.let { chain ->
    chain.forEach { item ->
        on_item_option(item = item, option = "Teleport") {
            val dests = SCEPTRE_DESTS + listOfNotNull(JALTEVAS.takeIf { player.attr[JALTEVAS_UNLOCKED] == true })
            player.queue {
                val choice = options(*dests.map { it.name }.toTypedArray(), "Nowhere.", title = "Where would you like to teleport to?")
                dests.getOrNull(choice - 1)?.let { dest ->
                    val tile = if (dest == SCEPTRE_DESTS.first()) {
                        gg.rsmod.plugins.content.activity.pyramid_plunder.PyramidPlunder.sceptreLanding(player.world)
                    } else dest.tile
                    player.sceptreTeleport(item, null, tile)
                }
            }
        }
        on_equipment_option(item = item, option = SCEPTRE_DESTS.first().name) {
            val tile = gg.rsmod.plugins.content.activity.pyramid_plunder.PyramidPlunder.sceptreLanding(player.world)
            player.sceptreTeleport(item, EquipmentType.WEAPON, tile)
        }
        SCEPTRE_DESTS.drop(1).forEach { d -> on_equipment_option(item = item, option = d.name) { player.sceptreTeleport(item, EquipmentType.WEAPON, d.tile) } }
    }
}
gg.rsmod.plugins.content.activity.toa.ToaIds.loc(44296)?.let { obelisk ->
    on_obj_option(obj = obelisk, option = "commune") {
        // ONZEKER: the Wiki (Pharaoh's sceptre, Obelisk (Necropolis)) quotes no game message for communing - none is invented here.
        val sceptres = listOf(Items.PHARAOHS_SCEPTRE_3, Items.PHARAOHS_SCEPTRE_2, Items.PHARAOHS_SCEPTRE_1, Items.PHARAOHS_SCEPTRE)
        if (sceptres.none { player.inventory.contains(it) }) {
            player.message(gg.rsmod.game.model.entity.Entity.NOTHING_INTERESTING_HAPPENS)
            return@on_obj_option
        }
        player.attr.put(JALTEVAS_UNLOCKED, true)
    }
    // OSRS Wiki Necropolis (Transportation): 'requires having used the sceptre on the obelisk north of the necropolis mine'.
    listOf(Items.PHARAOHS_SCEPTRE_3, Items.PHARAOHS_SCEPTRE_2, Items.PHARAOHS_SCEPTRE_1, Items.PHARAOHS_SCEPTRE).forEach { sceptre ->
        on_item_on_obj(obj = obelisk, item = sceptre) { player.attr.put(JALTEVAS_UNLOCKED, true) }
    }
}
on_item_option(item = Items.PHARAOHS_SCEPTRE, option = "Teleport") { player.message("Your sceptre has no charges left.") }
on_equipment_option(Items.PHARAOHS_SCEPTRE, option = "Teleport") { player.message("Your sceptre has no charges left.") }

// Ardougne cloaks: Kandarin Monastery ({{Teleport map|2606,3219}}); cloak 2+ also Manor Farm ({{Teleport map|2671,3376}}).
val MONASTERY = Dest("Kandarin Monastery", Tile(2606, 3219))
val ARDOUGNE_FARM = Dest("Ardougne Farm", Tile(2665, 3374))
bindTeleport(Items.ARDOUGNE_CLOAK_1, "Teleport", null, null, listOf(MONASTERY), TeleportType.MONASTERY)
bindTeleport(Items.ARDOUGNE_CLOAK_1, "Kandarin Monastery", EquipmentType.CAPE, null, listOf(MONASTERY), TeleportType.MONASTERY)
listOf(Items.ARDOUGNE_CLOAK_2, Items.ARDOUGNE_CLOAK_3, Items.ARDOUGNE_CLOAK_4).forEach { cloak ->
    on_item_option(item = cloak, option = "Teleports") {
        player.queue {
            when (options("Kandarin Monastery.", "Ardougne Farm.", "Nowhere.", title = "Where would you like to teleport to?")) {
                1 -> player.itemTeleport(cloak, null, null, MONASTERY.tile, TeleportType.MONASTERY)
                2 -> if (gg.rsmod.plugins.content.diaries.DiaryItems.useFarmTele(player, cloak))
                    player.itemTeleport(cloak, null, null, ARDOUGNE_FARM.tile, TeleportType.FARM_PATCH)
                else player.message("You have used all of your Ardougne Farm teleports for today.")
            }
        }
    }
    bindTeleport(cloak, "Kandarin Monastery", EquipmentType.CAPE, null, listOf(MONASTERY), TeleportType.MONASTERY)
    on_equipment_option(cloak, option = "Ardougne Farm") {
        // DIARIES-OSRS: 3 / 5 / unlimited a day (cloak 2 / 3 / 4), shared with the inventory option above.
        if (gg.rsmod.plugins.content.diaries.DiaryItems.useFarmTele(player, cloak))
            player.itemTeleport(cloak, EquipmentType.CAPE, null, ARDOUGNE_FARM.tile, TeleportType.FARM_PATCH)
        else player.message("You have used all of your Ardougne Farm teleports for today.")
    }
}

on_item_option(item = Items.ARDOUGNE_CLOAK_4, option = "Summoning-restore") {
    player.message(gg.rsmod.plugins.content.diaries.DiaryItems.ardougneSummoningRestore(player))
}
on_equipment_option(Items.ARDOUGNE_CLOAK_4, option = "Summoning-restore") {
    player.message(gg.rsmod.plugins.content.diaries.DiaryItems.ardougneSummoningRestore(player))
}

// OSRS-ONTBREKEND-2012/08: the Ardougne max cape keeps the cloak 4 teleports (OSRS Wiki: "Monastery Teleport" / "Farm Teleport",
// worn "Kandarin Monastery" / "Ardougne Farm"; unlimited farm teleports like cloak 4 - counted on cloak 4's daily key).
run {
    val cape = gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes.ARDOUGNE_MAX_CAPE
    val farm: (Player) -> Boolean = { p -> gg.rsmod.plugins.content.diaries.DiaryItems.useFarmTele(p, Items.ARDOUGNE_CLOAK_4) }
    on_item_option(item = cape, option = "Monastery Teleport") { player.itemTeleport(cape, null, null, MONASTERY.tile, TeleportType.MONASTERY) }
    on_item_option(item = cape, option = "Farm Teleport") {
        if (farm(player)) player.itemTeleport(cape, null, null, ARDOUGNE_FARM.tile, TeleportType.FARM_PATCH)
        else player.message("You have used all of your Ardougne Farm teleports for today.")
    }
    bindTeleport(cape, "Kandarin Monastery", EquipmentType.CAPE, null, listOf(MONASTERY), TeleportType.MONASTERY)
    on_equipment_option(cape, option = "Ardougne Farm") {
        if (farm(player)) player.itemTeleport(cape, EquipmentType.CAPE, null, ARDOUGNE_FARM.tile, TeleportType.FARM_PATCH)
        else player.message("You have used all of your Ardougne Farm teleports for today.")
    }
}

// Karamja gloves 3/4: Shilo Village underground gem mine ({{Teleport map|2840,9386}}), unlimited. DIARIES-OSRS 27-11: gloves 4 also
// teleport to Duradel (OSRS Wiki "Karamja gloves 4": "Unlimited teleports to Duradel/Kuradal").
listOf(Items.KARAMJA_GLOVES_3, Items.KARAMJA_GLOVES_4).forEach { gloves ->
    val mine = listOf(Dest("Gem mine", Tile(2840, 9386))) +
        (if (gloves == Items.KARAMJA_GLOVES_4) listOf(Dest("Duradel", Tile(2869, 2981))) else emptyList())
    bindTeleport(gloves, "Teleport", null, null, mine)
    bindTeleport(gloves, "Teleport", EquipmentType.GLOVES, null, mine)
}

// Herblore Habitat, near Papa Mambo ({{Teleport map|2953,2933}}): the spiritbag is used up, the mask is unlimited.
val HERBLORE_HABITAT = listOf(Dest("Herblore Habitat", Tile(2953, 2933)))
bindTeleport(Items.JUJU_TELEPORT_SPIRITBAG, "Teleport", null, -1, HERBLORE_HABITAT, TeleportType.JUJU_SPIRIT)
bindTeleport(Items.WITCHDOCTOR_MASK, "Teleport", null, null, HERBLORE_HABITAT)
bindTeleport(Items.WITCHDOCTOR_MASK, "Teleport", EquipmentType.HEAD, null, HERBLORE_HABITAT)

// Drakan's medallion (released 31 August 2011): the five destinations on RS Wiki "Drakan's medallion".
val MEDALLION_DESTS =
    listOf(
        Dest("Barrows", Tile(3561, 3311)),
        Dest("Burgh de Rott", Tile(3496, 3202)),
        Dest("Meiyerditch", Tile(3627, 9617)),
        Dest("Darkmeyer", Tile(3625, 3365)),
        Dest("Meiyerditch Laboratories", Tile(3633, 9696)),
    )
bindTeleport(Items.DRAKANS_MEDALLION, "Teleport", null, null, MEDALLION_DESTS, TeleportType.DRAKAN_MEDALLION)
bindTeleport(Items.DRAKANS_MEDALLION, "Teleport", EquipmentType.AMULET, null, MEDALLION_DESTS, TeleportType.DRAKAN_MEDALLION)

/**
 * Grand seed pod Squash. Cache evidence: item 9469 advertises Launch and Squash. The 2011 item
 * teleports from up to level 30 Wilderness, consumes one pod, drains Farming by five, and lands
 * beside King Narnode on the Grand Tree ground floor. The landing tile is derived from this
 * cache's King Narnode spawn (2466,3497,0), not guessed.
 *
 * Launch (OSRS Wiki "Grand seed pod"): to the top floor of the Grand Tree by glider, only outdoors, 100 Farming experience and no drain;
 * timing, animation and landing tile from 2009scape GrandSeedPodHandler (Gliders.TA_QUIR_PRIW).
 */
on_item_option(item = Items.GRAND_SEED_POD, option = "Launch") {
    if (world.chunks.get(player.tile, createIfNeeded = false)?.isRoofed(player.tile) == true) {
        player.message("You can only launch the seed pod outdoors.")
        return@on_item_option
    }
    player.canTeleport(TeleportType.GRAND_SEED_POD_LAUNCH) {
        val slot = player.inventory.getItemIndex(Items.GRAND_SEED_POD, skipAttrItems = false)
        if (slot == -1 || !player.inventory.remove(Items.GRAND_SEED_POD, beginSlot = slot).hasSucceeded()) {
            return@canTeleport
        }
        player.addXp(Skills.FARMING, 100.0)
        player.teleport(Tile(2465, 3501, 3), TeleportType.GRAND_SEED_POD_LAUNCH)
    }
}

on_item_option(item = Items.GRAND_SEED_POD, option = "Squash") {
    player.canTeleport(TeleportType.GRAND_SEED_POD) {
        val slot = player.inventory.getItemIndex(Items.GRAND_SEED_POD, skipAttrItems = false)
        if (slot == -1 || !player.inventory.remove(Items.GRAND_SEED_POD, beginSlot = slot).hasSucceeded()) {
            return@canTeleport
        }
        val farming = player.skills.getCurrentLevel(Skills.FARMING)
        player.skills.setCurrentLevel(Skills.FARMING, (farming - 5).coerceAtLeast(0))
        player.teleport(Tile(2465, 3497, 0), TeleportType.GRAND_SEED_POD)
    }
}
