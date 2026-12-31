package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.GUARANTEED_TABLE_NAME
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import java.lang.ref.WeakReference

/**
 * OSRS-ONTBREKEND-2012/13 (nachtlijst 20-12): superior Slayer monsters (OSRS Wiki 'Superior slayer monster', Zenyte/Near-Reality
 * SuperiorNPC). With the Slayer reward 'Bigger and Badder' (50 points) a Slayer task kill has a 1/200 chance to bring the superior
 * version of the killed monster on the spot; it is the player's own (only he sees and fights it), counts as a task kill and gives the
 * superior's Slayer xp. Loot: a roll on the superior table (1/(200 - (slayer level + 55)^2 / 125): 3/8 dust battlestaff, 3/8 mist
 * battlestaff, 1/8 imbued heart, 1/8 eternal gem) plus three rolls of the monster it came from (the always-drops once). It leaves
 * after 200 ticks without a fight, or 50 ticks with its player more than 16 tiles away.
 *
 * Stats: the OSRS cache (import tx-20261220-090757 dropped them, so here; hitpoints x10). Max hit, bonuses, Slayer level/xp: osrsbox
 * (Near-Reality monsters-complete). Animations: the imported OSRS sequences. Not built: projectiles/gfx (the hit lands after the 2-tick
 * ranged/magic delay as in XFoes), the special protection of the base monster (earmuffs, nose peg, mirror shield, ...).
 */
object SlayerSuperiors {
    /** OWN = its fight is a script of its own (KaruulmCombat). */
    enum class Style { MELEE, MAGIC, RANGED, MELEE_RANGED, MELEE_MAGIC, OWN }

    data class Superior(
        val id: Int,
        val name: String,
        /** Lowercase cache names of the monsters it comes from. */
        val inferiors: Set<String>,
        val assignment: SlayerAssignment,
        val slayerLevel: Int,
        val slayerXp: Double,
        /** attack, strength, defence, magic, ranged, hitpoints (OSRS units). */
        val att: Int, val str: Int, val def: Int, val mag: Int, val rng: Int, val hp: Int,
        val maxHit: Int,
        val style: Style,
        val melee: StyleType = StyleType.CRUSH,
        /** stab, slash, crush, magic, ranged defence bonus. */
        val defence: IntArray = IntArray(5),
        val attackAnim: Int, val blockAnim: Int, val deathAnim: Int,
        /** Second attack animation (Marble gargoyle's ranged throw). */
        val altAnim: Int = -1,
        val species: NpcSpecies? = null,
    )

