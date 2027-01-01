package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.content.combat.CombatXpRates
import gg.rsmod.plugins.api.ext.isProtectedFromSummoning
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.PawnHit
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.canEngageCombat
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.plugins.content.combat.isAttackedByOtherThan
import gg.rsmod.plugins.content.combat.isAttackDelayReady
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.combat.moveToAttackRange
import gg.rsmod.plugins.content.combat.postAttackLogic
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy

/** Native combat-engine integration for player-owned Summoning familiars. */
object FamiliarCombat {
    /** Transient per-familiar state; a queued move belongs to the live familiar, not the player. */
    private val NEXT_ATTACK_SPECIAL_ATTR = AttributeKey<SummoningScrollData>()

    /** Steel Titan combat set from `RSPS_SUMMONING_SOUNDS_2009_2012_MASTER_QC3`. */
    internal const val STEEL_TITAN_ATTACK_SOUND = 4720
    internal const val STEEL_TITAN_RANGED_SOUND = 4616
    internal const val STEEL_TITAN_RANGED_IMPACT_SOUND = 4670

    /**
     * Dedicated familiar normal-combat cues from QC3. The optional ranged and impact cues are
     * emitted only on the corresponding combat event. General entity sounds and revision-530
     * base-creature candidates are deliberately absent: neither proves a familiar binding.
     * Steel Titan remains on its existing explicit route below because that route was already
     * completed and its revision-667 attack sequence is silent.
     */
    internal data class NormalAttackSounds(
        val attack: Int,
        val ranged: Int? = null,
        val impact: Int? = null,
    )

    /** Whether [pouch]'s familiar sends its own attack cue from here (so the shared npc table must not add a second one). */
    fun sendsOwnAttackSound(pouch: SummoningPouchData): Boolean = pouch == SummoningPouchData.STEEL_TITAN || pouch in NORMAL_ATTACK_SOUNDS

    internal val NORMAL_ATTACK_SOUNDS: Map<SummoningPouchData, NormalAttackSounds> = mapOf(
        SummoningPouchData.THORNY_SNAIL to NormalAttackSounds(4320),
        SummoningPouchData.SPIRIT_MOSQUITO to NormalAttackSounds(4610),
        SummoningPouchData.DESERT_WYRM to NormalAttackSounds(4309),
        SummoningPouchData.SPIRIT_SCORPION to NormalAttackSounds(4280),
        SummoningPouchData.SPIRIT_TZ_KIH to NormalAttackSounds(4627, ranged = 4630),
        // lore_giant_rat (667 synth 4266 = OSRS 4588 byte for byte); its hit 4188 and death 4230 are the same creature's.
        SummoningPouchData.ALBINO_RAT to NormalAttackSounds(4266),
        SummoningPouchData.COMPOST_MOUND to NormalAttackSounds(4233),
        SummoningPouchData.GIANT_CHINCHOMPA to NormalAttackSounds(4675),
        SummoningPouchData.HONEY_BADGER to NormalAttackSounds(4160),
        SummoningPouchData.VOID_RAVAGER to NormalAttackSounds(4711),
        SummoningPouchData.VOID_SHIFTER to NormalAttackSounds(4689),
        SummoningPouchData.VOID_SPINNER to NormalAttackSounds(4691),
        SummoningPouchData.VOID_TORCHER to NormalAttackSounds(4599),
        SummoningPouchData.BRONZE_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.IRON_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.STEEL_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.MITHRIL_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.ADAMANT_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.RUNE_MINOTAUR to NormalAttackSounds(4334),
        SummoningPouchData.PYRELORD to NormalAttackSounds(4708),
        SummoningPouchData.SPIRIT_JELLY to NormalAttackSounds(4182),
        SummoningPouchData.SPIRIT_GRAAHK to NormalAttackSounds(4605),
        SummoningPouchData.SPIRIT_KYATT to NormalAttackSounds(4650),
        SummoningPouchData.SPIRIT_LARUPIA to NormalAttackSounds(4631),
        SummoningPouchData.KARAMTHULHU_OVERLORD to NormalAttackSounds(4179),
        SummoningPouchData.SMOKE_DEVIL to NormalAttackSounds(4330),
        SummoningPouchData.ABYSSAL_LURKER to NormalAttackSounds(4215),
        SummoningPouchData.SPIRIT_COBRA to NormalAttackSounds(4325),
        SummoningPouchData.STRANGER_PLANT to NormalAttackSounds(4218),
        SummoningPouchData.BARKER_TOAD to NormalAttackSounds(4301),
        SummoningPouchData.WAR_TORTOISE to NormalAttackSounds(4296),
        SummoningPouchData.BUNYIP to NormalAttackSounds(4139),
        SummoningPouchData.EVIL_TURNIP to NormalAttackSounds(4331),
        SummoningPouchData.ARCTIC_BEAR to NormalAttackSounds(4224),
        SummoningPouchData.OBSIDIAN_GOLEM to NormalAttackSounds(4718),
        SummoningPouchData.GRANITE_LOBSTER to NormalAttackSounds(4235),
        SummoningPouchData.FORGE_REGENT to NormalAttackSounds(4643),
        SummoningPouchData.TALON_BEAST to NormalAttackSounds(4681),
        SummoningPouchData.GIANT_ENT to NormalAttackSounds(4282),
        SummoningPouchData.FIRE_TITAN to NormalAttackSounds(4614),
        SummoningPouchData.ICE_TITAN to NormalAttackSounds(4695),
        SummoningPouchData.MOSS_TITAN to NormalAttackSounds(4662),
        SummoningPouchData.HYDRA to NormalAttackSounds(4251, ranged = 4185),
        SummoningPouchData.SPIRIT_DAGANNOTH to NormalAttackSounds(4299),
        SummoningPouchData.LAVA_TITAN to NormalAttackSounds(4654),
        SummoningPouchData.SWAMP_TITAN to NormalAttackSounds(4624),
        // Official names (RuneLite SoundEffectID, byte-equal synths): 4196 lore_unicorn_attack, 4135 lore_unicorn_hit; 2009scape swaps them.
        SummoningPouchData.UNICORN_STALLION to NormalAttackSounds(4196),
        SummoningPouchData.GEYSER_TITAN to NormalAttackSounds(4602, ranged = 4713, impact = 4698),
        SummoningPouchData.ABYSSAL_TITAN to NormalAttackSounds(4644),
        SummoningPouchData.IRON_TITAN to NormalAttackSounds(4633),
        SummoningPouchData.PACK_YAK to NormalAttackSounds(4200),
    )

