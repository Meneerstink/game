package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.entity.zoneTile

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.removeOption
import gg.rsmod.plugins.api.ext.sendOption
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves

/**
 * Deadman HUD - server side of the owner's reference screenshots ("deadmanmode vervijning",
 * 2026-09-17: the HUD "needs to be exactly visually the same"):
 *
 * <pre>
 *        [skull-and-crossbones] [!]        (Guarded: the crossed-out skull instead)
 *              Deadman                     ("Guarded" / "Level: N" in the Wilderness)
 *               91-110                     (the combat bracket, everywhere - DeadmanBrackets)
 *           [own skull] 5:00               (only while PK-skulled; refreshes every 30 s)
 * </pre>
 *
 * Two strings carry the whole HUD: the zone text `"<state>|<lo>-<hi>[|M]"` and the timer text (skull, grace, emblem, grave).
 * Until 2026-10-03 they were the texts of interface 381 mounted in the shared PvP-overlay slot, which every activity overlay
 * took over (E9/E16). Now they travel on the RSPS side channel ([ClientHud] `dmmz|` / `dmmt|`) and the client
 * (`DeadmanSkullHud.drawOverlay`) draws them after the whole interface tree on the full canvas, identical in fixed,
 * resizable and fullscreen mode, over every modal, the bank, the GE and the world map. Interface 381 is never mounted.

 * Every number here comes from the same shared predicates the gameplay uses: the zone from
 * [GuardedZones] (also the PvP gate, the guards and the danger signs), the bracket from
 * [AreaState.bracketOf] (also the attack gate), the timer from [PvpSkull.isSkulled] (also the guards,
 * the logout/teleport gate and the risk skull). The HUD can therefore never disagree with the rules.
 *
 * The client "Attack" player option follows the same state: available in every death zone,
 * removed inside a guarded city.
 */
object DeadmanHud {
    const val INTERFACE_ID = 381
    const val ZONE_PARENT = 0
    const val ZONE_SKULL_GRAPHIC = 1
    const val ZONE_TEXT = 2
    const val SKULL_PARENT = 3
    const val SKULL_TEXT = 5

    const val TEXT_GUARDED = "Guarded"

    /** Owner screenshot: a dangerous (non-Wilderness) zone is labelled "Deadman". */
    const val TEXT_DANGEROUS = "Deadman"

    /** Separator between the zone label and the combat bracket in component 381:2. */
    const val FIELD_SEPARATOR = '|'

    /** Owner 2026-09-17: shown once on every guarded -> dangerous transition. */
    const val DANGER_WARNING = "Warning: You are entering a dangerous zone."

    /** Owner spec: the HUD skull timer refreshes every half a minute. */
    const val SKULL_HUD_STEP_SECONDS = 30

    private val LAST_ZONE_TEXT_ATTR = AttributeKey<String>()

    /** The next update re-sends the zone and its "Attack" option (a Practice PvP match began or ended). */
    fun forgetZone(player: Player) {
        player.attr.remove(LAST_ZONE_TEXT_ATTR)
    }
    private val LAST_SKULL_TEXT_ATTR = AttributeKey<String>()
    private val LAST_STATE_ATTR = AttributeKey<State>()

    enum class State {
        WILDERNESS,
        GUARDED,
        DANGEROUS,
    }

    fun stateOf(player: Player): State =
        when {
            !AreaState.isDangerous(player.zoneTile()) -> State.GUARDED
            // JAD-DMM-HUD (owner 1-1: "hij liet dangerous zien terwijl t daar safe is"): alone in the Fight Caves, a death there costs nothing.
            FightCaves.inCave(player) -> State.GUARDED
            player.zoneTile().getWildernessLevel() > 0 -> State.WILDERNESS
            else -> State.DANGEROUS
        }

