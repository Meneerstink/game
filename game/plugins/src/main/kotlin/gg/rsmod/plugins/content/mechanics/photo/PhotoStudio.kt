package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.combat.strategy.magic.SpellSounds
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.api.ext.hasWeaponType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR
import gg.rsmod.plugins.api.ext.calculateAndSetCombatLevel
import gg.rsmod.plugins.api.ext.closeModalInterface
import gg.rsmod.plugins.api.ext.inputInt
import gg.rsmod.plugins.api.ext.inputString
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.api.ext.searchItemInput
import gg.rsmod.plugins.api.ext.sendOption
import gg.rsmod.plugins.api.ext.setSpellbook
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.conformance.Bots
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.magic.Autocast
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.inter.emotes.Emote
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.Foods
import gg.rsmod.plugins.content.items.osrs.PoweredStaves
import gg.rsmod.plugins.content.mechanics.moderation.AdminMonsters
import gg.rsmod.plugins.content.mechanics.moderation.GearPresets
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses.PrayerBook
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPrayer
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.PHOTO_DEATH_HOOK
import gg.rsmod.plugins.api.SkullIcon
import gg.rsmod.plugins.content.combat.poison
import gg.rsmod.plugins.content.combat.venom
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.mechanics.combatresponse.Vengeance
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreator
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.pvp.RiskSkull
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.plugins.content.skills.summoning.FAMILIAR_ATTR
import gg.rsmod.plugins.content.skills.summoning.FAMILIAR_LIFETIME_TIMER
import gg.rsmod.plugins.content.skills.summoning.Familiar
import gg.rsmod.plugins.content.skills.summoning.FamiliarAssistMode
import gg.rsmod.plugins.content.skills.summoning.FamiliarCapabilityTable
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.PetFilm
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.SummoningCombatDefinitions
import gg.rsmod.plugins.content.skills.summoning.SummoningCombatLevels
import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData
import java.lang.ref.WeakReference

/** Temporary, owner-directed cast for photography on the test world. */
object PhotoStudio {
    const val PLAYER_OPTION = "Photo bot"
    const val PLAYER_OPTION_INDEX = 8
    /** FOTOSTUDIO-DMM-DRUKTE (owner 10-12: 'liefst 22 bots'): a busy DMM screen. */
    const val MAX_ACTORS = 22
    private const val RANGE = 15
    val upkeepTimer = TimerKey(persistenceKey = "photo_actor_upkeep")
    private val OWNER = AttributeKey<Player>()
    private val SCENE = AttributeKey<Scene>()
    private val ORDER = AttributeKey<Pawn>()
    private val PAUSED = AttributeKey<Boolean>()
    private val EAT_BELOW = AttributeKey<Int>()
    /** FOTOBOTS 05-12 owner: a pet or Summoning familiar walking behind the bot. */
    private val FOLLOWER = AttributeKey<Npc>()
    /** The overhead last chosen in the studio (book * 5 + pick, -1 = none), so a saved scene keeps it. */
    private val OVERHEAD = AttributeKey<Int>()
    /** The skull colour chosen in the studio ("off" = the bot's real skull). */
    private val SKULL = AttributeKey<String>()
    private val SKULLS = linkedMapOf(
        "bronze" to SkullIcon.DMM_VERY_LOW_RISK_SKULLED, "white" to SkullIcon.DMM_LOW_RISK_SKULLED,
        "green" to SkullIcon.DMM_MEDIUM_RISK_SKULLED, "blue" to SkullIcon.DMM_HIGH_RISK_SKULLED,
        "red" to SkullIcon.DMM_VERY_HIGH_RISK_SKULLED,
    )
    private const val MAX_SAVES = 100
    private const val MAX_SAVE_NAME = 30
    /** FOTOBOTS 05-12 (owner 'Live, alleen voor mij'): on the live world only the owner's own accounts may direct photo bots. */
    private val LIVE_DIRECTORS = setOf("anudd", "anudd2", "anudd22")
    private val names = PhotoCrowd.NAMES
    /** FOTOSTUDIO-DMM-DRUKTE: the bot's gear tier + budget ("void:mid"), shown in the panel and kept in a saved scene. */
    private val TIER = AttributeKey<String>()
    /** Where an idle bot strolls around (its spawn or placed tile). */
    private val ANCHOR = AttributeKey<Tile>()
    /** Set by the bot's own Stop button: auto-attack leaves this bot alone until it gets a new order. */
    private val HOLD = AttributeKey<Boolean>()
    /** The bot's own plain kits while it wears a Legendary Look, so "Look: own" gives them back. */
    private val PLAIN_LOOKS = AttributeKey<IntArray>()
    /** FOTOTOOL4-2512 (owner 'per bot kunnen instellen welke spell z casten'): the spell this bot casts at everything it fights. */
    private val SPELL = AttributeKey<CombatSpell>()
    /** "Always special": the bot uses its weapon's special attack every time, the energy never runs out. */
    private val SPEC_ALWAYS = AttributeKey<Boolean>()
    /** The bot's Summoning familiar only walks along (the "Familiar fights" switch is off). */
    private val PEACEFUL_FAMILIAR = AttributeKey<Boolean>()
    /** FOTO-SCENES-2512: what the bot keeps doing (a skill or a repeated emote) until it gets another order. */
    private val WORK = AttributeKey<Work>()
    /** FOTO-SCENES2-2512: the part this bot plays in a ready-made scene. */
    private val PART = AttributeKey<PhotoScenes.Cast>()

    /** FOTO-BETER-2612: he chose this bot's overhead himself, so the scene's own wish leaves it alone. */
    private val OWN_PRAY = AttributeKey<Boolean>()

    /** FOTO-BETER-2612: shows its spell again and again while it has nothing to fight. */
    private val CASTING = AttributeKey<Boolean>()
    private const val CAST_EVERY = 6
    private const val CAST_RADIUS = 9

    /** Per-bot orders of the panel that a ready-made scene remembers. */
    private val KEPT_ORDERS = setOf("skull", "keys", "overhead", "spell", "specials", "nofollower", "follower", "battlepet", "tier", "random", "copy", "preset", "unequip")
    /** A staged fight goes on: it never dies, and below a quarter it gets this many Hitpoints back (not God mode: the hits still show). */
    private val STAGED = AttributeKey<Int>()
    /** Strolls this far around its spot, also when the "Walk around" switch is off. */
    private val WALKS = AttributeKey<Int>()
    /** FOTO-ACTEREN-2612: how it behaves in that scene (its opponent, gestures, route); his own orders replace this. */
    private val ROLE = AttributeKey<PhotoActing.Role>()
    /** A monster of the scene that has somebody to fight. */
    private val FIGHTS = AttributeKey<Boolean>()
    private val CAPPED = AttributeKey<Boolean>()
    private const val FIRE_TICKS = 60
    /** Somebody who falls is gone after the death animation, only his loot is left; about once per conversation (20 seconds) he falls again. */
    private const val DOWN_TICKS = 33
    private const val RUN_VARP = 173
    /** Side in a team fight: 0 or 1. */
    private val TEAM = AttributeKey<Int>()
    /** A monster put down with the studio: only photo bots fight it, and it never dies (so never drops). */
    private val PHOTO_MONSTER = AttributeKey<Player>()
    /** Owner 25-12 (his choice '2 lege tiles ertussen'): every two bots stand at least this many tiles apart. */
    const val SPACING = 3
    private const val MAX_MONSTERS = 10
    private const val AUTO_RADIUS = 8
    private const val STROLL_RADIUS = 4
    private const val SPREAD_RADIUS = 11
    private val slots = EquipmentType.values

    /** An animation repeated every [ticks]; [spot] = what it works at (a fishing spot that moved is looked up again). */
    internal class Work(val skill: PhotoSkills.Skill?, val animation: Int, val graphic: Int, val ticks: Int, var next: Int, val spot: PhotoSkills.Spot? = null,
        /** Up to so many ticks later than [ticks], for what nobody does like a clock. */
        val vary: Int = 0)

    /** Something that is being said, from game cycle [from]; [loop] seconds later it starts again (0 = once). */
    internal class Speech(val lines: List<PhotoScenes.Line>, var from: Int, val loop: Int, var next: Int = 0, var round: Int = 0)

    internal class Scene(val director: Player) {
        val actors = mutableListOf<Client>()
        var placing: Client? = null
        /** Bots still waiting for a tile after "Place all bots"; the next one is offered after each click. */
        val placeQueue = ArrayDeque<Client>()
        /** The bot whose next target is the npc or bot the director clicks in the game. */
        var targeting: Client? = null
        /**
         * Owner 05-12: a bot that dies leaves the scene after its death animation (off = it stands up again).
         * FOTOTOOL2-1812 (owner 'soms verdwijnen bots zomaar'): off by default - a bot killed by a monster stood in a busy scene and vanished.
         */
        var despawnOnDeath = false
        /** FOTOSTUDIO-DMM-DRUKTE: idle bots pick a random monster nearby by themselves. */
        var autoFight = false
        /** FOTOSTUDIO-DMM-DRUKTE: idle bots stroll around their spot. */
        var roam = false
        /** FOTOTOOL4-2512: two teams fight each other until Stop. */
        var teamFight = false
        val monsters = mutableListOf<Npc>()
        /** FOTO-SCENES-2512 "Freeze": everything stands still in the client; the bots' orders wait here until it is off again. */
        var frozen = false
        val waiting = mutableMapOf<Client, Pawn>()
        val resume = mutableListOf<Client>()
        var shield: ((gg.rsmod.game.model.Hit) -> Unit)? = null
        var lastSpeaker: Client? = null
        /** FOTO-SCENES2-2512: the ready-made scene these bots belong to (null = his own), and whether the wardrobe keeps their gear for it. */
        var ready: PhotoScenes.PhotoScene? = null
        var keepGear = true
        /** Fit = what the scene asks for, all = everybody has one, off = none. */
        var overheads = "fit"
        val props = mutableListOf<DynamicObject>()
        val speeches = mutableListOf<Speech>()
        val newLines = mutableListOf<String>()

        val remaining: Int get() = MAX_ACTORS - actors.size

        fun add(actor: Client): Boolean {
            if (remaining <= 0) return false
            return actors.add(actor)
        }
    }

    fun ownerOf(pawn: Pawn): Player? = (pawn as? Player)?.attr?.get(OWNER)

    fun paired(first: Player, second: Player): Boolean {
        val owner = ownerOf(first) ?: return false
        return owner === ownerOf(second) && (first.attr[ORDER] === second || second.attr[ORDER] === first)
    }

    /** The photo bot whose familiar [pawn] is, or null. */
    private fun familiarOwner(pawn: Pawn): Player? = (pawn as? Npc)?.owner?.takeIf { ownerOf(it) != null }

    fun canAttack(attacker: Pawn, target: Pawn): Boolean {
        val from = ownerOf(attacker)
        val to = ownerOf(target)
        // FOTOTOOL4-2512: a photo monster and a bot's familiar stay inside the scene - no real player (or his familiar) fights them.
        val master = familiarOwner(attacker)
        if (master != null) return familiarMayAttack(attacker as Npc, master, target)
        val real = attacker as? Player ?: (attacker as? Npc)?.owner
        // PETTOOL-2712: the pet that is being filmed fights the photo monster of its own film; his owner gives the order, so he counts as well.
        if (from == null && target is Npc && real != null && target.attr[PHOTO_MONSTER] === real && PetFilm.of(real) != null) return near(attacker, target)
        if (from == null && real != null && target is Npc && (target.attr[PHOTO_MONSTER] != null || familiarOwner(target) != null)) return false
        if (attacker is Npc && attacker.attr[PHOTO_MONSTER] != null && target is Player && to == null) return false
        if (from == null && to == null) return true
        if (attacker === target || !near(attacker, target)) return false
        if (to != null && (!(target as Player).isOnline || target.attr[PAUSED] == true)) return false
        if (from == null) return attacker is Npc && (attacker.owner == null || attacker.owner === to) && (to == null || belongs(attacker, target as Player, to))
        val actor = attacker as Player
        if (!actor.isOnline || actor.attr[PAUSED] == true) return false
        return when (target) {
            is Npc -> actor.attr[ORDER] === target && (target.owner == null || target.owner === from)
            is Player -> from === to && paired(actor, target)
            else -> false
        }
    }

    /**
     * FOTO-ACTEREN-2612: a passing beast does not spoil a ready-made scene: only the scene's own fighting monsters, or in a boss room (no
     * monsters of the scene itself) whatever lives there, attack the cast.
     */
    private fun belongs(npc: Npc, actor: Player, director: Player): Boolean {
        if (actor.attr[ROLE] == null) return true
        val scene = director.attr[SCENE] ?: return true
        val ready = scene.ready ?: return true
        if (npc.attr[FIGHTS] == true || scene.actors.any { it.attr[ORDER] === npc || it.attr[ROLE]?.target === npc }) return true
        return ready.extras.isEmpty() && scene.actors.any { it.attr[ROLE]?.target is Npc }
    }

    fun isPhotoMonster(npc: Npc): Boolean = npc.attr[PHOTO_MONSTER] != null

    /** A Deadman guard put down for a scene and the bot he is after: the real rules (skull timer, guarded city) do not count there. */
    fun stagedGuard(guard: Npc, target: Player): Boolean = guard.attr[PHOTO_MONSTER] != null && ownerOf(target) === guard.attr[PHOTO_MONSTER]

    /** FOTOTOOL4-2512 (owner 'als een bot een summoning monster heeft wil ik dat die kan aanvallen'): it joins its own bot's fight only. */
    private fun familiarMayAttack(familiar: Npc, master: Player, target: Pawn): Boolean {
        if (!master.isOnline || master.attr[PAUSED] == true || target === master || !near(familiar, target)) return false
        return when (target) {
            is Player -> ownerOf(target) === ownerOf(master) && target.isOnline && target.attr[PAUSED] != true && paired(master, target)
            is Npc -> target.owner == null || target.owner === ownerOf(master)
            else -> false
        }
    }

    /** True for a bot's own familiar: it may fight in single-way combat too (the scene is staged). */
    fun isPhotoFamiliar(familiar: Npc): Boolean = familiarOwner(familiar) != null

    /** The spell [actor] casts at [target] now, or null for its weapon (no spell chosen, or its special attack is ready to go). */
    fun spellFor(actor: Player, target: Pawn): CombatSpell? {
        if (ownerOf(actor) == null) return null
        val spell = actor.attr[SPELL] ?: return null
        if (AttackTab.isSpecialEnabled(actor) && hasSpecial(actor)) return null
        if (spell == CombatSpell.CRUMBLE_UNDEAD && !MagicCombatStrategy.isUndead(target)) return null
        if (spell == CombatSpell.TELEPORT_BLOCK && target !is Player) return null
        return spell
    }

    private fun hasSpecial(actor: Player): Boolean =
        actor.equipment[EquipmentType.WEAPON.id]?.let { SpecialAttacks.hasSpecialAttack(it.id) } == true

    /** Every combat spell a player can cast (the npc-only casts are left out). */
    val SPELLS: List<CombatSpell> = CombatSpell.values.filter { it.componentId != -1 }

    internal fun setSpell(actor: Player, name: String?) {
        val spell = SPELLS.firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (spell == null) {
            actor.attr.remove(SPELL)
            Autocast.dropSpell(actor)
            return
        }
        actor.attr[SPELL] = spell
        actor.setSpellbook(Autocast.bookOf(spell))
        actor.setVarbit(MagicSpells.INF_RUNES_VARBIT, 1)
    }

    /** One special attack: ready for the next hit, or right away for a special without a target (Dragon battleaxe). */
    private fun special(actor: Client): Boolean {
        val weapon = actor.equipment[EquipmentType.WEAPON.id] ?: return false
        if (!SpecialAttacks.hasSpecialAttack(weapon.id)) return false
        AttackTab.setEnergy(actor, 100)
        if (SpecialAttacks.hasInstantSpecial(weapon.id)) return SpecialAttacks.executeInstant(actor)
        actor.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
        return true
    }

    /**
     * FOTO-BETER-2612 (owner 26-12 "ik wil in de fototool in de scenes de bots ... spells laten doen"): the bot casts its spell for the
     * photo: the cast, the projectile and the impact on somebody close by. Nobody is hit. false = it has no spell.
     */
    private fun showSpell(scene: Scene, actor: Client): Boolean {
        val spell = actor.attr[SPELL] ?: return false
        if (!actor.isAlive()) return false
        val near = (scene.monsters.filter { it.isSpawned() && it.isAlive() } + scene.actors.filter { it !== actor && it.isAlive() })
            .filter { it.tile != actor.tile && it.tile.height == actor.tile.height && it.tile.isWithinRadius(actor.tile, CAST_RADIUS) }
        val target = near.minByOrNull { it.tile.getDistance(actor.tile) }
        target?.let { actor.faceTile(it.tile) }
        spell.castGfx?.let { actor.graphic(it) }
        val staff = actor.hasWeaponType(WeaponType.STAFF, WeaponType.BLADED_STAFF)
        actor.animate(MagicCombatStrategy.castAnimation(spell, isNpc = false, wieldsStaff = staff))
        SpellSounds.of(spell)?.cast?.takeIf { it > 0 }?.let { actor.soundToBystanders(it) }
        if (target == null) return true
        var arrival = MagicCombatStrategy.getHitDelay(actor, target) * 30
        listOf(spell.projectile, spell.secondProjectile, spell.thirdProjectile).filter { it > -1 }.forEachIndexed { i, gfx ->
            val projectile = actor.createProjectile(target, gfx = gfx, type = ProjectileType.MAGIC)
            actor.world.spawn(projectile)
            if (i == 0) arrival = projectile.lifespan
        }
        spell.impactGfx?.let { target.graphic(Graphic(it.id, it.height, arrival)) }
        return true
    }

    /** The bits next to the gear that a ready-made scene remembers: `skull=red;keys=3;pray=1:2;spell=ICE_BARRAGE;...`. */
    internal fun extras(actor: Player): Map<String, String> {
        val out = linkedMapOf("skull" to (actor.attr[SKULL] ?: "off"), "keys" to (actor.attr[RiskSkull.ADMIN_KEYS] ?: 0).toString())
        if (actor.attr[OWN_PRAY] == true) out["pray"] = (actor.attr[OVERHEAD] ?: -1).toString()
        out["spell"] = actor.attr[SPELL]?.name ?: "off"
        out["specials"] = if (actor.attr[SPEC_ALWAYS] == true) "1" else "0"
        out["casting"] = if (actor.attr[CASTING] == true) "1" else "0"
        out["pet"] = (actor.attr[FOLLOWER]?.id ?: -1).toString()
        return out
    }

