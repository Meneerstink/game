package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import java.lang.ref.WeakReference

/** What a champion does not allow in his fight (OSRS Wiki "Champions' Challenge", Rules). */
enum class ChampionRule { NO_SPECIALS, ONLY_MAGIC, ONLY_RANGED, NO_MAGIC, ONLY_MELEE, NO_MELEE, ONLY_WEAPON, NO_PRAYER, NO_RANGED, NO_GEAR, NO_INVENTORY }

/**
 * The ten champions and Leon d'Cour. Levels, rules and xp: OSRS Wiki "Champions' Challenge"; rule lines: OSRS Wiki "Transcript:Larxus"; the scroll
 * texts are the ones of 2009scape (Server/content/global/activity/cchallenge), which match the OSRS scrolls.
 */
enum class Champion(
    val npc: Int,
    val scroll: Int,
    val title: String,
    val xp: Int,
    val rule: ChampionRule,
    val ruleLine: String,
    val refusal: String,
    val scrollText: List<String>,
) {
    IMP(
        Npcs.IMP_CHAMPION, Items.CHAMPIONS_SCROLL_6803, "Imp Champion", 160, ChampionRule.NO_SPECIALS,
        "you're not allowed to use any Special Attacks.", "you're not allowed to use Special Attacks in this duel.",
        listOf("How about picking on someone your own size? I'll", "see you at the Champions' Guild.", "", "Champion of Imps"),
    ),
    GOBLIN(
        Npcs.GOBLIN_CHAMPION, Items.CHAMPIONS_SCROLL_6801, "Goblin Champion", 128, ChampionRule.ONLY_MAGIC,
        "you're only allowed to use Magic attacks, no Melee or Ranged.", "you're only allowed to use Magic in this duel.",
        listOf("Fight me if you think you can human, I'll wait", "for you in the Champions' Guild.", "", "Champion of Goblins"),
    ),
    SKELETON(
        Npcs.SKELETON_CHAMPION, Items.CHAMPIONS_SCROLL_6806, "Skeleton Champion", 232, ChampionRule.ONLY_RANGED,
        "you're only allowed to use Ranged attacks, no Melee or Magic.", "you're only allowed to use Ranged in this duel.",
        listOf("I'll be waiting at the Champions' Guild to collect", "your bones.", "", "Champion of Skeletons"),
    ),
    ZOMBIE(
        Npcs.ZOMBIE_CHAMPION, Items.CHAMPIONS_SCROLL_6807, "Zombies Champion", 240, ChampionRule.NO_MAGIC,
        "you're not allowed to use any Magic attacks.", "you're not allowed to use Magic in this duel.",
        listOf("You come to Champions' Guild, you fight me, I", "squish you, I get brains!", "", "Champion of Zombies"),
    ),
    GIANT(
        Npcs.GIANT_CHAMPION, Items.CHAMPIONS_SCROLL_6800, "Giant Champion", 280, ChampionRule.ONLY_MELEE,
        "you're only allowed to use Melee attacks, no Ranged or Magic.", "you're only allowed to use Melee in this duel.",
        listOf("Get yourself to the Champions' Guild, if you dare", "to face me puny human.", "", "Champion of Giants"),
    ),
    HOBGOBLIN(
        Npcs.HOBGOBLIN_CHAMPION, Items.CHAMPIONS_SCROLL_6802, "Hobgoblin Champion", 232, ChampionRule.NO_MELEE,
        "you're not allowed to use any Melee attacks.", "you're not allowed to use Melee in this duel.",
        listOf("You won't defeat me, though you're welcome to", "try at the Champions' Guild.", "", "Champion of Hobgoblins"),
    ),
    GHOUL(
        Npcs.GHOUL_CHAMPION, Items.CHAMPIONS_SCROLL_6799, "Ghoul Champion", 400, ChampionRule.ONLY_WEAPON,
        "you're only allowed to take Weapons, no other items are allowed.", "you're only allowed to take Weapons into this duel.",
        listOf("Come and duel me at the Champions' Guild, I'll", "make sure nothing goes to waste.", "", "Champion of Ghouls"),
    ),
    EARTH_WARRIOR(
        Npcs.EARTH_WARRIOR_CHAMPION, Items.CHAMPIONS_SCROLL, "Earth Warrior Champion", 432, ChampionRule.NO_PRAYER,
        "you're not allowed to use any Prayers.", "you're not allowed to use Prayer in this duel.",
        listOf("I challenge you to a duel, come to the arena", "beneath the Champions' Guild and fight me if you", "dare.", "", "Champion of Earth Warriors"),
    ),
    JOGRE(
        Npcs.JOGRE_CHAMPION, Items.CHAMPIONS_SCROLL_6804, "Jogre Champion", 480, ChampionRule.NO_RANGED,
        "you're not allowed to use any Ranged attacks.", "you're not allowed to use Ranged in this duel.",
        listOf("You think you can defeat me? Come to the", "Champions' Guild and prove it!", "", "Champion of Jogres"),
    ),
    LESSER_DEMON(
        Npcs.LESSER_DEMON_CHAMPION, Items.CHAMPIONS_SCROLL_6805, "Lesser Demon Champion", 592, ChampionRule.NO_GEAR,
        "you're not allowed any Weapons or Armour.", "you're not allowed to take any Weapons or Armour into this duel.",
        listOf("Come to the Champions' Guild so I can banish", "you mortal!", "", "Champion of Lesser Demons"),
    ),

    /** The last fight: no scroll (OSRS never hands out 6808), open once the ten others are beaten. */
    LEON(
        Npcs.LEON_DCOUR, Items.CHAMPIONS_SCROLL_6808, "Leon d'Cour", 492, ChampionRule.NO_INVENTORY,
        "", "you're not allowed to take any items except those you're wearing into this duel.", emptyList(),
    ),
    ;

    val bit: Int get() = 1 shl ordinal

    companion object {
        /** The champions with a scroll. */
        val CHALLENGERS = values().filter { it != LEON }
        val BY_SCROLL = CHALLENGERS.associateBy { it.scroll }
        val BY_NPC = values().associateBy { it.npc }
        val ALL_CHALLENGERS = CHALLENGERS.sumOf { it.bit }
    }
}

