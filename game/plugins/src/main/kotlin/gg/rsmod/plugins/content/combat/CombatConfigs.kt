package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.timer.MIASMIC_TIMER
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.combat.XpMode
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.strategy.CombatStrategy
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy

/**
 * @author Tom <rspsmods@gmail.com>
 */
object CombatConfigs {
    private const val PLAYER_DEFAULT_ATTACK_SPEED = 4

    private const val MIN_ATTACK_SPEED = 1

    private val DEFENDERS =
        intArrayOf(
            Items.BRONZE_DEFENDER,
            Items.IRON_DEFENDER,
            Items.STEEL_DEFENDER,
            Items.MITHRIL_DEFENDER,
            Items.BLACK_DEFENDER,
            Items.ADAMANT_DEFENDER,
            Items.RUNE_DEFENDER,
            Items.RUNE_DEFENDER_T,
            Items.DRAGON_DEFENDER,
            Items.DRAGON_DEFENDER_T,
            Items.AVERNIC_DEFENDER,
            // K01 2026-10-25: the Trouver-locked defenders block like the defender itself.
            Items.MITHRIL_DEFENDER_L, Items.ADAMANT_DEFENDER_L, Items.RUNE_DEFENDER_L, Items.RUNE_DEFENDER_LT,
            Items.DRAGON_DEFENDER_L, Items.DRAGON_DEFENDER_LT, Items.AVERNIC_DEFENDER_L,
            gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5,
            gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6,
        )

    // OSRS-ONTBREKEND-2012/11: with the (or) books (variety kit) next to each book.
    val BOOKS =
        gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.withOrnaments(
            Items.HOLY_BOOK,
            Items.BOOK_OF_BALANCE,
            Items.UNHOLY_BOOK,
            Items.BOOK_OF_LAW,
            Items.BOOK_OF_WAR,
            // Owner 2026-09-19: the Zaros god book, imported in batch "owner0919" (tx-20260919-211216).
            Items.BOOK_OF_DARKNESS,
        )

    private val BOXING_GLOVES =
        intArrayOf(
            Items.BOXING_GLOVES,
            Items.BOXING_GLOVES_7673,
        )

    private val GODSWORDS =
        intArrayOf(
            Items.ARMADYL_GODSWORD,
            Items.BANDOS_GODSWORD,
            Items.SARADOMIN_GODSWORD,
            Items.ZAMORAK_GODSWORD,
            // OSRS-IMPORT casket-ornaments: the (or) godswords are the same weapons with a cosmetic kit.
            Items.ARMADYL_GODSWORD_OR,
            Items.BANDOS_GODSWORD_OR,
            Items.SARADOMIN_GODSWORD_OR,
            Items.ZAMORAK_GODSWORD_OR,
        )

    private val DRAGON_DAGGERS =
        intArrayOf(
            Items.DRAGON_DAGGER,
            Items.DRAGON_DAGGER_P,
            Items.DRAGON_DAGGER_P_5680,
            Items.DRAGON_DAGGER_P_5698,
        )

    fun getCombatStrategy(pawn: Pawn): CombatStrategy =
        if (gg.rsmod.plugins.content.starter.StarterWeaponCombat.builtInStaff(pawn)) {
            gg.rsmod.plugins.content.starter.StarterWeaponCombat
        } else if (gg.rsmod.plugins.content.items.osrs.PoweredStaves.usingBuiltInSpell(pawn)) {
            gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy
        } else when (getCombatClass(pawn)) {
            CombatClass.MELEE -> MeleeCombatStrategy
            CombatClass.MAGIC -> MagicCombatStrategy
            CombatClass.RANGED -> RangedCombatStrategy
            else -> throw IllegalStateException("Invalid combat class: ${getCombatClass(pawn)} for $pawn")
        }

