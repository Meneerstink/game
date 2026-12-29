package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * PETGLOED-2912 (owner 2026-12-29: "de gloed onder sommige combat pets die bugs soms met de grond"): the light on the floor under a pet. It was a flat
 * disc in his body, half under the ground on a slope. Now it is the floor graphic it came from (3235, model 15468) in the pet's colours with opcode 11,
 * which lays a graphic over the ground, and the npc has its number in param [PARAM]; the client (RspsPetGlow) draws it under him. Every light is two
 * graphics, the wide one and the smaller, brighter one after it.
 *
 * Usage: `[--apply]`; after it `DonatorPetTool meshes --only <keys of [PETS]>` takes the disc out of the body.
 */
object PetGlowTool {
    /** The same number as RspsPetGlow.PARAM. */
    const val PARAM = 78001
    private const val MODEL = 15468

    /** The first free graphic after PetArrowTool's 3708. */
    private const val FIRST = 3709

    class Glow(
        val first: Int,
        val rim: Int,
        val heart: Int,
    )

    private val GOLD = Glow(FIRST, 0x1F4C, 0x1F60)
    private val GHOST = Glow(FIRST + 2, 0x7E54, 0x7E68)
    private val SMOKE = Glow(FIRST + 4, GearMeshes.hsl(0, 7, 34), GearMeshes.hsl(0, 7, 60))
    val GLOWS = listOf(GOLD, GHOST, SMOKE)

    /** Owner 28-12: "een soort van gouden gloed onder de queen of bones", "geef haunted queen ook een gloed onder haar", "sommige geef je een gloed
     * eronder sommige niet"; 29-12: "geef cold blooded een gouden gloed onder hem". */
    val PETS = mapOf("spooky_queen" to GOLD, "ghost_queen" to GHOST, "cold_blooded" to GOLD, "holy_smoke" to SMOKE)

    /** Of 128: 1.45 and 0.95 times the model, for a pet of 80/128 as all four are. */
    private const val WIDE = 116
    private const val SMALL = 76

    fun graphic(
        colour: Int,
        scale: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()

        fun u16(value: Int) {
            out.write(value ushr 8)
            out.write(value)
        }
        out.write(1)
        u16(MODEL)
        for (opcode in 4..5) {
            out.write(opcode)
            u16(scale)
        }
        out.write(11)
        out.write(40)
        out.write(1)
        u16(0)
        u16(colour)
        out.write(0)
        return out.toByteArray()
    }

    /** NPCType opcode 249 with this one number. */
    fun param(graphic: Int): ByteArray =
        byteArrayOf(249.toByte(), 1, 0, (PARAM ushr 16).toByte(), (PARAM ushr 8).toByte(), PARAM.toByte(), 0, 0, (graphic ushr 8).toByte(), graphic.toByte())

    /** [npc] with [graphic] as its only param; an npc with params of its own is refused. */
    fun lit(
        npc: ByteArray,
        graphic: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream(npc.size + 11)
        for (s in DonatorPetTool.segments(npc)) {
            if (s.opcode == 249) {
                check(npc.copyOfRange(s.start, s.end).let { it.size == 10 && it.copyOf(6).contentEquals(param(graphic).copyOf(6)) }) { "the npc has params of its own" }
                continue
            }
            out.write(npc, s.start, s.end - s.start)
        }
        out.write(param(graphic))
        out.write(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val index = OsrsFxImportTool.INDEX_SPOTANIM
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (glow in GLOWS) {
                for ((id, bytes) in listOf(glow.first to graphic(glow.rim, WIDE), glow.first + 1 to graphic(glow.heart, SMALL))) {
                    val now = library.data(index, id ushr 8, id and 0xFF)
                    check(now == null || now.contentEquals(bytes)) { "graphic $id is taken by something else" }
                    println("PLAN graphic $id")
                    if (now == null) mutations += CacheMutation(index, id ushr 8, id and 0xFF, bytes, "PETGLOED graphic $id")
                }
            }
            for (pet in DonatorPetTool.ALL.filter { it.glow >= 0 }) {
                val npc = DonatorPetTool.rows(DonatorPetTool.CLASSIC_PETS_TABLE).first { it[0] == pet.name }[2].trim().toInt()
                val prime = DonatorPetTool.rows(DonatorPetTool.UPGRADES_TABLE).first { it[0].trim().toInt() == npc }[1].trim().toInt()
                for (id in listOf(npc, prime)) {
                    val current = requireNotNull(library.data(NpcOptionsTool.INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val next = lit(current, pet.glow)
                    if (next.contentEquals(current)) continue
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name == before.name && after.size == before.size && after.headIcon == before.headIcon && after.options.toList() == before.options.toList()) {
                        "npc $id does not decode back"
                    }
                    println("PLAN npc $id '${after.name}' light ${pet.glow}")
                    mutations += CacheMutation(NpcOptionsTool.INDEX_NPC, id ushr 7, id and 0x7F, next, "PETGLOED npc $id", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        DonatorPetTool.commit(mutations, "--apply" in args, "PET_GLOWS")
    }
}
