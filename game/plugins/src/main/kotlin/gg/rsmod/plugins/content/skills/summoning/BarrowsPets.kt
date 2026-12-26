package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.World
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
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.petFreeze
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.api.ext.sendRunEnergy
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
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsSetEffects
import java.lang.ref.WeakReference

/**
 * BARROWS-PETS-2512 (owner 2026-12-25: "alle barrows pets ... loop geluiden ook dat ze kunnen attacken en dat t echte summoning
 * monsters zijn"): the six Lil' brothers ([Pets], DonatorPetTool) fight like a Summoning familiar. His choices that evening:
 *  - a pet that also fights: dropped and picked up as before, Attack on the orb and tab, its own hitpoints and combat level; no
 *    pouch, no Summoning level, no timer. Defeated it goes back into the backpack, or to Perdu when that is full.
 *  - every brother has a small form of his own set effect ([Brother.effect]).
 *  - they come with 78 Member: Perdu hands them out ([claimable]).
 *
 * BARROWS-PETS-2 (owner 2026-12-26, replaces "monsters only" and "a carrying pet does not fight"):
 *  - they fight npcs AND players "gewoon net als summoning familiars" ([FamiliarCombat.mayFightHere]: players in multi only) and can be
 *    fought back wherever their owner can ([mayBeAttackedBy]); Protect from Summoning stops them.
 *  - 600 hitpoints and low hits, tied to the Steel titan's ledger row ([scaled]), so a Summoning nerf takes them along.
 *  - the real brothers' combat levels; an attack every 7 ticks (owner, the same evening: "nerfen naar 7 ticks"; before that one tick
 *    slower than the real brothers), only Dharok still 8 - 7 would have made him faster.
 *  - with a burden trinket they carry AND fight; defeated, what they carry falls to the ground, as a familiar's does.
 *  - a special move by itself, every [SPECIAL_CYCLES] ([specialDue]); no picking up in the middle of a fight ([inFight]).
 *
 * The attack animations, projectiles and sounds are the real brothers' (npc-attacks.json 2025-2030, brothers.plugin.kts); Ahrim casts
 * Fire Surge (CombatSpell.FIRE_SURGE's animation, graphics and sounds) and now and then ice ([iceSpell]).
 * ADAPTED: the levels and hitpoints below, and Torag and Karil: their effects drain a player's run energy and Agility, which an npc
 * does not have, so they lower the monster's Defence and Ranged. A drain never stacks (only an undrained level is lowered).
 */
object BarrowsPets {
    /** The Steel titan row the owner's figures were agreed against (hitpoints x10, max hit x10). */
    private const val STEEL_HITPOINTS = 7540
    private const val STEEL_MAX_HIT = 244

    /** [value], agreed next to a Steel titan of [agreed], for the Steel titan as it is [now]. */
    fun scaled(
        value: Int,
        agreed: Int,
        now: Int,
    ): Int = ((value.toLong() * now + agreed / 2) / agreed).toInt().coerceAtLeast(1)

    private val steelTitan get() = SummoningCombatDefinitions.get(SummoningPouchData.STEEL_TITAN)

    val HITPOINTS: Int by lazy { scaled(600, STEEL_HITPOINTS, steelTitan.hitpoints) }
    const val LEVEL = 70

    /** The follower npcs are drawn at 80/128 of a man (DonatorPetTool): their shots leave that much lower. */
    const val PET_SCALE = 80

    fun petHeight(height: Int): Int = height * PET_SCALE / 128

    /** Dharok: his lowest possible hit rises to this as his hitpoints run out. */
    const val DHAROK_MIN_HIT = 6
    const val EFFECT_DRAIN = 5

    /** The special move: every 200 cycles (2 minutes). */
    const val SPECIAL_CYCLES = 200
    const val SPECIAL_DRAIN = 10
    const val SPECIAL_RUN_ENERGY = 10.0
    const val SPECIAL_OWNER_HEAL = 10
    const val SPECIAL_SELF_HEAL = 60

    /** Dharok's special: this much on top of his maximum when he is almost gone. */
    const val SPECIAL_DHAROK_EXTRA = 5

    /** Getting up and falling apart: the Warriors' Guild's animated armour (4166 / 4167, the same human skeleton as his own animations). */
    const val RISE_ANIMATION = 4166
    const val FALL_ANIMATION = 4167

    /** A defeated pet rests this long (100 cycles = 60 seconds) before it can be dropped again. */
    const val REST_CYCLES = 100

    enum class Effect { WRETCHED_STRENGTH, INFESTATION, DEFILER, DRAIN }

