package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.sendRunEnergy
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Retribution
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import java.lang.ref.WeakReference

/**
 * PETSPEC-2912 (owner 2026-12-29: "sommige combat pets willen we ancient curses geven en sommige ruinous prayers ... we pakken dus de effecten maar flink
 * generfd"), divided anew the same afternoon: "witch krijgt purge alleen boven de hoofd coldblooded krijgt leech ranged en leech magic flink generfd en
 * soulsplit boven de hoofd ... alle effecten flink generfd met echte animaties". Much weaker than the player's own prayers, on monsters and players alike.
 *  - Cold Blooded, Ancient Curses: Soul Split heals him [SOUL_SPLIT_HEAL] on a hit, and Leech Defence (owner 2026-12-30, in the place of his old drain).
 *  - Slow Death, Ancient Curses ("allooord voor alles"): Leech Magic, and Leech Energy takes [LEECH_ENERGY] run energy of a player.
 *  - Witch: Purge is an icon and nothing else since 2026-12-30; Leech Defence as Cold Blooded; and one in [DEFLECT_ONE_IN] of the hits on her she beats off, with
 *    the look of the Deflect curse against that style ([deflect]). It changes nothing about the damage.
 *  - Deadman, Turmoil: the first [TURMOIL_CYCLES] cycles of a fight his highest hit is [TURMOIL_EXTRA] more.
 *  - Death, Ancient Curses (owner 2026-12-30: "laat death ook leech ranged doen"): Leech Ranged.
 *  - Tier 4, his choice per pet (2026-12-30): Leech Strength for Enraged Perdu and the Crazy Gnome, Leech Ranged for Loose Cannon, Leech Defence for the seven
 *    with crystal armour. The Barrows pets, Jack the Rusher and Holy Smoke pray nothing.
 *  - A leech of a level ([leechChance], [leechFloor]) never takes a boost, and works on an enemy who lost no level to a pet in the last 90 seconds
 *    ([BarrowsPets.DRAIN_REST], his rule of 2026-12-28).
 *  - Cold Blooded and Death protect themselves, and only themselves (2026-12-30): a Deflect and a Dampen icon against the style of the last attack on him, which
 *    turns [GUARD_TURNS] ticks after an attack of another style. With the right one he takes [GUARD_FIFTHS] fifths of the damage, from players and monsters alike,
 *    and nothing more: the npc's own `prayerIcon` stays off, or the formulas would protect him completely. While nobody attacks him Cold Blooded prays Soul Split,
 *    and only then it heals; his Deflect sends [REFLECTED] damage back one time in [REFLECT_ONE_IN].
 *  - Tier 5 with fewer than [WRATH_BELOW] hitpoints ([Wrath]): one of three other icons, and one time in [WRATH_ONE_IN] the blast of it when he dies ([explode]).
 * The icon is there for as long as he fights and no longer (owner 2026-12-30: "witch pet alleen de prayer aan wanneer die in gevecht zit"): it belongs to the
 * npc definition, so a praying pet turns into a copy of himself that has it ([FORMS], QueenPetTool). Turmoil and the Leeches have none in 2011 either.
 */
object PetPrayers {
    const val SOUL_SPLIT_HEAL = 1

    /** One in so many of his hits that hurt. */
    const val SOUL_SPLIT_ONE_IN = 3
    const val TURMOIL_CYCLES = 25
    const val TURMOIL_EXTRA = 1

    /** Of his hits that hurt, one in so many leeches: tier 4 and tier 5. */
    const val LEECH_ONE_IN = 15
    const val TOP_LEECH_ONE_IN = 10

    /** The levels one leech takes, and how far under his own level an enemy goes at most: tier 4 and tier 5. */
    const val LEECH_LEVELS = 1
    const val LEECH_FLOOR = 2
    const val TOP_LEECH_LEVELS = 1
    const val TOP_LEECH_FLOOR = 3
    const val LEECH_ENERGY = 2.0
    const val DEFLECT_ONE_IN = 10

    /** Protection: the part of the damage that is left; ticks before he turns, and after which nobody attacks him any more; what comes back. */
    const val GUARD_FIFTHS = 4
    const val GUARD_TURNS = 5
    const val GUARD_MEMORY = 10
    const val REFLECT_ONE_IN = 10
    const val REFLECTED = 1

    /** Wrath: below so many hitpoints; one death in so many; the highest hit on a monster and on a player; tiles. */
    const val WRATH_BELOW = 60
    const val WRATH_ONE_IN = 2
    const val WRATH_MONSTERS = 3
    const val WRATH_PLAYERS = 2
    const val WRATH_TILES = 2