    fun getCombatClass(pawn: Pawn): CombatClass {
        if (pawn is Npc) {
            if (pawn.combatDef.spell > -1) return CombatClass.MAGIC
            // pawn.combatClass defaults to MELEE and is a mutable var some custom combat scripts
            // toggle per-attack (a multi-style boss switching to MAGIC for one specific hit) - if
            // something has already moved it off that default, trust it fully, unchanged from
            // before. But a simple NPC with no custom script that just declares
            // configs { attackStyle = StyleType.MAGIC/RANGED } in its combat def never touches
            // combatClass at all, so it silently stayed at the MELEE default and got routed into
            // MeleeCombatStrategy - which only understands StyleType.{STAB,SLASH,CRUSH,MAGIC_MELEE}
            // and threw on the mismatch (same class of bug as the Player/Salamander case above).
            if (pawn.combatClass != CombatClass.MELEE) return pawn.combatClass
            return when (pawn.combatDef.attackStyleType) {
                StyleType.MAGIC -> CombatClass.MAGIC
                StyleType.RANGED -> CombatClass.RANGED
                else -> CombatClass.MELEE
            }
        }

        if (pawn is Player) {
            return when {
                pawn.attr.has(Combat.CASTING_SPELL) -> CombatClass.MAGIC
                gg.rsmod.plugins.content.starter.DeadmanStarterPack.isStaff(pawn.getEquipment(EquipmentType.WEAPON)?.id) -> CombatClass.MAGIC
                // Powered staves always attack with their built-in spell (owner decision option a: magic class forced).
                gg.rsmod.plugins.content.items.osrs.PoweredStaves.wielded(pawn) != null -> CombatClass.MAGIC
                pawn.hasWeaponType(
                    WeaponType.BOW,
                    WeaponType.SLING,
                    WeaponType.CHINCHOMPA,
                    WeaponType.CROSSBOW,
                    WeaponType.THROWN,
                ) -> CombatClass.RANGED
                else -> {
                    // Some weapon families carry a hybrid attack-style option whose resolved
                    // StyleType (see AttackStyleData/WeaponCombatData) diverges from what their
                    // WeaponType alone implies - e.g. the Salamander family's third ("Scorch")
                    // style is StyleType.MAGIC even though salamanders are melee-equippable and
                    // not caught by the ranged-weapon-type check above. Defaulting those to
                    // CombatClass.MELEE routed them into MeleeCombatStrategy, which then crashed
                    // in MeleeCombatFormula (it only understands STAB/SLASH/CRUSH/MAGIC_MELEE) -
                    // aborting that whole cycle's queued-task processing for every pawn, not just
                    // this one. Mirrors the same weapon+style-button lookup getCombatStyle(Pawn)
                    // below already does, so both stay consistent with each other. Same styleData route (with the
                    // equip fallback for a style varp the weapon lacks): the raw lookup returned null -> MELEE while
                    // getCombatStyle fell back to e.g. a salamander's Blaze (MAGIC) and the melee formula threw.
                    when (styleData(pawn)?.styleType) {
                        StyleType.MAGIC -> CombatClass.MAGIC
                        StyleType.RANGED -> CombatClass.RANGED
                        else -> CombatClass.MELEE
                    }
                }
            }
        }

        throw IllegalArgumentException("Invalid combat class for $pawn")
    }

