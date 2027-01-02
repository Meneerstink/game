package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.path.MeleeReach
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.MIASMIC_IMMUNITY_TIMER
import gg.rsmod.game.model.timer.MIASMIC_TIMER
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.NpcHeight
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.api.ext.petFreeze
import gg.rsmod.plugins.api.ext.prepareAttack
import gg.rsmod.plugins.api.ext.sendRunEnergy
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.canEngageCombat
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.isAttackDelayReady
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.combat.liveLastHitBy
import gg.rsmod.plugins.content.combat.moveToAttackRange
import gg.rsmod.plugins.content.combat.postAttackLogic
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.items.osrs.OsrsSfx
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.mechanics.weapons.HandCannon
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import java.lang.ref.WeakReference

/**
 * BARROWS-PETS-2512 (owner 2026-12-25: "alle barrows pets ... loop geluiden ook dat ze kunnen attacken en dat t echte summoning
 * monsters zijn"): the six Lil' brothers ([Pets], DonatorPetTool) fight like a Summoning familiar. His choices that evening:
 *  - a pet that also fights: dropped and picked up as before, Attack on the orb and tab, its own hitpoints and combat level; no
 *    pouch, no Summoning level, no timer. Defeated it goes back into the backpack, or to Perdu when that is full.
 *  - every brother has a small form of his own set effect ([Brother.effect]).
 *  - they come with 78 Legendary (owner 2026-12-26, first 78 Member): Perdu hands them out ([claimable]).
 *
 * BARROWS-PETS-2 (owner 2026-12-26, replaces "monsters only" and "a carrying pet does not fight"):
 *  - they fight npcs AND players "gewoon net als summoning familiars" ([FamiliarCombat.mayFightHere]: players in multi only) and can be
 *    fought back wherever their owner can ([mayBeAttackedBy]); Protect from Summoning stops them.
 *  - their own hitpoints and stats ([PetTiers], tier 4 since 2026-12-30) and their own max hits, one for monsters and one for players.
 *    Not tied to the Steel titan any more.
 *  - an attack every 6 ticks, all six of them (owner, the same evening: "en de barrows pets mogen naar
 *    6 ticks"; the familiars go to 7).
 *  - with a burden trinket they carry AND fight; defeated, what they carry falls to the ground, as a familiar's does.
 *  - a special move by itself, every [SPECIAL_CYCLES] ([specialDue]); no picking up in the middle of a fight ([inFight]).
 *
 * The attack animations, projectiles and sounds are the real brothers' (npc-attacks.json 2025-2030, brothers.plugin.kts); Ahrim casts
 * Fire Surge (CombatSpell.FIRE_SURGE's animation, graphics and sounds) and now and then ice ([iceSpell]).
 * ADAPTED: the levels and hitpoints below, and Torag and Karil: their effects drain a player's run energy and Agility, which an npc
 * does not have, so they lower the monster's Defence and Ranged. A drain never stacks (only an undrained level is lowered).
 */
object BarrowsPets {
    /** The follower npcs are drawn at 80/128 of a man (DonatorPetTool): their shots leave that much lower. */
    const val PET_SCALE = 80

    fun petHeight(height: Int): Int = height * PET_SCALE / 128

    /** Dharok: his lowest possible hit rises to this as his hitpoints run out; it starts at 1, his greataxe is heavy ([PetTiers.HEAVY]). */
    const val DHAROK_MIN_HIT = 2
    /** PETNERF-2812 (owner 2026-12-28: "ze drainen teveel"); 1 level since 2026-12-30, the specials of Ahrim, Karil and Torag 3. */
    const val EFFECT_DRAIN = 1

    /**
     * PETS-TIERS-3012, the effects made weaker by the owner on 2026-12-30: one in so many hits that landed. And his rule: a pet never heals his owner, only
     * himself ("nooit de owner !").
     */
    const val HEAL_ONE_IN = 8
    const val DRAIN_ONE_IN = 8
    const val FETCH_ONE_IN = 10
    const val PRAYER_ONE_IN = 10
    const val BURN_ONE_IN = 10
    const val POISON_ONE_IN = 10
    const val MIASMA_ONE_IN = 12
    const val DIZZY_ONE_IN = 10

    /** Vampire Guthan, Jack the Rusher, Deadman and Small Mark: what they drink and how long until the next time (60 and 30 seconds). */
    const val HEAL_PLAYER = 1
    const val HEAL_MONSTER = 2
    const val HEAL_PLAYER_REST = 100
    const val HEAL_MONSTER_REST = 50

    /** The last time; his owner's, so putting him away and out again gives no new one. */
    private val HEALED = AttributeKey<Int>()

    /** What the Haunted Queen's pup brings her. */
    const val FETCHED = 1

    /** Lil' Dick: one point, the same player at most once in 30 seconds. */
    const val PRAYER_STOLEN = 1
    const val PRAYER_REST = 50
    val PRAYER_REST_TIMER = TimerKey(resetOnDeath = true)

    /** Backstabber's poison starts at 1; the same enemy at most once in 90 seconds. */
    const val EFFECT_POISON = 1
    const val POISON_REST = 150
    val POISON_REST_TIMER = TimerKey(resetOnDeath = true)

    /**
     * Owner 2026-12-28: "mag nooit een potion boost van de tegenstander annuleren ... dit mag eens per 1.5 minuut" and "de poppetjes moeten altijd
     * drainen": boosted, brewed or neither, but the same enemy loses levels to a pet once in these 150 ticks (90 seconds), whichever pet it is.
     */
    const val DRAIN_REST = 150
    val DRAIN_REST_TIMER = TimerKey(resetOnDeath = true)

    /** The special move: every 300 cycles (3 minutes); the owner chose what each of them does on 2026-12-30. Drains 2 levels, 5% run energy. */
    const val SPECIAL_CYCLES = 300
    const val SPECIAL_DRAIN = 2
    const val SPECIAL_RUN_ENERGY = 5.0

    /** What Vampire Guthan and the Holy Pecker heal themselves with their special, and Meilyr with his First Aid. */
    const val GUTHAN_HEAL = 6
    const val PECKER_HEAL = 5
    const val AID_HEAL = 5

    /** 1 HP Dharok and Enraged Perdu: this much on top of his maximum when he is almost gone. Cow1337 with less than half his hitpoints. */
    const val RAGE_EXTRA = 2
    const val MAD_EXTRA = 2

    /** The god spells of the battle mages: Magic or Defence 3 lower; prayer points 2 at most, as Lil' Dick takes. */
    const val GOD_DRAIN = 2
    const val PRAYER_DRAIN = 2

    /** The Hopeless creature: what a meal of his enemy gives him, and how far his despair lowers Attack, Strength and Defence. */
    const val FEEDS = 1

    /** PETSPEC-2912: what Small Mark's Blood Barrage heals him, the special energy Lil' Dick scares out of a player, how long
     *  Trahaearn's crystal skin holds (five seconds) and how many more monsters a special with an area hits. */
    const val BLOOD_HEAL = 3
    const val BOO_ENERGY = 5
    const val CRYSTAL_TICKS = 8
    const val AREA_EXTRA = 2
    private const val CYCLES_PER_TICK = 30

    /** saradomin_godsword.plugin.kts and zamorak_godsword.plugin.kts. */
    private const val GODSWORD_SOUND = 3865
    private const val ZGS_IMPACT = 2104

    /** Heal Other (lunar_spells.plugin.kts). */
    private const val HEAL_OTHER_GRAPHIC = 738
    private const val HEAL_OTHER_HEIGHT = 90

    /** PETNERF-2812: at most once in 50 ticks (30 seconds), however fast he eats. */
    const val FEED_REST = 50
    const val DESPAIR_DRAIN = 1

    /** Hot Wing holds his enemy two seconds, every other ice of a pet three ([ICE_FREEZE_TICKS]). */
    const val ICE_CLEAVE_TICKS = 3

    /**
     * GEARPETS-2712, Zuriel's miasma; PETNERF-2812 (owner 2026-12-28): 5 ticks = 3 seconds. The spell itself is kept off for [MIASMA_REST] after it, as after the
     * spell; a pet slows the same enemy again after [MIASMA_PET_REST] = 90 seconds, on a timer of his own so his owner's real spell is not kept off.
     */
    const val MIASMA_TICKS = 5
    const val MIASMA_REST = 15
    const val MIASMA_PET_REST = 150
    val MIASMA_PET_TIMER = TimerKey(resetOnDeath = true)

    /**
     * PETS-TIERS-3012, Knockout Bob ("de vijand mist kort vaker"): one landed punch in ten makes his enemy dizzy: for [DIZZY_TICKS] (3 seconds) one in twenty
     * hit of his that would have landed misses, and the same enemy is not dizzy again for [DIZZY_REST] (90 seconds).
     */
    const val DIZZY_TICKS = 5
    const val DIZZY_REST = 150
    const val DIZZY_ACCURACY = 0.95
    val DIZZY_TIMER = TimerKey(resetOnDeath = true)
    val DIZZY_REST_TIMER = TimerKey(resetOnDeath = true)

    /** What is left of [attacker]'s chance to hit (SigilCombat.accuracy, which every accuracy formula ends with). */
    fun dizzyAccuracy(attacker: Pawn): Double = if (attacker.timers.has(DIZZY_TIMER)) DIZZY_ACCURACY else 1.0

    /** Verac's pet hits through armour once in so many attacks (his number, 2026-12-30); the armour of players and the real brother keep their 25%. */
    const val DEFILER_ONE_IN = 6

    /** Cow1337 always does this much to a cow, whatever his tier. */
    const val COW_HIT = 7

    /** Scrap's passive: hurt to less than a tenth of his hitpoints he heals this much, once in a fight. */
    const val REFUSE_HEAL = 10

    /** Holy Smoke's burn and the wasabi of the Sushi Chef: the damage in all, the same enemy not again for 90 seconds. */
    const val BURN_DAMAGE = 2
    const val WASABI_DAMAGE = 1
    const val BURN_REST = 150
    val BURN_REST_TIMER = TimerKey(resetOnDeath = true)

    /** Owner 2026-12-27: the four funny ones dance "zeldzaam", about once in ten minutes with nothing to do. */
    const val DANCE_CHANCE = 1000

    /** Knockout Bob's special. */
    const val POISON_DAMAGE = 2

    /** Knockout Bob: the smoke of the OSRS smoke devil in green (PetArrowTool.CLOUD), and what his enemy has to say about it. */
    private const val FART_GRAPHIC = 3715
    val FART_VICTIM = listOf("WHAT DID YOU EAT?!", "My eyes! MY EYES!", "*Gags* That's not legal!", "I can TASTE it!",
        "Something DIED in that clown!", "I give up! I GIVE UP!", "Call a healer! And a plumber!")

    /** Getting up and falling apart: the Warriors' Guild's animated armour (4166 / 4167, the same human skeleton as his own animations). */
    const val RISE_ANIMATION = 4166
    const val FALL_ANIMATION = 4167

    /** A defeated pet rests this long (100 cycles = 60 seconds) before it can be dropped again. */
    const val REST_CYCLES = 100

