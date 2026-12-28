package gg.rsmod.plugins.content.areas.wilderness.bosses

import gg.rsmod.game.model.LookAnims
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/**
 * N522 bundle 3b: the OSRS revenants of the OSRS Revenant Caves (imported as their own npcs, OsrsNpcImportTool batch rev-caves, so
 * the matching rev-667 revenant species also use this drop table).
 *
 * Stats: OSRS Wiki infobox per revenant (2026-11-02). Spawns: the wiki LocLines (mapID 26, plane 0). Fight - OSRS Wiki "Revenants":
 * all three styles, "favour the style you are weakest against", heal below 50%, the magic attack also hits up to 10 more players
 * on the target's tile. The style choice is the one the rev-667 revenants already use ([gg.rsmod.plugins.content.areas.wilderness
 * .Revenants]): magic, unless the target protects from magic - then melee or ranged by the lower defence bonus. Projectiles, gfx and
 * the heal (1/5 per attack below half, +1/4 of the hitpoints, gfx 1221): Kronos-184 activities/miscpvm/Revenant.java (ranged 206 ->
 * 3201, magic 1415 -> 3202, magic impact 1454 -> 3203, heal 1221 -> 3204; OsrsFxImportTool batch rev-caves). Attack / defend / death
 * sequences: Kronos data/npcs/combat per monster (hobgoblin: RuneLite gameval HOBGOBLIN_*), imported in the same npc batch.
 *
 * Drops - OSRS Wiki "Template:Revenants/Drops" (DropLogProject, Jagex data), per combat level: A = floor(2200 / floor(sqrt(cb))),
 * B = 15 + floor((cb + 60)^2 / 200). Each kill: ether always; one roll in A - 1 on the rare table (the uniques, 1 / 26.667, and the
 * statuette table out of 40), min(A, B) - 1 on the 198-weight table, the rest coins (only below level 132); the blighted table at
 * 100 / (250 - cb); no looting bag (N424 / N561: out of the game). Owner decision N522: the six ancient artefacts are OUR Deadman emblems - by rank, emblem ->
 * tier 1, totem 2, statuette 3, medallion 4, effigy 5, relic 6. Unskulled off-task rates. Champion scrolls are unavailable.
 */
object RevenantCaveRevenants {
    const val GFX_RANGED = 3201 // OSRS 206
    const val GFX_MAGIC = 3202 // OSRS 1415
    const val GFX_MAGIC_HIT = 3203 // OSRS 1454
    const val GFX_HEAL = 3204 // OSRS 1221

    /**
     * OSRS Wiki "Revenants" (21 April 2021 change): "Revenants now heal when below half health, but cannot heal again for 15 ticks
     * (9 seconds), and heal anywhere from 8-36 times. They will still heal when below half health if available." The heal amount (+1/4
     * of the hitpoints) is the Kronos donor's; the wiki gives none. The count is rolled per life ([resetHeals] on spawn).
     */
    const val HEAL_COOLDOWN = 15
    val HEAL_COUNT = 8..36
    val HEALS_LEFT = gg.rsmod.game.model.attr.AttributeKey<Int>()
    val LAST_HEAL_CYCLE = gg.rsmod.game.model.attr.AttributeKey<Int>()

    fun resetHeals(npc: Npc) {
        npc.attr.remove(HEALS_LEFT)
        npc.attr.remove(LAST_HEAL_CYCLE)
    }

    fun mayHeal(npc: Npc): Boolean {
        if (npc.getCurrentLifepoints() >= npc.getMaximumLifepoints() / 2) return false
        if (!npc.attr.has(HEALS_LEFT)) npc.attr[HEALS_LEFT] = npc.world.random(HEAL_COUNT)
        if ((npc.attr[HEALS_LEFT] ?: 0) <= 0) return false
        val last = npc.attr[LAST_HEAL_CYCLE] ?: return true
        return npc.world.currentCycle - last >= HEAL_COOLDOWN
    }
    const val GFX_SPLASH = 85

    const val MAGIC_EXTRA_TARGETS = 10

    data class Rev(
        val id: Int,
        val name: String,
        val combat: Int,
        val hp: Int,
        val att: Int, val str: Int, val def: Int, val mage: Int, val range: Int,
        val attBns: Int, val strBns: Int, val aMagic: Int, val mBns: Int, val aRange: Int, val rngBns: Int,
        val dStab: Int, val dSlash: Int, val dCrush: Int, val dMagic: Int, val dRange: Int,
        val maxHit: Int,
        val speed: Int,
        val respawn: Int,
        val melee: StyleType,
        val attack: Int, val defend: Int, val death: Int,
        val spawns: List<Tile>,
    )

