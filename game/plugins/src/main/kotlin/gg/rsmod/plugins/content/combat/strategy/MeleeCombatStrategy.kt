package gg.rsmod.plugins.content.combat.strategy

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.combat.XpMode
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.getWeaponType
import gg.rsmod.plugins.api.ext.hasWeaponType
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.CombatXpRates
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import kotlin.math.min

/**
 * @author Tom <rspsmods@gmail.com>
 */
object MeleeCombatStrategy : CombatStrategy {
    /** Use the same presentation/audio definition as the base weapon while leaving the actual equipment untouched. */
    internal fun attackSound(player: Player, animation: Int): Int? {
        val weapon = player.equipment[3] ?: return null
        val source = gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.presentationBase(weapon.id)
        gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.attackSound(source, animation)?.let { return it }
        if (player.world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, animation)?.hasFrameSounds == true) return null
        val style = runCatching { CombatConfigs.getCombatStyle(player) }.getOrDefault(gg.rsmod.game.model.combat.StyleType.SLASH)
        val cue = gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.swingSound(weapon.id, style)
            ?: player.world.definitions.get(ItemDef::class.java, source).attackAudio
        return cue.takeIf { it >= 0 } ?: gg.rsmod.plugins.content.items.osrs.OsrsWeaponSounds.ofClass(player.getWeaponType(), style)
    }
    override fun getAttackRange(pawn: Pawn): Int {
        var baseDistance = 1

        if (pawn is Player) {
            val halberd = pawn.hasWeaponType(WeaponType.HALBERD)
            if (halberd) baseDistance = 2
        }

        return baseDistance
    }

    override fun canAttack(
        pawn: Pawn,
        target: Pawn,
    ): Boolean {
        if (pawn is Player && gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.isScythe(pawn.equipment[3]?.id)) {
            val weapon = pawn.equipment[3]!!
            val empty = gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.scytheEmptyOf(weapon.id)
            if (empty != null &&
                gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.scytheCharges(weapon) <= 0) {
                pawn.equipment[3] = gg.rsmod.game.model.item.Item(empty).copyAttr(weapon).also { it.attr.remove(gg.rsmod.game.model.item.ItemAttribute.CHARGES) }
                return false // Recompute the empty weapon's bonuses before permitting the next swing.
            }
        }
        if (pawn is Player && RangedAmmo.isSalamander(pawn.getEquipment(gg.rsmod.plugins.api.EquipmentType.WEAPON)?.id)) {
            return RangedCombatStrategy.canAttack(pawn, target)
        }
        return true
    }

    override fun attack(
        pawn: Pawn,
        target: Pawn,
    ) {
        if (pawn is Player && RangedAmmo.isSalamander(pawn.getEquipment(gg.rsmod.plugins.api.EquipmentType.WEAPON)?.id)) {
            // Void prepares every salamander style through the ranged combat route, even though
            // the first button is presented as slash/melee by the weapon-style table.
            RangedCombatStrategy.attack(pawn, target)
            return
        }
        val world = pawn.world

        val animation = CombatConfigs.getAttackAnimation(pawn)
        pawn.animate(animation)

        if (pawn is Player) {
            // Frame sounds already play on the client; the resolver only returns a needed server cue.
            attackSound(pawn, animation)?.let { pawn.playSound(it) }
        }

        val blockAnimation = CombatConfigs.getBlockAnimation(target)
        target.animate(blockAnimation, priority = false)

        val formula = MeleeCombatFormula
        if (pawn is Player && gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.isScythe(pawn.equipment[3]?.id)) {
            val weapon = pawn.equipment[3]!!
            var total = 0
            gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.scytheTargets(pawn, target).forEachIndexed { index, victim ->
                val maximum = formula.getMaxHit(pawn, victim).toInt().coerceAtLeast(0) shr index
                val land = formula.getAccuracy(pawn, victim) >= world.randomDouble()
                val damage = pawn.dealHit(target = victim, maxHit = maximum.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE).hit.hitmarks.sumOf { it.damage }
                total += damage
                if (damage > 0) addCombatXp(pawn, victim, damage)
            }
            if (total > 0) pawn.equipment[3] = gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.consumeScythe(weapon)
            return
        }
        // Dual macuahuitl: two hits one tick apart with halved max hits; the second accuracy check only follows a successful first (MoonSets).
        if (pawn is Player && pawn.equipment[gg.rsmod.plugins.api.EquipmentType.WEAPON.id]?.id == gg.rsmod.plugins.api.cfg.Items.DUAL_MACUAHUITL) {
            val (firstMax, secondMax) = gg.rsmod.plugins.content.items.osrs.MoonSets.macuahuitlSplit(formula.getMaxHit(pawn, target).toInt())
            val firstLand = formula.getAccuracy(pawn, target) >= world.randomDouble()
            val secondLand = firstLand && formula.getAccuracy(pawn, target) >= world.randomDouble()
            val first = pawn.dealHit(target = target, maxHit = firstMax.toDouble(), landHit = firstLand, delay = 1, hitType = HitType.MELEE)
            val second = pawn.dealHit(target = target, maxHit = secondMax.toDouble(), landHit = secondLand, delay = 2, hitType = HitType.MELEE)
            gg.rsmod.plugins.content.items.osrs.MoonSets.rollBloodrager(pawn, listOf(firstLand, secondLand)) { world.randomDouble() }
            val total = first.hit.hitmarks.sumOf { it.damage } + second.hit.hitmarks.sumOf { it.damage }
            if (total > 0) addCombatXp(pawn, target, total)
            return
        }
        // AUDIT-2612: Torag's hammers and the nagua weapons land two independently rolled hits that share the max hit (OsrsMeleeWeapons).
        if (pawn is Player && pawn.equipment[gg.rsmod.plugins.api.EquipmentType.WEAPON.id]?.id in gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.TWO_HIT_WEAPONS) {
            val (firstMax, secondMax) = gg.rsmod.plugins.content.items.osrs.MoonSets.macuahuitlSplit(formula.getMaxHit(pawn, target).toInt())
            val accuracy = formula.getAccuracy(pawn, target)
            val total = listOf(firstMax, secondMax).sumOf { maximum ->
                val land = accuracy >= world.randomDouble()
                val dealt = pawn.dealHit(target = target, maxHit = maximum.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
                if (land) dealt.hit.addAction { gg.rsmod.plugins.content.items.osrs.SerpentineHelm.rollVenom(pawn, target) }
                dealt.hit.hitmarks.sumOf { it.damage }
            }
            if (total > 0) addCombatXp(pawn, target, total)
            return
        }
        val accuracy = formula.getAccuracy(pawn, target)
        val maxHit = formula.getMaxHit(pawn, target)
        // The stack of this swing counts from the next one on (SoulreaperAxe).
        if (pawn is Player) {
            gg.rsmod.plugins.content.items.osrs.SoulreaperAxe.afterSwing(pawn)
            gg.rsmod.plugins.content.items.osrs.SunlightSpear.afterSwing(pawn)
        }
        // OSRS Wiki Verac the Defiled's equipment ("Defiler"): 25 % chance of a guaranteed hit ignoring accuracy,
        // and against monsters that attack does 1 extra damage.
        val defiler = pawn is Player && MeleeCombatFormula.isWearingVerac(pawn) && world.chance(1, 4)
        val landHit = defiler || accuracy >= world.randomDouble()
        // Osmumten's fang: every successful hit rolls between 15% and 85% of the max hit (OsmumtensFang).
        val fangRange =
            if (pawn is Player && gg.rsmod.plugins.content.items.osrs.OsmumtensFang.isWielding(pawn)) {
                gg.rsmod.plugins.content.items.osrs.OsmumtensFang.damageRange(maxHit, special = false)
            } else {
                null
            }
        // Noxious halberd Virulence: the next accurate attack gets the cured poison/venom hit as its minimum (NoxiousHalberd).
        val virulenceMinimum =
            if (pawn is Player && gg.rsmod.plugins.content.items.osrs.NoxiousHalberd.isWielding(pawn)) {
                gg.rsmod.plugins.content.items.osrs.NoxiousHalberd.takeMinimum(pawn, landHit)
            } else {
                0
            }

        val damage =
            pawn
                .dealHit(
                    target = target,
                    minHit = gg.rsmod.plugins.content.items.osrs.OsmumtensFang.minHitArgument(maxOf(fangRange?.first ?: 0, virulenceMinimum)),
                    maxHit = fangRange?.second?.toDouble() ?: maxHit,
                    landHit = landHit,
                    delay = 1,
                    hitType = HitType.MELEE,
                    bonusDamage = if (defiler && target is Npc) 1 else 0,
                ).also { pawnHit ->
                    // Noxious halberd: 33% chance to envenom per attack (NoxiousHalberd).
                    if (pawn is Player && gg.rsmod.plugins.content.items.osrs.NoxiousHalberd.isWielding(pawn)) {
                        pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.NoxiousHalberd.rollVenom(pawn, target) }
                    }
                    // Toxic staff of the dead: 25 % venom on opponents struck by the charged staff (StaffOfTheDead).
                    if (pawn is Player && landHit) {
                        pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.StaffOfTheDead.rollVenom(pawn, target) }
                        // Arclight: one charge per successful normal hit (Demonbane).
                        gg.rsmod.plugins.content.items.osrs.Demonbane.afterSuccessfulHit(pawn)
                        // Serpentine helm: a chance to envenom on successful hits (SerpentineHelm).
                        pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.SerpentineHelm.rollVenom(pawn, target) }
                    }
                }.hit.hitmarks
                .sumOf { it.damage }

        if (pawn is Player) gg.rsmod.plugins.content.mechanics.deadman.ThunderKhopesh.passive(pawn, target, landHit)
        // Revenant chainmaces: "1 ether per attack whether the player hits or not" (after the formula read the passive).
        if (pawn is Player) gg.rsmod.plugins.content.items.osrs.RevenantWeapons.afterAttack(pawn)
        // Abyssal tentacle: "the weapon will degrade after 10,000 attacks, including misses".
        if (pawn is Player) gg.rsmod.plugins.content.items.osrs.AbyssalTentacle.afterAttack(pawn)

        if (damage > 0 && pawn.entityType.isPlayer) {
            addCombatXp(pawn as Player, target, damage)
        }
    }

    /** Also used for melee special attack hits ([gg.rsmod.plugins.content.combat.specialattack.SpecialAttackXp]). */
    internal fun addCombatXp(
        player: Player,
        target: Pawn,
        damage: Int,
    ) {
        // OSRS Wiki "Combat dummy": "no experience will be granted for hitting it".
        if (gg.rsmod.plugins.content.areas.poh.PlayerHouse.isCombatDummy(target)) return
        val modDamage = if (target.entityType.isNpc) min(target.getCurrentLifepoints(), damage) else damage
        val mode = CombatConfigs.getXpMode(player)
        val multiplier = if (target is Npc) Combat.getNpcXpMultiplier(target) else 1.0

        // Audit C-02: OSRS 4 / 1.33 each / 1.33 Hitpoints per 1:1 damage point.
        val hitpointsExperience = (modDamage * CombatXpRates.HITPOINTS_PER_DAMAGE) * multiplier
        val combatExperience = (modDamage * CombatXpRates.COMBAT_PER_DAMAGE) * multiplier
        val sharedExperience = (modDamage * CombatXpRates.CONTROLLED_MELEE_PER_DAMAGE) * multiplier
        var bonusRate: Double
        when (mode) {
            XpMode.ATTACK_XP -> {
                bonusRate = player.addXp(Skills.ATTACK, combatExperience, checkBrawlingGloves = true)
                player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
            }

            XpMode.STRENGTH_XP -> {
                bonusRate = player.addXp(Skills.STRENGTH, combatExperience, checkBrawlingGloves = true)
                player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
            }

            XpMode.DEFENCE_XP -> {
                bonusRate = player.addXp(Skills.DEFENCE, combatExperience, checkBrawlingGloves = true)
                player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
            }

            XpMode.SHARED_XP -> {
                bonusRate = player.addXp(Skills.ATTACK, sharedExperience, checkBrawlingGloves = true)
                player.addXp(Skills.STRENGTH, sharedExperience * bonusRate)
                player.addXp(Skills.DEFENCE, sharedExperience * bonusRate)
                player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
            }

            // Salamanders and other hybrid styles can expose a non-melee XP mode while the
            // shared special-hit path still arrives here with a melee hit type. Delegate to the
            // already-sourced strategy formulas instead of allowing a reachable TODO() crash.
            XpMode.RANGED_XP -> RangedCombatStrategy.addCombatXp(player, target, damage)
            XpMode.MAGIC_XP -> MagicCombatStrategy.addCombatXp(player, target, damage, baseXp = 0.0)
        }
    }
}
