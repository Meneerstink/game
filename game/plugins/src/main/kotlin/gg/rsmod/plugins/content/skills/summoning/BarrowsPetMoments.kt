package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.mechanics.death.DeathResolver
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Moment
import java.lang.ref.WeakReference

/**
 * BARROWS-PETS-2 (owner 2026-12-26: "als je character geattackt wordt door een player of npc moet de barrows pet iets zeggen haha", "meer
 * situaties haha"): what a Lil' brother notices about his owner, once per cycle ([tick]) and per hit ([onHit]). What he says and how often
 * is [BarrowsPetTalk.Moment]'s; this only sees that something happened. Nothing here changes the game.
 */
object BarrowsPetMoments {
    const val OWNER_LOW_PERCENT = 30
    const val BIG_HIT = 30
    const val BIG_HURT = 25
    const val BOSS_LEVEL = 250

    /** An npc of this level or below is an embarrassing way to die. */
    const val WEAK_LEVEL = 25
    const val GOOD_DROP_VALUE = 100_000L
    const val BAD_DROP_VALUE = 500L
    const val BAD_DROP_LEVEL = 80

    /** Standing still for five minutes. */
    const val AFK_CYCLES = 500

    /** Scrap looks for something ([FETCH_CHANCE]) every two to four minutes; how often a pet talks by himself is [BarrowsPetTalk.mayTalk]. */
    val RANDOM_CYCLES = 200..400

    /** A combat that ended this long ago still counts as "we were fighting" when his owner teleports away. */
    private const val FIGHT_MEMORY = 17
    private const val TELEPORT_TILES = 30

    private val FOOD_ITEMS: Set<Int> = Food.values.filter { it.heal > 0 || it.overheal }.map { it.item }.toSet()

    /** What he saw last tick; made anew at every login and every time he comes out. */
    class Seen {
        var pet: WeakReference<Npc>? = null
        var attacker: WeakReference<Pawn>? = null
        var target: WeakReference<Pawn>? = null
        var targetHitpoints = 0
        var targetPraying = false
        var targetNear = false
        var hitpoints = 0
        var food = -1
        var prayer = -1
        var skulled = false
        var low = false
        var tired = false
        var banking = false
        var levels = -1
        var experience = -1.0
        var chopped = 0.0
        var cooked = 0.0
        var tile: Tile? = null
        var movedAt = 0
        var foughtAt = Int.MIN_VALUE / 2
        var zeros = 0
        var misses = 0
        var died = false
        var teleportedAt = -1
        var randomAt = -1
    }

    private val SEEN = AttributeKey<Seen>()

    private fun food(player: Player): Int = player.inventory.rawItems.sumOf { item -> if (item != null && item.id in FOOD_ITEMS) item.amount else 0 }

    /** The brother [player] has out, with his npc. */
    private fun brotherOf(player: Player): Pair<Npc, FightingPet>? = Pets.current(player)?.let { pet -> FightingPet.of(pet.id)?.let { pet to it } }

