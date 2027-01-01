package gg.rsmod.plugins.content.items.teletabs

import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.prepareForTeleport
import gg.rsmod.plugins.content.magic.teleports.TeleportSpell
import gg.rsmod.plugins.content.quests.finishedQuest

private val LOCATIONS =
    mapOf(
        Items.VARROCK_TELEPORT to Area(3210, 3423, 3216, 3425),
        Items.FALADOR_TELEPORT to Area(2961, 3376, 2969, 3385),
        Items.LUMBRIDGE_TELEPORT to Area(3221, 3218, 3222, 3219),
        Items.CAMELOT_TELEPORT to Area(2756, 3476, 2758, 3480),
        Items.ARDOUGNE_TELEPORT to Area(2659, 3300, 2665, 3310),
        Items.WATCHTOWER_TPORT to TeleportSpell.WATCHTOWER.endArea,
        Items.RIMMINGTON_TABLET to Area(2953, 3222, 2956, 3226),
        Items.TAVERLEY_TABLET to Area(2893, 3463, 2894, 3467),
        Items.POLLNIVNEACH_TABLET to Area(3338, 3003, 3342, 3004),
        Items.RELLEKKA_TABLET to Area(2668, 3631, 2671, 3632),
        Items.BRIMHAVEN_TABLET to Area(2757, 3176, 2758, 3179),
        Items.YANILLE_TABLET to Area(2542, 3095, 2545, 3096),
        Items.TROLLHEIM_TABLET to Area(2888, 3678, 2893, 3681),
        // 2026-09-22 item-option census: the Runecrafting guild / altar tablets advertised "Break" with no handler.
        // Landing squares: Void donor runecrafting.areas.toml / wizards_tower.areas.toml (`<altar>_teleport`), which
        // Void's tablet route reads by the tablet's own item name.
        Items.RUNECRAFTING_GUILD_TELEPORT to Area(1695, 5463, 1697, 5465),
        Items.AIR_ALTAR_TELEPORT to Area(3124, 3406, 3125, 3407),
        Items.MIND_ALTAR_TELEPORT to Area(2979, 3512, 2980, 3513),
        Items.WATER_ALTAR_TELEPORT to Area(3182, 3162, 3183, 3163),
        Items.EARTH_ALTAR_TELEPORT to Area(3304, 3475, 3304, 3476),
        Items.FIRE_ALTAR_TELEPORT to Area(3309, 3251, 3311, 3253),
        Items.BODY_ALTAR_TELEPORT to Area(3050, 3442, 3051, 3443),
        Items.COSMIC_ALTAR_TELEPORT to Area(2406, 4382, 2408, 4384),
        Items.CHAOS_ALTAR_TELEPORT to Area(3057, 3588, 3058, 3589),
        Items.NATURE_ALTAR_TELEPORT to Area(2864, 3022, 2866, 3024),
        Items.LAW_ALTAR_TELEPORT to Area(2856, 3378, 2857, 3379),
        Items.DEATH_ALTAR_TELEPORT to Area(1863, 4637, 1864, 4640),
        Items.BLOOD_ALTAR_TELEPORT to Area(3558, 9777, 3559, 9778),
        Items.ASTRAL_ALTAR_TELEPORT to Area(2150, 3860, 2152, 3863),
        // SPELER-20261205-19: OSRS Wiki 'Barrows teleport (tablet)': "teleport the player right next to the entrance" - the same
        // Barrows square as teleport_items.plugin.kts Dest("Barrows", Tile(3561, 3311)).
        Items.BARROWS_TELEPORT to Area(3561, 3311, 3561, 3311),
        // SPELER-20261205-19/09 (OSRS Wiki, e.g. 'Paddewwa teleport (tablet)': the tablet "teleports the player to the same location as
        // the spell"): the Ancient and Lunar tablets land in the area of the spell of the same name.
        // Wilderness tablet landing areas from the OSRS Wiki maps on the individual tablet pages.
        Items.ANNAKARL_TELEPORT_TABLET to TeleportSpell.ANNAKARL.endArea,
        Items.CARRALLANGER_TELEPORT_TABLET to TeleportSpell.CARRALLANGAR.endArea,
        Items.DAREEYAK_TELEPORT_TABLET to TeleportSpell.DAREEYAK.endArea,
        Items.GHORROCK_TELEPORT_TABLET to TeleportSpell.GHORROCK.endArea,
        Items.KHARYRLL_TELEPORT_TABLET to TeleportSpell.KHARYRLL.endArea,
        Items.LASSAR_TELEPORT_TABLET to TeleportSpell.LASSAR.endArea,
        Items.PADDEWWA_TELEPORT_TABLET to TeleportSpell.PADDEWWA.endArea,
        Items.SENNTISTEN_TELEPORT_TABLET to TeleportSpell.SENNTISTEN.endArea,
        Items.MOONCLAN_TELEPORT_TABLET to TeleportSpell.MOONCLAN.endArea,
        Items.OURANIA_TELEPORT_TABLET to TeleportSpell.OURANIA.endArea,
        Items.WATERBIRTH_TELEPORT_TABLET to TeleportSpell.WATERBIRTH.endArea,
        Items.BARBARIAN_TELEPORT_TABLET to TeleportSpell.BARBARIAN.endArea,
        Items.KHAZARD_TELEPORT_TABLET to TeleportSpell.KHAZARD.endArea,
        Items.FISHING_GUILD_TELEPORT_TABLET to TeleportSpell.FISHING_GUILD.endArea,
        Items.CATHERBY_TELEPORT_TABLET to TeleportSpell.CATHERBY.endArea,
        Items.ICE_PLATEAU_TELEPORT_TABLET to TeleportSpell.ICE_PLATEAU.endArea,
        // SPELER-20261205-19/10: the Arceuus tablets (OSRS 19615-19627, imported 25742-25748). HERC stap 6 N1 18-12: landing tiles
        // from RuneLite shortest-path transports/teleportation_tablets.tsv (live OSRS; Zenyte's Draynor 3111,3326, Salve 3439,3487,
        // West Ardougne 2524,3306, Mind altar 2976,3519 and Harmony 3801,2857 lay 9-26 tiles off); Cemetery = OSRS Wiki map.
        Items.DRAYNOR_MANOR_TELEPORT_TABLET to Area(3109, 3351, 3109, 3351),
        Items.MIND_ALTAR_TELEPORT_TABLET to Area(2979, 3510, 2979, 3510),
        Items.SALVE_GRAVEYARD_TELEPORT_TABLET to Area(3433, 3461, 3433, 3461),
        Items.FENKENSTRAINS_CASTLE_TELEPORT_TABLET to Area(3548, 3529, 3548, 3529),
        Items.WEST_ARDOUGNE_TELEPORT_TABLET to Area(2500, 3290, 2500, 3290),
        Items.HARMONY_ISLAND_TELEPORT_TABLET to Area(3797, 2866, 3797, 2866),
        Items.CEMETERY_TELEPORT_TABLET to Area(2979, 3762, 2981, 3764),
        Items.WILDERNESS_CRABS_TELEPORT to Area(3351, 3781, 3353, 3783),
    )

