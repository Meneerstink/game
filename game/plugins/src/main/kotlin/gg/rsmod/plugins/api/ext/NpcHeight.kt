package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.tools.importer.ModelArchive
import java.util.concurrent.ConcurrentHashMap

/**
 * How tall an npc stands, read from its own models. SPELER-20261228-1 (owner 2026-12-28, Crwys against a Crocodile): "de pijl is goed vanuit de
 * handen maar travelt nog te hoog ... hij lijkt niet op de juiste hoogte te travelen naar de monsters". Every projectile ends at the chest of a
 * man (36), which is above the back of a crocodile.
 */
object NpcHeight {
    /** Top of a man's head (npc 1, Man) in the client's units: 512 to a tile. */
    const val MAN = 800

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
                    runCatching { topOf(ModelArchive.read(world.filestore, model)!!) }.getOrNull()
                }.maxOrNull() ?: return@getOrPut MAN
            highest * def.tall / 128
        }

    /**
     * The highest vertex of a 667 model file, in the client's units: only the heights are read, of both file formats (Mesh.decodeNew, trailer FF FF,
     * and Mesh.decodeOld). A mesh older than version 13 is drawn four times as large (NPCType.getModel).
     */
    fun topOf(data: ByteArray): Int {
        fun u8(at: Int) = data[at].toInt() and 0xFF

        fun u16(at: Int) = (u8(at) shl 8) or u8(at + 1)
        val new = u8(data.size - 1) == 0xFF && u8(data.size - 2) == 0xFF
        val head = data.size - if (new) 23 else 18
        val vertices = u16(head)
        val faces = u16(head + 2)
        val spaces = u8(head + 4)
        val flags = u8(head + 5)
        val priority = if (u8(head + 6) == 255) faces else 0
        val version: Int
        val flagsAt: Int
        val ys: Int
        if (new) {
            // globalFlags, priority, alpha, face labels, textures, vertex labels, x, y, z, indices, texture coordinates
            val alpha = if (u8(head + 7) == 1) faces else 0
            val labels = if (u8(head + 8) == 1) faces else 0
            val textures = if (u8(head + 9) == 1) faces * 2 else 0
            val bones = if (u8(head + 10) == 1) vertices else 0
            version = if (flags and 8 != 0) u8(head - 1) else 12
            flagsAt = spaces
            ys = spaces + vertices + (if (flags and 1 != 0) faces else 0) + faces + priority + labels + bones + alpha + u16(head + 17) + textures + u16(head + 19) +
                faces * 2 + u16(head + 11)
        } else {
            // textured, priority, alpha, face labels, vertex labels, x, y, z, indices
            val alpha = if (u8(head + 7) == 1) faces else 0
            val labels = if (u8(head + 8) == 1) faces else 0
            val bones = if (u8(head + 9) == 1) vertices else 0
            version = 12
            flagsAt = 0
            ys = vertices + faces + priority + labels + (if (flags == 1) faces else 0) + bones + alpha + u16(head + 16) + faces * 2 + spaces * 6 + u16(head + 10)
        }
        var at = ys
        var y = 0
        var top = 0
        for (vertex in 0 until vertices) {
            if (u8(flagsAt + vertex) and 2 == 0) continue
            y += if (u8(at) < 128) u8(at++) - 64 else (u16(at) - 49152).also { at += 2 }
            top = maxOf(top, -y)
        }
        return if (version < 13) top * 4 else top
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