    val ROSTER: List<Superior> = listOf(
        Superior(15383, "Crushing hand", setOf("crawling hand"), SlayerAssignment.CRAWLING_HAND, 5, 605.0, 45, 42, 14, 1, 1, 55, 5, Style.MELEE,
            attackAnim = 18034, blockAnim = 18035, deathAnim = 18036, species = NpcSpecies.UNDEAD),
        Superior(15384, "Chasm Crawler", setOf("cave crawler"), SlayerAssignment.CAVE_CRAWLER, 10, 600.0, 64, 59, 55, 1, 1, 60, 7, Style.MELEE,
            defence = intArrayOf(41, 43, 23, 24, 20), attackAnim = 18037, blockAnim = 18038, deathAnim = 18039),
        Superior(15385, "Screaming banshee", setOf("banshee"), SlayerAssignment.BANSHEE, 15, 610.0, 65, 61, 56, 1, 1, 61, 7, Style.MELEE,
            defence = intArrayOf(13, 13, 13, 0, 13), attackAnim = 18040, blockAnim = 18041, deathAnim = 18042, species = NpcSpecies.UNDEAD),
        Superior(15386, "Giant rockslug", setOf("rockslug"), SlayerAssignment.ROCK_SLUG, 20, 770.0, 72, 77, 77, 1, 1, 77, 9, Style.MELEE,
            attackAnim = 18043, blockAnim = 18044, deathAnim = 18045),
        Superior(15387, "Cockathrice", setOf("cockatrice"), SlayerAssignment.COCKATRICE, 25, 950.0, 63, 78, 78, 1, 1, 95, 9, Style.MELEE, StyleType.STAB,
            defence = intArrayOf(20, 20, 0, 20, 0), attackAnim = 18046, blockAnim = 18047, deathAnim = 18048),
        Superior(15388, "Flaming pyrelord", setOf("pyrefiend"), SlayerAssignment.PYREFIEND, 30, 1250.0, 98, 65, 52, 1, 1, 125, 7, Style.MELEE,
            defence = intArrayOf(18, 18, 18, 0, 18), attackAnim = 15646, blockAnim = 15645, deathAnim = 15644, species = NpcSpecies.DEMON),
        Superior(15389, "Monstrous basilisk", setOf("basilisk"), SlayerAssignment.BASILISKS, 40, 1700.0, 88, 98, 130, 1, 1, 170, 11, Style.MELEE, StyleType.SLASH,
            defence = intArrayOf(35, 35, 0, 35, 0), attackAnim = 17826, blockAnim = 18049, deathAnim = 17827),
        Superior(15390, "Malevolent Mage", setOf("infernal mage"), SlayerAssignment.INFERNAL_MAGE, 45, 1750.0, 1, 1, 135, 175, 1, 175, 20, Style.MAGIC,
            defence = intArrayOf(0, 0, 0, 75, 0), attackAnim = 15704, blockAnim = 15706, deathAnim = 15707),
        Superior(15391, "Insatiable Bloodveld", setOf("bloodveld"), SlayerAssignment.BLOODVELD, 50, 2900.0, 190, 145, 85, 1, 1, 290, 15, Style.MELEE,
            attackAnim = 18050, blockAnim = 18051, deathAnim = 18052, species = NpcSpecies.DEMON),
        Superior(15392, "Insatiable mutated Bloodveld", setOf("mutated bloodveld"), SlayerAssignment.BLOODVELD, 50, 4100.0, 250, 190, 130, 1, 1, 410, 20, Style.MELEE,
            attackAnim = 18050, blockAnim = 18051, deathAnim = 18052, species = NpcSpecies.DEMON),
        Superior(15393, "Vitreous Jelly", setOf("jelly"), SlayerAssignment.JELLY, 52, 1900.0, 170, 150, 220, 150, 1, 190, 17, Style.MELEE,
            attackAnim = 15654, blockAnim = 15653, deathAnim = 15655),
        Superior(15394, "Cave abomination", setOf("cave horror"), SlayerAssignment.CAVE_HORRORS, 58, 1300.0, 230, 195, 142, 230, 1, 130, 24, Style.MELEE,
            attackAnim = 15649, blockAnim = 15647, deathAnim = 15648),
        Superior(15395, "Abhorrent spectre", setOf("aberrant spectre"), SlayerAssignment.ABERRANT_SPECTRE, 60, 2500.0, 1, 1, 180, 300, 1, 250, 31, Style.MAGIC,
            defence = intArrayOf(40, 40, 40, 0, 30), attackAnim = 18054, blockAnim = 16149, deathAnim = 16150, species = NpcSpecies.UNDEAD),
        Superior(15396, "Choke devil", setOf("dust devil"), SlayerAssignment.DUST_DEVIL, 65, 3000.0, 260, 230, 120, 1, 1, 300, 24, Style.MELEE,
            attackAnim = 18055, blockAnim = 18056, deathAnim = 18057),
        Superior(15397, "King kurask", setOf("kurask"), SlayerAssignment.KURASK, 70, 2767.0, 190, 320, 250, 1, 1, 270, 36, Style.MELEE,
            defence = intArrayOf(0, 50, 50, 0, 0), attackAnim = 15649, blockAnim = 15647, deathAnim = 15648),
        Superior(15398, "Nuclear smoke devil", setOf("smoke devil"), SlayerAssignment.SMOKE_DEVILS, 93, 2400.0, 240, 230, 390, 1, 280, 240, 29, Style.RANGED,
            defence = intArrayOf(0, 0, 0, 850, 80), attackAnim = 15666, blockAnim = 15667, deathAnim = 15668),
        Superior(15399, "Marble gargoyle", setOf("gargoyle"), SlayerAssignment.GARGOYLE, 75, 2768.0, 230, 250, 190, 1, 220, 270, 38, Style.MELEE_RANGED, StyleType.SLASH,
            defence = intArrayOf(50, 50, 0, 50, 50), attackAnim = 18058, blockAnim = 18060, deathAnim = 18061, altAnim = 18059),
        Superior(15400, "Night beast", setOf("dark beast"), SlayerAssignment.DARK_BEASTS, 90, 6462.0, 270, 290, 220, 300, 1, 550, 31, Style.MELEE_MAGIC,
            defence = intArrayOf(75, 80, 200, 190, 200), attackAnim = 15658, blockAnim = 15659, deathAnim = 15660),
        Superior(15401, "Greater abyssal demon", setOf("abyssal demon"), SlayerAssignment.ABYSSAL_DEMON, 85, 4200.0, 300, 260, 240, 1, 1, 400, 31, Style.MELEE, StyleType.STAB,
            defence = intArrayOf(50, 50, 50, 0, 50), attackAnim = 15638, blockAnim = 15640, deathAnim = 15639, species = NpcSpecies.DEMON),
        Superior(15402, "Nechryarch", setOf("nechryael", "greater nechryael"), SlayerAssignment.NECHRYAEL, 80, 3280.0, 310, 260, 140, 1, 1, 320, 27, Style.MELEE,
            defence = intArrayOf(30, 30, 30, 0, 30), attackAnim = 16148, blockAnim = 16149, deathAnim = 16150, species = NpcSpecies.DEMON),
        Superior(15403, "Spiked Turoth", setOf("turoth"), SlayerAssignment.TUROTH, 55, 1998.0, 204, 280, 154, 1, 1, 195, 29, Style.MELEE, StyleType.STAB,
            defence = intArrayOf(0, 40, 40, 0, 0), attackAnim = 18062, blockAnim = 18063, deathAnim = 18064),
        // DONOR-2312-KOUREND-MONSTERS: OSRS Wiki 23-12-2026; fight = KaruulmCombat.
        Superior(15411, "Shadow Wyrm", setOf("wyrm"), SlayerAssignment.WYRMS, 62, 3520.0, 300, 180, 125, 160, 125, 290, 28, Style.OWN, StyleType.SLASH,
            defence = intArrayOf(20, 100, 100, 50, 20), attackAnim = 18093, blockAnim = -1, deathAnim = 18095, species = NpcSpecies.DRAGON),
        Superior(15412, "Guardian Drake", setOf("drake"), SlayerAssignment.DRAKES, 84, 7087.0, 270, 280, 200, 300, 240, 590, 35, Style.OWN, StyleType.RANGED,
            defence = intArrayOf(20, 100, 100, 20, 150), attackAnim = 18096, blockAnim = -1, deathAnim = 18098, species = NpcSpecies.DRAGON),
        Superior(15414, "Colossal Hydra", setOf("hydra"), SlayerAssignment.HYDRAS, 95, 8625.0, 1, 1, 100, 250, 250, 750, 34, Style.OWN, StyleType.RANGED,
            defence = intArrayOf(100, 200, 200, 200, 20), attackAnim = 18100, blockAnim = -1, deathAnim = 18103, species = NpcSpecies.DRAGON),
    )