    /** The headicon of the pet while he fights. */
    val ICONS: Map<FightingPet, PrayerIcon> = mapOf(UniquePet.COLD_BLOODED to PrayerIcon.SOUL_SPLIT, UniquePet.SPOOKY_QUEEN to PrayerIcon.RUINOUS_PURGE)

    /** The copy with the icon, by its key in pet_forms.tsv. */
    val FORMS: Map<FightingPet, String> = mapOf(UniquePet.COLD_BLOODED to "cold_blooded_prays", UniquePet.SPOOKY_QUEEN to "spooky_queen_prays")

    /** The death prayers of tier 5: the icon, and the end of the copy's key in pet_forms.tsv. */
    enum class Wrath(
        val icon: PrayerIcon,
        val form: String,
    ) {
        RUINOUS(PrayerIcon.RUINOUS_WRATH, "ruinous_wrath"),
        CURSE(PrayerIcon.WRATH, "wrath"),
        RETRIBUTION(PrayerIcon.RETRIBUTION, "retribution"),
    }

    private val WRATHFUL: Map<FightingPet, String> =
        mapOf(UniquePet.COLD_BLOODED to "cold_blooded_prays", UniquePet.SPOOKY_QUEEN to "spooky_queen_prays", UniquePet.DEATH to "death_prays")

    /** The icon against a style, and the key of the copy that has it. */
    class Guard(
        val icon: PrayerIcon,
        val form: String,
    )

    val GUARDS: Map<FightingPet, Map<CombatClass, Guard>> =
        mapOf(
            UniquePet.COLD_BLOODED to
                mapOf(
                    CombatClass.MELEE to Guard(PrayerIcon.DEFLECT_MELEE, "cold_blooded_prays_deflect_melee"),
                    CombatClass.RANGED to Guard(PrayerIcon.DEFLECT_MISSILES, "cold_blooded_prays_deflect_missiles"),
                    CombatClass.MAGIC to Guard(PrayerIcon.DEFLECT_MAGIC, "cold_blooded_prays_deflect_magic"),
                ),
            UniquePet.DEATH to
                mapOf(
                    CombatClass.MELEE to Guard(PrayerIcon.RUINOUS_DAMPEN_MELEE, "death_prays_dampen_melee"),
                    CombatClass.RANGED to Guard(PrayerIcon.RUINOUS_DAMPEN_RANGED, "death_prays_dampen_ranged"),
                    CombatClass.MAGIC to Guard(PrayerIcon.RUINOUS_DAMPEN_MAGIC, "death_prays_dampen_magic"),
                ),
        )

    /** Every copy with an icon of [pet]. */
    fun forms(pet: FightingPet): List<String> = listOfNotNull(FORMS[pet]) + GUARDS[pet].orEmpty().values.map { it.form } + (WRATHFUL[pet]?.let { form -> Wrath.values().map { "${form}_${it.form}" } } ?: emptyList())

    /** The shape he has now, and which Wrath he prays: one choice for as long as he is that low. */
    private val PRAYS = AttributeKey<String>()
    private val WRATH = AttributeKey<Wrath>()

    /** The style he protects himself against, the last attack on him with its cycle, and the cycle he turns in. */
    private val GUARD = AttributeKey<CombatClass>()
    private val STRUCK = AttributeKey<Pair<CombatClass, Int>>()
    private val TURNS_AT = AttributeKey<Int>()

    /** Whom he fought last: a dead pet has no target any more. */
    private val FOE = AttributeKey<WeakReference<Pawn>>()

    /** The icon over his head for as long as he fights ([on]), or none. */
    fun icon(
        npc: Npc,
        pet: FightingPet,
        on: Boolean,
    ) {
        if (pet !in FORMS && pet !in WRATHFUL) return
        val low = WRATHFUL[pet].takeIf { on && npc.getCurrentLifepoints() < WRATH_BELOW }
        if (low == null) npc.attr.remove(WRATH) else if (npc.attr[WRATH] == null) npc.attr[WRATH] = Wrath.values()[npc.world.random(Wrath.values().size - 1)]
        if (on) npc.getCombatTarget()?.let { npc.attr[FOE] = WeakReference(it) }
        turn(npc, pet, on)
        val guard = npc.attr[GUARD]?.let { GUARDS[pet]?.get(it) }
        val form = if (!on) null else if (low != null) "${low}_${npc.attr[WRATH]!!.form}" else guard?.form ?: FORMS[pet]
        if (npc.attr[PRAYS] == form) return
        if (form == null) npc.attr.remove(PRAYS) else npc.attr[PRAYS] = form
        PetShapes.show(npc, form)
    }