    // name, combat, hp, att str def mage range, attbns strbns amagic mbns arange rngbns, dstab dslash dcrush dmagic dstandard, max, speed, respawn
    val REVS =
        listOf(
            Rev(Npcs.REVENANT_IMP_OSRS, "Revenant imp", 7, 10, 5, 5, 4, 9, 5, 0, 0, 5, 0, 0, 0, 0, 0, 0, 5, 0, 2, 5, 33, StyleType.STAB,
                16142, 16143, 16144, listOf(Tile(3212, 10196), Tile(3218, 10188), Tile(3197, 10070), Tile(3203, 10075))),
            Rev(Npcs.REVENANT_GOBLIN_OSRS, "Revenant goblin", 15, 14, 13, 14, 14, 12, 15, 6, 8, 37, 12, 21, 12, 25, 28, 31, 1, 31, 3, 5, 83, StyleType.CRUSH,
                15643, 15642, 15641, listOf(Tile(3221, 10065), Tile(3226, 10074))),
            Rev(Npcs.REVENANT_PYREFIEND_OSRS, "Revenant pyrefiend", 52, 48, 60, 40, 33, 67, 40, 0, 0, 0, 0, 0, 0, 45, 40, 50, 15, 10, 5, 5, 60, StyleType.CRUSH,
                15646, 15645, 15644, listOf(Tile(3169, 10158), Tile(3184, 10151), Tile(3248, 10152), Tile(3254, 10141))),
            Rev(Npcs.REVENANT_HOBGOBLIN_OSRS, "Revenant hobgoblin", 60, 72, 50, 50, 41, 55, 60, 20, 24, 5, 0, 25, 0, 65, 60, 68, 30, 50, 8, 4, 50, StyleType.SLASH,
                16145, 16146, 16147, listOf(Tile(3240, 10096), Tile(3246, 10104))),
            Rev(Npcs.REVENANT_CYCLOPS_OSRS, "Revenant cyclops", 82, 110, 60, 73, 49, 65, 70, 53, 64, 0, 0, 0, 0, 110, 130, 135, 10, 135, 16, 6, 50, StyleType.CRUSH,
                16148, 16149, 16150, listOf(Tile(3167, 10195), Tile(3175, 10183))),
            Rev(Npcs.REVENANT_HELLHOUND_OSRS, "Revenant hellhound", 90, 80, 76, 80, 80, 104, 80, 38, 40, 30, 0, 0, 0, 98, 140, 142, 62, 140, 14, 5, 50, StyleType.STAB,
                16151, 16152, 16153, listOf(Tile(3240, 10160), Tile(3249, 10175))),
            Rev(Npcs.REVENANT_DEMON_OSRS, "Revenant demon", 98, 80, 83, 76, 80, 120, 80, 30, 50, 50, 24, 40, 30, 124, 118, 130, 85, 90, 15, 5, 50, StyleType.CRUSH,
                16154, 16155, 16156, listOf(Tile(3152, 10112), Tile(3169, 10115), Tile(3179, 10201), Tile(3186, 10191))),
            Rev(Npcs.REVENANT_ORK_OSRS, "Revenant ork", 105, 105, 99, 100, 60, 110, 130, 60, 55, 0, 0, 50, 0, 118, 150, 146, 50, 148, 20, 5, 27, StyleType.SLASH,
                16157, 16158, 16159, listOf(Tile(3216, 10128), Tile(3230, 10133), Tile(3207, 10093), Tile(3221, 10095))),
            Rev(Npcs.REVENANT_DARK_BEAST_OSRS, "Revenant dark beast", 120, 140, 93, 110, 80, 130, 135, 65, 60, 0, 0, 45, 45, 113, 152, 155, 70, 158, 23, 5, 27, StyleType.CRUSH,
                15658, 15659, 15660, listOf(Tile(3200, 10166), Tile(3214, 10164))),
            Rev(Npcs.REVENANT_KNIGHT_OSRS, "Revenant knight", 126, 143, 100, 119, 80, 146, 146, 69, 71, 55, 30, 55, 45, 145, 200, 180, 95, 190, 27, 5, 20, StyleType.SLASH,
                15783, 15706, 15707, listOf(Tile(3209, 10216), Tile(3228, 10221))),
            Rev(Npcs.REVENANT_DRAGON_OSRS, "Revenant dragon", 135, 155, 106, 126, 87, 150, 151, 72, 78, 61, 35, 60, 51, 143, 206, 188, 101, 197, 30, 5, 20, StyleType.SLASH,
                16160, 16161, 15612, listOf(Tile(3230, 10201), Tile(3244, 10198))),
        )

