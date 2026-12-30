package gg.rsmod.plugins.content.combat.scripts.impl

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.World
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula

object AbyssalDemonCombatScript : CombatScript() {
    override val ids = intArrayOf(Npcs.ABYSSAL_DEMON, Npcs.ABYSSAL_DEMON_4230, Npcs.ABYSSAL_DEMON_9086)

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = it.npc.world

        while (npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = 1, projectile = false) && npc.isAttackDelayReady()) {
                // Perform the attack
                npc.prepareAttack(CombatClass.MELEE, StyleType.STAB, WeaponStyle.NONE)
                npc.animate(npc.combatDef.attackAnimation)
                npc.dealHit(target = target, formula = MeleeCombatFormula, delay = 1, type = HitType.MELEE)
                npc.postAttackLogic(target)

                // Check for teleportation after a successful hit
                // A demon put down for a photo scene stays there, and so does whoever fights it (its tiles are in the Slayer Tower).
                if (gg.rsmod.plugins.content.mechanics.photo.PhotoStudio.isPhotoMonster(npc)) {
                    // no teleport
                } else if (world.random(5) == 0) { // 1/6 chance to teleport away (OSRS Wiki; random counts its bound too)
                    val randomNPCTile = randomTile(world, npc)
                    if (randomNPCTile != null && npc.lock.canMove() && !world.collision.isClipped(randomNPCTile)) {
                        world.spawn(TileGraphic(tile = randomNPCTile, id = Gfx.ABYSSAL_DEMON_TELEPORT, height = 0))
                        npc.teleportNpc(randomNPCTile)
                    }
                } else if (world.random(2) == 0) { // 1/3 chance to teleport the player if the demon didn't teleport
                    val randomPlayerTile = randomTile(world, npc)
                    if (randomPlayerTile != null && !world.collision.isClipped(randomPlayerTile)) {
                        world.spawn(TileGraphic(tile = randomPlayerTile, id = Gfx.ABYSSAL_DEMON_TELEPORT, height = 0))
                        target.teleportTo(randomPlayerTile)
                        target.fullInterruption(interactions = true) // Player stops attacking
                        // If Auto Retaliate is on, the player will automatically start attacking again
                    }
                }

                it.wait(4)
            } else {
                it.wait(1) // Wait for a tick before re-evaluating conditions
            }
            target = npc.getCombatTarget() ?: break
        }

        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    private val validTiles: List<Tile> by lazy { generateValidTiles() }

    private fun generateValidTiles(): List<Tile> {
        // Define the boundaries of the teleportation area
        val minX = 3409
        val maxX = 3430
        val minY = 3555
        val maxY = 3576
        val plane = 2

        // Define the boundaries of the exclusion area
        val excludeMinX = 3421
        val excludeMaxX = 3430
        val excludeMinY = 3555
        val excludeMaxY = 3561

        val tiles = mutableListOf<Tile>()

        for (x in minX..maxX) {
            for (y in minY..maxY) {
                // Check if the coordinates are not within the exclusion zone
                if (x !in excludeMinX..excludeMaxX || y !in excludeMinY..excludeMaxY) {
                    tiles.add(Tile(x, y, plane))
                }
            }
        }

        return tiles
    }

    /** How far a demon outside the Slayer Tower throws himself and his target. */
    private const val NEARBY = 4

    /**
     * ABYSSAL-DEMON-TELEPORT (found 2026-12-29): only the demons of the Slayer Tower teleport over their room. One in the Abyss, the Catacombs or
     * a dungeon sent his target to the tower as well; he now takes a free tile around himself that can be walked to in a straight line, as in
     * OSRS ("teleport the player or themselves a short distance"). Null when there is none.
     */
    internal fun randomTile(
        world: World,
        npc: Npc,
    ): Tile? {
        if (npc.tile in validTiles) return validTiles.random()
        val here = npc.tile
        return (-NEARBY..NEARBY)
            .flatMap { dx -> (-NEARBY..NEARBY).map { dz -> here.transform(dx, dz) } }
            .filter { it != here && !world.collision.isClipped(it) && world.collision.raycast(here, it, projectile = false) }
            .randomOrNull()
    }
}
