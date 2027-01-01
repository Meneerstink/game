package gg.rsmod.plugins.content.combat.strategy

import gg.rsmod.plugins.content.activity.duel_arena.DuelArenaRules
import gg.rsmod.plugins.content.combat.frameSoundToBystanders
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.LAST_KNOWN_WEAPON_TYPE
import gg.rsmod.game.model.combat.PawnHit
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.combat.XpMode
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.*
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.CombatXpRates
import gg.rsmod.plugins.content.combat.DEFAULT_MIN_HIT
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.strategy.ranged.AvasDevices
import gg.rsmod.plugins.content.combat.strategy.ranged.Chinchompas
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedProjectile
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Darts
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.EnchantedBolts
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Javelins
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Knives
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.BowType
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.Bows
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.CrossbowType
import gg.rsmod.plugins.content.items.osrs.Blowpipe
import gg.rsmod.plugins.content.items.osrs.BlowpipeCombat
import gg.rsmod.plugins.content.items.osrs.DizanasQuiver
import gg.rsmod.plugins.content.mechanics.weapons.HandCannon

/**
 * @author Tom <rspsmods@gmail.com>
 */
object RangedCombatStrategy : CombatStrategy {
    private const val DEFAULT_ATTACK_RANGE = 7

    /** OSRS Wiki "Aquanite hopper": "crossbows are given an 11% chance to fire a second shot". */
    private const val AQUANITE_SECOND_SHOT_CHANCE = 0.11

    private const val MAX_ATTACK_RANGE = 10

    private val BLOWPIPES =
        gg.rsmod.plugins.content.items.osrs.Blowpipe.Pipe.values().flatMap { listOf(it.charged, it.empty) }.toSet()
    private val KARILS_CROSSBOWS =
        setOf(Items.KARILS_CROSSBOW, Items.KARILS_CROSSBOW_100, Items.KARILS_CROSSBOW_75, Items.KARILS_CROSSBOW_50, Items.KARILS_CROSSBOW_25, Items.KARILS_CROSSBOW_0)
    private val MORRIGANS_JAVELINS =
        setOf(Items.MORRIGANS_JAVELIN, Items.MORRIGANS_JAVELIN_P, Items.MORRIGANS_JAVELIN_P_13881, Items.MORRIGANS_JAVELIN_P_13882)

    override fun getAttackRange(pawn: Pawn): Int {
        if (pawn is Player) {
            val weapon = pawn.getEquipment(EquipmentType.WEAPON)
            val attackStyle = CombatConfigs.getAttackStyle(pawn)
            var range =
                when (gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(weapon?.id)) {
                    Items.ORANGE_SALAMANDER,
                    Items.RED_SALAMANDER,
                    Items.BLACK_SALAMANDER,
                    Items.SWAMP_LIZARD -> 1
                    in Darts.DARTS -> 3
                    Items.SLING, Items.KAYLES_SLING -> 2
                    in Knives.KNIVES -> 4
                    in Javelins.JAVELINS, Items.COMP_OGRE_BOW -> 5
                    // N521: OSRS build-240 param 13 and Wiki attack ranges; these fell back to 7.
                    // All three Phoenix crossbow ids (conform equipment 2026-11-01 21:0x: 11165/11167 still swung at 6 tiles).
                    Items.PHOENIX_CROSSBOW, Items.PHOENIX_CROSSBOW_11165, Items.PHOENIX_CROSSBOW_11167 -> 5
                    Items.CROSSBOW -> 10
                    Items.HOLY_WATER, in Items.BRONZE_THROWNAXE..Items.RUNE_THROWNAXE -> 4
                    Items.DORGESHUUN_CBOW -> 6
                    // OSRS Wiki "Hunters' sunlight crossbow": 8 tiles (10 on longrange).
                    Items.HUNTERS_SUNLIGHT_CROSSBOW -> 8
                    Items.SEERCULL -> 8
                    // OSRS Wiki "Heavy ballista": attack range 9 (10 on longrange).
                    // OSRS-IMPORT bows (wiki item pages): Craw's/Webweaver 9, Venator 6, Scorching 10, Tonalztics 6 (7 charged).
                    Items.CRAWS_BOW_U, Items.CRAWS_BOW, Items.WEBWEAVER_BOW_U, Items.WEBWEAVER_BOW -> 9
                    Items.VENATOR_BOW, Items.VENATOR_BOW_UNCHARGED, Items.TONALZTICS_OF_RALOS_UNCHARGED -> 6
                    Items.TONALZTICS_OF_RALOS -> 7
                    Items.SCORCHING_BOW -> 10
                    // OSRS Wiki "3rd Age bow": attack range 9 ("a longer attack range" than a shortbow at the same speed).
                    Items.THIRDAGE_BOW -> 9
                    Items.ECLIPSE_ATLATL -> gg.rsmod.plugins.content.items.osrs.MoonSets.ATLATL_RANGE
                    Items.CHINCHOMPA_10033, Items.RED_CHINCHOMPA_10034, Items.BLACK_CHINCHOMPA, Items.HEAVY_BALLISTA, Items.HEAVY_BALLISTA_OR, Items.LIGHT_BALLISTA -> 9
                    // OSRS Wiki infoboxes "Longbow" ... "Magic longbow": attack range 10 (reference\weapons\osrs_weapons.json); was 9.
                    in Bows.LONG_BOWS -> 10
                    // HERC-WAPENBEREIK-OSRS (nachtrun 18-12): OSRS cache param attack_range (donor friendscape items.toml):
                    // ogre bow, signed oak bow and the three comp bows are long bows (10); mud pie 6. These fell back to 7.
                    Items.OGRE_BOW, Items.SIGNED_OAK_BOW, Items.WILLOW_COMPOSITE_BOW, Items.YEW_COMPOSITE_BOW, Items.MAGIC_COMPOSITE_BOW -> 10
                    Items.MUD_PIE -> 6
                    // S4, 2026-09-03: OSRS Wiki "Twisted bow" - "attack range of 10 tiles ...
                    // matching the maximum range in the game", also matches A4's own sourced
                    // param 13 = 10 read from the pinned upstream item def.
                    // Audit round 2026-09-17b: OSRS Wiki "Dark bow" infobox `attackrange = 10` plus "It has the
                    // maximum possible attack range of 10, so the longrange attack style will not increase its
                    // attack range" - the previous fix (2026-09-17, tx kits2) corrected the recolours' range from
                    // the 667 default 7 to 9, but the sourced OSRS value is 10, one range tile short for every
                    // dark bow variant (base, 667 recolours 15701-15704, OSRS painted green/blue/yellow/white).
                    (gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.DARK_BOW.local ?: Int.MIN_VALUE) -> 6
                    (gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.TWISTED_BOW.local ?: Int.MIN_VALUE) -> 10
                    Items.TWISTED_BOW, in Bows.CRYSTAL_BOWS, in Bows.GOD_BOWS, in Bows.DARK_BOWS -> 10
                    // Combat run 2026-09-29, OSRS Wiki infobox attack ranges (reference\weapons\osrs_weapons.json): these fell back
                    // to the default 7, so a blowpipe fired from 7 tiles instead of 5 and the 8-tile crossbows came one tile short.
                    in BLOWPIPES -> 5
                    Items.ARMADYL_CROSSBOW, Items.ZARYTE_CROSSBOW, Items.HUNTERS_CROSSBOW, in KARILS_CROSSBOWS -> 8
                    Items.DRAGON_THROWNAXE, Items.MORRIGANS_THROWING_AXE -> 4
                    in MORRIGANS_JAVELINS, Items.SAGAIE, Items.BOLAS, Items.BLISTERWOOD_STAKE -> 5
                    else -> DEFAULT_ATTACK_RANGE
                }

            if (gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(weapon?.id)) range = 6
            if (attackStyle == WeaponStyle.LONG_RANGE) {
                range += if (weapon?.id == Items.SLING) 1 else 2
                if (range > 10) range = 10
            }

            return Math.min(MAX_ATTACK_RANGE, range)
        }
        return DEFAULT_ATTACK_RANGE
    }