/**
 * SPELER-20261205-19/10 (OSRS Wiki 'Salve graveyard teleport (tablet)' / 'Fenkenstrain's castle teleport (tablet)': requirement
 * "Priest in Peril"): these two refuse until the quest is done. Harmony Island (The Great Brain Robbery) has no requirement here because
 * that quest does not exist on this server (agent choice, card F).
 */
private val PRIEST_IN_PERIL_TABLETS = setOf(Items.SALVE_GRAVEYARD_TELEPORT_TABLET, Items.FENKENSTRAINS_CASTLE_TELEPORT_TABLET)

/** Tablets whose landing square is not on the ground floor (Void: runecrafting_guild_teleport level = 2). */
private val HEIGHTS = mapOf(Items.RUNECRAFTING_GUILD_TELEPORT to 2)

/**
 * SPELER-20261205-19/12 (OSRS Wiki 'Annakarl teleport (tablet)': requirement "Desert Treasure I completed"): the Ancient tablets need the
 * same unlock as the Ancient spellbook (Spellbooks.hasAccess), checked before anything is used.
 */
private val ANCIENT_TABLETS = setOf(
    Items.ANNAKARL_TELEPORT_TABLET, Items.CARRALLANGER_TELEPORT_TABLET, Items.DAREEYAK_TELEPORT_TABLET, Items.GHORROCK_TELEPORT_TABLET,
    Items.KHARYRLL_TELEPORT_TABLET, Items.LASSAR_TELEPORT_TABLET, Items.PADDEWWA_TELEPORT_TABLET, Items.SENNTISTEN_TELEPORT_TABLET,
)

/**
 * SPELER-20261205-19/11 (OSRS Wiki 'Annakarl teleport (tablet)', update 7 October 2020: "Break ... will warn players if they really wish
 * to teleport into the Wilderness. A new right-click Configure option can remove and reactivate the warning at will"; varbit 6286
 * 'Show warning when casting: Annakarl Teleport'): the tablets with a 'Configure' option keep a warning switch per tablet (on by
 * default). Break asks first when the warning is on and the landing area is in the Wilderness. Wording: the server's own Wilderness
 * obelisk question (no OSRS text found - agent choice, card F).
 */
private val CONFIGURABLE = ANCIENT_TABLETS + Items.ICE_PLATEAU_TELEPORT_TABLET + Items.CEMETERY_TELEPORT_TABLET + Items.WILDERNESS_CRABS_TELEPORT

private val WARN_KEYS = CONFIGURABLE.associateWith { tab -> gg.rsmod.game.model.attr.AttributeKey<Int>(persistenceKey = "teletab_wild_warn_off_$tab") }

