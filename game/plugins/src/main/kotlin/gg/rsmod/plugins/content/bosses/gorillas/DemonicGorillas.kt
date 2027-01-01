package gg.rsmod.plugins.content.bosses.gorillas

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/**
 * The demonic and tortured gorillas of the Crash Site Cavern (DONOR-2312-BAZEN-KLEIN). Rules: OSRS Wiki "Demonic gorilla" - three attack
 * styles, a new one after three attacks without damage (tortured: four), a boulder now and then, and a protection prayer that follows
 * the player's style after 50 damage in styles it does not pray against. Spawns: OpenRune-242; map and ids: OSRS cache (data/cfg/bosses/ids.tsv).
 */
object DemonicGorillas {
    /** OSRS ids; within a look the three definitions show protect from melee, missiles, magic. */
    val DEMONIC = listOf(7144, 7145, 7146, 7147, 7148, 7149)
    val TORTURED = listOf(7150, 7151)
    private val OSRS_REGIONS = listOf(8280, 8536)
    const val LOC_ENTRANCE = 28686
    const val LOC_ROPE = 28687

    private const val SEQ_MAGIC = 7225
    private const val SEQ_MELEE = 7226
    private const val SEQ_RANGED = 7227
    private const val SEQ_BOULDER = 7228
    const val SEQ_BLOCK = 7224
    const val SEQ_DEATH = 7229
    private const val SPOT_RANGED = 1302
    private const val SPOT_RANGED_HIT = 1303
    private const val SPOT_MAGIC = 1304
    private const val SPOT_MAGIC_HIT = 1305
    private const val SPOT_BOULDER = 856
    private const val SPOT_BOULDER_HIT = 305
    private const val SYNTH_RANGED_HIT = 3191
    private const val SYNTH_MAGIC = 3529
    private const val SYNTH_MAGIC_HIT = 3528
    private const val SYNTH_MELEE = 3350
    private const val SYNTH_BOULDER = 1444

    const val MAX_DEMONIC = 31
    const val MAX_TORTURED = 13
    const val REACH = 7
    /** Attacks without damage before a new style. */
    const val MISSES_DEMONIC = 3
    const val MISSES_TORTURED = 4
    /** Ticks a gorilla in its melee style may be kept away from the player. */
    const val MELEE_PATIENCE = 10
    const val BOULDER_ROLL = 5
    const val BOULDER_TICKS = 5
    // SPELER-20261224-38 (owner 24-12: the gorillas 'do not seem to pray'): the OSRS rule is 50 damage, no hit count (OSRS Wiki
    // 'Demonic gorilla'; donors Jire_tarnish DemonicGorillas.java 'damageDealt >= 50', Matrix-4 DemonicGorilla.java 500 tenths). The
    // first donor's 4 hits + 70 made the switch come so late that most kills never saw one.
    const val PRAYER_HITS = 1
    const val PRAYER_DAMAGE = 50
    const val ROAR = "Rhaaaaaaa!"

    /** The opening north of the Tree Gnome Stronghold (OSRS 2435,3519, a 3x2 loc) and the tile under the rope below. */
    val MOUTH = Tile(2435, 3519)
    val SURFACE = Tile(2436, 3518)
    val CAVERN = Tile(1233, 6414)

    private val PRAYER_ORDER = listOf(CombatClass.MELEE, CombatClass.RANGED, CombatClass.MAGIC)
    private val STYLE = AttributeKey<CombatClass>()
    private val MISSES = AttributeKey<Int>()
    private val OUT_OF_REACH_SINCE = AttributeKey<Int>()
    private val HITS_TAKEN = AttributeKey<Int>()
    private val DAMAGE_TAKEN = AttributeKey<Int>()

    val demonicIds: List<Int> by lazy { DEMONIC.mapNotNull(BossIds::npc) }
    val torturedIds: List<Int> by lazy { TORTURED.mapNotNull(BossIds::npc) }
    val regions: List<Int> by lazy { OSRS_REGIONS.mapNotNull(BossIds::region) }

    fun ready() = BossIds.ready(npcs = DEMONIC + TORTURED, regions = OSRS_REGIONS, locs = listOf(LOC_ENTRANCE, LOC_ROPE),
        seqs = listOf(SEQ_MAGIC, SEQ_MELEE, SEQ_RANGED, SEQ_BOULDER, SEQ_BLOCK, SEQ_DEATH),
        spots = listOf(SPOT_RANGED, SPOT_RANGED_HIT, SPOT_MAGIC, SPOT_MAGIC_HIT, SPOT_BOULDER, SPOT_BOULDER_HIT))

    fun isDemonic(npc: Npc) = npc.id in demonicIds
    fun inCavern(tile: Tile) = tile.regionId in regions

    // ------------------------------------------------------------------ the protection prayer

    fun displayedId(npc: Npc): Int = npc.getTransmogId().takeIf { it in demonicIds } ?: npc.id