    enum class Brother(
        override val petName: String,
        override val source: Int,
        override val style: StyleType,
        override val focus: FamiliarSkillFocus,
        override val speed: Int,
        /** What the player reads behind his name, no strength (owner 2026-12-28: "combat levels zijn akkoord"): below the Steel titan (230). */
        override val combatLevel: Int,
        /** His maximum hit on a monster and on a player (owner 2026-12-26, NERF-2612). */
        override val maxHit: Int,
        override val maxHitPlayers: Int,
        override val range: Int,
        override val attackAnimation: Int,
        override val blockAnimation: Int,
        override val attackSound: Int,
        /** His armour's own sound (Dharok and Ahrim have none in the cache: plate steps and a soft step). */
        override val stepSound: Int,
        /**
         * His own voice: Talk-to, coming out and now and then. Before 2026-12-25 all six had GHOST_ATTACK (436), which renders at peak 10
         * of 128 - nobody could hear it. These render at peak 67-128 (measured with the client's SynthSound).
         */
        override val voice: Int,
        override val effect: Effect,
        override val special: Special,
        override val drains: Int = -1,
        override val graphic: Int = -1,
        override val graphicHeight: Int = 0,
        override val projectile: Int = -1,
        override val projectileType: ProjectileType? = null,
        override val impactGraphic: Int = -1,
        override val impactSound: Int = -1,
    ) : FightingPet {
        AHRIM(
            "Blighted Ahrim", Npcs.AHRIM_THE_BLIGHTED, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 6, 163, 6, 4, 9, OsrsSeq.HUMAN_CAST_SURGE, 2079, 10338,
            Sfx.FOOT_TRAMP_1, Sfx.BIGGHOST_APPEAR, Effect.DRAIN, Special.DRAIN, drains = Skills.STRENGTH, graphic = OsrsGfx.FIRE_SURGE_CASTING, graphicHeight = 96,
            projectile = OsrsGfx.FIRE_SURGE_TRAVEL, projectileType = ProjectileType.MAGIC, impactGraphic = OsrsGfx.FIRE_SURGE_IMPACT, impactSound = 10337,
        ),
        DHAROK(
            "1 HP Dharok", Npcs.DHAROK_THE_WRETCHED, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 6, 165, 6, 4, 1, 2067, 2063, Sfx.DHAROK_ATTACK,
            Sfx.DAGGANOTH_PLATE_BODY, Sfx.VANSTROM_LAUGHS, Effect.WRETCHED_STRENGTH, Special.RAGE,
        ),
        GUTHAN(
            "Vampire Guthan", Npcs.GUTHAN_THE_INFESTED, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 6, 162, 6, 4, 1, 2080, 2063, Sfx.GUTHAN_ATTACK,
            Sfx.GUTHAN_BREASTPLATE, Sfx.ZOMBIE_MOAN, Effect.INFESTATION, Special.HEAL,
        ),
        KARIL(
            "Karil the Silent", Npcs.KARIL_THE_TAINTED, StyleType.RANGED, FamiliarSkillFocus.RANGED, 6, 157, 6, 4, 7, 2075, 424, 2695, Sfx.KARIL_SPIKEBODY,
            Sfx.SKELETONS_HISS, Effect.DRAIN, Special.DRAIN, drains = Skills.RANGED, projectile = 27, projectileType = ProjectileType.BOLT,
        ),
        TORAG(
            "Tank Torag", Npcs.TORAG_THE_CORRUPTED, StyleType.CRUSH, FamiliarSkillFocus.DEFENCE, 6, 159, 6, 4, 1, 2068, 2063, Sfx.TORAG_ATTACK,
            Sfx.TORAG_BREASTPLATE, Sfx.GHOST_ATTACK2, Effect.DRAIN, Special.DRAIN, drains = Skills.DEFENCE,
        ),
        VERAC(
            "Verac the Merciless", Npcs.VERAC_THE_DEFILED, StyleType.STAB, FamiliarSkillFocus.ATTACK, 6, 161, 6, 4, 1, 2062, 2063, Sfx.VERAC_ATTACK,
            Sfx.VERAC_BRASSARD, Sfx.BIGGHOST_LAUGH, Effect.DEFILER, Special.PIERCE,
        ),
        ;

        /** His own weapon, shown to him in a conversation. */
        val weapon: Int
            get() =
                when (this) {
                    AHRIM -> Items.AHRIMS_STAFF
                    DHAROK -> Items.DHAROKS_GREATAXE
                    GUTHAN -> Items.GUTHANS_WARSPEAR
                    KARIL -> Items.KARILS_CROSSBOW
                    TORAG -> Items.TORAGS_HAMMERS
                    VERAC -> Items.VERACS_FLAIL
                }

        override val key: String get() = name

        // The spade every brother remembers, and his own weapon.
        override val props: List<Int> get() = listOf(Items.SPADE, weapon)
        override val riseAnimation: Int get() = RISE_ANIMATION
        override val fallAnimation: Int get() = FALL_ANIMATION

        // He climbs out of his coffin, and goes back into it.
        override val outSound: Int get() = Sfx.COFFIN_OPEN
        override val awaySound: Int get() = Sfx.COFFIN_CLOSE

        companion object {
            /** The brother npc [npcId] is, his carrying (Upgraded) copy too. */
            fun of(npcId: Int): Brother? = FightingPet.of(npcId) as? Brother
        }
    }

    /** The fighting pet npc [npcId] is, carrying or not; null for every other npc. */
    fun fighter(npcId: Int): FightingPet? = FightingPet.of(npcId)

    fun canFight(npcId: Int): Boolean = fighter(npcId) != null

    /** Whether [player] has a combat pet out: where a familiar is refused, so is he. */
    fun isOut(player: Player): Boolean = Pets.current(player)?.let { canFight(it.id) } == true

    fun combatLevel(npcId: Int): Int? = fighter(npcId)?.combatLevel

    /** The step sound of [variant], or null when it does not fight. */
    fun stepSound(variant: Pets.Variant): Int? = FightingPet.of(variant)?.stepSound

    /** Its damage and kills are its owner's, as for a familiar. */
    fun onSpawn(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(player)
        npc.setCombatLevel(brother.combatLevel)
        // While she is gone nothing hurts the Ghost Queen.
        if (brother.special == Special.FADE) npc.hitModifier = { hit -> if (PetShapes.isFaded(npc)) hit.hitmarks.forEach { it.damage = 0 } }
        if (brother.special == Special.CRYSTAL_SKIN) npc.hitModifier = { hit -> hit.hitmarks.forEach { it.damage = onSkin(npc, it.damage) } }
        if (player.attr[SPECIAL_AT] == null) player.attr[SPECIAL_AT] = player.world.currentCycle + SPECIAL_CYCLES
        // Halfway between two specials.
        if (brother.iceCycles > 0 && player.attr[ICE_AT] == null) player.attr[ICE_AT] = player.world.currentCycle + brother.iceCycles / 2
    }

    /** Hitpoints and cycle a brother had when he was put away, by pet name. */
    private val WOUNDS = AttributeKey<Map<String, Pair<Int, Int>>>()

    /** What [hitpoints] have become after [cycles] in the backpack: full after [REST_CYCLES], the same rest a defeated pet needs. */
    fun rested(
        hitpoints: Int,
        cycles: Int,
        max: Int,
    ): Int = (hitpoints + max * cycles.coerceIn(0, REST_CYCLES) / REST_CYCLES).coerceIn(1, max)

    /** The hitpoints of the pet called [name]; a name that is gone has no wounds. */
    private fun hitpointsOf(name: String): Int = FightingPet.named(name)?.hitpoints ?: 1

    /** Put away: picking a wounded pet up and dropping it again is no free healing. */
    fun onStow(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        if (npc.isDead()) return
        player.attr[WOUNDS] = player.attr[WOUNDS].orEmpty() + (brother.petName to (npc.getCurrentLifepoints() to player.world.currentCycle))
    }

    /** Out again, after the npc has its hitpoints: the wounds it still has. */
    fun onOut(
        player: Player,
        npc: Npc,
    ) {
        val brother = fighter(npc.id) ?: return
        val (hitpoints, cycle) = player.attr[WOUNDS]?.get(brother.petName) ?: return
        player.attr[WOUNDS] = player.attr[WOUNDS].orEmpty() - brother.petName
        npc.setCurrentLifepoints(rested(hitpoints, player.world.currentCycle - cycle, npc.getMaximumLifepoints()))
    }

    /**
     * PETFIJN-2712 (owner 2026-12-27: "wat gebeurd er als die doodgaat failsafes"): logging out healed a wounded pet and took away the rest of a
     * defeated one. Both are kept with the account now: `r:<seconds left>:<name>` and `w:<hitpoints>:<name>`, and the clock time of leaving, as
     * the time away counts as rest.
     */
    private val SAVED = AttributeKey<String>(persistenceKey = "fighting_pet_wounds")

    internal fun encode(
        leftAt: Long,
        rest: Pair<Int, String>?,
        wounds: Map<String, Int>,
    ): String? {
        val rows = listOfNotNull(rest?.takeIf { it.first > 0 }?.let { "r:${it.first}:${it.second}" }) + wounds.map { (name, hitpoints) -> "w:$hitpoints:$name" }
        return if (rows.isEmpty()) null else (listOf(leftAt.toString()) + rows).joinToString("|")
    }

    internal class Condition(
        val rest: Pair<Int, String>?,
        val wounds: Map<String, Int>,
    )

    /** What is left of [text] at [now]; nothing when it can't be read. */
    internal fun decode(
        text: String,
        now: Long,
        cycleTime: Int,
        max: (String) -> Int = ::hitpointsOf,
    ): Condition {
        val rows = text.split('|')
        val leftAt = rows.first().toLongOrNull() ?: return Condition(null, emptyMap())
        val away = ((now - leftAt).coerceAtLeast(0) / 1000).coerceAtMost(Int.MAX_VALUE.toLong() / 2000).toInt()
        val parts = rows.drop(1).map { it.split(':', limit = 3) }.filter { it.size == 3 && it[1].toIntOrNull() != null }
        val rest = parts.firstOrNull { it[0] == "r" }?.let { it[1].toInt() - away to it[2] }?.takeIf { it.first > 0 }
        val wounds = parts.filter { it[0] == "w" }.associate { it[2] to rested(it[1].toInt(), away * 1000 / cycleTime, max(it[2])) }.filter { (name, hitpoints) -> hitpoints < max(name) }
        return Condition(rest, wounds)
    }

    fun onLogout(player: Player) {
        val now = player.world.currentCycle
        // Logged out in the moment he fell: he is defeated all the same.
        Pets.current(player)?.let { pet ->
            val brother = fighter(pet.id)
            if (brother != null && pet.isDead()) {
                player.attr[RESTS_UNTIL] = now + REST_CYCLES
                player.attr[RESTING] = brother.petName
            } else if (brother != null) {
                onStow(player, pet)
            }
        }
        val rest = restSeconds(player).takeIf { it > 0 }?.let { it to (player.attr[RESTING] ?: "pet") }
        val wounds = player.attr[WOUNDS].orEmpty().mapValues { (name, w) -> rested(w.first, now - w.second, hitpointsOf(name)) }.filter { (name, hitpoints) -> hitpoints < hitpointsOf(name) }
        val text = encode(System.currentTimeMillis(), rest, wounds)
        if (text == null) player.attr.remove(SAVED) else player.attr[SAVED] = text
    }

    fun onLogin(player: Player) {
        val text = player.attr[SAVED] ?: return
        player.attr.remove(SAVED)
        val now = player.world.currentCycle
        val cycleTime = player.world.gameContext.cycleTime
        val condition = decode(text, System.currentTimeMillis(), cycleTime)
        condition.rest?.let { (seconds, name) ->
            player.attr[RESTS_UNTIL] = now + seconds * 1000 / cycleTime
            player.attr[RESTING] = name
        }
        if (condition.wounds.isNotEmpty()) player.attr[WOUNDS] = condition.wounds.mapValues { it.value to now }
    }

    /** He was put beside his owner, who left the fight: what is out of his reach now is forgotten, or he would run back to it again and again. */
    fun cameBack(
        player: Player,
        pet: Npc,
    ) {
        FamiliarCombat.cameBack(player, pet)
    }

    /**
     * His owner teleported out of the fight but still has the enemy as his target for a moment: a pet put down beside him ran straight back to it
     * (seen in the round of all 22 on 2026-12-27). Further than this he would be fetched back himself.
     */
    internal fun nearOwner(
        player: Player,
        target: Pawn,
    ): Boolean = gg.rsmod.plugins.content.combat.Combat.bodyWithin(player.tile, target, Familiar.FOLLOW_RECOVERY_DISTANCE)

    /** As far as the pet that reaches furthest shoots. */
    const val LEAVES_BEHIND = 9

    // ---- fighting ---------------------------------------------------------------------------------------------------

    /** The one rule left that keeps a follower out of a fight: a duel both players agreed to without summoning. */
    private fun placeRefusal(player: Player): String? =
        ActivityRestrictions.refusal(player, RestrictedAction.SUMMON)?.let { "Your pet can't fight here." }