    /**
     * UITERLIJK-667 (owner 28-12-2026): "de 667 precies op de plekken van waar de osrs nu staan en de osrs versies verwijder je uit de map maar
     * mochten we laterterug zetten dan kan dat". true = the caves are filled with the npcs that have the rev-667 revenant model
     * ([LOOK]: copies of the OSRS npcs, same fight, drops, size and level); false = the OSRS ones stand there again. Nothing else to change.
     * Later that day he chose "OSRS-revenants" (his question: "kun je de osrs revenant behouden"), so it is off; the copies stay in the cache.
     */
    const val REVENANTS_667 = false

    /** OSRS revenant -> its copy with the rev-667 look (`data/cfg/look667/newnpcs.tsv`). */
    val LOOK: Map<Int, Int> = LookAnims.copies()

    /** The npc of [rev] that stands in the caves. */
    fun onMap(rev: Rev): Int = LOOK[rev.id]?.takeIf { REVENANTS_667 } ?: rev.id

    /** Both npcs of [rev]: they fight, drop and count the same. */
    fun npcsOf(rev: Rev): List<Int> = listOfNotNull(rev.id, LOOK[rev.id])

    /** The rev-667 revenants cast and shoot with movements of their own (magic, ranged); the OSRS ones have one attack sequence. */
    private val LOOK_CASTS: Map<Int, Pair<Int, Int>> =
        mapOf(
            Npcs.REVENANT_IMP_OSRS to (Anims.REVENANT_IMP_MAGE_ATTACK to Anims.REVENANT_IMP_RANGED_ATTACK),
            Npcs.REVENANT_GOBLIN_OSRS to (Anims.REVENANT_GOBLIN_MAGE_ATTACK to Anims.REVENANT_GOBLIN_RANGED_ATTACK),
            Npcs.REVENANT_PYREFIEND_OSRS to (Anims.REVENANT_FIEND_MAGE_ATTACK to Anims.REVENANT_FIEND_RANGED_ATTACK),
            Npcs.REVENANT_HOBGOBLIN_OSRS to (Anims.REVENANT_HOBGOBLIN_MAGE_ATTACK to Anims.REVENANT_HOBGOBLIN_RANGED_ATTACK),
            Npcs.REVENANT_CYCLOPS_OSRS to (Anims.REVENANT_CYCLOPS_MAGE_ATTACK to Anims.REVENANT_CYCLOPS_RANGED_ATTACK),
            Npcs.REVENANT_HELLHOUND_OSRS to (Anims.REVENANT_HELLHOUND_MAGE_ATTACK to Anims.REVENANT_HELLHOUND_RANGED_ATTACK),
            Npcs.REVENANT_DEMON_OSRS to (Anims.REVENANT_DMEON_MAGE_ATTACK to Anims.REVENANT_DEMON_RANGED_ATTACK),
            Npcs.REVENANT_ORK_OSRS to (Anims.REVENANT_ORK_MAGE_ATTACK to Anims.REVENANT_ORK_RANGED_ATTACK),
            Npcs.REVENANT_DARK_BEAST_OSRS to (Anims.REVENANT_DARK_BEAST_MAGE_ATTACK to Anims.REVENANT_DARK_BEAST_RANGED_ATTACK),
            Npcs.REVENANT_KNIGHT_OSRS to (Anims.REVENANT_KNIGHT_MAGE_ATTACK to Anims.REVENANT_KNIGHT_RANGED_ATTACK),
            Npcs.REVENANT_DRAGON_OSRS to (Anims.REVENANT_DRAGON_PROJ to Anims.REVENANT_DRAGON_PROJ),
        )

    fun attackAnim(npc: Int, rev: Rev, style: CombatClass): Int =
        if (npc == rev.id) rev.attack
        else when (style) {
            CombatClass.MAGIC -> LOOK_CASTS.getValue(rev.id).first
            CombatClass.RANGED -> LOOK_CASTS.getValue(rev.id).second
            else -> rev.attack // [LookAnims] shows the rev-667 melee attack for it
        }

