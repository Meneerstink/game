package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.canEngageCombat
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.isAttackDelayReady
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.combat.moveToAttackRange
import gg.rsmod.plugins.content.combat.postAttackLogic
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsSetEffects
import java.lang.ref.WeakReference

/**
 * BARROWS-PETS-2512 (owner 2026-12-25: "alle barrows pets ... loop geluiden ook dat ze kunnen attacken en dat t echte summoning
 * monsters zijn"): the six Lil' brothers ([Pets], DonatorPetTool) fight like a Summoning familiar. His choices that evening:
 *  - a pet that also fights: dropped and picked up as before, Attack on the orb and tab, its own hitpoints and combat level; no
 *    pouch, no Summoning level, no timer. Defeated it goes back into the backpack, or to Perdu when that is full.
 *  - at most [MAX_HIT] per hit (a Steel titan hits 24).
 *  - monsters only, everywhere a player can go (FOLLOWERS-OVERAL-2512): never a player or a player's follower, and no player can attack the pet either.
 *  - every brother has a small form of his own set effect ([Brother.effect]).
 *  - a pet that carries (a bound burden trinket, the "Upgraded" npc) does not fight: his rule for every beast of burden (A10).
 *  - they come with 78 Member: Perdu hands them out ([claimable]).
 *
 * The attack animations, projectiles, speeds and sounds are the real brothers' (npc-attacks.json 2025-2030, brothers.plugin.kts).
 * ADAPTED: the levels and hitpoints below, and Torag and Karil: their effects drain a player's run energy and Agility, which an npc
 * does not have, so they lower the monster's Defence and Ranged. A drain never stacks (only an undrained level is lowered).
 */
object BarrowsPets {
    const val MAX_HIT = 12
    const val HITPOINTS = 60
    const val LEVEL = 70

    /** Dharok: his lowest possible hit rises to this as his hitpoints run out; the maximum stays [MAX_HIT]. */
    const val DHAROK_MIN_HIT = 6
    const val EFFECT_DRAIN = 5

    /** A defeated pet rests this long (100 cycles = 60 seconds) before it can be dropped again. */
    const val REST_CYCLES = 100

    enum class Effect { WRETCHED_STRENGTH, INFESTATION, DEFILER, DRAIN }