    internal fun hasQueuedNextAttack(familiar: Npc): Boolean =
        familiar.attr[NEXT_ATTACK_SPECIAL_ATTR] != null

    internal fun queueNextAttack(familiar: Npc, scroll: SummoningScrollData): Boolean {
        if (hasQueuedNextAttack(familiar)) return false
        familiar.attr[NEXT_ATTACK_SPECIAL_ATTR] = scroll
        return true
    }

    private fun takeQueuedNextAttack(familiar: Npc): SummoningScrollData? {
        val queued = familiar.attr[NEXT_ATTACK_SPECIAL_ATTR]
        familiar.attr.remove(NEXT_ATTACK_SPECIAL_ATTR)
        return queued
    }

    /**
     * RCV-010 A1: every familiar damage figure in this package (the [SummoningCombatDefinitions] ledger's
     * max hits and every special-move max hit) is written on Void's life-point unit, real HP x10
     * (Vampyre bat 30 = 3). Hitpoints, hitsplats and [dealHit] are 1:1 real HP, so the
     * figures are converted here, once, the same way `NpcAttacks` converts its x10 sections (max / 10.0).
     */
    const val LEDGER_UNITS_PER_HITPOINT = 10.0

    fun ledgerToHitpoints(ledgerMaxHit: Double): Double = ledgerMaxHit / LEDGER_UNITS_PER_HITPOINT

    /**
     * The single familiar damage boundary: takes a ledger (x10) max hit and deals 1:1 damage. [minHitpoints] (already real hitpoints) is
     * only raised by a fighter that rolled its own damage first ([BarrowsPets]).
     */
    fun dealLedgerHit(
        familiar: Npc,
        target: Pawn,
        ledgerMaxHit: Double,
        landHit: Boolean,
        delay: Int,
        hitType: HitType,
        minHitpoints: Double = 0.1,
        onHit: (PawnHit) -> Unit = {},
    ): PawnHit {
        val maxHit = ledgerToHitpoints(ledgerMaxHit)
        // dealHit rolls in [0.1, maxHit); a max below one real hitpoint can only ever splat 0.
        val lands = landHit && maxHit > 0.1
        // Every familiar hit on an npc (normal attack and special move alike): its owner hears the struck npc's defend sound
        // when the hit lands (FamiliarAudio.playTargetDefend - Void Block.sounds, ADAPTED to the owner).
        val owner = familiar.owner
        val withDefendSound: (PawnHit) -> Unit =
            if (target is Npc && owner != null) {
                { hit ->
                    onHit(hit)
                    if (Familiar.current(owner) === familiar && owner.isOnline) FamiliarAudio.playTargetDefend(owner, target)
                }
            } else {
                onHit
            }
        return familiar.dealHit(target, minHitpoints, if (lands) maxHit else 1.0, lands, delay, withDefendSound, hitType)
    }

    fun commandAttack(player: Player, target: Pawn, silent: Boolean = false): Boolean {
        val familiar = Familiar.current(player) ?: return BarrowsPets.command(player, target, silent)
        val definition = SummoningCombatDefinitions.getByNpc(familiar.id)
        val capabilities = FamiliarCapabilityTable.forNpc(familiar.id)
        if (definition == null || !definition.isExecutable || capabilities?.canReceiveAttackCommand != true) {
            if (!silent) player.message("Your familiar cannot fight that target.")
            return false
        }
        if (!mayAttack(player, familiar, target, silent)) return false
        if (!silent) ordered(familiar)
        familiar.attack(target)
        return familiar.getCombatTarget() === target
    }