    val BY_ID: Map<Int, Rev> = REVS.flatMap { rev -> npcsOf(rev).map { it to rev } }.toMap()

    /**
     * SPELER-20261224-3 / -5 (owner: "rev imps geen geluiden", "alle revenants hebben geen attack geluiden", "echte osrs geluiden"):
     * attack / defend / death sound per revenant. An OSRS revenant fights with the sounds of the monster whose body it has - donor
     * Zenyte (near-reality cache/data/npcs/combat/<osrs id>.npc.json): 7931 goblin block 472, 7932 pyrefiend block 698 / death 697,
     * 7934 cyclops 448 / 451 / 450, 7935 hellhound 912 / 909 / 911. These synth ids are the same sounds in the 667 and the OSRS
     * cache (index 4, same lengths, measured 24-12). The donor's goblin and hobgoblin rows are shifted (attack 696 = the pyrefiend's,
     * "death" 469 = the goblin's attack), so those two take the goblin's own 469 / 472 / 471. The donor has no sounds for the imp,
     * demon, ork, dark beast, knight and dragon: by the same rule they take their monster's row of data/cfg/npcs/combat-sounds.json
     * (imp 708, lesser demon 82, ork 6271, dark beast 2783, black knight 178, green dragon 4677) - ADAPTED, no source names them.
     */
    class Sounds(val attack: Int, val defend: Int, val death: Int)

    val SOUNDS: Map<Int, Sounds> =
        mapOf(
            Npcs.REVENANT_IMP_OSRS to Sounds(534, 536, 535),
            Npcs.REVENANT_GOBLIN_OSRS to Sounds(469, 472, 471),
            Npcs.REVENANT_PYREFIEND_OSRS to Sounds(696, 698, 697),
            Npcs.REVENANT_HOBGOBLIN_OSRS to Sounds(469, 472, 471),
            Npcs.REVENANT_CYCLOPS_OSRS to Sounds(448, 451, 450),
            Npcs.REVENANT_HELLHOUND_OSRS to Sounds(912, 909, 911),
            Npcs.REVENANT_DEMON_OSRS to Sounds(397, 399, 403),
            Npcs.REVENANT_ORK_OSRS to Sounds(449, 451, 450),
            Npcs.REVENANT_DARK_BEAST_OSRS to Sounds(389, 391, 390),
            Npcs.REVENANT_KNIGHT_OSRS to Sounds(2503, 15, 512),
            Npcs.REVENANT_DRAGON_OSRS to Sounds(408, 410, -1),
        )
    val ids: IntArray = BY_ID.keys.toIntArray()

    // ------------------------------------------------------------------ drops

    fun a(cb: Int): Int = floor(2200.0 / floor(sqrt(cb.toDouble()))).toInt()

    fun b(cb: Int): Int = 15 + ((cb + 60) * (cb + 60)) / 200

    /** Ether: "Revenant ether is only dropped in even quantity amounts", 2 .. (floor(sqrt(cb)) + 1) * 2. */
    fun maxEther(cb: Int): Int = (floor(sqrt(cb.toDouble())).toInt() + 1) * 2

    fun maxCoins(cb: Int): Int = 1 + 25 * floor(sqrt(cb.toDouble())).toInt()

    fun emblem(tier: Int): Int = DeadmanEmblem.FIRST_EMBLEM + tier - 1

    /**
     * The rare table. Unskulled: uniques 1/26.667 (avarice 2/5, each wilderness weapon 1/5) and the statuette table out of 40 (x10:
     * 390 + 15 = 405). Skulled (OSRS Wiki: "uniques nearly doubled", the template's alternative rarities): uniques 1/14.667 and the
     * statuette table out of 22 without the dragon med helm (x10 per 22: 220 + 15 = 235, the uniques 15/235 = 1/15.67 ~ 1/14.667).
     */
    fun rareTable(skulled: Boolean) =
        if (skulled) rareSkulled else rareUnskulled