    enum class Brother(
        val petName: String,
        val source: Int,
        val style: StyleType,
        val focus: FamiliarSkillFocus,
        val speed: Int,
        val range: Int,
        val attackAnimation: Int,
        val blockAnimation: Int,
        val attackSound: Int,
        /** His armour's own sound (Dharok and Ahrim have none in the cache: plate steps and a soft step). */
        val stepSound: Int,
        /**
         * His own voice: Talk-to, coming out and now and then. Before 2026-12-25 all six had GHOST_ATTACK (436), which renders at peak 10
         * of 128 - nobody could hear it. These render at peak 67-128 (measured with the client's SynthSound).
         */
        val voice: Int,
        val effect: Effect,
        val drains: Int = -1,
        val graphic: Int = -1,
        val graphicHeight: Int = 0,
        val projectile: Int = -1,
        val projectileType: ProjectileType? = null,
    ) {
        AHRIM(
            "Lil' Ahrim", Npcs.AHRIM_THE_BLIGHTED, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 6, 8, 1167, 2079, 162, Sfx.FOOT_TRAMP_1,
            Sfx.BIGGHOST_APPEAR, Effect.DRAIN, drains = Skills.STRENGTH, graphic = 155, graphicHeight = 92, projectile = 156, projectileType = ProjectileType.MAGIC,
        ),
        DHAROK(
            "Lil' Dharok", Npcs.DHAROK_THE_WRETCHED, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 7, 1, 2067, 2063, Sfx.DHAROK_ATTACK,
            Sfx.DAGGANOTH_PLATE_BODY, Sfx.VANSTROM_LAUGHS, Effect.WRETCHED_STRENGTH,
        ),
        GUTHAN(
            "Lil' Guthan", Npcs.GUTHAN_THE_INFESTED, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 5, 1, 2080, 2063, Sfx.GUTHAN_ATTACK,
            Sfx.GUTHAN_BREASTPLATE, Sfx.ZOMBIE_MOAN, Effect.INFESTATION,
        ),
        KARIL(
            "Lil' Karil", Npcs.KARIL_THE_TAINTED, StyleType.RANGED, FamiliarSkillFocus.RANGED, 4, 8, 2075, 424, 2695, Sfx.KARIL_SPIKEBODY,
            Sfx.SKELETONS_HISS, Effect.DRAIN, drains = Skills.RANGED, projectile = 27, projectileType = ProjectileType.BOLT,
        ),
        TORAG(
            "Lil' Torag", Npcs.TORAG_THE_CORRUPTED, StyleType.CRUSH, FamiliarSkillFocus.DEFENCE, 5, 1, 2068, 2063, Sfx.TORAG_ATTACK,
            Sfx.TORAG_BREASTPLATE, Sfx.GHOST_ATTACK2, Effect.DRAIN, drains = Skills.DEFENCE,
        ),
        VERAC(
            "Lil' Verac", Npcs.VERAC_THE_DEFILED, StyleType.STAB, FamiliarSkillFocus.ATTACK, 5, 1, 2062, 2063, Sfx.VERAC_ATTACK,
            Sfx.VERAC_BRASSARD, Sfx.BIGGHOST_LAUGH, Effect.DEFILER,
        ),
        ;

        /** His own weapon, shown to him in a conversation. */
        val weapon: Int
            get() =
                when (this) {
                    AHRIM -> Items.AHRIMS_STAFF
                    DHAROK -> Items.DHAROKS_GREATAXE
                    GUTHAN -> Items.GUTHANS_WARSPEAR
                    KARIL -> Items.KARILS_CROSSBOW
                    TORAG -> Items.TORAGS_HAMMERS
                    VERAC -> Items.VERACS_FLAIL
                }

        val combatClass: CombatClass
            get() =
                when (style) {
                    StyleType.MAGIC -> CombatClass.MAGIC
                    StyleType.RANGED -> CombatClass.RANGED
                    else -> CombatClass.MELEE
                }

        val hitType: HitType
            get() =
                when (combatClass) {
                    CombatClass.MAGIC -> HitType.MAGIC
                    CombatClass.RANGED -> HitType.RANGE
                    else -> HitType.MELEE
                }

        val formula: CombatFormula
            get() =
                when (combatClass) {
                    CombatClass.MAGIC -> MagicCombatFormula
                    CombatClass.RANGED -> RangedCombatFormula
                    else -> MeleeCombatFormula
                }

        /** Real Barrows brothers have 1 in the levels they do not use. */
        val attack: Int get() = if (combatClass == CombatClass.MELEE) LEVEL else 1
        val strength: Int get() = if (combatClass == CombatClass.MELEE) LEVEL else 1
        val ranged: Int get() = if (combatClass == CombatClass.RANGED) LEVEL else 1
        val magic: Int get() = if (combatClass == CombatClass.MAGIC) LEVEL else 1

        /** OSRS Wiki "Combat level": a quarter of Defence + Hitpoints, plus 13/40 of the best style. */
        val combatLevel: Int
            get() = ((LEVEL + HITPOINTS) * 0.25 + 0.325 * maxOf(attack + strength, ranged * 3 / 2, magic * 3 / 2)).toInt()

        /** The follower npc that fights; the Upgraded copy is another npc id and does not. */
        val variant: Pets.Variant? get() = Pets.variants.firstOrNull { it.classic && it.name == petName }

        companion object {
            private val BY_NAME = values().associateBy { it.petName }

            fun named(name: String?): Brother? = BY_NAME[name]

            /** The brother npc [npcId] is, his carrying (Upgraded) copy too. */
            fun of(npcId: Int): Brother? = named(Pets.variantOfNpc(npcId)?.takeIf { it.classic }?.name)
        }
    }

    /** The brother npc [npcId] is as a FIGHTER: the plain follower only, null for its Upgraded copy and every other npc. */
    fun fighter(npcId: Int): Brother? = Pets.variantOfNpc(npcId)?.takeIf { it.npc == npcId }?.let { Brother.named(it.name) }

    fun canFight(npcId: Int): Boolean = fighter(npcId) != null

    fun combatLevel(npcId: Int): Int? = fighter(npcId)?.combatLevel

    /** The step sound of [variant], or null when it is no Barrows brother. */
    fun stepSound(variant: Pets.Variant): Int? = Brother.named(variant.name)?.stepSound

    /** Its damage and kills are its owner's, as for a familiar. */
    fun onSpawn(
        player: Player,
        npc: Npc,
    ) {
        if (canFight(npc.id)) npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(player)
    }

