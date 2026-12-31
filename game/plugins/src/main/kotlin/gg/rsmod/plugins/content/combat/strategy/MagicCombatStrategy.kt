package gg.rsmod.plugins.content.combat.strategy

import gg.rsmod.plugins.content.combat.frameSoundToBystanders
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.MIASMIC_IMMUNITY_TIMER
import gg.rsmod.game.model.timer.MIASMIC_TIMER
import gg.rsmod.game.model.timer.TELEBLOCK_TIMER
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.freeze.FreezeWarning
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatXpRates
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.magic.SpellEffect
import gg.rsmod.plugins.content.combat.strategy.magic.StatDrainRule
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import kotlin.math.floor

/**
 * @author Tom <rspsmods@gmail.com>
 *
 * Ancient Magicks / curse-spell extension (2026-09-10): multi-target Burst/Barrage casting in
 * multi-way areas, secondary [SpellEffect]s (freeze, poison, blood heal, shadow drain, miasmic
 * slowdown, stat drains, teleblock) and weapon-locked spells (Iban Blast, Magic Dart, Miasmic).
 * Mechanics sourced from the 2009scape spell handlers and the 2011 RuneScape Wiki.
 */
object MagicCombatStrategy : CombatStrategy {
    /** OSRS Wiki Smoke spells: "a 1/8 chance on hit" to poison. */
    const val SMOKE_POISON_CHANCE = 8

    /** Undead npc names Crumble Undead may be cast on (2011 wiki: skeletons, zombies, ghosts, shades and their variants). */
    override fun getAttackRange(pawn: Pawn): Int =
        if (pawn is Player && gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.isSalamander(pawn.getEquipment(EquipmentType.WEAPON)?.id)) {
            1
        } else {
            10
        }

    override fun canAttack(
        pawn: Pawn,
        target: Pawn,
    ): Boolean {
        if (pawn is Player) {
            if (gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.isSalamander(pawn.getEquipment(EquipmentType.WEAPON)?.id)) {
                return RangedCombatStrategy.canAttack(pawn, target)
            }
            val spell = pawn.attr[Combat.CASTING_SPELL]!!
            // FOTOTOOL4-2512: a photo bot casts what its director chose - no level, runes, staff or spellbook needed, also again and
            // again on the same target (PhotoStudio.spellFor already left out a spell that cannot work on this target).
            if (gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.ownerOf(pawn) != null) return true
            if (!gg.rsmod.plugins.content.areas.wilderness.GodSpellTraining.canCast(pawn, target, spell)) {
                return failCast(pawn)
            }
            // Audit S-02: the spell must belong to the active spellbook (a modified client cast Ancient spells from the standard
            // book through spell-on-player/npc). Only autocast used to check this.
            if (!pawn.hasSpellbook(gg.rsmod.plugins.content.combat.magic.Autocast.bookOf(spell))) {
                pawn.message("You can't cast that spell from your current spellbook.")
                return failCast(pawn)
            }
            // The one validation every combat cast passes - manual cast and autocast alike (shared engine). A failed check never
            // touches the saved autocast choice (OSRS: it stays selected without level/runes); it only drops a pending manual cast,
            // so the next plain attack cannot fire a stale spell. The weapon check covers the god spells too (AutocastWeapons).
            val required = gg.rsmod.plugins.content.combat.magic.AutocastWeapons.requiredWeapons(spell)
            if (required.isNotEmpty()) {
                val weapon = pawn.getEquipment(EquipmentType.WEAPON)
                if (weapon == null || gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(weapon.id) !in required) {
                    pawn.message(gg.rsmod.plugins.content.combat.magic.AutocastWeapons.requiredWeaponMessage(spell))
                    return failCast(pawn)
                }
            }
            if (spell == CombatSpell.CRUMBLE_UNDEAD && !isUndead(target)) {
                pawn.message("This spell only affects skeletons, zombies, ghosts and shades.")
                return failCast(pawn)
            }
            if (spell.effect == SpellEffect.Teleblock) {
                if (target !is Player) {
                    pawn.message("You can only cast this spell on other players.")
                    return failCast(pawn)
                }
                if (target.timers.has(TELEBLOCK_TIMER)) {
                    pawn.message("This player is already affected by this spell.")
                    return failCast(pawn)
                }
            }
            // N74 (owner 10-16): a bind on a target that is still held, or in its immunity after a freeze, is refused before the
            // cast - no animation, no runes, no XP.
            if (spell in BIND_SPELLS) {
                bindRefusal(target)?.let {
                    pawn.message(it)
                    return failCast(pawn)
                }
            }
            // OSRS Wiki Confuse/Weaken/Curse/Enfeeble: "The spell can only be cast if the opponent's stats haven't already been
            // lowered". Without this a drain curse recast every 5 ticks on a drained target (runes used, no effect). Message: Void
            // DrainSpells ("lowered" for Confuse and Weaken, "weakened" for the rest).
            val drain = spell.effect as? SpellEffect.StatDrain
            if (drain != null && !StatDrainRule.mayCast(target, spell)) {
                val skill = Skills.getSkillName(pawn.world, drain.skill).lowercase()
                val verb = if (spell == CombatSpell.CONFUSE || spell == CombatSpell.WEAKEN) "lowered" else "weakened"
                pawn.message("Your foe's $skill has already been $verb.")
                return failCast(pawn)
            }
            val requirements = MagicSpells.getMetadata(spell.uniqueId)
            if (requirements != null && !MagicSpells.canCast(pawn, requirements.lvl, requirements.runes, spellId = spell.uniqueId)) {
                return failCast(pawn)
            }
        }
        return true
    }