    val BY_ID: Map<Int, Superior> = ROSTER.associateBy { it.id }
    val IDS: IntArray = ROSTER.map { it.id }.toIntArray()
    private val BY_INFERIOR: Map<String, Superior> = ROSTER.flatMap { s -> s.inferiors.map { it to s } }.toMap()

    fun forInferior(name: String): Superior? = BY_INFERIOR[name.lowercase()]

    /** The reward 'Bigger and Badder' (OSRS dbtable 117 row id 35, 50 points, cannot be switched off). */
    const val UNLOCK_NAME = "Bigger and Badder"
    val UNLOCK: AttributeKey<Boolean> get() = SlayerTaskTable.unlockKey(UNLOCK_NAME)

    /** OSRS Wiki: 1/200 per task kill; 1/180 in the Wilderness, on a task from any Slayer master. */
    const val CHANCE = 200
    const val KRYSTILIA_CHANCE = 180

    const val IDLE_TICKS = 200
    const val AWAY_TICKS = 50
    const val AWAY_DISTANCE = 16

    // Unique table items (local ids).
    const val DUST_BATTLESTAFF = 23755
    const val MIST_BATTLESTAFF = 23751
    const val IMBUED_HEART = 25477
    const val ETERNAL_GEM = 26157
    val UNIQUES = listOf(IMBUED_HEART, ETERNAL_GEM, DUST_BATTLESTAFF, MIST_BATTLESTAFF)