    /** PK Skull Prevention is on and this attack of [player]'s follower would skull him: said when he gave the order himself. */
    internal fun refusedBySkullPrevention(
        player: Player,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        val combat = gg.rsmod.plugins.content.combat.Combat
        if (target !is Player || !combat.skullPreventionBlocks(player, target)) return false
        if (!silent) player.message(combat.SKULL_PREVENTION_MESSAGE)
        return true
    }

    /** Every rule on whom the familiar may attack, for a command and for an ability of its own ([strike]). */
    private fun mayAttack(
        player: Player,
        familiar: Npc,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        if (target === player || target === familiar || !target.isAlive()) {
            if (!silent) player.message("Your familiar cannot attack that target.")
            return false
        }
        if (!mayFightHere(player, familiar, target, silent)) return false
        if (refusedBySkullPrevention(player, target, silent)) return false
        // Combat.canEngage holds the owner's rules for a familiar too (Deadman guards, the PvP gate); checked here so the familiar
        // never takes a target it may not fight.
        if (!player.world.plugins.canAttack(player, target) || !(if (silent) Combat.canEngageQuietly(familiar, target) else Combat.canEngage(familiar, target))) {
            if (!silent) player.message("You cannot order your familiar to attack that target.")
            return false
        }
        return true
    }

    /**
     * A stronger attack of the familiar's own, without a scroll ([FamiliarAbilities]). It takes the place of a normal attack: the
     * familiar must be ready to attack and waits its usual delay afterwards. Void familiarSpecialHit then keeps it on the target.
     */
    fun strike(
        player: Player,
        familiar: Npc,
        target: Pawn,
        ledgerMaxHit: Double,
        animation: Int,
        graphic: Int,
        projectile: Int,
        hitType: HitType,
        sound: Int,
        impactSound: Int? = null,
    ): Boolean {
        if (!mayAttack(player, familiar, target, silent = false)) return false
        if (target.tile.height != familiar.tile.height || !gg.rsmod.plugins.content.combat.Combat.bodyWithin(familiar.tile, target, MAX_STRIKE_DISTANCE)) {
            player.message("Your familiar is too far away from its target.")
            return false
        }
        if (!familiar.isAttackDelayReady()) {
            player.message("Your familiar is not ready to attack again yet.")
            return false
        }
        familiar.facePawn(target)
        FamiliarAudio.play(player, sound)
        familiar.animate(animation, priority = true)
        if (graphic >= 0) familiar.graphic(graphic)
        familiar.world.spawn(familiar.createProjectile(target, projectile, if (hitType == HitType.RANGE) ProjectileType.ARROW else ProjectileType.MAGIC))
        val delay = MagicCombatStrategy.getHitDelay(familiar.getCentreTile(), target.getCentreTile())
        dealLedgerHit(familiar, target, ledgerMaxHit, !blockedBySummoningProtection(target), delay, hitType) { hit ->
            attachOwnerExperience(hit, familiar, player, target)
            impactSound?.let { FamiliarAudio.play(player, it) }
        }
        familiar.postAttackLogic(target)
        if (familiar.getCombatTarget() !== target) commandAttack(player, target, silent = true)
        return true
    }

    private const val MAX_STRIKE_DISTANCE = 16

    /**
     * Whether one hit of a special move that can miss lands (owner 2026-12-26 "kan missen": the Steel titan's and the Iron titan's; every
     * other special still always hits). Rolled exactly like the familiar's normal attack, a new roll for every hit.
     */
    fun specialLands(
        familiar: Npc,
        target: Pawn,
        style: FamiliarAttackStyle,
    ): Boolean {
        if (blockedBySummoningProtection(target)) return false
        val formula =
            when (style) {
                FamiliarAttackStyle.RANGED -> {
                    familiar.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
                    RangedCombatFormula
                }
                else -> {
                    familiar.prepareAttack(CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.CONTROLLED)
                    MeleeCombatFormula
                }
            }
        return formula.getAccuracy(familiar, target) >= familiar.world.randomDouble()
    }

    /** One attack in [oneIn] lands [hits] times; [animation] / [graphic] is its own look, -1 = the normal attack's. [onPlayers] = on players too. */
    data class ExtraHits(val oneIn: Int, val hits: Int, val animation: Int = -1, val graphic: Int = -1, val onPlayers: Boolean = false)

    /**
     * 2011 Knowledge Base "Ferocious - chance of attacking again without delay" (honey badger, spirit dagannoth; chances and looks of
     * Darkan, and Void's one in five for the dagannoth). The talon beast claws three times in Darkan, always - which would beat every
     * titan, so it does as often as the honey badger. NERF-2612 (owner 2026-12-26 "alleen op monsters"): the badger's and the talon
     * beast's extra hits are not for players; the dagannoth's double hit stays on both.
     */
    val EXTRA_HITS =
        mapOf(
            SummoningPouchData.HONEY_BADGER to ExtraHits(oneIn = 3, hits = 2, animation = 7930, graphic = 1397),
            SummoningPouchData.TALON_BEAST to ExtraHits(oneIn = 3, hits = 3),
            SummoningPouchData.SPIRIT_DAGANNOTH to ExtraHits(oneIn = 5, hits = 2, animation = 7791, graphic = 1427, onPlayers = true),
        )