    fun tick(
        player: Player,
        pet: Npc,
        brother: FightingPet,
    ) {
        if (pet.isDead()) return
        val now = player.world.currentCycle
        var seen = player.attr[SEEN]
        if (seen == null || seen.pet?.get() !== pet) {
            seen = Seen().also { it.pet = WeakReference(pet) }
            player.attr[SEEN] = seen
            seen.movedAt = now
            seen.skulled = PvpSkull.isSkulled(player)
        }
        fun say(
            moment: Moment,
            fits: (String) -> Boolean = { true },
        ) = BarrowsPetTalk.shout(pet, brother, moment, food = seen.food.coerceAtLeast(0), fits = fits)

        if (player.isDead()) {
            if (!seen.died) say(deathMoment(player))
            seen.died = true
            return
        }
        seen.died = false

        val hitpoints = player.getCurrentLifepoints()
        val target = player.getCombatTarget()
        val attacked = player.isBeingAttacked()
        val attacker = player.getLastHitBy()?.takeIf { attacked && it.isAlive() && it !== pet }
        val fighting = attacked || target != null
        val before = seen.tile
        if (before == null || !before.sameAs(player.tile)) seen.movedAt = now

        // Teleported out of a fight. Said a few ticks later: the pet is only beside him again then.
        if (before != null && (before.height != player.tile.height || !before.isWithinRadius(player.tile, TELEPORT_TILES)) && now - seen.foughtAt <= FIGHT_MEMORY) {
            seen.teleportedAt = now
        }
        seen.tile = Tile(player.tile)
        if (seen.teleportedAt >= 0 && now - seen.teleportedAt >= 4) {
            seen.teleportedAt = -1
            say(Moment.TELEPORT)
        }

        // Somebody new attacks his owner.
        if (attacker != null && seen.attacker?.get() !== attacker) {
            seen.attacker = WeakReference(attacker)
            BarrowsPetTalk.newFight(pet)
            when {
                attacker is Player -> say(Moment.PLAYER_ATTACKS)
                attacker is Npc && attacker.owner == null && attacker.def.combatLevel >= BOSS_LEVEL -> say(Moment.BOSS)
                attacker is Npc && attacker.owner == null -> say(Moment.NPC_ATTACKS)
            }
        }
        if (fighting) seen.foughtAt = now else if (now - seen.foughtAt > FIGHT_MEMORY) seen.attacker = null

        val food = if (fighting || seen.food < 0) food(player) else seen.food
        if (fighting) {
            if (food < seen.food && hitpoints > seen.hitpoints) {
                seen.food = food
                say(Moment.OWNER_EATS)
            }
            val low = hitpoints * 100 <= player.getMaximumLifepoints() * OWNER_LOW_PERCENT
            if (low) {
                when {
                    BarrowsPetTalk.hurt(pet.getCurrentLifepoints(), pet.getMaximumLifepoints()) && say(Moment.BOTH_LOW) -> {}
                    food == 0 && !seen.low && say(Moment.NO_FOOD) -> {}
                    else -> say(Moment.OWNER_LOW)
                }
            }
            seen.low = low
        }
        seen.food = if (fighting) food else -1
        seen.hitpoints = hitpoints

        opponent(player, seen, target, ::say)

        val prayer = player.getCurrentPrayerPoints()
        if (seen.prayer > 0 && prayer <= 0 && fighting) say(Moment.PRAYER_OUT)
        seen.prayer = prayer
        val skulled = PvpSkull.isSkulled(player)
        if (skulled && !seen.skulled) say(Moment.SKULL)
        seen.skulled = skulled
        val tired = player.runEnergy < 1.0
        if (tired && !seen.tired) say(Moment.RUN_OUT)
        seen.tired = tired

        // Levels, skilling, standing about: looked at every five cycles.
        if ((now + pet.index) % 5 != 0) return
        val banking = player.isInterfaceVisible(Bank.BANK_INTERFACE_ID)
        if (banking && !seen.banking) say(Moment.BANK)
        seen.banking = banking
        val levels = (0 until player.skills.maxSkills).sumOf { player.skills.getMaxLevel(it) }
        if (seen.levels in 0 until levels) say(Moment.LEVEL)
        seen.levels = levels
        val experience = player.skills.calculateTotalXp
        val trains = seen.experience >= 0 && experience > seen.experience
        seen.experience = experience
        val chopped = player.skills.getCurrentXp(Skills.WOODCUTTING)
        val cooked = player.skills.getCurrentXp(Skills.COOKING)
        val chops = chopped > seen.chopped
        val cooks = cooked > seen.cooked
        seen.chopped = chopped
        seen.cooked = cooked
        if (trains) seen.movedAt = now
        if (fighting) say(Moment.FIGHT_JOKE)
        if (fighting || !BarrowsPets.idle(pet)) return
        if (trains && now - seen.foughtAt > FIGHT_MEMORY) say(Moment.SKILL) { fitsSkill(it, chops, cooks) }
        if (now - seen.movedAt >= AFK_CYCLES) say(Moment.AFK)
        if (seen.randomAt < 0) seen.randomAt = now + player.world.random(RANDOM_CYCLES)
        val carries = BeastOfBurden.isUpgradedPetOut(player) && BeastOfBurden.storedCount(player) > 0
        say(if (carries && player.world.random(2) == 0) Moment.CARRY else Moment.RANDOM)
        if (now >= seen.randomAt) {
            seen.randomAt = now + player.world.random(RANDOM_CYCLES)
            if (BarrowsPets.fighter(pet.id) == UniquePet.SCRAP && player.world.random(FETCH_CHANCE - 1) == 0) fetch(player)
        }
    }

    /** PETSPEC-2912: once in so many of his idle moments (each some three minutes) Scrap comes back with something. */
    const val FETCH_CHANCE = 3
    val FETCH_COINS = 1..25

    /** A bone or a few coins, straight into the backpack; nothing when that is full. */
    internal fun fetch(player: Player): Boolean {
        val bone = player.world.random(1) == 0
        val coins = if (bone) 0 else player.world.random(FETCH_COINS)
        val added = if (bone) player.inventory.add(Items.BONES, 1) else player.inventory.add(Items.COINS_995, coins)
        if (!added.hasSucceeded()) return false
        PetMessages.note(player, UniquePet.SCRAP, if (bone) "{p} FOUND you a bone!" else if (coins == 1) "{p} FOUND you a coin!" else "{p} FOUND you $coins coins!")
        return true
    }

    /** A line about trees is for a woodcutter, one about burning for a cook. */
    fun fitsSkill(
        line: String,
        chops: Boolean,
        cooks: Boolean,
    ): Boolean =
        when {
            line.contains("tree", ignoreCase = true) -> chops
            line.contains("burning", ignoreCase = true) -> cooks
            else -> true
        }