    /** The style the definition [displayedId] shows a protection prayer against. */
    fun prayedStyle(displayedId: Int): CombatClass? = demonicIds.indexOf(displayedId).takeIf { it >= 0 }?.let { PRAYER_ORDER[it % 3] }

    /** The definition of the same look as [npcId] that prays against [style]. */
    fun variantFor(npcId: Int, style: CombatClass): Int {
        val index = demonicIds.indexOf(npcId)
        return if (index < 0) npcId else demonicIds[index / 3 * 3 + PRAYER_ORDER.indexOf(style)]
    }

    fun switchesPrayer(hits: Int, damage: Int) = hits >= PRAYER_HITS && damage >= PRAYER_DAMAGE

    /** Hook of dealHit: what is left of [damage] in [style]. The hit that makes the gorilla change its prayer still counts. */
    fun damageTaken(npc: Npc, style: CombatClass, damage: Int): Int {
        if (prayedStyle(displayedId(npc)) == style) return 0
        if (damage <= 0) return damage
        val hits = (npc.attr[HITS_TAKEN] ?: 0) + 1
        val total = (npc.attr[DAMAGE_TAKEN] ?: 0) + damage
        if (switchesPrayer(hits, total)) {
            npc.setTransmogId(variantFor(npc.id, style))
            npc.attr[HITS_TAKEN] = 0
            npc.attr[DAMAGE_TAKEN] = 0
        } else {
            npc.attr[HITS_TAKEN] = hits
            npc.attr[DAMAGE_TAKEN] = total
        }
        return damage
    }

    // ------------------------------------------------------------------ the fight

    fun onSpawn(npc: Npc) {
        if (npc.getTransmogId() != -1) npc.setTransmogId(-1)
        npc.attr[STYLE] = PRAYER_ORDER[npc.world.random(2)]
        npc.attr[MISSES] = 0
        npc.attr.remove(OUT_OF_REACH_SINCE)
        npc.attr[HITS_TAKEN] = 0
        npc.attr[DAMAGE_TAKEN] = 0
    }

    /** Another style than [current]; [melee] false when the player cannot be reached. */
    fun nextStyle(current: CombatClass, roll: Int, melee: Boolean = true): CombatClass {
        val others = PRAYER_ORDER.filter { it != current && (melee || it != CombatClass.MELEE) }
        return others[roll % others.size]
    }

    private fun switchStyle(npc: Npc, melee: Boolean = true) {
        npc.attr[STYLE] = nextStyle(npc.attr[STYLE] ?: CombatClass.MELEE, npc.world.random(1), melee)
        npc.attr[MISSES] = 0
        npc.attr.remove(OUT_OF_REACH_SINCE)
        npc.forceChat(ROAR)
    }

    suspend fun combat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = npc.world
        val demonic = isDemonic(npc)

        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            val style = npc.attr[STYLE] ?: CombatClass.MELEE
            if (style == CombatClass.MELEE) {
                val since = npc.attr[OUT_OF_REACH_SINCE]
                if (since != null && world.currentCycle - since >= MELEE_PATIENCE) {
                    switchStyle(npc, melee = false)
                    continue
                }
                if (!npc.moveToAttackRange(it, target, distance = 1, projectile = false)) {
                    if (since == null) npc.attr[OUT_OF_REACH_SINCE] = world.currentCycle
                    it.wait(1)
                    target = npc.getCombatTarget() ?: break
                    continue
                }
                npc.attr.remove(OUT_OF_REACH_SINCE)
            } else if (!npc.moveToAttackRange(it, target, distance = REACH, projectile = true)) {
                it.wait(1)
                target = npc.getCombatTarget() ?: break
                continue
            }