    /** How many times a normal attack lands on a [roll] of 0 until the familiar's own chance, on a player or a monster. */
    fun hitsPerAttack(
        pouch: SummoningPouchData,
        roll: Int,
        onPlayer: Boolean,
    ): Int = EXTRA_HITS[pouch]?.takeIf { roll == 0 && (!onPlayer || it.onPlayers) }?.hits ?: 1

    /** Knowledge Base, graahk: "if the graahk has to move to get into combat, it will strike twice". NERF-2612: on monsters only. */
    fun tramples(
        pouch: SummoningPouchData,
        moved: Boolean,
        onPlayer: Boolean,
    ): Boolean = moved && !onPlayer && pouch == SummoningPouchData.SPIRIT_GRAAHK

    /** Knowledge Base, kyatt: "if summoned or called directly into combat, its first attack can deal up to triple normal damage". */
    const val POUNCE = 3

    /** NERF-2612 (owner 2026-12-26 "alleen tegen monsters"): the kyatt's triple first hit is not for players. */
    fun pounceFactor(target: Pawn): Int = if (target is Player) 1 else POUNCE

    /** The hardest [definition]'s normal attack hits [target], x10: the owner gave every familiar one figure for monsters, one for players. */
    fun maxHitAgainst(
        definition: SummoningCombatDefinition,
        target: Pawn,
    ): Int = if (target is Player) definition.maxHitPlayers else definition.maxHit

    /** "Directly into combat": its first attack comes within this many cycles of appearing. */
    const val POUNCE_CYCLES = 10

    private val ARRIVED = AttributeKey<Int>()
    private val POUNCED_ON = AttributeKey<java.lang.ref.WeakReference<Pawn>>()

    /** The familiar was just summoned or called to its owner. */
    fun arrived(familiar: Npc) {
        familiar.attr[ARRIVED] = familiar.world.currentCycle
    }

    /** Once per target, so that calling the kyatt again and again is not a triple hit every time. */
    private fun pounces(
        familiar: Npc,
        target: Pawn,
        pouch: SummoningPouchData,
    ): Boolean {
        if (pouch != SummoningPouchData.SPIRIT_KYATT) return false
        val arrived = familiar.attr[ARRIVED] ?: return false
        if (familiar.world.currentCycle - arrived > POUNCE_CYCLES || familiar.attr[POUNCED_ON]?.get() === target) return false
        familiar.attr[POUNCED_ON] = java.lang.ref.WeakReference(target)
        return true
    }

    /** Knowledge Base, lava titan: "Chance of inflicting 50 extra damage with every attack" (life points; one in ten, Darkan). */
    private const val LAVA_EXTRA_ONE_IN = 10
    private const val LAVA_EXTRA_HIT = 50

    /** That extra damage on [target]: 5 on a monster; on a player never more than its own hit (owner 2026-12-26). */
    fun lavaExtraHit(
        definition: SummoningCombatDefinition,
        target: Pawn,
    ): Int = minOf(LAVA_EXTRA_HIT, maxHitAgainst(definition, target))

    /**
     * The familiars that take a player's Prayer instead of his hitpoints: the Tz-Kih (Knowledge Base "Despair") and the abyssal titan
     * (Lunagang: "verlaagt in plaats van de life points van spelers prayer points"). How much at most is
     * [SummoningCombatDefinition.maxHitPlayers] (owner 2026-12-26: 2 Prayer a hit for both; before that 5 and 11).
     */
    fun drainsPrayer(pouch: SummoningPouchData): Boolean = pouch == SummoningPouchData.SPIRIT_TZ_KIH || pouch == SummoningPouchData.ABYSSAL_TITAN

    /**
     * Where a familiar may fight [target] (owner A9 2026-10-11, dossier 4a "alleen tegen NPC's; tegen spelers alleen in multi",
     * replacing 2011's multi-way-only rule): an npc anywhere - in single-way combat as long as nobody else is fighting it (the
     * owner and his familiar count as one attacker, Combat.sameSide) - and a player, or another player's familiar, only in
     * multi-way combat as before. The two multi-way messages are the owner's period wordings.
     */
    fun mayFightHere(
        player: Player,
        familiar: Npc,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        // FOTOTOOL4-2512: the familiar of a photo bot, also in single-way combat (who it may fight: PhotoStudio.canAttack).
        if (gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.isPhotoFamiliar(familiar)) return true
        val playerMulti = player.tile.isMulti(player.world)
        val targetMulti = target.tile.isMulti(player.world)
        if (playerMulti && targetMulti) return true
        if (target is Npc && target.owner == null) {
            if (target.isAttackedByOtherThan(player)) {
                if (!silent) player.message("Someone is already fighting this.")
                return false
            }
            return true
        }
        // PETMELD-2812: a pet is no familiar.
        if (BarrowsPets.canFight(familiar.id)) {
            if (!silent) player.message(PetMessages.ONLY_MULTI)
            return false
        }
        if (!playerMulti) {
            if (!silent) player.message("Your familiar cannot fight unless it is in a multi-way combat area.")
            return false
        }
        if (!silent) player.message("Your familiar cannot fight a target that is not in a multi-way combat area.")
        return false
    }