    /** Which style he protects himself against in this cycle. */
    private fun turn(
        npc: Npc,
        pet: FightingPet,
        on: Boolean,
    ) {
        if (pet !in GUARDS) return
        val struck = npc.attr[STRUCK]
        val now = npc.world.currentCycle
        if (!on || struck == null || pet in FORMS && now - struck.second > GUARD_MEMORY) {
            listOf(GUARD, STRUCK, TURNS_AT).forEach { npc.attr.remove(it) }
            return
        }
        if (npc.attr[GUARD] != null && now < (npc.attr[TURNS_AT] ?: Int.MAX_VALUE)) return
        npc.attr[GUARD] = struck.first
        npc.attr.remove(TURNS_AT)
    }

    /** An attack in [style] on [npc], landed or not, for [damage]: what is left of that. */
    fun struck(
        npc: Npc,
        style: CombatClass,
        damage: Int,
    ): Int {
        if (BarrowsPets.fighter(npc.id) !in GUARDS) return damage
        val now = npc.world.currentCycle
        npc.attr[STRUCK] = style to now
        val guard = npc.attr[GUARD]
        if (guard != null && guard != style && npc.attr[TURNS_AT] == null) npc.attr[TURNS_AT] = now + GUARD_TURNS
        if (damage <= 0 || !guards(npc, style)) return damage
        // Hits are small whole numbers: the fifths that are over make one more point now and then, so that it is exactly this much in the end.
        val fifths = damage * GUARD_FIFTHS
        return fifths / 5 + if (npc.world.random(4) < fifths % 5) 1 else 0
    }

    /** The icon over his head is the one against [style]. */
    fun guards(
        npc: Npc,
        style: CombatClass,
    ): Boolean = npc.attr[GUARD] == style && npc.attr[WRATH] == null && npc.attr[PRAYS] != null

    /**
     * He dies ([BarrowsPets.onDeath], before the icon goes): one time in two the blast of the Wrath he prayed, with its own look. It hurts who already fights him or
     * his owner within [WRATH_TILES]; in single-way combat only his own enemy. Never anybody else, so it skulls nobody.
     */
    fun explode(
        owner: Player,
        npc: Npc,
    ) {
        val wrath = npc.attr[WRATH] ?: return
        if (npc.world.random(WRATH_ONE_IN - 1) != 0) return
        val origin = Tile(npc.tile)
        val victims = victims(owner, npc, origin)
        val look = if (wrath == Wrath.RUINOUS) RuinousPowers.WRATH_VISUALS else AncientCurses.CURSE_WRATH_VISUALS
        if (wrath == Wrath.RETRIBUTION) Retribution.show(npc) else look.launch(npc, origin)
        npc.world.queue {
            wait(1)
            if (wrath != Wrath.RETRIBUTION) look.blast(npc, origin)
            for (victim in victims) {
                if (victim.isDead() || victim is Player && !victim.isOnline || !gg.rsmod.plugins.content.combat.Combat.bodyWithin(origin, victim, WRATH_TILES)) continue
                victim.hit(damage = npc.world.random(if (victim is Player) WRATH_PLAYERS else WRATH_MONSTERS), source = owner)
            }
        }
    }

    internal fun victims(
        owner: Player,
        npc: Npc,
        origin: Tile,
    ): List<Pawn> {
        val foe = npc.getCombatTarget() ?: npc.attr[FOE]?.get()
        val near = mutableListOf<Pawn>()
        if (origin.isMulti(npc.world)) {
            val fights = { other: Pawn -> other === foe || owner.getCombatTarget() === other || other.getCombatTarget().let { it === npc || it === owner } }
            npc.world.npcs.forEach { if (it !== npc && fights(it)) near += it }
            npc.world.players.forEach { if (it !== owner && fights(it)) near += it }
        } else if (foe != null) {
            near += foe
        }
        return near.filter {
            !it.isDead() && it.tile.height == origin.height && gg.rsmod.plugins.content.combat.Combat.bodyWithin(origin, it, WRATH_TILES) && BarrowsPets.mayFight(owner, npc, it, silent = true) &&
                (if (it is Player) AreaState.canDeathEffectHit(owner, it) else npc.world.plugins.canAttack(owner, it))
        }
    }

