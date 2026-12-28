package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.tools.importer.ModelArchive
import gg.rsmod.game.tools.importer.ModernModelDecoder
import java.util.concurrent.ConcurrentHashMap

/**
 * How tall an npc stands, read from its own models. SPELER-20261228-1 (owner 2026-12-28, Crwys against a Crocodile): "de pijl is goed vanuit de
 * handen maar travelt nog te hoog ... hij lijkt niet op de juiste hoogte te travelen naar de monsters". Every projectile ends at the chest of a
 * man (36), which is above the back of a crocodile.
 */
object NpcHeight {
    /** Top of a man's head in model units (npc 1, Man). */
    const val MAN = 200

    /** A thing flat on the ground is still hit just above it. */
    private const val LOWEST = 6

    private val tops = ConcurrentHashMap<Int, Int>()

    /** Top of [npcId] in model units; [MAN] when his models can't be read. */
    fun top(
        world: World,
        npcId: Int,
    ): Int =
        tops.getOrPut(npcId) {
            val def = world.definitions.getNullable(NpcDef::class.java, npcId) ?: return@getOrPut MAN
            val highest =
                def.models.orEmpty().filter { it != 0xFFFF }.mapNotNull { model ->
                    runCatching {
                        val mesh = ModernModelDecoder.decode(ModelArchive.read(world.filestore, model)!!, flattenTextures = true)
                        -(0 until mesh.vertexCount).minOf { mesh.vertexY[it] }
                    }.getOrNull()
                }.maxOrNull() ?: return@getOrPut MAN
            highest * def.tall / 128
        }

    private fun IntArray?.orEmpty(): List<Int> = this?.toList() ?: emptyList()

    /** Where a projectile that ends at [height] of a man ends on [target]: lower on something lower than a man, never higher. */
    fun hit(
        target: Pawn,
        height: Int,
    ): Int = if (target is Npc) scaled(height, top(target.world, target.getTransmogId().takeIf { it >= 0 } ?: target.id)) else height

    fun scaled(
        height: Int,
        top: Int,
    ): Int = if (top >= MAN) height else (height * top / MAN).coerceAtLeast(minOf(LOWEST, height))
}