    /** Hitpoints and cycle a brother had when he was put away, by pet name. */
    private val WOUNDS = AttributeKey<Map<String, Pair<Int, Int>>>()

    /** What [hitpoints] have become after [cycles] in the backpack: full after [REST_CYCLES], the same rest a defeated pet needs. */
    fun rested(
        hitpoints: Int,
        cycles: Int,
        max: Int = HITPOINTS,
    ): Int = (hitpoints + max * cycles.coerceIn(0, REST_CYCLES) / REST_CYCLES).coerceIn(1, max)

    /** Put away: picking a wounded pet up and dropping it again is no free healing. */
    fun onStow(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        if (npc.isDead()) return
        player.attr[WOUNDS] = player.attr[WOUNDS].orEmpty() + (brother.petName to (npc.getCurrentLifepoints() to player.world.currentCycle))
    }

    /** Out again, after the npc has its hitpoints: the wounds it still has. */
    fun onOut(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        val (hitpoints, cycle) = player.attr[WOUNDS]?.get(brother.petName) ?: return
        player.attr[WOUNDS] = player.attr[WOUNDS].orEmpty() - brother.petName
        npc.setCurrentLifepoints(rested(hitpoints, player.world.currentCycle - cycle, npc.getMaximumLifepoints()))
    }

    // ---- fighting ---------------------------------------------------------------------------------------------------

    /** The one rule left that keeps a follower out of a fight: a duel both players agreed to without summoning. */
    private fun placeRefusal(player: Player): String? =
        ActivityRestrictions.refusal(player, RestrictedAction.SUMMON)?.let { "Your pet can't fight here." }

    /** Neither fighting nor under attack. */
    fun idle(pet: Npc): Boolean = !pet.isDead() && pet.getCombatTarget() == null && !pet.isBeingAttacked()

    /** A monster of nobody - or, in multi-way combat, the owner's own private one; never a player or a player's follower. */
    fun isMonster(
        player: Player,
        target: Pawn,
    ): Boolean = target is Npc && (target.owner == null || (target.owner === player && !target.publicOwner))

    /** Whether [player]'s pet may fight [target] here, for the order and for every single attack. */
    fun mayFight(
        player: Player,
        pet: Npc,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        val refusal =
            when {
                !isMonster(player, target) -> "Your pet only fights monsters."
                else -> placeRefusal(player)
            }
        if (refusal != null) {
            if (!silent) player.message(refusal)
            return false
        }
        return FamiliarCombat.mayFightHere(player, pet, target, silent)
    }

    /** "Attack" on the orb or the tab with a pet out. Returns true when the pet now fights [target]. */
    fun command(
        player: Player,
        target: Pawn,
        silent: Boolean = false,
    ): Boolean {
        val pet = Pets.current(player) ?: return false
        if (!canFight(pet.id)) {
            if (!silent) player.message(if (Pets.isUpgradedNpc(pet.id) && Brother.of(pet.id) != null) CARRIES else "Your pet can't fight.")
            return false
        }
        if (!target.isAlive() || target === pet) {
            if (!silent) player.message("Your pet can't attack that target.")
            return false
        }
        if (!mayFight(player, pet, target, silent)) return false
        if (!player.world.plugins.canAttack(player, target) || !Combat.canEngage(pet, target)) {
            if (!silent) player.message("You can't order your pet to attack that target.")
            return false
        }
        val fresh = pet.getCombatTarget() == null
        pet.attack(target)
        val fights = pet.getCombatTarget() === target
        if (fights && fresh) Brother.of(pet.id)?.let { BarrowsPetTalk.shout(pet, it, BarrowsPetTalk.Moment.FIGHTS) }
        return fights
    }

    const val CARRIES = "Your pet can't fight while it carries your items."

    /** Joins its owner's fight, as a familiar does ([FamiliarCombat.assist]); [retarget] is Call Follower. */
    fun assist(
        player: Player,
        retarget: Boolean = false,
    ) {
        val pet = Pets.current(player) ?: return
        if (!canFight(pet.id) || pet.isDead()) return
        val current = pet.getCombatTarget()
        if (current != null && !retarget) return
        val target = FamiliarCombat.ownerAssistTarget(player, FamiliarAssistMode.ASSIST) ?: return
        if (target === current || !isMonster(player, target)) return
        command(player, target, silent = true)
    }