    /**
     * Death and Cold Blooded come out with a shot and pray Berserker after it (owner 2026-12-30): the look of the curse alone, unless there is a fight by then.
     */
    fun afterRise(
        npc: Npc,
        pet: FightingPet,
    ) {
        val curse = pet.afterRise ?: return
        val length = npc.world.definitions.getNullable(AnimDef::class.java, pet.riseAnimation)?.cycleLength ?: 1
        npc.world.queue {
            wait(length.coerceAtLeast(1))
            if (npc.isDead() || !npc.world.npcs.contains(npc) || npc.getCombatTarget() != null) return@queue
            // DEATH-PET-BERSERKER (owner 1-1: "death doet de berserker animatie welpaars maar niet goed dat die zn handen omhoog doet"): only the light.
            if (pet != UniquePet.DEATH) curse.activationAnimation?.let { npc.animate(it) }
            curse.activationGraphic?.let { npc.graphic(PetArrows.onPet(it)) }
            npc.owner?.let { FamiliarAudio.play(it, BERSERKER_SOUND, at = npc.tile) }
        }
    }

    /** Tried in this order after a hit; like a player's, one leech a hit. */
    val LEECHES: Map<FightingPet, List<AncientCurse>> =
        mapOf(
            UniquePet.COLD_BLOODED to listOf(AncientCurse.LEECH_DEFENCE),
            UniquePet.SPOOKY_QUEEN to listOf(AncientCurse.LEECH_DEFENCE),
            UniquePet.ZURIEL to listOf(AncientCurse.LEECH_MAGIC, AncientCurse.LEECH_ENERGY),
            UniquePet.DEATH to listOf(AncientCurse.LEECH_RANGED),
            UniquePet.ENRAGED_PERDU to listOf(AncientCurse.LEECH_STRENGTH),
            UniquePet.CRAZY_GNOME to listOf(AncientCurse.LEECH_STRENGTH),
            UniquePet.MORRIGAN to listOf(AncientCurse.LEECH_RANGED),
        ) + listOf(
            UniquePet.AMLODD, UniquePet.CADARN, UniquePet.CRWYS, UniquePet.IORWERTH, UniquePet.MEILYR, UniquePet.TRAHAEARN, UniquePet.ANNIHILATION,
        ).associateWith { listOf(AncientCurse.LEECH_DEFENCE) }

    /** In a hundred of his hits. */
    fun leechChance(pet: FightingPet): Double = 100.0 / if (pet.tier < 5) LEECH_ONE_IN else TOP_LEECH_ONE_IN

    fun leechFloor(pet: FightingPet): Int = if (pet.tier < 5) LEECH_FLOOR else TOP_LEECH_FLOOR

    // The flights, impacts and sounds of AncientCurses.applySoulSplit and applySapLeech.
    private const val SOULS = 2263
    private const val SOULS_IMPACT = 2264
    private const val FLIGHT_HEIGHT = 35
    private const val FLIGHT_DELAY = 5
    private const val FLIGHT_LIFESPAN = 20
    private const val ONE_TICK = 30
    private const val LEECH_CAST_SOUND = 8109
    private const val LEECH_IMPACT_SOUND = 8110
    private const val DEFLECT_SOUND = 8107
    private const val BERSERKER_SOUND = 8106

    /** The cycle his fight began and that of his last attack. */
    private val FIGHT = AttributeKey<Pair<Int, Int>>()

    /** Turmoil's extra on this attack; 0 for everybody else and when it has worn off. */
    fun turmoil(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ): Int {
        if (pet != UniquePet.DEADMAN) return 0
        val now = npc.world.currentCycle
        val fight = npc.attr[FIGHT]
        val began = if (fight == null || now - fight.second > PetMessages.FIGHT_MEMORY) now else fight.first
        npc.attr[FIGHT] = began to now
        if (began == now) {
            npc.graphic(PetArrows.onPet(AncientCurses.TURMOIL_ACTIVATION_GRAPHIC))
            PetMessages.prays(owner, pet, target, PetMessages.TURMOIL)
        }
        return if (now - began < TURMOIL_CYCLES) TURMOIL_EXTRA else 0
    }

    /** After a hit of his that hurt [target]. */
    fun hit(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        if (pet == UniquePet.COLD_BLOODED) soulSplit(owner, npc, pet, target)
        LEECHES[pet]?.firstOrNull { npc.world.percentChance(leechChance(pet)) && leech(owner, npc, pet, target, it) }
    }

    private fun fly(
        from: Pawn,
        to: Pawn,
        graphic: Int,
        delay: Int = FLIGHT_DELAY,
    ) = from.world.spawn(from.createProjectile(to, graphic, FLIGHT_HEIGHT, FLIGHT_HEIGHT, angle = 0, steepness = 0, delay = delay, lifespan = FLIGHT_LIFESPAN))