    fun getAttackDelay(pawn: Pawn): Int {
        if (pawn is Npc) {
            return pawn.combatDef.attackSpeed
        }

        if (pawn is Player) {
            val default = PLAYER_DEFAULT_ATTACK_SPEED
            val weapon = pawn.getEquipment(EquipmentType.WEAPON)
            // Missing metadata is -1, not a one-tick weapon. Keep explicit custom speeds.
            var speed = gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.attackSpeed(weapon?.id)
                ?: weapon?.let { pawn.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(it.id)!!) }?.attackSpeed?.takeIf { it > 0 } ?: default
            // OSRS Wiki "Toxic blowpipe": "During player versus player combat, its attack speed is 4, or equal to a shortbow."
            // "Rosewood blowpipe" etc.: "As with all blowpipes ... During player versus player combat, its attack speed is 4".
            if (weapon != null && gg.rsmod.plugins.content.items.osrs.Blowpipe.isBlowpipe(weapon.id) &&
                pawn.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() is Player
            ) {
                speed = 4
            }
            // Eclipse atlatl: "During player versus player combat, its base attack speed is 5, unless the full Eclipse
            // armour set is worn" (then 3).
            if (weapon?.id == gg.rsmod.plugins.api.cfg.Items.ECLIPSE_ATLATL && pawn.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() is Player) {
                speed = gg.rsmod.plugins.content.items.osrs.MoonSets.atlatlPvpSpeed(pawn, speed)
            }
            // The spell of this attack: the one still selected, or a manual cast that has already fired and was cleared by
            // MagicCombatStrategy.attack before postAttack ran. Without the second source a manual cast (Entangle, a curse, a
            // Tele Block) took the weapon's speed - a dart or blowpipe let the player recast every 2-3 ticks (owner 2026-09-24).
            val castSpell =
                (pawn.attr[Combat.CASTING_SPELL] as Any?) as? gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
                    ?: (pawn.attr[Combat.SPELL_OF_THIS_ATTACK] as Any?) as? gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
            // Without a weapon the class can only be magic through a spell (castSpell); nothing else needs the class then.
            val combatClass = if (weapon != null) getCombatClass(pawn) else null
            val magic = castSpell != null || combatClass == CombatClass.MAGIC
            // PROJECT48 S35 Swashbuckler / S30 Gunslinger: melee and ranged weapons with a base attack speed above 4 attack one tick faster.
            if (!magic) speed = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.baseSpeed(pawn, weapon?.id, speed, combatClass)
            if (!magic && combatClass == CombatClass.RANGED && getAttackStyle(pawn) == WeaponStyle.RAPID) {
                speed -= 1
            }
            // "Powered staff": attack speed 4 for the built-in spell; spellbook casts keep 5 - with any weapon or none.
            if (magic && !gg.rsmod.plugins.content.items.osrs.PoweredStaves.usingBuiltInSpell(pawn) &&
                !gg.rsmod.plugins.content.starter.StarterWeaponCombat.builtInStaff(pawn)) {
                // Spellbook casts: 5 ticks, weapon exceptions from the one table (AutocastWeapons.spellAttackSpeed).
                speed = gg.rsmod.plugins.content.combat.magic.AutocastWeapons.spellAttackSpeed(
                    weapon?.id, castSpell, autocast = pawn.attr[gg.rsmod.plugins.content.combat.magic.Autocast.AUTO_CAST] == true,
                )
            }
            // PROJECT48 S19 Arcane Swiftness: magic weapons with a base attack speed above 4 attack one tick faster.
            if (magic) speed = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilCombat.magicSpeed(pawn, speed)
            // Wiki Starter_staff: "Attack speed 4 ticks (2.4s)" for its built-in Fire Strike (cache param 14 = 5 is the staff itself,
            // testclient 17-11 measured 5 ticks between casts).
            if (gg.rsmod.plugins.content.starter.StarterWeaponCombat.builtInStaff(pawn)) speed = 4
            if (gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.SHADOW.matches(weapon?.id) &&
                gg.rsmod.plugins.content.items.osrs.PoweredStaves.usingBuiltInSpell(pawn)) speed = 5
            if (gg.rsmod.plugins.content.items.osrs.PoweredStaves.wielded(pawn)?.zorya == true &&
                gg.rsmod.plugins.content.items.osrs.PoweredStaves.usingBuiltInSpell(pawn))
                speed = gg.rsmod.plugins.content.mechanics.deadman.items.ZoryaTome.lastDelay(pawn)
            if (gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.isCrossbow(weapon?.id)) {
                speed = gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons.baseSpeed(
                    pawn.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() is Player) -
                    if (getAttackStyle(pawn) == WeaponStyle.RAPID) 1 else 0
            }
            // Miasmic spells: melee and ranged attack speed is halved (doubled delay) for the effect duration. Magic is not
            // slowed (Void donor Combat.kt: `hasClock("miasmic") && (fightStyle == "range" || fightStyle == "melee")`); a
            // slowed player used to cast barrages every 10 ticks too (combat run 2026-09-29).
            if (!magic && pawn.timers.has(MIASMIC_TIMER)) {
                speed *= 2
            }
            return Math.max(MIN_ATTACK_SPEED, speed)
        }

