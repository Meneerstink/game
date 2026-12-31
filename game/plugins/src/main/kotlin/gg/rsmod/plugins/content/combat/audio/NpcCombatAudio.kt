package gg.rsmod.plugins.content.combat.audio

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.skills.summoning.FamiliarAudio
import java.io.File
import java.io.FileReader

/**
 * RCV-005 root cause: the shared NPC combat path had no audio data or dispatch at all
 * (`NpcCombatDef` carries no sound field), so only npcs with a hand-written table - the God Wars
 * bodyguard overlay - or their own script ever made a sound.
 *
 * This is the single table and the single dispatch for every npc. The table
 * (`data/cfg/npcs/combat-sounds.json`) is generated from Void's rev-667-era combat, sound and npc
 * definitions by `C:\RSPS\tools\npc-combat-sounds\generate.js`, and the dispatch follows Void:
 * - attack: `Attack.kt` - attacker sounds with a radius as an area sound at the npc, target sounds
 *   direct to a player target (or as an area sound at the target when they carry a radius);
 * - defend: `Block.kt` - the attacking player hears the npc's defend sound;
 * - death: `NPCDeath.kt` - the killing player hears the npc's death sound.
 */
object NpcCombatAudio {
    const val DEFAULT_PATH = "./data/cfg/npcs/combat-sounds.json"

    class Sound(
        val id: Int = -1,
        val radius: Int = 0,
        val delay: Int = 0,
        val on: String = TARGET,
    )

    class Row(
        val id: Int = -1,
        val name: String = "",
        @SerializedName("void_key") val voidKey: String = "",
        @SerializedName("combat_def") val combatDef: String = "",
        val attack: List<Sound> = emptyList(),
        @SerializedName("attack_blocked") val attackBlocked: String? = null,
        val defend: Int = -1,
        val death: Int = -1,
    )

    private const val TARGET = "target"
    private const val NPC = "npc"

    /** Void sends an area sound at most 15 tiles wide ([AreaSound] enforces the same bound). */
    private const val MAX_RADIUS = 15

    private val LAST_ATTACK_SOUND_CYCLE = AttributeKey<Int>()

    @Volatile
    private var rows: Map<Int, Row> = emptyMap()

    fun load(file: File = File(DEFAULT_PATH)): Int {
        val loaded: Array<Row> = FileReader(file).use { Gson().fromJson(it, Array<Row>::class.java) }
        rows = loaded.associateBy { it.id }
        families.clear() // resolved against the old rows; resolveFamilies runs again after every combat definition is merged
        creatureRows = emptyMap()
        return rows.size
    }

    /**
     * Owner live retest 2026-09-19 ("they have no sounds"): the table is keyed by npc id and generated from Void's rev-667 npcs,
     * so every OSRS-imported npc (local ids 14000+: Deadman guards, breach monsters) had no row and fought silently. Imported npcs
     * get a row in code ([register]) or reuse the row of the rev-667 npc they are a version of ([alias]); both survive a [load]
     * in either order because they are resolved at lookup time.
     */
    private val registered = java.util.concurrent.ConcurrentHashMap<Int, Row>()
    private val aliases = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    fun register(row: Row) {
        registered[row.id] = row
    }

    /**
     * FIX-LIJST-2412 (owner 24-12 "fix alles van de lijst"): the bosses and Kourend monsters imported on 23/24-12 had no attack, hit
     * or death sound. `data/cfg/npcs/osrs-combat-sounds.json` holds their rows, generated from the donor TSPS-241's captured OSRS
     * sounds (`npc-combat-sounds.json`, rsprox captures per OSRS npc id) by `work/run-2412/fix/audio_rows.py`. A row a fight
     * registers in code ([register]) wins.
     */
    const val IMPORTED_PATH = "./data/cfg/npcs/osrs-combat-sounds.json"
    private val imported = java.util.concurrent.ConcurrentHashMap<Int, Row>()

    fun loadImported(file: File = File(IMPORTED_PATH)): Int {
        val loaded: Array<Row> = FileReader(file).use { Gson().fromJson(it, Array<Row>::class.java) }
        imported.clear()
        loaded.forEach { imported[it.id] = it }
        return imported.size
    }

    fun alias(
        npcId: Int,
        soundsOfNpcId: Int,
    ) {
        aliases[npcId] = soundsOfNpcId
    }