    /** The standard-book binds (Ancient ice spells still deal damage on a frozen target, so they are cast). */
    val BIND_SPELLS = setOf(CombatSpell.BIND, CombatSpell.SNARE, CombatSpell.ENTANGLE)

    /** OSRS Wiki Snare: the refusal text for a bind on [target], or null when the bind can land. */
    fun bindRefusal(target: Pawn): String? =
        when {
            // A bind replaces a pet's short freeze (Pawn.petFreeze).
            target.timers.has(gg.rsmod.game.model.timer.FROZEN_TIMER) && !target.petFrozen() -> "Your target is already held by a magical force."
            target.timers.has(gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER) -> "The target is currently immune to that spell."
            else -> null
        }

    /**
     * N39: our world is always Deadman, and OSRS Deadman halves Tele Block since Autumn 2018 - "Teleblock will now last for
     * 150 seconds, or for 75 seconds with Protect from Magic active" (Update:Deadman Autumn Finals and Winter Season; RuneLite
     * TimersPlugin DEADMAN_HALF_TELEBLOCK). Main game 500 / 250 ticks (Darkan CombatSpell.kt:326-332).
     */
    const val DEADMAN_TELEBLOCK_TICKS = 250

    /** OSRS Wiki Tele Block, 2 March 2017: "Failing a Tele Block will now give 84 experience, while a successful cast now gives 95". */
    fun effectSpellXp(
        spell: CombatSpell,
        landed: Boolean,
    ): Double = if (spell.effect == SpellEffect.Teleblock) (if (landed) 95.0 else 84.0) else spell.experience

    fun teleblockTicks(protectedFromMagic: Boolean): Int = if (protectedFromMagic) DEADMAN_TELEBLOCK_TICKS / 2 else DEADMAN_TELEBLOCK_TICKS

    /**
     * N96: the OSRS game message on the target (RuneLite TimersPlugin TELEBLOCK_PATTERN, from the live game text, colour 4f006f):
     * "A Tele Block spell has been cast on you by <name>. It will expire in 2 minutes, 30 seconds."
     */
    fun teleblockMessage(
        caster: String,
        ticks: Int,
    ): String {
        val seconds = ticks * 3 / 5
        val minutes = seconds / 60
        val rest = seconds % 60
        val parts = mutableListOf<String>()
        if (minutes > 0) parts += "$minutes minute${if (minutes == 1) "" else "s"}"
        if (rest > 0 || minutes == 0) parts += "$rest second${if (rest == 1) "" else "s"}"
        return "<col=4f006f>A Tele Block spell has been cast on you by $caster. It will expire in ${parts.joinToString(", ")}.</col>"
    }

    /** Splash spotanim shown when a spell misses. */
    const val SPLASH_GFX = 85

    /**
     * N27 / N55 / N73 / N75: the single graphic a cast shows on its target when it arrives - the spell's own impact on a hit, only
     * the splash on a miss. The impact used to go out with the projectile before the accuracy roll, so a landed effect spell
     * (Tele Block, binds) showed it twice and every miss showed impact AND splash (OSRS: one impact, or just the splash).
     */
    internal fun arrivalGraphic(
        spell: CombatSpell,
        landHit: Boolean,
        delay: Int,
        rotation: Int,
    ): Graphic? =
        when {
            landHit -> spell.impactGfx?.let { Graphic(it.id, it.height, delay, rotation) }
            spell.impactGfx != null || !spell.damaging -> Graphic(SPLASH_GFX, 96, delay)
            else -> null
        }