    /** The monster the superior came from (its drop table is rolled three times on the kill). */
    val INFERIOR = AttributeKey<Int>()
    private val ACTIVE = AttributeKey<WeakReference<Npc>>()

    /**
     * OSRS Wiki "Superior slayer monster" (Mod Ash, 28 May 2020): two unique tables, each at 1/X with X = 200 - (S + 55)^2 / 125, S = the
     * superior's Slayer level. The first is dust 7/16, mist 7/16, heart 2/16; the second the eternal gem 2/16, otherwise nothing. In
     * sixteenths of X: 7 + 7 + 2 + 2 slots.
     */
    fun uniqueTotal(superior: Superior): Int = Math.round(16.0 * (200.0 - (superior.slayerLevel + 55).let { it * it } / 125.0)).toInt()

    fun registerDrops() {
        ROSTER.forEach { s ->
            val total = uniqueTotal(s)
            DropTableFactory.register(DropTableFactory.build {
                table("superior") {
                    total(total)
                    obj(DUST_BATTLESTAFF, slots = 7)
                    obj(MIST_BATTLESTAFF, slots = 7)
                    obj(IMBUED_HEART, slots = 2)
                    obj(ETERNAL_GEM, slots = 2)
                    nothing(slots = total - 18)
                }
            }, s.id)
        }
    }

    fun active(player: Player): Npc? = player.attr[ACTIVE]?.get()?.takeIf { it.isSpawned() && it.isAlive() }

    /**
     * A Slayer task kill by [player] himself (SlayerExt.handleDecrease): with Bigger and Badder there is a 1/200 chance the killed
     * [npc]'s superior appears where it died. False when nothing spawned.
     */
    fun roll(player: Player, npc: Npc, krystilia: Boolean = player.attr[Krystilia.TASK] == true || npc.tile.getWildernessLevel() > 0): Boolean {
        if (npc.id in BY_ID || npc.owner != null) return false
        if (player.attr[UNLOCK] != true) return false
        val superior = forInferior(npc.def.name) ?: return false
        if (active(player) != null) return false
        if (player.world.random((if (krystilia) KRYSTILIA_CHANCE else CHANCE) - 1) != 0) return false // random(n) is 0..n
        return spawn(player, superior, npc.id, npc.tile)
    }

    fun spawn(player: Player, superior: Superior, inferiorId: Int, tile: gg.rsmod.game.model.Tile): Boolean {
        val world = player.world
        val foe = Npc(player, superior.id, tile, world)
        foe.respawnOverride = false
        foe.attr[INFERIOR] = inferiorId
        if (!world.spawn(foe)) return false
        player.attr[ACTIVE] = WeakReference(foe)
        player.message("<col=ef1020>A superior foe has appeared...")
        foe.attack(player)
        watch(player, foe)
        return true
    }

    /** It leaves after [IDLE_TICKS] without a fight, [AWAY_TICKS] with its player beyond [AWAY_DISTANCE], or when he goes. */
    private fun watch(player: Player, foe: Npc) {
        val world = player.world
        world.queue {
            var idle = 0
            var away = 0
            var hp = foe.getCurrentLifepoints()
            while (foe.isSpawned() && foe.isAlive()) {
                wait(5)
                if (!foe.isSpawned() || !foe.isAlive()) break
                val fighting = foe.getCurrentLifepoints() != hp || foe.getCombatTarget() == player || player.getCombatTarget() == foe
                hp = foe.getCurrentLifepoints()
                idle = if (fighting) 0 else idle + 5
                val far = player.tile.height != foe.tile.height || !player.tile.isWithinRadius(foe.tile, AWAY_DISTANCE)
                away = if (far) away + 5 else 0
                if (!player.isOnline || player.isDead() || idle >= IDLE_TICKS || away >= AWAY_TICKS) {
                    world.remove(foe)
                    if (player.attr[ACTIVE]?.get() === foe) player.attr.remove(ACTIVE)
                    break
                }
            }
        }
    }