fun warnKey(tab: Int) = WARN_KEYS.getValue(tab)

fun Player.wildernessWarningOn(tab: Int): Boolean = (attr[warnKey(tab)] ?: 0) == 0

fun Player.toggleWildernessWarning(tab: Int) {
    val on = !wildernessWarningOn(tab)
    attr[warnKey(tab)] = if (on) 0 else 1
    message(if (on) "You will now be warned before this tablet teleports you into the Wilderness." else "You will no longer be warned before this tablet teleports you into the Wilderness.")
}

LOCATIONS.forEach { item, endTile ->
    on_item_option(item = item, option = "break") {
        if (item in ANCIENT_TABLETS && !gg.rsmod.plugins.content.magic.Spellbooks.hasAccess(player, gg.rsmod.plugins.api.Spellbook.ANCIENT)) {
            player.message("You need to complete Desert Treasure to use this tablet.")
            return@on_item_option
        }
        // SPELER-20261205-19/13 (OSRS Wiki 'Moonclan teleport (tablet)': usable after visiting Lunar Isle in Lunar Diplomacy; the
        // magic tablet list: "completion of Lunar Diplomacy is required"): the same unlock as the Lunar spellbook.
        if (item == Items.MOONCLAN_TELEPORT_TABLET && !gg.rsmod.plugins.content.magic.Spellbooks.hasAccess(player, gg.rsmod.plugins.api.Spellbook.LUNAR)) {
            player.message("You need to complete Lunar Diplomacy to use this tablet.")
            return@on_item_option
        }
        // OSRS Wiki "Ardougne teleport (tablet)": "Using the tablet requires completion of Plague City".
        if (item == Items.ARDOUGNE_TELEPORT && !gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Plague City")) {
            player.message("You need to complete Plague City to use this tablet.")
            return@on_item_option
        }
        // OSRS Wiki "West ardougne teleport (tablet)": completion of Biohazard.
        if (item == Items.WEST_ARDOUGNE_TELEPORT_TABLET && !gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Biohazard")) {
            player.message("You need to complete Biohazard to use this tablet.")
            return@on_item_option
        }
        if (item in PRIEST_IN_PERIL_TABLETS && !player.finishedQuest(gg.rsmod.plugins.content.quests.impl.PriestInPeril)) {
            player.message("You need to complete Priest in Peril to use this tablet.")
            return@on_item_option
        }
        val wild = endTile.bottomLeft.getWildernessLevel() > 0
        if (item in CONFIGURABLE && wild && player.wildernessWarningOn(item)) {
            player.queue {
                if (options("Teleport into the Wilderness.", "Stay here.", title = "Warning: this teleports you into the Wilderness.") == 1) {
                    player.teleport(endTile, item)
                }
            }
            return@on_item_option
        }
        player.teleport(endTile, item)
    }
}

CONFIGURABLE.filter { tab -> world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, tab).inventoryMenu.any { it?.lowercase() == "configure" } }.forEach { tab ->
    on_item_option(item = tab, option = "configure") { player.toggleWildernessWarning(tab) }
}

fun Player.teleport(
    endArea: Area,
    tab: Int,
) {
    if (!inventory.contains(tab)) {
        return
    }
    val self = this
    // Deadman PvP guards plan (2026-09-16): the two-arg canTeleport overload makes a skulled
    // player's 7-second countdown complete this action automatically. This callback cannot be
    // suspend (it runs later, outside this queue task's own coroutine), so it re-queues its own
    // short animation sequence. Everything inside is qualified with `self.` (not left implicit)
    // because the queue{} lambda's own receiver is QueueTask, not Player - an unqualified `lock`
    // here would otherwise try to resolve against QueueTask's own member instead of Player's.
    self.canTeleport(TeleportType.MODERN) {
        self.queue(TaskPriority.STRONG) {
            if (!self.inventory.contains(tab)) {
                return@queue
            }
            if (!self.inventory.remove(item = tab).hasSucceeded()) return@queue
            self.prepareForTeleport()
            self.lock = LockState.FULL_WITH_DAMAGE_IMMUNITY
            self.animate(id = Anims.USE_TELETAB_1, delay = 16)
            // SYNTH_SOUND volume is a 0..255 mixer value; Void/Novite use 255 for normal effects.
            self.playSound(Sfx.POH_TABLET_BREAK_TELEPORT, delay = 15)
            wait(cycles = 3)
            self.graphic(Gfx.TAB_TELEPORT)
            self.animate(id = Anims.USE_TELETAB_2)
            wait(cycles = 2)
            self.animate(id = Anims.RESET)
            self.unlock()
            self.moveTo(tile = gg.rsmod.game.model.collision.Landing.pick(world.collision, endArea, HEIGHTS[tab] ?: 0))
        }
    }
}