    enum class Brother(
        val petName: String,
        val source: Int,
        val style: StyleType,
        val focus: FamiliarSkillFocus,
        val speed: Int,
        /** The real brother's combat level (OSRS Wiki; checked against npc 2025-2030 in the cache by BarrowsPetsTests). */
        val combatLevel: Int,
        /** His maximum hit next to a Steel titan of 24. */
        private val agreedMaxHit: Int,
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
        val impactGraphic: Int = -1,
        val impactSound: Int = -1,
    ) {
        AHRIM(
            "Lil' Ahrim", Npcs.AHRIM_THE_BLIGHTED, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 7, 98, 14, 8, OsrsSeq.HUMAN_CAST_SURGE, 2079, 10338,
            Sfx.FOOT_TRAMP_1, Sfx.BIGGHOST_APPEAR, Effect.DRAIN, drains = Skills.STRENGTH, graphic = OsrsGfx.FIRE_SURGE_CASTING, graphicHeight = 96,
            projectile = OsrsGfx.FIRE_SURGE_TRAVEL, projectileType = ProjectileType.MAGIC, impactGraphic = OsrsGfx.FIRE_SURGE_IMPACT, impactSound = 10337,
        ),
        DHAROK(
            "Lil' Dharok", Npcs.DHAROK_THE_WRETCHED, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 8, 115, 17, 1, 2067, 2063, Sfx.DHAROK_ATTACK,
            Sfx.DAGGANOTH_PLATE_BODY, Sfx.VANSTROM_LAUGHS, Effect.WRETCHED_STRENGTH,
        ),
        GUTHAN(
            "Lil' Guthan", Npcs.GUTHAN_THE_INFESTED, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 7, 115, 12, 1, 2080, 2063, Sfx.GUTHAN_ATTACK,
            Sfx.GUTHAN_BREASTPLATE, Sfx.ZOMBIE_MOAN, Effect.INFESTATION,
        ),
        KARIL(
            "Lil' Karil", Npcs.KARIL_THE_TAINTED, StyleType.RANGED, FamiliarSkillFocus.RANGED, 7, 98, 10, 8, 2075, 424, 2695, Sfx.KARIL_SPIKEBODY,
            Sfx.SKELETONS_HISS, Effect.DRAIN, drains = Skills.RANGED, projectile = 27, projectileType = ProjectileType.BOLT,
        ),
        TORAG(
            "Lil' Torag", Npcs.TORAG_THE_CORRUPTED, StyleType.CRUSH, FamiliarSkillFocus.DEFENCE, 7, 115, 12, 1, 2068, 2063, Sfx.TORAG_ATTACK,
            Sfx.TORAG_BREASTPLATE, Sfx.GHOST_ATTACK2, Effect.DRAIN, drains = Skills.DEFENCE,
        ),
        VERAC(
            "Lil' Verac", Npcs.VERAC_THE_DEFILED, StyleType.STAB, FamiliarSkillFocus.ATTACK, 7, 115, 12, 1, 2062, 2063, Sfx.VERAC_ATTACK,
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

        val maxHit: Int by lazy { scaled(agreedMaxHit, STEEL_MAX_HIT, steelTitan.maxHit) }

        /** The follower npc; the Upgraded copy (a bound trinket) is another npc id and fights as well. */
        val variant: Pets.Variant? get() = Pets.variants.firstOrNull { it.classic && it.name == petName }

        companion object {
            private val BY_NAME = values().associateBy { it.petName }

            fun named(name: String?): Brother? = BY_NAME[name]

            /** The brother npc [npcId] is, his carrying (Upgraded) copy too. */
            fun of(npcId: Int): Brother? = named(Pets.variantOfNpc(npcId)?.takeIf { it.classic }?.name)
        }
    }

    /** The brother npc [npcId] is as a fighter, carrying or not; null for every other npc. */
    fun fighter(npcId: Int): Brother? = Brother.of(npcId)

    fun canFight(npcId: Int): Boolean = fighter(npcId) != null

    fun combatLevel(npcId: Int): Int? = fighter(npcId)?.combatLevel

    /** The step sound of [variant], or null when it is no Barrows brother. */
    fun stepSound(variant: Pets.Variant): Int? = Brother.named(variant.name)?.stepSound

    /** Its damage and kills are its owner's, as for a familiar. */
    fun onSpawn(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(player)
        npc.setCombatLevel(brother.combatLevel)
        if (player.attr[SPECIAL_AT] == null) player.attr[SPECIAL_AT] = player.world.currentCycle + SPECIAL_CYCLES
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

    /** In a fight: no picking up, dismissing or rebinding (a pet almost defeated would be safe and whole again a minute later). */
    fun inFight(pet: Npc): Boolean = canFight(pet.id) && !pet.isDead() && !idle(pet)

    /** Says so and returns true when [pet] can't be put away now. */
    fun refusePutAway(
        player: Player,
        pet: Npc,
    ): Boolean {
        val brother = fighter(pet.id) ?: return false
        if (!inFight(pet)) return false
        player.message("${brother.petName} is in the middle of a fight!")
        return true
    }

    /**
     * What a pet may fight, as a familiar: another player, a monster, a private npc of its owner's, and another player's follower where
     * that player himself may be fought. Never its owner or his follower, never somebody else's private npc.
     */
    fun validTarget(
        player: Player,
        target: Pawn,
    ): Boolean =
        when (target) {
            is Player -> target !== player
            is Npc -> {
                val owner = target.owner
                when {
                    owner == null -> true
                    owner === player -> !target.publicOwner
                    else -> target.publicOwner && AreaState.canPlayersFight(player, owner)
                }
            }
            else -> false
        }

    /** Whether [attacker] - a player, or a follower fighting for one - may attack brother [pet]: only where the owners may fight. */
    fun mayBeAttackedBy(
        pet: Npc,
        attacker: Player,
    ): Boolean {
        val owner = pet.owner ?: return false
        return owner !== attacker && AreaState.canPlayersFight(attacker, owner)
    }

    /** Whether [player]'s pet may fight [target] here, for the order and for every single attack. */
    fun mayFight(
        player: Player,
        pet: Npc,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        val refusal =
            when {
                !validTarget(player, target) -> "Your pet can't attack that target."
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
            if (!silent) player.message("Your pet can't fight.")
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
        if (fights && fresh) {
            Brother.of(pet.id)?.let { BarrowsPetTalk.shout(pet, it, if (target is Player) BarrowsPetTalk.Moment.FIGHTS_PLAYER else BarrowsPetTalk.Moment.FIGHTS) }
        }
        return fights
    }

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
        if (target === current || !validTarget(player, target)) return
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

    /** The highest hit of [brother] now: Dharok's special adds up to [SPECIAL_DHAROK_EXTRA] as his hitpoints run out. */
    fun maxHit(
        pet: Npc,
        brother: Brother,
        special: Boolean,
    ): Int {
        if (!special || brother != Brother.DHAROK) return brother.maxHit
        val max = pet.getMaximumLifepoints()
        val missing = if (max <= 0) 0 else (max - pet.getCurrentLifepoints()).coerceIn(0, max)
        return brother.maxHit + if (max <= 0) 0 else (SPECIAL_DHAROK_EXTRA * missing + max / 2) / max
    }

    /** The rolled damage of a hit that lands, 0..[maxHit]; a special that lands always hurts. */
    fun roll(
        pet: Npc,
        brother: Brother,
        special: Boolean = false,
    ): Int {
        val low = if (brother.effect == Effect.WRETCHED_STRENGTH) dharokMinHit(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) else 0
        val high = maxHit(pet, brother, special)
        return pet.world.random(minOf(if (special) maxOf(low, 1) else low, high)..high)
    }

    // ---- the special move -------------------------------------------------------------------------------------------

    /** The cycle the next special move is ready; the player's, so putting the pet away and out again does not refill it. */
    private val SPECIAL_AT = AttributeKey<Int>()

    /** The special-move points of the Follower Details bar, 0..[Familiar.MAX_SPECIAL_POINTS]: full when the next special is ready. */
    fun specialPoints(player: Player): Int {
        val left = ((player.attr[SPECIAL_AT] ?: return 0) - player.world.currentCycle).coerceIn(0, SPECIAL_CYCLES)
        return (SPECIAL_CYCLES - left) * Familiar.MAX_SPECIAL_POINTS / SPECIAL_CYCLES
    }

    /** Whether [brother]'s next attack is his special: it is ready, and (Guthan) there is somebody to heal. */
    fun specialDue(
        owner: Player,
        pet: Npc,
        brother: Brother,
    ): Boolean {
        val at = owner.attr[SPECIAL_AT] ?: return false
        if (owner.world.currentCycle < at) return false
        return brother != Brother.GUTHAN || pet.getCurrentLifepoints() < pet.getMaximumLifepoints() ||
            owner.getCurrentLifepoints() < owner.getMaximumLifepoints()
    }

    /** What the special does besides its damage, when it lands. */
    fun applySpecial(
        owner: Player,
        pet: Npc,
        target: Pawn,
        brother: Brother,
    ) {
        when (brother) {
            Brother.GUTHAN -> {
                pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), pet.getCurrentLifepoints() + SPECIAL_SELF_HEAL))
                pet.graphic(GUTHAN_GRAPHIC)
                if (!owner.isDead() && owner.getCurrentLifepoints() < owner.getMaximumLifepoints()) {
                    owner.heal(SPECIAL_OWNER_HEAL)
                    owner.graphic(GUTHAN_GRAPHIC)
                }
            }
            Brother.AHRIM, Brother.KARIL, Brother.TORAG -> {
                // To at most [SPECIAL_DRAIN] below the target's own level: a fight never drains it further and further.
                val floor = SpecialAttackSupport.baseLevel(target, brother.drains) - SPECIAL_DRAIN
                SpecialAttackSupport.drain(target, brother.drains, minOf(SPECIAL_DRAIN, SpecialAttackSupport.currentLevel(target, brother.drains) - floor))
                if (brother == Brother.TORAG && target is Player) {
                    target.runEnergy = (target.runEnergy - SPECIAL_RUN_ENERGY).coerceAtLeast(0.0)
                    target.sendRunEnergy(target.runEnergy.toInt())
                }
                drainGraphic(owner, target, brother)
            }
            Brother.DHAROK, Brother.VERAC -> {}
        }
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.SPECIAL)
    }

    private fun drainGraphic(
        owner: Player,
        target: Pawn,
        brother: Brother,
    ) {
        when (brother) {
            Brother.TORAG -> target.graphic(TORAG_GRAPHIC)
            Brother.KARIL -> target.graphic(KARIL_GRAPHIC, HEAD_HEIGHT)
            else -> {
                target.graphic(AHRIM_GRAPHIC, HEAD_HEIGHT)
                FamiliarAudio.play(owner, Sfx.AHRIMS_AURA, at = target.tile)
            }
        }
    }

    private fun effectChance(brother: Brother): Int =
        if (brother == Brother.AHRIM) BarrowsSetEffects.AHRIM_CHANCE_PERCENT else BarrowsSetEffects.SET_EFFECT_CHANCE_PERCENT

    // ---- Ahrim's ice ------------------------------------------------------------------------------------------------

    /**
     * Lil' Ahrim's ice (owner 2026-12-26: "laat ahrims pet ook om de zoveel momenten ice barrage casten en ice blitz puur random"): one
     * in [ICE_CHANCE] of his casts, by pure chance, is an Ice Blitz or an Ice Barrage instead of Fire Surge - as often the one as the
     * other. Animation and graphics are the spell's own ([CombatSpell]), the sounds too ([SpellSounds]).
     * Weakened on purpose (owner, the same evening: "generfd", then "de freeze nerfen naar 5 seconden"): one target, his ordinary damage
     * (14 at most; the real spells 26 and 30) and a freeze of [ICE_FREEZE_TICKS] that never adds to another freeze and never stands in
     * the way of one (Pawn.petFreeze; the real spells hold 24 and 32 ticks).
     */
    const val ICE_CHANCE = 8

    /** 8 ticks = 4.8 seconds. */
    const val ICE_FREEZE_TICKS = 8
    val ICE_SPELLS = listOf(CombatSpell.ICE_BLITZ, CombatSpell.ICE_BARRAGE)

    /** The ice spell of this cast, null = [brother]'s ordinary attack. */
    fun iceSpell(
        world: World,
        brother: Brother,
    ): CombatSpell? =
        if (brother != Brother.AHRIM || world.random(ICE_CHANCE - 1) != 0) null else ICE_SPELLS[world.random(ICE_SPELLS.size - 1)]

    /** An ice cast that hits: its graphic and sound on [target], and the short freeze when nothing else holds it. */
    fun iceLands(
        owner: Player,
        target: Pawn,
        spell: CombatSpell,
    ) {
        spell.impactGfx?.let { target.graphic(it) }
        SpellSounds.of(spell)?.let { FamiliarAudio.play(owner, it.impact, at = target.tile) }
        if (!target.isDead() && target.petFreeze(ICE_FREEZE_TICKS, owner) && target is Player) {
            // Client Timers & Buffs: the freeze box shows this spell.
            target.attr[gg.rsmod.plugins.content.mechanics.hud.BuffTimers.FREEZE_SPELL] = spell.uniqueId
        }
    }

    private fun attack(
        pet: Npc,
        owner: Player,
        target: Pawn,
        brother: Brother,
    ) {
        val ice = iceSpell(pet.world, brother)
        val animation = ice?.castAnimation?.first() ?: brother.attackAnimation
        val attackSound = ice?.let { SpellSounds.of(it)?.cast } ?: brother.attackSound
        val projectile = ice?.projectile ?: brother.projectile
        pet.prepareAttack(brother.combatClass, brother.style, if (brother.combatClass == CombatClass.MELEE) WeaponStyle.CONTROLLED else WeaponStyle.ACCURATE)
        pet.animate(animation, priority = true)
        if (ice != null) {
            ice.castGfx?.let { pet.graphic(it.id, petHeight(it.height)) }
        } else if (brother.graphic >= 0) {
            pet.graphic(brother.graphic, petHeight(brother.graphicHeight))
        }
        // One source per sound: an animation with its own audible frame sound is already heard by everyone near it.
        if (!NpcCombatAudio.hasAudibleFrameSounds(pet, animation)) FamiliarAudio.play(owner, attackSound, at = pet.tile)
        if (brother.combatClass == CombatClass.MELEE) target.animate(CombatConfigs.getBlockAnimation(target), priority = false)

        var delay = 1
        if (brother.projectileType != null) {
            // The owner 2026-12-26: "de pijl van ahrims pet wordt te hoog afgevuurd", Karil's too - a man's height, for a small pet.
            val type = brother.projectileType
            // Ice Blitz has no projectile of its own.
            if (projectile >= 0) {
                pet.world.spawn(
                    pet.createProjectile(
                        target, projectile, startHeight = petHeight(type.startHeight), endHeight = type.endHeight, angle = type.angle,
                        steepness = type.steepness, delay = type.delay, lifespan = type.delay + Combat.getProjectileLifespan(pet, target.tile, type),
                    ),
                )
            }
            delay = MagicCombatStrategy.getHitDelay(pet.getCentreTile(), target.getCentreTile())
        }
        if (BarrowsPetTalk.hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints())) BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.WEAK)
        val special = specialDue(owner, pet, brother)
        // Verac's special goes through defence and prayer alike; nobody else gets past Protect from / Deflect Summoning.
        val blocked = FamiliarCombat.blockedBySummoningProtection(target)
        // Verac "Defiler": 25% of his attacks ignore the target's defence.
        val defiled = brother.effect == Effect.DEFILER && BarrowsSetEffects.rolls(pet.world, effectChance(brother))
        val lands = (special && brother == Brother.VERAC) ||
            (!blocked && (defiled || brother.formula.getAccuracy(pet, target) >= pet.world.randomDouble()))
        val damage = if (lands) roll(pet, brother, special) else 0
        // A special that misses stays ready.
        val specialLands = special && damage > 0
        if (specialLands) owner.attr[SPECIAL_AT] = owner.world.currentCycle + SPECIAL_CYCLES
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
                        if (ice != null) {
                            iceLands(owner, target, ice)
                        } else {
                            if (brother.impactGraphic >= 0) target.graphic(brother.impactGraphic, IMPACT_HEIGHT)
                            if (brother.impactSound >= 0) FamiliarAudio.play(owner, brother.impactSound, at = target.tile)
                        }
                        FamiliarCombat.creditExperience(owner, brother.focus, dealt)
                        if (specialLands) applySpecial(owner, pet, target, brother) else applyEffect(owner, pet, target, brother, dealt)
                    }
                    BarrowsPetMoments.petHit(owner, pet, brother, target, dealt)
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
            drainGraphic(owner, target, brother)
        }
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
    }

    const val GUTHAN_GRAPHIC = 398
    const val TORAG_GRAPHIC = 399
    const val AHRIM_GRAPHIC = 400
    const val KARIL_GRAPHIC = 401
    private const val HEAD_HEIGHT = 96
    private const val IMPACT_HEIGHT = 32

    /** Once per cycle with [pet] out: what he notices about his owner ([BarrowsPetMoments]), and brothers who meet. */
    fun tick(
        player: Player,
        pet: Npc,
    ) {
        Brother.of(pet.id)?.let {
            BarrowsPetMoments.tick(player, pet, it)
            BarrowsPetTalk.meet(player, pet, it)
        }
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
        BarrowsPetTalk.shout(npc, brother, BarrowsPetTalk.Moment.DEFEATED)
        // Owner 2026-12-26: what a defeated pet carries falls where he fell, as a familiar's does.
        if (Pets.isUpgradedNpc(npc.id)) BeastOfBurden.dropAtFamiliar(owner, npc.tile, brother.petName)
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