    /**
     * The kill's loot: the superior table plus three rolls of the monster it came from; the always-drops (bones, ashes) only
     * once. Handed out as one drop of the superior (Loot Tracker, Collection Log, Drop Viewer).
     */
    fun drop(world: World, player: Player, superior: Npc) {
        val items = mutableListOf<Item>()
        DropTableFactory.getDrop(player, superior.id, rate = DropTableFactory.killRate(player, npcId = superior.id))?.let { items += it }
        val inferior = superior.attr[INFERIOR]
        if (inferior != null && DropTableFactory.hasTable(inferior)) {
            val always = DropTableFactory.tables(player, inferior)?.firstOrNull { it.name == GUARANTEED_TABLE_NAME }
                ?.let { DropTableFactory.guaranteedItems(it).map { item -> item.id }.toSet() }.orEmpty()
            val rate = DropTableFactory.killRate(player, npcId = inferior)
            repeat(3) { roll ->
                val got = DropTableFactory.getDrop(player, inferior, rate = rate).orEmpty()
                items += if (roll == 0) got else got.filterNot { it.id in always }
            }
        }
        if (player.attr[ACTIVE]?.get() === superior) player.attr.remove(ACTIVE)
        DropTableFactory.giveDrop(world, player, superior.id, superior.tile, items)
    }
}

/** The superiors' fight: the OSRS max hit with their attack style, 4-tick attack speed. */
object SlayerSuperiorCombat : CombatScript() {
    override val ids = SlayerSuperiors.ROSTER.filter { it.style != SlayerSuperiors.Style.OWN }.map { it.id }.toIntArray()

    private const val FAR = 7

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        val superior = SlayerSuperiors.BY_ID[npc.id] ?: return
        val far = superior.style == SlayerSuperiors.Style.MAGIC || superior.style == SlayerSuperiors.Style.RANGED
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = if (far) FAR else 1, projectile = far)) {
                val coin = npc.world.random(1) == 0
                when (superior.style) {
                    SlayerSuperiors.Style.MELEE -> melee(npc, target, superior)
                    SlayerSuperiors.Style.MAGIC -> magic(npc, target, superior.attackAnim, superior.maxHit)
                    SlayerSuperiors.Style.RANGED -> ranged(npc, target, superior.attackAnim, superior.maxHit)
                    SlayerSuperiors.Style.MELEE_RANGED -> if (coin) melee(npc, target, superior) else ranged(npc, target, superior.altAnim, superior.maxHit)
                    SlayerSuperiors.Style.OWN -> return
                    SlayerSuperiors.Style.MELEE_MAGIC -> if (coin) melee(npc, target, superior) else magic(npc, target, superior.attackAnim, superior.maxHit)
                }
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private fun melee(npc: Npc, target: Pawn, s: SlayerSuperiors.Superior) {
        npc.prepareAttack(CombatClass.MELEE, s.melee, WeaponStyle.AGGRESSIVE)
        npc.animate(s.attackAnim)
        val land = MeleeCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = s.maxHit.toDouble(), landHit = land, delay = 1, hitType = HitType.MELEE)
    }

    private fun ranged(npc: Npc, target: Pawn, anim: Int, max: Int) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        if (anim != -1) npc.animate(anim)
        val land = RangedCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = max.toDouble(), landHit = land, delay = 2, hitType = HitType.RANGE)
    }

    private fun magic(npc: Npc, target: Pawn, anim: Int, max: Int) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(anim)
        val land = MagicCombatFormula.getAccuracy(npc, target) >= npc.world.randomDouble()
        npc.dealHit(target = target, maxHit = max.toDouble(), landHit = land, delay = 2, hitType = HitType.MAGIC)
    }
}