    /**
     * Sound audit 2026-09-29 (owner "vind rootcauses"): the table is keyed by npc id, but Jagex gives one creature many ids
     * (40 Goblin ids, 57 Vyrewatch ids, ...) and the donors name only some of them, so the other versions of the same creature
     * fought in silence. An id without a row takes the row of the npcs with the same cache name AND the same attack, block and
     * death animations - the same creature - but only when every such row agrees and none is a boss with per-attack sounds.
     * Filled once per boot by [resolveFamilies] (after every combat definition is merged).
     */
    private val families = java.util.concurrent.ConcurrentHashMap<Int, Row>()

    /**
     * Npcs whose hand-written death block plays its own sound (`data/cfg/npcs/death-sound-scripts.json`, written by
     * generate.js with the rules of NpcCombatAudioTests): a family row never adds a second death sound to them.
     */
    @Volatile
    private var deathByScript: Set<Int> = emptySet()

    private class DeathByScript(
        val ids: List<Int> = emptyList(),
    )

    fun loadDeathByScript(file: File): Int {
        deathByScript = FileReader(file).use { Gson().fromJson(it, DeathByScript::class.java) }.ids.toSet()
        return deathByScript.size
    }

    @Volatile
    private var creatureRows: Map<Int, Row> = emptyMap()

    fun hasScriptedDeathSound(npcId: Int): Boolean = npcId in deathByScript

    fun rowFor(npcId: Int): Row? = withGaps(npcId, familiars[npcId] ?: creatureRows[npcId]?.let { registeredFirst(npcId, it) } ?: baseRow(npcId))

    /**
     * PETS-AFVINKEN-3112: a creature row only fills what the npc has not got itself, but it was made before the pets registered theirs (both at
     * world init), so Crazy Gnome, Enraged Perdu, Drive-By Nana and Death fell with the human death sound instead of their own, and nine
     * were hit in silence. What was registered in code wins, whichever came first.
     */
    private fun registeredFirst(
        npcId: Int,
        creature: Row,
    ): Row {
        val own = registered[npcId]?.takeIf { npcId !in rows } ?: return creature
        return Row(
            id = npcId,
            name = own.name.ifEmpty { creature.name },
            voidKey = creature.voidKey,
            combatDef = creature.combatDef,
            attack = own.attack.ifEmpty { creature.attack },
            attackBlocked = own.attackBlocked ?: creature.attackBlocked,
            defend = if (own.defend >= 0) own.defend else creature.defend,
            death = if (own.death >= 0) own.death else creature.death,
        )
    }

    /** Tests only: the rows [resolveFamilies] makes of a whole world. */
    internal fun creatureRowsForTest(rows: Map<Int, Row>) {
        creatureRows = rows
    }

    /**
     * Night run 26-12 (world scan + 800 bot fights): 208 live npcs still attacked, blocked or died in silence. `combat-sound-gaps.json`
     * fills only the slots every other row leaves empty: Void's sound of the same npc, else the RuneLite SoundEffectID of that creature
     * (troll, ram, terror dog, ...), else the human weapon / hit / death sound. It never replaces a sound that exists.
     */
    const val GAPS_PATH = "./data/cfg/npcs/combat-sound-gaps.json"

    @Volatile
    private var gaps: Map<Int, Row> = emptyMap()

    fun loadGaps(file: File = File(GAPS_PATH)): Int {
        gaps = FileReader(file).use { Gson().fromJson(it, Array<Row>::class.java) }.associateBy { it.id }
        return gaps.size
    }

    private fun withGaps(
        npcId: Int,
        base: Row?,
    ): Row? {
        val gap = gaps[npcId] ?: return base
        if (base == null) return gap
        return Row(
            id = base.id,
            name = base.name,
            voidKey = base.voidKey,
            combatDef = base.combatDef,
            attack = if (base.attack.isEmpty() && base.attackBlocked == null) gap.attack else base.attack,
            attackBlocked = base.attackBlocked,
            defend = if (base.defend > 0) base.defend else gap.defend,
            death = if (base.death > 0 || hasScriptedDeathSound(npcId)) base.death else gap.death,
        )
    }

    private fun baseRow(npcId: Int): Row? = rows[npcId] ?: registered[npcId] ?: imported[npcId] ?: aliases[npcId]?.let { rows[it] } ?: families[npcId]

