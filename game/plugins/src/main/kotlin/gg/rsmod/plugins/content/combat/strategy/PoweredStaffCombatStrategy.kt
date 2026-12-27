package gg.rsmod.plugins.content.combat.strategy

import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatXpRates
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.plugins.content.combat.venom
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.PoweredStaves

/**
 * OSRS-IMPORT powered staff built-in spell (rules and sources in [PoweredStaves]). Accuracy and max hit come from
 * [MagicCombatFormula] (stance bonus and ⌊Magic/3⌋ + offset base), speed 4 from [gg.rsmod.plugins.content.combat.CombatConfigs].
 *
 * Look: the imported OSRS spotanims (batch fxpilot) and the OSRS cast animation HUMAN_CASTWAVE_STAFF 1167 - RuneLite combat-logger:
 * "Wave with staff, Sanguinesti staff, Tridents". Sequence 1167 is the wave-with-staff cast in the 667 cache too (same id and frame count, 14; the
 * 667 frames are its HD re-export, SeqProbe 2026-09-17c), so the native sequence is played; the earlier "1167 is not in the 667 cache" note was wrong.
 * Experience: rsmod `PlayerAttackManager.giveStaffCombatXp` - 2 Magic and 1.33 Hitpoints per damage on every style, in this
 * server's existing magic strategy units. SOURCE_CONFLICT (owner question): the wiki style table lists Defence experience for
 * Longrange, rsmod gives none; the rsmod amounts are used until the owner decides.
 */
object PoweredStaffCombatStrategy : CombatStrategy {
    /** Cast / travel / impact spotanims; heights and the cast animation stay those of the former 667 look (ADAPTED). */
    data class Look(val castGfx: Graphic, val projectile: Int, val impactGfx: Graphic, val castAnimation: Int, val healGfx: Int? = null)

    /** HUMAN_CASTWAVE_STAFF: the cast of every powered staff's built-in spell (tridents, Sanguinesti staff). */
    const val CAST_WAVE_STAFF = 1167

    /**
     * OSRS spotanims imported by batch fxpilot (owner decision (e)): Seas SLAYER_TOTS_* 1251/1252/1253, Swamp TOXIC_TOTS_*
     * 665/1040/1042, Sanguinesti SANGUINESTI_STAFF_* 1540/1539/1541 + heal 1542. Cast animation: [CAST_WAVE_STAFF].
     */
    fun look(staff: PoweredStaves.Staff): Look {
        val base = if (staff.leech) CombatSpell.BLOOD_BLITZ else CombatSpell.WATER_BLAST
        val castHeight = base.castGfx?.height ?: 0
        val impactHeight = base.impactGfx?.height ?: 0
        val animation = CAST_WAVE_STAFF
        return when {
            // N462 Tumeken's shadow (batch toa-shadow): RuneLite SpotanimID TUMEKENS_SHADOW_CASTING 2125 / _TRAVEL 2126 / _IMPACT 2127,
            // AnimationID TOA_SPELL_TUMEKEN01_CAST01 9543 - local ids from the ToA id table once imported (none shown until then).
            staff.shadow -> {
                val ids = gg.rsmod.plugins.content.activity.toa.ToaIds
                Look(Graphic(ids.spot(2125) ?: -1, castHeight), ids.spot(2126) ?: -1, Graphic(ids.spot(2127) ?: -1, impactHeight),
                    ids.seq(9543) ?: animation)
            }
            // OSRS-ONTBREKEND-2012/03 Eye of Ayak (batch ayak-fx): VFX_AYAK_PLAYER_NORMAL_SPOTANIM / _NORMAL_PROJECTILE / _NORMAL_IMPACT
            // with HUMAN_EYE_OF_AYAK_NORMAL; the OSRS spotanims carry their own offsets (height 0).
            staff.ayak -> Look(Graphic(OsrsGfx.AYAK_PLAYER_NORMAL, 0), OsrsGfx.AYAK_NORMAL_PROJECTILE, Graphic(OsrsGfx.AYAK_NORMAL_IMPACT, 0),
                gg.rsmod.plugins.content.items.osrs.OsrsSeq.HUMAN_EYE_OF_AYAK_NORMAL)
            // Revenant sceptres (batch revfx, gameval SPELLS_THAMMARON01_TRAVEL01 2340 / SPELLS_VETION01_TRAVEL 2337): the spell
            // projectile only - no cast or impact spotanim is named for them (ADAPTED: none played).
            staff == PoweredStaves.Staff.THAMMARON -> Look(Graphic(-1, 0), OsrsGfx.THAMMARON_TRAVEL, Graphic(-1, 0), animation)
            staff == PoweredStaves.Staff.ACCURSED -> Look(Graphic(-1, 0), OsrsGfx.ACCURSED_TRAVEL, Graphic(-1, 0), animation)
            staff.leech -> Look(Graphic(OsrsGfx.SANGUINESTI_STAFF_CASTING, castHeight), OsrsGfx.SANGUINESTI_STAFF_TRAVEL, Graphic(OsrsGfx.SANGUINESTI_STAFF_IMPACT, impactHeight), animation, OsrsGfx.SANGUINESTI_STAFF_HEAL)
            staff.venomChance > 0.0 -> Look(Graphic(OsrsGfx.TOXIC_TOTS_CASTING, castHeight), OsrsGfx.TOXIC_TOTS_PROJECTILE, Graphic(OsrsGfx.TOXIC_TOTS_IMPACT, impactHeight), animation)
            else -> Look(Graphic(OsrsGfx.SLAYER_TOTS_CASTING, castHeight), OsrsGfx.SLAYER_TOTS_PROJECTILE, Graphic(OsrsGfx.SLAYER_TOTS_IMPACT, impactHeight), animation)
        }
    }