    /** Neither fighting nor under attack. */
    fun idle(pet: Npc): Boolean = !pet.isDead() && pet.getCombatTarget() == null && !pet.isBeingAttacked()

    /** In a fight: no picking up, dismissing or rebinding (a pet almost defeated would be safe and whole again a minute later). */
    fun inFight(pet: Npc): Boolean = canFight(pet.id) && !pet.isDead() && !idle(pet)

    /** Says so and returns true when [pet] can't be put away now. */
    fun refusePutAway(
        player: Player,
        pet: Npc,
    ): Boolean {
        val brother = fighter(pet.id) ?: return false
        // PETFIJN-2712: in the moment between his last hitpoint and his fall he can't be saved into the backpack either, without his rest.
        if (pet.isDead()) return true
        if (!inFight(pet) || PetFilm.of(player) != null) return false
        player.message(PetMessages.IN_FIGHT.replace("{pet}", brother.petName))
        return true
    }

    /**
     * What a pet may fight, as a familiar: another player, a monster, a private npc of its owner's, and another player's follower where
     * that player himself may be fought. Never its owner or his follower, never somebody else's private npc.
     */
    fun validTarget(
        player: Player,
        target: Pawn,
    ): Boolean =
        when (target) {
            is Player -> target !== player
            is Npc -> {
                val owner = target.owner
                when {
                    owner == null -> true
                    owner === player -> !target.publicOwner
                    else -> target.publicOwner && AreaState.canPlayersFight(player, owner)
                }
            }
            else -> false
        }

    /** Whether [attacker] - a player, or a follower fighting for one - may attack brother [pet]: only where the owners may fight. */
    fun mayBeAttackedBy(
        pet: Npc,
        attacker: Player,
    ): Boolean {
        val owner = pet.owner ?: return false
        return owner !== attacker && AreaState.canPlayersFight(attacker, owner)
    }

    /** Whether [player]'s pet may fight [target] here, for the order and for every single attack. */
    fun mayFight(
        player: Player,
        pet: Npc,
        target: Pawn,
        silent: Boolean,
    ): Boolean {
        val refusal =
            when {
                !validTarget(player, target) -> PetMessages.NOT_THAT
                else -> placeRefusal(player)
            }
        if (refusal != null) {
            if (!silent) player.message(refusal)
            return false
        }
        return FamiliarCombat.mayFightHere(player, pet, target, silent)
    }

    /** "Attack" on the orb or the tab with a pet out. Returns true when the pet now fights [target]. */
    fun command(
        player: Player,
        target: Pawn,
        silent: Boolean = false,
    ): Boolean {
        val pet = Pets.current(player) ?: return false
        if (!canFight(pet.id)) {
            if (!silent) player.message("Your pet can't fight.")
            return false
        }
        if (!target.isAlive() || target === pet) {
            if (!silent) player.message(PetMessages.NOT_THAT)
            return false
        }
        if (!mayFight(player, pet, target, silent)) return false
        if (FamiliarCombat.refusedBySkullPrevention(player, target, silent)) return false
        if (!player.world.plugins.canAttack(player, target) || !(if (silent) Combat.canEngageQuietly(pet, target) else Combat.canEngage(pet, target))) {
            if (!silent) player.message(PetMessages.NOT_THAT)
            return false
        }
        val fresh = pet.getCombatTarget() == null
        if (!silent) FamiliarCombat.ordered(pet)
        pet.attack(target)
        val fights = pet.getCombatTarget() === target
        if (fights && fresh) {
            fighter(pet.id)?.let { BarrowsPetTalk.shout(pet, it, if (target is Player) BarrowsPetTalk.Moment.FIGHTS_PLAYER else BarrowsPetTalk.Moment.FIGHTS) }
        }
        return fights
    }

    /** Whom his owner fought last, and when. */
    private val OWNER_FIGHTS = AttributeKey<Pair<java.lang.ref.WeakReference<Pawn>, Int>>()

    /** An owner who eats or steps aside and goes on with the same enemy within this many ticks has not chosen a new one. */
    private const val PAUSE_TICKS = 10

    /**
     * Night run 1-1-2027: a guard of Graardor that hit first kept the pet busy for the whole fight, while his owner was on the general. The moment his
     * owner takes on somebody else ([chosen], [before] until then) the pet leaves his [current] enemy; an enemy he was ordered to attack
     * afterwards stays his.
     */
    fun turnsTo(
        before: Pawn?,
        chosen: Pawn?,
        current: Pawn?,
    ): Boolean = chosen != null && current != null && chosen !== before && chosen !== current

    /** Joins its owner's fight, as a familiar does ([FamiliarCombat.assist]); [retarget] is Call Follower. */
    fun assist(
        player: Player,
        retarget: Boolean = false,
    ) {
        val pet = Pets.current(player) ?: return
        if (!canFight(pet.id) || pet.isDead() || PetFilm.of(player) != null || PetFilm.onStage(player)) return
        val current = pet.getCombatTarget()
        val chosen = player.getCombatTarget()?.takeIf { it.isAlive() }
        val now = player.world.currentCycle
        val before = player.attr[OWNER_FIGHTS]?.takeIf { now - it.second <= PAUSE_TICKS }?.first?.get()
        val changed = turnsTo(before, chosen, current)
        if (chosen != null) player.attr[OWNER_FIGHTS] = java.lang.ref.WeakReference(chosen) to now
        if (current != null && !retarget && !changed) return
        val target = FamiliarCombat.ownerAssistTarget(player, FamiliarAssistMode.ASSIST) ?: return
        if (target === current || !validTarget(player, target) || !nearOwner(player, target)) return
        if (!retarget && FamiliarCombat.leftBehind(player, pet, target)) return
        command(player, target, silent = true)
    }

    /** With his owner down the fight is over for him too: he kept hitting the killer, who then hit back at a pet he can't attack. */
    private fun live(
        owner: Player,
        pet: Npc,
    ): Boolean = Pets.current(owner) === pet && !pet.isDead() && !owner.isDead()

    suspend fun handleCombat(task: QueueTask) {
        val pet = task.npc
        val owner = pet.owner
        val brother = fighter(pet.id)
        if (owner == null || brother == null) {
            pet.removeCombatTarget()
            return
        }
        var target = pet.getCombatTarget() ?: return
        // In a fight he finds his way round a tree or a rock (the follower's straight line stopped dead at the first one); following his owner
        // he walks as before.
        pet.smartPathfinding = true
        var stepped = false
        var stuck = 0
        val shoots = brother.combatClass != CombatClass.MELEE
        // Following, he keeps up with a running owner; an enemy that runs he keeps up with as well.
        pet.attr[gg.rsmod.game.model.attr.NPC_RUNS_ATTR] = true
        while (live(owner, pet) && pet.canEngageCombat(target) && !FamiliarCombat.leftBehind(owner, pet, target) && mayFight(owner, pet, target, silent = true)) {
            if (!pet.isAttackDelayReady()) {
                target = FamiliarCombat.keepUp(task, pet, 1, brother.range, shoots, stays = PetFilm.of(owner) != null) ?: break
                continue
            }
            pet.facePawn(target)
            // A pet that shoots stays where he has his target in sight: the shared range check only knows the target's east and north side, and
            // sent him back onto his owner's tile from any other.
            val inSight = shoots && inSight(pet.world.collision, pet.tile, target.tile, target.getSize(), brother.range)
            if (!inSight && !pet.moveToAttackRange(task, target, brother.range, shoots)) {
                // Near enough but something stands in between: no route "to within range" exists then, so he walks round it, up to the target.
                if (shoots && !pet.hasMoveDestination() && pet.getCombatTarget() === target) pet.moveToAttackRange(task, target, 1, projectile = false)
                stuck = if (pet.hasMoveDestination() || pet.timers.has(FROZEN_TIMER)) 0 else stuck + 1
                if (letsGo(stuck, ownersTarget = FamiliarCombat.ownerAssistTarget(owner, FamiliarAssistMode.ASSIST) === target)) break
                task.wait(1)
                target = pet.getCombatTarget() ?: break
                continue
            }
            if (!stepped && pet.tile == owner.tile && !owner.hasMoveDestination()) {
                stepped = true
                val spot = besideSpot(pet.world.collision, pet.tile, target.tile, target.getSize(), !shoots, brother.range)
                if (spot != null) {
                    pet.walkTo(spot)
                    task.wait(1)
                    target = pet.getCombatTarget() ?: break
                    continue
                }
            }
            stepped = false
            stuck = 0
            val film = PetFilm.of(owner)
            if (film?.holds == true) {
                film.inPlace = true
                task.wait(1)
                target = pet.getCombatTarget() ?: break
                continue
            }
            attack(pet, owner, target, brother)
            pet.postAttackLogic(target)
            target = FamiliarCombat.keepUp(task, pet, brother.speed, brother.range, shoots, stays = film != null) ?: break
        }
        pet.attr.remove(gg.rsmod.game.model.attr.NPC_RUNS_ATTR)
        pet.smartPathfinding = false
        pet.resetFacePawn()
        pet.removeCombatTarget()
    }

    /** This many ticks without any way to his target before a pet lets it go. */
    const val STUCK_TICKS = 5

    /**
     * PETS-9-2712: a pet that can't get to his target kept standing there for as long as it lived, while his owner already fought something
     * else. He lets it go, and his owner's next attack takes him along again ([assist]). What his owner is fighting himself he keeps trying.
     */
    fun letsGo(
        stuckTicks: Int,
        ownersTarget: Boolean,
    ): Boolean = stuckTicks >= STUCK_TICKS && !ownersTarget

    /**
     * PETS-9-2712: the shortest way to an enemy often ends on the owner's own tile, where nobody sees a small pet. One step from there: beside
     * the target for a pet that strikes, anywhere next to his owner with the target in sight for one that shoots. Null when there is no room.
     */
    fun besideSpot(
        collision: CollisionManager,
        from: Tile,
        target: Tile,
        targetSize: Int,
        melee: Boolean,
        range: Int = 1,
    ): Tile? =
        STEPS.filter { collision.canStep(from, it) }.map { from.step(it) }.firstOrNull { spot ->
            val onTarget = spot.x in target.x until target.x + targetSize && spot.z in target.z until target.z + targetSize
            !onTarget &&
                if (melee) {
                    MeleeReach.bordersWithoutWall(collision, spot, 1, 1, target, targetSize, targetSize)
                } else {
                    // Within his own reach, or he would walk straight back (Lil' Chicken casts from one tile).
                    inSight(collision, spot, target, targetSize, range)
                }
        }

    /** Whether a pet that shoots hits [target] from [from]: at most [range] tiles away, nothing in between, not on top of it. */
    fun inSight(
        collision: CollisionManager,
        from: Tile,
        target: Tile,
        targetSize: Int,
        range: Int,
    ): Boolean =
        from.height == target.height &&
            maxOf(away(from.x, target.x, targetSize), away(from.z, target.z, targetSize)) in 1..range &&
            collision.raycast(from, 1, 1, target, targetSize, targetSize, projectile = true)

    private fun away(
        from: Int,
        target: Int,
        size: Int,
    ): Int = maxOf(target - from, from - (target + size - 1), 0)

    private val STEPS =
        listOf(
            Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH, Direction.SOUTH_WEST, Direction.SOUTH_EAST, Direction.NORTH_WEST,
            Direction.NORTH_EAST,
        )

    /** Dharok's lowest hit: [DHAROK_MIN_HIT] when almost gone, less with more hitpoints left ([roll] never goes below 1 for him). */
    fun dharokMinHit(
        current: Int,
        max: Int,
    ): Int = if (max <= 0) 0 else (DHAROK_MIN_HIT * (max - current).coerceIn(0, max) + max / 2) / max

    /** His chance to hit [target]: the combat formula, and on a monster no less than [PetTiers.leastChance]. A protection prayer that stops him stays 0. */
    fun hitChance(
        pet: Npc,
        brother: FightingPet,
        target: Pawn,
    ): Double = onMonster(brother.formula.getAccuracy(pet, target), PetTiers.of(brother).tier, monster = target is Npc && target.owner == null)