    // Template:Revenants/Drops oldid=15089327 (N522-WILDERNESS-ONDERZOEK 1.3): the artefact ("statuette") roll is its own table out of
    // 40 (skulled 22, no dragon med helm), taken on the 1/A rare slot; the uniques are a separate roll (below). Before 2026-11-04 both
    // shared one 405 / 235 table, which gave 1/27 instead of 1/26.667 and 60/405 instead of 6/40.
    private val rareSkulled =
        DropTableFactory.build {
            main {
                total(22)
                // The six ancient artefacts are our Deadman emblems (owner decision N522), by rank; the 667 revenants share this table.
                obj(emblem(1), slots = 1) // ancient emblem 1/22 skulled
                obj(emblem(2), slots = 4) // ancient totem
                obj(emblem(3), slots = 2) // ancient statuette
                obj(emblem(4), slots = 1) // ancient medallion
                obj(emblem(5), slots = 1) // ancient effigy
                obj(emblem(6), slots = 1) // ancient relic
                obj(Items.ANCIENT_CRYSTAL, slots = 3)
                obj(Items.MAGIC_SEED, 2..6, slots = 4)
                obj(Items.YEW_SEED, 2..6, slots = 4)
                nothing(1) // the skulled lines sum to 21/22
            }
        }

    private val rareUnskulled =
        DropTableFactory.build {
            main {
                total(40)
                obj(emblem(1), slots = 6) // ancient emblem 6/40
                obj(emblem(2), slots = 4) // ancient totem 4/40
                obj(emblem(3), slots = 2) // ancient statuette 2/40
                obj(emblem(4), slots = 1) // ancient medallion 1/40
                obj(emblem(5), slots = 1) // ancient effigy 1/40
                obj(emblem(6), slots = 1) // ancient relic 1/40
                obj(Items.ANCIENT_CRYSTAL, slots = 3)
                obj(Items.MAGIC_SEED, 2..6, slots = 4)
                obj(Items.YEW_SEED, 2..6, slots = 4)
                obj(Items.DRAGON_MED_HELM, slots = 13)
                nothing(1) // the lines sum to 39/40
            }
        }

    /**
     * The uniques roll per kill (same template): unskulled 1/(A x 26.667) = 3/(80A), skulled 1/(A x 14.667) = 3/(44A); on a revenant
     * Slayer task 1/(A x 5.333) = 3/(16A) and skulled 1/(A x 2.933) = 15/(44A). Of a unique the Amulet of avarice is 2/5 and each
     * wilderness weapon 1/5, so the four lines take 6 + 3 + 3 + 3 = 15 slots of [uniqueTotal].
     */
    fun uniqueTotal(a: Int, skulled: Boolean, onTask: Boolean): Int =
        when {
            onTask && skulled -> 44 * a
            onTask -> 80 * a
            skulled -> 220 * a
            else -> 400 * a
        }

    /**
     * The 198-weight table ("mediocre" in the wiki template). [note] turns an item into its banknote: the Amulet of avarice notes
     * the drops in the Revenant Caves "except secondary supply rolls and uniques".
     */
    fun standardTable(note: (Int) -> Int) =
        DropTableFactory.build {
            main {
                total(198)
                obj(note(Items.BRACELET_OF_ETHEREUM_UNCHARGED), slots = 30)
                obj(note(Items.BATTLESTAFF), quantity = 4, slots = 10)
                obj(note(Items.RUNE_FULL_HELM), quantity = 2, slots = 4)
                obj(note(Items.RUNE_PLATEBODY), quantity = 2, slots = 4)
                obj(note(Items.RUNE_PLATELEGS), quantity = 2, slots = 4)
                obj(note(Items.RUNE_KITESHIELD), quantity = 2, slots = 4)
                obj(note(Items.RUNE_WARHAMMER), quantity = 2, slots = 4)
                obj(note(Items.DRAGON_PLATELEGS), 1..2, slots = 1)
                obj(note(Items.DRAGON_PLATESKIRT), 1..2, slots = 1)
                obj(note(Items.DRAGON_DAGGER), quantity = 2, slots = 2)
                obj(note(Items.DRAGON_LONGSWORD), quantity = 2, slots = 2)
                obj(note(Items.DRAGON_BOLT_TIPS), 20..40, slots = 6) // OSRS "Dragonstone bolt tips" 9193
                obj(note(Items.ONYX_BOLT_TIPS), 3..6, slots = 6)
                obj(note(Items.LAW_RUNE), 20..45, slots = 10)
                obj(note(Items.DEATH_RUNE), 30..60, slots = 10)
                obj(note(Items.BLOOD_RUNE), 50..100, slots = 10)
                obj(note(Items.COAL_NOTED), 30..60, slots = 12)
                obj(note(Items.ADAMANT_BAR), 4..6, slots = 12)
                obj(note(Items.RUNITE_ORE), 2..4, slots = 8)
                obj(note(Items.RUNE_BAR), 2..3, slots = 6)
                obj(note(Items.BLACK_DRAGONHIDE), quantity = 4, slots = 8)
                obj(note(Items.MAHOGANY_PLANK_NOTED), 8..16, slots = 6)
                obj(note(Items.BLIGHTED_MANTA_RAY), 10..15, slots = 8)
                obj(note(Items.YEW_LOGS_NOTED), 20..40, slots = 8)
                obj(note(Items.MAGIC_LOGS_NOTED), 8..16, slots = 4)
                obj(note(Items.UNCUT_DRAGONSTONE), 2..5, slots = 2)
                obj(note(Items.BLIGHTED_SUPER_RESTORE4), 1..3, slots = 6)
                obj(Items.REVENANT_CAVE_TELEPORT, 1..5, slots = 10)
            }
        }