    /**
     * 27-12 (server logs: 'silent swing' of the tridents, Sanguinesti staff and Eye of Ayak): every powered staff cast without a sound. OSRS
     * packet captures (donor scimgg src/audio/coreAudioRules.ts:252-272, 398-440): the tridents, Sanguinesti staff, Eye of Ayak and Accursed
     * sceptre cast with shadow_cast 178, Tumeken's shadow with the frame sound of its own sequence; a cast that lands plays 1460 as an area
     * sound (range 10) on the target when the projectile arrives, a splash 227. Thammaron's sceptre: as the Accursed one (ADAPTED, not captured).
     */
    const val CAST_SOUND = gg.rsmod.plugins.api.cfg.Sfx.SHADOW_CAST
    const val IMPACT_SOUND = gg.rsmod.plugins.api.cfg.Sfx.CONTACT_DARKNESS_IMPACT

    fun castSound(staff: PoweredStaves.Staff): Int? = CAST_SOUND.takeUnless { staff.shadow || staff.zorya }

    /** What the target's side hears when the projectile arrives; the captures give the revenant sceptres no impact of their own. */
    fun arrivalSound(
        staff: PoweredStaves.Staff,
        landHit: Boolean,
    ): Int? =
        when {
            !landHit -> gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds.SPLASH
            staff.revenant -> null
            else -> IMPACT_SOUND
        }

    override fun getAttackRange(pawn: Pawn): Int {
        val player = pawn as? Player ?: return PoweredStaves.ATTACK_RANGE
        val base = PoweredStaves.attackRangeFor(PoweredStaves.wielded(player))
        val range = base + if (PoweredStaves.isLongrange(player)) PoweredStaves.LONGRANGE_EXTRA_RANGE else 0
        return minOf(10, range)
    }

    override fun canAttack(
        pawn: Pawn,
        target: Pawn,
    ): Boolean {
        val player = pawn as? Player ?: return false
        val weapon = player.getEquipment(EquipmentType.WEAPON) ?: return false
        if (PoweredStaves.charges(weapon) <= 0) {
            player.message(PoweredStaves.NO_CHARGES_MESSAGE)
            return false
        }
        // Audit I-06: "Powered staff spells cannot be cast upon other players" - on this server PvP happens outside the Wilderness
        // too, so the old Wilderness-only check let the runeless 4-tick trident/sanguinesti attacks be used in PvP everywhere else.
        // "unlike other powered staves, the sceptre can attack players outside of minigames" (OSRS Wiki, revenant sceptres).
        if (target is Player && PoweredStaves.staffFor(weapon.id)?.revenant != true) {
            player.message(PoweredStaves.PLAYER_TARGET_MESSAGE)
            return false
        }
        if (PoweredStaves.staffFor(weapon.id)?.zorya == true && !ZoryaSpell.ready(player)) return false
        return true
    }