        throw IllegalArgumentException("Invalid attack delay for $pawn")
    }

    private fun getCombatStyle(style: Int): CombatStyle {
        if (style == CombatStyle.FIRST.id) {
            return CombatStyle.FIRST
        }
        if (style == CombatStyle.SECOND.id) {
            return CombatStyle.SECOND
        }
        if (style == CombatStyle.THIRD.id) {
            return CombatStyle.THIRD
        }
        return CombatStyle.FOURTH
    }

    private fun getWeaponType(player: Player): WeaponType? {
        return WeaponType.values().find { it.id == player.getWeaponType() }
    }

    fun getAttackAnimation(pawn: Pawn): Int {
        if (pawn is Npc) {
            return pawn.combatDef.attackAnimation
        }

        if (pawn is Player) {
            val style = pawn.getAttackStyle()
            val option = getCombatStyle(style)
            val physicalId = pawn.getEquipment(EquipmentType.WEAPON)?.id
            if (physicalId != null) gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.attackAnimation(physicalId, style)?.let { return it }
            val weaponId = physicalId?.let { gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.presentationBase(it) }
            // Void's revision-667 salamander animation table uses the same scorch sequence
            // for the weapon's three hybrid style buttons. The local cache contains that exact
            // sequence (5247); do this before the generic weapon-type fallbacks below.
            if (pawn.hasWeaponType(WeaponType.SALAMANDER)) return Anims.HUMANOID_5247
            // OSRS-IMPORT: imported weapons play their own OSRS sequences (OsrsWeaponLooks), before any 667 weapon-class fallback.
            if (weaponId != null) {
                val againstNpc = pawn.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() is Npc
                gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks
                    .attackAnimation(weaponId, style, againstNpc, getCombatStyle(pawn) == StyleType.STAB)
                    ?.let { return it }
                if (againstNpc && weaponId in gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.PVN_CROSSBOWS) {
                    return gg.rsmod.plugins.content.items.osrs.OsrsSeq.XBOWS_HUMAN_FIRE_AND_RELOAD_PVN
                }
            }
            // SPELER-20261226-1: the hand cannon is classed with the crossbows but fires with its own sequence.
            if (weaponId == gg.rsmod.plugins.api.cfg.Items.HAND_CANNON) return gg.rsmod.plugins.content.mechanics.weapons.HandCannon.FIRE_ANIMATION
            // SPELER-20261229-23 (owner: "de geluid bij slaan met boxing gloves klopt niet"): they swung and sounded as a mace; the punch of 667 has its own sound.
            if (weaponId != null && weaponId in BOXING_GLOVES) return Anims.HUMANOID_3678
            val itemAnimation = CombatAnimation.getItemAnimation(weaponId ?: -1, pawn.getWeaponType())
            if (itemAnimation != null) {
                val style = CombatAnimation.getCorrectStyle(itemAnimation, option)
                if (style != null) {
                    return style.attackAnimation.id
                }
            }
            return when {
                pawn.hasEquipped(EquipmentType.WEAPON, *GODSWORDS) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_GODSWORD_CRUSH
                        CombatStyle.FOURTH -> Anims.ATTACK_GODSWORD_WHACK
                        else -> Anims.ATTACK_GODSWORD_SLASH
                    }
                pawn.hasWeaponType(WeaponType.AXE) ->
                    when (option) {
                        // Chop, Hack and Block are slashes (395), Smash is the crush (401): OSRS battleaxe and Darkan config.json agree.
                        CombatStyle.THIRD -> Anims.ATTACK_CRUSH
                        else -> Anims.ATTACK_HACK
                    }
                pawn.hasWeaponType(WeaponType.LONG_SWORD) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_LUNGE
                        else -> Anims.ATTACK_SLASH
                    }
                pawn.hasWeaponType(WeaponType.TWO_HANDED) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_2H_CRUSH
                        else -> Anims.ATTACK_2H_SLASH
                    }
                pawn.hasWeaponType(WeaponType.PICKAXE) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_CRUSH
                        CombatStyle.FOURTH -> Anims.ATTACK_STAB
                        else -> Anims.ATTACK_HACK
                    }
                pawn.hasEquipped(EquipmentType.WEAPON, *DRAGON_DAGGERS) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_HACK
                        else -> Anims.ATTACK_JAB
                    }
                pawn.hasWeaponType(WeaponType.DAGGER) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_SLASH
                        else -> Anims.ATTACK_STAB
                    }
                pawn.hasWeaponType(WeaponType.MACE) ->
                    when (option) {
                        CombatStyle.THIRD -> Anims.ATTACK_STAB
                        else -> Anims.ATTACK_CRUSH
                    }
                pawn.hasWeaponType(WeaponType.WHIP) -> Animations.WHIP.slash.id // OSRS whip 1658, every style
                pawn.hasWeaponType(WeaponType.SPEAR) ->
                    when (option) {
                        CombatStyle.SECOND -> 440 // spear swipe, see CombatAnimation.SPEAR
                        CombatStyle.THIRD -> Anims.ATTACK_SPEAR_SLASH // 429 = the pound of the spear (Darkan, OSRS MELEE_SPEAR_CRUSH); 414 is a staff bash
                        else -> Anims.ATTACK_SPEAR_STAB
                    }
                pawn.hasWeaponType(WeaponType.HALBERD) ->
                    when (option) {
                        CombatStyle.SECOND -> Anims.ATTACK_HALBERD_SWIPE
                        else -> Anims.ATTACK_STAB
                    }
                pawn.hasWeaponType(WeaponType.SCYTHE) -> Anims.ATTACK_HALBERD_SWIPE
                // Granite maul: every style plays its own maul swing, sequence 1665 (Novite PlayerCombat
                // getWeaponAttackEmote "granite maul" -> 1665; OSRS the same), not the generic hammer whack.
                pawn.hasEquipped(EquipmentType.WEAPON, Items.GRANITE_MAUL, Items.GRANITE_MAUL_ORNATE_HANDLE) -> 1665
                pawn.hasWeaponType(WeaponType.HAMMER) || pawn.hasWeaponType(WeaponType.HAMMER_EXTRA) || pawn.hasWeaponType(WeaponType.BULWARK) -> Anims.ATTACK_CRUSH
                pawn.hasWeaponType(WeaponType.BOW) -> Anims.ATTACK_BOW
                pawn.hasWeaponType(WeaponType.CROSSBOW) -> Anims.ATTACK_CROSSBOW
                pawn.hasWeaponType(WeaponType.STAFF) || pawn.hasWeaponType(WeaponType.SCEPTRE) -> Anims.ATTACK_SCEPTRE
                pawn.hasWeaponType(WeaponType.CHINCHOMPA) -> Anims.ATTACK_CHINCHOMPA
                pawn.hasWeaponType(
                    WeaponType.THROWN,
                ) ||
                    pawn.hasWeaponType(
                        WeaponType.THROWN_EXTRA,
                    ) -> if (pawn.hasEquipped(EquipmentType.WEAPON, Items.TOKTZXILUL)) Anims.ATTACK_TOKTZXILUL else
                        Anims.ATTACK_THROWN
                pawn.hasWeaponType(WeaponType.CLAWS) -> Anims.ATTACK_CLAWS
                pawn.hasWeaponType(WeaponType.SLING) -> Anims.ATTACK_SLING
                else -> if (style == 1) Anims.ATTACK_KICK else Anims.ATTACK_PUNCH
            }
        }

        throw IllegalArgumentException("Invalid attack animation for $pawn")
    }

    fun getBlockAnimation(pawn: Pawn): Int {
        if (pawn is Npc) {
            return pawn.combatDef.blockAnimation
        }

        if (pawn is Player) {
            val shield = pawn.getEquipment(EquipmentType.SHIELD)?.id
            val shieldAnimation =
                shield?.let {
                    CombatAnimation.getItemAnimation(
                        it,
                        equipType = EquipmentType.SHIELD.id,
                    )
                }
            if (shieldAnimation != null) {
                return shieldAnimation.blockAnimation.id
            }
            val weapon = pawn.getEquipment(EquipmentType.WEAPON)?.id ?: -1
            if (gg.rsmod.plugins.content.items.osrs.PoweredStaves.staffFor(weapon)?.zorya == true) {
                gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.seq(if (pawn.appearance.gender.isMale()) 15141 else 15148)?.let { return it }
            }
            // N630 (17-11, bot trace screens\N630\looks-2259): the attack looks a DMM2 corrupted / (Deadman) weapon up through its presentation
            // base, the block did not -> Corrupted voidwaker blocked with the 667 HD sequence 15074. Same base for both.
            val lookId = if (weapon == -1) weapon else gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.presentationBase(weapon)
            gg.rsmod.plugins.content.items.osrs.OsrsWeaponLooks.blockAnimation(lookId)?.let { return it }
            // Before the class: the gloves are classed as a mace and blocked as one. The own block of 667, with the feet on the ground (QueenPetTool).
            if (lookId in BOXING_GLOVES) return gg.rsmod.plugins.content.skills.summoning.PetShapes.motion("boxing_block") ?: Anims.BLOCK_BOXING_GLOVES
            val weaponAnimation = weapon.let { CombatAnimation.getItemAnimation(it, weaponType = pawn.getWeaponType()) }
            if (weaponAnimation != null) {
                return weaponAnimation.blockAnimation.id
            }
            return when {
                pawn.hasEquipped(EquipmentType.SHIELD, *BOOKS) -> Anims.BLOCK_BOTH_HANDS
                pawn.hasEquipped(EquipmentType.WEAPON, Items.SLED_4084) -> Anims.BLOCK_SLED
                pawn.hasEquipped(EquipmentType.WEAPON, Items.BASKET_OF_EGGS) -> Anims.BLOCK_BASKET_EGGS
                pawn.hasEquipped(EquipmentType.SHIELD, *DEFENDERS) -> Anims.BLOCK_DEFENDER
                pawn.getEquipment(EquipmentType.SHIELD) != null -> Anims.BLOCK_SHIELD // If wearing any shield, this animation is
                // used

                pawn.hasEquipped(EquipmentType.WEAPON, *GODSWORDS) -> Anims.BLOCK_GODSWORD
                pawn.hasEquipped(EquipmentType.WEAPON, Items.ZAMORAKIAN_SPEAR) -> Anims.BLOCK_ZAMORAKIAN_SPEAR

                pawn.hasWeaponType(WeaponType.DAGGER) -> Anims.BLOCK_LOW
                pawn.hasWeaponType(WeaponType.LONG_SWORD) -> Anims.BLOCK_LONGSWORD
                pawn.hasWeaponType(WeaponType.PICKAXE, WeaponType.CLAWS) -> Anims.BLOCK_PICKAXE
                pawn.hasWeaponType(WeaponType.MACE) -> Anims.BLOCK_MACE
                pawn.hasWeaponType(WeaponType.TWO_HANDED) -> Anims.BLOCK_GODSWORD
                pawn.hasWeaponType(WeaponType.STAFF) || pawn.hasWeaponType(WeaponType.SCEPTRE) -> Anims.BLOCK_BOTH_HANDS
                pawn.hasWeaponType(WeaponType.BOW) -> Anims.BLOCK_UNARMED
                pawn.hasWeaponType(WeaponType.SPEAR, WeaponType.HALBERD, WeaponType.SCYTHE) -> Anims.BLOCK_SPEAR
                pawn.hasWeaponType(WeaponType.WHIP) -> Animations.WHIP.block.id // OSRS whip block 1659
                pawn.hasWeaponType(WeaponType.SLING) -> Anims.BLOCK_WHIP
                else -> Anims.BLOCK_UNARMED
            }
        }
        throw IllegalArgumentException("Invalid block animation for $pawn")
    }

    fun getAttackStyle(pawn: Pawn): WeaponStyle {
        if (pawn.entityType.isNpc) {
            return (pawn as Npc).weaponStyle
        }
        if (pawn is Player) {
            val style = pawn.getAttackStyle()
            val option = getCombatStyle(style)
            val data = getWeaponType(pawn)?.let { WeaponCombatData.getAttackStyleType(it, option) }
            if (data != null) {
                return data.weaponStyle
            }
            // The OSRS "Spell" boxes set the style varp to Autocast.AUTOCAST_STYLE, which a staff's 3-style table does not have.
            // OSRS Wiki "Attack styles": "Unlike other combat styles and powered staves, autocasting does not give invisible bonuses."
            // Throwing here aborted every npc attack on an autocasting player mid-swing (live log 2026-09-25 "Invalid attack style").
            return WeaponStyle.NONE
        }
        throw IllegalArgumentException("Invalid attack style for $pawn")
    }

    fun getCombatStyle(pawn: Pawn): StyleType {
        if (pawn.entityType.isNpc) {
            return (pawn as Npc).combatDef.attackStyleType
        }
        if (pawn is Player) {
            styleData(pawn)?.let { return it.styleType }
        }
        throw IllegalArgumentException("Invalid combat style for $pawn")
    }

    fun getXpMode(player: Player): XpMode {
        styleData(player)?.let { return it.xpMode }
        throw IllegalArgumentException("Invalid xp mode for $player")
    }

    /**
     * The wielded weapon's entry for the style varp. A varp value the weapon has no entry for (set by a script or test, or left by
     * a weapon swapped between equip sync and the swing) resolves the way an equip does ([Autocast.validStyle]: 4th box -> 3rd,
     * else the 1st) instead of throwing and aborting the swing (conformance crash 2026-09-29 "Invalid combat style" at the
     * attack animation). [getAttackStyle] keeps its own rule: the autocast box gives no invisible bonus.
     */
    private fun styleData(player: Player): AttackStyleData? {
        val type = getWeaponType(player) ?: return null
        val style = player.getAttackStyle()
        return WeaponCombatData.getAttackStyleType(type, getCombatStyle(style))
            ?: WeaponCombatData.getAttackStyleType(type, getCombatStyle(gg.rsmod.plugins.content.combat.magic.Autocast.validStyle(player, style)))
    }
}
