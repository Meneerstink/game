package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.MagicSpells.on_magic_spell_button
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.prepareForTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.magic.teleports.TeleportSpell

/** Player-owned house - see [PlayerHouse]. */

// House teleport tab: same break sequence as the other teletabs (teleport_tab.plugin.kts); the private
// room is allocated on arrival so the allocator's empty-map scan can never release it mid-teleport.
on_item_option(item = Items.TELEPORT_TO_HOUSE, option = "break") {
    val self = player
    self.canTeleport(TeleportType.MODERN) {
        self.queue(TaskPriority.STRONG) {
            if (!self.inventory.contains(Items.TELEPORT_TO_HOUSE)) {
                return@queue
            }
            self.inventory.remove(item = Items.TELEPORT_TO_HOUSE)
            self.prepareForTeleport()
            self.lock = LockState.FULL_WITH_DAMAGE_IMMUNITY
            self.animate(id = Anims.USE_TELETAB_1, delay = 16)
            self.playSound(Sfx.POH_TABLET_BREAK_TELEPORT, delay = 15)
            wait(cycles = 3)
            self.graphic(Gfx.TAB_TELEPORT)
            self.animate(id = Anims.USE_TELETAB_2)
            wait(cycles = 2)
            self.animate(id = Anims.RESET)
            self.unlock()
            if (!enterHouse(self)) {
                self.inventory.add(Items.TELEPORT_TO_HOUSE)
            }
        }
    }
}

// Standard spellbook "Teleport to House" (level 40, 30 Magic XP - OSRS Wiki "Teleport to House"), cast like the other
// teleport spells (teleport_spells.plugin.kts: its runes, MODERN animation/graphics); the house is
// allocated on arrival.
on_magic_spell_button("Teleport to House") { metadata ->
    val requirements = metadata.runes // N72: 1 law, 1 air, 1 earth again (OSRS Wiki "Teleport to House")
    if (!MagicSpells.canCast(player, metadata.lvl, requirements)) {
        return@on_magic_spell_button
    }
    val self = player
    // Handoff 9b: the runes used to be taken before the house was allocated, and lost when no space was free (the tab path refunds
    // its tablet); now the spell is refused before anything is paid when the instance allocator has no room.
    if (!self.world.instanceAllocator.hasFreeSpace()) {
        self.message("Your house can't be reached right now. Try again in a moment.")
        return@on_magic_spell_button
    }
    self.canTeleport(TeleportType.MODERN) {
        MagicSpells.removeRunes(self, requirements, metadata.sprite)
        self.addXp(Skills.MAGIC, 30.0, checkBrawlingGloves = true)
        self.lock = LockState.FULL_WITH_DAMAGE_IMMUNITY
        self.queue(TaskPriority.STRONG) {
            val type = TeleportType.MODERN
            self.prepareForTeleport()
            self.animate(type.animation)
            type.graphic?.let { self.graphic(it) }
            wait(type.teleportDelay)
            enterHouse(self)
            type.endAnimation?.let { self.animate(it) }
            type.endGraphic?.let { self.graphic(it) }
            wait(2)
            self.animate(Anims.RESET)
            self.unlock()
        }
    }
}

fun enterHouse(player: Player): Boolean = PlayerHouse.enter(player)

/*
 * House portals (owner 2026-10-10 night run: every location the cache has a portal for). The rev-667 portal locs carry only
 * "Enter"; it opens the choice OSRS gives as separate options - Home, Build mode, Friend's house (2009scape PortalOptionPlugin /
 * Darkan HouseController: "Go to your house" / "(building mode)" / "Go to a friend's house"). A portal of another town answers
 * "Your house is in <town>." (2009scape). Every way in waits out the Deadman 7-second portal timer (handoff 9b). Owner: nobody
 * but the owner enters a house, so "Friend's house" lets nobody in.
 */
PlayerHouse.Location.values().forEach { location ->
    on_obj_option(obj = location.portal, option = "enter") {
        val home = PlayerHouse.locationOf(player)
        if (home != location) {
            player.message("<col=FF0000>Your house is in ${home.displayName}.")
            return@on_obj_option
        }
        player.queue {
            throughPortal(this, options("Go to your house.", "Go to your house (building mode).", "Go to a friend's house.", "Never mind."))
        }
    }
    // The OSRS portal of Hosidius offers the three ways as options of its own.
    listOf("home" to 1, "build mode" to 2, "friend's house" to 3).filter { (option, _) -> if_obj_has_option(location.portal, option) }.forEach { (option, choice) ->
        on_obj_option(obj = location.portal, option = option) {
            val home = PlayerHouse.locationOf(player)
            if (home != location) {
                player.message("<col=FF0000>Your house is in ${home.displayName}.")
                return@on_obj_option
            }
            player.queue { throughPortal(this, choice) }
        }
    }
}