    /** The souls fly out, and back with what they took. */
    private fun soulSplit(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        // One icon at a time, and it heals only under its own.
        if (npc.attr[PRAYS] != FORMS[pet] || npc.isDead() || npc.getCurrentLifepoints() >= npc.getMaximumLifepoints()) return
        if (npc.world.random(SOUL_SPLIT_ONE_IN - 1) != 0) return
        npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + SOUL_SPLIT_HEAL))
        fly(npc, target, SOULS)
        FamiliarAudio.play(owner, AncientCurses.SOUL_SPLIT_HIT_SOUND, at = npc.tile)
        soulsReturn(owner, npc, target)
        PetMessages.prays(owner, pet, target, PetMessages.SOUL_SPLIT)
    }

    private fun soulsReturn(
        owner: Player,
        npc: Npc,
        target: Pawn,
    ) {
        target.graphic(SOULS_IMPACT, delay = ONE_TICK)
        fly(target, npc, SOULS, delay = ONE_TICK + FLIGHT_DELAY)
        FamiliarAudio.play(owner, AncientCurses.SOUL_SPLIT_RETURN_SOUND, delay = ONE_TICK, at = target.tile)
    }

    private val DEFLECTS =
        mapOf(
            CombatClass.MELEE to AncientCurse.DEFLECT_MELEE, CombatClass.RANGED to AncientCurse.DEFLECT_MISSILES, CombatClass.MAGIC to AncientCurse.DEFLECT_MAGIC,
        )

    /**
     * A hit of [attacker] in [style] hurt [npc]. The Witch now and then beats it off, only to be seen; Cold Blooded sends some of it back when his Deflect was the
     * right one. The curse's own sound is for the player who prays it alone, so it is played here.
     */
    fun deflect(
        attacker: Pawn,
        npc: Npc,
        style: CombatClass,
    ) {
        val pet = BarrowsPets.fighter(npc.id) ?: return
        val back = pet == UniquePet.COLD_BLOODED && guards(npc, style)
        if (pet != UniquePet.SPOOKY_QUEEN && !back || npc.isDead()) return
        if (!npc.world.percentChance(100.0 / if (back) REFLECT_ONE_IN else DEFLECT_ONE_IN)) return
        val curse = DEFLECTS[style] ?: return
        curse.reflectAnimation?.let { npc.animate(it) }
        curse.reflectGraphic?.let { npc.graphic(PetArrows.onPet(it)) }
        npc.owner?.let { FamiliarAudio.play(it, DEFLECT_SOUND, at = npc.tile) }
        if (!back || attacker.isDead()) return
        attacker.hit(damage = REFLECTED, type = HitType.REFLECTED)
        npc.owner?.let { attacker.damageMap.add(it, REFLECTED) }
    }

    /** One level, or some run energy, of what [curse] leeches; false, and nothing to be seen, when he may take no more. */
    fun leech(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
        curse: AncientCurse,
    ): Boolean {
        if (curse == AncientCurse.LEECH_ENERGY) {
            if (target !is Player || target.runEnergy <= 0.0) return false
            target.runEnergy = (target.runEnergy - LEECH_ENERGY).coerceAtLeast(0.0)
            target.sendRunEnergy(target.runEnergy.toInt())
        } else {
            if (target.timers.has(BarrowsPets.DRAIN_REST_TIMER)) return false
            val skill = curse.drains.single()
            val own = SpecialAttackSupport.baseLevel(target, skill)
            val now = SpecialAttackSupport.currentLevel(target, skill)
            val levels = minOf(if (pet.tier < 5) LEECH_LEVELS else TOP_LEECH_LEVELS, now - maxOf(1, own - leechFloor(pet)))
            if (now > own || levels <= 0) return false
            SpecialAttackSupport.drain(target, skill, levels)
            target.timers[BarrowsPets.DRAIN_REST_TIMER] = BarrowsPets.DRAIN_REST
        }
        curse.castAnimation?.let { npc.animate(it) }
        curse.castGraphic?.let { npc.graphic(PetArrows.onPet(it)) }
        curse.projectileGraphic?.let { fly(npc, target, it) }
        curse.targetGraphic?.let { target.graphic(it, delay = ONE_TICK) }
        FamiliarAudio.play(owner, LEECH_CAST_SOUND, at = npc.tile)
        FamiliarAudio.play(owner, LEECH_IMPACT_SOUND, delay = ONE_TICK, at = target.tile)
        PetMessages.prays(owner, pet, target, PetMessages.LEECHES.getValue(curse))
        return true
    }
}
