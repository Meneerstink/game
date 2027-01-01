package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.FIRST_LOGIN_STAGE
import gg.rsmod.game.model.attr.FIRST_LOGIN_WELCOME
import gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.skills.summoning.PetAccess
import gg.rsmod.plugins.content.skills.summoning.PetTiers
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.UniquePet

/**
 * INTRO-NIEUW/07-08 (owner 06-12 04:0x: 'nieuwe spelers moeten in een soort van death room spawnen ze loggen in spreken ze met
 * death delegate npc die legt ze onze server regels kort uit en teleporteert ze naast nigel'). OSRS Wiki "Death's Delegate"
 * (3 November 2026, Hardcore Worlds): a mini-sized reaper who sends new players to Death; his OSRS lines (owner's paste,
 * register/bijlagen/INTRO-NIEUW-deaths-delegate-osrs-dialoog.txt) open with "Greetings, mortal." and recruit for Death's challenge.
 * Ours: a brand-new character is created in Death's Office (the death room, [START_TILE]) next to the Delegate, who speaks by himself,
 * tells the server rules and teleports the player next to Nigel ([NewPlayerConfig.firstLoginTile]). Existing players never see him
 * unless they walk into the office. The rule text is keuze agent, eigenaar nakijken.
 */
object DeathsDelegate {
    /** gg.rsmod.game.tools.importer.DeathsDelegateNpcTool.NPC_ID: Death's model at 80/128 of his size. */
    const val NPC = 15380

    /** Where a brand-new character is created: the office's own arrival tile in front of the portal. */
    val START_TILE: Tile = DeathsOfficeArea.ARRIVAL

    /**
     * DELEGATE-FACE-AFSTAND-1812 (owner 18-12 'nieuwe player facen death delegate niet ook staan ze ver van hem weg'): right next
     * to the arrival tile (was 2 east, an empty tile between them). 3172,6110 is free in map square 12639 (maplocs: only the
     * floor decorations at local 36,28/36,33 and the walls at 36,27/36,34 in that column; terrain_flags 'ok').
     */
    val NPC_TILE = Tile(DeathsOfficeArea.ARRIVAL.x + 1, DeathsOfficeArea.ARRIVAL.z, 0)
    val NPC_FACING = Direction.SOUTH

    /** Set at the first login, cleared when the Delegate (or the portal) has sent the player on: a relog in between starts him again. */
    val PENDING = AttributeKey<Boolean>(persistenceKey = "deaths_delegate_pending")

    fun pending(player: Player): Boolean =
        player.attr[PENDING] == true &&
            (player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME || player.attr[NEW_ACCOUNT_ATTR] == true)

    /**
     * DELEGATE-TEKST-1812 (owner 19-12: tekstvoorstel B): the OSRS Deadman tutorial order (deadman_tutorial.if3: danger almost
     * everywhere, guarded areas are safe, the skull wait on logout/teleport, then Nigel) in plain speech, no sigils or rule list
     * in minute one. The opening lines are in [talk]; these are his explanations after "Deadman lands? ...", one chatbox each.
     */
    const val INTRO = "I am Death's Delegate. My master sent me to welcome you to the Deadman lands."
    const val PLAYER_REPLY = "Deadman lands? That doesn't sound very welcoming."

    val RULES =
        listOf(
            "It isn't. Out there, almost anyone can attack you. Only the guarded towns and banks are safe: nobody can hurt you there.",
            "If you die, you drop whatever you're carrying. Your bank stays yours, so keep your best things there.",
            "And if you have a skull over your head, teleporting or logging out takes six seconds. Don't wait until the last moment.",
        )

    /** PETS-TIERS-3012 (owner 2026-12-30): a new player takes one of three ([PetTiers.STARTERS]); a pet that is closed is not offered. */
    const val STARTER_PET = "One more thing: these three are always under my feet, and I want one of them gone. Which one are you taking?"
    const val CHOOSE_STARTER = "Choose your battle pet"

    /** What the player reads to choose by, and what the Delegate says about the one he takes. */
    val STARTERS: Map<UniquePet, Pair<String, String>> =
        mapOf(
            UniquePet.SCRAP to ("Scrap, a bulldog that bites" to "Scrap. He has eaten my scythe twice. Don't let him near yours."),
            UniquePet.KNOCKOUT_BOB to ("Knockout Bob, a clown that boxes" to "Knockout Bob. Stand in front of him, never behind him. You'll find out why."),
            UniquePet.LIL_CHICKEN to ("Lil' Chicken, a bird that casts spells" to "Lil' Chicken. He thinks he's an evil god. Just nod."),
        )

    /** The pets [player] may choose from; none when he has one already (a relog in the middle of the welcome). */
    fun startersFor(player: Player): List<UniquePet> {
        val open = PetTiers.STARTERS.filter { it.variant != null && PetAccess.of(it).mayBringOut(player) }
        return if (open.any { Pets.owns(player, it.variant!!.pet) }) emptyList() else open
    }

    /** [pet], once. */
    fun giveStarterPet(
        player: Player,
        pet: UniquePet,
    ): Boolean {
        if (pet !in startersFor(player)) return false
        val variant = pet.variant ?: return false
        Pets.award(player, variant.pet, variant.item, purchased = true)
        return true
    }

    /** The welcome holds him, so he can't walk away from the choice; should the window close without one, it comes back. */
    private suspend fun chooseStarterPet(task: QueueTask) = with(task) {
        val pets = startersFor(player)
        if (pets.isEmpty()) return@with
        chatNpc(STARTER_PET, npc = NPC)
        var pick = 0
        while (pick !in 1..pets.size) {
            if (terminated || !player.isOnline) return@with
            pick = options(*pets.map { STARTERS.getValue(it).first }.toTypedArray(), title = CHOOSE_STARTER)
            if (pick !in 1..pets.size) wait(1)
        }
        val pet = pets[pick - 1]
        chatNpc(STARTERS.getValue(pet).second, npc = NPC)
        giveStarterPet(player, pet)
    }