/**
 * Champions' Challenge under the Champions' Guild (OSRS Wiki "Champions' Challenge"; donors 2009scape `cchallenge` and Void-634
 * `minigame/champions_challenge`). Our map is the 634/667 one, in which the cellar lies 8 tiles further north than in OSRS.
 *
 * A challenge is accepted with Larxus and stays open until the champion is beaten or the player climbs the arena ladder. The champion belongs to
 * the player who called him: nobody else can attack him.
 */
object ChampionsChallenge {
    /** Bits of [Champion.bit]: beaten, and beaten with the lamp still in the chest. */
    val DEFEATED = AttributeKey<Int>(persistenceKey = "champions_defeated")
    val LAMPS = AttributeKey<Int>(persistenceKey = "champions_lamps")
    val ACCEPTED = AttributeKey<Champion>()
    private val FOE = AttributeKey<WeakReference<Npc>>()
    private val LAST_REFUSAL = AttributeKey<Int>()

    const val LARXUS = Npcs.LARXUS

    /** The arena west of the statue, with the tiles between the gate and the ladder. */
    val ARENA_X = 3158..3183
    val ARENA_Z = 9757..9775
    val ARENA_ENTRY = Tile(3182, 9766)
    val CELLAR_AT_STATUE = Tile(3185, 9766)
    val CELLAR_AT_LADDER = Tile(3189, 9766)
    val CHAMPION_TILE = Tile(3170, 9766)
    const val GATE_X = 3181

    /** The banners on the north wall: one varbit per champion (locs 46960-46969, banner 46958 at 1). Order of the scroll ids, as in the cache. */
    private const val FIRST_BANNER_VARBIT = 6750
    private const val VICTORY_JINGLE = 85
    private const val REWARD_INTERFACE = 63
    private const val HITPOINTS_XP_VARP = 620
    private const val SLAYER_XP_VARP = 621
    private const val HINT_SLOT = 3
    private const val REFUSAL_DELAY = 8

    val BANNERS: Map<Champion, Int> = Champion.CHALLENGERS.sortedBy { it.scroll }.withIndex().associate { (i, c) -> c to FIRST_BANNER_VARBIT + i }

    fun defeated(player: Player): Int = player.attr[DEFEATED] ?: 0

    fun hasDefeated(player: Player, champion: Champion): Boolean = defeated(player) and champion.bit != 0

    /** The ten are beaten, so Leon d'Cour is waiting. */
    fun mayFightLeon(defeated: Int): Boolean = defeated and Champion.ALL_CHALLENGERS == Champion.ALL_CHALLENGERS

    fun inArena(tile: Tile): Boolean = tile.height == 0 && tile.x in ARENA_X && tile.z in ARENA_Z