    private fun live(
        owner: Player,
        pet: Npc,
    ): Boolean = Pets.current(owner) === pet && !pet.isDead()

    suspend fun handleCombat(task: QueueTask) {
        val pet = task.npc
        val owner = pet.owner
        val brother = fighter(pet.id)
        if (owner == null || brother == null) {
            pet.removeCombatTarget()
            return
        }
        var target = pet.getCombatTarget() ?: return
        while (live(owner, pet) && pet.canEngageCombat(target) && mayFight(owner, pet, target, silent = true)) {
            if (!pet.isAttackDelayReady()) {
                task.wait(1)
                target = pet.getCombatTarget() ?: break
                continue
            }
            pet.facePawn(target)
            if (!pet.moveToAttackRange(task, target, brother.range, brother.projectile >= 0)) {
                task.wait(1)
                target = pet.getCombatTarget() ?: break
                continue
            }
            attack(pet, owner, target, brother)
            pet.postAttackLogic(target)
            task.wait(brother.speed)
            target = pet.getCombatTarget() ?: break
        }
        pet.resetFacePawn()
        pet.removeCombatTarget()
    }

    /** Dharok's lowest hit: 0 at full hitpoints, [DHAROK_MIN_HIT] when almost gone. */
    fun dharokMinHit(
        current: Int,
        max: Int,
    ): Int = if (max <= 0) 0 else (DHAROK_MIN_HIT * (max - current).coerceIn(0, max) + max / 2) / max

    /** The rolled damage of a hit that lands, 0..[MAX_HIT]. */
    fun roll(
        pet: Npc,
        brother: Brother,
    ): Int {
        val low = if (brother.effect == Effect.WRETCHED_STRENGTH) dharokMinHit(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) else 0
        return pet.world.random(low..MAX_HIT)
    }

    private fun effectChance(brother: Brother): Int =
        if (brother == Brother.AHRIM) BarrowsSetEffects.AHRIM_CHANCE_PERCENT else BarrowsSetEffects.SET_EFFECT_CHANCE_PERCENT