    /** Joins a deliberate owner fight, while preserving the four defensive-only exceptions. */
    fun assist(player: Player) = engageOwnerTarget(player, retarget = false)

    /**
     * The "Call familiar" button's second job: "If you are fighting in a multicombat area, this
     * button will also make your familiar attack your enemy." Unlike [assist] this is allowed to
     * pull the familiar off a target it is already locked onto, which is the whole point of
     * recalling it mid-fight. It still obeys the same defensive-only policy.
     */
    fun recallToOwnerTarget(player: Player) = engageOwnerTarget(player, retarget = true)

    private fun engageOwnerTarget(
        player: Player,
        retarget: Boolean,
    ) {
        val familiar = Familiar.current(player) ?: return
        val current = familiar.getCombatTarget()
        if (current != null && !retarget) return
        val definition = SummoningCombatDefinitions.getByNpc(familiar.id) ?: return
        if (!definition.isExecutable || definition.assistMode == FamiliarAssistMode.NONE) return
        // Owner A10: a beast of burden never joins a fight.
        if (FamiliarCapabilityTable.forNpc(familiar.id)?.attacks == false) return
        val target = ownerAssistTarget(player, definition.assistMode) ?: return
        if (current === target || (!retarget && leftBehind(player, familiar, target))) return
        commandAttack(player, target, silent = true)
    }

    /** The enemy a follower was fetched away from because its owner walked on. */
    private val LEFT_BEHIND = AttributeKey<java.lang.ref.WeakReference<Pawn>>()

    /** Closer to the owner than this the enemy is on him, whether he walks or not. */
    private const val ON_HIM = 2

    /**
     * SPELER-20261228-3 (owner: "de combat pets als je ver weg bent van de enemy teleporteert die goed na je terug maar dan loopt die weer weg naar
     * de enemy"): fetched back beside an owner who walks on, a follower lets its enemy go. Familiars never forgot him at all; a pet did, but the
     * enemy that came after them (or its last blow) sent it straight back, until it was fetched again eight ticks later (server log 28-12, 14:29).
     */
    fun cameBack(
        player: Player,
        follower: Npc,
    ) {
        val target = follower.getCombatTarget() ?: return
        follower.attr[LEFT_BEHIND] = java.lang.ref.WeakReference(target)
        if (!leftBehind(player, follower, target)) return
        follower.removeCombatTarget()
        follower.resetFacePawn()
    }

    /** Whether [follower] leaves [target] alone: until its owner fights him himself, stands still with him in reach, or has him beside him. */
    fun leftBehind(
        player: Player,
        follower: Npc,
        target: Pawn,
    ): Boolean {
        if (follower.attr[LEFT_BEHIND]?.get() !== target) return false
        val near =
            when {
                player.getCombatTarget() === target -> Familiar.FOLLOW_RECOVERY_DISTANCE
                player.hasMoveDestination() -> ON_HIM
                else -> BarrowsPets.LEAVES_BEHIND
            }
        if (!gg.rsmod.plugins.content.combat.Combat.bodyWithin(player.tile, target, near)) return true
        follower.attr.remove(LEFT_BEHIND)
        return false
    }

    /** The owner points at him himself: no longer left behind. */
    internal fun ordered(follower: Npc) = follower.attr.remove(LEFT_BEHIND)

    /**
     * SPELER-20261228-2 (owner: "combat pets die melee doen lijken te happeren als hun target weg rent of loopt"): after every blow a follower stood
     * still for its whole attack delay and only then went after its target. Now it keeps up with him while it waits, as every other npc does
     * (combat.plugin.kts walks each tick) and as a player does. Returns the target it still has.
     */
    suspend fun keepUp(
        task: QueueTask,
        follower: Npc,
        ticks: Int,
        range: Int,
        shoots: Boolean,
        stays: Boolean = false,
    ): Pawn? {
        repeat(ticks) {
            val target = follower.getCombatTarget() ?: return null
            // Audit 30-12: an enemy who teleported out was still followed for the rest of the attack delay, up to twelve tiles in his direction.
            if (!stays && !follower.canEngageCombat(target)) {
                follower.stopMovement()
                return target
            }
            if (!stays && target.isAlive() && follower.tile.height == target.tile.height &&
                !gg.rsmod.game.action.PawnPathAction.reachedMovingTarget(follower, target, range, shoots)
            ) {
                follower.facePawn(target)
                gg.rsmod.game.action.PawnPathAction.walkTo(task, follower, target, range, lineOfSight = false, waitForArrival = false)
            }
            task.wait(1)
        }
        return follower.getCombatTarget()
    }