    fun foe(player: Player): Npc? = player.attr[FOE]?.get()?.takeIf { it.isSpawned() && it.isAlive() }

    fun syncBanners(player: Player) = BANNERS.forEach { (champion, varbit) -> player.setVarbit(varbit, if (hasDefeated(player, champion)) 1 else 0) }

    // ---- rules ----

    /** Which rule the player fights under: only inside the arena with a challenge open. */
    private fun activeRule(player: Player): Champion? = player.attr[ACCEPTED]?.takeIf { inArena(player.tile) }

    /** False when [style] may not be used under [rule]. */
    fun allowsStyle(rule: ChampionRule, style: CombatClass): Boolean =
        when (rule) {
            ChampionRule.ONLY_MAGIC -> style == CombatClass.MAGIC
            ChampionRule.ONLY_RANGED -> style == CombatClass.RANGED
            ChampionRule.ONLY_MELEE -> style == CombatClass.MELEE
            ChampionRule.NO_MAGIC -> style != CombatClass.MAGIC
            ChampionRule.NO_MELEE -> style != CombatClass.MELEE
            ChampionRule.NO_RANGED -> style != CombatClass.RANGED
            else -> true
        }

    /** Asked on every attack (Combat.canAttack): the style rule of the fight. */
    fun allowsAttack(pawn: Pawn, target: Pawn, style: CombatClass): Boolean {
        if (pawn !is Player || target !is Npc) return true
        val champion = activeRule(pawn) ?: return true
        if (target.id != champion.npc || allowsStyle(champion.rule, style)) return true
        larxusReminds(pawn, champion)
        return false
    }

    /** Eating, prayers, special attacks, teleports, summoning: the line Larxus gives when it is not allowed here, else null. */
    fun refusal(player: Player, action: RestrictedAction): String? {
        if (!inCellar(player.tile)) return null
        if (action == RestrictedAction.TELEPORT) return "Larxus: There's a ladder for a reason."
        val champion = activeRule(player) ?: return null
        val refused =
            when (action) {
                RestrictedAction.PRAYER -> champion.rule == ChampionRule.NO_PRAYER
                RestrictedAction.SPECIAL_ATTACK -> champion.rule == ChampionRule.NO_SPECIALS
                RestrictedAction.SUMMON -> true
                else -> false
            }
        if (!refused) return null
        return if (action == RestrictedAction.SUMMON) "You can't use a follower in this duel." else "Larxus: I believe I mentioned ${champion.refusal}"
    }

    /** The gallery and the arena (map square 12696, only the champions' cellar is drawn there). */
    fun inCellar(tile: Tile): Boolean = tile.regionId == 12696

    /** Larxus' dialogue, at most once every [REFUSAL_DELAY] ticks: an auto-retaliating player would get it on every swing. */
    private fun larxusReminds(player: Player, champion: Champion) {
        val now = player.world.currentCycle
        if (now - (player.attr[LAST_REFUSAL] ?: Int.MIN_VALUE / 2) < REFUSAL_DELAY) return
        player.attr[LAST_REFUSAL] = now
        // The champion's next hit closes his dialogue at once, so the line also goes to the chatbox.
        player.message("Larxus: I believe I mentioned ${champion.refusal}")
        player.queue { chatNpc("I believe I mentioned ${champion.refusal}", npc = LARXUS) }
    }

    /** What Larxus says when [player] may not go down like this for [champion]; null = he may. */
    fun entryRefusal(player: Player, champion: Champion): String? {
        val bag = player.inventory.rawItems.filterNotNull().filter { it.id != champion.scroll }
        val worn = EquipmentType.values().filter { player.getEquipment(it) != null }
        val refused =
            when (champion.rule) {
                ChampionRule.ONLY_WEAPON -> bag.isNotEmpty() || worn.any { it != EquipmentType.WEAPON }
                ChampionRule.NO_INVENTORY -> bag.isNotEmpty()
                ChampionRule.NO_GEAR -> worn.any { it in GEAR } || bag.any { isGear(player, it.id) }
                else -> false
            }
        return if (refused) "I believe I mentioned ${champion.refusal}" else null
    }

    /** "Must wear no armour nor weapons": jewellery and loose ammunition are neither. */
    private val GEAR = EquipmentType.values().filterNot { it == EquipmentType.AMULET || it == EquipmentType.RING || it == EquipmentType.AMMO }.toSet()

    private fun isGear(player: Player, item: Int): Boolean {
        val slot = player.world.definitions.getNullable(ItemDef::class.java, item)?.equipSlot ?: return false
        return GEAR.any { it.id == slot }
    }