    fun zoneLabel(player: Player): String =
        when (stateOf(player)) {
            State.WILDERNESS -> "Level: ${player.zoneTile().getWildernessLevel()}"
            State.GUARDED -> TEXT_GUARDED
            State.DANGEROUS -> TEXT_DANGEROUS
        }

    /** "71-90": the Armageddon combat bracket this player fights in (DMM-ARMAGEDDON D8), the same everywhere. */
    fun bracketText(combatLevel: Int): String {
        val bracket = AreaState.bracketOf(combatLevel)
        return "${bracket.first}-${bracket.last}"
    }

    /** Third 381:2 field while the player stands in a multicombat area (client draws the crossed swords under the bracket). */
    const val MULTI_FLAG = "M"

    /** The same in a singles-plus area (OSRS sprite 442:1). */
    const val SINGLES_PLUS_FLAG = "P"

    /** SPELER-20261227-20: the field for the combat icon of [tile]; a single-way tile has none and the client draws its single icon. */
    fun combatFlag(
        multi: Boolean,
        singlesPlus: Boolean,
    ): String = if (multi) "$FIELD_SEPARATOR$MULTI_FLAG" else if (singlesPlus) "$FIELD_SEPARATOR$SINGLES_PLUS_FLAG" else ""

    /** The full component-381:2 payload: label, separator, bracket and [combatFlag]. */
    fun zoneText(player: Player): String {
        // DMM-HUD-OSRS (owner 04-12, his OSRS photo 'Schermafbeelding 2026-12-04 163402', video B0aty 1cCnKkMGLPc): while a new player's
        // protection runs, outside a guarded area the box reads [skull] / orange "Protection" / white "56min" (client DeadmanSkullHud).
        // DMM-HUD-OSRS/02 (05-12, same video 3:20 + 8:00-9:40): inside a guarded area OSRS keeps "Protection" + minutes, under the
        // crossed-out skull - not "Guarded" + bracket. Third field [GUARDED_FLAG] tells the client to draw that icon.
        val protection = protectionText(player)
        val tile = player.zoneTile()
        val multi = tile.isMulti(player.world)
        val singlesPlus = !multi && gg.rsmod.plugins.content.combat.SinglesPlus.contains(tile)
        if (protection != null) return protectionZoneText(protection, guarded = stateOf(player) == State.GUARDED, multi, singlesPlus)
        return zoneText(zoneLabel(player), hudCombatLevel(player), multi, singlesPlus)
    }

    /** OSRS HUD label of a player under beginner protection (in a guarded area too, then with [GUARDED_FLAG]). */
    const val TEXT_PROTECTION = "Protection"

    /** Third 381:2 field of a protected player standing in a guarded area: the client draws the crossed-out skull. */
    const val GUARDED_FLAG = "G"

    /** "Protection|56min", plus "|G" in a guarded area (crossed-out skull). */
    fun protectionZoneText(
        minutes: String,
        guarded: Boolean,
        multi: Boolean = false,
        singlesPlus: Boolean = false,
    ): String = TEXT_PROTECTION + FIELD_SEPARATOR + minutes + (if (guarded) "$FIELD_SEPARATOR$GUARDED_FLAG" else "") + combatFlag(multi, singlesPlus)

    /** The beginner protection left as OSRS writes it under "Protection": whole minutes rounded up ("56min"), or null without it. */
    fun protectionText(player: Player): String? {
        if (!BeginnerProtection.isProtected(player) || KillGrace.isProtected(player)) return null
        val cycles = player.timers[gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER]
        val minutes = Math.ceil(cycles * 0.6 / 60.0).toInt().coerceAtLeast(1)
        return "${minutes}min"
    }

    /** DMM-ARMAGEDDON D8: a bracket never goes down, so the box shows the highest bracket reached (lowest level of it at least). */
    fun hudCombatLevel(player: Player): Int =
        player.photoCombatLevel ?: maxOf(player.combatLevel, DeadmanBrackets.of(player).levels.first)