    internal fun ownerAssistTarget(player: Player, mode: FamiliarAssistMode): Pawn? {
        if (mode == FamiliarAssistMode.NONE || player.isDead()) return null
        // Novite Familiar.processNPC checks the owner's attacked-by delay; Void also assists
        // from npcCombatStart. A last-hit reference alone can survive long after combat ends.
        val attacker = player.getLastHitBy()?.takeIf { player.isBeingAttacked() && it.isAlive() }
        if (mode == FamiliarAssistMode.DEFENSIVE_ONLY) return attacker
        return player.getCombatTarget()?.takeIf { it.isAlive() } ?: attacker
    }

    suspend fun handleCombat(task: QueueTask) {
        val familiar = task.npc
        val owner = familiar.owner ?: run {
            familiar.removeCombatTarget()
            return
        }
        val definition = SummoningCombatDefinitions.getByNpc(familiar.id)
        val capabilities = FamiliarCapabilityTable.forNpc(familiar.id)
        if (definition == null || !definition.isExecutable || capabilities?.retaliates != true || Familiar.current(owner) !== familiar) {
            familiar.removeCombatTarget()
            return
        }
        var target = familiar.getCombatTarget() ?: return
        // Owner A9 2026-10-11: re-checked every attack (an npc someone else took meanwhile, a player stepping out of multi).
        // The first attack on a target: whether the familiar had to walk to it (graahk) or was just called into the fight (kyatt).
        var engaged = target
        var start = familiar.tile
        var opening = true
        while (Familiar.current(owner) === familiar && familiar.canEngageCombat(target) && !leftBehind(owner, familiar, target) &&
            mayFightHere(owner, familiar, target, silent = true)
        ) {
            if (target !== engaged) {
                engaged = target
                start = familiar.tile
                opening = true
            }
            val projectile = definition.style != FamiliarAttackStyle.MELEE
            if (!familiar.isAttackDelayReady()) {
                target = keepUp(task, familiar, 1, definition.attackRange, projectile) ?: break
                continue
            }
            familiar.facePawn(target)
            if (!familiar.moveToAttackRange(task, target, definition.attackRange, projectile)) {
                task.wait(1)
                target = familiar.getCombatTarget() ?: break
                continue
            }
            val queuedSpecial = takeQueuedNextAttack(familiar)
            if (queuedSpecial != null && target is Npc) {
                SummoningSpecialMoves.executeNextAttack(owner, familiar, target, queuedSpecial)
            } else {
                attack(
                    familiar, owner, target, definition,
                    tramples = opening && tramples(definition.pouch, moved = familiar.tile != start, onPlayer = target is Player),
                    pounces = opening && pounces(familiar, target, definition.pouch),
                )
            }
            opening = false
            familiar.postAttackLogic(target)
            target = keepUp(task, familiar, definition.attackSpeed, definition.attackRange, projectile) ?: break
        }
        familiar.resetFacePawn()
        familiar.removeCombatTarget()
    }

    /**
     * Whether [target]'s current overhead is a Summoning protection and therefore stops familiar
     * damage outright. Shared with [SummoningSpecialMoves] so an ordinary familiar attack and a
     * special move cannot disagree about whether Deflect Summoning is doing anything - see the
     * note inside [attack] for the source and for why "does not land" is the sourced outcome
     * rather than a guessed percentage.
     */
    fun blockedBySummoningProtection(target: Pawn): Boolean = target is Player && target.isProtectedFromSummoning()