    // ---- the fight ----

    /** Through the gate with a challenge open: the champion comes when he is not there yet. */
    fun begin(player: Player) {
        val champion = player.attr[ACCEPTED] ?: return
        if (foe(player) != null) return
        if (champion.rule == ChampionRule.NO_PRAYER) {
            Prayers.deactivateAll(player)
            AncientCurses.deactivateAllCurses(player)
        }
        val npc = Npc(player, champion.npc, CHAMPION_TILE, player.world)
        npc.publicOwner = true
        npc.respawnOverride = false
        npc.attr[Combat.OWNER_ONLY_TARGET_ATTR] = true
        if (!player.world.spawn(npc)) return
        player.attr[FOE] = WeakReference(npc)
        player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_NPC, target = npc.index))
        npc.attack(player)
        watch(player, npc)
    }

    /** The champion leaves with his challenger: the ladder, a death, a logout or a teleport. */
    private fun watch(player: Player, npc: Npc) {
        player.world.queue {
            while (npc.isSpawned() && npc.isAlive()) {
                wait(2)
                if (!player.isOnline || player.isDead() || !inArena(player.tile)) {
                    leave(player)
                    if (npc.isSpawned()) npc.world.remove(npc)
                    return@queue
                }
            }
        }
    }

    /** Ends the challenge without a victory; the scroll stays the player's. */
    fun leave(player: Player) {
        player.attr.remove(ACCEPTED)
        val npc = player.attr[FOE]?.get()
        player.attr.remove(FOE)
        if (npc != null && npc.isSpawned() && npc.isAlive()) player.world.remove(npc)
        if (player.isOnline) player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
    }

    /** The champion of [npc] is beaten by his challenger. */
    fun victory(npc: Npc) {
        val champion = Champion.BY_NPC[npc.id] ?: return
        val player = npc.owner as? Player ?: return
        if (player.attr[FOE]?.get() !== npc || player.attr[ACCEPTED] != champion) return
        leave(player)
        if (hasDefeated(player, champion) || !player.isOnline) return
        val before = defeated(player)
        player.attr[DEFEATED] = before or champion.bit
        player.attr[LAMPS] = (player.attr[LAMPS] ?: 0) or champion.bit
        if (champion != Champion.LEON) player.inventory.remove(champion.scroll, amount = player.inventory.getItemCount(champion.scroll))
        player.addXp(Skills.SLAYER, champion.xp.toDouble(), modifiers = false)
        player.addXp(Skills.CONSTITUTION, champion.xp.toDouble(), modifiers = false)
        syncBanners(player)
        player.playJingle(VICTORY_JINGLE)
        showReward(player, champion)
        if (champion == Champion.LEON) {
            ChampionsRewards.giveCape(player)
            player.queue {
                chatNpc(
                    "Adventurer, you have defeated me in battle! For this, I congratulate you. Please accept my cape as a sign of your accomplishment.",
                    npc = Npcs.LEON_DCOUR,
                )
            }
        } else if (!mayFightLeon(before) && mayFightLeon(defeated(player))) {
            player.queue {
                chatNpc(
                    "You have done well brave adventurer, but I would test your mettle now. You may arrange the fight with Larxus at your leisure.",
                    npc = Npcs.LEON_DCOUR,
                )
            }
        }
    }

    private fun showReward(player: Player, champion: Champion) {
        val name = if (champion == Champion.LEON) "Leon d'Cour" else "the ${champion.title}"
        player.setComponentText(REWARD_INTERFACE, 3, "Well done, you defeated $name!")
        player.setComponentItem(interfaceId = REWARD_INTERFACE, component = 4, item = champion.scroll, amountOrZoom = 260)
        // Script 1617 of the window writes both xp lines from these two varps.
        player.setVarp(HITPOINTS_XP_VARP, champion.xp)
        player.setVarp(SLAYER_XP_VARP, champion.xp)
        player.openInterface(interfaceId = REWARD_INTERFACE, dest = gg.rsmod.plugins.api.InterfaceDestination.MAIN_SCREEN)
    }

    /** Opens the statue / trapdoor for a minute, like the donor's (100 ticks). */
    const val OPEN_TICKS = 100

    suspend fun climb(task: gg.rsmod.game.model.queue.QueueTask, player: Player, up: Boolean, to: Tile) {
        player.lock = LockState.FULL
        player.animate(if (up) 828 else 827)
        task.wait(2)
        player.moveTo(to)
        player.lock = LockState.NONE
    }
}