    override fun canAttack(
        pawn: Pawn,
        target: Pawn,
    ): Boolean {
        if (pawn is Player) {
            val weapon = pawn.getEquipment(EquipmentType.WEAPON)
            val ammo = pawn.getEquipment(EquipmentType.AMMO)
            if (gg.rsmod.plugins.content.starter.DeadmanStarterPack.isBow(weapon?.id)) {
                return target !is Player && weapon != null && gg.rsmod.plugins.content.starter.DeadmanStarterPack.charges(weapon) > 0 &&
                    gg.rsmod.plugins.content.starter.StarterWeaponCombat.bowAppearance != null
            }

            // An armed special that fires without ammo (SpecialAttacks.registerReach), e.g. the Eclipse atlatl's Eclipse: OSRS Wiki
            // "Atlatl darts do not need to be equipped to perform the special attack."
            if (gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks.armedReach(pawn)?.needsAmmo == false) return true

            if (weapon != null && Blowpipe.isBlowpipe(weapon.id) && !Blowpipe.canFire(weapon)) {
                pawn.message(Blowpipe.noChargesMessage(weapon))
                pawn.resetFacePawn()
                return false
            }

            // Craw's bow / Webweaver bow: "It has to be charged with revenant ether to be fired" (RevenantBows).
            if (weapon != null && weapon.id in gg.rsmod.plugins.content.items.osrs.RevenantBows.ALL &&
                !gg.rsmod.plugins.content.items.osrs.RevenantBows.canFire(weapon)
            ) {
                pawn.message(gg.rsmod.plugins.content.items.osrs.RevenantBows.NO_ETHER_MESSAGE)
                pawn.resetFacePawn()
                return false
            }

            // Ammo slot first, then a worn Dizana's quiver's stored ammo (RangedAmmo).
            val fired = RangedAmmo.fired(pawn)
            if (RangedAmmo.isSalamander(weapon?.id) && fired == null) {
                pawn.message("You need swamp tar to use that salamander.")
                pawn.resetFacePawn()
                return false
            }
            if (gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(weapon?.id) &&
                (fired == null || gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.projectile(fired.item.id) == null ||
                    listOf(15113, 15114, 15115, 15116).any { gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.seq(it) == null } ||
                    gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.sound(12648) == null)) return false
            val crossbow = CrossbowType.values.firstOrNull { it.item == gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.bowBase(weapon?.id) }
            if (crossbow != null && fired == null) {
                val message =
                    if (ammo !=
                        null
                    ) {
                        "You can't use that ammo with your crossbow."
                    } else {
                        "There is no ammo left in your quiver."
                    }
                pawn.message(message)
                pawn.resetFacePawn()
                return false
            }

            val bow = BowType.values.firstOrNull { it.item == gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.bowBase(weapon?.id) }
            if (bow != null && bow.ammo.isNotEmpty()) {
                if (fired == null) {
                    val message =
                        if (ammo !=
                            null
                        ) {
                            "You can't use that ammo with your bow."
                        } else {
                            "There is no ammo left in your quiver."
                        }
                    pawn.message(message)
                    pawn.resetFacePawn()
                    return false
                }
            }
        }
        return true
    }