    internal fun applyExtras(actor: Client, kept: Map<String, String>) {
        kept["skull"]?.let { setSkull(actor, it) }
        kept["keys"]?.toIntOrNull()?.let { setKeys(actor, it) }
        kept["pray"]?.toIntOrNull()?.let { ownOverhead(actor, if (it < 0) -1 else it / 5, it.mod(5)) }
        kept["spell"]?.let { setSpell(actor, it) }
        kept["specials"]?.let { if (it == "1") actor.attr[SPEC_ALWAYS] = true else actor.attr.remove(SPEC_ALWAYS) }
        kept["casting"]?.let { if (it == "1") actor.attr[CASTING] = true else actor.attr.remove(CASTING) }
        kept["pet"]?.toIntOrNull()?.takeIf { it != (actor.attr[FOLLOWER]?.id ?: -1) }?.let { setFollower(actor, it) }
    }

    private fun ownOverhead(actor: Client, book: Int, pick: Int) {
        setOverhead(actor, book, pick)
        actor.attr[OWN_PRAY] = true
    }

    /** Wardrobe, the columns next to the gear: `botset <bots> <what> <value>` for one or more bots at once. */
    private fun botSet(player: Player, scene: Scene, actors: List<Client>, args: List<String>) {
        val value = args.getOrNull(1)
        val on = value == "on"
        when (args.getOrNull(0)) {
            "skull" -> actors.forEach { setSkull(it, value ?: "off") }
            "keys" -> actors.forEach { setKeys(it, value?.toIntOrNull() ?: 0) }
            "pray" -> actors.forEach { ownOverhead(it, value?.toIntOrNull() ?: -1, args.getOrNull(2)?.toIntOrNull() ?: -1) }
            "spell" -> actors.forEach { setSpell(it, value); if (value == "off") it.attr.remove(CASTING) }
            "specials" -> actors.forEach { if (on) it.attr[SPEC_ALWAYS] = true else it.attr.remove(SPEC_ALWAYS) }
            "casting" -> {
                actors.forEach { if (on) { it.attr[CASTING] = true; it.attr.remove(HOLD) } else it.attr.remove(CASTING) }
                if (on && actors.any { it.attr[SPELL] == null }) player.message("Give a photo bot a spell first (the Spell column).")
            }
            "cast" -> if (actors.count { showSpell(scene, it) } < actors.size) player.message("Give a photo bot a spell first (the Spell column).")
            "special" -> if (actors.count { special(it) } < actors.size) player.message("Not every weapon has a special attack.")
            "emote" -> emoteOf(value)?.let { emote -> actors.forEach { stopFight(it); playEmote(it, emote) } }
            "face" -> actors.forEach { stopFight(it); it.faceTile(player.tile) }
            "heal" -> actors.forEach { heal(it) }
        }
    }

    /** A ready-made scene remembers what its bots wear and show, a line per place in the cast. */
    private fun keepScene(player: Player, scene: Scene) {
        val ready = scene.ready?.takeIf { scene.keepGear } ?: return
        PhotoWardrobe.keep(player, ready.key, ready.cast.map { part -> scene.actors.firstOrNull { it.attr[PART] === part } }, slots)
    }

    /** Use the engine's auto-retaliate timing, but make an incoming NPC hit an allowed scene order. */
    fun retaliate(actor: Player, attacker: Pawn): Boolean {
        val owner = ownerOf(actor) ?: return true
        if (actor.attr[PAUSED] == true || !near(actor, attacker)) return false
        // In a ready-made scene everybody keeps his own opponent (PhotoActing.Role), whoever else hits him.
        actor.attr[ROLE]?.let { return it.target === attacker && actor.attr[ORDER] === attacker && canAttack(actor, attacker) }
        if (attacker is Npc && (attacker.owner == null || attacker.owner === owner)) actor.attr[ORDER] = attacker
        return canAttack(actor, attacker)
    }