            val hurt = if (style != CombatClass.MELEE && world.random(BOULDER_ROLL - 1) == 0) {
                boulder(npc, target)
                true
            } else {
                attack(npc, target, style, if (demonic) MAX_DEMONIC else MAX_TORTURED)
            }
            val misses = if (hurt) 0 else (npc.attr[MISSES] ?: 0) + 1
            npc.attr[MISSES] = misses
            if (misses >= (if (demonic) MISSES_DEMONIC else MISSES_TORTURED)) switchStyle(npc)

            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }

        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /** One attack; returns whether it did damage (a miss or a hit taken by a protection prayer makes the gorilla think again). */
    private fun attack(npc: Npc, target: Pawn, style: CombatClass, maxHit: Int): Boolean {
        val distance = Combat.tileDistance(npc, target).coerceAtLeast(1)
        val delay: Int
        when (style) {
            CombatClass.MELEE -> {
                npc.prepareAttack(style, StyleType.CRUSH, WeaponStyle.ACCURATE)
                animate(npc, SEQ_MELEE)
                sound(target, SYNTH_MELEE)
                delay = 1
            }
            CombatClass.RANGED -> {
                npc.prepareAttack(style, StyleType.RANGED, WeaponStyle.ACCURATE)
                animate(npc, SEQ_RANGED)
                val end = 46 + 5 * distance
                shoot(npc, SPOT_RANGED, end) { setTiles(start = npc.getCentreTile(), target = target) }
                delay = (end + 29) / 30
                sound(target, SYNTH_RANGED_HIT, cycles = end)
                impact(target, SPOT_RANGED_HIT, end)
            }
            else -> {
                npc.prepareAttack(style, StyleType.MAGIC, WeaponStyle.ACCURATE)
                animate(npc, SEQ_MAGIC)
                sound(target, SYNTH_MAGIC)
                val end = 46 + 4 * distance
                shoot(npc, SPOT_MAGIC, end) { setTiles(start = npc.getCentreTile(), target = target) }
                delay = (end + 29) / 30
                sound(target, SYNTH_MAGIC_HIT, cycles = end)
                impact(target, SPOT_MAGIC_HIT, end)
            }
        }
        val accurate = when (style) {
            CombatClass.MELEE -> MeleeCombatFormula.getUnprotectedAccuracy(npc, target)
            CombatClass.RANGED -> RangedCombatFormula.getUnprotectedAccuracy(npc, target)
            else -> MagicCombatFormula.getUnprotectedAccuracy(npc, target)
        } >= npc.world.randomDouble()
        // A deflect curse is handled inside dealHit, as for every other monster.
        val blocked = target.isProtectedFrom(style) && !AncientCurses.deflects(target, style)
        val hit = npc.dealHit(target = target, maxHit = maxHit.toDouble(), landHit = accurate && !blocked, delay = delay,
            hitType = when (style) { CombatClass.MELEE -> HitType.MELEE; CombatClass.RANGED -> HitType.RANGE; else -> HitType.MAGIC })
        return hit.landed && hit.hit.hitmarks.any { it.damage > 0 }
    }

    fun boulderDamage(lifepoints: Int) = lifepoints / 3

    /** A boulder from the ceiling onto the tile where [target] stands now: a third of the current hitpoints of whoever is still there. */
    private fun boulder(npc: Npc, target: Pawn) {
        val world = npc.world
        val tile = Tile(target.tile)
        animate(npc, SEQ_BOULDER)
        BossIds.spot(SPOT_BOULDER)?.let { gfx ->
            world.spawn(Projectile.Builder().setTiles(start = tile, target = tile).setGfx(gfx = gfx).setHeights(startHeight = 150, endHeight = 0)
                .setSlope(angle = 0, steepness = 0).setTimes(delay = 15, lifespan = 135).build())
        }
        world.queue {
            wait(BOULDER_TICKS)
            BossIds.spot(SPOT_BOULDER_HIT)?.let { world.spawn(TileGraphic(tile, id = it, height = 0)) }
            if (!npc.isSpawned() || npc.isDead()) return@queue
            for (player in world.players.entries) {
                if (player == null || !player.isOnline || player.isDead() || player.tile.height != tile.height || !player.tile.sameAs(tile)) continue
                BossIds.synth(SYNTH_BOULDER)?.let { player.playSound(it) }
                val damage = boulderDamage(player.getCurrentLifepoints())
                if (damage > 0) player.hit(damage = damage, source = npc)
            }
        }
    }

    private fun animate(npc: Npc, osrsSeq: Int) { BossIds.seq(osrsSeq)?.let { npc.animate(it) } }

    private fun sound(target: Pawn, osrsSynth: Int, cycles: Int = 0) {
        val id = BossIds.synth(osrsSynth) ?: return
        (target as? Player)?.playSound(id, delay = cycles)
    }

    private fun impact(target: Pawn, osrsSpot: Int, cycles: Int) { BossIds.spot(osrsSpot)?.let { target.graphic(it, 70, cycles) } }

    private fun shoot(npc: Npc, osrsSpot: Int, end: Int, aim: Projectile.Builder.() -> Projectile.Builder) {
        val gfx = BossIds.spot(osrsSpot) ?: return
        npc.world.spawn(Projectile.Builder().aim().setGfx(gfx = gfx).setHeights(startHeight = 60, endHeight = 31)
            .setSlope(angle = 0, steepness = 0).setTimes(delay = 46, lifespan = end - 46).build())
    }

    // ------------------------------------------------------------------ ways in and out

    const val ENTER_TEXT = "You enter the cavern beneath the crash site."

    /** BAAS-QUEST-EISEN-0101 (owner 1-1-2027 "ja"): the quest OSRS asks. */
    const val QUEST_TEXT = "You need to complete Monkey Madness II to enter the cavern."

    fun mayEnter(player: Player): Boolean = gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Monkey Madness II")

    fun enter(player: Player) {
        if (!ready()) {
            println("PROBLEM BOSS gorillas: the import is not complete, the cavern stays closed")
            player.message("The cavern is blocked at the moment.")
            return
        }
        if (!mayEnter(player)) {
            player.message(QUEST_TEXT)
            return
        }
        player.moveTo(CAVERN)
        player.message(ENTER_TEXT)
    }

    fun leave(player: Player) = player.moveTo(SURFACE)
}