    fun zoneText(
        label: String,
        combatLevel: Int,
        multi: Boolean,
        singlesPlus: Boolean = false,
    ): String = label + FIELD_SEPARATOR + bracketText(combatLevel) + combatFlag(multi, singlesPlus)

    /** Remaining skull time as shown on the HUD, or null when not PK-skulled. */
    fun skullText(player: Player): String? {
        // Audit D-10: a key-only skull (no timer) has no time to show.
        if (!PvpSkull.hasSkullTimer(player)) return null
        val cyclesLeft = if (player.timers.exists(SKULL_ICON_DURATION_TIMER)) player.timers[SKULL_ICON_DURATION_TIMER] else 0
        return formatHalfMinutes(cyclesLeft)
    }

    /**
     * Owner 2026-09-18 (#16 "1-minute kill grace works but shows no timer"): the post-kill protection time left, m:ss
     * rounded up to the second, or null without a grace. Sent as a second field of 381:5 so the skull row is unchanged.
     */
    fun graceText(player: Player): String? {
        val cyclesLeft =
            when {
                KillGrace.isProtected(player) -> KillGrace.cyclesLeft(player)
                // N171 + DMM-HUD-OSRS (owner 04-12): the beginner protection is no longer a "Protected m:ss" row - OSRS shows it as
                // the zone box itself, "Protection" / "56min" ([zoneText], [protectionText]); in a guarded area the box stays "Guarded".
                else -> return null
            }
        val secondsLeft = Math.ceil(cyclesLeft * 0.6).toInt().coerceAtLeast(0)
        return "%d:%02d".format(secondsLeft / 60, secondsLeft % 60)
    }