    private fun attack(
        familiar: Npc,
        owner: Player,
        target: Pawn,
        definition: SummoningCombatDefinition,
        tramples: Boolean = false,
        pounces: Boolean = false,
    ) {
        val (combatClass, styleType, weaponStyle, formula, hitType, projectileType) =
            when (definition.style) {
                FamiliarAttackStyle.MELEE -> AttackSetup(
                    CombatClass.MELEE, StyleType.CRUSH, WeaponStyle.CONTROLLED,
                    MeleeCombatFormula, HitType.MELEE, null,
                )
                FamiliarAttackStyle.RANGED -> AttackSetup(
                    CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE,
                    RangedCombatFormula, HitType.RANGE, ProjectileType.ARROW,
                )
                FamiliarAttackStyle.MAGIC -> AttackSetup(
                    CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE,
                    MagicCombatFormula, HitType.MAGIC, ProjectileType.MAGIC,
                )
                FamiliarAttackStyle.NONE -> return
            }
        familiar.prepareAttack(combatClass, styleType, weaponStyle)
        // Steel Titan is the proven exception: its attack sequence (8190), source graphic (1444),
        // and projectile (1445) are silent in this revision. Its completed route is kept explicit.
        // Other source-backed dedicated cues use the same event boundaries here; sequence-attached
        // sounds remain client-owned and are not replaced with base-creature candidates.
        val sourcedSounds = NORMAL_ATTACK_SOUNDS[definition.pouch]
        // Owner 2026-12-26 "vermoedelijk staan er veel summoning sounds bij ons custom steel titan": lore_steel_titan_attack is the punch
        // and lore_steel_titan_range the shot (Darkan / 2009scape SteelTitan have both attacks). A shot played both at once; the same
        // for the geyser titan, the hydra and the Tz-Kih. A shot now has its own sound only.
        val shoots = definition.projectile >= 0
        if (definition.pouch == SummoningPouchData.STEEL_TITAN) {
            if (!shoots) FamiliarAudio.play(owner, STEEL_TITAN_ATTACK_SOUND)
        } else {
            sourcedSounds?.let { if (!shoots || it.ranged == null) FamiliarAudio.play(owner, it.attack) }
        }
        val extraHits = EXTRA_HITS[definition.pouch]
        val hits = if (tramples) 2 else extraHits?.let { hitsPerAttack(definition.pouch, familiar.world.random(it.oneIn - 1), onPlayer = target is Player) } ?: 1
        val maxHit = maxHitAgainst(definition, target).toDouble() * (if (pounces) pounceFactor(target) else 1)
        if (hits > 1 && extraHits != null && extraHits.animation >= 0) {
            familiar.animate(extraHits.animation, priority = true)
            familiar.graphic(extraHits.graphic)
        } else {
            familiar.animate(definition.attackAnimation, priority = true)
            if (definition.attackGraphic >= 0) familiar.graphic(definition.attackGraphic)
        }
        // Void Block.anims runs on every npc combat attack too: the target plays its block animation when the swing starts.
        // A familiar's melee swing never went through MeleeCombatStrategy (which does this for every other melee attacker), so
        // the dummy stood still under a titan's punches; ranged and magic hits get theirs from dealHit when they land.
        if (definition.style == FamiliarAttackStyle.MELEE) {
            target.animate(gg.rsmod.plugins.content.combat.CombatConfigs.getBlockAnimation(target), priority = false)
        }

        var hitDelay = 1
        if (definition.projectile >= 0 && projectileType != null) {
            val projectile = familiar.createProjectile(target, definition.projectile, projectileType)
            familiar.world.spawn(projectile)
            if (definition.pouch == SummoningPouchData.STEEL_TITAN) {
                FamiliarAudio.play(owner, STEEL_TITAN_RANGED_SOUND)
            } else {
                sourcedSounds?.ranged?.let { FamiliarAudio.play(owner, it) }
            }
            hitDelay = MagicCombatStrategy.getHitDelay(familiar.getCentreTile(), target.getCentreTile())
        }

        /*
         * Protect from Summoning (normal book, slot 16) and Deflect Summoning (curse book, slot 6)
         * are the only two prayers in the game whose entire purpose is familiar damage, and until
         * now neither one did anything at all: their overheads rendered and nothing else happened,
         * so the curse the owner named as unfinished was cosmetic.
         *
         * SOURCE: the overhead itself is proven - Novite's rev-667 `Prayer.getPrayerHeadIcon`
         * builds exactly this project's `PrayerIcon` ids (curse slot 6 alone -> 15, with Deflect
         * Melee/Magic/Missiles -> 16/18/17; normal slot 16 alone -> 7, combined -> 8/10/9), and the
         * 2011 knowledge base describes both as protecting against familiars. Neither donor nor
         * Darkan implements a damage *number* for it, so none is invented here: this uses the same
         * outcome this codebase already gives every other protection prayer against a non-player
         * attacker - the hit does not land (`MeleeCombatFormula.getAccuracy` returns 0.0 when
         * `pawn !is Player`). A familiar is always an Npc, so that branch is the whole rule and
         * there is no percentage to guess.
         */
        val summoningProtected = target is Player && target.isProtectedFromSummoning()
        val accuracy = formula.getAccuracy(familiar, target)
        // 2011 Knowledge Base, spirit Tz-Kih: "when fighting other players, the Tz-Kih will drain your opponent's Prayer instead of
        // inflicting damage". The drain is what the hit would have done; its hitsplat is a 0.
        if (drainsPrayer(definition.pouch) && target is Player) {
            val lands = !summoningProtected && accuracy >= familiar.world.randomDouble()
            val drain = if (lands) familiar.world.random(ledgerToHitpoints(maxHit).toInt()) else 0
            dealLedgerHit(familiar, target, maxHit, false, hitDelay, hitType) { hit ->
                if (drain > 0) hit.hit.addAction { target.alterPrayerPoints(-drain) }
            }
            return
        }
        for (extra in 1 until hits) {
            dealLedgerHit(
                familiar, target, maxHit, !summoningProtected && accuracy >= familiar.world.randomDouble(), hitDelay + extra, hitType,
            ) { hit -> attachOwnerExperience(hit, familiar, owner, target) }
        }
        if (definition.pouch == SummoningPouchData.LAVA_TITAN && !summoningProtected && familiar.world.random(LAVA_EXTRA_ONE_IN - 1) == 0) {
            dealLedgerHit(familiar, target, lavaExtraHit(definition, target).toDouble(), true, hitDelay, hitType) { hit -> attachOwnerExperience(hit, familiar, owner, target) }
        }
        dealLedgerHit(
            familiar,
            target,
            maxHit,
            !summoningProtected && accuracy >= familiar.world.randomDouble(),
            hitDelay,
            hitType,
        ) { hit ->
            attachOwnerExperience(hit, familiar, owner, target)
            if (definition.pouch == SummoningPouchData.EVIL_TURNIP) {
                // Knowledge Base "Can heal itself slightly"; no source has the amount: one hitpoint per attack that hurts.
                hit.hit.addAction {
                    if (hit.hit.hitmarks.any { it.damage > 0 } && familiar.isAlive() && familiar.getCurrentLifepoints() < familiar.getMaximumLifepoints()) {
                        familiar.setCurrentLifepoints(familiar.getCurrentLifepoints() + 1)
                    }
                }
            }
            if (definition.pouch == SummoningPouchData.STEEL_TITAN && definition.projectile >= 0) {
                FamiliarAudio.play(owner, STEEL_TITAN_RANGED_IMPACT_SOUND)
            } else if (definition.projectile >= 0) {
                sourcedSounds?.impact?.let { FamiliarAudio.play(owner, it) }
            }
        }
    }