    /** What the one his owner fights does: he eats, prays, runs or dies. */
    private fun opponent(
        player: Player,
        seen: Seen,
        target: Pawn?,
        say: (Moment, (String) -> Boolean) -> Boolean,
    ) {
        val always = { _: String -> true }
        val last = seen.target?.get()
        if (last != null && last.isDead() && seen.targetHitpoints >= 0) {
            seen.targetHitpoints = -1
            val his = (last as? Npc)?.owner != null
            if (last is Player && DeathResolver.resolveKiller(last) === player) say(Moment.KILL_PLAYER, always) else if (last is Npc && !his) say(Moment.WINS, always)
            return
        }
        if (target == null || target.isDead()) {
            if (last != null && target == null && now(player) - seen.foughtAt > FIGHT_MEMORY) seen.target = null
            return
        }
        val hitpoints = target.getCurrentLifepoints()
        val praying = target is Player && target.prayerIcon != -1
        val gap = Familiar.footprintGap(player.tile, 1, target.tile, target.getSize())
        if (last === target && target is Player) {
            if (hitpoints >= seen.targetHitpoints + 8) say(Moment.ENEMY_EATS, always)
            if (praying && !seen.targetPraying) say(Moment.ENEMY_PRAYS, always)
            if (seen.targetNear && gap >= 7) {
                seen.targetNear = false
                say(Moment.ENEMY_RUNS, always)
            }
        }
        if (last !== target) {
            seen.target = WeakReference(target)
            seen.targetNear = false
        }
        if (gap <= 3) seen.targetNear = true
        seen.targetHitpoints = hitpoints
        seen.targetPraying = praying
    }

    private fun now(player: Player) = player.world.currentCycle

    /** Which farewell his owner gets: from a player, from something ridiculous, or from anything else. */
    fun deathMoment(player: Player): Moment {
        if (DeathResolver.resolveKiller(player) != null) return Moment.OWNER_DIES_PLAYER
        val killer = player.getLastHitBy() as? Npc
        return if (killer != null && killer.def.combatLevel in 1..WEAK_LEVEL) Moment.OWNER_DIES_WEAK else Moment.OWNER_DIES
    }

    /** Every hit of every fight (PawnExt.dealHit): only one from or on a player with a brother out matters, when it lands. */
    fun onHit(
        attacker: Pawn,
        target: Pawn,
        hit: Hit,
    ) {
        if (attacker is Player && target !== attacker) {
            brotherOf(attacker)?.let { (pet, brother) ->
                hit.addAction {
                    if (Pets.current(attacker) !== pet || pet.isDead()) return@addAction
                    val damage = hit.hitmarks.sumOf { it.damage }
                    val seen = attacker.attr[SEEN] ?: return@addAction
                    if (damage > 0) seen.zeros = 0 else seen.zeros++
                    if (damage >= BIG_HIT) BarrowsPetTalk.shout(pet, brother, Moment.OWNER_BIG_HIT)
                    if (seen.zeros >= 2) BarrowsPetTalk.shout(pet, brother, Moment.OWNER_ZERO)
                }
            }
        }
        if (target is Player && target !== attacker) {
            brotherOf(target)?.let { (pet, brother) ->
                hit.addAction {
                    if (Pets.current(target) !== pet || pet.isDead() || target.isDead()) return@addAction
                    if (hit.hitmarks.sumOf { it.damage } >= BIG_HURT) BarrowsPetTalk.shout(pet, brother, Moment.OWNER_HURT)
                }
            }
        }
    }

    /** His own hit landed for [dealt] (0 = a miss). */
    fun petHit(
        owner: Player,
        pet: Npc,
        brother: FightingPet,
        target: Pawn,
        dealt: Int,
    ) {
        val seen = owner.attr[SEEN] ?: return
        if (dealt > 0) {
            seen.misses = 0
            // The last blow was his: his owner may not even be fighting this one.
            if ((target.isDead() || target.getCurrentLifepoints() <= 0) && seen.target?.get() !== target) {
                BarrowsPetTalk.shout(pet, brother, if (target is Player) Moment.KILL_PLAYER else Moment.WINS)
            }
        } else if (++seen.misses >= 2) {
            BarrowsPetTalk.shout(pet, brother, Moment.PET_MISSES)
        }
    }

    /** What a kill of [npcId] gave his owner. */
    fun loot(
        player: Player,
        npcId: Int,
        loot: List<Item>,
    ) {
        val (pet, brother) = brotherOf(player) ?: return
        val world = player.world
        val value = loot.sumOf { gg.rsmod.plugins.content.mechanics.exchange.GePrice.stack(world, it) }
        when {
            value >= GOOD_DROP_VALUE -> BarrowsPetTalk.shout(pet, brother, Moment.GOOD_DROP)
            value < BAD_DROP_VALUE && (world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.combatLevel ?: 0) >= BAD_DROP_LEVEL ->
                BarrowsPetTalk.shout(pet, brother, Moment.BAD_DROP)
        }
    }
}