// OSRS Wiki "House Advertisement": the board beside the Hosidius portal lists houses to visit. Nobody but the owner enters a house here.
val HOUSE_ADVERTISEMENT = 70533
listOf("view", "add-house", "visit-last").filter { if_obj_has_option(HOUSE_ADVERTISEMENT, it) }.forEach { option ->
    on_obj_option(obj = HOUSE_ADVERTISEMENT, option = option) { player.queue { throughPortal(this, 3) } }
}

suspend fun throughPortal(task: QueueTask, choice: Int) {
    val player = task.player
    when (choice) {
        1, 2 ->
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.PORTAL) {
                if (PohBuild.setBuildMode(player, choice == 2)) enterHouse(player)
            }
        3 -> task.messageBox("Only a house's owner can enter it in this world.")
    }
}

// Exit portal: leaving the house is instant (A29, owner 10-10 "Leave house direct, geen timer"; same as House Options > Leave house).
on_obj_option(obj = PlayerHouse.PORTAL, option = "enter") {
    player.moveTo(PlayerHouse.locationOf(player).exit)
}

// Rejuvenation pool (OSRS Wiki "Ornate rejuvenation pool"): restores hitpoints, prayer, run energy and special
// attack, raises reduced stats back to their base level (boosts are kept) and cures poison and venom. The pool is
// the imported OSRS loc (PlayerHouse.POOL), whose only option is "Drink".
on_obj_option(obj = PlayerHouse.POOL, option = "drink") {
    drinkFromPool(player)
}

fun drinkFromPool(player: Player) {
    if (!player.lock.canItemInteract()) {
        return
    }
    // SPELER-20261225-18, OSRS Wiki "Ornate rejuvenation pool": no drink in PvP combat, and one step between two drinks.
    PoolDrink.refusal(player)?.let {
        if (it.isNotEmpty()) player.message(it)
        return
    }
    PoolDrink.drank(player)
    // Same drink animation and liquid sound as potions (Potions.kt); the OSRS pool animation is not in the 667 cache.
    player.animate(Anims.EAT_FOOD)
    player.playSound(Sfx.LIQUID)
    player.message("You drink from the pool and feel completely rejuvenated.")
    player.heal(player.getMaximumLifepoints())
    player.restorePrayer(player.getMaximumPrayerPoints())
    player.runEnergy = 100.0
    AttackTab.setEnergy(player, 100)
    for (skill in 0 until player.skills.maxSkills) {
        if (skill == Skills.CONSTITUTION || skill == Skills.PRAYER) continue
        val base = player.skills.getMaxLevel(skill)
        if (player.skills.getCurrentLevel(skill) < base) {
            player.skills.setCurrentLevel(skill, base)
        }
    }
    Poison.cure(player)
    Venom.cure(player, immunityTicks = 0, announce = false)
}

// Prayer altar (POH gilded altar 13199, option "Pray"); bone offering stays in prayer_altar.plugin.kts. After the recharge it offers
// the prayer book choice. N210 (owner 2026-10-22): no spellbook swap here - in a house that is the Altar of the Occult's job.
on_obj_option(obj = PlayerHouse.ALTAR, option = "pray") {
    player.queue {
        player.animate(Anims.ALTAR_PRAY)
        player.filterableMessage("You recharge your Prayer points.")
        player.playSound(Sfx.PRAYER_RECHARGE)
        Prayers.rechargePrayerPoints(player)
        when (options("Use Normal Prayers.", "Use Ancient Curses.", "Use Ruinous Powers.", "Keep my prayer book.")) {
            1 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.NORMAL)
            // Owner 2026-09-26: no paid curse unlock - The Temple at Senntisten is the only route.
            2 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.ANCIENT)
            // N463 (owner 2026-10-31): the third book, unlocked by Prayer level alone.
            3 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.RUINOUS)
        }
    }
}