    private fun attack(
        pet: Npc,
        owner: Player,
        target: Pawn,
        brother: Brother,
    ) {
        pet.prepareAttack(brother.combatClass, brother.style, if (brother.combatClass == CombatClass.MELEE) WeaponStyle.CONTROLLED else WeaponStyle.ACCURATE)
        pet.animate(brother.attackAnimation, priority = true)
        if (brother.graphic >= 0) pet.graphic(brother.graphic, brother.graphicHeight)
        // One source per sound: an animation with its own audible frame sound is already heard by everyone near it.
        if (!NpcCombatAudio.hasAudibleFrameSounds(pet, brother.attackAnimation)) FamiliarAudio.play(owner, brother.attackSound, at = pet.tile)
        if (brother.combatClass == CombatClass.MELEE) target.animate(CombatConfigs.getBlockAnimation(target), priority = false)

        var delay = 1
        if (brother.projectile >= 0 && brother.projectileType != null) {
            pet.world.spawn(pet.createProjectile(target, brother.projectile, brother.projectileType))
            delay = MagicCombatStrategy.getHitDelay(pet.getCentreTile(), target.getCentreTile())
        }
        if (BarrowsPetTalk.hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints())) BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.WEAK)
        // Verac "Defiler": 25% of his attacks ignore the target's defence.
        val defiled = brother.effect == Effect.DEFILER && BarrowsSetEffects.rolls(pet.world, effectChance(brother))
        val lands = defiled || brother.formula.getAccuracy(pet, target) >= pet.world.randomDouble()
        val damage = if (lands) roll(pet, brother) else 0
        FamiliarCombat.dealLedgerHit(
            familiar = pet,
            target = target,
            ledgerMaxHit = damage * FamiliarCombat.LEDGER_UNITS_PER_HITPOINT,
            landHit = damage > 0,
            delay = delay,
            minHitpoints = if (damage > 0) damage - 0.1 else 0.1,
            onHit = { hit ->
                if (live(owner, pet) && owner.isOnline) {
                    val dealt = hit.hit.hitmarks.sumOf { it.damage }.coerceAtMost(target.getMaximumLifepoints())
                    if (target is Npc) FamiliarAudio.playTargetDefend(owner, target)
                    if (dealt > 0) {
                        FamiliarCombat.creditExperience(owner, brother.focus, dealt)
                        applyEffect(owner, pet, target, brother, dealt)
                        if (target.isDead() || target.getCurrentLifepoints() <= 0) BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.WINS)
                    }
                }
            },
            hitType = brother.hitType,
        )
    }

    /**
     * The set effects that follow a successful hit: Guthan heals himself for the damage, the drains lower one undrained level. They show
     * the real set effect graphics (Near-Reality CombatUtilities.java:49-52: 398 on Guthan, 399 / 400 / 401 on the target; the 667 cache
     * has all four). Dharok's and Verac's effects have no graphic of their own.
     */
    fun applyEffect(
        owner: Player,
        pet: Npc,
        target: Pawn,
        brother: Brother,
        dealt: Int,
    ) {
        if (brother.effect != Effect.INFESTATION && brother.effect != Effect.DRAIN) return
        if (!BarrowsSetEffects.rolls(pet.world, effectChance(brother))) return
        if (brother.effect == Effect.INFESTATION) {
            if (pet.getCurrentLifepoints() >= pet.getMaximumLifepoints()) return
            pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), pet.getCurrentLifepoints() + dealt))
            pet.graphic(GUTHAN_GRAPHIC)
        } else {
            if (SpecialAttackSupport.currentLevel(target, brother.drains) < SpecialAttackSupport.baseLevel(target, brother.drains)) return
            SpecialAttackSupport.drain(target, brother.drains, EFFECT_DRAIN)
            when (brother) {
                Brother.TORAG -> target.graphic(TORAG_GRAPHIC)
                Brother.KARIL -> target.graphic(KARIL_GRAPHIC, HEAD_HEIGHT)
                else -> {
                    target.graphic(AHRIM_GRAPHIC, HEAD_HEIGHT)
                    FamiliarAudio.play(owner, Sfx.AHRIMS_AURA, at = target.tile)
                }
            }
        }
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
    }

    const val GUTHAN_GRAPHIC = 398
    const val TORAG_GRAPHIC = 399
    const val AHRIM_GRAPHIC = 400
    const val KARIL_GRAPHIC = 401
    private const val HEAD_HEIGHT = 96

    /** Once per cycle with [pet] out: brothers of different players greet each other. */
    fun tick(
        player: Player,
        pet: Npc,
    ) {
        Brother.of(pet.id)?.let { BarrowsPetTalk.meet(player, pet, it) }
    }

    // ---- defeated ---------------------------------------------------------------------------------------------------

    private val RESTS_UNTIL = AttributeKey<Int>()

    /** Seconds the player's defeated pet still rests, 0 when any Barrows pet may come out. */
    fun restSeconds(player: Player): Int {
        val left = (player.attr[RESTS_UNTIL] ?: return 0) - player.world.currentCycle
        return if (left <= 0) 0 else (left * player.world.gameContext.cycleTime + 999) / 1000
    }

    /** The first tick of the pet's death: back to its owner; the npc itself finishes its death animation and is gone. */
    fun onDeath(npc: Npc) {
        val brother = fighter(npc.id) ?: return
        val owner = npc.owner ?: return
        if (Pets.current(owner) !== npc) return
        FamiliarAudio.deathSound(npc)?.let { FamiliarAudio.play(owner, it, at = npc.tile) }
        owner.attr[RESTS_UNTIL] = owner.world.currentCycle + REST_CYCLES
        val inBackpack = Pets.defeated(owner)
        owner.message(
            if (inBackpack) "Your ${brother.petName} has been defeated and returns to your backpack."
            else "Your ${brother.petName} has been defeated. You have no room, so Perdu at the Grand Exchange is looking after him.",
        )
    }

    // ---- 78 Member --------------------------------------------------------------------------------------------------

    /** The brothers a 78 Member can still get from Perdu: never had (a lost one is Perdu's ordinary free return). */
    fun claimable(player: Player): List<Brother> {
        if (!CharacterCreatorRules.rights(player).memberColours) return emptyList()
        val had = Pets.ownedOnce(player)
        return Brother.values().filter { b -> b.variant?.let { it.pet !in had && !Pets.owns(player, it.pet) } == true }
    }

    fun claim(
        player: Player,
        brother: Brother,
    ): Pets.Award? {
        if (brother !in claimable(player)) return null
        val variant = brother.variant ?: return null
        return Pets.award(player, variant.pet, variant.item, purchased = true)
    }
}