    /**
     * Credits the owner for damage their familiar dealt, "as if you had inflicted the damage
     * yourself".
     *
     * Which skill is credited comes from the familiar's sourced [FamiliarSkillFocus], not from how
     * it swings: the knowledge base gives every fighting familiar a Skill Focus of Attack,
     * Strength, Defence, Controlled, Ranged or Magic, and several familiars that attack in melee
     * animation credit Magic or Ranged. Deriving the skill from [FamiliarAttackStyle] instead - as
     * this used to - gave every melee familiar the three-way controlled split, which is only
     * correct for the twelve familiars whose focus really is Controlled.
     *
     * The rates themselves are unchanged from the existing implementation.
     */
    private fun attachOwnerExperience(
        pawnHit: PawnHit,
        familiar: Npc,
        owner: Player,
        target: Pawn,
    ) {
        val focus = SummoningCatalogue.getByNpc(familiar.id)?.skillFocus ?: return
        pawnHit.hit.addAction {
            if (Familiar.current(owner) !== familiar || !owner.isOnline) return@addAction
            val damage = pawnHit.hit.hitmarks.sumOf { it.damage }.coerceAtMost(target.getMaximumLifepoints())
            if (damage <= 0) return@addAction
            creditExperience(owner, focus, damage)
        }
    }

    /** The experience of [damage] a follower dealt for [owner], in the skill of its [focus], plus Hitpoints. */
    fun creditExperience(
        owner: Player,
        focus: FamiliarSkillFocus,
        damage: Int,
    ) {
        // Audit C-02: damage is 1:1 (OSRS scale), so the per-damage rates are the OSRS ones, not the 667 x10 ones.
        when (focus) {
            FamiliarSkillFocus.ATTACK -> earn(owner, Skills.ATTACK, damage * CombatXpRates.COMBAT_PER_DAMAGE)
            FamiliarSkillFocus.STRENGTH -> earn(owner, Skills.STRENGTH, damage * CombatXpRates.COMBAT_PER_DAMAGE)
            FamiliarSkillFocus.DEFENCE -> earn(owner, Skills.DEFENCE, damage * CombatXpRates.COMBAT_PER_DAMAGE)
            FamiliarSkillFocus.CONTROLLED -> {
                earn(owner, Skills.ATTACK, damage * CombatXpRates.CONTROLLED_MELEE_PER_DAMAGE)
                earn(owner, Skills.STRENGTH, damage * CombatXpRates.CONTROLLED_MELEE_PER_DAMAGE)
                earn(owner, Skills.DEFENCE, damage * CombatXpRates.CONTROLLED_MELEE_PER_DAMAGE)
            }
            FamiliarSkillFocus.RANGED -> earn(owner, Skills.RANGED, damage * CombatXpRates.COMBAT_PER_DAMAGE)
            FamiliarSkillFocus.MAGIC -> earn(owner, Skills.MAGIC, damage * CombatXpRates.COMBAT_PER_DAMAGE)
            FamiliarSkillFocus.NONE -> return
        }
        earn(owner, Skills.CONSTITUTION, damage * CombatXpRates.HITPOINTS_PER_DAMAGE)
    }

    /** Counted apart in whole experience, as the client gets it: the drop of a follower stands apart from the player's own. */
    private fun earn(
        owner: Player,
        skill: Int,
        experience: Double,
    ) {
        val before = owner.skills.getCurrentXp(skill).toInt()
        owner.addXp(skill, experience)
        owner.followerXp[skill] += owner.skills.getCurrentXp(skill).toInt() - before
    }

    private data class AttackSetup(
        val combatClass: CombatClass,
        val styleType: StyleType,
        val weaponStyle: WeaponStyle,
        val formula: CombatFormula,
        val hitType: HitType,
        val projectileType: ProjectileType?,
    )
}