    internal fun configureActor(actor: Client, director: Player) {
        actor.attr[OWNER] = director
        actor.attr[PHOTO_ACTOR_ATTR] = true
        actor.attr[NEVER_SAVE_ATTR] = true
        actor.attr[AncientCurses.UNLOCKED_ATTR] = true
        actor.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 0)
        // FOTOBOTS punt 08: eat below half Hitpoints by default, so a staged fight lasts long enough to photograph.
        actor.attr[EAT_BELOW] = actor.skills.getMaxLevel(Skills.CONSTITUTION) / 2
        actor.attr[PHOTO_DEATH_HOOK] = { dead -> died(dead) }
        actor.timers[upkeepTimer] = 1
    }

    /** Called by the engine when a bot's death animation has played (FOTOBOTS 05-12: real fights, the loser leaves). */
    private fun died(dead: Player) {
        val actor = dead as? Client ?: return
        val director = ownerOf(actor) ?: return
        val scene = director.attr[SCENE] ?: return
        if (actor !in scene.actors) return
        scene.actors.filter { it !== actor && (it.attr[ORDER] === actor || it.getCombatTarget() === actor) }.forEach { stop(it) }
        if (!scene.despawnOnDeath) {
            pushRoster(scene)
            return
        }
        director.message("${actor.username} died and left the scene.")
        // One cycle later: the death task that called this hook must finish before the bot logs out.
        director.world.queue {
            wait(1)
            if (actor in scene.actors) remove(scene, actor)
        }
    }

    internal fun setGod(actor: Player, on: Boolean) {
        actor.attr.remove(STAGED)
        actor.hitModifier = if (on) { hit -> hit.hitmarks.forEach { it.damage = 0 } } else null
        actor.attr[FOLLOWER]?.hitModifier = actor.hitModifier
    }

    internal fun setSkull(actor: Player, colour: String) {
        val icon = SKULLS[colour]
        if (icon == null) {
            actor.attr.remove(SKULL)
            actor.attr.remove(RiskSkull.ADMIN_ICON)
        } else {
            actor.attr[SKULL] = colour
            actor.attr[RiskSkull.ADMIN_ICON] = icon.id
        }
        RiskSkull.refresh(actor)
    }

    /**
     * Owner 2026-12-28 "op mezelf lootkeys te kunnen geven me skull kleur te kunnen wijzigen en me combat ... dat de hud mee veranderd", "reset weer terug
     * na normaal bij log out": `me skull <colour|off>`, `me keys <0-5>`, `me combat <3-126, 0 = real>`, `me off`. Only what is seen: no key is made, no
     * rule changes, nothing is saved.
     */
    internal fun me(player: Player, what: String?, value: String?) {
        when (what) {
            "skull" -> setSkull(player, value ?: "off")
            "keys" -> setKeys(player, value?.toIntOrNull() ?: 0)
            "combat" -> setCombat(player, value?.toIntOrNull() ?: 0)
            "off" -> {
                setSkull(player, "off")
                setKeys(player, 0)
                setCombat(player, 0)
            }
        }
        sendMe(player)
    }

    private fun setCombat(player: Player, level: Int) {
        player.photoCombatLevel = level.takeIf { it > 0 }?.coerceIn(3, gg.rsmod.plugins.content.mechanics.pvp.AreaState.MAX_COMBAT_LEVEL)
        player.addBlock(UpdateBlockType.APPEARANCE)
        gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.refresh(player)
    }

    /** `photome|<skull>|<keys>|<combat, 0 = real>`: what the box "You" of the client shows. */
    private fun sendMe(player: Player) =
        ClientHud.send(player, "photome|${player.attr[SKULL] ?: "off"}|${player.attr[RiskSkull.ADMIN_KEYS] ?: 0}|${player.photoCombatLevel ?: 0}")

    internal fun setKeys(actor: Player, keys: Int) {
        if (keys <= 0) actor.attr.remove(RiskSkull.ADMIN_KEYS) else actor.attr[RiskSkull.ADMIN_KEYS] = keys.coerceAtMost(5)
        RiskSkull.refresh(actor)
    }

    /** A Summoning familiar that attacks (a beast of burden, a pet or a healer never does). */
    internal fun fights(npcId: Int): Boolean {
        val definition = SummoningCombatDefinitions.getByNpc(npcId) ?: return false
        return definition.isExecutable && definition.assistMode != FamiliarAssistMode.NONE &&
            FamiliarCapabilityTable.forNpc(npcId)?.let { it.attacks && it.canReceiveAttackCommand } == true
    }

    /**
     * A pet or familiar npc that follows [actor] (-1 = none). FOTOTOOL4-2512: a familiar that can fight joins the fights of its bot
     * through the normal familiar combat ([FamiliarCombat.assist]); a pet or a beast of burden only walks along.
     */
    internal fun setFollower(actor: Player, npcId: Int) {
        clearFollower(actor)
        if (npcId < 0 || actor.world.definitions.getNullable(NpcDef::class.java, npcId) == null) return
        // FOTOBOTS-PETS (owner 1-1): a battle pet comes out as a player's does, so it fights along with its bot.
        Pets.comeWith(actor, npcId)?.let { pet ->
            pet.attr[PHOTO_ACTOR_ATTR] = true
            pet.attr[DAMAGE_CREDIT_ATTR] = WeakReference(actor)
            pet.hitModifier = actor.hitModifier
            actor.attr[FOLLOWER] = pet
            return
        }
        val npc = Npc(actor, npcId, Familiar.placementTile(actor, npcId), actor.world)
        npc.publicOwner = true
        npc.ignoresEntityCollision = true
        npc.respawnOverride = false
        // Its hits count as the bot's: they show damage, but never finish a monster (Pawn PHOTO_ACTOR_ATTR).
        npc.attr[PHOTO_ACTOR_ATTR] = true
        npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(actor)
        SummoningCombatLevels.forNpc(npcId)?.let { npc.setCombatLevel(it) }
        actor.world.spawn(npc)
        npc.facePawn(actor)
        npc.hitModifier = actor.hitModifier
        actor.attr[FOLLOWER] = npc
        wakeFamiliar(actor, npc)
    }

    /** Hands [npc] to the Summoning engine (assist, follow) while it may fight, or takes it back to plain walking along. */
    private fun wakeFamiliar(actor: Player, npc: Npc) {
        if (fights(npc.id) && actor.attr[PEACEFUL_FAMILIAR] != true) {
            actor.attr[FAMILIAR_ATTR] = WeakReference(npc)
            actor.timers[FAMILIAR_LIFETIME_TIMER] = FAMILIAR_LIFETIME
        } else if (actor.attr[FAMILIAR_ATTR]?.get() === npc) {
            npc.removeCombatTarget()
            actor.attr.remove(FAMILIAR_ATTR)
            actor.timers.remove(FAMILIAR_LIFETIME_TIMER)
        }
    }

    /** FOTOBOTS-PETS: the battle pet called [key] ("random" = one of them) for [actor]; false when there is none. */
    internal fun setBattlePet(actor: Player, key: String): Boolean {
        val pets = FightingPet.ALL.filter { it.variant != null }
        val pet = if (key == "random") pets.randomOrNull() else pets.firstOrNull { it.key.equals(key, ignoreCase = true) }
        setFollower(actor, pet?.variant?.npc ?: return false)
        return true
    }

    internal fun setFamiliarFights(actor: Player, on: Boolean) {
        if (on) actor.attr.remove(PEACEFUL_FAMILIAR) else actor.attr[PEACEFUL_FAMILIAR] = true
        actor.attr[FOLLOWER]?.takeIf { actor.world.npcs.contains(it) }?.let { wakeFamiliar(actor, it) }
    }

    /** Longer than any photo session; the engine's familiar tick would send an unlimited one home. */
    private const val FAMILIAR_LIFETIME = 1_000_000

    private fun clearFollower(actor: Player) {
        val npc = actor.attr[FOLLOWER] ?: return
        actor.attr.remove(FOLLOWER)
        actor.attr.remove(FAMILIAR_ATTR)
        actor.timers.remove(FAMILIAR_LIFETIME_TIMER)
        if (Pets.leave(actor, npc)) return
        if (actor.world.npcs.contains(npc)) actor.world.remove(npc)
    }

    internal fun setEatBelow(actor: Player, level: Int): Boolean {
        if (level !in 0..actor.skills.getMaxLevel(Skills.CONSTITUTION)) return false
        actor.attr[EAT_BELOW] = level
        return true
    }

    internal fun shouldEat(actor: Player): Boolean {
        val threshold = actor.attr[EAT_BELOW] ?: return false
        val lifepoints = actor.getCurrentLifepoints()
        return actor.isAlive() && lifepoints > 0 && lifepoints < threshold && Foods.canEat(actor, Food.SHARK)
    }

    fun upkeep(actor: Player) {
        val director = ownerOf(actor) ?: return
        if (!actor.isOnline) return
        if (director.attr[SCENE]?.frozen == true) {
            actor.timers[upkeepTimer] = 1
            return
        }
        director.attr[SCENE]?.let { if (it.actors.firstOrNull() === actor) speak(it) }
        actor.attr[STAGED]?.let {
            if (actor.isAlive() && actor.getCurrentLifepoints() * 4 < actor.getMaximumLifepoints()) {
                actor.animate(Anims.EAT_FOOD)
                actor.setCurrentLifepoints(it)
            }
        }
        if (shouldEat(actor)) Foods.eat(actor, Food.SHARK)
        // FOTOTOOL-BOTPRAYER-1812: a chosen overhead stays on for the photo (points never run out).
        if (actor.attr[OVERHEAD] != null) {
            val max = actor.skills.getMaxLevel(Skills.PRAYER)
            if (actor.getCurrentPrayerPoints() < max) actor.setCurrentPrayerPoints(max)
        }
        // A fighting familiar is followed up by the engine itself (Familiar.tick).
        actor.attr[FOLLOWER]?.let { npc ->
            if (actor.world.npcs.contains(npc) && actor.isAlive() && actor.attr[FAMILIAR_ATTR]?.get() !== npc && Pets.current(actor) !== npc) Familiar.follow(actor, npc)
        }
        // The energy is full again for every attack; an instant special (no target) only goes off with the button.
        if (actor.attr[SPEC_ALWAYS] == true && actor.getCombatTarget() != null && hasSpecial(actor) &&
            !SpecialAttacks.hasInstantSpecial(actor.equipment[EquipmentType.WEAPON.id]!!.id)) (actor as? Client)?.let { special(it) }
        (actor as? Client)?.let { bot ->
            director.attr[SCENE]?.let { scene -> bot.attr[ROLE]?.let { play(scene, bot, it) } }
            if (bot.attr[CASTING] == true && atEase(bot) && (bot.world.currentCycle + bot.index) % CAST_EVERY == 0) {
                director.attr[SCENE]?.let { showSpell(it, bot) }
            }
            if (bot.attr[WORK] != null) keepWorking(director, bot) else crowd(bot)
        }
        actor.timers[upkeepTimer] = 1
    }

    /** FOTOSTUDIO-DMM-DRUKTE: a busy world - idle bots attack a random monster or stroll (every 5 ticks, staggered per bot). */
    private fun crowd(actor: Client) {
        val director = ownerOf(actor) ?: return
        val scene = director.attr[SCENE] ?: return
        val walks = actor.attr[WALKS]
        if (!scene.autoFight && !scene.roam && !scene.teamFight && walks == null) return
        if ((actor.world.currentCycle + actor.index) % 5 != 0 || !PhotoCrowd.idle(actor) || !near(director, actor)) return
        if (scene.teamFight && actor.attr[TEAM] != null) {
            if (actor.attr[HOLD] != true) nextOpponent(scene, actor)?.let { order(actor, it) }
            return
        }
        if (scene.autoFight && actor.attr[HOLD] != true) {
            val target = PhotoCrowd.randomTarget(actor, AUTO_RADIUS, { npc ->
                (npc.owner == null || npc.owner === director) && near(director, npc) &&
                    scene.actors.count { it.attr[ORDER] === npc } < 2
            })
            if (target != null) {
                actor.attr.remove(PAUSED)
                actor.attr[ORDER] = target
                if (Combat.canEngage(actor, target)) {
                    actor.attack(target)
                    return
                }
                actor.attr.remove(ORDER)
            }
        }
        if ((scene.roam || walks != null) && actor.world.random(if (walks != null) 1 else 3) == 0) {
            val anchor = actor.attr[ANCHOR] ?: actor.tile.also { actor.attr[ANCHOR] = it }
            PhotoCrowd.strollTile(actor, anchor, walks ?: STROLL_RADIUS, { tile ->
                canStand(director, tile) && sameMap(director, tile) && scene.actors.none { it !== actor && it.tile.isWithinRadius(tile, SPACING - 1) }
            })?.let { actor.walkTo(it) }
        }
    }

    // ---- skilling bots and repeated emotes (FOTO-SCENES-2512, owner 25-12 'bots aansturen om te fishen andere dingen') ----------

    /** Puts [actors] to work: each next to its own fishing spot, tree, rock ... close to the director. Returns how many found a place. */
    private fun work(player: Player, scene: Scene, actors: List<Client>, skill: PhotoSkills.Skill): Int {
        actors.forEach { stopFight(it) }
        val now = player.world.currentCycle
        if (!skill.needsSpot) {
            val taken = scene.actors.map { it.tile } + player.tile
            actors.forEach { actor ->
                val fire = if (skill == PhotoSkills.Skill.FIREMAKING) PhotoSkills.fireTile(player.world, actor.tile, taken) else null
                val spot = fire?.let { PhotoSkills.Spot(it, 1, 1, emptyList()) }
                fire?.let { actor.faceTile(it) }
                actor.attr[WORK] = Work(skill, PhotoSkills.animation(PhotoSkills.loose(skill)), -1, skill.ticks, now + player.world.random(2), spot)
            }
            return actors.size
        }
        val spots = PhotoSkills.spots(player.world, player.tile, RANGE, skill)
        val open = availableTiles(player, RANGE).toSet()
        val taken = scene.actors.filter { it !in actors }.map { it.tile }.toMutableList()
        taken += player.tile
        val busy = scene.actors.filter { it !in actors }.mapNotNull { it.attr[WORK]?.spot?.tile }.groupingBy { it }.eachCount().toMutableMap()
        var placed = 0
        for (actor in actors) {
            val place = PhotoSkills.place(spots, open, taken, busy, player.tile, SPACING) ?: break
            taken += place.stand
            busy.merge(place.spot.tile, 1, Int::plus)
            startWork(actor, skill, place)
            placed++
        }
        return placed
    }

    private fun startWork(actor: Client, skill: PhotoSkills.Skill, place: PhotoSkills.Place) {
        if (actor.tile != place.stand) actor.teleportTo(place.stand)
        actor.attr[ANCHOR] = place.stand
        actor.faceTile(place.spot.centre)
        actor.attr[WORK] = Work(skill, PhotoSkills.animation(place.spot.animations), -1, skill.ticks, actor.world.currentCycle + 1 + actor.world.random(2), place.spot)
    }

    /** Every tick of a working bot: the next swing, or a new place when its fishing spot swam away. */
    private fun keepWorking(director: Player, actor: Client) {
        val work = actor.attr[WORK] ?: return
        val now = actor.world.currentCycle
        if (!actor.isAlive() || now < work.next) return
        val npc = work.spot?.npc
        if (npc != null && (npc.tile != work.spot.tile || !actor.world.npcs.contains(npc))) {
            val scene = director.attr[SCENE] ?: return
            work.next = now + work.ticks
            val others = scene.actors.filter { it !== actor }
            val busy = others.mapNotNull { it.attr[WORK]?.spot?.tile }.groupingBy { it }.eachCount()
            val spots = PhotoSkills.spots(actor.world, director.tile, RANGE, work.skill ?: return)
            PhotoSkills.place(spots, availableTiles(director, RANGE).toSet(), others.map { it.tile } + director.tile, busy, actor.tile, SPACING)
                ?.let { startWork(actor, work.skill, it) }
            return
        }
        work.next = now + work.ticks + (if (work.vary > 0) actor.world.random(work.vary) else 0)
        actor.animate(work.animation)
        if (work.graphic >= 0) actor.graphic(work.graphic)
        if (work.skill == PhotoSkills.Skill.FIREMAKING) work.spot?.tile?.let { tile ->
            // The fire goes out by itself; while the bot keeps going there is always one next to it.
            val burning = actor.world.chunks.get(tile, createIfNeeded = false)?.getEntities<gg.rsmod.game.model.entity.GameObject>(tile, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
            if (burning.isNullOrEmpty()) actor.world.spawnTemporaryObject(DynamicObject(Objs.FIRE_2732, 10, 0, tile), FIRE_TICKS)
        }
    }

    /** The panel: "skillall <key|off>" / "bot <i> skill <key|off>". */
    private fun skillOrder(player: Player, scene: Scene, actors: List<Client>, key: String?) {
        if (actors.isEmpty()) { player.message("Spawn a photo bot first."); return }
        val skill = PhotoSkills.skill(key)
        if (skill == null) {
            actors.filter { it.attr[WORK] != null }.forEach { stopFight(it) }
            player.message("The photo bots stopped working.")
            return
        }
        scene.teamFight = false
        val placed = work(player, scene, actors, skill)
        player.message(when (placed) {
            0 -> "There is no ${skill.looksFor} close to you with room next to it: stand closer to one."
            actors.size -> "$placed photo bot(s) started ${skill.label}."
            else -> "$placed of ${actors.size} photo bots started ${skill.label}: there is no room for more next to a ${skill.looksFor}."
        })
    }

    /** An emote again and again (a party, a clan photo) until another order. */
    private fun repeatEmote(actor: Client, emote: Emote) {
        val length = actor.world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, emote.anim)?.cycleLength ?: 0
        actor.attr[WORK] = Work(null, emote.anim, emote.gfx, length.coerceIn(3, 40), actor.world.currentCycle + 1)
    }

    // ---- ready-made scenes (FOTO-SCENES-2512, FOTO-SCENES2-2512) ------------------------------------------------------------------

    /** Everything of the scene leaves: bots, monsters, props, the conversation. */
    private fun strike(scene: Scene) {
        scene.ready = null
        scene.shield?.let { if (scene.director.hitModifier === it) scene.director.hitModifier = null }
        scene.shield = null
        scene.speeches.clear()
        clearMonsters(scene)
        scene.props.forEach { it.world(scene).remove(it) }
        scene.props.clear()
        scene.actors.toList().forEach { remove(scene, it) }
    }

    private fun DynamicObject.world(scene: Scene) = scene.director.world

    /** "scene <key> go|here [npc]": the old cast leaves; with [go] the director travels there first. [choice] = the monster he picked. */
    private fun readyScene(player: Player, scene: Scene, wanted: PhotoScenes.PhotoScene, go: Boolean, choice: Int?) {
        scene.autoFight = false
        scene.roam = false
        scene.teamFight = false
        scene.placing = null
        scene.targeting = null
        scene.placeQueue.clear()
        strike(scene)
        val (dx, dz) = wanted.me
        if (!go) {
            cast(player, scene, wanted, player.tile.transform(-dx, -dz, 0), choice)
            return
        }
        player.closeModalInterface()
        val place = wanted.at?.transform(dx, dz, 0)
        if (place != null) player.teleportTo(if (openTile(player, place)) place else Landing.pick(player.world.collision, Area(place.x - 2, place.z - 2, place.x + 2, place.z + 2), place.height))
        else if (!PhotoBosses.teleport(player, wanted.boss ?: return)) { player.message("That boss room could not be opened."); return }
        player.world.queue {
            wait(if (place != null) 2 else 4)
            if (place == null && player.attr[SCENE] === scene && scene.ready == null) {
                PhotoBosses.wake(player, wanted.boss ?: return@queue)
                shield(player, scene)
                wait(1)
            }
            // He may have logged out, or pressed another scene, in the meantime.
            if (player.attr[SCENE] === scene && scene.actors.isEmpty() && scene.ready == null) {
                cast(player, scene, wanted, wanted.at ?: player.tile.transform(-dx, -dz, 0), choice)
            }
        }
    }

    /** The boss of a raid scene is awake and he only wants to take a picture: inside this raid map nothing hurts him while the scene is up. */
    private fun shield(player: Player, scene: Scene) {
        if (player.hitModifier != null) return
        val maps = player.world.instanceAllocator
        val here = maps.getMap(player.tile) ?: return
        val shield = { hit: gg.rsmod.game.model.Hit -> if (player.attr[SCENE] === scene && scene.shield != null && maps.getMap(player.tile) === here) hit.hitmarks.forEach { it.damage = 0 } }
        scene.shield = shield
        player.hitModifier = shield
    }

    /** The bots never beat a raid boss: no next phase, no loot (they stop at a quarter of its Hitpoints). */
    private fun capped(npc: Npc) {
        if (npc.attr[CAPPED] == true) return
        npc.attr[CAPPED] = true
        val before = npc.hitModifier
        npc.hitModifier = { hit ->
            before?.invoke(hit)
            if ((hit.source as? Player)?.let { ownerOf(it) } != null) {
                var left = npc.getCurrentLifepoints() - npc.getMaximumLifepoints() / 4
                hit.hitmarks.forEach { mark -> mark.damage = minOf(mark.damage, maxOf(0, left)); left -= mark.damage }
            }
        }
    }

    private fun cast(player: Player, scene: Scene, wanted: PhotoScenes.PhotoScene, middle: Tile, choice: Int?) {
        scene.ready = wanted
        val actors = spawn(player, scene, wanted.cast.size, dress = false)
        actors.zip(wanted.cast).forEachIndexed { i, (actor, part) ->
            actor.attr[PART] = part
            costume(player, actor, part)
            stand(player, scene, actor, middle.transform(part.dx, part.dz, 0))
            if (i == 0) player.faceTile(middle)
        }
        if (scene.keepGear) PhotoWardrobe.restore(player, wanted.key, actors, slots)
        wanted.props.forEach { p -> DynamicObject(p.loc, p.type, p.rot, middle.transform(p.dx, p.dz, 0)).let { player.world.spawn(it); scene.props += it } }
        wanted.extras.forEach { extra(player, scene, it, middle, choice ?: wanted.choices.firstOrNull()?.first) }
        actors.forEach { overheadFor(scene, it) }
        PhotoDirector.sendLook(player, wanted, middle)
        PhotoDirector.sendTalk(player, wanted)
        wanted.drops.forEach { ClientHud.send(player, "photodrop|${middle.x + it.dx}|${middle.z + it.dz}|${it.amount}|${it.item}") }
        player.world.queue {
            wait(2)
            if (scene.ready !== wanted) return@queue
            actors.filter { it in scene.actors }.forEach { act(player, scene, it, middle, wanted) }
            startTalk(player, scene, wanted)
            pushRoster(scene)
        }
        pushRoster(scene)
        player.message("Photo Studio: ${wanted.label}, ${actors.size} photo bot(s).")
    }

    /** Levels, clothes, look, skull and follower of [part]: `kit=max:high:melee`, then `wear=` over it. */
    private fun costume(player: Player, actor: Client, part: PhotoScenes.Cast) {
        val kit = part["kit"]?.split(':')
        val tier = PhotoCrowd.pickTier(kit?.getOrNull(0))
        val budget = PhotoCrowd.pickBudget(kit?.getOrNull(1))
        randomLook(actor)
        if (part["look"] != null) setGender(actor, part["look"] == "female")
        part["skin"]?.toIntOrNull()?.let { setSkin(actor, it) }
        part["name"]?.let { rename(player, actor, it, quiet = true) }
        setTierLevels(actor, tier, budget.key)
        val style = kit?.getOrNull(2)
        val kits = PhotoCrowd.KITS.getValue(tier).getValue(budget)
        PhotoCrowd.wear(actor, kits.filter { style == null || it.style == style }.ifEmpty { kits }.random())
        if (part["kit"] == "none") slots.forEach { actor.equipment[it.id] = null }
        part["bare"]?.split(',')?.forEach { name -> slots.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.let { actor.equipment[it.id] = null } }
        if (part["do"]?.startsWith("skill") == true) bareHands(actor)
        val defs = actor.world.definitions
        part["wear"]?.let { PhotoDirector.gear(defs, PhotoScenes.book(), it) }?.forEach { id ->
            val def = defs.getNullable(ItemDef::class.java, id) ?: return@forEach
            if (def.equipSlot < 0) return@forEach
            actor.equipment[def.equipSlot] = Item(id, if (def.equipSlot == EquipmentType.AMMO.id) 1000 else 1)
            if (def.equipSlot == EquipmentType.WEAPON.id && def.equipType == 5) actor.equipment[EquipmentType.SHIELD.id] = null
        }
        arm(actor)
        refreshGear(actor)
        setSkull(actor, part["skull"] ?: "off")
        setKeys(actor, part["keys"]?.toIntOrNull() ?: 0)
        part["pet"]?.toIntOrNull()?.let { setFollower(actor, it) }
        part["spell"]?.let { setSpell(actor, it) }
        if (part["spec"] == "yes") actor.attr[SPEC_ALWAYS] = true
    }

    /** Its weapon really works: ammunition that fits a bow or crossbow, and a powered staff is charged. */
    private fun arm(actor: Client) {
        val weapon = actor.equipment[EquipmentType.WEAPON.id] ?: return
        PoweredStaves.staffFor(weapon.id)?.let { staff ->
            if (PoweredStaves.charges(weapon) <= 0) actor.equipment[EquipmentType.WEAPON.id] = PoweredStaves.withCharges(weapon, staff.maxCharges)
        }
        val fits = RangedAmmo.validAmmo(weapon.id) ?: return
        val worn = actor.equipment[EquipmentType.AMMO.id]?.id
        PhotoActing.ammo(fits, worn)?.let { if (it != worn) actor.equipment[EquipmentType.AMMO.id] = Item(it, 1000) }
    }

    /** A skiller holds nothing: its tool is part of the animation. */
    private fun bareHands(actor: Client) {
        actor.equipment[EquipmentType.WEAPON.id] = null
        actor.equipment[EquipmentType.SHIELD.id] = null
    }

    private fun openTile(player: Player, tile: Tile): Boolean = canStand(player, tile) && sameMap(player, tile)

    /** On exactly that tile, or the nearest one with room (two empty tiles between the bots when that fits). */
    private fun stand(player: Player, scene: Scene, actor: Client, want: Tile) {
        val others = scene.actors.filter { it !== actor && it.attr[PART] != null && it.attr[ANCHOR] != player.tile }.mapNotNull { it.attr[ANCHOR] }
        val tile = if (openTile(player, want) && want !in others) want else {
            val near = (-5..5).flatMap { x -> (-5..5).map { z -> want.transform(x, z, 0) } }.filter { openTile(player, it) && it != player.tile }
                .sortedBy { (it.x - want.x) * (it.x - want.x) + (it.z - want.z) * (it.z - want.z) }
            (SPACING downTo 1).firstNotNullOfOrNull { gap -> near.firstOrNull { free(it, others, gap) } } ?: player.tile
        }
        if (tile != want) println("[photo] ${scene.ready?.key}: no room on ${want.x},${want.z}, stands on ${tile.x},${tile.z}")
        actor.teleportTo(tile)
        actor.attr[ANCHOR] = tile
    }

    /** Where [text] points: "#2" = bot 2, "cam" = the first camera, "m" = the monster, "3 -1" = tiles from the middle. */
    private fun pointOf(scene: Scene, middle: Tile, wanted: PhotoScenes.PhotoScene, text: String): Tile? = when {
        text.startsWith("#") -> botArg(scene, text)?.tile
        text == "cam" -> wanted.shots.firstOrNull()?.let { middle.transform(Math.round(it.x).toInt(), Math.round(it.z).toInt(), 0) }
        text.startsWith("m") -> monsterArg(scene, text)?.let { it.tile.transform(it.getSize() / 2, it.getSize() / 2, 0) }
        else -> text.trim().split(' ').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { middle.transform(it[0], it[1], 0) }
    }

    /** "m" or "m2": the scene's own monster; without one the strongest that lives here. */
    private fun monsterArg(scene: Scene, text: String): Npc? =
        (text.drop(1).toIntOrNull() ?: 1).let { nr ->
            scene.monsters.getOrNull(nr - 1) ?: scene.director.world.npcs.entries.filterNotNull()
                .filter { it.isSpawned() && it.isAlive() && it.owner == null && it.def.isAttackable() && near(scene.director, it) }
                .sortedByDescending { it.combatDef.lifepoints }.let { it.getOrNull(nr - 1) ?: it.firstOrNull() }
        }

    /** The bot starts its part: `do=` fight / skill / emote / act / anim / walk. */
    private fun act(player: Player, scene: Scene, actor: Client, middle: Tile, wanted: PhotoScenes.PhotoScene) {
        val part = actor.attr[PART] ?: return
        actor.attr.remove(PAUSED)
        val home = pointOf(scene, middle, wanted, part["face"] ?: "cam")?.takeIf { it != actor.tile }
        home?.let { actor.faceTile(it) }
        val role = PhotoActing.Role(home, wanted.value("pose") == "yes").also { actor.attr[ROLE] = it }
        part["hp"]?.toIntOrNull()?.let { actor.setCurrentLifepoints(maxOf(1, actor.getMaximumLifepoints() * it.coerceIn(1, 100) / 100)) }
        val order = part["do"]?.split(' ') ?: return
        val now = player.world.currentCycle
        when (order[0]) {
            "fight" -> {
                staged(actor)
                val target: Pawn? = order.getOrNull(1)?.let { if (it.startsWith("#")) botArg(scene, it) else monsterArg(scene, it) }
                role.nextSpecial = now + 5 + player.world.random(20)
                if (target != null) engage(player, scene, actor, role, target) else role.waitsFor = order.getOrNull(1)
            }
            "skill" -> PhotoSkills.skill(order.getOrNull(1))?.let { skill ->
                if (!skill.needsSpot) { work(player, scene, listOf(actor), skill); return }
                val want = actor.attr[ANCHOR] ?: actor.tile
                val others = scene.actors.filter { it !== actor }
                val busy = others.mapNotNull { it.attr[WORK]?.spot?.tile }.groupingBy { it }.eachCount()
                // Close to where the scene wants him, else further along the water, the trees or the rocks.
                val place = listOf(6, 13).firstNotNullOfOrNull { far ->
                    val open = (-far..far).flatMap { x -> (-far..far).map { z -> want.transform(x, z, 0) } }.filter { openTile(player, it) && player.tile.isWithinRadius(it, RANGE - 1) }.toSet()
                    PhotoSkills.place(PhotoSkills.spots(player.world, want, far + 1, skill), open, others.map { it.tile } + player.tile, busy, want, SPACING)
                }
                if (place != null) startWork(actor, skill, place)
                // Nothing to work at with room next to it: he works from where he stands (the water in front of him).
                else if (skill == PhotoSkills.Skill.FISHING) actor.attr[WORK] = Work(skill, PhotoSkills.animation(PhotoSkills.loose(skill)), -1, skill.ticks, now + 1 + player.world.random(3))
                else println("[photo] ${wanted.key}: no ${skill.looksFor} near ${want.x},${want.z}")
            }
            "emote" -> {
                role.emotes = order.drop(1).joinToString("").split(',').mapNotNull { emoteOf(it) }
                role.nextEmote = now + player.world.random(8)
            }
            "act" -> PhotoDirector.ACTS[order.getOrNull(1)]?.let { (anim, ticks) -> actor.attr[WORK] = Work(null, anim, -1, ticks, now + player.world.random(3), vary = 3) }
            "fall" -> actor.attr[WORK] = Work(null, Anims.HUMAN_DEATH, -1, DOWN_TICKS, now + 1)
            // "run 3 0 -4 2": up and down between those tiles, "path" the same but walking.
            "run", "path" -> {
                role.route = order.drop(1).mapNotNull { it.toIntOrNull() }.chunked(2).filter { it.size == 2 }.map { middle.transform(it[0], it[1], 0) }
                actor.setVarp(RUN_VARP, if (order[0] == "run") 1 else 0)
            }
            "anim" -> actor.attr[WORK] = Work(null, order[1].toInt(), order.getOrNull(3)?.toIntOrNull() ?: -1, order.getOrNull(2)?.toIntOrNull() ?: 6, now + 1)
            "walk" -> actor.attr[WALKS] = order.getOrNull(1)?.toIntOrNull() ?: STROLL_RADIUS
        }
    }

    private fun engage(player: Player, scene: Scene, actor: Client, role: PhotoActing.Role, target: Pawn) {
        role.waitsFor = null
        if (scene.ready?.boss != null && target is Npc) capped(target)
        closeIn(player, scene, actor, target)
        role.target = target
        order(actor, target)
    }

    /** Somebody who cannot walk to his opponent (lava, a wall) is put on the nearest tile from where he can. */
    private fun closeIn(player: Player, scene: Scene, actor: Client, target: Pawn) {
        val size = target.getSize()
        fun beside(tile: Tile) = tile.x in target.tile.x - 1..target.tile.x + size && tile.z in target.tile.z - 1..target.tile.z + size
        val collision = player.world.collision
        if (PhotoActing.walkable(collision, actor.tile, RANGE).any { beside(it) }) return
        val others = scene.actors.filter { it !== actor }.mapNotNull { it.attr[ANCHOR] }
        val edge = (-1..size).flatMap { x -> (-1..size).map { z -> target.tile.transform(x, z, 0) } }.filter { beside(it) && openTile(player, it) }
        val near = edge.flatMap { PhotoActing.walkable(collision, it, 6) }.distinct().filter { openTile(player, it) && it != player.tile }
            .sortedBy { (it.x - actor.tile.x) * (it.x - actor.tile.x) + (it.z - actor.tile.z) * (it.z - actor.tile.z) }
        val tile = (2 downTo 1).firstNotNullOfOrNull { gap -> near.firstOrNull { free(it, others, gap) } } ?: return
        println("[photo] ${scene.ready?.key}: ${actor.username} could not reach his opponent, stands on ${tile.x},${tile.z}")
        actor.teleportTo(tile)
        actor.attr[ANCHOR] = tile
    }

    /** Has no fight, no work and nowhere to go: he can look around and make a gesture. */
    private fun atEase(actor: Client): Boolean = actor.isAlive() && actor.attr[PAUSED] != true && actor.attr[HOLD] != true && actor.attr[WORK] == null &&
        actor.getCombatTarget() == null && actor.attr[ROLE]?.target == null && !actor.hasMoveDestination()

    /** Every tick of a bot in a ready-made scene: back into its fight, the next tile of its route, look at who talks, a gesture. */
    private fun play(scene: Scene, actor: Client, role: PhotoActing.Role) {
        val world = actor.world
        val now = world.currentCycle
        if (!actor.isAlive() || actor.attr[PAUSED] == true || actor.attr[HOLD] == true) return
        val target = role.target
        if (target != null) {
            if (actor.getCombatTarget() == null) {
                // Frozen, pushed away or out of reach for a moment: he goes on as soon as he can.
                if (now >= role.retry && target.isAlive()) { role.retry = now + 3; order(actor, target) }
            } else if (now >= role.nextSpecial) {
                role.nextSpecial = now + 18 + world.random(24)
                val weapon = actor.equipment[EquipmentType.WEAPON.id]
                if (weapon != null && actor.attr[SPELL] == null && actor.attr[SPEC_ALWAYS] != true && hasSpecial(actor) && !SpecialAttacks.hasInstantSpecial(weapon.id)) special(actor)
            }
            return
        }
        role.waitsFor?.let { text ->
            // The boss of a raid is still on its way up.
            if (now >= role.retry) { role.retry = now + 3; monsterArg(scene, text)?.let { engage(scene.director, scene, actor, role, it) } }
            return
        }
        if (!atEase(actor)) return
        if (role.route.isNotEmpty()) {
            if (!role.arrived) { role.arrived = true; role.nextLeg = now + (if (actor.isRunning()) 0 else 2 + world.random(5)) }
            if (now < role.nextLeg) return
            actor.runEnergy = 100.0
            role.arrived = false
            actor.walkTo(role.route[role.leg++ % role.route.size])
            return
        }
        role.lookAt?.let { to ->
            if (now < role.lookCycle) return@let
            if (to != actor.tile) actor.faceTile(to)
            role.lookAt = role.home?.takeIf { it != to }
            role.lookCycle = now + 5 + world.random(4)
        }
        if (role.emotes.isNotEmpty() && now >= role.nextEmote) {
            PhotoActing.pick(role.emotes, role.lastEmote)?.let { emote ->
                role.lastEmote = emote
                gesture(actor, role, emote)
            }
        } else if (role.lookAt == null && !role.still && now >= role.nextGlance) {
            // Nobody stands like a statue: now and then he looks at somebody else.
            if (role.nextGlance > 0) scene.actors.filter { it !== actor && it.tile != actor.tile && it.tile.isWithinRadius(actor.tile, 9) }.randomOrNull()?.let { role.look(it.tile, now) }
            role.nextGlance = now + 12 + world.random(20)
        }
    }

    private fun gesture(actor: Client, role: PhotoActing.Role, emote: Emote) {
        playEmote(actor, emote)
        val length = actor.world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, emote.anim)?.cycleLength ?: 0
        role.nextEmote = actor.world.currentCycle + length.coerceIn(2, 40) + PhotoActing.pauseAfter(emote)
    }

    /** [speaker] just said [line]: he turns to whom he answers and uses his hands, the people around look at him. */
    private fun react(scene: Scene, speaker: Client, line: PhotoScenes.Line) {
        val now = speaker.world.currentCycle
        val before = scene.lastSpeaker
        scene.lastSpeaker = speaker
        speaker.attr[ROLE]?.takeIf { atEase(speaker) && it.route.isEmpty() }?.let { role ->
            if (!role.still && before != null && before !== speaker && before in scene.actors && before.tile != speaker.tile) role.look(before.tile, now)
            (emoteOf(line.gesture) ?: PhotoActing.gesture(line.text).takeIf { line.gesture == null })?.let { gesture(speaker, role, it) }
        }
        scene.actors.filter { it !== speaker && it.tile != speaker.tile && atEase(it) }.forEach { listener ->
            val role = listener.attr[ROLE] ?: return@forEach
            if (!role.still && role.route.isEmpty() && listener.world.random(3) > 0) role.look(speaker.tile, now + 1 + listener.world.random(2))
        }
    }

    /** He gave this bot something else to do: its part in the scene is over. */
    private fun ownOrder(actor: Client, target: Pawn? = null) {
        val role = actor.attr[ROLE] ?: return
        role.target = target
        role.waitsFor = null
        role.route = emptyList()
        role.emotes = emptyList()
    }

    /** In a staged fight every hit shows, but nobody falls; who gets low eats something. */
    private fun staged(actor: Client) {
        actor.attr[STAGED] = maxOf(actor.getCurrentLifepoints(), actor.getMaximumLifepoints() / 2)
        actor.attr[EAT_BELOW] = 0
        actor.hitModifier = { hit ->
            var left = actor.getCurrentLifepoints() - 1
            hit.hitmarks.forEach { mark -> mark.damage = minOf(mark.damage, maxOf(0, left)); left -= mark.damage }
        }
    }

    /** A monster or person of the scene: `attack=2` fights bot 2, `anim=<id> <ticks>` keeps doing that, `face=` as with a bot. */
    private fun extra(player: Player, scene: Scene, wanted: PhotoScenes.Extra, middle: Tile, choice: Int?) {
        val id = if (wanted.npc >= 0) wanted.npc else choice ?: return
        if (player.world.definitions.getNullable(NpcDef::class.java, id) == null || scene.monsters.size >= MAX_MONSTERS) return
        val npc = Npc(id, middle.transform(wanted.dx, wanted.dz, 0), player.world)
        npc.respawnOverride = false
        npc.walkRadius = 0
        npc.attr[PHOTO_MONSTER] = player
        player.world.spawn(npc)
        scene.monsters += npc
        val ready = scene.ready
        player.world.queue {
            wait(2)
            if (ready == null || scene.ready !== ready) return@queue
            pointOf(scene, middle, ready, wanted.settings["face"] ?: "cam")?.let { if (!npc.tile.sameAs(it.x, it.z)) npc.faceTile(it) }
            // "attack=2" = bot 2, "attack=m" = the first monster of the scene (a knight against the dragon); he keeps at it.
            wanted.settings["attack"]?.let { foe ->
                npc.attr[FIGHTS] = true
                while (scene.ready === ready && npc in scene.monsters) {
                    if (!scene.frozen && npc.isAlive() && npc.getCombatTarget() == null)
                        (if (foe.startsWith("m")) monsterArg(scene, foe).takeIf { it !== npc } else botArg(scene, "#$foe"))?.let { npc.attack(it) }
                    wait(3)
                }
                return@queue
            }
            val anim = wanted.settings["anim"]?.split(' ')?.mapNotNull { it.toIntOrNull() } ?: return@queue
            while (anim.isNotEmpty() && scene.ready === ready && npc in scene.monsters) {
                if (!scene.frozen) npc.animate(anim[0])
                wait(maxOf(1, anim.getOrElse(1) { 5 }))
            }
        }
    }

    private val PRAYERS = listOf(listOf("melee", "range", "mage", "smite", "retribution"), listOf("deflectmelee", "deflectrange", "deflectmage", "soulsplit", "wrath"),
        listOf("dampenmelee", "dampenrange", "dampenmage", "purge", "ruinwrath"))

    /** The overhead of this bot under the owner's choice (fits the scene / everybody / nobody). */
    private fun overheadFor(scene: Scene, actor: Client) {
        if (actor.attr[OWN_PRAY] == true) return
        val wish = actor.attr[PART]?.get("pray")
        val pick = when (scene.overheads) {
            "off" -> null
            "all" -> wish ?: PRAYERS[scene.actors.indexOf(actor).mod(2)][scene.actors.indexOf(actor).mod(4)]
            else -> wish
        }
        val book = PRAYERS.indexOfFirst { pick in it }
        if (book < 0) setOverhead(actor, -1, -1) else setOverhead(actor, book, PRAYERS[book].indexOf(pick))
    }

    // ---- conversations -------------------------------------------------------------------------------------------------------

    private fun startTalk(player: Player, scene: Scene, wanted: PhotoScenes.PhotoScene) {
        scene.speeches.clear()
        val lines = PhotoDirector.talk(player, wanted)
        if (lines.isEmpty()) return
        val loop = maxOf(wanted.loop, lines.last().second.toInt() + 6)
        scene.speeches += Speech(lines, player.world.currentCycle, loop)
    }

    /** Every tick: who has something to say says it above his head; lines of bot 0 are messages in the director's own chat box, once. */
    private fun speak(scene: Scene) {
        val now = scene.director.world.currentCycle
        scene.speeches.toList().forEach { speech ->
            val second = (now - speech.from) * 0.6
            while (speech.next < speech.lines.size && speech.lines[speech.next].second <= second) {
                val line = speech.lines[speech.next++]
                if (line.bot > 0) scene.actors.getOrNull(line.bot - 1)?.takeIf { it.isAlive() }?.let { it.forceChat(line.text); react(scene, it, line) }
                else if (speech.round == 0) scene.director.message(line.text)
            }
            if (speech.next < speech.lines.size) return@forEach
            if (speech.loop <= 0) scene.speeches.remove(speech)
            else if (second >= speech.loop) { speech.from = now; speech.next = 0; speech.round++ }
        }
    }

    /** From the panel: "talk clear", "talk add 2 Hello there", "talk done" (kept for this scene), "talk own" (the lines that come with it). */
    private fun talk(player: Player, scene: Scene, args: List<String>) {
        val wanted = scene.ready
        when (args.getOrNull(0)) {
            "clear" -> scene.newLines.clear()
            "add" -> if (scene.newLines.size < 60) scene.newLines += args.drop(1).joinToString(" ")
            "done", "own" -> {
                if (wanted == null) { player.message("Set up a ready-made scene first."); return }
                PhotoDirector.keepLines(player, wanted.key, if (args[0] == "own") emptyList() else scene.newLines.toList())
                scene.newLines.clear()
                startTalk(player, scene, wanted)
                PhotoDirector.sendTalk(player, wanted)
                player.message("The photo bots start this conversation now.")
            }
        }
    }

    /** "freeze on|off": the client holds the picture still; here the bots hold their orders, so nobody dies or walks off meanwhile. */
    private fun freeze(scene: Scene, on: Boolean) {
        if (scene.frozen == on) return
        if (on) {
            scene.waiting.clear()
            scene.resume.clear()
            scene.resume += scene.actors.filter { it.attr[ROLE] != null && it.attr[PAUSED] != true && it.attr[HOLD] != true }
            scene.actors.forEach { actor ->
                val target = actor.getCombatTarget() ?: actor.attr[ORDER]
                if (target != null) scene.waiting[actor] = target
                if (actor.attr[WORK] == null) stop(actor)
            }
            scene.frozen = true
            return
        }
        scene.frozen = false
        val waiting = scene.waiting.toMap()
        scene.waiting.clear()
        scene.resume.forEach { if (it in scene.actors) it.attr.remove(PAUSED) }
        scene.resume.clear()
        waiting.forEach { (actor, target) ->
            val there = target.isAlive() && (target !is Player || target.isOnline) && (target !is Npc || target.isSpawned())
            if (actor in scene.actors && actor.isAlive() && there) order(actor, target)
        }
    }

    /** Sends [actor] at [target]; false when it may not or cannot fight it now. */
    private fun order(actor: Client, target: Pawn): Boolean {
        actor.attr.remove(WORK)
        actor.attr.remove(PAUSED)
        if (target is Player) target.attr.remove(PAUSED)
        actor.attr[ORDER] = target
        if (Combat.canEngage(actor, target)) {
            actor.attack(target)
            if (actor.getCombatTarget() === target) return true
        }
        actor.attr.remove(ORDER)
        return false
    }

    /** The other team's living bot with the fewest opponents, the nearest first. */
    private fun nextOpponent(scene: Scene, actor: Client): Client? =
        scene.actors.filter { it.attr[TEAM] != null && it.attr[TEAM] != actor.attr[TEAM] && it.isOnline && it.isAlive() && near(actor, it) }
            .minWithOrNull(compareBy({ foe -> scene.actors.count { it.attr[ORDER] === foe } }, { it.tile.getDistance(actor.tile) }))

    /** FOTOTOOL4-2512: two teams in two rows facing each other; their familiars join, everyone keeps fighting until Stop. */
    private fun teamFight(player: Player, scene: Scene) {
        if (scene.actors.size < 2) {
            player.message("A team fight needs at least 2 photo bots.")
            return
        }
        scene.autoFight = false
        scene.roam = false
        scene.actors.forEachIndexed { i, a -> a.attr[TEAM] = i % 2; a.attr.remove(HOLD); ownOrder(a) }
        formation(player, scene, "rows")
        scene.teamFight = true
        scene.actors.forEach { actor -> nextOpponent(scene, actor)?.let { order(actor, it) } }
        player.message("Team fight: ${(scene.actors.size + 1) / 2} against ${scene.actors.size / 2}. Press Stop all to end it.")
    }

    // ---- places (owner 25-12 'als je bots spawnd wil ik ze minimaal 2 tiles afstand van elkaar') -----------------------------

    /** Offsets (across, ahead) from the middle of a formation for [count] bots, at least [SPACING] tiles apart. */
    internal fun formationOffsets(shape: String, count: Int): List<Pair<Int, Int>> {
        fun row(n: Int, ahead: Int) = (0 until n).map { (it * SPACING - (n - 1) * SPACING / 2) to ahead }
        return when (shape) {
            // Two rows five tiles apart: bot 1, 3, 5 ... in front, 2, 4, 6 ... across from them.
            "rows" -> {
                val front = row((count + 1) / 2, 3)
                val back = row(count / 2, 8)
                (0 until count).map { if (it % 2 == 0) front[it / 2] else back[it / 2] }
            }
            "circle" -> {
                // The smallest circle on whole tiles that still leaves the empty tiles between every two bots.
                generateSequence(SPACING) { it + 1 }.map { radius ->
                    (0 until count).map { i ->
                        val angle = 2 * Math.PI * i / count
                        Math.round(radius * Math.sin(angle)).toInt() to Math.round(radius * Math.cos(angle)).toInt()
                    }
                }.first { spots ->
                    spots.indices.all { i ->
                        (0 until i).all { j ->
                            maxOf(Math.abs(spots[i].first - spots[j].first), Math.abs(spots[i].second - spots[j].second)) >= SPACING
                        }
                    }
                }
            }
            "wedge" -> (0 until count).map { i ->
                val depth = (i + 1) / 2
                (if (i % 2 == 0) depth else -depth) * SPACING to SPACING + depth * SPACING
            }
            "square" -> {
                val side = Math.ceil(Math.sqrt(count.toDouble())).toInt()
                (0 until count).map { i -> (i % side * SPACING - (side - 1) * SPACING / 2) to SPACING + i / side * SPACING }
            }
            // line: at most 9 next to each other, then a second line behind it.
            else -> (0 until count).chunked(9).flatMapIndexed { line, part -> row(part.size, SPACING + line * SPACING) }
        }
    }

    /** Puts every bot in [shape] in front of the director (circle: around him), all looking at him; rows look at each other. */
    private fun formation(player: Player, scene: Scene, shape: String) {
        val ahead = when (player.faceDirection) {
            Direction.NORTH, Direction.NORTH_EAST, Direction.NORTH_WEST -> 0 to 1
            Direction.EAST -> 1 to 0
            Direction.WEST -> -1 to 0
            else -> 0 to -1
        }
        val wanted = formationOffsets(shape, scene.actors.size).map { (across, far) ->
            player.tile.transform(ahead.first * far + ahead.second * across, ahead.second * far - ahead.first * across, 0)
        }
        settle(player, scene, scene.actors, wanted)
        if (shape == "rows") {
            scene.actors.chunked(2).forEach { pair -> if (pair.size == 2) { pair[0].faceTile(pair[1].tile); pair[1].faceTile(pair[0].tile) } }
        }
    }

    /** Stands [actors] on their [wanted] tiles, or on the nearest free tile that keeps [SPACING]; closer together only when a room is full. */
    private fun settle(player: Player, scene: Scene, actors: List<Client>, wanted: List<Tile>? = null) {
        val open = availableTiles(player)
        val taken = mutableListOf(player.tile)
        scene.actors.filter { it !in actors }.mapTo(taken) { it.tile }
        var tight = 0
        actors.forEachIndexed { i, actor ->
            stopFight(actor)
            val want = wanted?.getOrNull(i) ?: player.tile
            val byDistance = open.sortedBy { it.getDistance(want) }
            val tile = (SPACING downTo 1).firstNotNullOfOrNull { gap ->
                byDistance.firstOrNull { free(it, taken, gap) }?.also { if (gap < SPACING) tight++ }
            } ?: player.tile
            taken += tile
            actor.teleportTo(tile)
            actor.attr[ANCHOR] = tile
            actor.attr.remove(PAUSED)
            actor.faceTile(player.tile)
        }
        if (tight > 0) player.message("There is too little room here: $tight photo bot(s) stand closer together than 2 empty tiles.")
    }

    private fun free(tile: Tile, taken: List<Tile>, gap: Int): Boolean = taken.none { it.isWithinRadius(tile, gap - 1) }

    /** Up to [count] of [open], in its order, at least [SPACING] from everything in [taken] and from each other. */
    internal fun spaced(open: List<Tile>, taken: List<Tile>, count: Int): List<Tile> {
        val all = taken.toMutableList()
        val out = mutableListOf<Tile>()
        for (tile in open) {
            if (out.size >= count) break
            if (free(tile, all, SPACING)) { out += tile; all += tile }
        }
        return out
    }

    // ---- monsters for the photo -----------------------------------------------------------------------------------------------

    /** "monster <name or id>": puts it down in front of the director; "monster clear" takes them all away. */
    private suspend fun QueueTask.monster(player: Player, scene: Scene, query: String) {
        val defs = player.world.definitions
        val name = query.ifBlank { inputString("Which monster or boss? (part of the name)") }.trim()
        if (name.length < 2) return
        val monsters = player.world.plugins.allNpcCombatDefs()
        val known = { id: Int -> defs.getNullable(NpcDef::class.java, id)?.takeIf { it.isAttackable() && monsters.containsKey(id) } }
        val found = name.toIntOrNull()?.let { id -> listOfNotNull(known(id)) }
            ?: monsters.keys.toList().mapNotNull(known).filter { it.name.contains(name, ignoreCase = true) }
                .sortedWith(compareBy({ !it.name.equals(name, ignoreCase = true) }, { it.name }, { it.id })).distinctBy { it.name.lowercase() to it.combatLevel }.take(30)
        if (found.isEmpty()) {
            player.message("No monster is called '$name'.")
            return
        }
        val pick = if (found.size == 1) 1 else options(*found.map { "${it.name}${if (it.combatLevel > 0) " (level ${it.combatLevel})" else ""} [${it.id}]" }.toTypedArray(), title = "Which one?")
        val def = found.getOrNull(pick - 1) ?: return
        if (scene.monsters.size >= MAX_MONSTERS) {
            player.message("There are already $MAX_MONSTERS photo monsters: remove them first.")
            return
        }
        val size = def.size
        val taken = scene.actors.map { it.tile } + player.tile
        val open = availableTiles(player)
        val room = open.toSet()
        val tile = open.firstOrNull { t ->
            (0 until size).all { dx -> (0 until size).all { dz -> t.transform(dx, dz, 0).let { it in room && it !in taken } } } &&
                scene.monsters.none { it.tile.isWithinRadius(t, maxOf(size, it.getSize())) }
        }
        if (tile == null) {
            player.message("There is no room for ${def.name} here (it is $size by $size tiles).")
            return
        }
        val npc = Npc(def.id, tile, player.world)
        npc.respawnOverride = false
        npc.walkRadius = 0
        npc.attr[PHOTO_MONSTER] = player
        player.world.spawn(npc)
        npc.faceTile(player.tile)
        scene.monsters += npc
        player.message("${def.name} is ready. 'All attack monster' sends every photo bot at it; it never dies.")
        pushRoster(scene)
    }

    /**
     * PETTOOL-2712: a monster for the film of a pet, three to six tiles from the director so that both fit in the picture; it takes hits but
     * never falls. [spot] = where its middle has to come, as near as there is room; [from] = where he stands when the fight begins. Null = there
     * is no such monster, or no room for it.
     */
    internal fun filmMonster(player: Player, scene: Scene, name: String, spot: Tile? = null, from: Tile = player.tile): Npc? {
        val defs = player.world.definitions
        val monsters = player.world.plugins.allNpcCombatDefs()
        val def = monsters.keys.toList().mapNotNull { id -> defs.getNullable(NpcDef::class.java, id)?.takeIf { it.isAttackable() } }
            .filter { it.name.equals(name, ignoreCase = true) }.minByOrNull { it.id } ?: return null
        val open = availableTiles(player, 7, from)
        val room = open.toSet()
        val taken = scene.actors.map { it.tile } + scene.monsters.flatMap { m -> (0 until m.getSize()).flatMap { dx -> (0 until m.getSize()).map { dz -> m.tile.transform(dx, dz, 0) } } }
        fun fits(t: Tile) = (0 until def.size).all { dx -> (0 until def.size).all { dz -> t.transform(dx, dz, 0).let { it in room && it !in taken && !it.isWithinRadius(from, 2) } } }
        fun off(t: Tile): Int = (t.x * 2 + def.size - spot!!.x * 2 - 1).let { it * it } + (t.z * 2 + def.size - spot.z * 2 - 1).let { it * it }
        val tile = (if (spot == null) open.firstOrNull { fits(it) } else open.filter { fits(it) }.minByOrNull { off(it) }) ?: return null
        val npc = Npc(def.id, tile, player.world)
        npc.respawnOverride = false
        npc.walkRadius = 0
        npc.attr[PHOTO_MONSTER] = player
        player.world.spawn(npc)
        npc.faceTile(player.tile)
        npc.hitModifier = { hit ->
            var left = npc.getCurrentLifepoints() - 1
            hit.hitmarks.forEach { mark -> mark.damage = minOf(mark.damage, maxOf(0, left)); left -= mark.damage }
        }
        scene.monsters += npc
        pushRoster(scene)
        return npc
    }

    internal fun removeMonster(scene: Scene, npc: Npc) {
        scene.monsters -= npc
        if (npc.world.npcs.contains(npc)) npc.world.remove(npc)
        pushRoster(scene)
    }

    /** The furthest tile he can walk to in at most [radius] steps to one side, in as straight a line as the ground allows. */
    internal fun strollTile(player: Player, radius: Int): Tile? =
        availableTiles(player, radius).filter { it.x == player.tile.x || it.z == player.tile.z }.maxByOrNull { maxOf(kotlin.math.abs(it.x - player.tile.x), kotlin.math.abs(it.z - player.tile.z)) }

    private fun clearMonsters(scene: Scene) {
        scene.monsters.toList().forEach { npc ->
            scene.actors.filter { it.attr[ORDER] === npc || it.getCombatTarget() === npc }.forEach { stop(it) }
            if (npc.world.npcs.contains(npc)) npc.world.remove(npc)
        }
        scene.monsters.clear()
    }

    private fun sameMap(player: Player, tile: Tile): Boolean =
        player.world.instanceAllocator.getMap(player.tile) === player.world.instanceAllocator.getMap(tile)

    fun isDirectedAttack(attacker: Pawn, target: Pawn): Boolean =
        ownerOf(attacker) != null && canAttack(attacker, target)

    /** Who may use the owner's tools (Photo Studio, Item Tool): an admin on the test server, on the live world only the owner. */
    fun mayDirect(player: Player): Boolean = available(player)

    private fun available(player: Player): Boolean =
        player is Client && ownerOf(player) == null &&
            (System.getProperty("rsps.testServer") == "true" || player.username.lowercase() in LIVE_DIRECTORS) &&
            player.world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER)

    fun login(player: Player) {
        if (available(player)) ClientHud.send(player, "photo|1")
    }

    fun logout(player: Player) {
        val scene = player.attr[SCENE] ?: return
        player.attr.remove(SCENE)
        PhotoPets.logout(player)
        strike(scene)
    }

    fun open(player: Player) {
        if (!available(player)) return
        val scene = player.attr[SCENE] ?: Scene(player).also { player.attr[SCENE] = it }
        scene.placing = null
        player.sendOption(PLAYER_OPTION, PLAYER_OPTION_INDEX)
        player.queue { studio(player, scene) }
    }

    /**
     * FOTOBOTS punt 13 (owner 05-12 'het paneel met echte knoppen is belangrijk'): one button of the client's Photo Studio panel,
     * sent as `hud photo <action> [args]`. Bot actions name the bot by its world index (from the roster).
     */
    fun panel(player: Player, args: List<String>) {
        if (!available(player)) return
        val scene = player.attr[SCENE] ?: Scene(player).also { player.attr[SCENE] = it }
        player.sendOption(PLAYER_OPTION, PLAYER_OPTION_INDEX)
        val action = args.getOrNull(0) ?: return
        when (action) {
            "spawn" -> {
                val want = (args.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, MAX_ACTORS)
                // FOTOSTUDIO-DMM-DRUKTE: "spawn <n> <tier|mix> <budget|mix>"; without a tier the old gear presets.
                spawn(player, scene, minOf(want, scene.remaining), args.getOrNull(2), args.getOrNull(3), battlePet = args.getOrNull(4))
            }
            "crowd" -> crowdUp(player, scene)
            // FOTOTOOL-BOTVARIATIE-1812: "random <n> [tier] [budget]" = n bots, each its own gear, look, follower and overhead (no keys since FOTOTOOL2-1812).
            "random" -> {
                val want = (args.getOrNull(1)?.toIntOrNull() ?: 5).coerceIn(1, MAX_ACTORS)
                spawn(player, scene, minOf(want, scene.remaining), args.getOrNull(2) ?: "mix", args.getOrNull(3) ?: "mix", spread = true, battlePet = args.getOrNull(4))
            }
            "randomall" -> {
                scene.actors.forEach { randomize(it, args.getOrNull(1), args.getOrNull(2)) }
                player.message("Every photo bot has new random gear, a look, a follower and an overhead.")
                pushRoster(scene)
            }
            "autofight" -> {
                scene.autoFight = args.getOrNull(1) != "off"
                if (scene.autoFight) scene.actors.forEach { it.attr.remove(HOLD) }
                player.message(if (scene.autoFight) "Auto attack on: idle photo bots pick a random monster nearby." else "Auto attack off.")
                pushRoster(scene)
            }
            "roam" -> {
                scene.roam = args.getOrNull(1) != "off"
                scene.actors.forEach { it.attr[ANCHOR] = it.tile }
                player.message(if (scene.roam) "Walk around on: idle photo bots stroll near their spot." else "Walk around off.")
                pushRoster(scene)
            }
            "skullsall" -> {
                val random = args.getOrNull(1) == "random"
                scene.actors.forEach { setSkull(it, if (random) PhotoCrowd.randomSkull() else "off") }
                player.message(if (random) "Random DMM skulls on every photo bot." else "Every photo bot shows the skull colour of its own gear.")
                pushRoster(scene)
            }
            "regearall" -> {
                scene.actors.forEach { applyTier(it, args.getOrNull(1), args.getOrNull(2)) }
                player.message("New gear for every photo bot.")
                pushRoster(scene)
            }
            "placeall" -> {
                scene.placeQueue.clear()
                scene.placeQueue.addAll(scene.actors)
                if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.") else placeNext(player, scene)
            }
            "bring" -> bring(player, scene)
            // FOTOTOOL2-1812 (owner 'alle bots hetzelfde prayen'): "prayall <book 0-2> <pick 0-4>" (-1 = off) = one overhead on every bot.
            "prayall" -> {
                val book = args.getOrNull(1)?.toIntOrNull() ?: -1
                val pick = args.getOrNull(2)?.toIntOrNull() ?: -1
                scene.actors.forEach { setOverhead(it, book, pick) }
                player.message(if (book < 0) "Every photo bot turned its overhead off." else "Every photo bot now prays the same overhead.")
                pushRoster(scene)
            }
            // FOTOTOOL2-1812 (owner 'mij zelf teleporteren naar elke boss, met vinkje bring all bots'): "boss <key> [bring]".
            "boss" -> {
                val key = args.getOrNull(1) ?: return
                if (!PhotoBosses.teleport(player, key)) { player.message("That boss room could not be opened."); return }
                if (args.getOrNull(2) == "bring" && scene.actors.isNotEmpty()) player.world.queue { wait(2); bring(player, scene) }
            }
            // Owner 1-1-2027 "onder Photo alle monsters kunnen kiezen waar ik naar toe kan teleporteren": the Item Tool's list, "goto <npc> [bring]".
            "goto" -> {
                AdminMonsters.teleport(player, args.getOrNull(1)?.toIntOrNull() ?: return)
                if (args.getOrNull(2) == "bring" && scene.actors.isNotEmpty()) player.world.queue { wait(2); bring(player, scene) }
            }
            // FOTOTOOL4-2512 (owner 25-12): formations, a team fight, monsters, spells and specials.
            "form" -> {
                scene.teamFight = false
                formation(player, scene, args.getOrNull(1) ?: "line")
                pushRoster(scene)
            }
            "teams" -> { teamFight(player, scene); pushRoster(scene) }
            // FOTO-SCENES-2512 (owner 25-12 'optie 1 optie 2 en optie 3'): skilling bots, ready-made scenes, everything frozen.
            "skillall" -> { skillOrder(player, scene, scene.actors.toList(), args.getOrNull(1)); pushRoster(scene) }
            // FOTO-SCENES2-2512: "scene <key> go|here [npc]", the conversation, overheads and a forced drop with its chat messages.
            "scene" -> PhotoScenes.scene(args.getOrNull(1))?.let { readyScene(player, scene, it, args.getOrNull(2) == "go", args.getOrNull(3)?.toIntOrNull()) }
            "talk" -> talk(player, scene, args.drop(1))
            "overheads" -> {
                scene.overheads = args.getOrNull(1)?.takeIf { it in listOf("fit", "all", "off") } ?: "fit"
                scene.actors.forEach { it.attr.remove(OWN_PRAY); overheadFor(scene, it) }
                pushRoster(scene)
            }
            "dropsay" -> {
                val item = args.drop(3).joinToString(" ").trim().take(50)
                if (item.isEmpty()) return
                val lines = PhotoDirector.dropMessages(player, scene.actors, item, args.getOrNull(1)?.toIntOrNull() ?: 1, args.getOrNull(2) == "1")
                scene.speeches += Speech(lines, player.world.currentCycle, 0)
                if (scene.actors.isEmpty()) speak(scene)
            }
            // PETTOOL-2712: short films of one fighting pet (PhotoPets).
            "pet" -> PhotoPets.order(player, scene, args.drop(1))
            "freeze" -> freeze(scene, args.getOrNull(1) == "on")
            "monster" -> when (args.getOrNull(1)) {
                "clear" -> { clearMonsters(scene); player.message("The photo monsters are gone."); pushRoster(scene) }
                "attack" -> {
                    val monster = scene.monsters.lastOrNull { it.isSpawned() && it.isAlive() }
                    if (monster == null) { player.message("Put down a monster first."); return }
                    scene.teamFight = false
                    val sent = scene.actors.count { stopFight(it); it.attr.remove(HOLD); near(it, monster) && order(it, monster) }
                    player.message("$sent photo bot(s) attack ${monster.def.name}.")
                    pushRoster(scene)
                }
                else -> { player.closeModalInterface(); player.queue { monster(player, scene, args.drop(1).joinToString(" ")) } }
            }
            "spellall" -> {
                scene.actors.forEach { setSpell(it, args.getOrNull(1)) }
                player.message(if (args.getOrNull(1) == "off") "Every photo bot fights with its weapon again." else "Every photo bot casts that spell now.")
                pushRoster(scene)
            }
            "specall" -> {
                val ready = scene.actors.count { special(it) }
                player.message("$ready photo bot(s) use their special attack now.")
            }
            "specials" -> {
                val on = args.getOrNull(1) == "on"
                scene.actors.forEach { if (on) it.attr[SPEC_ALWAYS] = true else it.attr.remove(SPEC_ALWAYS) }
                player.message(if (on) "Every photo bot uses only special attacks." else "The photo bots attack normally again.")
                pushRoster(scene)
            }
            "familiars" -> {
                val on = args.getOrNull(1) != "off"
                scene.actors.forEach { setFamiliarFights(it, on) }
                player.message(if (on) "Every familiar that can fight joins its bot." else "The familiars only walk along.")
                pushRoster(scene)
            }
            "stopall" -> {
                scene.autoFight = false
                scene.roam = false
                scene.teamFight = false
                scene.actors.forEach { stopFight(it) }
                player.message("All photo bots stopped (auto attack and walking off).")
                pushRoster(scene)
            }
            "wardrobe" -> { PhotoWardrobe.send(player, slots); pushRoster(scene) }
            "wear" -> {
                val slot = slots.getOrNull(args.getOrNull(2)?.toIntOrNull() ?: -1) ?: return
                val id = args.getOrNull(3)?.toIntOrNull() ?: return
                dressed(player, scene, botList(scene, args.getOrNull(1))) { if (id < 0) { it.equipment[slot.id] = null; refreshGear(it) } else equip(player, it, slot, id) }
            }
            "wearall" -> {
                val ids = args.getOrNull(1)?.split(',')?.map { it.toIntOrNull() ?: -1 } ?: return
                dressed(player, scene, botList(scene, args.getOrNull(2))) { PhotoWardrobe.wearAll(it, slots, ids) }
            }
            // FOTO-BETER-2612: skull, keys, overhead, spell and actions for the bots picked in the wardrobe.
            "botset" -> {
                val picked = botList(scene, args.getOrNull(1))
                botSet(player, scene, picked, args.drop(2))
                dressed(player, scene, picked) { }
            }
            // Item Tool, "Photo bots": `wearitem <bots|all> <item>`, the slot is the item's own.
            "wearitem" -> {
                val id = args.getOrNull(2)?.toIntOrNull() ?: return
                val def = player.world.definitions.getNullable(ItemDef::class.java, id)
                val slot = slots.firstOrNull { it.id == def?.equipSlot }
                if (def == null || slot == null) { player.message("A photo bot cannot wear that."); return }
                val who = if (args.getOrNull(1) == "all") scene.actors.toList() else botList(scene, args.getOrNull(1))
                if (who.isEmpty()) player.message("Spawn a photo bot first.")
                dressed(player, scene, who) { equip(player, it, slot, id) }
            }
            "wearmine" -> {
                val mine = slots.map { player.equipment[it.id]?.id ?: -1 }
                dressed(player, scene, botList(scene, args.getOrNull(1))) { PhotoWardrobe.wearAll(it, slots, mine) }
            }
            "mixup" -> dressed(player, scene, botList(scene, args.getOrNull(1))) { mixUp(scene, it) }
            "keepgear" -> {
                scene.keepGear = args.getOrNull(1) != "off"
                scene.ready?.let { if (scene.keepGear) keepScene(player, scene) else PhotoWardrobe.forget(player, it.key) }
            }
            "clear" -> { scene.teamFight = false; strike(scene) }
            "roster" -> { sendMe(player); PhotoDirector.sendScenes(player); pushSpells(player); pushRoster(scene); pushSaves(player) }
            "me" -> me(player, args.getOrNull(1), args.getOrNull(2))
            "deaths" -> {
                scene.despawnOnDeath = args.getOrNull(1) != "off"
                player.message(if (scene.despawnOnDeath) "A photo bot that dies now leaves the scene." else "A photo bot that dies now stands up again.")
                pushRoster(scene)
            }
            "eatall" -> {
                val level = args.getOrNull(1)?.toIntOrNull() ?: return
                scene.actors.forEach { setEatBelow(it, if (level < 0) it.skills.getMaxLevel(Skills.CONSTITUTION) / 2 else level.coerceAtMost(it.skills.getMaxLevel(Skills.CONSTITUTION))) }
                player.message(if (level == 0) "Fight to the death: the photo bots no longer eat." else "The photo bots eat again below half Hitpoints.")
                pushRoster(scene)
            }
            "godall" -> {
                val on = args.getOrNull(1) == "on"
                scene.actors.forEach { setGod(it, on) }
                player.message(if (on) "God mode on for every photo bot: they take no damage." else "God mode off: the photo bots lose Hitpoints again.")
                pushRoster(scene)
            }
            // FOTOTOOL3-1912 (owner 19-12 'iets meer opties'): one emote on every bot, and every bot back to full health.
            "emoteall" -> {
                val emote = emoteOf(args.getOrNull(1)) ?: return
                scene.actors.forEach { playEmote(it, emote) }
            }
            "healall" -> {
                scene.actors.forEach { heal(it) }
                player.message("Every photo bot has full Hitpoints and Prayer again.")
                pushRoster(scene)
            }
            // Owner 1-1-2027 "heb je bots gespawnd save knop geef je em een naam en dat is t": every bot under one name.
            "save" -> save(player, scene, args.drop(1).joinToString(" "))
            "load" -> args.getOrNull(1)?.let { load(player, scene, it) }
            "forget" -> args.getOrNull(1)?.let { forget(player, it) }
            "bot" -> {
                val actor = botArg(scene, args.getOrNull(1)) ?: return
                val rest = args.drop(2)
                when (rest.getOrNull(0)) {
                    "place" -> {
                        scene.placeQueue.clear()
                        scene.placing = actor
                        player.message("Click where you want ${actor.username} to stand.")
                    }
                    "face" -> { stopFight(actor); actor.faceTile(player.tile) }
                    "stop" -> { stopFight(actor); actor.attr[HOLD] = true; player.message("${actor.username} stopped.") }
                    "remove" -> remove(scene, actor)
                    "tier" -> applyTier(actor, rest.getOrNull(1), rest.getOrNull(2))
                    "random" -> randomize(actor, rest.getOrNull(1), rest.getOrNull(2))
                    "skin" -> rest.getOrNull(1)?.toIntOrNull()?.let { setSkin(actor, it) }
                    "look" -> setLegendaryLook(actor, rest.getOrNull(1)?.toIntOrNull() ?: -1)
                    "sex" -> setGender(actor, rest.getOrNull(1) == "female")
                    "copy" -> {
                        slots.forEach { slot -> actor.equipment[slot.id] = player.equipment[slot.id]?.let(::Item) }
                        refreshGear(actor)
                    }
                    "preset" -> {
                        val presets = GearPresets.ALL.filter { it.worn.isNotEmpty() }
                        rest.getOrNull(1)?.toIntOrNull()?.let { presets.getOrNull(it) }?.let { GearPresets.apply(actor, it); RiskSkull.refresh(actor) }
                    }
                    "overhead" -> ownOverhead(actor, rest.getOrNull(1)?.toIntOrNull() ?: -1, rest.getOrNull(2)?.toIntOrNull() ?: -1)
                    "eat" -> rest.getOrNull(1)?.toIntOrNull()?.let { if (!setEatBelow(actor, it)) player.message("Enter an HP level from 0 to ${actor.skills.getMaxLevel(Skills.CONSTITUTION)}.") }
                    "attack" -> { player.closeModalInterface(); player.queue { attackMenu(player, scene, actor) } }
                    "gear" -> { player.closeModalInterface(); player.queue { equipmentMenu(player, actor) } }
                    "search" -> {
                        val slot = slots.getOrNull(rest.getOrNull(1)?.toIntOrNull() ?: -1) ?: return
                        player.closeModalInterface()
                        player.queue { searchSlot(player, actor, slot) }
                    }
                    "unequip" -> {
                        val slot = slots.getOrNull(rest.getOrNull(1)?.toIntOrNull() ?: -1) ?: return
                        actor.equipment[slot.id] = null
                        refreshGear(actor)
                    }
                    "target" -> {
                        scene.placing = null
                        scene.placeQueue.clear()
                        scene.targeting = actor
                        player.message("Click the monster (or photo bot) ${actor.username} should attack.")
                    }
                    "god" -> setGod(actor, rest.getOrNull(1) == "on")
                    "skull" -> setSkull(actor, rest.getOrNull(1) ?: "off")
                    "keys" -> setKeys(actor, rest.getOrNull(1)?.toIntOrNull() ?: 0)
                    "follower" -> {
                        val npcId = rest.getOrNull(1)?.toIntOrNull()
                        if (npcId != null) setFollower(actor, npcId) else { player.closeModalInterface(); player.queue { followerMenu(player, actor) } }
                    }
                    "attackbot" -> botArg(scene, rest.getOrNull(1))?.takeIf { it !== actor }?.let { startAttack(player, scene, actor, it) }
                    "battlepet" -> rest.getOrNull(1)?.let { setBattlePet(actor, it) }
                    "nofollower" -> clearFollower(actor)
                    // FOTOTOOL4-2512 (owner 'per bot instellen welke spell z casten'): "spell <NAME|off>", "special" once, "specials on|off".
                    "spell" -> setSpell(actor, rest.getOrNull(1))
                    "special" -> if (!special(actor)) player.message("${actor.username}'s weapon has no special attack.")
                    "specials" -> if (rest.getOrNull(1) == "on") {
                        actor.attr[SPEC_ALWAYS] = true
                        if (!hasSpecial(actor)) player.message("${actor.username}'s weapon has no special attack; it starts when you give it one that has.")
                    } else actor.attr.remove(SPEC_ALWAYS)
                    "familiar" -> setFamiliarFights(actor, rest.getOrNull(1) != "off")
                    "poison" -> actor.poison(6)
                    "venom" -> actor.venom()
                    "cure" -> { Poison.cure(actor); Venom.cure(actor, 0, announce = false) }
                    "veng" -> {
                        // Lunar Vengeance look (lunar_spells: animation 4410, graphic 726 height 96); the next hit says "Taste vengeance!".
                        Vengeance.prime(actor)
                        actor.animate(4410)
                        actor.graphic(726, 96)
                    }
                    "say" -> {
                        val text = rest.drop(1).joinToString(" ").replace(Regex("[|<>]"), "").trim().take(80)
                        if (text.isNotEmpty()) actor.forceChat(text)
                    }
                    "rename" -> rename(player, actor, rest.drop(1).joinToString(" "))
                    // FOTOTOOL3-1912: an emote for the photo, full health, and a copy of this bot (gear, levels, look, icons) next to it.
                    "emote" -> emoteOf(rest.getOrNull(1))?.let { stopFight(actor); playEmote(actor, it) }
                    "heal" -> heal(actor)
                    "skill" -> skillOrder(player, scene, listOf(actor), rest.getOrNull(1))
                    "clone" -> cloneBot(player, scene, actor)
                }
                if (rest.getOrNull(0) in KEPT_ORDERS) keepScene(player, scene)
                pushRoster(scene)
            }
        }
    }

    /** FOTOTOOL3-1912: the emotes the panel offers (an emote tab name such as "WAVE"); emotes without their own animation are left out. */
    internal fun emoteOf(name: String?): Emote? =
        name?.let { n -> Emote.values().firstOrNull { it.name.equals(n, ignoreCase = true) } }?.takeIf { it.anim != Anims.RESET }

    private fun playEmote(actor: Client, emote: Emote) {
        actor.animate(emote.anim)
        if (emote.gfx >= 0) actor.graphic(emote.gfx)
    }

    private fun heal(actor: Client) {
        actor.setCurrentLifepoints(actor.getMaximumLifepoints())
        actor.setCurrentPrayerPoints(actor.skills.getMaxLevel(Skills.PRAYER))
        Poison.cure(actor)
        Venom.cure(actor, 0, announce = false)
    }

    /** FOTOTOOL3-1912: a second bot in exactly the same state (Save bot + Spawn saved bot in one click), on a free tile next to the first. */
    private fun cloneBot(player: Player, scene: Scene, actor: Client) {
        if (scene.remaining <= 0) {
            player.message("The scene already has $MAX_ACTORS photo bots.")
            return
        }
        val line = savedLine(player, actor)
        val copy = spawn(player, scene, 1, dress = false).firstOrNull() ?: return
        runCatching { applySaved(player, copy, line, keepPlace = false) }
        val spot = spaced(availableTiles(player).sortedBy { it.getDistance(actor.tile) }, scene.actors.filter { it !== copy }.map { it.tile } + player.tile, 1).firstOrNull()
        if (spot != null) { copy.teleportTo(spot); copy.attr[ANCHOR] = spot }
        copy.faceTile(player.tile)
        pushRoster(scene)
        player.message("${copy.username} is a copy of ${actor.username}.")
    }

    /** A bot by world index ("1234", from the roster) or by its place in the scene ("#1" = the first bot; scenarios). */
    private fun botArg(scene: Scene, arg: String?): Client? {
        if (arg == null) return null
        if (arg.startsWith("#")) return arg.drop(1).toIntOrNull()?.let { scene.actors.getOrNull(it - 1) }
        val index = arg.toIntOrNull() ?: return null
        return scene.actors.firstOrNull { it.index == index }
    }

    /** "3,5,8" from the wardrobe: the bots of this scene with those world indexes. */
    private fun botList(scene: Scene, arg: String?): List<Client> = arg.orEmpty().split(',').mapNotNull { botArg(scene, it.trim()) }.distinct()

    /** Every change from the wardrobe ends here: the roster shows it, and a ready-made scene remembers it. */
    private fun dressed(player: Player, scene: Scene, actors: List<Client>, change: (Client) -> Unit) {
        if (actors.isEmpty()) return
        actors.forEach(change)
        keepScene(player, scene)
        pushRoster(scene)
    }

    /** Other gear of the same kind: the scene's own clothes when it has them, else another kit of the bot's tier. */
    private fun mixUp(scene: Scene, actor: Client) {
        val tier = actor.attr[TIER]?.split(':')
        PhotoCrowd.wear(actor, PhotoCrowd.kitFor(PhotoCrowd.pickTier(tier?.getOrNull(0)), PhotoCrowd.pickBudget(tier?.getOrNull(1))))
        if (actor.attr[PART]?.get("do")?.startsWith("skill") == true) bareHands(actor)
        refreshGear(actor)
    }

    /** Preset titles in panel order (`hud photo bot <i> preset <n>`). */
    fun presetTitles(): List<String> = GearPresets.ALL.filter { it.worn.isNotEmpty() }.map { it.title.substringBefore(" (") }

    fun clickActor(player: Player, target: Player, attack: Boolean): Boolean {
        if (!available(player) || ownerOf(target) !== player || target !is Client || !near(player, target)) return false
        val scene = player.attr[SCENE] ?: return false
        if (target !in scene.actors) return false
        val attacker = scene.targeting
        if (attacker != null && attacker !== target && attacker in scene.actors) {
            scene.targeting = null
            startAttack(player, scene, attacker, target)
            return true
        }
        scene.placing = null
        player.closeModalInterface()
        player.fullInterruption(movement = true, interactions = true, queue = true)
        player.queue {
            if (attack) attackMenu(player, scene, target) else actorMenu(player, scene, target)
        }
        return true
    }

    fun clickTile(player: Player, tile: Tile): Boolean {
        val scene = player.attr[SCENE] ?: return false
        val actor = scene.placing ?: return false
        if (!available(player) || actor !in scene.actors || !actor.isOnline) {
            scene.placing = null
            return false
        }
        val sameMap = player.world.instanceAllocator.getMap(player.tile) === player.world.instanceAllocator.getMap(tile)
        if (!sameMap || !player.tile.isWithinRadius(tile, RANGE) || !canStand(player, tile)) {
            player.message("Choose a walkable tile in your current room.")
            return true
        }
        scene.placing = null
        stopFight(actor)
        ownOrder(actor)
        actor.teleportTo(tile)
        actor.attr[ANCHOR] = tile
        actor.attr.remove(PAUSED)
        actor.faceTile(player.tile)
        player.message("${actor.username} placed.")
        placeNext(player, scene)
        return true
    }

    /** Offers the next bot of a "Place all bots" round, skipping bots that left the scene. */
    private fun placeNext(player: Player, scene: Scene) {
        while (scene.placeQueue.isNotEmpty()) {
            val next = scene.placeQueue.removeFirst()
            if (next in scene.actors && next.isOnline) {
                scene.placing = next
                player.message("Click where ${next.username} should stand (${scene.placeQueue.size} more after this).")
                return
            }
        }
    }

    private suspend fun QueueTask.studio(player: Player, scene: Scene) {
        while (player.attr[SCENE] === scene) {
            val count = scene.actors.size
            when (options("Spawn bots ($count/$MAX_ACTORS)", "Select a bot", "Place all bots (click a tile each)", "Bring bots here",
                "All bots face me", "Stop all fights", "Remove all bots", "Close", title = "Photo Studio")) {
                1 -> spawnMenu(player, scene)
                2 -> {
                    if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.")
                    else {
                        val actors = scene.actors.toList()
                        val pick = options(*actors.map { it.username }.toTypedArray(), title = "Select a photo bot")
                        actors.getOrNull(pick - 1)?.takeIf { it in scene.actors }?.let {
                            if (actorMenu(player, scene, it)) return
                        }
                    }
                }
                3 -> {
                    if (scene.actors.isEmpty()) player.message("Spawn a photo bot first.")
                    else {
                        scene.placeQueue.clear()
                        scene.placeQueue.addAll(scene.actors)
                        placeNext(player, scene)
                        return
                    }
                }
                4 -> bring(player, scene)
                5 -> scene.actors.forEach { stopFight(it); it.faceTile(player.tile) }
                6 -> { scene.actors.forEach { stopFight(it) }; player.message("All photo bots stopped.") }
                7 -> {
                    if (options("Remove all bots", "Keep them", title = "Clear the scene?") == 1) {
                        scene.actors.toList().forEach { remove(scene, it) }
                    }
                }
                else -> return
            }
        }
    }

    private suspend fun QueueTask.spawnMenu(player: Player, scene: Scene) {
        val room = scene.remaining
        if (room == 0) {
            player.message("The scene already has $MAX_ACTORS photo bots.")
            return
        }
        val pick = options(*(1..room).map { "Spawn $it" }.toTypedArray(), title = "How many photo bots?")
        if (pick !in 1..room) return
        spawn(player, scene, pick)
    }

    /**
     * FOTOTOOL-BOTVARIATIE-1812 (owner 'bots spawnen nu altijd met max gear en er zit geen variatie in'): every new bot gets a
     * random tier kit (mix like a busy DMM world unless [tierKey]/[budgetKey] say otherwise), look, follower, overhead and keys;
     * [dress] false = a bare bot for a saved scene/bot that dresses it itself.
     */
    private fun spawn(player: Player, scene: Scene, pick: Int, tierKey: String? = null, budgetKey: String? = null, spread: Boolean = false,
        dress: Boolean = true, fixedName: String? = null, battlePet: String? = null): List<Client> {
        if (pick <= 0) {
            player.message("The scene already has $MAX_ACTORS photo bots.")
            return emptyList()
        }
        val made = mutableListOf<Client>()
        // Owner 25-12: always 2 empty tiles between two bots (and between a bot and you); what does not fit is not spawned.
        val open = availableTiles(player)
        val taken = scene.actors.map { it.tile } + player.tile
        val near = spaced(open, taken, pick)
        val positions = (if (spread) spaced(open.filter { it.isWithinRadius(player.tile, SPREAD_RADIUS) }.shuffled(), taken, pick) else near)
            .let { if (it.size < near.size) near else it }
        // A saved scene puts its bots on their own places right after this, so those may start anywhere.
        val fits = if (dress) minOf(pick, positions.size) else pick
        if (fits < pick) player.message("Only $fits more photo bot(s) fit here with 2 empty tiles between them: go to a more open place for the rest.")
        val used = player.world.players.entries.filterNotNull().map { it.username.lowercase() }.toMutableSet()
        val names = names.shuffled()
        repeat(fits) { offset ->
            val index = scene.actors.size
            if (scene.remaining <= 0) return made
            val base = fixedName?.takeIf { it.lowercase() !in used } ?: names.firstOrNull { it.lowercase() !in used } ?: "Scene Cast"
            val name = generateSequence(0) { it + 1 }.map { if (it == 0) base else "Cast ${it + index}" }
                .first { used.add(it.lowercase()) }
            val tile = positions.getOrElse(offset) { player.tile }
            val actor = Bots.create(player.world, tile, name) {
                configureActor(it, player)
                val appearance = if (index % 2 == 0) Appearance.DEFAULT else Appearance.DEFAULT_FEMALE
                it.appearance = appearance.copy(looks = appearance.looks.copyOf(), colors = appearance.colors.copyOf())
            }
            scene.add(actor)
            made += actor
            if (dress) randomize(actor, tierKey ?: "mix", budgetKey ?: "mix")
            actor.teleportTo(tile)
            actor.attr[ANCHOR] = tile
            actor.faceTile(player.tile)
            battlePet?.let { setBattlePet(actor, it) }
        }
        pushRoster(scene)
        if (dress) player.message("${made.size} photo bot(s) ready.")
        return made
    }

    /** Every tile the director could walk to within [radius] steps' reach, the nearest first (so never behind a wall or in a locked room). */
    private fun availableTiles(player: Player, radius: Int = RANGE - 2, origin: Tile = player.tile): List<Tile> {
        val map = player.world.instanceAllocator.getMap(origin)
        val seen = hashSetOf(origin)
        val queue = ArrayDeque(listOf(origin))
        while (queue.isNotEmpty()) {
            val from = queue.removeFirst()
            for (direction in Direction.NESW) {
                val to = from.step(direction)
                if (to in seen || !to.isWithinRadius(origin, radius) || player.world.instanceAllocator.getMap(to) !== map) continue
                if (player.world.chunks.get(to, createIfNeeded = false) == null || !player.world.collision.canStep(from, direction)) continue
                seen += to
                queue += to
            }
        }
        seen -= origin
        return seen.sortedWith(compareBy({ it.getDistance(origin) }, { it.x }, { it.z }))
    }

    /** [tile], or the nearest open one the director could stand on; null = nothing near it. */
    internal fun openNear(player: Player, tile: Tile, not: Tile? = null): Tile? =
        (-4..4).flatMap { x -> (-4..4).map { z -> tile.transform(x, z, 0) } }.filter { it != not && openTile(player, it) }
            .minByOrNull { (it.x - tile.x) * (it.x - tile.x) + (it.z - tile.z) * (it.z - tile.z) }

    private fun canStand(player: Player, tile: Tile): Boolean =
        player.world.chunks.get(tile, createIfNeeded = false) != null &&
            Direction.NESW.any { player.world.collision.canStep(tile, it) }

    private fun bring(player: Player, scene: Scene) = settle(player, scene, scene.actors)

    /** True when the dialog was intentionally closed so the director can click a tile. */
    private suspend fun QueueTask.actorMenu(player: Player, scene: Scene, actor: Client): Boolean {
        while (actor in scene.actors && actor.isOnline) {
            when (options("Place on a tile", "Equipment", "Overhead prayer", "Attack", "Stop", "Eat below ${actor.attr[EAT_BELOW] ?: 0} HP", "Face me", "Remove bot", "Back",
                title = actor.username)) {
                1 -> {
                    scene.placeQueue.clear()
                    scene.placing = actor
                    player.message("Click where you want ${actor.username} to stand.")
                    return true
                }
                2 -> equipmentMenu(player, actor)
                3 -> prayerMenu(actor)
                4 -> { attackMenu(player, scene, actor); return false }
                5 -> { stopFight(actor); player.message("${actor.username} stopped."); return false }
                6 -> {
                    val level = inputInt("Eat below how many Hitpoints? (0 to disable)")
                    if (level >= 0 && !setEatBelow(actor, level)) {
                        player.message("Enter an HP level from 0 to ${actor.skills.getMaxLevel(Skills.CONSTITUTION)}.")
                    }
                }
                7 -> { stopFight(actor); actor.faceTile(player.tile); return false }
                8 -> { remove(scene, actor); return false }
                else -> return false
            }
        }
        return false
    }

    private suspend fun QueueTask.attackMenu(player: Player, scene: Scene, actor: Client) {
        if (actor !in scene.actors || !near(player, actor) || !actor.isAlive()) {
            player.message("Bring this bot into your scene first.")
            return
        }
        val targets = scene.actors.filter { it !== actor && it.isOnline && it.isAlive() && near(actor, it) }
            .map { "Attack ${it.username}" to it }
        val npcs = player.world.npcs.entries.filterNotNull().asSequence()
            .filter { it.isSpawned() && it.isAlive() && !it.invisible && it.lock.canBeAttacked() && near(actor, it) && near(player, it) }
            .filter { it.owner == null || it.owner === player }
            .filter { it.def.isAttackable() && it.combatDef.lifepoints != -1 }
            .sortedWith(compareBy({ it.tile.getDistance(actor.tile) }, { it.index }))
            .take(20).map { "Attack ${it.def.name} [${it.index}]" to it }.toList()
        val choices: List<Pair<String, Pawn>> = targets + npcs
        if (choices.isEmpty()) {
            player.message("There are no attackable targets near ${actor.username}.")
            return
        }
        val pick = options(*choices.map { it.first }.toTypedArray(), title = "Who should ${actor.username} attack?")
        val target = choices.getOrNull(pick - 1)?.second ?: return
        startAttack(player, scene, actor, target)
    }

    /** The director clicked an npc while a bot waits for its target ("Attack (click)" in the panel). */
    fun clickNpc(player: Player, npc: Npc): Boolean {
        val scene = player.attr[SCENE] ?: return false
        val actor = scene.targeting ?: return false
        scene.targeting = null
        if (!available(player) || actor !in scene.actors) return false
        if (npc.owner != null && npc.owner !== player || !npc.def.isAttackable() || npc.combatDef.lifepoints == -1) {
            player.message("${actor.username} cannot attack that.")
            return true
        }
        startAttack(player, scene, actor, npc)
        return true
    }

    private fun startAttack(player: Player, scene: Scene, actor: Client, target: Pawn) {
        if (actor !in scene.actors || !near(player, actor) || !near(actor, target) || !target.isAlive() ||
            (target is Npc && !target.isSpawned()) || (target is Player && target !in scene.actors)) {
            player.message("${actor.username} is too far away from that target (bring them closer first).")
            return
        }
        if (actor.getCombatTarget() === target) return
        stopFight(actor)
        ownOrder(actor, target)
        actor.attr.remove(PAUSED)
        actor.attr.remove(HOLD)
        if (target is Player) target.attr.remove(PAUSED)
        actor.attr[ORDER] = target
        if (!Combat.canEngage(actor, target)) {
            stop(actor)
            player.message("${actor.username} cannot attack that target.")
            return
        }
        actor.attack(target)
        if (actor.getCombatTarget() !== target) {
            stop(actor)
            player.message("${actor.username} could not start that fight.")
        }
    }

    private suspend fun QueueTask.equipmentMenu(player: Player, actor: Client) {
        while (actor.isOnline) {
            val labels = listOf("Copy my equipment", "Choose a preset") + slots.map { slot ->
                val item = actor.equipment[slot.id]?.getName(actor.world.definitions) ?: "Empty"
                "${slot.name.lowercase().replaceFirstChar { it.uppercase() }}: $item"
            } + "Back"
            when (val choice = options(*labels.toTypedArray(), title = "${actor.username}'s equipment")) {
                1 -> {
                    slots.forEach { slot -> actor.equipment[slot.id] = player.equipment[slot.id]?.let(::Item) }
                    refreshGear(actor)
                }
                2 -> {
                    val presets = GearPresets.ALL.filter { it.worn.isNotEmpty() }
                    val pick = options(*presets.map { it.title.substringBefore(" (") }.toTypedArray(), title = "Equipment preset")
                    presets.getOrNull(pick - 1)?.let { GearPresets.apply(actor, it) }
                }
                else -> {
                    val slot = slots.getOrNull(choice - 3) ?: return
                    when (options("Search item by name", "Search all equipment", "Unequip", "Back", title = slot.name)) {
                        1 -> {
                            val item = searchItemInput("Search for equipment")
                            if (item >= 0) equip(player, actor, slot, item)
                        }
                        2 -> searchSlot(player, actor, slot)
                        3 -> { actor.equipment[slot.id] = null; refreshGear(actor) }
                    }
                }
            }
        }
    }

    /** FOTOTOOL2-1812/01 (owner 20-12: "de search functie vind soms dingen die verwijderd zijn uit onze server"): no removed items. */
    internal fun findable(def: ItemDef, slot: EquipmentType): Boolean =
        def.equipSlot == slot.id && def.noteTemplateId <= 0 && !RemovedItems.isUnobtainable(def)

    private suspend fun QueueTask.searchSlot(player: Player, actor: Client, slot: EquipmentType) {
        val name = inputString("Find an item for ${slot.name.lowercase()}").trim()
        if (name.length < 2) return
        val matches = actor.world.definitions.getAll(ItemDef::class.java).entries.asSequence()
            .mapNotNull { (id, value) -> (value as? ItemDef)?.let { id to it } }
            .filter { (_, def) -> findable(def, slot) && def.name.contains(name, ignoreCase = true) }
            .sortedWith(compareBy({ !it.second.name.equals(name, ignoreCase = true) }, { it.second.name }, { it.first }))
            .take(30).toList()
        if (matches.isEmpty()) {
            player.message("No equipment in that slot matches '$name'.")
            return
        }
        val pick = options(*matches.map { (id, def) -> "${def.name} [$id]" }.toTypedArray(), title = "Select equipment")
        val item = matches.getOrNull(pick - 1) ?: return
        equip(player, actor, slot, item.first)
    }

    private fun equip(player: Player, actor: Client, slot: EquipmentType, id: Int) {
        if (!actor.isOnline) return
        val def = actor.world.definitions.getNullable(ItemDef::class.java, id) ?: return
        if (def.equipSlot != slot.id) {
            player.message("${def.name} cannot be worn in that slot.")
            return
        }
        if (RemovedItems.isUnobtainable(def)) { // the client's own item search also lists removed items
            player.message("${def.name} is removed from the game.")
            return
        }
        val weapon = actor.equipment[EquipmentType.WEAPON.id]
        if (slot == EquipmentType.SHIELD && weapon?.getDef(actor.world.definitions)?.equipType == 5) {
            actor.equipment[EquipmentType.WEAPON.id] = null
        }
        if (slot == EquipmentType.WEAPON && def.equipType == 5) actor.equipment[EquipmentType.SHIELD.id] = null
        actor.equipment[slot.id] = Item(id, if (slot == EquipmentType.AMMO) 1000 else 1)
        refreshGear(actor)
    }

    internal fun refreshGear(actor: Client) {
        actor.refreshBonuses()
        actor.addBlock(UpdateBlockType.APPEARANCE)
        Autocast.onWeaponChanged(actor)
        RiskSkull.refresh(actor) // SKULLKLEUR-BOT-1812: the skull colour follows the gear at once
    }

    private suspend fun QueueTask.prayerMenu(actor: Client) {
        val index = options("Normal prayers", "Ancient Curses", "Ruinous Prayers", "Turn overhead off", "Back", title = "Overhead prayer")
        if (index == 4) {
            Prayers.deactivateAll(actor)
            AncientCurses.deactivateAllCurses(actor)
            return
        }
        val book = PrayerBook.values().getOrNull(index - 1) ?: return
        val choices = when (book) {
            PrayerBook.NORMAL -> listOf("Protect from Melee", "Protect from Missiles", "Protect from Magic", "Smite", "Retribution")
            PrayerBook.ANCIENT -> listOf("Deflect Melee", "Deflect Missiles", "Deflect Magic", "Soul Split", "Wrath")
            PrayerBook.RUINOUS -> listOf("Dampen Melee", "Dampen Ranged", "Dampen Magic", "Purge", "Wrath")
        }
        setOverhead(actor, index - 1, options(*choices.toTypedArray(), title = "Select an overhead") - 1)
    }

    /** book: 0 normal, 1 curses, 2 ruinous (-1 = all off); pick: 0..4 = protect melee/missiles/magic, smite/soul split/purge, retribution/wrath. */
    internal fun setOverhead(actor: Client, bookIndex: Int, pick: Int) {
        if (!actor.isOnline) return
        if (bookIndex < 0) {
            Prayers.deactivateAll(actor)
            AncientCurses.deactivateAllCurses(actor)
            actor.attr.remove(OVERHEAD)
            return
        }
        val book = PrayerBook.values().getOrNull(bookIndex) ?: return
        if (pick !in 0..4) return
        actor.attr[OVERHEAD] = bookIndex * 5 + pick
        AncientCurses.setPhotoBook(actor, book)
        // FOTOTOOL-BOTPRAYER-1812 (owner 'bots kunnen soms geen bepaalde prayers aandoen zoals ancient curses met name puur bots'):
        // a curse/prayer checks the Prayer level (Deflects 65-71, Soul Split 92, Wrath 89); a photo bot wears any overhead, so the
        // level is lifted to 99 only for the switch and put back at once (combat level and tier stay what they were).
        val prayerLevel = actor.skills.getMaxLevel(Skills.PRAYER)
        if (prayerLevel < 99) actor.skills.setBaseLevel(Skills.PRAYER, 99)
        actor.setCurrentPrayerPoints(99)
        try {
            activateOverhead(actor, book, pick)
        } finally {
            if (prayerLevel < 99) actor.skills.setBaseLevel(Skills.PRAYER, prayerLevel)
            actor.setCurrentPrayerPoints(prayerLevel)
        }
    }

    private fun activateOverhead(actor: Client, book: PrayerBook, pick: Int) {
        when (book) {
            PrayerBook.NORMAL -> Prayers.activate(actor, listOf(Prayer.PROTECT_FROM_MELEE, Prayer.PROTECT_FROM_MISSILES,
                Prayer.PROTECT_FROM_MAGIC, Prayer.SMITE, Prayer.RETRIBUTION)[pick])
            PrayerBook.ANCIENT -> AncientCurses.toggleCurse(actor, listOf(AncientCurse.DEFLECT_MELEE, AncientCurse.DEFLECT_MISSILES,
                AncientCurse.DEFLECT_MAGIC, AncientCurse.SOUL_SPLIT, AncientCurse.WRATH)[pick], playActivationVisual = false)
            PrayerBook.RUINOUS -> RuinousPowers.activate(actor, listOf(RuinousPrayer.DAMPEN_MELEE, RuinousPrayer.DAMPEN_RANGED,
                RuinousPrayer.DAMPEN_MAGIC, RuinousPrayer.PURGE, RuinousPrayer.WRATH)[pick], playSound = false)
        }
    }

    private fun near(first: Pawn, second: Pawn): Boolean =
        first.tile.isWithinRadius(second.tile, RANGE) &&
            first.world.instanceAllocator.getMap(first.tile) === first.world.instanceAllocator.getMap(second.tile)

    private fun stop(actor: Player) {
        actor.attr[PAUSED] = true
        actor.attr.remove(ORDER)
        actor.attr.remove(WORK)
        if (actor.isAlive()) actor.fullInterruption(movement = true, interactions = true, animations = true, queue = true)
    }

    private fun stopFight(actor: Client) {
        val opponent = actor.getCombatTarget() as? Player
        if (opponent != null && paired(actor, opponent) && opponent.getCombatTarget() === actor) stop(opponent)
        stop(actor)
    }

    internal fun remove(scene: Scene, actor: Client) {
        if (scene.placing === actor) scene.placing = null
        if (scene.targeting === actor) scene.targeting = null
        scene.placeQueue.remove(actor)
        scene.waiting.remove(actor)
        scene.resume.remove(actor)
        if (scene.lastSpeaker === actor) scene.lastSpeaker = null
        scene.waiting.values.removeAll { it === actor }
        clearFollower(actor)
        scene.actors.filter { it.getCombatTarget() === actor || it.attr[ORDER] === actor }.forEach { stop(it) }
        scene.actors.remove(actor)
        stop(actor)
        if (actor.isOnline) actor.handleLogout()
        pushRoster(scene)
    }

    private fun pushRoster(scene: Scene) {
        ClientHud.send(scene.director, "photoactors|${scene.actors.joinToString(",") { it.index.toString() }}")
        // Panel: one reset, then one short message per bot and per preset (a hud payload over ~240 chars is dropped whole).
        // Bot row: index:name:hp:maxhp:eatBelow:weapon (fields never hold ':' or '|').
        val defs = scene.director.world.definitions
        // Scene row: despawnOnDeath (1/0). Bot row: index:name:hp:maxhp:eatBelow:weapon:god:skull:keys:follower.
        // Gear row (one per worn slot): index:slot:item name.
        // FOTOSTUDIO-DMM-DRUKTE: scene row = despawnOnDeath:autoFight:roam (an older client reads only the first field).
        ClientHud.send(scene.director, "photoroster|${if (scene.despawnOnDeath) 1 else 0}:${if (scene.autoFight) 1 else 0}:${if (scene.roam) 1 else 0}:" +
            "${if (scene.teamFight) 1 else 0}:${scene.monsters.count { it.world.npcs.contains(it) }}")
        fun clean(text: String, max: Int) = text.replace(Regex("[:;|]"), " ").take(max)
        scene.actors.forEach { a ->
            val weapon = clean(a.equipment[EquipmentType.WEAPON.id]?.getName(defs) ?: "Unarmed", 34)
            val follower = a.attr[FOLLOWER]?.takeIf { a.world.npcs.contains(it) }?.let { clean(it.def.name, 26) } ?: ""
            ClientHud.send(scene.director,
                "photobot|${a.index}:${a.username}:${a.getCurrentLifepoints()}:${a.skills.getMaxLevel(Skills.CONSTITUTION)}:" +
                    "${a.attr[EAT_BELOW] ?: 0}:$weapon:${if (a.hitModifier != null && a.attr[STAGED] == null) 1 else 0}:${a.attr[SKULL] ?: "off"}:" +
                    "${a.attr[RiskSkull.ADMIN_KEYS] ?: 0}:$follower:${tierLabel(a)}:${a.combatLevel}:${a.attr[OVERHEAD] ?: -1}:" +
                    "${a.appearance.colors.getOrElse(SKIN) { 0 }}:${legendaryOf(a)}:${if (a.appearance.gender == Gender.FEMALE) 1 else 0}:" +
                    clean(RiskSkull.iconFor(a).name.lowercase(), 30) +
                    // FOTOTOOL4-2512: spell, always special, familiar (0 = none that fights, 1 = fights, 2 = only walks along).
                    ":${a.attr[SPELL]?.name ?: ""}:${if (a.attr[SPEC_ALWAYS] == true) 1 else 0}:${familiarState(a)}:${a.attr[WORK]?.skill?.key ?: ""}")
            ClientHud.send(scene.director, "photowear|${a.index}:${PhotoWardrobe.gearLine(a, slots)},${if (a.attr[CASTING] == true) 1 else 0}")
            slots.forEachIndexed { i, slot ->
                a.equipment[slot.id]?.getName(defs)?.let { ClientHud.send(scene.director, "photogear|${a.index}:$i:${clean(it, 60)}") }
            }
        }
        presetTitles().forEach { ClientHud.send(scene.director, "photopreset|" + clean(it, 60)) }
        // Owner 18-12: the bots choose from the character creator's skins (also the special ones) and the Legendary Looks (Ankou).
        runCatching { skinChoices(scene.director) }.getOrDefault(emptyList()).forEach { (index, name) -> ClientHud.send(scene.director, "photoskin|$index:${clean(name, 40)}") }
        LegendaryLooks.LOOKS.forEach { ClientHud.send(scene.director, "photolook|${it.index}:${clean(it.name, 40)}") }
        // FOTOTOOL-BOTSPRONG-1812: the client shows the new list only when it is complete (a half list made the selection jump).
        ClientHud.send(scene.director, "photoend|${scene.actors.size}")
    }

    private fun familiarState(a: Client): Int =
        a.attr[FOLLOWER]?.takeIf { a.world.npcs.contains(it) && fights(it.id) }?.let { if (a.attr[PEACEFUL_FAMILIAR] == true) 2 else 1 } ?: 0

    /** The spells for the panel's list: `photospells|NAME,NAME,...` in as few messages as fit. */
    private fun pushSpells(player: Player) {
        SPELLS.map { it.name }.chunked(10).forEachIndexed { i, part -> ClientHud.send(player, "photospells|$i|${part.joinToString(",")}") }
    }

    /** Pet or Summoning familiar behind a bot: type part of the name, pick one. */
    private suspend fun QueueTask.followerMenu(player: Player, actor: Client) {
        val kind = options("A pet", "A Summoning familiar", "No follower", "Back", title = "Follower for ${actor.username}")
        if (kind == 3) {
            clearFollower(actor)
            scenePush(player)
            return
        }
        if (kind !in 1..2) return
        val name = inputString(if (kind == 1) "Pet name (part of it)" else "Familiar name (part of it)").trim()
        if (name.length < 2) return
        val defs = player.world.definitions
        val found: List<Pair<String, Int>> = if (kind == 1) {
            Pets.allVariants().filter { it.name.contains(name, ignoreCase = true) || it.pet.contains(name, ignoreCase = true) }
                .distinctBy { it.npc }.map { it.name to it.npc }
        } else {
            SummoningPouchData.values.map { (defs.getNullable(NpcDef::class.java, it.npc)?.name ?: it.name) to it.npc }
                .filter { it.first.contains(name, ignoreCase = true) }.distinctBy { it.second }
                .map { (label, npc) -> (if (fights(npc)) "$label (fights)" else "$label (does not fight)") to npc }
        }.sortedBy { it.first }.take(20)
        if (found.isEmpty()) {
            player.message("Nothing matches '$name'.")
            return
        }
        val pick = options(*found.map { "${it.first} [${it.second}]" }.toTypedArray(), title = "Choose the follower")
        val npc = found.getOrNull(pick - 1)?.second ?: return
        if (actor.isOnline) setFollower(actor, npc)
        scenePush(player)
    }

    private fun scenePush(player: Player) {
        player.attr[SCENE]?.let { keepScene(player, it); pushRoster(it) }
    }

    // ---- DMM crowd (FOTOSTUDIO-DMM-DRUKTE) ------------------------------------------------------------------------------------

    /** Levels + a random kit of [tierKey]/[budgetKey] ("mix" or null = weighted random, like a busy DMM world). */
    internal fun applyTier(actor: Client, tierKey: String?, budgetKey: String?) {
        if (!actor.isOnline) return
        val tier = PhotoCrowd.pickTier(tierKey)
        val budget = PhotoCrowd.pickBudget(budgetKey)
        setTierLevels(actor, tier, budget.key)
        PhotoCrowd.wear(actor, PhotoCrowd.kitFor(tier, budget))
        refreshGear(actor)
    }

    private fun setTierLevels(actor: Client, tier: PhotoCrowd.Tier, budgetKey: String?) {
        PhotoCrowd.applyLevels(actor, tier)
        actor.attr[TIER] = tier.key + ":" + (PhotoCrowd.budget(budgetKey)?.key ?: "mid")
        actor.attr[EAT_BELOW] = actor.skills.getMaxLevel(Skills.CONSTITUTION) / 2
        actor.addBlock(UpdateBlockType.APPEARANCE)
    }

    private fun tierLabel(actor: Player): String {
        val t = actor.attr[TIER]?.split(':') ?: return ""
        val tier = PhotoCrowd.tier(t.getOrNull(0)) ?: return ""
        return tier.label + " " + (PhotoCrowd.budget(t.getOrNull(1))?.label ?: "")
    }

    /** One click: fill the scene to [MAX_ACTORS] mixed DMM players spread around you, random skulls, auto attack + walking on. */
    private fun crowdUp(player: Player, scene: Scene) {
        val added = scene.remaining
        if (added > 0) spawn(player, scene, added, "mix", "mix", spread = true)
        scene.autoFight = true
        scene.roam = true
        scene.despawnOnDeath = false
        scene.actors.forEach { it.attr.remove(HOLD); it.attr[ANCHOR] = it.tile }
        player.message("Busy DMM world: ${scene.actors.size} photo bots, each its own gear, look and skull, auto attack and walking on (dead bots stand up again).")
        pushRoster(scene)
    }

    // ---- variation, looks and single saved bots (owner 18-12) ---------------------------------------------------------------

    private const val SKIN = 5

    /** Every skin of the character creator: the 12 normal ones, the free special ones, the member and the unlock skins. */
    fun skinChoices(player: Player): List<Pair<Int, String>> =
        (CharacterCreator.freeSkins(player).toList() + CharacterCreator.memberSkins + CharacterCreator.unlockSkins).distinct()
            .map { it to CharacterCreator.skinName(player, it) }

    private fun legendaryOf(actor: Player): Int =
        LegendaryLooks.lookOf(actor.appearance.looks, actor.appearance.gender == Gender.FEMALE)?.index ?: -1

    private fun setLooks(actor: Player, looks: IntArray, colors: IntArray, gender: Gender) {
        val renderAnim = actor.appearance.renderAnim
        actor.appearance = Appearance(looks, colors, gender).also { it.renderAnim = renderAnim }
        actor.addBlock(UpdateBlockType.APPEARANCE)
    }

    internal fun setSkin(actor: Player, skin: Int) {
        if (skin !in skinChoices(actor).map { it.first }) return
        val colors = actor.appearance.colors.copyOf()
        if (SKIN !in colors.indices) return
        colors[SKIN] = skin
        setLooks(actor, actor.appearance.looks.copyOf(), colors, actor.appearance.gender)
    }

    /** A Legendary Look (Ankou sets) with its own skin; -1 = the bot's plain kits again. */
    fun setLegendaryLook(actor: Player, look: Int) {
        val a = actor.appearance
        val female = a.gender == Gender.FEMALE
        if (look < 0) {
            val plain = actor.attr[PLAIN_LOOKS] ?: (if (female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT).looks
            actor.attr.remove(PLAIN_LOOKS)
            if (legendaryOf(actor) >= 0) setLooks(actor, plain.copyOf(), a.colors.copyOf(), a.gender)
            return
        }
        val chosen = LegendaryLooks.LOOKS.getOrNull(look) ?: return
        if (legendaryOf(actor) < 0) actor.attr[PLAIN_LOOKS] = a.looks.copyOf()
        val colors = a.colors.copyOf()
        if (SKIN in colors.indices) colors[SKIN] = chosen.skin
        setLooks(actor, LegendaryLooks.looksFor(chosen.index, female), colors, a.gender)
    }

    internal fun setGender(actor: Player, female: Boolean) {
        if ((actor.appearance.gender == Gender.FEMALE) == female) return
        val look = legendaryOf(actor)
        val base = if (female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT
        actor.attr.remove(PLAIN_LOOKS)
        setLooks(actor, base.looks.copyOf(), actor.appearance.colors.copyOf(), if (female) Gender.FEMALE else Gender.MALE)
        if (look >= 0) setLegendaryLook(actor, look)
    }

    /** A random character-creator look: gender, clothes, colours, a skin (sometimes a special one) and now and then an Ankou set. */
    internal fun randomLook(actor: Client) {
        val a = actor.appearance
        val s = CharacterCreator.State(a.gender == Gender.FEMALE, a.looks.copyOf(), a.colors.copyOf(), false, actor.tile, actor.interfaces.displayMode)
        // photo bots wear every special skin and look, whatever the bot account owns
        val skins = CharacterCreator.freeSkins(actor).drop(12) + CharacterCreator.memberSkins + CharacterCreator.unlockSkins
        CharacterCreator.randomise(actor, s, skins, LegendaryLooks.LOOKS.indices.toList())
        actor.attr.remove(PLAIN_LOOKS)
        val look = s.legendaryLook
        s.legendaryLook = -1
        setLooks(actor, s.looks.copyOf(), s.colours.copyOf(), if (s.female) Gender.FEMALE else Gender.MALE)
        if (look >= 0) setLegendaryLook(actor, look)
    }

    /**
     * FOTOTOOL-BOTVARIATIE-1812 (owner 'elke bot andere gear andere follower andere prayer aan juiste skullkleur en meer variatie'):
     * a tier kit, a look, often a pet or familiar, often an overhead, no loot keys; the skull is the real one of the gear.
     */
    internal fun randomize(actor: Client, tierKey: String?, budgetKey: String?) {
        if (!actor.isOnline) return
        val rnd = kotlin.random.Random
        randomLook(actor)
        applyTier(actor, tierKey, budgetKey)
        setSkull(actor, "off")
        // FOTOTOOL2-1812 (owner 'random knop die geen sleutels boven hoofden doet'): random bots carry no loot keys.
        setKeys(actor, 0)
        when (rnd.nextInt(100)) {
            in 0 until 30 -> Pets.allVariants().map { it.npc }.distinct().randomOrNull(rnd)?.let { setFollower(actor, it) } ?: clearFollower(actor)
            in 30 until 50 -> SummoningPouchData.values.map { it.npc }.distinct().filter { fights(it) }.randomOrNull(rnd)?.let { setFollower(actor, it) } ?: clearFollower(actor)
            else -> clearFollower(actor)
        }
        if (rnd.nextInt(100) < 30) {
            setOverhead(actor, -1, -1)
        } else {
            val book = PhotoCrowd.weighted(arrayOf(0, 1, 2), { listOf(45, 35, 20)[it] }, rnd)
            val pick = PhotoCrowd.weighted(arrayOf(0, 1, 2, 3, 4), { listOf(30, 25, 25, 12, 8)[it] }, rnd)
            setOverhead(actor, book, pick)
        }
    }

    // ---- saving a scene (owner 05-12 'en saven van de instellingen') --------------------------------------------------------
    // One file per director and name: data/photostudio/<director>-set-<name>.txt, a line per bot, see [savedLine].
    // Positions are relative to the director, so saved bots can be loaded anywhere.
    // Until 1-1-2027 there were numbered slots: <director>-<1..5>.txt (all bots) and <director>-bot<1..10>.txt (one bot). Those stay in the list.

    internal class Saved(val key: String, val label: String, val file: java.io.File)

    internal var savesDir = java.io.File("data/photostudio")

    private val OLD_SLOT = Regex("bot\\d{1,2}|\\d")

    private fun saveOwner(username: String) = username.lowercase().replace(Regex("[^a-z0-9_]"), "_")

    /** Letters, digits, spaces, - and _; what is left is also a safe file name. */
    internal fun saveName(typed: String): String = typed.replace(Regex("[^A-Za-z0-9 _-]"), "").replace(Regex(" +"), " ").trim().take(MAX_SAVE_NAME).trim()

    /** What this director can load: the names first, then what is left of the old slots. The key has no spaces. */
    internal fun saves(username: String): List<Saved> {
        val before = saveOwner(username) + "-"
        val own = savesDir.listFiles().orEmpty().filter { it.isFile && it.name.startsWith(before) && it.name.endsWith(".txt") }
            .map { it.name.removePrefix(before).removeSuffix(".txt") to it }
        val named = own.filter { it.first.startsWith("set-") }.map { (key, file) -> Saved(key.replace(' ', '+'), key.removePrefix("set-"), file) }
        val old = own.filter { OLD_SLOT.matches(it.first) }.map { (key, file) ->
            val name = if (key.startsWith("bot")) runCatching { file.useLines { it.firstOrNull() } }.getOrNull()?.split('|')?.getOrNull(11)?.let(::saveName).orEmpty() else ""
            Saved(key, if (key.startsWith("bot")) "${name.ifEmpty { "Bot" }} (old bot slot ${key.drop(3)})" else "Old slot $key", file)
        }
        return named.sortedBy { it.label.lowercase() } + old.sortedBy { it.key.length * 100 + it.key.last().code }
    }

    /** Panel: `photosave|start`, `photosave|<key>:<name>` per saved group of bots, `photosave|end`. */
    private fun pushSaves(player: Player) {
        ClientHud.send(player, "photosave|start")
        saves(player.username).take(MAX_SAVES).forEach { ClientHud.send(player, "photosave|${it.key}:${it.label}") }
        ClientHud.send(player, "photosave|end")
    }

    private fun save(player: Player, scene: Scene, typed: String) {
        val name = saveName(typed)
        if (name.isEmpty()) {
            player.message("Give your bots a name to save them.")
            return
        }
        if (scene.actors.isEmpty()) {
            player.message("There are no photo bots to save.")
            return
        }
        val saves = saves(player.username)
        // The same name again is the same file, whatever the capitals.
        val file = saves.firstOrNull { it.key.startsWith("set-") && it.label.equals(name, ignoreCase = true) }?.file
            ?: java.io.File(savesDir, "${saveOwner(player.username)}-set-$name.txt")
        if (!file.exists() && saves.size >= MAX_SAVES) {
            player.message("You already have $MAX_SAVES saves. Delete one first.")
            return
        }
        try {
            savesDir.mkdirs()
            file.writeText(scene.actors.joinToString("\n") { savedLine(player, it) } + "\n")
            player.message("Saved ${scene.actors.size} photo bot${if (scene.actors.size == 1) "" else "s"} as $name.")
        } catch (e: java.io.IOException) {
            player.message("$name could not be saved.")
        }
        pushSaves(player)
    }

    private fun load(player: Player, scene: Scene, key: String) {
        val saved = saves(player.username).firstOrNull { it.key.equals(key, ignoreCase = true) }
        val lines = saved?.let { runCatching { it.file.readLines().filter { l -> l.isNotBlank() }.take(MAX_ACTORS) }.getOrNull() }.orEmpty()
        if (saved == null || lines.isEmpty()) {
            player.message("There is nothing saved there.")
            return
        }
        // One bot out of an old bot slot comes next to the others, as it always did.
        val single = key.startsWith("bot")
        if (!single) scene.actors.toList().forEach { remove(scene, it) }
        val loaded = spawn(player, scene, minOf(lines.size, scene.remaining), dress = false)
        loaded.forEach { it.attr.remove(TIER) }
        loaded.zip(lines).forEach { (actor, line) ->
            runCatching { applySaved(player, actor, line, keepPlace = !single) }
            line.split('|').getOrNull(11)?.takeIf { it.isNotBlank() }?.let { rename(player, actor, it, quiet = true) }
        }
        pushRoster(scene)
        player.message(if (loaded.isEmpty()) "The scene already has $MAX_ACTORS photo bots." else "${saved.label}: ${loaded.size} photo bot${if (loaded.size == 1) "" else "s"}.")
    }

    private fun forget(player: Player, key: String) {
        val saved = saves(player.username).firstOrNull { it.key.equals(key, ignoreCase = true) } ?: return
        player.message(if (saved.file.delete()) "${saved.label} is deleted." else "${saved.label} could not be deleted.")
        pushSaves(player)
    }

    /**
     * dx|dz|gear|overhead|skull|keys|eatBelow|follower|god|tier|look|name|levels (look = gender_looks_colours, levels = the 7 combat
     * skills; fields 10-12 since 18-12, an older line simply has no look, name or own levels)|spell|always special|familiar fights
     * (13-15 since 25-12).
     */
    private fun savedLine(player: Player, a: Client): String {
        val gear = slots.joinToString(",") { s -> a.equipment[s.id]?.let { "${it.id}x${it.amount}" } ?: "-" }
        val ap = a.appearance
        val look = "${if (ap.gender == Gender.FEMALE) "f" else "m"}_${ap.looks.joinToString(".")}_${ap.colors.joinToString(".")}"
        val levels = COMBAT_SKILLS.joinToString(".") { a.skills.getMaxLevel(it).toString() }
        return listOf(a.tile.x - player.tile.x, a.tile.z - player.tile.z, gear, a.attr[OVERHEAD] ?: -1, a.attr[SKULL] ?: "off",
            a.attr[RiskSkull.ADMIN_KEYS] ?: 0, a.attr[EAT_BELOW] ?: 0, a.attr[FOLLOWER]?.id ?: -1,
            if (a.hitModifier != null && a.attr[STAGED] == null) 1 else 0, a.attr[TIER] ?: "-", look, a.username.replace(Regex("[|]"), ""), levels,
            a.attr[SPELL]?.name ?: "-", if (a.attr[SPEC_ALWAYS] == true) 1 else 0, if (a.attr[PEACEFUL_FAMILIAR] == true) 0 else 1).joinToString("|")
    }

    /** FOTOTOOL2-1812 (owner 'bots kun je niet hernoemen en saven'): 1-12 letters, digits, spaces, '-' or '_', not used by anyone online. */
    internal fun cleanName(raw: String): String? {
        val name = raw.replace(Regex("[^A-Za-z0-9 _-]"), "").replace(Regex("\\s+"), " ").trim().take(12).trim()
        return name.takeIf { it.isNotEmpty() && it.any { c -> c.isLetter() } }
    }

    private fun rename(player: Player, actor: Client, raw: String, quiet: Boolean = false): Boolean {
        val name = cleanName(raw)
        if (name == null) {
            if (!quiet) player.message("Use 1-12 letters, digits or spaces for a bot name.")
            return false
        }
        if (name.equals(actor.username, ignoreCase = true)) {
            actor.username = name
            actor.addBlock(UpdateBlockType.APPEARANCE)
            return true
        }
        if (player.world.players.entries.filterNotNull().any { it !== actor && it.username.equals(name, ignoreCase = true) }) {
            if (!quiet) player.message("Someone online is already called $name.")
            return false
        }
        val old = actor.username
        actor.username = name
        actor.addBlock(UpdateBlockType.APPEARANCE)
        if (!quiet) player.message("$old is now called $name. Save bots (or Save bot) keeps the name.")
        return true
    }

    private val COMBAT_SKILLS = listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.CONSTITUTION, Skills.RANGED, Skills.MAGIC, Skills.PRAYER)

    private fun applySaved(player: Player, actor: Client, line: String, keepPlace: Boolean = true) {
        val f = line.split('|')
        f.getOrNull(10)?.split('_')?.takeIf { it.size == 3 }?.let { (g, looks, colors) ->
            runCatching {
                setLooks(actor, looks.split('.').map { it.toInt() }.toIntArray(), colors.split('.').map { it.toInt() }.toIntArray(),
                    if (g == "f") Gender.FEMALE else Gender.MALE)
            }
        }
        val gear = f[2].split(',')
        slots.forEachIndexed { i, slot ->
            val g = gear.getOrNull(i)
            actor.equipment[slot.id] = if (g == null || g == "-") null else g.split('x').let { Item(it[0].toInt(), it.getOrNull(1)?.toIntOrNull() ?: 1) }
        }
        refreshGear(actor)
        val overhead = f[3].toInt()
        if (overhead >= 0) setOverhead(actor, overhead / 5, overhead % 5) else setOverhead(actor, -1, -1)
        setSkull(actor, f[4])
        setKeys(actor, f[5].toInt())
        setEatBelow(actor, f[6].toInt())
        setFamiliarFights(actor, f.getOrNull(15) != "0")
        setFollower(actor, f[7].toInt())
        setSpell(actor, f.getOrNull(13))
        if (f.getOrNull(14) == "1") actor.attr[SPEC_ALWAYS] = true else actor.attr.remove(SPEC_ALWAYS)
        setGod(actor, f.getOrNull(8) == "1")
        f.getOrNull(9)?.split(':')?.let { t -> PhotoCrowd.tier(t.getOrNull(0))?.let { tier -> setTierLevels(actor, tier, t.getOrNull(1)) } }
        f.getOrNull(12)?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == COMBAT_SKILLS.size }?.let { levels ->
            COMBAT_SKILLS.zip(levels).forEach { (skill, level) -> actor.skills.setBaseLevel(skill, level.coerceIn(1, 99)) }
            actor.setCurrentLifepoints(actor.getMaximumLifepoints())
            actor.calculateAndSetCombatLevel()
            actor.addBlock(UpdateBlockType.APPEARANCE)
        }
        setEatBelow(actor, f[6].toInt())
        RiskSkull.refresh(actor)
        val tile = player.tile.transform(f[0].toInt(), f[1].toInt(), 0)
        if (keepPlace && player.world.instanceAllocator.getMap(tile) === player.world.instanceAllocator.getMap(player.tile) && canStand(player, tile)) {
            actor.teleportTo(tile)
        }
        actor.faceTile(player.tile)
    }
}