    internal fun onMonster(
        chance: Double,
        tier: Int,
        monster: Boolean,
    ): Double = if (monster && chance > 0.0) maxOf(chance, PetTiers.leastChance(tier)) else chance

    /**
     * The highest hit of [brother] on [target] now. A special adds to it: Dharok's and Enraged Perdu's up to [RAGE_EXTRA] as his
     * hitpoints run out, the others one or two.
     */
    fun maxHit(
        pet: Npc,
        brother: FightingPet,
        target: Pawn,
        special: Boolean,
    ): Int {
        val normal = if (butchers(brother, target)) COW_HIT else if (target is Player) brother.maxHitPlayers else brother.maxHit
        if (!special) return normal
        return normal +
            when (brother.special) {
                Special.RAGE, Special.BERSERK -> anger(pet, RAGE_EXTRA)
                // Mad only with less than half his hitpoints left.
                Special.MAD_COW -> if (pet.getCurrentLifepoints() * 2 <= pet.getMaximumLifepoints()) MAD_EXTRA else 1
                Special.GODSWORD, Special.TEARS -> 2
                Special.JUMPSCARE, Special.AIMED_SHOT, Special.DISRUPT, Special.LIGHTNING, Special.PAN_SLAM, Special.FIRE_SURGE, Special.BLOOD_ARROW -> 1
                else -> 0
            }
    }

    /** [extra] when he is almost gone, 0 at full hitpoints. */
    private fun anger(
        pet: Npc,
        extra: Int,
    ): Int {
        val max = pet.getMaximumLifepoints()
        val missing = if (max <= 0) 0 else (max - pet.getCurrentLifepoints()).coerceIn(0, max)
        return if (max <= 0) 0 else (extra * missing + max / 2) / max
    }

    /** What Cow1337 is out for. */
    private val COWS = setOf("cow", "cow calf", "bull", "dairy cow", "zombie cow", "undead cow", "plague cow")

    fun isCow(target: Pawn): Boolean = target is Npc && target.owner == null && target.def.name.lowercase() in COWS

    /** Cow1337 against a cow: always a hit, always [COW_HIT]. */
    private fun butchers(
        brother: FightingPet,
        target: Pawn,
    ): Boolean = brother.effect == Effect.COWS && isCow(target)

    /** The rolled damage of a hit that lands, 0..[maxHit]; a special and a heavy weapon that land always hurt. */
    fun roll(
        pet: Npc,
        brother: FightingPet,
        target: Pawn,
        special: Boolean = false,
        /** A later hit of the scythe: this part of his highest hit. */
        share: Int = 1,
        /** What Turmoil adds ([PetPrayers]). */
        extra: Int = 0,
    ): Int {
        val high = ((maxHit(pet, brother, target, special) + extra) / share).coerceAtLeast(1)
        if (butchers(brother, target)) return high
        val angry = if (brother.effect == Effect.WRETCHED_STRENGTH) dharokMinHit(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) else 0
        val low = maxOf(angry, if (special || brother in PetTiers.HEAVY) 1 else 0)
        return pet.world.random(minOf(low, high)..high)
    }

    /** With his special only (owner 2026-12-30): the Scythe of vitur's second and third hit on a monster of two, three or more tiles: a half and a quarter of his highest (OSRS Wiki). */
    fun sweep(target: Pawn): List<Int> = if (target !is Npc) emptyList() else listOf(2, 4).take(target.getSize() - 1)

    // ---- the special move -------------------------------------------------------------------------------------------

    /** The cycle the next special move is ready; the player's, so putting the pet away and out again does not refill it. */
    private val SPECIAL_AT = AttributeKey<Int>()

    /** PETSPEC-2912: his owner clicked the special-move bar: the next attack that lands is the special. */
    private val SPECIAL_ORDERED = AttributeKey<Boolean>()

    /** Chosen with Talk-to: he uses his special by himself as soon as it is ready, as he did before the click. Kept with the account. */
    val AUTO_SPECIAL = AttributeKey<Boolean>(persistenceKey = "fighting_pet_auto_special")

    const val SPECIAL_BY_ITSELF = "Your combat pets use their special move as soon as it is ready."
    const val SPECIAL_ON_CLICK = "Your combat pets keep their special move until you click the special move bar in your Summoning tab."

    /** The [SPECIAL_AT] his owner was told about. */
    private val READY_TOLD = AttributeKey<Int>()

    /**
     * A click on the special-move bar with a pet out (owner 2026-12-29: "wij zouden die kunnen gebruiken om de special moves van combat pets te kunnen
     * trigeren"). Returns false when no fighting pet is out.
     */
    fun useSpecial(player: Player): Boolean {
        val pet = Pets.current(player) ?: return false
        val brother = fighter(pet.id) ?: return false
        if (brother.special == Special.NONE) return false
        val left = (player.attr[SPECIAL_AT] ?: (player.world.currentCycle + SPECIAL_CYCLES)) - player.world.currentCycle
        when {
            left > 0 -> PetMessages.note(player, brother, PetMessages.SPECIAL_WAIT, (left * player.world.gameContext.cycleTime + 999) / 1000)
            pet.getCombatTarget() == null -> {
                player.attr[SPECIAL_ORDERED] = true
                PetMessages.note(player, brother, PetMessages.SPECIAL_NEXT_FIGHT)
            }
            else -> {
                player.attr[SPECIAL_ORDERED] = true
                PetMessages.note(player, brother, PetMessages.SPECIAL_NEXT)
            }
        }
        return true
    }

    /** Tells once that the bar is full, unless he uses it by himself. */
    private fun tellReady(
        player: Player,
        brother: FightingPet,
    ) {
        if (brother.special == Special.NONE || player.attr[AUTO_SPECIAL] == true || player.attr[SPECIAL_ORDERED] == true) return
        val at = player.attr[SPECIAL_AT] ?: return
        if (player.world.currentCycle < at || player.attr[READY_TOLD] == at) return
        player.attr[READY_TOLD] = at
        PetMessages.note(player, brother, PetMessages.SPECIAL_READY)
    }

    /** Test server only: the special of the pet that is out is ready now. */
    fun fillSpecial(player: Player) {
        player.attr[SPECIAL_AT] = player.world.currentCycle
    }

    /** The special-move points of the Follower Details bar, 0..[Familiar.MAX_SPECIAL_POINTS]: full when the next special is ready. */
    fun specialPoints(player: Player): Int {
        val left = ((player.attr[SPECIAL_AT] ?: return 0) - player.world.currentCycle).coerceIn(0, SPECIAL_CYCLES)
        return (SPECIAL_CYCLES - left) * Familiar.MAX_SPECIAL_POINTS / SPECIAL_CYCLES
    }

    /** Seconds until the next special is ready, 0 = now. */
    fun specialSeconds(player: Player): Int {
        val left = ((player.attr[SPECIAL_AT] ?: (player.world.currentCycle + SPECIAL_CYCLES)) - player.world.currentCycle).coerceIn(0, SPECIAL_CYCLES)
        return (left * player.world.gameContext.cycleTime + 999) / 1000
    }

    /**
     * Whether [brother]'s next attack is his special: it is ready, and it has something to do. Guthan waits for somebody to heal; against a
     * player the I DSCIM YOU waits for a protection prayer to cut through and a Saradomin mage for prayer points to take.
     */
    fun specialDue(
        owner: Player,
        pet: Npc,
        brother: FightingPet,
        target: Pawn? = null,
    ): Boolean {
        if (brother.special == Special.NONE) return false
        val at = owner.attr[SPECIAL_AT] ?: return false
        if (owner.world.currentCycle < at) return false
        if (owner.attr[AUTO_SPECIAL] != true && owner.attr[SPECIAL_ORDERED] != true) return false
        return when (brother.special) {
            Special.HEAL, Special.FIRST_AID -> pet.getCurrentLifepoints() < pet.getMaximumLifepoints()
            // By himself he keeps it for a player who prays; on a click he strikes at once.
            Special.SEVER -> target !is Player || protects(target) || owner.attr[SPECIAL_ORDERED] == true
            // Waits until his enemy may lose levels again.
            Special.DRAIN -> target == null || !target.timers.has(DRAIN_REST_TIMER)
            Special.GOD_DRAIN ->
                target !is Player || brother.drains != Skills.PRAYER || target.getCurrentPrayerPoints() > 0 || owner.attr[SPECIAL_ORDERED] == true
            else -> true
        }
    }