    /**
     * The gravestone timer (OSRS gravestone_hud_write: minutes:seconds of the ticks left), or null without a gravestone.
     * OSRS shows it next to the Deadman state icon ("Poll 84: Batch II", 30 April 2025).
     */
    fun graveText(player: Player): String? {
        if (!gg.rsmod.plugins.content.mechanics.death.Gravestone.exists(player)) return null
        val seconds = maxOf(1, gg.rsmod.plugins.content.mechanics.death.Gravestone.ticksLeft(player) * 30 / 50)
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    /**
     * The 381:5 payload: skull time (or empty), then "|grace" while the kill grace runs, then - only while a Deadman
     * emblem is carried (owner 2026-09-25) - "|tier:points:nextPoints" as a third field, e.g. "5:00||3:200:360", and -
     * only while a gravestone stands (2026-09-26) - "|m:ss" as a fourth field, e.g. "||0:0:0|14:59" (the client draws no
     * emblem row for tier 0).
     */
    fun timerText(player: Player): String? {
        val skull = skullText(player)
        val grace = graceText(player)
        val emblem = gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.hudField(player)
        val grave = graveText(player)
        if (skull == null && grace == null && emblem.isEmpty() && grave == null) return null
        if (grave != null) {
            return (skull ?: "") + FIELD_SEPARATOR + (grace ?: "") + FIELD_SEPARATOR + emblem.ifEmpty { "0:0:0" } + FIELD_SEPARATOR + grave
        }
        if (emblem.isNotEmpty()) return (skull ?: "") + FIELD_SEPARATOR + (grace ?: "") + FIELD_SEPARATOR + emblem
        return (skull ?: "") + if (grace != null) "$FIELD_SEPARATOR$grace" else ""
    }

    /** m:ss rounded UP to the next 30-second step (5:00, 4:30, 4:00, ... 0:30). */
    fun formatHalfMinutes(cyclesLeft: Int): String {
        val secondsLeft = Math.ceil(cyclesLeft * 0.6).toInt().coerceAtLeast(0)
        val stepped = ((secondsLeft + SKULL_HUD_STEP_SECONDS - 1) / SKULL_HUD_STEP_SECONDS) * SKULL_HUD_STEP_SECONDS
        return "%d:%02d".format(stepped / 60, stepped % 60)
    }

    /** Every this many ticks both strings are sent again even without a change, so a lost packet or a client reset heals itself. */
    const val RESEND_TICKS = 5

    private val HUD_ACTIVE_ATTR = AttributeKey<Boolean>()
    private val LAST_SENT_CYCLE_ATTR = AttributeKey<Int>()

    /** Forces the next [refresh] to re-send everything (login, window-mode change) and starts the HUD for this session. */
    fun reset(player: Player) {
        player.attr.remove(LAST_ZONE_TEXT_ATTR)
        player.attr.remove(LAST_SKULL_TEXT_ATTR)
        player.attr.remove(LAST_SENT_CYCLE_ATTR)
        player.attr[HUD_ACTIVE_ATTR] = true
    }

    /**
     * Called at the end of every cycle from [gg.rsmod.game.model.hud.ClientHud.tick] (Player.postCycle, inside its own try/catch -
     * it cannot be removed the way the old self-re-arming timer was, research 2026-10-03 R2).
     *
     * E16 / E9 (owner 2026-10-03: "DE DMM HUD MOET ALTIJD IN BEELD ZIJN ... MAG NOOOIT VERDWIJNEN"): the HUD is no tenant of the
     * shared PvP-overlay slot (548:19 / 746:10) any more. Barrows, God Wars, Fight Caves, Clan Wars FFA, the Duel Arena and Pest
     * Control mount their own overlay there and the old code yielded to them, so the HUD was gone for the whole stay
     * (research-2026-10-03-dmm-hud.md R1). The state goes out on the RSPS side channel ([ClientHud]: `dmmz|<zoneText>`,
     * `dmmt|<timerText>`) on every change and every [RESEND_TICKS] ticks; the client (DeadmanSkullHud.drawOverlay) draws it after
     * the whole interface tree, so no interface, overlay, top level or modal can hide it.
     */
    fun refresh(player: Player) {
        if (player.attr[HUD_ACTIVE_ATTR] != true) return
        gg.rsmod.plugins.content.items.osrs.BlightedSacks.syncClient(player)
        val state = stateOf(player)
        val zone = zoneText(player)
        val skull = timerText(player) ?: ""

        val previousState = player.attr[LAST_STATE_ATTR]
        if (previousState != state) {
            player.attr[LAST_STATE_ATTR] = state
            if (previousState == State.GUARDED) {
                // Owner 2026-09-23: the warning must stand out in the chatbox - red.
                player.message("<col=ff0000>$DANGER_WARNING</col>")
            }
        }

        val now = player.world.currentCycle
        val periodic = now - (player.attr[LAST_SENT_CYCLE_ATTR] ?: Int.MIN_VALUE / 2) >= RESEND_TICKS
        val zoneChanged = player.attr[LAST_ZONE_TEXT_ATTR] != zone
        val skullChanged = player.attr[LAST_SKULL_TEXT_ATTR] != skull
        if (zoneChanged) {
            // N559 D11 (07-12, bot run): a Practice PvP match starts in a safe zone; removing "Attack" there left the matched
            // players unable to fight. In a match the option stays; forgetZone makes the next update restore the zone's option.
            if (state == State.GUARDED && !gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.inMatch(player)) {
                player.removeOption(2)
            } else {
                player.sendOption("Attack", 2)
            }
        }
        if (!zoneChanged && !skullChanged && !periodic) return
        if (zoneChanged || skullChanged) {
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "deadman hud: sent ${player.username} zone=$zone timer=$skull (change)" }
        }
        player.attr[LAST_ZONE_TEXT_ATTR] = zone
        player.attr[LAST_SKULL_TEXT_ATTR] = skull
        player.attr[LAST_SENT_CYCLE_ATTR] = now
        ClientHud.send(player, "dmmz|$zone")
        ClientHud.send(player, "dmmt|$skull")
    }
}