    /** A cast that cannot fire: a pending manual cast is dropped; an autocast spell is re-resolved by the combat loop next time. */
    private fun failCast(pawn: Player): Boolean {
        if (pawn.attr[gg.rsmod.plugins.content.combat.magic.Autocast.AUTO_CAST] != true) {
            pawn.attr.remove(Combat.CASTING_SPELL)
        }
        return false
    }

    fun isUndead(target: Pawn): Boolean = gg.rsmod.plugins.content.combat.formula.TargetModifiers.isUndead(target)

    fun convertToRotation(value: Int): Int {
        return when (value) {
            0 -> 1
            1 -> 0
            2 -> 7
            3 -> 2
            4 -> 6
            5 -> 3
            6 -> 4
            7 -> 5
            else -> throw IllegalArgumentException("Invalid value for direction: $value")
        }
    }

    fun combinedDirection(
        attackDirection: Direction,
        targetDirection: Direction,
    ): Int {
        val lookupTable =
            arrayOf(
                intArrayOf(1, 2, 4, 0, 7, 3, 5, 6), // Player Facing NORTH_WEST
                intArrayOf(0, 1, 2, 3, 4, 5, 6, 7), // Player Facing NORTH
                intArrayOf(3, 0, 1, 5, 2, 6, 7, 4), // Player Facing NORTH_EAST
                intArrayOf(2, 4, 7, 1, 6, 0, 3, 5), // Player Facing WEST
                intArrayOf(5, 3, 0, 6, 1, 7, 4, 2), // Player Facing EAST
                intArrayOf(4, 7, 6, 2, 5, 1, 0, 3), // Player Facing SOUTH_WEST
                intArrayOf(7, 6, 5, 4, 3, 2, 1, 0), // Player Facing SOUTH
                intArrayOf(6, 5, 3, 7, 0, 4, 2, 1), // Player Facing SOUTH_EAST
            )
        return lookupTable[targetDirection.orientationValue][attackDirection.orientationValue]
    }

    /**
     * The cast sequence comes from the spell definition alone: [CombatSpell.castAnimation] holds the without-staff and the staff
     * variant (and an optional npc one). Darkan `CombatSpell.kt` `getCastAnim` (:491-506) and RuneLite gameval `AnimationID`
     * (HUMAN_CASTENTANGLE 710 / HUMAN_CASTENTANGLE_STAFF 1161, HUMAN_CAST_SURGE 7855) do the same: the spell picks its animation,
     * the weapon only picks the staff variant.
     *
     * Owner bug 031354 (2026-10-04, answer 2026-10-06: "the cast (hands/animation) looks wrong" on Entangle and Fire Surge,
     * cast with a Harmonised nightmare staff): a weapon-wide override used to force HUMAN_CAST_SURGE onto EVERY spell cast with
     * that staff, so Entangle / Bind / Snare / strikes played the Surge animation. Removed; the staff is a STAFF (weapon_type 1)
     * and casts each spell's own staff variant, so Surges still play OSRS 7855.
     */
    internal fun castAnimation(
        spell: CombatSpell,
        isNpc: Boolean,
        wieldsStaff: Boolean,
    ): Int =
        when {
            isNpc -> spell.castAnimation.getOrNull(2) ?: spell.castAnimation[0]
            wieldsStaff -> spell.castAnimation[1]
            else -> spell.castAnimation[0]
        }