    /**
     * The full table of one revenant at combat level [cb], for the killing (or viewing) player: skulled -> the skulled rare table,
     * Amulet of avarice -> noted standard drops, bracelet absorbing -> the ether goes into the bracelet ([RevenantGear.absorbEther]).
     */
    fun table(cb: Int) =
        DropTableFactory.build {
            val skulled = gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled(player)
            val avarice = RevenantGear.wearsAvarice(player)
            val defs = player.world.definitions
            val note: (Int) -> Int = { id -> if (avarice) gg.rsmod.game.model.item.Item(id).toNoted(defs).id else id }
            if (!RevenantGear.absorbsEther(player)) {
                guaranteed {
                    obj(Items.REVENANT_ETHER, 2..maxEther(cb), step = 2)
                }
            }
            main {
                val a = a(cb)
                val m = min(a, b(cb))
                total(a)
                table(rareTable(skulled), slots = 1)
                table(standardTable(note), slots = m - 1)
                if (a > m) obj(Items.COINS_995, 1..maxCoins(cb), slots = a - m)
            }
            table("uniques") {
                val onTask = player.getSlayerAssignment() == gg.rsmod.game.model.combat.SlayerAssignment.REVENANT &&
                    (player.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] ?: 0) > 0
                total(uniqueTotal(a(cb), skulled, onTask))
                obj(Items.AMULET_OF_AVARICE, slots = 6)
                obj(Items.CRAWS_BOW_U, slots = 3)
                obj(Items.THAMMARONS_SCEPTRE_U, slots = 3)
                obj(Items.VIGGORAS_CHAINMACE_U, slots = 3)
            }
            table("blighted") {
                total(250 - cb)
                obj(Items.BLIGHTED_ANCIENT_ICE_SACK, 1..10, slots = 10)
                obj(Items.BLIGHTED_ENTANGLE_SACK, 1..10, slots = 20)
                obj(Items.BLIGHTED_TELEPORT_SPELL_SACK, 1..10, slots = 10)
                obj(Items.BLIGHTED_VENGEANCE_SACK, 1..10, slots = 10)
                obj(Items.BLIGHTED_MANTA_RAY, 1..2, slots = 15)
                obj(Items.BLIGHTED_ANGLERFISH, 1..2, slots = 15)
                obj(Items.BLIGHTED_KARAMBWAN, 1..2, slots = 10)
                obj(Items.BLIGHTED_SUPER_RESTORE4, slots = 5)
                obj(Items.REVENANT_CAVE_TELEPORT, slots = 5)
                nothing(150 - cb)
            }
        }

    /** One even ether amount 2 .. [maxEther] (the wiki note), uniformly - the same roll as the table's step-2 line. */
    fun rollEther(cb: Int): Int = 2 + 2 * (0..(maxEther(cb) - 2) / 2).random()

    fun dropLoot(npc: Npc, killer: Player, combatLevel: Int) {
        DropTableFactory.getDrop(npc.world, killer, npc.id, npc.tile)
        if (RevenantGear.absorbsEther(killer)) {
            RevenantGear.absorbEther(killer, rollEther(combatLevel), npc.tile)
        }
    }

    // ------------------------------------------------------------------ fight

    object Combat : CombatScript() {
        override val ids = RevenantCaveRevenants.ids

        enum class Style { MELEE, RANGED, MAGIC }

        /** Magic, unless the target protects from magic; then melee or ranged by its lower defence (rev-667 revenant rule). */
        fun chooseStyle(protectsMagic: Boolean, stabDef: Int, rangedDef: Int): Style =
            when {
                !protectsMagic -> Style.MAGIC
                stabDef <= rangedDef -> Style.MELEE
                else -> Style.RANGED
            }

        override suspend fun handleSpecialCombat(it: QueueTask) {
            val npc = it.npc
            val rev = BY_ID[npc.id] ?: return
            var target = npc.getCombatTarget() ?: return
            while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
                npc.facePawn(target)
                val style =
                    if (target is Player) {
                        chooseStyle(target.isProtectedFrom(CombatClass.MAGIC), target.getBonus(BonusSlot.DEFENCE_STAB), target.getBonus(BonusSlot.DEFENCE_RANGED))
                    } else {
                        Style.MAGIC
                    }
                val distance = if (style == Style.MELEE) 1 else 5
                if (npc.moveToAttackRange(it, target, distance = distance, projectile = style != Style.MELEE)) {
                    if (mayHeal(npc)) {
                        heal(npc)
                    } else {
                        when (style) {
                            Style.MELEE -> melee(npc, rev, target)
                            Style.RANGED -> ranged(npc, rev, target)
                            Style.MAGIC -> magic(npc, rev, target)
                        }
                    }
                }
                npc.postAttackLogic(target)
                it.wait(npc.combatDef.attackSpeed)
                target = npc.getCombatTarget() ?: break
            }
            npc.resetFacePawn()
            npc.removeCombatTarget()
        }

        private fun heal(npc: Npc) {
            npc.attr[HEALS_LEFT] = (npc.attr[HEALS_LEFT] ?: 0) - 1
            npc.attr[LAST_HEAL_CYCLE] = npc.world.currentCycle
            npc.graphic(GFX_HEAL)
            npc.setCurrentLifepoints((npc.getCurrentLifepoints() + npc.getMaximumLifepoints() / 4).coerceAtMost(npc.getMaximumLifepoints()))
        }

        private fun damage(target: Pawn, max: Int): Double =
            if (target is Player) RevenantGear.revenantMaxHitAgainst(target, max) else max.toDouble()

        private fun melee(npc: Npc, rev: Rev, target: Pawn) {
            npc.prepareAttack(CombatClass.MELEE, rev.melee, WeaponStyle.ACCURATE)
            npc.animate(attackAnim(npc.id, rev, CombatClass.MELEE))
            val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
            npc.dealHit(target = target, maxHit = damage(target, rev.maxHit), landHit = land, delay = 1, hitType = HitType.MELEE)
        }

        private fun ranged(npc: Npc, rev: Rev, target: Pawn) {
            npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
            npc.animate(attackAnim(npc.id, rev, CombatClass.RANGED))
            npc.world.spawn(npc.createProjectile(target, GFX_RANGED, startHeight = 30, endHeight = 31, angle = 10, steepness = 15, delay = 41, lifespan = 41 + 51))
            val delay = RangedCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
            val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
            npc.dealHit(target = target, maxHit = damage(target, rev.maxHit), landHit = land, delay = delay, hitType = HitType.RANGE)
        }

        /** Also hits up to 10 more players standing on the target's tile (OSRS Wiki "Revenants"). */
        private fun magic(npc: Npc, rev: Rev, target: Pawn) {
            npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
            npc.animate(attackAnim(npc.id, rev, CombatClass.MAGIC))
            val delay = MagicCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile())
            val victims = arrayListOf(target)
            npc.world.players.forEach { p ->
                if (victims.size <= MAGIC_EXTRA_TARGETS && p !== target && p.isOnline && !p.isDead() && p.tile.sameAs(target.tile)) victims += p
            }
            victims.forEach { v ->
                npc.world.spawn(npc.createProjectile(v, GFX_MAGIC, startHeight = 43, endHeight = 31, angle = 10, steepness = 15, delay = 41, lifespan = 41 + 56))
                val land = MagicCombatFormula.getAccuracy(npc, v) >= npc.world.randomDouble()
                npc.dealHit(target = v, maxHit = damage(v, rev.maxHit), landHit = land, delay = delay, hitType = HitType.MAGIC, onHit = {
                    if (land) v.graphic(GFX_MAGIC_HIT, height = 124) else v.graphic(GFX_SPLASH, height = 124)
                })
            }
        }
    }
}