    /**
     * Overnight 2026-10-02 block 6 (owner: "every familiar, every moment ... never leave a moment silent"): conform summoning
     * measured 18 familiars attacking and 19 blocking in silence (spirit wolf, spirit spider, dreadfowl, the cockatrice
     * family, ...) - no donor row names them. A familiar is the creature it is named after, so each missing slot is taken
     * from the row of that creature: an npc with a row that plays the same attack or block animation (same creature,
     * same skeleton), else the npc named like the familiar without "Spirit" (spirit wolf -> wolf), else its last word
     * (spirit pengatrice -> no "pengatrice" -> the cockatrice family by animation). ADAPTED (no source names the familiar
     * itself). Filled once per boot by [resolveFamiliars], checked before every other row.
     */
    private val familiars = java.util.concurrent.ConcurrentHashMap<Int, Row>()

    /**
     * Familiars whose name is no npc of their own creature, by the creature they are (ADAPTED, overnight 2026-10-02): the
     * Spirit kalphite and the Bull ant are ants, the Abyssal parasite an abyssal leech, the Ravenous locust a locust, the
     * Praying mantis a kalphite soldier-like insect, the Wolpertinger a rabbit. Non-combat familiars (beaver, macaw, magpie,
     * ibis) and the Phoenix have no creature with sounds; they stay a boot PROBLEM.
     */
    private val FAMILIAR_CREATURE =
        mapOf(
            "kalphite" to "kalphite worker", "bull ant" to "kalphite worker", "abyssal parasite" to "abyssal leech",
            "ravenous locust" to "locust", "praying mantis" to "kalphite soldier", "wolpertinger" to "rabbit",
        )