    override fun attack(
        pawn: Pawn,
        target: Pawn,
    ) {
        val world = pawn.world

        val starterAppearance = (pawn as? Player)?.getEquipment(EquipmentType.WEAPON)?.takeIf {
            gg.rsmod.plugins.content.starter.DeadmanStarterPack.isBow(it.id)
        }?.let { gg.rsmod.plugins.content.starter.StarterWeaponCombat.bowAppearance }
        val ascensionAnimation = (pawn as? Player)?.takeIf {
            gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(it.getEquipment(EquipmentType.WEAPON)?.id)
        }?.let { gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.nextAnimation(it, target is Player) }
        val animation = ascensionAnimation ?: starterAppearance?.animation?.takeIf { it > 0 } ?: CombatConfigs.getAttackAnimation(pawn)

        /*
         * A list of actions that will be executed upon this hit dealing damage
         * to the [target].
         */
        var ammoDropAction: ((PawnHit).() -> Unit) = {}
        var boltAmmoId: Int? = null
        var venatorPrimaryEnd = 0

        // P8, 2026-09-02: hand cannon explosion check, once per shot fired ("explosion is always checked on autoattacks") - see
        // HandCannon.kt. SPELER-20261226-3: checked before the shot, so no ball and no muzzle flash leave a cannon that explodes.
        if (pawn is Player && pawn.getEquipment(EquipmentType.WEAPON)?.id == Items.HAND_CANNON &&
            HandCannon.rollExplodes(world, HandCannon.firemakingLevel(pawn), isSpecialAttack = false)
        ) {
            pawn.equipment.remove(Items.HAND_CANNON_SHOT, amount = 1)
            HandCannon.explode(pawn)
            return
        }

        // Dark bow: arrows available before the first arrow is used (a second arrow only fires when at least two were equipped).
        val darkBowArrows = if (pawn is Player && pawn.getEquipment(EquipmentType.WEAPON)?.id in Bows.DARK_BOWS) RangedAmmo.fired(pawn)?.item?.amount ?: 0 else 0

        // The Toxic blowpipe fires its stored darts (charges on the item), never the weapon slot itself.
        val firedBlowpipe = pawn is Player && BlowpipeCombat.fire(pawn, target)

        if (pawn is Player && !firedBlowpipe) {
            /*
             * Get the [EquipmentType] for the ranged weapon you're using.
             */
            val ammoSlot =
                when {
                    pawn.hasWeaponType(WeaponType.THROWN) ||
                        pawn.hasWeaponType(WeaponType.CHINCHOMPA) ||
                        pawn.hasWeaponType(
                            WeaponType.SLING,
                        ) -> EquipmentType.WEAPON

                    else -> EquipmentType.AMMO
                }

            val fired = if (ammoSlot == EquipmentType.AMMO) RangedAmmo.fired(pawn) else null
            val salamander = RangedAmmo.isSalamander(pawn.getEquipment(EquipmentType.WEAPON)?.id)
            if (salamander) {
                // Void's salamander_scorch/flare/blaze gfx entries all resolve to spotanim 953.
                pawn.graphic(Gfx.GFX_953, height = 40)
            }
            // The Tonalztics of Ralos is thrown but never used up ("effectively provides unlimited ammo").
            val ammo =
                if (ammoSlot == EquipmentType.AMMO) {
                    fired?.item
                } else {
                    pawn.getEquipment(ammoSlot)?.takeUnless { gg.rsmod.plugins.content.items.osrs.Tonalztics.isTonalztics(it.id) }
                }
            boltAmmoId = ammo?.id?.takeUnless { salamander }
            /*
             * Create a projectile based on ammo.
             */
            val ammoProjectile = if (ammo != null) RangedProjectile.values.firstOrNull { ammo.id in it.items } else null
            // OSRS-IMPORT Venator bow: every arrow flies as the bow's own ARROW_VENATOR01_LAUNCH01 / TRAVEL01 (gameval SpotanimID, weaponfx2).
            val venator = pawn.getEquipment(EquipmentType.WEAPON)?.id == gg.rsmod.plugins.api.cfg.Items.VENATOR_BOW
            val ascension = gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(pawn.getEquipment(EquipmentType.WEAPON)?.id)
            if (ascension) {
                gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.projectile(ammo?.id)?.let {
                    world.spawn(pawn.createProjectile(target, it, ProjectileType.BOLT))
                }
                gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.sound(12648)?.let { pawn.playSound(it); pawn.soundToBystanders(it) }
            } else if (ammoProjectile != null && venator) {
                pawn.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.VENATOR_ARROW_LAUNCH, ammoProjectile.drawback?.height ?: 96)
                val primary = pawn.createProjectile(target, gg.rsmod.plugins.content.items.osrs.OsrsGfx.VENATOR_ARROW_TRAVEL, ammoProjectile.type)
                venatorPrimaryEnd = primary.lifespan
                world.spawn(primary)
            } else if (ammoProjectile != null) {
                val projectile = pawn.createProjectile(target, ammoProjectile.gfx, ammoProjectile.type)
                ammoProjectile.drawback?.let { drawback -> pawn.graphic(drawback) }
                ammoProjectile.impact?.let { impact -> target.graphic(impact.id, impact.height, projectile.lifespan) }
                world.spawn(projectile)
            } else if (gg.rsmod.plugins.content.items.osrs.Tonalztics.isTonalztics(pawn.getEquipment(EquipmentType.WEAPON)?.id)) {
                // OSRS glaive graphics (batch "glaive"): the charged weapon throws two glaives (PROJANIM_GLAIVE_01 / _02_REGULAR) behind
                // VFX_GLAIVE_CHARGED_REGULAR, whose sequence carries varlamore_glaive_regular_throw_whoosh; the uncharged weapon throws one.
                val osrs = gg.rsmod.plugins.content.items.osrs.OsrsGfx
                val sfx = gg.rsmod.plugins.content.items.osrs.OsrsSfx
                val charged = gg.rsmod.plugins.content.items.osrs.Tonalztics.hits(pawn.getEquipment(EquipmentType.WEAPON)) == 2
                if (charged) pawn.graphic(osrs.GLAIVE_CHARGED_REGULAR) else (pawn as? Player)?.playSound(sfx.GLAIVE_REGULAR_THROW_WHOOSH)
                (pawn as? Player)?.playSound(sfx.GLAIVE_PROJECTILE)
                val first = pawn.createProjectile(target, osrs.GLAIVE_01_TRAVEL, RangedProjectile.DRAGON_THROWNAXE.type)
                world.spawn(first)
                target.graphic(osrs.GLAIVE_01_IMPACT, 0, first.lifespan)
                if (charged) world.spawn(pawn.createProjectile(target, osrs.GLAIVE_02_TRAVEL, RangedProjectile.DRAGON_THROWNAXE.type))
            } else if (gg.rsmod.plugins.content.starter.DeadmanStarterPack.isBow(pawn.getEquipment(EquipmentType.WEAPON)?.id)) {
                gg.rsmod.plugins.content.starter.StarterWeaponCombat.bowAppearance?.let { look ->
                    pawn.graphic(look.cast, 96)
                    world.spawn(pawn.createProjectile(target, look.projectile, ProjectileType.ARROW))
                }
            } else if (gg.rsmod.plugins.content.items.osrs.CrystalEquipment.isCrystalBow(pawn.getEquipment(EquipmentType.WEAPON)?.id) ||
                pawn.getEquipment(EquipmentType.WEAPON)?.id in gg.rsmod.plugins.content.items.osrs.RevenantBows.ALL
            ) {
                // Craw's / Webweaver bow shots: ADAPTED_TO_667 crystal bow arrow (OSRS WILD_CAVE_BOW_ARROW_* not imported).
                // Crystal bows fire their own arrow: Void donor arrows.gfx.toml special_arrow_shoot 250 (drawback, height 60) and
                // special_arrow 249 (projectile). Bow of Faerdhinen: OSRS SP_ATTACK_ARROW_LAUNCH/TRAVEL_FAERDHINEN imported (fxpilot),
                // same height as the crystal bow (ADAPTED).
                val bowfa = gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(pawn.getEquipment(EquipmentType.WEAPON)?.id) in
                    setOf(gg.rsmod.plugins.api.cfg.Items.BOW_OF_FAERDHINEN, gg.rsmod.plugins.api.cfg.Items.BOW_OF_FAERDHINEN_C)
                // Owner 2026-09-18: the shiny arrow did not leave the bow cleanly. Void's "height = 60" is in Void's own units;
                // every arrow drawback in this server's RangedProjectile table uses 96, so these bows now match them.
                // SPELER-20261210-9/03: the corrupted bow shoots the arrow of its Elven Clan colour (standard = Hefin).
                val clan = gg.rsmod.plugins.content.items.osrs.CrystalColours.bowClan(pawn.getEquipment(EquipmentType.WEAPON)?.id)
                pawn.graphic(clan?.arrowLaunch ?: if (bowfa) gg.rsmod.plugins.content.items.osrs.OsrsGfx.FAERDHINEN_ARROW_LAUNCH else 250, 96)
                world.spawn(pawn.createProjectile(target, clan?.arrowTravel ?: if (bowfa) gg.rsmod.plugins.content.items.osrs.OsrsGfx.FAERDHINEN_ARROW_TRAVEL else 249, ProjectileType.ARROW))
            }

            /*
             * Remove or drop ammo if applicable.
             */
            val ammoNeeded = if (ammoProjectile != null) ammoProjectile?.noAmmoNeeded() else true
            val breakOnImpact = if (ammoProjectile != null) ammoProjectile?.breakOnImpact() else false
            if (ammo != null) {
                if (salamander) {
                    // Void's salamander route consumes one swamp tar directly; it is not Ava-recoverable ammo.
                    if (fired != null) RangedAmmo.consume(pawn, fired, 1) else pawn.equipment.remove(ammo.id, 1)
                } else {
                    // One shared retrieval rule (Ava's devices, upgraded quivers, metal torsos): AvasDevices.outcome.
                    val outcome = AvasDevices.outcome(pawn, world.random(99), target)
                    val breakAmmo = outcome == AvasDevices.AmmoOutcome.BROKEN
                    val dropAmmo = outcome == AvasDevices.AmmoOutcome.DROPPED
                    val amount = 1
                    if (ammoNeeded == true) {
                        if (breakAmmo || dropAmmo) {
                            if (fired != null) RangedAmmo.consume(pawn, fired, amount) else pawn.equipment.remove(ammo.id, amount)
                        }
                        if (dropAmmo && breakOnImpact == false) {
                            // In a duel it is kept at the shot itself: the hits in the air are cleared when the duel ends.
                            val duel = DuelArenaRules.fighting(pawn)
                            if (duel != null) duel.keepAmmo(pawn, ammo.id, amount) else ammoDropAction = { world.spawn(GroundItem(ammo.id, amount, gg.rsmod.plugins.content.drops.DropTableFactory.landing(world, target.tile, pawn), pawn)) }
                        }
                    }
                }
            }

            // Sounds for ranged weapons
            // The server cue only plays when the attack sequence is silent: 667 sequences such as the bow's 426 carry their own
            // shot sound (cache frame sounds, AnimDef.hasFrameSounds), which the client plays itself - otherwise every shot
            // sounded twice (owner 2026-09-18 duplicate-audio audit). Imported OSRS sequences are silent and keep the cue.
            val sequenceSilent = world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, animation)?.hasFrameSounds != true
            // A radius-0 frame sound (bow 426) reaches only the shooter's own client; the players around him get it as an area sound.
            if (!sequenceSilent) pawn.frameSoundToBystanders(animation)
            // A server shot cue: the shooter gets it directly, the players around him as an area sound.
            val shot = { id: Int -> pawn.playSound(id); pawn.soundToBystanders(id) }
            if (sequenceSilent && !ascension && pawn.hasWeaponType(WeaponType.CROSSBOW)) shot(Sfx.CROSSBOW) // crossbow sound
            // Crystal bows / Bow of Faerdhinen shoot with their own item sound (OSRS crystal_bow2 1352, owner C3 2026-10-11); every
            // other bow keeps the shortbow cue.
            val crystalSound =
                pawn.getEquipment(EquipmentType.WEAPON)?.id
                    ?.takeIf { gg.rsmod.plugins.content.items.osrs.CrystalEquipment.isCrystalBow(it) }
                    ?.let { world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, it).attackAudio }
                    ?.takeIf { it > 0 }
            // VENATOR-SCHOT-GELUID: the Venator bow fires with OSRS 6797 (scimgg coreAudioRules.ts:812-813), not the shortbow cue.
            val venatorSound = gg.rsmod.plugins.content.items.osrs.OsrsSfx.VENATOR_BOW_ATTACK
                .takeIf { pawn.getEquipment(EquipmentType.WEAPON)?.id == Items.VENATOR_BOW }
            // ECLIPSE-SPECIAL-GELUID (18-12): OSRS packet captures (donor scimgg src/audio/coreAudioRules.ts:63+755-756) - the Eclipse atlatl
            // (29000) sends 2699 on every attack (2384/2384 in the inferno captures), whatever its weapon class.
            val atlatl = pawn.getEquipment(EquipmentType.WEAPON)?.id == Items.ECLIPSE_ATLATL
            if (atlatl) shot(gg.rsmod.plugins.content.items.osrs.MoonSets.ATLATL_ATTACK_SOUND)
            if (sequenceSilent && !atlatl && pawn.hasWeaponType(WeaponType.BOW)) shot(venatorSound ?: crystalSound ?: Sfx.SHORTBOW) // bow sound
            // OSRS throws a chinchompa with chinchompa_attack 359 (xrsps weapon table); 361 chinchompa_hit is the damage sound.
            if (sequenceSilent && pawn.hasWeaponType(WeaponType.CHINCHOMPA)) shot(Sfx.CHINCHOMPA_ATTACK)
            if (sequenceSilent && !atlatl && pawn.hasWeaponType(WeaponType.THROWN)) {
                // OSRS per-weapon thrown sounds (Jagex names, gameval sound table; xrsps weapon data): darts "dart" 2696, knives
                // "throwingknife" 2707, thrownaxes and the rest "thrown" 2708 - the same ids in this 667 cache.
                val thrownId = pawn.getEquipment(EquipmentType.WEAPON)?.id
                shot(
                    when (thrownId) {
                        in gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Darts.DARTS -> Sfx.DART
                        in gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Knives.KNIVES -> Sfx.THROWINGKNIFE
                        else -> Sfx.THROWN
                    },
                )
            }

            if (pawn.hasWeaponType(WeaponType.THROWN) || pawn.hasWeaponType(WeaponType.CHINCHOMPA)) {
                if (pawn.getEquipment(EquipmentType.WEAPON) == null) {
                    pawn.message("You do not have enough ammo left.")
                    pawn.attr[LAST_KNOWN_WEAPON_TYPE] = 0
                }
            }
        }
        if (pawn is Npc) {
            // Data-sourced ranged npcs (BulkNpcCombatDefs): the projectile/launch gfx live on the
            // combat def. Scripted npcs spawn their own projectiles and leave both at -1.
            if (pawn.combatDef.attackGfx > -1) {
                pawn.graphic(pawn.combatDef.attackGfx)
            }
            if (pawn.combatDef.attackProjectile > -1) {
                world.spawn(pawn.createProjectile(target, pawn.combatDef.attackProjectile, ProjectileType.ARROW))
            }
        }
        pawn.animate(animation)

        val formula = RangedCombatFormula
        // Chinchompas: attack roll x n/4 by fuse and distance to the target's closest tile (Chinchompas).
        val chinchompa = pawn is Player && Chinchompas.isChinchompa(pawn.getEquipment(EquipmentType.WEAPON)?.id)
        val fuseFactor =
            if (chinchompa) {
                val distance = Chinchompas.distanceToClosestTile(pawn.tile, target.tile, target.getSize())
                Chinchompas.accuracyNumerator((pawn as Player).getAttackStyle(), distance) / 4.0
            } else {
                1.0
            }
        val accuracy = formula.getAccuracy(pawn, target, fuseFactor)
        val maxHit = formula.getMaxHit(pawn, target)
        val accuracyRoll = world.randomDouble()
        val landHit = accuracy >= accuracyRoll
        gg.rsmod.game.model.GearTrace.event("ACCURACY_ROLL", pawn, target) {
            "style=ranged chance=$accuracy roll=$accuracyRoll landed=$landHit maxHit=$maxHit"
        }
        val hitDelay =
            if (firedBlowpipe) {
                BlowpipeCombat.hitDelay(pawn.tile.getDistance(target.tile), special = false)
            } else if (pawn is Player && pawn.hasWeaponType(WeaponType.THROWN) && !chinchompa &&
                pawn.getEquipment(EquipmentType.WEAPON)?.id?.let { gg.rsmod.plugins.content.items.osrs.Tonalztics.isTonalztics(it) } != true
            ) {
                2 + gg.rsmod.plugins.content.combat.Combat.tileDistance(pawn, target) / 6
            } else if (pawn is Player && pawn.getEquipment(EquipmentType.WEAPON)?.id in BALLISTAS) {
                getBallistaHitDelay(gg.rsmod.plugins.content.combat.Combat.tileDistance(pawn, target))
            } else {
                2 + (3 + gg.rsmod.plugins.content.combat.Combat.tileDistance(pawn, target)) / 6
            }
        // Enchanted dragon bolts roll their effect on every normal crossbow shot (EnchantedBolts).
        val shot =
            if (pawn is Player) {
                EnchantedBolts.resolve(pawn, target, boltAmmoId, landHit, maxHit, EnchantedBolts.Special.NONE, world.randomDouble())
            } else {
                null
            }
        // Seeking arrows: "increase the player's minimum hit from 1 to 3 upon a successful hit" (capped at the max hit, SOURCE_GAP).
        val seekingMinimum =
            if (landHit && boltAmmoId in gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Arrows.SEEKING_ARROWS) {
                minOf(gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Arrows.SEEKING_MIN_HIT.toDouble(), maxHit)
            } else {
                null
            }
        val pawnHit =
            pawn.dealHit(
                target = target,
                minHit = shot?.minHit ?: seekingMinimum ?: DEFAULT_MIN_HIT,
                maxHit = shot?.maxHit ?: maxHit,
                landHit = shot?.landHit ?: landHit,
                delay = hitDelay,
                onHit = ammoDropAction,
                hitType = HitType.RANGE,
                bonusDamage = shot?.bonusDamage ?: 0,
            )
        val damage = pawnHit.hit.hitmarks.sumOf { it.damage }
        // Dark bow (OSRS Wiki "Dark bow", 2026-09-17): it fires two arrows per attack - "Each arrow fired has an independent chance to be saved
        // by an Ava's device, and the bow may also be fired with only one arrow equipped". The second arrow rolls its own accuracy and damage.
        // SOURCE_GAP: the second arrow's projectile/hitsplat offset (fired and landing with the first here).
        if (pawn is Player && !firedBlowpipe && darkBowArrows >= 2) {
            val secondFired = RangedAmmo.fired(pawn)
            val secondArrow = secondFired?.item
            val secondProjectile = secondArrow?.let { arrow -> RangedProjectile.values.firstOrNull { arrow.id in it.items } }
            if (secondFired != null && secondArrow != null && secondProjectile != null) {
                world.spawn(pawn.createProjectile(target, secondProjectile.gfx, secondProjectile.type))
                val dropSecond = spendArrow(pawn, target, secondFired, secondArrow.id)
                val secondHit =
                    pawn.dealHit(
                        target = target,
                        maxHit = formula.getMaxHit(pawn, target),
                        landHit = formula.getAccuracy(pawn, target) >= world.randomDouble(),
                        delay = hitDelay,
                        onHit = dropSecond,
                        hitType = HitType.RANGE,
                    )
                val secondDamage = secondHit.hit.hitmarks.sumOf { it.damage }
                if (secondDamage > 0) addCombatXp(pawn, target, secondDamage)
            }
        }
        // Chinchompas: up to 11/12 targets (9/10 in PvP) in the 3x3 around the target; secondary targets hit exactly when the
        // primary target is hit, each with its own damage roll (Chinchompas).
        if (chinchompa) {
            val weaponId = (pawn as Player).getEquipment(EquipmentType.WEAPON)?.id
            // PROJECT48 S46 Sigil of Onslaught: two more targets for Chinchompas.
            val normalCap = Chinchompas.maxTargets(weaponId, pvp = target is Player)
            val cap = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.onslaughtCap(pawn as Player, target, normalCap) - 1
            gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.adjacentTargets(pawn as Player, target).take(cap).forEach { other ->
                val splash = pawn.dealHit(target = other, maxHit = formula.getMaxHit(pawn, other), landHit = landHit, delay = hitDelay, hitType = HitType.RANGE)
                val splashDamage = splash.hit.hitmarks.sumOf { it.damage }
                if (splashDamage > 0) addCombatXp(pawn, other, splashDamage)
            }
        }
        // Aquanite hopper: "crossbows are given an 11% chance to fire a second shot" with "33.3% reduced accuracy, 66.7% reduced damage,
        // and 66.7% reduced enchanted bolt proc chance", and no bolt effect when the first shot's already triggered (OSRS Wiki).
        // ADAPTED: no second projectile graphic; SOURCE_GAP: whether the second bolt is used up (it is not).
        if (pawn is Player && pawn.hasWeaponType(WeaponType.CROSSBOW) && pawn.getEquipment(EquipmentType.SHIELD)?.id == Items.AQUANITE_HOPPER &&
            world.randomDouble() < AQUANITE_SECOND_SHOT_CHANCE
        ) {
            val secondLand = formula.getAccuracy(pawn, target, 2.0 / 3.0) >= world.randomDouble()
            val secondMax = formula.getMaxHit(pawn, target, 1.0 / 3.0)
            val procRoll = if (shot?.bolt != null) 1.0 else world.randomDouble() * 3.0
            val second = EnchantedBolts.resolve(pawn, target, boltAmmoId, secondLand, secondMax, EnchantedBolts.Special.NONE, procRoll)
            val secondHit =
                pawn.dealHit(
                    target = target,
                    minHit = second.minHit,
                    maxHit = second.maxHit,
                    landHit = second.landHit,
                    delay = hitDelay,
                    hitType = HitType.RANGE,
                    bonusDamage = second.bonusDamage,
                )
            val secondDamage = secondHit.hit.hitmarks.sumOf { it.damage }
            if (second.bolt != null) {
                secondHit.hit.addAction { EnchantedBolts.afterHit(second, pawn, target, secondDamage) }
            }
            if (secondDamage > 0) addCombatXp(pawn, target, secondDamage)
        }
        // Serpentine helm: a chance to envenom on every successful hit, whatever the style (SerpentineHelm).
        if (pawn is Player && landHit) pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.SerpentineHelm.rollVenom(pawn, target) }
        // Eclipse moon armour set effect: a successful eclipse atlatl attack has a 20 % chance to start a burn (MoonSets, Burns).
        if (pawn is Player && gg.rsmod.plugins.content.items.osrs.MoonSets.rollEclipseBurn(pawn, landHit) {
                val roll = world.randomDouble()
                gg.rsmod.game.model.GearTrace.event("ECLIPSE_PROC_ROLL", pawn, target) { "roll=$roll" }
                roll
            }
        ) {
            // Owner 2026-09-29 (set effect showed nothing): OSRS Wiki "Eclipse (set effect).gif" - the golden eclipse moon rises over
            // the player on the attack that triggers it, spotanim 2794 SPECIAL_ATLATL_SPOTANIM (imported, unused until now).
            pawn.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.SPECIAL_ATLATL)
            pawnHit.hit.addAction { gg.rsmod.plugins.content.items.osrs.Burns.apply(target, source = pawn, severity = gg.rsmod.plugins.content.items.osrs.Burns.Severity.STRONG) }
        }
        // Amulet of the damned with Karil's set: "25% chance of hitting twice with one attack. The second hit will deal half the
        // damage of the first hit."
        if (pawn is Player && gg.rsmod.plugins.content.items.osrs.AmuletOfTheDamned.karilDoubleHit(pawn)) {
            pawnHit.hit.addAction {
                val second = pawnHit.hit.hitmarks.sumOf { it.damage } / 2
                if (second > 0 && !target.isDead()) {
                    gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.shareOfDealtHit {
                        target.hit(damage = second, type = HitType.RANGE, source = pawn)
                    }
                }
            }
        }
        // Tonalztics of Ralos (charged): a second hit with its own accuracy and damage rolls.
        if (pawn is Player && gg.rsmod.plugins.content.items.osrs.Tonalztics.hits(pawn.getEquipment(EquipmentType.WEAPON)) == 2) {
            val second =
                pawn.dealHit(
                    target = target,
                    maxHit = maxHit,
                    landHit = formula.getAccuracy(pawn, target) >= world.randomDouble(),
                    delay = hitDelay,
                    hitType = HitType.RANGE,
                )
            val secondDamage = second.hit.hitmarks.sumOf { it.damage }
            if (secondDamage > 0) addCombatXp(pawn, target, secondDamage)
        }
        // Venator bow (charged, multicombat): up to two bounces, each rolling its own accuracy at 2/3 of the original max hit.
        if (pawn is Player && gg.rsmod.plugins.content.items.osrs.VenatorBow.active(pawn)) {
            var from: Pawn = target
            var delay = hitDelay
            repeat(gg.rsmod.plugins.content.items.osrs.VenatorBow.BOUNCES) {
                val options =
                    gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.adjacentTargets(
                        pawn,
                        from,
                        gg.rsmod.plugins.content.items.osrs.VenatorBow.BOUNCE_RADIUS,
                    )
                if (options.isEmpty()) return@repeat
                val next = options[world.random(options.size - 1)]
                // VENATOR-RICOCHET-AV/01 (scimgg ricochet.ts + playerEffectDescriptors.ts): OSRS hop projectile 2007, sent on the shot
                // tick, leaving as the previous projectile lands and flying 15 cycles; its ricochet sound plays now (launch tick).
                val venatorBow = gg.rsmod.plugins.content.items.osrs.VenatorBow
                val hopStart = venatorBow.ricochetStartCycles(venatorPrimaryEnd, it)
                world.spawn(
                    from.createProjectile(
                        target = next,
                        gfx = gg.rsmod.plugins.content.items.osrs.OsrsGfx.VENATOR_RICOCHET,
                        startHeight = venatorBow.RICOCHET_HEIGHT,
                        endHeight = venatorBow.RICOCHET_HEIGHT,
                        angle = venatorBow.RICOCHET_ANGLE,
                        steepness = venatorBow.RICOCHET_PROGRESS,
                        delay = hopStart,
                        lifespan = hopStart + venatorBow.RICOCHET_FLIGHT_CYCLES,
                    ),
                )
                venatorBow.RICOCHET_SOUNDS[it].let { sound -> pawn.playSound(sound); pawn.soundToBystanders(sound) }
                delay += getHitDelay(from.getCentreTile(), next.getCentreTile())
                val bounceMaxHit = gg.rsmod.plugins.content.items.osrs.VenatorBow.bounceMaxHit(maxHit)
                val bounceAccuracy = formula.getAccuracy(pawn, next)
                val bounceRoll = world.randomDouble()
                val bounceLanded = bounceAccuracy >= bounceRoll
                gg.rsmod.game.model.GearTrace.event("VENATOR_BOUNCE_ROLL", pawn, next) {
                    "bounce=${it + 1} chance=$bounceAccuracy roll=$bounceRoll landed=$bounceLanded maxHit=$bounceMaxHit delay=$delay"
                }
                val bounce =
                    pawn.dealHit(
                        target = next,
                        maxHit = bounceMaxHit,
                        landHit = bounceLanded,
                        delay = delay,
                        hitType = HitType.RANGE,
                    )
                val bounceDamage = bounce.hit.hitmarks.sumOf { it.damage }
                if (bounceDamage > 0) addCombatXp(pawn, next, bounceDamage)
                from = next
            }
        }
        if (pawn is Player) {
            gg.rsmod.plugins.content.items.osrs.RevenantBows.afterShot(pawn)
            gg.rsmod.plugins.content.items.osrs.VenatorBow.afterShot(pawn)
            gg.rsmod.plugins.content.items.osrs.Tonalztics.afterThrow(pawn)
        }
        if (firedBlowpipe) {
            pawnHit.hit.addAction { BlowpipeCombat.rollVenom(pawn as Player, target) }
        } else if (pawn is Player && DizanasQuiver.applies(pawn)) {
            // The shot gained Dizana's Sunfire (bonuses read above): one 1/3 charge roll.
            DizanasQuiver.afterShot(pawn)
        }
        // Bow of Faerdhinen: one charge per attack, hit or miss (CrystalEquipment).
        if (pawn is Player && !firedBlowpipe) {
            gg.rsmod.plugins.content.items.osrs.CrystalEquipment.afterBowShot(pawn)
        }
        if (shot?.bolt != null) {
            pawnHit.hit.addAction { EnchantedBolts.afterHit(shot, pawn as Player, target, damage) }
        }

        if (damage > 0 && pawn.entityType.isPlayer) {
            addCombatXp(pawn as Player, target, damage)
        }
        // Preserve the shot's stance/weapon for its XP, even when this was its final charge.
        if (pawn is Player) {
            pawn.getEquipment(EquipmentType.WEAPON)?.takeIf { gg.rsmod.plugins.content.starter.DeadmanStarterPack.isBow(it.id) }?.let {
                gg.rsmod.plugins.content.starter.StarterWeaponCombat.consume(pawn, it)
            }
        }
    }

    /**
     * OSRS Wiki "Hit delay": BowDelay = 1 + floor((3 + Distance) / 6), + 1 server offset; Distance in game squares (Chebyshev) -
     * it was the rounded-up straight-line distance, a tick late on long diagonals (combat run 2026-09-29).
     */
    fun getHitDelay(
        start: Tile,
        target: Tile,
    ): Int = 2 + (3 + gg.rsmod.plugins.content.combat.Combat.tileDistance(start, target)) / 6

    /** Heavy ballista, its ornament version and the imported OSRS Light ballista (HERC-LIGHT-BALLISTA). */
    val BALLISTAS = setOf(Items.HEAVY_BALLISTA, Items.HEAVY_BALLISTA_OR, Items.LIGHT_BALLISTA)

    /**
     * OSRS Wiki "Hit delay" (BALLISTA-HITVERTRAGING): ballistae hit after 2 ticks at 1-4 squares and 3 ticks at 5-10, for the
     * normal shot and Concentrated Shot alike; + 1 server offset like [getHitDelay]. They used the bow formula (3 at 1-2 squares
     * too early, 4 at 9-10 too late) and the special used 1 + ceil(0.3 x distance).
     */
    fun getBallistaHitDelay(distance: Int): Int = (if (distance <= 4) 2 else 3) + 1

    /**
     * OSRS Wiki "Hit delay": "ThrownDelay = 1 + floor(Distance / 6)" for darts, knives and thrownaxes (bows and crossbows use
     * 1 + floor((3 + Distance) / 6)). Same +1 server offset as [getHitDelay]. Owner 2026-09-18 ("darts ... should be 2 tick"):
     * thrown weapons used the bow formula, so every dart/knife at 3-5 tiles landed one tick late.
     */
    fun getThrownHitDelay(
        start: Tile,
        target: Tile,
    ): Int = 2 + gg.rsmod.plugins.content.combat.Combat.tileDistance(start, target) / 6

    /** Also used for ranged special attack hits ([gg.rsmod.plugins.content.combat.specialattack.SpecialAttackXp]). */
    /**
     * Uses or drops one extra arrow exactly like the first arrow of an attack (20 % broken, otherwise dropped under the target unless an
     * Ava's device saves it: attractor 60 % saved / 20 % dropped, accumulator 72 / 8, assembler 80 / 0). Returns the drop action.
     */
    private fun spendArrow(
        pawn: Player,
        target: Pawn,
        fired: RangedAmmo.Fired,
        arrowId: Int,
    ): (PawnHit).() -> Unit {
        val world = pawn.world
        val outcome = AvasDevices.outcome(pawn, world.random(99), target)
        val dropAmmo = outcome == AvasDevices.AmmoOutcome.DROPPED
        if (outcome != AvasDevices.AmmoOutcome.RECOVERED) RangedAmmo.consume(pawn, fired, 1)
        return if (dropAmmo) ({ world.spawn(GroundItem(arrowId, 1, gg.rsmod.plugins.content.drops.DropTableFactory.landing(world, target.tile, pawn), pawn)) }) else ({})
    }

    internal fun addCombatXp(
        player: Player,
        target: Pawn,
        damage: Int,
    ) {
        // OSRS Wiki "Combat dummy": "no experience will be granted for hitting it".
        if (gg.rsmod.plugins.content.areas.poh.PlayerHouse.isCombatDummy(target)) return
        val modDamage = if (target.entityType.isNpc) Math.min(target.getCurrentLifepoints(), damage) else damage
        val mode = CombatConfigs.getXpMode(player)
        val multiplier = if (target is Npc) Combat.getNpcXpMultiplier(target) else 1.0

        // Audit C-02: OSRS 4 Ranged (2 + 2 Defence on longrange) and 1.33 Hitpoints per 1:1 damage point.
        val hitpointsExperience = (modDamage * CombatXpRates.HITPOINTS_PER_DAMAGE) * multiplier
        val combatExperience = (modDamage * CombatXpRates.COMBAT_PER_DAMAGE) * multiplier
        val sharedExperience = (modDamage * CombatXpRates.LONGRANGE_PER_DAMAGE) * multiplier
        var bonusRate = 1.0
        when (mode) {
            // Salamanders use this shared ranged combat path for all three style buttons; the
            // selected button still determines the skill receiving combat XP.
            XpMode.ATTACK_XP, XpMode.DEFENCE_XP -> Unit
            XpMode.STRENGTH_XP -> bonusRate = player.addXp(Skills.STRENGTH, combatExperience, checkBrawlingGloves = true)
            XpMode.RANGED_XP -> bonusRate = player.addXp(Skills.RANGED, combatExperience, checkBrawlingGloves = true)
            XpMode.MAGIC_XP -> bonusRate = player.addXp(Skills.MAGIC, combatExperience, checkBrawlingGloves = true)
            XpMode.SHARED_XP -> {
                bonusRate = player.addXp(Skills.RANGED, sharedExperience, checkBrawlingGloves = true)
                player.addXp(Skills.DEFENCE, sharedExperience * bonusRate)
            }
        }
        player.addXp(Skills.CONSTITUTION, hitpointsExperience * bonusRate)
    }
}