    override fun attack(
        pawn: Pawn,
        target: Pawn,
    ) {
        // Salamander style 3 is exposed as MAGIC by the weapon-style table, but Void runs all
        // salamander attacks through the ranged combat preparation. Reuse that complete path so
        // the style gets its hit, tar consumption, gfx and MAGIC XP instead of returning below
        // merely because no spell is being cast.
        if (pawn is Player && gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.isSalamander(pawn.getEquipment(EquipmentType.WEAPON)?.id)) {
            RangedCombatStrategy.attack(pawn, target)
            return
        }

        val spell = pawn.attr[Combat.CASTING_SPELL] ?: return
        pawn.attr[Combat.SPELL_OF_THIS_ATTACK] = spell
        pawn.stopMovement()
        spell.castGfx?.let { gfx -> pawn.graphic(gfx) }
        val animation =
            castAnimation(spell, isNpc = pawn is Npc, wieldsStaff = pawn is Player && pawn.hasWeaponType(WeaponType.STAFF, WeaponType.BLADED_STAFF))
        pawn.animate(animation)

        if (pawn is Player) {
            // The cast cue goes to the caster and, as an area sound, to the players around him (before: only the caster heard it).
            val cast = gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds.of(spell)?.cast?.takeIf { it > 0 }
            if (cast != null) {
                pawn.playSound(cast)
                pawn.soundToBystanders(cast)
            } else {
                pawn.frameSoundToBystanders(animation)
            }
            MagicSpells
                .getMetadata(spell.uniqueId)
                ?.let { requirement -> MagicSpells.removeRunes(pawn, requirement.runes, spellId = spell.uniqueId) }
            gg.rsmod.plugins.content.areas.wilderness.GodSpellTraining.cast(pawn, target, spell)
            // Charged tomes use one charge per qualifying combat cast (Tomes).
            gg.rsmod.plugins.content.items.osrs.Tomes.afterCast(pawn, spell)
            // Blue moon armour Frostweaver: a chance for an instant spear melee attack after a bind or ice spell (MoonSets).
            gg.rsmod.plugins.content.items.osrs.MoonSets.frostweaver(pawn, target, spell)
        }

        val targets = collectTargets(pawn, target, spell)
        targets.forEach { victim -> castOn(pawn, victim, spell, primary = victim === target) }

        // A spell cast directly on a target (not the selected autocast) is a single cast, as in OSRS: the caster
        // stops afterwards. Non-damaging spells (binds, curses, Teleblock) never reach postDamage, so without this
        // the spell stayed in CASTING_SPELL and repeated every attack cycle like an autocast (owner 2026-09-18).
        if (pawn is Player && pawn.attr[gg.rsmod.plugins.content.combat.magic.Autocast.AUTO_CAST] != true) {
            pawn.attr.remove(Combat.CASTING_SPELL)
            Combat.reset(pawn, keepFacing = true)
        }
    }

    /**
     * Burst/Barrage use the primary target's multi-way area, including casts from single-way
     * (OSRS Wiki Multicombat area, Trivia). Secondary victims still pass canSplash.
     */
    internal fun collectTargets(
        pawn: Pawn,
        target: Pawn,
        spell: CombatSpell,
    ): List<Pawn> {
        val world = pawn.world
        if (!spell.multiTarget || !target.tile.isMulti(world)) {
            return listOf(target)
        }
        val result = mutableListOf<Pawn>(target)
        for (x in -1..1) {
            for (z in -1..1) {
                val tile = target.tile.transform(x, z)
                val chunk = world.chunks.get(tile, createIfNeeded = false) ?: continue
                val candidates =
                    if (target is Player) {
                        chunk.getEntities<Player>(tile, EntityType.PLAYER, EntityType.CLIENT)
                    } else {
                        chunk.getEntities<Npc>(tile, EntityType.NPC)
                    }
                candidates.forEach { other ->
                    if (other !== target && other !== pawn && other !in result && gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.canSplash(pawn, other)) {
                        result.add(other)
                    }
                }
            }
        }
        // PROJECT48 S46 Sigil of Onslaught: Ancient Magicks hit 11 instead of 9 targets.
        val cap = (pawn as? Player)?.let { gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.onslaughtCap(it, target, 9) } ?: 9
        return result.take(cap)
    }