    /** What the special does besides its damage, when it lands. */
    fun applySpecial(
        owner: Player,
        pet: Npc,
        target: Pawn,
        brother: FightingPet,
    ) {
        when (brother.special) {
            Special.HEAL -> {
                pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), pet.getCurrentLifepoints() + if (brother is Brother) GUTHAN_HEAL else PECKER_HEAL))
                if (brother is Brother) pet.graphic(PetArrows.onPet(GUTHAN_GRAPHIC))
                PetMessages.special(owner, brother, target)
            }
            Special.DRAIN -> {
                val drained = weaken(target, brother.drains, SPECIAL_DRAIN)
                var tired = false
                if (brother == Brother.TORAG && target is Player) {
                    tired = target.runEnergy > 0.0
                    target.runEnergy = (target.runEnergy - SPECIAL_RUN_ENERGY).coerceAtLeast(0.0)
                    target.sendRunEnergy(target.runEnergy.toInt())
                }
                drainGraphic(owner, target, brother)
                if (drained > 0 || tired) PetMessages.special(owner, brother, target, drained)
            }
            Special.GOD_DRAIN -> {
                val drained = if (brother.drains == Skills.PRAYER) leechPrayer(target, PRAYER_DRAIN) else drainTo(target, brother.drains, GOD_DRAIN)
                PetMessages.special(owner, brother, target, drained)
            }
            Special.SEVER -> PetMessages.special(owner, brother, target, if (sever(target)) 1 else 0)
            Special.RAGE, Special.PIERCE, Special.GODSWORD, Special.BERSERK, Special.DOUBLE_STAB, Special.JUMPSCARE, Special.AIMED_SHOT,
            Special.DISRUPT, Special.LIGHTNING, Special.EGG_STORM, Special.MAD_COW, Special.SNIPE, Special.DOUBLE_SHOT, Special.RAPID_FIRE, Special.DARK_BOW,
            Special.REAP, Special.GOOD_BOY, Special.ALL_YOU_CAN_EAT, Special.BANANA_SPLIT, Special.PAN_SLAM, Special.WITHDRAWAL, Special.FIRE_SURGE, Special.TEARS,
            // Iorwerth heals no more since 2026-12-30: the blood is only the look of his arrow.
            Special.BLOOD_ARROW,
            -> PetMessages.special(owner, brother, target)
            // The abyssal whip's Energy Drain: a tenth of a player's run energy.
            Special.WHIP_LASH -> {
                val taken = if (target is Player) minOf(SPECIAL_RUN_ENERGY, target.runEnergy) else 0.0
                if (target is Player && taken > 0) {
                    target.runEnergy -= taken
                    target.sendRunEnergy(target.runEnergy.toInt())
                }
                PetMessages.special(owner, brother, target, taken.toInt())
            }
            Special.BIG_BOO -> {
                val taken = if (target is Player) minOf(BOO_ENERGY, AttackTab.getEnergy(target)) else 0
                if (target is Player && taken > 0) AttackTab.setEnergy(target, AttackTab.getEnergy(target) - taken)
                PetMessages.special(owner, brother, target, taken)
            }
            Special.BLOOD_BARRAGE -> {
                val healed = minOf(BLOOD_HEAL, pet.getMaximumLifepoints() - pet.getCurrentLifepoints()).coerceAtLeast(0)
                pet.setCurrentLifepoints(pet.getCurrentLifepoints() + healed)
                PetMessages.special(owner, brother, target, healed)
            }
            Special.MIASMIC_BARRAGE -> {
                miasma(target)
                PetMessages.special(owner, brother, target)
            }
            Special.FIRST_AID -> {
                // Only in a film is there nothing to heal ([specialDue]).
                pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), pet.getCurrentLifepoints() + AID_HEAL))
                pet.graphic(PetArrows.onPet(HEAL_OTHER_GRAPHIC), petHeight(HEAL_OTHER_HEIGHT))
                FamiliarAudio.play(owner, Sfx.LUNAR_HEAL_OTHER_INDIVIDUAL, at = pet.tile)
                PetMessages.special(owner, brother, target, AID_HEAL)
            }
            // Two seconds, and never on top of another freeze.
            Special.ICE_CLEAVE -> {
                if (!target.isDead() && target.petFreeze(ICE_CLEAVE_TICKS, owner)) target.graphic(ZGS_IMPACT)
                PetMessages.special(owner, brother, target)
            }
            Special.CRYSTAL_SKIN -> {
                pet.attr[HARD_UNTIL] = pet.world.currentCycle + CRYSTAL_TICKS
                PetMessages.special(owner, brother, target)
            }
            Special.DESPAIR -> {
                val drained = listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).maxOf { drainTo(target, it, DESPAIR_DRAIN) }
                if (drained > 0) PetMessages.special(owner, brother, target, drained)
            }
            // The skeletons bring her three more in hits of one; Protect from Summoning keeps them off as it does her.
            Special.RAISE -> {
                PetMessages.special(owner, brother, target)
                PetCompanions.raise(owner, pet, target) { hurts -> boneStrike(owner, pet, target, brother, hurts) }
            }
            Special.FADE -> {
                PetShapes.fade(pet)
                PetMessages.special(owner, brother, target)
            }
            // Owner 2026-12-29 ("dit moet hilarisch zijn", then "Scheetwolk"): the smell poisons, and who stands in it says so.
            Special.FART_CLOUD -> {
                if (!target.isDead()) {
                    if (!Poison.isPoisoned(target)) Poison.poison(target, POISON_DAMAGE)
                    target.forceChat(FART_VICTIM[pet.world.random(FART_VICTIM.size - 1)])
                }
                PetMessages.special(owner, brother, target)
            }
            Special.NONE -> return
        }
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.SPECIAL)
    }

    /**
     * One skeleton's swing: 1 when it gets past his defence, else 0. One that does not [hurts] is only the movement: a 0 would count as an attack
     * on a player and keep him from teleporting and logging out for as long as they swing.
     */
    private fun boneStrike(
        owner: Player,
        pet: Npc,
        target: Pawn,
        brother: FightingPet,
        hurts: Boolean,
    ) {
        if (!hurts || !mayFight(owner, pet, target, silent = true)) return
        val lands = !FamiliarCombat.blockedBySummoningProtection(target) && hitChance(pet, brother, target) >= pet.world.randomDouble()
        FamiliarCombat.dealLedgerHit(
            familiar = pet, target = target, ledgerMaxHit = 1 * FamiliarCombat.LEDGER_UNITS_PER_HITPOINT, landHit = lands, delay = 1, hitType = HitType.MELEE,
            minHitpoints = if (lands) 0.9 else 0.1,
            onHit = { hit ->
                val dealt = hit.hit.hitmarks.sumOf { it.damage }.coerceAtMost(target.getMaximumLifepoints())
                if (dealt > 0 && owner.isOnline && owner.attr[XP_LOCK] != true) FamiliarCombat.creditExperience(owner, brother.focus, dealt)
            },
        )
    }

    /** [MONSTER_FLOOR] levels: a long fight never takes more than this from a monster, a player gets his levels back faster than they go. */
    private const val MONSTER_FLOOR = 10

    /** The Barrows drain: [amount] of [skill], also from a boost, once in [DRAIN_REST] per enemy. Returns what went. */
    fun weaken(
        target: Pawn,
        skill: Int,
        amount: Int,
    ): Int {
        if (target.timers.has(DRAIN_REST_TIMER)) return 0
        val before = SpecialAttackSupport.currentLevel(target, skill)
        val room = if (target is Player) before else before - (SpecialAttackSupport.baseLevel(target, skill) - MONSTER_FLOOR)
        SpecialAttackSupport.drain(target, skill, minOf(amount, room))
        val drained = (before - SpecialAttackSupport.currentLevel(target, skill)).coerceAtLeast(0)
        if (drained > 0) target.timers[DRAIN_REST_TIMER] = DRAIN_REST
        return drained
    }

    /** [skill] of [target] to at most [amount] below its own level: a fight never drains it further and further. Returns what went. */
    private fun drainTo(
        target: Pawn,
        skill: Int,
        amount: Int,
    ): Int {
        val before = SpecialAttackSupport.currentLevel(target, skill)
        SpecialAttackSupport.drain(target, skill, minOf(amount, before - (SpecialAttackSupport.baseLevel(target, skill) - amount)))
        return (before - SpecialAttackSupport.currentLevel(target, skill)).coerceAtLeast(0)
    }

    /** Takes up to [most] prayer points of a player; a monster has none. Returns how many. */
    private fun leechPrayer(
        target: Pawn,
        most: Int,
    ): Int {
        if (target !is Player) return 0
        val points = minOf(most, target.getCurrentPrayerPoints())
        if (points > 0) target.decreasePrayerPoints(points)
        return points
    }

    private fun protects(player: Player): Boolean = CombatClass.values().any { player.isProtectedFrom(it) }

    /**
     * The dragon scimitar's Sever without its five seconds: every protection prayer and curse goes off and may go straight on again (owner
     * 2026-12-27). False when none was on.
     */
    private fun sever(target: Pawn): Boolean {
        if (target !is Player || !protects(target)) return false
        listOf(Prayer.PROTECT_FROM_MAGIC, Prayer.PROTECT_FROM_MISSILES, Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_SUMMONING).forEach { Prayers.deactivate(target, it) }
        listOf(AncientCurse.DEFLECT_MAGIC, AncientCurse.DEFLECT_MISSILES, AncientCurse.DEFLECT_MELEE, AncientCurse.DEFLECT_SUMMONING)
            .forEach { AncientCurses.deactivateCurse(target, it) }
        RuinousPowers.deactivateProtection(target)
        return true
    }

    private fun drainGraphic(
        owner: Player,
        target: Pawn,
        brother: FightingPet,
    ) {
        when (brother) {
            Brother.TORAG -> target.graphic(TORAG_GRAPHIC)
            Brother.KARIL -> target.graphic(KARIL_GRAPHIC, HEAD_HEIGHT)
            else -> {
                target.graphic(AHRIM_GRAPHIC, HEAD_HEIGHT)
                FamiliarAudio.play(owner, Sfx.AHRIMS_AURA, at = target.tile)
            }
        }
    }

    /** One in so many of his landed hits has [effect]; 0 = it is not rolled after a hit. */
    fun effectOneIn(effect: Effect): Int =
        when (effect) {
            Effect.INFESTATION, Effect.LEECH_BLOOD -> HEAL_ONE_IN
            Effect.DRAIN -> DRAIN_ONE_IN
            Effect.FETCH -> FETCH_ONE_IN
            Effect.LEECH_PRAYER -> PRAYER_ONE_IN
            Effect.BURN -> BURN_ONE_IN
            Effect.POISON -> POISON_ONE_IN
            Effect.MIASMA -> MIASMA_ONE_IN
            Effect.DIZZY -> DIZZY_ONE_IN
            else -> 0
        }

    private fun effectRolls(
        pet: Npc,
        brother: FightingPet,
    ): Boolean = effectOneIn(brother.effect).let { it > 0 && pet.world.random(it - 1) == 0 }

    // ---- Ahrim's ice ------------------------------------------------------------------------------------------------

    /**
     * Blighted Ahrim's ice (owner 2026-12-26: "laat ahrims pet ook om de zoveel momenten ice barrage casten en ice blitz puur random"): one
     * in [ICE_CHANCE] of his casts, by pure chance, is an Ice Blitz or an Ice Barrage instead of Fire Surge - as often the one as the
     * other. Animation and graphics are the spell's own ([CombatSpell]), the sounds too ([SpellSounds]).
     * Weakened on purpose (owner, the same evening: "generfd", then "de freeze nerfen naar 5 seconden", 2026-12-28 "ja alles naar 3 sec"): one target, his ordinary damage
     * (8 at most, 6 on a player; the real spells 26 and 30) and a freeze of [ICE_FREEZE_TICKS] that never adds to another freeze and never stands in
     * the way of one (Pawn.petFreeze; the real spells hold 24 and 32 ticks).
     */
    const val ICE_CHANCE = 15

    /** 5 ticks = 3 seconds, for every pet with ice. */
    const val ICE_FREEZE_TICKS = 5
    val ICE_SPELLS = listOf(CombatSpell.ICE_BLITZ, CombatSpell.ICE_BARRAGE)

    /** Durial321 and Cold Blooded (owner 2026-12-30); Death attacks twice as often and has it half as often. */
    const val DURIAL_ICE_CHANCE = 13
    const val DEATH_ICE_CHANCE = 24

    /** One in this many attacks is ice. */
    fun iceChance(brother: FightingPet): Int = if (brother == UniquePet.DEATH) DEATH_ICE_CHANCE else DURIAL_ICE_CHANCE

    /**
     * Haunted Queen (owner 2026-12-27: "laat hem ook om de zoveel minuten een ice blitz kunnen casten als die in combat is ... zelfde regels als
     * de andere max 5 seconden freeze timer niet stackable"): every 300 cycles (3 minutes since 2026-12-30), the first hit after that; frozen by [iceLands] as any
     * pet does it.
     */
    const val ICE_CYCLES = 300

    /** The cycle her next Ice Blitz is ready; the player's, so putting her away and out again does not refill it. */
    private val ICE_AT = AttributeKey<Int>()

    fun iceDue(
        owner: Player,
        brother: FightingPet,
    ): Boolean = brother.iceCycles > 0 && owner.world.currentCycle >= (owner.attr[ICE_AT] ?: Int.MAX_VALUE)

    /** The ice spell of this cast, null = [brother]'s ordinary attack. */
    fun iceSpell(
        world: World,
        brother: FightingPet,
    ): CombatSpell? =
        when {
            brother == Brother.AHRIM -> if (world.random(ICE_CHANCE - 1) != 0) null else ICE_SPELLS[world.random(ICE_SPELLS.size - 1)]
            brother.effect == Effect.ICE -> if (world.random(DURIAL_ICE_CHANCE - 1) != 0) null else CombatSpell.ICE_BARRAGE
            // PKERPETS-2812 (owner 2026-12-28: "teleblocked mag ice barrage doen", the other one "soms ice blitz").
            brother.ice.isNotEmpty() -> if (world.random(iceChance(brother) - 1) != 0) null else brother.ice.let { if (it.size == 1) it[0] else it[world.random(it.size - 1)] }
            else -> null
        }

    /** Until this cycle his crystal skin halves what hurts him. */
    private val HARD_UNTIL = AttributeKey<Int>()

    /** What [damage] is on his crystal skin: half, rounded up. */
    internal fun onSkin(
        pet: Npc,
        damage: Int,
    ): Int = if ((pet.attr[HARD_UNTIL] ?: 0) > pet.world.currentCycle) (damage + 1) / 2 else damage

    /** Zuriel's miasma on a player who is not slowed and was not just now. True when it took hold. */
    private fun miasma(target: Pawn): Boolean {
        if (target !is Player || target.isDead()) return false
        if (target.timers.has(MIASMIC_TIMER) || target.timers.has(MIASMIC_IMMUNITY_TIMER) || target.timers.has(MIASMA_PET_TIMER)) return false
        target.timers[MIASMIC_TIMER] = MIASMA_TICKS
        target.timers[MIASMIC_IMMUNITY_TIMER] = MIASMA_TICKS + MIASMA_REST
        target.timers[MIASMA_PET_TIMER] = MIASMA_PET_REST
        return true
    }

    /** The yellow birds and the sound of every stun in the game; he can still walk and fight. False when he was dizzy less than [DIZZY_REST] ago. */
    private fun dizzy(
        owner: Player,
        target: Pawn,
    ): Boolean {
        if (target.isDead() || target.timers.has(DIZZY_REST_TIMER)) return false
        target.timers[DIZZY_TIMER] = DIZZY_TICKS
        target.timers[DIZZY_REST_TIMER] = DIZZY_REST
        target.graphic(Gfx.STUNNED_YELLOW_BIRDS, NpcHeight.hit(target, BIRDS_HEIGHT))
        FamiliarAudio.play(owner, Sfx.STUNNED, at = target.tile)
        return true
    }

    private const val BIRDS_HEIGHT = 124

    /** The other monsters a special with an area hits: in multi-way combat, next to his enemy (REAP: next to himself), none that he may not fight. */
    private fun around(
        owner: Player,
        pet: Npc,
        target: Pawn,
        special: Special,
    ): List<Npc> {
        if (!special.area || target !is Npc || !target.tile.isMulti(pet.world)) return emptyList()
        val centre = if (special == Special.REAP) pet.tile else target.tile
        val near = mutableListOf<Npc>()
        pet.world.npcs.forEach { npc ->
            if (npc !== target && npc !== pet && npc.owner == null && npc.isAlive() && npc.tile.height == centre.height && npc.tile.isWithinRadius(centre, 1)) near += npc
        }
        return near.filter { mayFight(owner, pet, it, silent = true) && pet.world.plugins.canAttack(owner, it) && Combat.canEngageQuietly(pet, it) }.take(AREA_EXTRA)
    }

    /** An ice cast that hits: its graphic and sound on [target], and the short freeze when nothing else holds it. True when it froze him. */
    fun iceLands(
        owner: Player,
        target: Pawn,
        spell: CombatSpell,
    ): Boolean {
        spell.impactGfx?.let { target.graphic(it) }
        SpellSounds.of(spell)?.let { FamiliarAudio.play(owner, it.impact, at = target.tile) }
        if (target.isDead() || !target.petFreeze(ICE_FREEZE_TICKS, owner)) return false
        // Client Timers & Buffs: the freeze box shows this spell.
        if (target is Player) target.attr[gg.rsmod.plugins.content.mechanics.hud.BuffTimers.FREEZE_SPELL] = spell.uniqueId
        return true
    }

    /** The look of a special with a weapon's own move; the others look like his ordinary attack. */
    internal class Move(
        val animation: Int?,
        val graphic: Int,
        val height: Int,
        val sound: Int,
        /** What flies instead of his ordinary shot, -1 = the same. */
        val projectile: Int = -1,
        /** Heard at his enemy when it lands. */
        val impactSound: Int = -1,
        /** How it flies, when not as his ordinary shot. */
        val projectileType: ProjectileType? = null,
        /** On his enemy when it lands, instead of his ordinary one. */
        val impactGraphic: Int = -1,
        /** Heard at the same moment as [sound]. */
        val second: Int = -1,
        /** What it hits with, when not his own style. */
        val hitType: HitType? = null,
        /** The swing of every hit after the first ([Special.beat]), or of the only one after [Special.lead]; -1 = none, with [nextSound]. */
        val next: Int = -1,
        val nextSound: Int = -1,
    )

    internal fun move(brother: FightingPet): Move? =
        when (brother.special) {
            // The Judgement as a player makes it (armadyl_godsword.plugin.kts), with the two sounds of that swing: the blade and the blow.
            Special.GODSWORD -> Move(11989, 2113, 0, 3865, impactSound = 6980)
            Special.SEVER -> Move(12031, 2118, 0, SEVER_SOUND)
            Special.DOUBLE_STAB -> Move(Anims.DRAGON_DAGGER_SPECIAL, Gfx.DRAGON_DAGGER_SPECIAL, 92, Sfx.PUNCTURE)
            Special.JUMPSCARE -> Move(PetShapes.SCARE, -1, 0, Sfx.SCREAM2)
            // Power of Death, the special of the Staff of the dead in her hand (staff_of_the_dead.plugin.kts), which has no sound: her own spell's.
            // Cold Blooded has no staff: his skeletons come with an ordinary shot.
            Special.RAISE ->
                if (brother.combatClass == CombatClass.MAGIC) {
                    Move(STAFF_OF_THE_DEAD_SPECIAL, OsrsGfx.SOTD_SPECIAL_START, 0, brother.attackSound)
                } else {
                    Move(brother.attackAnimation, -1, 0, brother.attackSound)
                }
            // Saradomin's Blessed Lightning (osrs_melee_specials.plugin.kts): magic damage, the lightning on his enemy.
            Special.LIGHTNING ->
                Move(
                    OsrsSeq.BLESSED_SARADOMIN_SWORD_SPECIAL_PLAYER, -1, 0, BLESSED_LIGHTNING_SOUND, impactGraphic = Gfx.SARADOMIN_SWORD_SPECIAL_TARGET_EFFECT,
                    hitType = HitType.MAGIC,
                )
            // Concentrated Shot (heavy_ballista.plugin.kts).
            Special.FADE -> Move(OsrsSeq.BALLISTA_SPECIAL_ATTACK, OsrsGfx.BALLISTA_SPECIAL, 0, Sfx.POWERSHOT)
            // The aimed shot of the Hand cannon (hand_cannon.plugin.kts); the animation carries the bang.
            Special.AIMED_SHOT -> Move(HandCannon.SPECIAL_ANIMATION, HandCannon.SPECIAL_GRAPHIC, 0, -1, projectileType = ProjectileType.HAND_CANNON_SPECIAL)
            // Disrupt (voidwaker.plugin.kts): magic damage, lightning on the enemy, two sounds at once.
            Special.DISRUPT ->
                Move(
                    OsrsSeq.HUMAN_SPECIAL02_VOIDWAKER, OsrsGfx.VOIDWAKER_SPECIAL, 0, OsrsSfx.SUPERIOR_DEMONBANE_CAST, impactGraphic = OsrsGfx.VOIDWAKER_IMPACT,
                    second = OsrsSfx.TOA_WARDENS_SQUARE_THUNDER1, hitType = HitType.MAGIC,
                )
            // The abyssal whip's own light and sound (melee_specials.plugin.kts).
            Special.WHIP_LASH -> Move(null, -1, 0, Sfx.ENERGYDRAIN, impactGraphic = 341)
            // The birds of the gods: the Saradomin and Zamorak godswords' own light and sound, and Claws of Guthix. The brother's heal has his own.
            Special.HEAL -> if (brother is Brother) null else Move(null, 2109, 0, GODSWORD_SOUND)
            Special.ICE_CLEAVE -> Move(null, 1221, 0, GODSWORD_SOUND)
            Special.GOD_DRAIN -> if (brother == UniquePet.TWEET) Move(null, -1, 0, brother.attackSound, impactGraphic = 3160, impactSound = 1653) else null
            // He barks before he bites.
            Special.GOOD_BOY -> Move(brother.riseAnimation, -1, 0, Sfx.PET_DOG_BARK)
            Special.BIG_BOO -> Move(null, -1, 0, Sfx.BIGGHOST_LAUGH)
            // The punch, what he lets go at the same moment, and the green cloud on his enemy.
            Special.FART_CLOUD -> Move(null, -1, 0, brother.attackSound, second = Sfx.SWAMP_FART_3, impactSound = Sfx.SWAMP_FART_1, impactGraphic = FART_GRAPHIC)
            // The magic longbow's Powershot, which never misses, and the magic shortbow's Snapshot (ranged_specials.plugin.kts).
            Special.SNIPE -> Move(null, 250, 96, Sfx.POWERSHOT)
            Special.DOUBLE_SHOT -> Move(1074, 256, 100, Sfx.SNAPSHOT)
            // The dark bow with dragon arrows.
            Special.DARK_BOW -> Move(426, -1, 0, Sfx.DARKBOW_DRAGON_ATTACK, projectile = 1099, impactSound = Sfx.DARKBOW_SHADOW_IMPACT, impactGraphic = 1100)
            // Blood Barrage's light on his enemy.
            Special.BLOOD_ARROW ->
                Move(null, brother.graphic, brother.graphicHeight, brother.attackSound, impactGraphic = 377, impactSound = BreachMonsters.SFX_BLOOD_BARRAGE_IMPACT)
            // Power of Death of the Staff of the dead, the special that halves damage too.
            Special.CRYSTAL_SKIN -> Move(null, OsrsGfx.SOTD_SPECIAL_START, 0, brother.attackSound)
            Special.BANANA_SPLIT -> Move(null, -1, 0, brother.attackSound, next = brother.attackAnimation, nextSound = brother.attackSound)
            Special.PAN_SLAM -> Move(null, -1, 0, brother.attackSound, impactSound = Sfx.CLANG2)
            // The granite maul's Quick Smash (melee_specials.plugin.kts), twice.
            Special.WITHDRAWAL -> Move(MAUL_SPECIAL, MAUL_GRAPHIC, 96, Sfx.QUICKSMASH, next = MAUL_SPECIAL, nextSound = Sfx.QUICKSMASH)
            Special.FIRE_SURGE ->
                Move(
                    null, OsrsGfx.FIRE_SURGE_CASTING, 96, FIRE_SURGE_CAST, projectile = OsrsGfx.FIRE_SURGE_TRAVEL, impactSound = FIRE_SURGE_HIT,
                    impactGraphic = OsrsGfx.FIRE_SURGE_IMPACT,
                )
            // The Cry emote, then whatever he holds.
            Special.TEARS -> Move(Anims.EMOTE_CRY, -1, 0, Sfx.HUMAN_CRY_3, next = brother.attackAnimation, nextSound = brother.attackSound)
            else -> null
        }

    private const val MAUL_SPECIAL = 1667
    private const val MAUL_GRAPHIC = 340

    /** SpellSounds, Fire Surge. */
    private const val FIRE_SURGE_CAST = 10338
    private const val FIRE_SURGE_HIT = 10337

    /** PETSPEC-2912, the Pet remote (admin, for his films): his next attack lands and has his effect or his special, in a real fight. */
    private val REMOTE = AttributeKey<PetFilm.Kind>()

    fun remote(
        player: Player,
        kind: PetFilm.Kind,
    ) {
        player.attr[REMOTE] = kind
    }

    private fun attack(
        pet: Npc,
        owner: Player,
        target: Pawn,
        brother: FightingPet,
    ) {
        // Between two lives he lies on the ground.
        if (PetShapes.isDown(pet)) return
        PetMessages.fights(owner, pet, brother, target)
        // PETTOOL-2712: in a film every attack lands, and the special or the effect comes when the film is about it and at no other time.
        val film = PetFilm.of(owner)
        // Rolled first: a special that misses stays ready, and only one that lands shows its own move.
        val remote = owner.attr[REMOTE].takeIf { film == null }
        if (remote != null) owner.attr.remove(REMOTE)
        val forced = film != null || remote != null
        val due = film?.forces(PetFilm.Kind.SPECIAL) ?: (remote == PetFilm.Kind.SPECIAL && brother.special != Special.NONE || remote == null && specialDue(owner, pet, brother, target))
        // Verac's special goes through defence and prayer alike; nobody else gets past Protect from / Deflect Summoning.
        val blocked = FamiliarCombat.blockedBySummoningProtection(target)
        // Verac "Defiler": one in [DEFILER_ONE_IN] of his attacks ignores the target's defence.
        val forcedEffect = film?.forces(PetFilm.Kind.EFFECT) == true || remote == PetFilm.Kind.EFFECT
        val defiled = brother.effect == Effect.DEFILER && (forcedEffect || pet.world.random(DEFILER_ONE_IN - 1) == 0)

        val raging = PetPrayers.turmoil(owner, pet, brother, target)

        fun rollHit(share: Int = 1): Int {
            // The Voidwaker and the Powershot never miss, but Protect from Summoning still keeps them off.
            val lands = (due && brother.special == Special.PIERCE) ||
                (!blocked && (defiled || (due && (brother.special == Special.DISRUPT || brother.special == Special.SNIPE)) || butchers(brother, target) || hitChance(pet, brother, target) >= pet.world.randomDouble()))
            return if (forced) roll(pet, brother, target, due, share).coerceAtLeast(1) else if (lands) roll(pet, brother, target, due, share, raging) else 0
        }
        val first = rollHit()
        val damages =
            when {
                // The second stab is half as hard.
                due && brother.special == Special.DOUBLE_STAB -> listOf(first, rollHit(2))
                due && brother.special.shots.isNotEmpty() -> listOf(first) + brother.special.shots.map { rollHit(it) }
                due && brother.sweeps -> listOf(first) + sweep(target).map { rollHit(it) }
                else -> listOf(first)
            }
        val specialLands = due && damages.any { it > 0 }
        if (specialLands) {
            owner.attr[SPECIAL_AT] = owner.world.currentCycle + SPECIAL_CYCLES
            owner.attr.remove(SPECIAL_ORDERED)
        }
        film?.shown()

        val ice =
            when {
                specialLands -> null
                forced -> if (!forcedEffect) null else if (brother.effect == Effect.ICE) CombatSpell.ICE_BARRAGE else brother.ice.firstOrNull().takeIf { brother.effect == Effect.NONE }
                damages.any { it > 0 } && iceDue(owner, brother) -> CombatSpell.ICE_BLITZ
                else -> iceSpell(pet.world, brother)
            }
        if (ice != null && film == null && brother.iceCycles > 0) owner.attr[ICE_AT] = owner.world.currentCycle + brother.iceCycles
        val move = if (specialLands) move(brother) else null
        val animation = move?.animation ?: ice?.castAnimation?.first() ?: brother.attackAnimations.let { it[pet.world.random(it.size - 1)] }
        val attackSound = move?.sound ?: ice?.let { SpellSounds.of(it)?.cast } ?: brother.attackSound
        val projectile = ice?.projectile ?: move?.projectile?.takeIf { it >= 0 } ?: brother.projectile
        pet.prepareAttack(brother.combatClass, brother.style, if (brother.combatClass == CombatClass.MELEE) WeaponStyle.CONTROLLED else WeaponStyle.ACCURATE)
        pet.animate(animation, priority = true)
        PetShapes.settle(pet.world, pet, animation)
        when {
            move != null -> if (move.graphic >= 0) pet.graphic(PetArrows.onPet(move.graphic), brother.height(move.height))
            ice != null -> ice.castGfx?.let { pet.graphic(PetArrows.onPet(it.id), brother.height(it.height)) }
            brother.graphic >= 0 -> pet.graphic(PetArrows.onPet(brother.graphic), brother.height(brother.graphicHeight))
        }
        // One source per sound: an animation whose own sound reaches his owner is already heard by everyone near it.
        if (attackSound >= 0 && !NpcCombatAudio.heardFromPet(pet, animation)) FamiliarAudio.play(owner, attackSound, at = pet.tile)
        if (move != null && move.second >= 0) FamiliarAudio.play(owner, move.second, at = pet.tile)
        if (brother.combatClass == CombatClass.MELEE) target.animate(CombatConfigs.getBlockAnimation(target), priority = false)

        if (move != null && move.next >= 0) swingsAgain(owner, pet, brother.special, move)

        var delay = 1
        // The owner 2026-12-26: "de pijl van ahrims pet wordt te hoog afgevuurd", Karil's too - a man's height, for a small pet. Ice Blitz has
        // no projectile of its own, a melee pet's ice (Durial321) flies like any spell's.
        val type = move?.projectileType ?: brother.projectileType ?: ProjectileType.MAGIC.takeIf { ice != null }
        if (type != null && projectile >= 0) {
            // Of three eggs or arrows each leaves a game tick after the one before.
            for (shot in 0..if (specialLands) brother.special.shots.size else 0) {
                val leaves = type.delay + shot * CYCLES_PER_TICK
                pet.world.spawn(
                    pet.createProjectile(
                        target, projectile, startHeight = brother.height(type.startHeight),
                        endHeight = NpcHeight.hit(target, type.endHeight), angle = brother.height(type.angle),
                        steepness = type.steepness, delay = leaves, lifespan = leaves + Combat.getProjectileLifespan(pet, target.tile, type),
                    ),
                )
            }
        }
        if (brother.combatClass != CombatClass.MELEE || ice != null) delay = MagicCombatStrategy.getHitDelay(pet.getCentreTile(), target.getCentreTile())
        if (BarrowsPetTalk.hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints())) BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.WEAK)
        // Of two stabs the first that lands carries the special.
        val carries = damages.indexOfFirst { it > 0 }
        damages.forEachIndexed { i, damage ->
            FamiliarCombat.dealLedgerHit(
                familiar = pet,
                target = target,
                ledgerMaxHit = damage * FamiliarCombat.LEDGER_UNITS_PER_HITPOINT,
                landHit = damage > 0,
                delay = if (specialLands) delay + brother.special.lead + if (brother.special.shots.isEmpty()) 0 else i * brother.special.beat else delay,
                minHitpoints = if (damage > 0) damage - 0.1 else 0.1,
                onHit = { hit ->
                    if (live(owner, pet) && owner.isOnline) {
                        val dealt = hit.hit.hitmarks.sumOf { it.damage }.coerceAtMost(target.getMaximumLifepoints())
                        if (target is Npc) FamiliarAudio.playTargetDefend(owner, target)
                        if (dealt > 0) {
                            if (ice != null) {
                                if (iceLands(owner, target, ice)) PetMessages.freezes(owner, brother, target)
                                if (forcedEffect) BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
                            } else {
                                if (move != null && move.impactGraphic >= 0) target.graphic(move.impactGraphic)
                                if (brother.impactGraphic >= 0) target.graphic(brother.impactGraphic, brother.impactHeight)
                                val impactSound = move?.impactSound?.takeIf { it >= 0 } ?: brother.impactSound
                                if (impactSound >= 0) FamiliarAudio.play(owner, impactSound, at = target.tile)
                            }
                            if (owner.attr[XP_LOCK] != true && film == null) FamiliarCombat.creditExperience(owner, brother.focus, dealt)
                            if (film == null) PetPrayers.hit(owner, pet, brother, target)
                            when {
                                specialLands && i == carries -> applySpecial(owner, pet, target, brother)
                                specialLands -> {}
                                forced && !forcedEffect -> {}
                                else -> applyEffect(owner, pet, target, brother, dealt, defiled, forced = forcedEffect)
                            }
                        }
                        BarrowsPetMoments.petHit(owner, pet, brother, target, dealt)
                    }
                },
                hitType = if (ice != null) HitType.MAGIC else move?.hitType ?: brother.hitType,
            )
        }
        if (specialLands && film == null) around(owner, pet, target, brother.special).forEach { splash(owner, pet, it, brother, delay) }
    }

    /** The later swings of a special, unless he is put away or falls in the meantime. */
    private fun swingsAgain(
        owner: Player,
        pet: Npc,
        special: Special,
        move: Move,
    ) {
        pet.world.queue {
            repeat(special.shots.size.coerceAtLeast(1)) {
                wait(special.beat.takeIf { special.lead == 0 } ?: special.lead)
                if (!live(owner, pet) || !owner.isOnline) return@queue
                pet.animate(move.next, priority = true)
                if (move.graphic >= 0) pet.graphic(PetArrows.onPet(move.graphic), move.height)
                if (move.nextSound >= 0 && !NpcCombatAudio.heardFromPet(pet, move.next)) FamiliarAudio.play(owner, move.nextSound, at = pet.tile)
            }
        }
    }

    /** A monster next to his enemy takes at most half of his highest hit; it gives experience as any other. */
    private fun splash(
        owner: Player,
        pet: Npc,
        target: Npc,
        brother: FightingPet,
        delay: Int,
    ) {
        val damage = if (hitChance(pet, brother, target) >= pet.world.randomDouble()) roll(pet, brother, target, special = false, share = 2) else 0
        FamiliarCombat.dealLedgerHit(
            familiar = pet, target = target, ledgerMaxHit = damage * FamiliarCombat.LEDGER_UNITS_PER_HITPOINT, landHit = damage > 0, delay = delay,
            minHitpoints = if (damage > 0) damage - 0.1 else 0.1,
            onHit = { hit ->
                val dealt = hit.hit.hitmarks.sumOf { it.damage }.coerceAtMost(target.getMaximumLifepoints())
                if (dealt > 0 && brother.impactGraphic >= 0) target.graphic(brother.impactGraphic, brother.impactHeight)
                if (dealt > 0 && owner.isOnline && owner.attr[XP_LOCK] != true) FamiliarCombat.creditExperience(owner, brother.focus, dealt)
            },
            hitType = brother.hitType,
        )
    }

    /**
     * What follows a successful hit: Guthan heals himself for the damage, the drains lower one undrained level. They show the real set effect
     * graphics (Near-Reality CombatUtilities.java:49-52: 398 on Guthan, 399 / 400 / 401 on the target; the 667 cache has all four). Dharok's and
     * Verac's effects have no graphic of their own. The unique pets (owner 2026-12-27, one hit in five): prayer points, the damage as his own
     * hitpoints, or poison from 2 - never on somebody who is poisoned already.
     */
    fun applyEffect(
        owner: Player,
        pet: Npc,
        target: Pawn,
        brother: FightingPet,
        dealt: Int,
        defiled: Boolean = false,
        /** PETTOOL-2712: this hit is the one the film is about, no roll. */
        forced: Boolean = false,
    ) {
        when (brother.effect) {
            // Rolled before the hit; this only tells it.
            Effect.DEFILER -> {
                if (defiled) PetMessages.effect(owner, brother, target)
                if (!forced) return
            }
            Effect.COWS -> {
                if (!forced && (!isCow(target) || (!target.isDead() && target.getCurrentLifepoints() > 0))) return
                PetMessages.effect(owner, brother, target)
            }
            Effect.INFESTATION, Effect.LEECH_BLOOD -> {
                val now = pet.world.currentCycle
                val rest = if (target is Player) HEAL_PLAYER_REST else HEAL_MONSTER_REST
                if (!forced && (owner.attr[HEALED]?.let { now - it < rest } == true || !effectRolls(pet, brother))) return
                val before = pet.getCurrentLifepoints()
                val after = minOf(pet.getMaximumLifepoints(), before + if (target is Player) HEAL_PLAYER else HEAL_MONSTER)
                if (after <= before && !forced) return
                owner.attr[HEALED] = now
                pet.setCurrentLifepoints(after)
                if (brother.effect == Effect.INFESTATION) pet.graphic(PetArrows.onPet(GUTHAN_GRAPHIC))
                PetMessages.effect(owner, brother, target, after - before)
            }
            Effect.DRAIN -> {
                if (!forced && !effectRolls(pet, brother)) return
                if (weaken(target, brother.drains, EFFECT_DRAIN) <= 0 && !forced) return
                val little = brother.companion
                if (little != null) PetCompanions.pounce(owner, pet, little, target) else if (brother is Brother) drainGraphic(owner, target, brother)
                PetMessages.effect(owner, brother, target)
            }
            Effect.LEECH_PRAYER -> {
                if (!forced && (target !is Player || target.timers.has(PRAYER_REST_TIMER) || !effectRolls(pet, brother))) return
                // The film's monster has no prayer.
                val points = if (target is Player) leechPrayer(target, PRAYER_STOLEN) else PRAYER_STOLEN
                if (points <= 0) return
                target.timers[PRAYER_REST_TIMER] = PRAYER_REST
                PetMessages.effect(owner, brother, target, points)
            }
            Effect.POISON -> {
                if (!forced && !effectRolls(pet, brother)) return
                if (target.isDead() || (target.timers.has(POISON_REST_TIMER) || Poison.isPoisoned(target) || !Poison.poison(target, EFFECT_POISON)) && !forced) return
                target.timers[POISON_REST_TIMER] = POISON_REST
                PetMessages.effect(owner, brother, target)
            }
            // Zuriel's Miasmic Barrage, much shorter than the player's spell (80 ticks). A monster has nothing the spell slows, a player who is
            // slowed or was just now is left alone.
            Effect.MIASMA -> {
                if (forced && target !is Player) {
                    PetMessages.effect(owner, brother, target)
                    BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
                    return
                }
                if (!forced && !effectRolls(pet, brother) || !miasma(target)) return
                PetMessages.effect(owner, brother, target)
            }
            Effect.DIZZY -> {
                if (!forced && !effectRolls(pet, brother) || !dizzy(owner, target) && !forced) return
                PetMessages.effect(owner, brother, target)
            }
            // The fire on his sword: a small burn, one point every four ticks, once in [BURN_REST] per enemy.
            Effect.BURN -> {
                if (!forced && !effectRolls(pet, brother)) return
                val burn = if (brother == UniquePet.SUSHI_CHEF) WASABI_DAMAGE else BURN_DAMAGE
                if (target.isDead() || (target.timers.has(BURN_REST_TIMER) || !Burns.apply(target, damage = burn, source = owner)) && !forced) return
                target.timers[BURN_REST_TIMER] = BURN_REST
                PetMessages.effect(owner, brother, target)
            }
            // Her pup runs to the enemy and brings something back, for herself.
            Effect.FETCH -> {
                if (!forced && !effectRolls(pet, brother)) return
                val before = pet.getCurrentLifepoints()
                if (before >= pet.getMaximumLifepoints() && !forced) return
                pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), before + FETCHED))
                brother.companion?.let { PetCompanions.pounce(owner, pet, it, target) }
                PetMessages.effect(owner, brother, target, FETCHED)
            }
            // Not after a hit but after a meal: [feed]. The film's monster never eats.
            Effect.HOPELESS -> {
                if (!forced) return
                pet.setCurrentLifepoints(minOf(pet.getMaximumLifepoints(), pet.getCurrentLifepoints() + FEEDS))
                brother.companion?.let { PetCompanions.pounce(owner, pet, it, target) }
                PetMessages.effect(owner, brother, target, FEEDS)
            }
            // Dharok's is in his hit: hurt as he is in the film, he hits as hard as he can.
            Effect.WRETCHED_STRENGTH -> if (!forced) return else PetMessages.effect(owner, brother, target)
            Effect.NONE, Effect.ICE -> return
        }
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
    }

    const val GUTHAN_GRAPHIC = 398
    const val TORAG_GRAPHIC = 399
    const val AHRIM_GRAPHIC = 400
    const val KARIL_GRAPHIC = 401
    private const val HEAD_HEIGHT = 96

    private const val STAFF_OF_THE_DEAD_SPECIAL = 12804

    /** The lightning of the Saradomin sword. */
    private const val BLESSED_LIGHTNING_SOUND = 3853

    /** Not the scimitar's animation with its frame sounds: the special's own cue (OSRS Wiki "List of sound IDs": 2540 sever). */
    private const val SEVER_SOUND = 2540

    /** Once per cycle with [pet] out: what he notices about his owner ([BarrowsPetMoments]), and brothers who meet. */
    fun tick(
        player: Player,
        pet: Npc,
    ) {
        // A dead one keeps his icon until [onDeath], which has to know it.
        if (!pet.isDead()) fighter(pet.id)?.let { PetPrayers.icon(pet, it, fighting(pet)) }
        if (PetFilm.of(player) != null) return
        fighter(pet.id)?.let {
            if (it == UniquePet.SCRAP) refuseToDie(player, pet, it)
            if (it.effect == Effect.HOPELESS) {
                feed(player, pet, it)
                if (PetShapes.life(pet)) PetMessages.rises(player, it, pet.getCombatTarget())
            }
            if (it.special == Special.JUMPSCARE && idle(pet) && player.world.random(PetShapes.SCARE_CHANCE - 1) == 0) PetShapes.scare(pet)
            if (it.dance >= 0) dance(player, pet, it)
            tellReady(player, it)
            BarrowsPetMoments.tick(player, pet, it)
            BarrowsPetTalk.meet(player, pet, it)
        }
    }

    /** He has somebody to fight, or somebody alive is still after him: his prayer is on ([PetPrayers.icon]). */
    fun fighting(pet: Npc): Boolean =
        !pet.isDead() && (pet.getCombatTarget() != null || pet.isBeingAttacked() && pet.liveLastHitBy()?.getCombatTarget() === pet)

    /** The last cycle of the fight in which Scrap refused to die; his owner's, so putting him away and out again gives no second one. */
    private val REFUSED = AttributeKey<Int>()

    /**
     * PETS-TIERS-3012, Scrap's passive (owner 2026-12-30: "krijgt deze effect maar geen prayer ofzo boven de hoofd wel chatmelding"): as Redemption in OSRS,
     * alive with less than a tenth of his hitpoints he gets [REFUSE_HEAL] back, once in a fight. A fight is over after [PetMessages.FIGHT_MEMORY] without one.
     */
    internal fun refuseToDie(
        owner: Player,
        pet: Npc,
        brother: FightingPet,
    ) {
        val now = pet.world.currentCycle
        val fights = fighting(pet)
        owner.attr[REFUSED]?.let { last ->
            if (now - last <= PetMessages.FIGHT_MEMORY) {
                if (fights) owner.attr[REFUSED] = now
                return
            }
        }
        val left = pet.getCurrentLifepoints()
        if (!fights || left <= 0 || left * 10 >= pet.getMaximumLifepoints()) return
        owner.attr[REFUSED] = now
        pet.setCurrentLifepoints(left + REFUSE_HEAL)
        PetMessages.note(owner, brother, PetMessages.REFUSES, REFUSE_HEAL)
    }

    /** The cycle his dance ends and where he does it. */
    private val DANCING = AttributeKey<Pair<Int, Tile>>()

    /** GEARPETS-2712: his emote, only while he and his owner stand still in peace; it stops when he is needed. */
    internal fun dance(
        owner: Player,
        pet: Npc,
        brother: FightingPet,
    ) {
        val now = owner.world.currentCycle
        val still = idle(pet) && !owner.isBeingAttacked() && owner.getCombatTarget() == null && !pet.hasMoveDestination() && !owner.hasMoveDestination()
        val busy = pet.attr[DANCING]
        if (busy != null) {
            if (now >= busy.first || !still || pet.tile != busy.second) {
                pet.attr.remove(DANCING)
                // In a fight his own attack takes over.
                if (now < busy.first && pet.getCombatTarget() == null && !pet.isDead()) pet.animate(-1)
            }
            return
        }
        if (!still || owner.world.random(DANCE_CHANCE - 1) != 0) return
        val length = owner.world.definitions.getNullable(AnimDef::class.java, brother.dance)?.cycleLength ?: return
        pet.attr[DANCING] = (now + length) to pet.tile
        pet.animate(brother.dance)
    }

    /** The cycle a player last ate ([ate], from Foods.eat), and the last meal the Hopeless creature took his share of. */
    private val ATE = AttributeKey<Int>()
    private val FED = AttributeKey<Int>()

    fun ate(player: Player) {
        player.attr[ATE] = player.world.currentCycle
    }

    /**
     * OSRS Wiki "Hopeless creature": "every time a player eats, 75% of the monster's current health is restored". As a pet: [FEEDS] hitpoints when
     * the player he fights eats.
     */
    private fun feed(
        owner: Player,
        pet: Npc,
        brother: FightingPet,
    ) {
        val enemy = pet.getCombatTarget() as? Player ?: return
        val meal = enemy.attr[ATE] ?: return
        val now = pet.world.currentCycle
        if (now - meal > 2 || now - (pet.attr[FED] ?: -FEED_REST) < FEED_REST) return
        val before = pet.getCurrentLifepoints()
        val after = minOf(pet.getMaximumLifepoints(), before + FEEDS)
        if (after <= before || pet.isDead()) return
        pet.setCurrentLifepoints(after)
        pet.attr[FED] = now
        brother.companion?.let { PetCompanions.pounce(owner, pet, it, enemy) }
        PetMessages.effect(owner, brother, enemy, after - before)
        BarrowsPetTalk.shout(pet, brother, BarrowsPetTalk.Moment.EFFECT)
    }

    // ---- defeated ---------------------------------------------------------------------------------------------------

    private val RESTS_UNTIL = AttributeKey<Int>()

    /** Whose rest it is: his name, for the messages. */
    private val RESTING = AttributeKey<String>()

    fun restingPet(player: Player): String? = player.attr[RESTING]

    /** PETTOOL-2712: rested and unhurt at once, for a film. */
    fun endRest(player: Player) {
        player.attr.remove(RESTS_UNTIL)
        player.attr.remove(RESTING)
        player.attr.remove(WOUNDS)
    }

    /** Once per cycle, a pet out or not: tells his owner that the defeated pet can fight again. */
    fun restTick(player: Player) {
        val until = player.attr[RESTS_UNTIL] ?: return
        if (player.world.currentCycle < until) return
        player.attr.remove(RESTS_UNTIL)
        player.attr[RESTING]?.let { PetMessages.recovered(player, it) }
        player.attr.remove(RESTING)
    }

    /**
     * SPELER-20261226-2 (owner 26-12: "optie lock exp voor de barrows pets"): what a fighting pet hits gives its owner no combat
     * experience, for an account that wants to keep a level. Turned on and off with Talk-to, for every fighting pet, kept with the account.
     */
    val XP_LOCK = AttributeKey<Boolean>(persistenceKey = "fighting_pet_xp_lock")
    const val XP_LOCKED = "Your combat pets no longer give you combat experience."
    const val XP_UNLOCKED = "Your combat pets give you combat experience again."

    /** PET-XP-DUIDELIJK (owner 31-12): which skills [pet] trains, told when it comes out ([FamiliarCombat.creditExperience]). */
    fun experienceLine(pet: FightingPet, locked: Boolean): String? {
        val skills =
            when (pet.focus) {
                FamiliarSkillFocus.ATTACK -> "Attack"
                FamiliarSkillFocus.STRENGTH -> "Strength"
                FamiliarSkillFocus.DEFENCE -> "Defence"
                FamiliarSkillFocus.CONTROLLED -> "Attack, Strength, Defence"
                FamiliarSkillFocus.RANGED -> "Ranged"
                FamiliarSkillFocus.MAGIC -> "Magic"
                FamiliarSkillFocus.NONE -> return null
            }
        return if (locked) XP_LOCKED else "${pet.petName} trains your $skills and Hitpoints."
    }

    /** Seconds the player's defeated pet still rests, 0 when any fighting pet may come out. */
    fun restSeconds(player: Player): Int {
        val left = (player.attr[RESTS_UNTIL] ?: return 0) - player.world.currentCycle
        return if (left <= 0) 0 else (left * player.world.gameContext.cycleTime + 999) / 1000
    }

    /** The first tick of the pet's death: back to its owner; the npc itself finishes its death animation and is gone. */
    fun onDeath(npc: Npc) {
        val brother = fighter(npc.id) ?: return
        val owner = npc.owner ?: return
        if (Pets.current(owner) !== npc) return
        PetPrayers.explode(owner, npc)
        PetPrayers.icon(npc, brother, on = false)
        FamiliarAudio.deathSound(npc)?.let { FamiliarAudio.play(owner, it, at = npc.tile) }
        owner.attr[RESTS_UNTIL] = owner.world.currentCycle + REST_CYCLES
        owner.attr[RESTING] = brother.petName
        PetMessages.defeated(owner, npc, brother)
        BarrowsPetTalk.shout(npc, brother, BarrowsPetTalk.Moment.DEFEATED)
        // Owner 2026-12-26: what a defeated pet carries falls where he fell, as a familiar's does.
        if (Pets.isUpgradedNpc(npc.id)) BeastOfBurden.dropAtFamiliar(owner, npc.tile, brother.petName)
        PetMessages.lost(owner, brother, Pets.defeated(owner))
    }

    // ---- from Perdu ----------------------------------------------------------------------------------------------------

    /**
     * The fighting pets [player] can still get from Perdu for nothing ([PetAccess]: the brothers with 78 Legendary): never had (a lost one is
     * Perdu's ordinary free return).
     */
    fun claimable(player: Player): List<FightingPet> {
        val open = FightingPet.ALL.filter { PetAccess.of(it).fromPerdu(player) }
        if (open.isEmpty()) return emptyList()
        val had = Pets.ownedOnce(player)
        return open.filter { b -> b.variant?.let { it.pet !in had && !Pets.owns(player, it.pet) } == true }
    }

    fun claim(
        player: Player,
        brother: FightingPet,
    ): Pets.Award? {
        if (brother !in claimable(player)) return null
        val variant = brother.variant ?: return null
        return Pets.award(player, variant.pet, variant.item, purchased = true)
    }
}