    /** familiar npc id -> the npc id whose sounds it borrowed (for the boot log and the guard test). */
    val familiarDonors = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    fun resolveFamiliars(
        world: gg.rsmod.game.model.World,
        familiarIds: Collection<Int>,
        ownAttackSound: (Int) -> Boolean = { false },
    ): Int {
        familiars.clear()
        familiarDonors.clear()
        val defs = world.plugins.allNpcCombatDefs()
        fun name(id: Int) = runCatching { world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).name }.getOrNull()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "null" }
        val familiarSet = familiarIds.toSet()
        // Candidate donors: every npc with a complete-enough row that is not itself a familiar.
        val donors = (rows.keys + registered.keys + families.keys).filter { it !in familiarSet }.mapNotNull { id -> rowFor(id)?.let { id to it } }
        val byAttackAnim = HashMap<Int, MutableList<Pair<Int, Row>>>()
        val byBlockAnim = HashMap<Int, MutableList<Pair<Int, Row>>>()
        val byName = HashMap<String, MutableList<Pair<Int, Row>>>()
        donors.forEach { (id, row) ->
            val def = defs[id]
            if (def != null && def !== gg.rsmod.game.model.combat.NpcCombatDef.DEFAULT) {
                if (def.attackAnimation >= 0 && row.attack.isNotEmpty()) byAttackAnim.getOrPut(def.attackAnimation) { mutableListOf() } += id to row
                if (def.blockAnimation >= 0 && row.defend >= 0) byBlockAnim.getOrPut(def.blockAnimation) { mutableListOf() } += id to row
            }
            name(id)?.let { byName.getOrPut(it) { mutableListOf() } += id to row }
        }
        familiarSet.forEach { id ->
            val own = baseRow(id)
            // A familiar whose attack cue FamiliarCombat sends itself (NORMAL_ATTACK_SOUNDS, Steel titan) never borrows one too.
            val needsAttack = !ownAttackSound(id) && own?.attack.isNullOrEmpty()
            if (own != null && !needsAttack && own.defend >= 0 && own.death >= 0) return@forEach
            val def = defs[id]
            val n = name(id)
            val stripped = n?.removePrefix("spirit ")?.trim()
            // Every candidate in priority order; each missing slot comes from the first candidate that has it.
            val candidates =
                listOfNotNull(
                    def?.attackAnimation?.takeIf { it >= 0 }?.let { byAttackAnim[it] },
                    def?.blockAnimation?.takeIf { it >= 0 }?.let { byBlockAnim[it] },
                    stripped?.let { byName[it] },
                    stripped?.substringAfterLast(' ')?.let { byName[it] },
                    stripped?.let { FAMILIAR_CREATURE[it] }?.let { byName[it] },
                ).flatten()
            if (candidates.isEmpty()) return@forEach
            val attackFrom = if (needsAttack) candidates.firstOrNull { it.second.attack.isNotEmpty() } else null
            val defendFrom = if ((own?.defend ?: -1) < 0) candidates.firstOrNull { it.second.defend >= 0 } else null
            val deathFrom = if ((own?.death ?: -1) < 0) candidates.firstOrNull { it.second.death >= 0 } else null
            val donorId = (attackFrom ?: defendFrom ?: deathFrom)?.first ?: return@forEach
            familiars[id] =
                Row(
                    id = id, name = own?.name ?: n.orEmpty(), voidKey = "familiar-adapted-from-$donorId",
                    attack = own?.attack?.takeIf { it.isNotEmpty() } ?: attackFrom?.second?.attack ?: emptyList(),
                    attackBlocked = own?.attackBlocked,
                    defend = own?.defend?.takeIf { it >= 0 } ?: defendFrom?.second?.defend ?: -1,
                    death = own?.death?.takeIf { it >= 0 } ?: deathFrom?.second?.death ?: -1,
                )
            familiarDonors[id] = donorId
        }
        return familiars.size
    }

    fun resolveFamilies(world: World): Int {
        families.clear()
        val defs = world.plugins.allNpcCombatDefs()
        fun key(id: Int): String? {
            val def = defs[id] ?: return null
            if (def === gg.rsmod.game.model.combat.NpcCombatDef.DEFAULT) return null
            if (def.attackAnimation < 0 && def.blockAnimation < 0 && def.deathAnimation.none { it >= 0 }) return null
            val name = runCatching { world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).name }.getOrNull()?.trim()?.lowercase()
            if (name.isNullOrEmpty() || name == "null") return null
            return "$name|${def.attackAnimation}|${def.blockAnimation}|${def.deathAnimation.joinToString(",")}"
        }
        fun name(id: Int) = runCatching { world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).name }.getOrNull()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "null" }
        val byAnims = HashMap<String, MutableList<Row>>()
        val byName = HashMap<String, MutableList<Row>>()
        rows.values.forEach { row ->
            key(row.id)?.let { byAnims.getOrPut(it) { mutableListOf() } += row }
            name(row.id)?.let { byName.getOrPut(it) { mutableListOf() } += row }
        }
        defs.keys.forEach { id ->
            if (rows.containsKey(id) || registered.containsKey(id) || aliases.containsKey(id)) return@forEach
            // Same creature first (name and animations, one donor is enough); else the same name when at least two donors agree.
            val row = key(id)?.let { byAnims[it] }?.let { unanimous(id, it, minDonors = 1) } ?: name(id)?.let { byName[it] }?.let { unanimous(id, it, minDonors = 2) }
            if (row != null) families[id] = row
        }
        creatureRows =
            buildMap {
                defs.forEach { (id, def) ->
                    if (def === gg.rsmod.game.model.combat.NpcCombatDef.DEFAULT || WildernessBossAudio.handles(id) || FamiliarAudio.isFamiliarNpc(id)) return@forEach
                    val npcName = name(id) ?: return@forEach
                    val named = CreatureSounds.forName(npcName)
                    val humanBlock = def.blockAnimation in CreatureSounds.HUMAN_BLOCK
                    val humanDeath = def.deathAnimation.any { it in CreatureSounds.HUMAN_DEATH }
                    if (named == null && !humanBlock && !humanDeath) return@forEach

                    val female = npcName == "woman" || npcName.startsWith("woman ") || npcName.endsWith(" woman") || npcName.endsWith(" female")
                    val attack = named?.attack ?: CreatureSounds.HUMAN_SWING[def.attackAnimation] ?: -1
                    val defend = named?.hit ?: if (!humanBlock) -1 else if (female) Sfx.FEMALE_HIT else Sfx.HUMAN_HIT
                    val death = named?.death ?: if (!humanDeath) -1 else if (female) Sfx.FEMALE_DEATH else Sfx.HUMAN_DEATH
                    val own = baseRow(id)
                    fun hasFrameSound(anim: Int) = animation(world, anim)?.let { it.hasAudibleFrameSounds || it.hasFrameSounds } == true
                    val addAttack = attack >= 0 && own?.attack.isNullOrEmpty() && own?.attackBlocked == null &&
                        !world.plugins.hasNpcCombatPlugin(id) && !NpcAttacks.hasSectionSound(id) &&
                        !hasFrameSound(def.attackAnimation) && world.soundExists(attack)
                    val addDefend = defend >= 0 && (own?.defend ?: -1) < 0 && !hasFrameSound(def.blockAnimation) && world.soundExists(defend)
                    val addDeath = death >= 0 && (own?.death ?: -1) < 0 && !hasScriptedDeathSound(id) &&
                        def.deathAnimation.none(::hasFrameSound) && world.soundExists(death)
                    if (addAttack || addDefend || addDeath) {
                        put(
                            id,
                            Row(
                                id = id,
                                name = own?.name ?: npcName,
                                voidKey = own?.voidKey ?: "creature-sounds",
                                combatDef = own?.combatDef.orEmpty(),
                                attack = if (addAttack) listOf(Sound(attack)) else own?.attack.orEmpty(),
                                attackBlocked = own?.attackBlocked,
                                defend = if (addDefend) defend else own?.defend ?: -1,
                                death = if (addDeath) death else own?.death ?: -1,
                            ),
                        )
                    }
                }
            }
        return families.size
    }

    /** Per slot, only a value every donor that has one agrees on; a boss with per-attack sounds lends no attack sound. */
    private fun unanimous(
        id: Int,
        donors: List<Row>,
        minDonors: Int,
    ): Row? {
        if (donors.size < minDonors) return null
        val attacks = donors.map { r -> r.attack.map { Triple(it.id, it.radius, it.on) } }.filter { it.isNotEmpty() }.distinct()
        val attack = if (attacks.size == 1 && donors.none { it.attackBlocked != null }) donors.first { it.attack.isNotEmpty() }.attack else emptyList()
        val defend = donors.map { it.defend }.filter { it >= 0 }.distinct().singleOrNull() ?: -1
        val death = if (id in deathByScript) -1 else donors.map { it.death }.filter { it >= 0 }.distinct().singleOrNull() ?: -1
        if (attack.isEmpty() && defend < 0 && death < 0) return null
        return Row(id = id, name = donors.first().name, voidKey = "family-of-${donors.map { it.id }.sorted().take(5).joinToString("/")}", attack = attack, defend = defend, death = death)
    }

    /**
     * A radius-0 frame sound is played by the client only for the local player's own animation (rev-667 Static431), so on an
     * npc it is silent. When the table has no cue, the animation's own cache sound is sent to the player instead - the sound the
     * sequence itself names for that action (e.g. a Watchman punching with the human punch 422).
     */
    fun unheardFrameSound(
        npc: Npc,
        anim: Int,
    ): Int {
        val def = animation(npc.world, anim) ?: return -1
        return if (def.hasFrameSounds && !def.hasAudibleFrameSounds) def.firstFrameSound else -1
    }

    private fun animation(world: World, anim: Int): AnimDef? =
        if (anim < 0) null else runCatching { world.definitions.getNullable(AnimDef::class.java, anim) }.getOrNull()

    fun unheardDeathFrameSound(npc: Npc): Int {
        if (npc.id >= 14000 || hasScriptedDeathSound(npc.id)) return -1
        return npc.combatDef.deathAnimation.firstNotNullOfOrNull { anim -> unheardFrameSound(npc, anim).takeIf { it >= 0 } } ?: -1
    }

    /**
     * True when the shared table plays a death sound for [npcId]. A hand-written death block that
     * still plays its own sound must check this, so the npc never hears two death sounds.
     */
    fun hasDeathSound(npcId: Int): Boolean = (rowFor(npcId)?.death ?: -1) >= 0

    fun rows(): Collection<Row> = rows.values

    /**
     * Called from the shared hit pipeline whenever an npc deals a hit. A multi-target or multi-hit
     * attack registers several hits in one tick; the attack sound is played once per tick.
     */
    fun onAttack(
        npc: Npc,
        target: Pawn,
        anim: Int = npc.combatDef.attackAnimation,
    ) {
        if (WildernessBossAudio.handles(npc.id)) {
            if (!WildernessBossAudio.manualAttack(npc)) WildernessBossAudio.dispatch(npc, "attack.${WildernessBossAudio.action(npc)}", target)
            return
        }
        val traced = gg.rsmod.game.model.BreachTrace.watches(npc.id)
        val row = rowFor(npc.id)
        if ((row == null || (row.attack.isEmpty() && row.attackBlocked == null)) && npc.attr[LAST_ATTACK_SOUND_CYCLE] != npc.world.currentCycle) {
            val frame = unheardFrameSound(npc, anim)
            if (frame >= 0) {
                npc.attr[LAST_ATTACK_SOUND_CYCLE] = npc.world.currentCycle
                if (traced) gg.rsmod.game.model.BreachTrace.log("sound.attack") { "npc=${npc.id}#${npc.index} anim=$anim sounds=[$frame] result=played-radius0-frame-sound" }
                playAt(npc, (target as? Player) ?: familiarOwner(npc), frame)
                return
            }
        }
        val skip =
            when {
                row == null -> "no-sound-row"
                row.attack.isEmpty() -> "row-has-no-attack-sound"
                // One source per sound (breach audit 2026-09-27, A3): an animation that carries its own audible frame sounds already
                // plays them for everyone nearby, so the table's cue on top of it was a second copy.
                hasAudibleFrameSounds(npc, anim) -> "anim-$anim-has-frame-sounds"
                npc.attr[LAST_ATTACK_SOUND_CYCLE] == npc.world.currentCycle -> "already-this-cycle"
                else -> null
            }
        if (traced) {
            gg.rsmod.game.model.BreachTrace.log("sound.attack") { "npc=${npc.id}#${npc.index} anim=$anim sounds=${row?.attack?.map { it.id }} result=${skip ?: "played"}" }
        }
        if (row == null || skip != null) return
        val cycle = npc.world.currentCycle
        npc.attr[LAST_ATTACK_SOUND_CYCLE] = cycle
        val area = areaRadius(npc)
        row.attack.forEach { sound ->
            if (area > 0 && sound.radius == 0) {
                npc.world.spawn(AreaSound(tile = npc.tile, id = sound.id, radius = area, volume = 1, delay = sound.delay))
            } else {
                val familiar = FamiliarAudio.isFamiliarNpc(npc.id)
                val at = if (sound.on == NPC) npc else target
                // A familiar attacking an npc: the cue goes to its owner and the players near the familiar (overnight 2026-10-02).
                play(if (familiar && at !is Player && sound.radius <= 0) familiarOwner(npc) ?: at else at, sound, familiar)
            }
        }
    }

    /** True when [anim] has a frame sound with a radius ([gg.rsmod.game.fs.def.AnimDef.hasAudibleFrameSounds]). */
    fun hasAudibleFrameSounds(
        npc: Npc,
        anim: Int,
    ): Boolean =
        animation(npc.world, anim)?.hasAudibleFrameSounds == true

    /** A frame sound that reaches this far is heard from a pet beside his owner or at his enemy. */
    const val PET_HEARING_TILES = 8

    /**
     * PETFIJN-2712 (owner 2026-12-27: "crazy gnome ags spec heeft geen geluid hit ook niet"): a player's own swing carries its sound one or two tiles
     * far, enough for himself; of a pet next to him nothing is left of it. Only a sound that reaches [PET_HEARING_TILES] counts for a pet.
     */
    fun heardFromPet(
        npc: Npc,
        anim: Int,
    ): Boolean = (animation(npc.world, anim)?.widestFrameSound ?: 0) >= PET_HEARING_TILES

    /**
     * Breach monsters are OSRS npcs whose attack, hit and death sounds every player nearby hears (breach audit 2026-09-27, A5):
     * their radius-0 cues go out as area sounds at the monster ([gg.rsmod.plugins.content.combat.attack.NpcAttacks.BREACH_SOUND_RADIUS]).
     * Every other npc keeps the rev-667 Void rule (target / attacker / killer only).
     */
    private fun areaRadius(npc: Npc): Int =
        if (gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.isBreachNpc(npc)) gg.rsmod.plugins.content.combat.attack.NpcAttacks.BREACH_SOUND_RADIUS else 0

    private fun playAt(
        npc: Npc,
        listener: Player?,
        id: Int,
    ) {
        val area = areaRadius(npc)
        when {
            area > 0 -> npc.world.spawn(AreaSound(tile = npc.tile, id = id, radius = area, volume = 1))
            listener == null -> Unit
            FamiliarAudio.isFamiliarNpc(npc.id) || gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(npc.id) -> FamiliarAudio.play(listener, id)
            else -> listener.playSound(id)
        }
    }

    fun onDefend(
        source: Pawn,
        npc: Npc,
    ) {
        if (WildernessBossAudio.handles(npc.id)) { WildernessBossAudio.dispatch(npc, "defend", source); return }
        // Owner live test 2026-09-28 (Commander Zilyana, K'ril Tsutsaroth silent when hit): their hit sound lives only on the
        // block animation's frames, and an attack animation still running skips the block (Pawn.isAnimationProtected). The
        // block's frame sound only counts while that animation really plays; when it is skipped the server sends it itself.
        val blockSound =
            npc.combatDef.blockAnimation.takeIf { it >= 0 }?.let { anim ->
                runCatching { npc.world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, anim)?.firstAudibleFrameSound }.getOrNull()
            } ?: -1
        val skippedBlock = blockSound >= 0 && npc.isAnimationProtected()
        val id = (rowFor(npc.id)?.defend ?: -1).takeIf { it >= 0 } ?: if (skippedBlock) blockSound else unheardFrameSound(npc, npc.combatDef.blockAnimation)
        val frame = id >= 0 && hasAudibleFrameSounds(npc, npc.combatDef.blockAnimation) && !skippedBlock
        if (gg.rsmod.game.model.BreachTrace.watches(npc.id)) {
            gg.rsmod.game.model.BreachTrace.log("sound.defend") {
                "npc=${npc.id}#${npc.index} id=$id blockAnim=${npc.combatDef.blockAnimation} result=${if (id < 0) "no-defend-sound" else if (frame) "block-anim-has-frame-sounds" else "played"}"
            }
        }
        if (id < 0 || frame) return
        // A familiar blocking an npc's hit has no player on the other side: its owner (and the players near it) hear it.
        val listener = (source as? Player) ?: familiarOwner(npc)
        if (listener != null || areaRadius(npc) > 0) playAt(npc, listener, id)
    }

    fun onDeath(
        killer: Player,
        npc: Npc,
    ) {
        if (WildernessBossAudio.handles(npc.id)) { WildernessBossAudio.dispatch(npc, "death", killer); return }
        // A familiar's death is voiced once, for its owner and everyone near it, by Familiar.onDeath (also when no player killed it).
        // A battle pet's as well, by BarrowsPets.onDeath: one a player killed was heard twice.
        if (FamiliarAudio.isFamiliarNpc(npc.id) || gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(npc.id)) return
        val id = (rowFor(npc.id)?.death ?: -1).takeIf { it >= 0 } ?: unheardDeathFrameSound(npc)
        val frame = id >= 0 && npc.combatDef.deathAnimation.any { hasAudibleFrameSounds(npc, it) }
        if (gg.rsmod.game.model.BreachTrace.watches(npc.id)) {
            gg.rsmod.game.model.BreachTrace.log("sound.death") {
                "npc=${npc.id}#${npc.index} id=$id deathAnims=${npc.combatDef.deathAnimation} killer=${killer.username} " +
                    "result=${if (id < 0) "no-death-sound" else if (frame) "death-anim-has-frame-sounds" else "played"}"
            }
        }
        if (id < 0 || frame) return
        playAt(npc, killer, id)
    }

    /** The player whose live familiar [npc] is, if any. */
    private fun familiarOwner(npc: Npc): Player? =
        npc.owner?.takeIf { FamiliarAudio.isFamiliarNpc(npc.id) && gg.rsmod.plugins.content.skills.summoning.Familiar.current(it) === npc }
            ?: npc.owner?.takeIf { gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(npc.id) && gg.rsmod.plugins.content.skills.summoning.Pets.current(it) === npc }

    private fun play(
        at: Pawn,
        sound: Sound,
        familiar: Boolean,
    ) {
        if (sound.id < 0) return
        if (sound.radius > 0) {
            at.world.spawn(AreaSound(tile = at.tile, id = sound.id, radius = sound.radius.coerceAtMost(MAX_RADIUS), volume = 1, delay = sound.delay, playbackVolume = if (familiar) FamiliarAudio.SERVER_SOUND_VOLUME else 255))
        } else if (at is Player) {
            if (familiar) FamiliarAudio.play(at, sound.id, delay = sound.delay) else at.playSound(sound.id, delay = sound.delay)
        }
    }
}