// Portal chamber: marble teleport portals, destinations as the matching standard teleport spells (TeleportSpell).
mapOf(
    PlayerHouse.VARROCK_PORTAL to TeleportSpell.VARROCK,
    PlayerHouse.FALADOR_PORTAL to TeleportSpell.FALADOR,
    PlayerHouse.CAMELOT_PORTAL to TeleportSpell.CAMELOT,
).forEach { (portal, spell) ->
    on_obj_option(obj = portal, option = "enter") {
        // POH-PORTAAL-DIRECT (owner 28-11 14:5x 'Zoals OSRS: meteen weg', replaces his 2026-09-19 choice menu): Enter takes the
        // player straight to the portal's city; every other teleport stays on the Portal Nexus (PohTeleportUi.openNexus).
        // SPELER-20261220-7 (OSRS Wiki 'Varrock Portal': "can be toggled to teleport to the Grand Exchange instead" once the medium
        // Varrock Diary is done; the Toggle option sets the default for the portal AND the Varrock Teleport): same choice as the spell.
        val area = if (spell == TeleportSpell.VARROCK && gg.rsmod.plugins.content.diaries.DiaryItems.varrockToGe(player)) PohPortals.GE_AREA else spell.endArea
        player.canTeleport(TeleportType.MODERN) { player.moveTo(gg.rsmod.game.model.collision.Landing.pick(player.world.collision, area)) }
    }
}

// SPELER-20261220-7: the Varrock Portal's "Toggle" (op 2, added by VarrockPortalToggleTool), OSRS: Varrock Square <-> Grand Exchange.
on_obj_option(obj = PlayerHouse.VARROCK_PORTAL, option = 2) {
    PohPortals.toggleVarrock(player)
}

// Combat dummy and demon butler: appear once the owner is inside (see PlayerHouse.DUMMY_SPAWN_TIMER).
on_timer(PlayerHouse.DUMMY_SPAWN_TIMER) {
    PlayerHouse.spawnDummy(player)
    PohServant.spawn(player)
    PohMenagerie.refreshPets(player)
    PohDummies.refresh(player)
    PohDungeon.refresh(player)
    PohCapeHanger.refresh(player)
}

/*
 * POH-UITLOG-BUITEN (owner 28-11 14:5x, as OSRS/DMM; replaces the 2026-10-10 'log back in inside your house'): logging out in a
 * house puts the player OUTSIDE, at the portal of their own house location - the instance's exit tile (locationOf(player).exit,
 * set in PlayerHouse.build), where the allocator moves them on logout. The house is released on logout (DEALLOCATE_ON_LOGOUT).
 * A butler errand still under way is settled first (un-noted planks to the bank).
 */
on_logout {
    PohServant.settleAway(player)
}

on_login {
    // HERC-BUTLER-PERSONEEL: who works for this player (an account from before the Servants' Guild keeps its demon butler).
    PohServant.migrate(player)
    // CON99-BUTLER-VERLIES: a butler errand the server shutdown cut off (saved without the logout hooks) is settled once.
    PohServant.settleSaved(player)
    player.setVarbit(PlayerHouse.BUILD_MODE_VARBIT, if (PlayerHouse.isBuildMode(player)) 1 else 0)
    // A spot saved by the old 'log back in inside your house' route is dropped: the player stays at the house portal.
    player.attr.remove(PlayerHouse.LOGOUT_OFFSET_ATTR)
}

on_timer(PohServant.TRIP_TIMER) {
    PohServant.returnFromTrip(player)
}

// Mounted amulet of glory: the four glory destinations (amulet_of_glory.plugin.kts), never runs out of charges.
private val GLORY_DESTINATIONS =
    listOf(
        Tile(3087, 3496, 0), // Edgeville
        Tile(2917, 3175, 0), // Karamja
        Tile(3104, 3249, 0), // Draynor Village
        Tile(3293, 3162, 0), // Al Kharid
    )

on_obj_option(obj = PlayerHouse.GLORY, option = "rub") {
    player.queue {
        val choice = options("Edgeville.", "Karamja.", "Draynor Village.", "Al Kharid.", "Nowhere.")
        val destination = GLORY_DESTINATIONS.getOrNull(choice - 1) ?: return@queue
        player.canTeleport(TeleportType.JEWELRY) {
            // Teleport sound: TeleportType.JEWELRY in the shared teleport.
            player.teleport(destination, TeleportType.JEWELRY)
        }
    }
}

// Combat dummy: never dies.
on_timer(PlayerHouse.DUMMY_HEAL_TIMER) {
    npc.setCurrentLifepoints(npc.getMaximumLifepoints())
    npc.timers[PlayerHouse.DUMMY_HEAL_TIMER] = PlayerHouse.DUMMY_HEAL_TICKS
}