    override fun attack(
        pawn: Pawn,
        target: Pawn,
    ) {
        val player = pawn as? Player ?: return
        val world = player.world
        val weapon = player.getEquipment(EquipmentType.WEAPON) ?: return
        val staff = PoweredStaves.staffFor(weapon.id) ?: return
        val look = look(staff)

        if (staff.zorya) {
            ZoryaSpell.fire(player, target, special = false)
            return
        }
        player.stopMovement()
        if (look.castGfx.id >= 0) player.graphic(look.castGfx)
        player.animate(look.castAnimation)
        castSound(staff)?.let {
            player.playSound(it)
            player.soundToBystanders(it)
        }

        val projectile = player.createProjectile(target, gfx = look.projectile, type = ProjectileType.MAGIC)
        if (look.projectile >= 0) world.spawn(projectile)
        val hitDelay = MagicCombatStrategy.getHitDelay(player.getCentreTile(), target.getCentreTile())
        // Confliction gauntlets: a powered staff's next attack on the same enemy after a miss rolls accuracy twice.
        val landHit =
            gg.rsmod.plugins.content.items.osrs.ConflictionGauntlets.roll(player, target, weapon.id, MagicCombatFormula.getAccuracy(player, target), eligible = true) { world.randomDouble() }
        if (landHit) {
            if (look.impactGfx.id >= 0) target.graphic(Graphic(look.impactGfx.id, look.impactGfx.height, projectile.lifespan))
        } else {
            target.graphic(Graphic(85, 96, projectile.lifespan))
        }
        arrivalSound(staff, landHit)?.let {
            world.spawn(
                gg.rsmod.game.model.entity.AreaSound(
                    target.tile, it, gg.rsmod.plugins.content.combat.PLAYER_COMBAT_SOUND_RADIUS, volume = 1, delay = projectile.lifespan,
                ),
            )
        }

        // Sanguinesti: successful hits have a 1/5 chance of +8 damage and healing half the damage dealt.
        val leech = staff.leech && landHit && world.randomDouble() < PoweredStaves.LEECH_CHANCE
        val maxHit = MagicCombatFormula.getMaxHit(player, target)
        val pawnHit =
            player.dealHit(
                target = target,
                maxHit = maxHit,
                landHit = landHit,
                delay = hitDelay,
                hitType = HitType.MAGIC,
                bonusDamage = if (leech) PoweredStaves.LEECH_BONUS_DAMAGE else 0,
            )
        val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
        // "One charge is consumed each time you cast the built-in spell" - after the hit rolled, so a revenant sceptre's last
        // ether still carries its Wilderness passive (RevenantWeapons: "1 ether per attack").
        // PROJECT48 S15 Meticulous Mage: "a 50% chance of saving runes or staff charges when using Magic".
        if (!gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.savesRunes(player)) {
            player.equipment[EquipmentType.WEAPON.id] = PoweredStaves.withCharges(weapon, PoweredStaves.charges(weapon) - 1)
        }
        if (leech) {
            pawnHit.hit.addAction {
                look.healGfx?.let { player.graphic(it) }
                if (!gg.rsmod.plugins.content.combat.LifeLeech.immune(target)) PoweredStaves.leechHeal(damage).takeIf { it > 0 }?.let { player.heal(it) }
            }
        }
        // Trident of the Swamp: 25 % venom on successful hits.
        if (landHit && staff.venomChance > 0.0) {
            pawnHit.hit.addAction { if (world.randomDouble() < staff.venomChance) target.venom() }
        }
        // Serpentine helm: a chance to envenom on every successful hit, whatever the style (SerpentineHelm).
        if (landHit) pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.SerpentineHelm.rollVenom(player, target) }
        if (damage > 0) addCombatXp(player, target, damage)
    }

    /** rsmod `giveStaffCombatXp`: 2 Magic + 1.33 Hitpoints per damage, capped at an NPC's remaining hitpoints. */
    fun addCombatXp(
        player: Player,
        target: Pawn,
        damage: Int,
    ) {
        // OSRS Wiki "Combat dummy": "no experience will be granted for hitting it".
        if (gg.rsmod.plugins.content.areas.poh.PlayerHouse.isCombatDummy(target)) return
        val modDamage = if (target is Npc) target.getCurrentLifepoints().coerceAtMost(damage) else damage
        val multiplier = if (target is Npc) Combat.getNpcXpMultiplier(target) else 1.0
        // Owner decision 2026-09-14 (a): Longrange gives "Magic / Defence / Hitpoints" (wiki combat styles table of the Trident of
        // the Seas) at the defensive-casting rates 1.33 Magic, 1 Defence, 1.33 Hitpoints per damage ("Combat Options"); the wiki
        // gives no powered-staff-specific split (recorded). Same units as MagicCombatStrategy defensive casting.
        if (PoweredStaves.isLongrange(player)) {
            val longrangeRate = player.addXp(Skills.MAGIC, modDamage * CombatXpRates.DEFENSIVE_MAGIC_PER_DAMAGE * multiplier, checkBrawlingGloves = true)
            player.addXp(Skills.DEFENCE, modDamage * CombatXpRates.DEFENSIVE_DEFENCE_PER_DAMAGE * multiplier * longrangeRate)
            player.addXp(Skills.CONSTITUTION, modDamage * CombatXpRates.HITPOINTS_PER_DAMAGE * multiplier * longrangeRate)
            return
        }
        // Audit C-02: damage is 1:1, so the OSRS 2 Magic / 1.33 Hitpoints apply unscaled (the old "/ 10.0" was the x10 unit).
        val bonusRate = player.addXp(Skills.MAGIC, modDamage * PoweredStaves.MAGIC_XP_PER_DAMAGE * multiplier, checkBrawlingGloves = true)
        player.addXp(Skills.CONSTITUTION, modDamage * CombatXpRates.HITPOINTS_PER_DAMAGE * multiplier * bonusRate)
    }
}