    private fun castOn(
        pawn: Pawn,
        target: Pawn,
        spell: CombatSpell,
        primary: Boolean,
    ) {
        val world = pawn.world
        val attackDirection = Direction.calculateAttackDirection(target.tile, pawn.tile)
        val targetDirection = target.faceDirection
        val impactDirection: Int = combinedDirection(attackDirection, targetDirection)
        val impactGfxRotation: Int = convertToRotation(impactDirection)

        // PvP run 2026-10-03 (conform combat "hit delay"): the spells without a projectile (Blood/Shadow/Smoke bursts and barrages,
        // Ice Blitz, Miasmic) had a fixed delay of 2 at every distance; OSRS Wiki "Hit delay": every spell, barrages included, uses
        // 1 + floor((1 + Distance) / 3).
        val hitDelay = getHitDelay(pawn, target)
        val arrivalDelay: Int
        if (spell.projectile > -1) {
            val projectile = pawn.createProjectile(target, gfx = spell.projectile, type = ProjectileType.MAGIC)
            world.spawn(projectile)
            if (spell.secondProjectile > -1) {
                world.spawn(pawn.createProjectile(target, gfx = spell.secondProjectile, type = ProjectileType.MAGIC))
            }
            if (spell.thirdProjectile > -1) {
                world.spawn(pawn.createProjectile(target, gfx = spell.thirdProjectile, type = ProjectileType.MAGIC))
            }
            arrivalDelay = projectile.lifespan
        } else {
            arrivalDelay = hitDelay * 30
        }

        // CONSTRUCTION-3112: a spell on the games room's elemental balance shifts it instead of hitting it.
        if (pawn is Player && target is Npc && gg.rsmod.plugins.content.areas.poh.PohGames.cast(pawn, target, spell, hitDelay)) return

        val formula = MagicCombatFormula
        val accuracy = formula.getAccuracy(pawn, target)
        // Confliction gauntlets: after a miss the next cast of this spell on the same primary target rolls accuracy twice; never for
        // secondary targets or ice spells against players (ConflictionGauntlets).
        val iceAgainstPlayer = target is Player && spell in setOf(CombatSpell.ICE_RUSH, CombatSpell.ICE_BURST, CombatSpell.ICE_BLITZ, CombatSpell.ICE_BARRAGE)
        val landHit =
            if (primary && pawn is Player &&
                gg.rsmod.plugins.content.areas.wilderness.bosses.ArtioCombat.firstFreezeLands(pawn, target, spell.effect is SpellEffect.Freeze)
            ) {
                // N522 ronde 2 (Wiki Artio): her first freeze always lands with Magic accuracy above 0.
                true
            } else if (pawn is Player) {
                gg.rsmod.plugins.content.items.osrs.ConflictionGauntlets.roll(pawn, target, spell.uniqueId, accuracy, primary && !iceAgainstPlayer) { world.randomDouble() }
            } else {
                accuracy >= world.randomDouble()
            }

        arrivalGraphic(spell, landHit, arrivalDelay, impactGfxRotation)?.let { target.graphic(it) }

        // Impact (or splash) sound when the spell arrives, heard by the caster and a player target.
        val impactSound = if (landHit) gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds.of(spell)?.impact else gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds.SPLASH
        if (impactSound != null && impactSound > 0) {
            (pawn as? Player)?.playSound(impactSound, delay = hitDelay * 30)
            (target as? Player)?.playSound(impactSound, delay = hitDelay * 30)
        }

        if (!spell.damaging) {
            // Effect-only spell: no damage hit is shown; the effect lands on a successful roll,
            // otherwise the target only shows the splash graphic. No hitsplat ever registers, so
            // the Deadman skull is granted here, at the cast that actually fired (OSRS: casting
            // any spell on a player who did not attack you first skulls).
            if (pawn is Player && target is Player) {
                gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.onEffectSpellCast(pawn, target)
            }
            if (landHit) {
                world.queue {
                    wait(hitDelay)
                    if (target.isDead() || (target is Player && !target.isOnline) || (pawn is Player && !pawn.isOnline)) return@queue
                    applyEffect(pawn, target, spell, 0)
                }
            } else {
                if (pawn is Player) pawn.message("The spell has no effect.")
            }
            // OSRS: a splashed spell still gives its base experience (splash training), so the cast XP does not depend on landHit.
            if (pawn is Player) {
                pawn.addXp(Skills.MAGIC, effectSpellXp(spell, landHit), checkBrawlingGloves = true)
            }
            return
        }

        // Amulet of the damned with Ahrim's set: "spells have a 25% chance dealing 30% additional damage" (ADAPTED: on the max hit).
        val maxHit =
            formula.getMaxHit(pawn, target).let { max ->
                if (pawn is Player) kotlin.math.floor(max * gg.rsmod.plugins.content.items.osrs.AmuletOfTheDamned.ahrimDamageMultiplier(pawn)) else max
            }
        // RUNELITE-PLUGINS-12/59: a burst/barrage splash on a bystander is not a new PvP Performance Tracker fight.
        if (!primary && pawn is Player && target is Player) gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.secondary(pawn)
        val pawnHit =
            pawn.dealHit(
                target = target,
                maxHit = maxHit,
                landHit = landHit,
                delay = hitDelay,
                hitType = HitType.MAGIC,
                sourceSpellId = spell.uniqueId,
            )
        val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
        // Twinflame staff: elemental bolts, blasts and waves fire a second spell one tick later for 40 % of the first hit (TwinflameStaff).
        if (pawn is Player && primary && landHit && gg.rsmod.plugins.content.items.osrs.TwinflameStaff.doubleHit(pawn, spell)) {
            pawnHit.hit.addAction {
                val second = gg.rsmod.plugins.content.items.osrs.TwinflameStaff.secondDamage(pawnHit.hit.hitmarks.sumOf { it.damage })
                if (second > 0 && !target.isDead()) {
                    gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.shareOfDealtHit {
                        target.hit(damage = second, type = HitType.MAGIC, delay = 1, source = pawn)
                    }
                }
            }
        }
        // N570 Slayer's staff (e): one charge per Magic Dart that hits a task monster (after the max hit above used it).
        if (pawn is Player && primary) gg.rsmod.plugins.content.skills.slayer.SlayersStaffE.afterCast(pawn, target, spell, landHit)
        // Revenant sceptre worn while casting: "1 ether per attack" (once per cast, not per barrage target).
        if (pawn is Player && primary) gg.rsmod.plugins.content.items.osrs.RevenantWeapons.afterAttack(pawn)
        if (landHit) {
            pawnHit.hit.addAction { applyEffect(pawn, target, spell, damage) }
            // Trident of the Swamp: manually cast combat spells also roll its 25 % venom while it holds a charge.
            if (pawn is Player) {
                pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.PoweredStaves.rollVenom(pawn, target) }
                // Toxic staff of the dead: 25 % venom for spells cast while the charged staff is wielded.
                pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.StaffOfTheDead.rollVenom(pawn, target) }
                // Serpentine helm: a chance to envenom on every successful hit, whatever the style (SerpentineHelm).
                pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.SerpentineHelm.rollVenom(pawn, target) }
            }
        }

        if (damage >= 0 && pawn.entityType.isPlayer) {
            addCombatXp(pawn as Player, target, damage, if (primary) spell.experience else 0.0)
        }
    }

    /** Applies the spell's secondary effect once its hit lands. [damage] is in lifepoints (x10). */
    private fun applyEffect(
        pawn: Pawn,
        target: Pawn,
        spell: CombatSpell,
        damage: Int,
    ) {
        if (target.isDead()) return
        when (val effect = spell.effect) {
            is SpellEffect.Freeze -> {
                // Ancient sceptres: freeze duration +10 %, rounded down (AncientSceptres); curse binds are not Ancient Magicks.
                val sceptreBoost = spell in gg.rsmod.plugins.content.items.osrs.AncientSceptres.ICE_SPELLS && gg.rsmod.plugins.content.items.osrs.AncientSceptres.boosted(pawn)
                // Swampbark helm, body and legs: +2 ticks each to standard bind spells (BarkArmour).
                val ticks =
                    gg.rsmod.plugins.content.items.osrs.AncientSceptres.freezeTicks(effect.ticks, sceptreBoost) + gg.rsmod.plugins.content.items.osrs.BarkArmour.bindBonus(pawn, spell)
                val bind = spell in BIND_SPELLS
                val frozen = target.freeze(ticks, pawn, if (bind) FreezeWarning.FADE else FreezeWarning.THAW) {
                    if (!bind && target is Player) target.message("You have been frozen!")
                }
                // Client Timers & Buffs: the freeze box shows this spell (RUNELITE-GELIJK-1212/13).
                if (frozen && target is Player) target.attr[gg.rsmod.plugins.content.mechanics.hud.BuffTimers.FREEZE_SPELL] = spell.uniqueId
                // DIARIES-OSRS Ardougne elite 8: "Cast Ice Barrage on another player within Castle Wars" - a hit that lands.
                if (spell == CombatSpell.ICE_BARRAGE && target is Player && pawn is Player) gg.rsmod.plugins.content.diaries.Diaries.event(pawn, "spell:ice barrage player")
                // DIARIES-OSRS Desert elite 2: "Cast Ice Barrage against a foe in the Desert" - a hit that lands, any target.
                if (spell == CombatSpell.ICE_BARRAGE && pawn is Player) gg.rsmod.plugins.content.diaries.Diaries.event(pawn, "spell:ice barrage")
                if (!frozen && spell == CombatSpell.ICE_BARRAGE) {
                    // Already frozen / immune: barrage shows the frozen-orb graphic instead.
                    target.graphic(Graphic(1677, 96))
                }
            }
            is SpellEffect.Poison -> {
                // OSRS Wiki "Smoke Rush" / "Smoke Barrage": "capable of poisoning a target at a 1/8 chance on hit". Every damaging
                // smoke spell used to poison (combat run 2026-09-29).
                if (damage > 0 && pawn.world.random(SMOKE_POISON_CHANCE - 1) == 0) {
                    // Smoke spells poison at OSRS severity 10 / 20 (22 / 11 with an ancient sceptre) - AncientSceptres, Poison.
                    val sceptres = gg.rsmod.plugins.content.items.osrs.AncientSceptres
                    val smoke = gg.rsmod.plugins.content.items.osrs.ZurielsStaff.smokeSeverity(pawn, sceptres.smokeSeverity(effect.damage, sceptres.boosted(pawn)))
                    // N463 Fumus' Vow: a poison the attack inflicts deals its damage at once.
                    if (Poison.poisonSeverity(target, smoke)) gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.afterPoisonInflicted(pawn, target, smoke)
                    // Smoke quartz: 20 % less healing for 6 seconds on a poisoned target.
                    if (sceptres.quartz(pawn) == gg.rsmod.plugins.content.items.osrs.AncientSceptres.Quartz.SMOKE && Poison.isPoisoned(target)) {
                        target.timers[gg.rsmod.game.model.timer.SMOKE_SCEPTRE_HEAL_REDUCTION_TIMER] = sceptres.SMOKE_HEAL_REDUCTION_TICKS
                    }
                }
            }
            is SpellEffect.BloodHeal -> {
                val sceptres = gg.rsmod.plugins.content.items.osrs.AncientSceptres
                // Bloodbark armour: +2 % of the damage per piece, scaled after the rounded-down quarter (BarkArmour).
                val bark = gg.rsmod.plugins.content.items.osrs.BarkArmour
                // Audit I-08: Zuriel's staff, blood spells heal 50 % more.
                val heal = gg.rsmod.plugins.content.items.osrs.ZurielsStaff.bloodHeal(pawn, bark.bloodHeal(damage, bark.bloodbarkPieces(pawn), sceptres.boosted(pawn)))
                if (heal > 0 && !gg.rsmod.plugins.content.combat.LifeLeech.immune(target)) {
                    when (pawn) {
                        is Player -> pawn.heal(heal, capValue = sceptres.overhealCap(pawn, pawn.getMaximumLifepoints()))
                        is Npc -> pawn.setCurrentLifepoints(minOf(pawn.getCurrentLifepoints() + heal, pawn.getMaximumLifepoints()))
                    }
                }
            }
            is SpellEffect.ShadowDrain -> {
                // OSRS Wiki "Ancient sceptre": Rush/Burst 10 %, Blitz/Barrage 15 % of Attack, +10 % with a sceptre.
                val sceptres = gg.rsmod.plugins.content.items.osrs.AncientSceptres
                val percent = gg.rsmod.plugins.content.items.osrs.ZurielsStaff.shadowDrainPercent(pawn, sceptres.shadowDrainPercent(spell))
                drainSkill(target, Skills.ATTACK, percent, if (sceptres.boosted(pawn)) 1.1 else 1.0)
            }
            is SpellEffect.StatDrain -> drainSkill(target, effect.skill, effect.percent, gg.rsmod.plugins.content.items.osrs.Tomes.drainBoost(pawn, spell))
            is SpellEffect.GodDrain -> gg.rsmod.plugins.content.combat.strategy.magic.GodSpellEffects.apply(target, effect)
            is SpellEffect.Miasmic -> {
                if (!target.timers.has(MIASMIC_IMMUNITY_TIMER)) {
                    target.timers[MIASMIC_TIMER] = effect.ticks
                    target.timers[MIASMIC_IMMUNITY_TIMER] = effect.ticks + 15
                    if (target is Player) target.message("You feel slowed down.")
                }
            }
            is SpellEffect.Teleblock -> {
                if (target is Player && !target.timers.has(TELEBLOCK_TIMER)) {
                    val protectedFromMagic =
                        // Protect from Magic, Deflect Magic or (N463) Dampen Magic: the overhead's protection.
                        target.isProtectedFrom(gg.rsmod.game.model.combat.CombatClass.MAGIC)
                    // With the OSRS 30-second warning (owner A7, TimerExpiry).
                    val ticks = teleblockTicks(protectedFromMagic)
                    gg.rsmod.plugins.content.mechanics.hud.TimerExpiry.teleblock(target, ticks, source = pawn as? Player)
                    val caster = if (pawn is Player) pawn.username else (pawn as? Npc)?.def?.name ?: ""
                    target.message(teleblockMessage(caster, ticks))
                    if (pawn is Player) pawn.message("You have teleblocked ${target.username}.")
                }
            }
            null -> {}
        }
    }

    /**
     * Curse-style drains lower the target's current level by [percent] of its base level, but never
     * below what a previous cast of the same strength already reached (2011 wiki behaviour).
     */
    private fun drainSkill(
        target: Pawn,
        skill: Int,
        percent: Int,
        /** Tome of Water: stat-draining curses are 50 % more effective (drain floored). */
        boost: Double = 1.0,
    ) {
        val base: Int
        val current: Int
        val index: Int
        when (target) {
            is Player -> {
                index = skill
                base = target.skills.getMaxLevel(index)
                current = target.skills.getCurrentLevel(index)
            }
            is Npc -> {
                index = when (skill) {
                    Skills.ATTACK -> NpcSkills.ATTACK
                    Skills.STRENGTH -> NpcSkills.STRENGTH
                    Skills.DEFENCE -> NpcSkills.DEFENCE
                    else -> return
                }
                base = target.stats.getMaxLevel(index)
                current = target.stats.getCurrentLevel(index)
            }
            else -> return
        }
        if (!StatDrainRule.canDrain(base, current, percent, boost)) {
            return
        }
        val amount = StatDrainRule.drainAmount(base, percent, boost)
        val floor = base - amount
        val drain = minOf(amount, current - floor).coerceAtLeast(1)
        val cap = -(base - floor).coerceAtLeast(1)
        when (target) {
            is Player -> target.skills.alterCurrentLevel(index, -drain, capValue = cap)
            is Npc -> target.stats.alterCurrentLevel(index, -drain, capValue = cap)
            else -> {}
        }
    }

    /**
     * OSRS Wiki "Hit delay": MagicDelay = 1 + floor((1 + Distance) / 3), + 1 server offset. Distance is counted in game squares
     * (Chebyshev), as the magic projectile's own flight (Combat.getProjectileLifespan) - it was the rounded-up straight-line
     * distance, so a diagonal cast landed a tick late, after its projectile (combat run 2026-09-29).
     */
    fun getHitDelay(
        start: Tile,
        target: Tile,
    ): Int = hitDelayForDistance(gg.rsmod.plugins.content.combat.Combat.tileDistance(start, target))

    /** Edge to edge between the two footprints, as the wiki measures it. */
    fun getHitDelay(
        pawn: Pawn,
        target: Pawn,
    ): Int = hitDelayForDistance(gg.rsmod.plugins.content.combat.Combat.tileDistance(pawn, target))

    fun hitDelayForDistance(distance: Int): Int = 2 + (1 + distance) / 3

    /**
     * [baseXp]: the spell's cast experience, awarded once per cast (0 for further victims and for magic special attack hits, see
     * [gg.rsmod.plugins.content.combat.specialattack.SpecialAttackXp]); every victim adds its damage experience.
     */
    internal fun addCombatXp(
        player: Player,
        target: Pawn,
        damage: Int,
        baseXp: Double,
    ) {
        // OSRS Wiki "Combat dummy": "no experience will be granted for hitting it".
        if (gg.rsmod.plugins.content.areas.poh.PlayerHouse.isCombatDummy(target)) return
        val modDamage = if (target.entityType.isNpc) target.getCurrentLifepoints().coerceAtMost(damage) else damage
        val multiplier = if (target is Npc) Combat.getNpcXpMultiplier(target) else 1.0
        // Audit C-02: OSRS 2 Magic (1.33 + 1 Defence defensively) and 1.33 Hitpoints per 1:1 damage point.
        val experience = baseXp + (modDamage * CombatXpRates.MAGIC_PER_DAMAGE) * multiplier
        val sharedExperience = baseXp + (modDamage * CombatXpRates.DEFENSIVE_MAGIC_PER_DAMAGE) * multiplier
        val hitpointsExperience = (modDamage * CombatXpRates.HITPOINTS_PER_DAMAGE) * multiplier
        val defenceExperience = (modDamage * CombatXpRates.DEFENSIVE_DEFENCE_PER_DAMAGE) * multiplier
        var bonusRate: Double
        // OSRS Wiki "Autocast": only a defensive autocast splits into Defence; manual casts give the offensive split. (The old check
        // read varp 439, whose low bits are the client spellbook, so every Ancient Magicks cast was counted as defensive.)
        val defensive = gg.rsmod.plugins.content.combat.magic.Autocast.isDefensiveCast(player)
        if (defensive) {
            bonusRate = player.addXp(Skills.MAGIC, sharedExperience, checkBrawlingGloves = true)
            player.addXp(Skills.DEFENCE, defenceExperience * bonusRate)
        } else {
            bonusRate = player.addXp(Skills.MAGIC, experience, checkBrawlingGloves = true)
        }

        player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
    }
}