    const val FAREWELL = "Now off you go. Nigel is waiting in Lumbridge, and he'll tell you the rest. Death will be seeing you."

    /**
     * DELEGATE-WEGKLIKKEN-1812 (owner 18-12 'je kan nu nog wegklikken van death delegate dat mag niet'): the welcome holds the
     * player - no walking, objects, npcs or Esc (ClickMapHandler/OpLoc/OpNpc/KeyTyped refuse under a lock), the dialogue's own
     * click-to-continue still works (ResumePauseButtonHandler has no lock gate), logging out still works (a relog starts him
     * again, deaths_delegate.plugin.kts). The lock belongs to this queue task and ends with it (QueueTaskSet.onLockChanged).
     */
    val WELCOME_LOCK = LockState.FULL_WITH_LOGOUT

    /** High and from the south (pitch 128 flat to 383 steep, yaw 2048 to the circle). */
    const val CAMERA_PITCH = 345
    const val CAMERA_YAW = 0

    /** The Delegate standing in the office (one shared npc; he turns to whoever he is welcoming). */
    fun npcIn(player: Player): Npc? =
        player.world.npcs.firstOrNull { it.id == NPC && DeathsOfficeArea.inOffice(it.tile) && it.tile.height == player.tile.height }

    /**
     * DELEGATE-FACE-AFSTAND-1812: a new player who is not next to him (moved since his creation) is put back on the arrival tile,
     * and turns to him for the whole welcome. SPELER-20261227-6 (owner: 'kijkt je aan, als je in gesprek gaat kijkt die weg'): the
     * Delegate himself never turns ([NPC_FACING], a static npc). Death's seated model is built a quarter turn off
     * (DeathsOfficeArea.DEATH_FACING), so at rest he looks west at the arrival tile and "turning to the player" made him look away.
     */
    fun facePlayerToHim(player: Player): Npc? {
        val npc = npcIn(player) ?: return null
        if (DeathsOfficeArea.inOffice(player.tile) && player.tile.getDistance(npc.tile) > 1) {
            player.moveTo(START_TILE)
        }
        player.facePawn(npc)
        return npc
    }

    suspend fun talk(task: QueueTask) = with(task) {
        if (!pending(player)) {
            chatNpc("Greetings, mortal.", npc = NPC)
            return@with
        }
        if (player.attr[CharacterCreatorRules.CREATOR_PENDING] == true) return@with
        player.lock = WELCOME_LOCK
        facePlayerToHim(player)
        // A new client starts with the camera down at the floor: the office wall hid the player and the Delegate for the whole talk.
        player.forceCameraAngle(CAMERA_PITCH, CAMERA_YAW)
        chatNpc("Greetings, mortal.", npc = NPC)
        chatPlayer("Who are you? And where am I?")
        chatNpc(INTRO, npc = NPC)
        chatPlayer(PLAYER_REPLY)
        RULES.forEach { chatNpc(it, npc = NPC) }
        chooseStarterPet(this)
        chatNpc(FAREWELL, npc = NPC)
        player.resetFacePawn()
        teleportOn(this)
        wait(3)
        // SPELER-20261227-7 (owner: 'een nieuwe player mag de nigel tutorial niet wegklikken'): the welcome lock holds until Nigel is done
        // as well. It ends after the landing animation: an unlock resets a looping animation (Pawn.lock setter).
        gg.rsmod.plugins.content.mechanics.deadman.NigelDialogue.greetNewPlayer(this)
        player.lock = LockState.NONE
        // DMM-STARTPLEK-KEUZE: then, as OSRS Deadman: Annihilation after the tutorial, the start-location menu.
        if (!pending(player)) DmmStartLocation.open(player)
    }

    /** What the player sees when he is sent on: the standard spellbook teleport (TeleportType.MODERN, the 'teleport icon'). */
    val TELEPORT = TeleportType.MODERN

    /**
     * DELEGATE-TELEPORT-ICOON-1812 (owner 18-12 'death delegate teleport je na nigel maar er is geen teleport icoon'): the same
     * start animation, graphic and sound as Pawn.teleport with [TELEPORT], then [sendOn], then the landing animation/graphic.
     * Inline instead of Pawn.teleport: that one queues its own STRONG task, which would end this welcome task before Nigel.
     */
    suspend fun teleportOn(task: QueueTask) = with(task) {
        player.stopMovement()
        TELEPORT.startSound?.let { player.playSound(it) }
        player.animate(TELEPORT.animation)
        TELEPORT.graphic?.let { player.graphic(it) }
        wait(TELEPORT.teleportDelay)
        sendOn(player)
        TELEPORT.landSound?.let { player.playSound(it) }
        TELEPORT.endAnimation?.let { player.animate(it) }
        TELEPORT.endGraphic?.let { player.graphic(it) }
    }

    /** The end of the welcome: next to Nigel in the Lumbridge graveyard; the welcome is done for good. */
    fun sendOn(player: Player) {
        val completingRegistration = player.attr[FIRST_LOGIN_STAGE] == FIRST_LOGIN_WELCOME
        if (completingRegistration && player.attr[CharacterCreatorRules.CREATOR_PENDING] == true) return
        val destination = NewPlayerConfig.current.firstLoginTile
        player.moveTo(destination)
        if (player.tile != destination) return
        player.attr[PENDING] = false
        if (completingRegistration) {
            player.attr.remove(FIRST_LOGIN_STAGE)
            player.persistNow()
        }
    }
}
