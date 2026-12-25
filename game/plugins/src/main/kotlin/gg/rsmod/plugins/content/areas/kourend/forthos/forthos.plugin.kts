package gg.rsmod.plugins.content.areas.kourend.forthos

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.mechanics.hud.LootTracker
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.face
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.passDoor
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.agility.walkToTile
import gg.rsmod.plugins.content.skills.prayer.burying.BoneData

// DONOR-2312-KOUREND-MONSTERS: the Forthos Dungeon and Sarachnis. Rules: OSRS Wiki 23-12-2026; places: the OSRS map and Zenyte.

val UNDEAD_DRUID = 15431
val TEMPLE_SPIDER = 15430

// ------------------------------------------------------------------------------------------------------------------ monsters

// Next to a player the druid also swings; its spell is a wave of wind (which spell OSRS shows is not on the Wiki or in the cache).
NpcAttacks.register(
    NpcAttacks.Row(
        id = UNDEAD_DRUID, name = "Undead Druid", combatDef = "forthos_undead_druid", attackRange = 7,
        attacks =
            listOf(
                NpcAttacks.Attack(id = "melee", anim = 18139, hits = listOf(NpcAttacks.HitDef("crush", "crush", max = 110))),
                NpcAttacks.Attack(
                    id = "magic", range = 7, anim = 18139,
                    gfx = listOf(NpcAttacks.Gfx(id = 3116, height = 96)), sounds = listOf(NpcAttacks.Sound(222)),
                    projectiles = listOf(NpcAttacks.Proj(id = 3117, defHeight = 43, defEndHeight = 31, defDelay = 51, defCurve = 16, timeOffset = -5, multiplier = 10)),
                    impactGfx = listOf(NpcAttacks.Gfx(id = 3118, height = 96)), impactSounds = listOf(NpcAttacks.Sound(223)),
                    hits = listOf(NpcAttacks.HitDef("magic", "magic", max = 220)),
                ),
            ),
    ),
)
NpcCombatAudio.alias(TEMPLE_SPIDER, 59)
NpcCombatAudio.alias(Sarachnis.SARACHNIS, 59)
NpcCombatAudio.alias(Sarachnis.MELEE_SPAWN, 59)
NpcCombatAudio.alias(Sarachnis.MAGIC_SPAWN, 59)

ElementalWeakness.idOverrides[UNDEAD_DRUID] = ElementalWeakness.Weakness(ElementalWeakness.Element.FIRE, 50)
ElementalWeakness.idOverrides[Sarachnis.SARACHNIS] = ElementalWeakness.Weakness(ElementalWeakness.Element.FIRE, 40)

set_combat_def(Sarachnis.SARACHNIS) {
    configs {
        attackSpeed = 4
        respawnDelay = Sarachnis.RESPAWN
        attackStyle = StyleType.CRUSH
        poisonImmune = true
        venomImmune = true
    }
    aggro {
        radius = 8
        alwaysAggro()
    }
    stats {
        hitpoints = 4_000
        attack = 200
        strength = 240
        defence = 150
        magic = 150
        ranged = 300
    }
    bonuses {
        attackStab = 30
        attackSlash = 30
        attackCrush = 30
        attackRanged = 15
        rangedStrengthBonus = 15
        defenceStab = 60
        defenceSlash = 40
        defenceCrush = 10
        defenceMagic = 150
        defenceRanged = 300
    }
    anims {
        attack = Sarachnis.MELEE
        death = Sarachnis.DEATH
    }
    slayer {
        assignment = SlayerAssignment.SPIDER
        level = 1
        experience = 430.0
    }
}

/** Her two kinds of spawn, 30 hitpoints each. */
fun spawnDef(id: Int, speed: Int, atk: Int, str: Int, def: Int, mage: Int, atkBonus: Int, crush: Int, magicDef: Int, rangedDef: Int, xp: Double, with: StyleType) =
    set_combat_def(id) {
        configs {
            attackSpeed = speed
            respawnDelay = 0
            attackStyle = with
        }
        aggro {
            radius = 16
            alwaysAggro()
        }
        stats {
            hitpoints = 300
            attack = atk
            strength = str
            defence = def
            magic = mage
        }
        bonuses {
            attackStab = atkBonus
            attackSlash = atkBonus
            attackCrush = atkBonus
            defenceStab = 50
            defenceSlash = 50
            defenceCrush = crush
            defenceMagic = magicDef
            defenceRanged = rangedDef
        }
        anims {
            attack = 16191
            block = 16192
            death = 16193
        }
        slayer {
            assignment = SlayerAssignment.SPIDER
            level = 1
            experience = xp
        }
    }
spawnDef(Sarachnis.MELEE_SPAWN, 3, 150, 120, 50, 1, 50, 20, -10, 150, 30.7, StyleType.CRUSH)
spawnDef(Sarachnis.MAGIC_SPAWN, 4, 10, 10, 50, 100, 0, 50, 150, 0, 30.0, StyleType.MAGIC)

NpcAttacks.register(
    NpcAttacks.Row(
        id = Sarachnis.MELEE_SPAWN, name = "Spawn of Sarachnis", combatDef = "sarachnis_spawn_melee",
        attacks = listOf(NpcAttacks.Attack(id = "melee", anim = 16191, hits = listOf(NpcAttacks.HitDef("crush", "crush", max = 130)))),
    ),
)
NpcAttacks.register(
    NpcAttacks.Row(
        id = Sarachnis.MAGIC_SPAWN, name = "Spawn of Sarachnis", combatDef = "sarachnis_spawn_magic", attackRange = 7,
        attacks =
            listOf(
                NpcAttacks.Attack(
                    id = "magic", range = 7, anim = 16191,
                    projectiles = listOf(NpcAttacks.Proj(id = 3604, defHeight = 20, defEndHeight = 20, defDelay = 25, defCurve = 15, timeOffset = 35, multiplier = 5)),
                    hits = listOf(NpcAttacks.HitDef("magic", "magic", max = 110)),
                ),
            ),
    ),
)

on_npc_combat(npc = Sarachnis.SARACHNIS) { npc.queue { Sarachnis.handleSpecialCombat(this) } }
on_npc_spawn(Sarachnis.SARACHNIS) { Sarachnis.reset(npc) }
on_npc_pre_death(Sarachnis.SARACHNIS) { Sarachnis.died(npc) }

DropTableFactory.register(ForthosDrops.sarachnis, Sarachnis.SARACHNIS)
on_npc_death(Sarachnis.SARACHNIS) {
    val killer = npc.killer() ?: return@on_npc_death
    val items = DropTableFactory.getDrop(killer, npc.id, rate = DropTableFactory.killRate(killer, npcId = npc.id)) ?: return@on_npc_death
    DropTableFactory.giveDrop(world, killer, npc.id, npc.getCentreTile(), items)
}

spawn_npc(npc = Sarachnis.SARACHNIS, x = Sarachnis.HOME.x, z = Sarachnis.HOME.z, walkRadius = 5)

// Only the spiders' den and the crypt of Sarachnis are multicombat.
for (x in 1824..1847 step 8) for (z in 9944..9967 step 8) set_multi_combat_chunk(Tile(x, z).chunkCoords.hashCode())
for (x in 1824..1855 step 8) for (z in 9888..9911 step 8) set_multi_combat_chunk(Tile(x, z).chunkCoords.hashCode())

// ------------------------------------------------------------------------------------------------------------- in and out

val CLIMB_UP = 828
val CLIMB_DOWN = 827

fun Plugin.climb(anim: Int, to: Tile) =
    obstacle {
        if (anim != -1) player.animate(anim)
        wait(2)
        player.moveTo(to)
    }

shortcut(70531, "climb-down") { climb(CLIMB_DOWN, Tile(1830, 9973, 0)) }
shortcut(71978, "climb-up") { climb(CLIMB_UP, Tile(1702, 3575, 0)) }
shortcut(70532, "climb-down") { climb(-1, Tile(1800, 9968, 0)) }
shortcut(71979, "climb-up") { climb(-1, Tile(1670, 3569, 0)) }

shortcut(71965, "jump-over") {
    if (!player.hasAgility(75, "You need an Agility level of 75 to jump over this.")) return@shortcut
    val north = player.tile.z <= 9945
    obstacle {
        walkToTile(player, Tile(1820, if (north) 9945 else 9947, 0))
        val direction = if (north) Direction.NORTH else Direction.SOUTH
        face(player, direction)
        wait(1)
        player.animate(3067)
        exactMove(player, Tile(1820, if (north) 9947 else 9945, 0), delay = 45, direction = direction)
    }
}

// ------------------------------------------------------------------------------------------------------------------------ doors

val GRUBBY_DOOR = 71966
val WEST_TEMPLE_DOOR = 71967
val EAST_TEMPLE_DOOR = 71968
val DOOR = 71969

shortcut(GRUBBY_DOOR, "pick-lock") {
    if (player.skills.getCurrentLevel(Skills.THIEVING) < 57) {
        player.message("You need a Thieving level of 57 to pick this lock.")
        return@shortcut
    }
    player.filterableMessage("You attempt to picklock the door..")
    obstacle { door ->
        player.animate(881)
        wait(2)
        if (world.random(255) > 100 + player.skills.getCurrentLevel(Skills.THIEVING)) {
            player.filterableMessage("You fail to open it!")
            return@obstacle
        }
        player.filterableMessage("The door opens!")
        if (passDoor(player, door, door.id)) player.addXp(Skills.THIEVING, 10.0)
    }
}
shortcut(DOOR, "open") { obstacle { door -> passDoor(player, door, door.id) } }
shortcut(WEST_TEMPLE_DOOR, "open") { player.message("You don't have a key which can open this door.") }
// From the ladder it opens and falls shut; back needs the key.
shortcut(EAST_TEMPLE_DOOR, "open") {
    if (player.tile.x > 1824) {
        player.message("You don't have a key which can open this door.")
        return@shortcut
    }
    obstacle { door -> if (passDoor(player, door, door.id)) player.message("The door slams shut and locks behind you.") }
}

shortcut(71986, "pray-at") { player.message("The altar is broken; nobody hears your prayer.") }

// --------------------------------------------------------------------------------------------------------- the crypt of Sarachnis

val THICK_WEB = 71977

fun peek(player: Player) {
    var inside = 0
    player.world.players.forEach { if (Sarachnis.inCrypt(it.tile)) inside++ }
    player.message("You listen and hear $inside adventurer${if (inside == 1) "" else "s"} inside the crypt.")
}
on_obj_option(72006, "peek") { peek(player) }

/** In when he stands north of the web, out when he stands in the crypt. */
fun Plugin.walkThrough(enter: Boolean) {
    val x = player.tile.x.coerceIn(1841, 1842)
    player.queue {
        player.moveTo(Tile(x, if (enter) 9911 else 9912, 0))
        if (enter) player.filterableMessage("You enter deeper into the ancient burial crypt.")
    }
}

/** The price from his inventory, or else from his bank. */
fun pay(player: Player): Boolean {
    val from = listOf(player.inventory, player.bank).firstOrNull { it.getItemCount(Items.COINS_995) >= Sarachnis.PRICE } ?: return false
    return from.remove(Items.COINS_995, Sarachnis.PRICE, assureFullRemoval = true).hasSucceeded()
}

fun Plugin.throughWeb(ask: Boolean) {
    if (Sarachnis.session(player) != null) {
        Sarachnis.leave(player)
        return
    }
    if (player.tile.z <= 9911) {
        walkThrough(enter = false)
        return
    }
    if (!ask) {
        walkThrough(enter = true)
        return
    }
    player.queue {
        when (options("Enter the crypt.", "Enter a crypt of your own (25,000 coins).", "Stay here.", title = "Enter the crypt of Sarachnis?")) {
            1 -> walkThrough(enter = true)
            2 -> {
                if (listOf(player.inventory, player.bank).none { it.getItemCount(Items.COINS_995) >= Sarachnis.PRICE }) {
                    messageBox("You need 25,000 coins in your inventory or bank for a crypt of your own.")
                } else if (!Sarachnis.enter(player)) {
                    messageBox("There is no crypt free at the moment. Please try again later.")
                } else {
                    pay(player)
                    player.filterableMessage("You enter deeper into the ancient burial crypt.")
                }
            }
        }
    }
}
shortcut(THICK_WEB, "enter-crypt") { throughWeb(ask = true) }
shortcut(THICK_WEB, "quick-enter") { throughWeb(ask = false) }

// ------------------------------------------------------------------------------------------------- the red dragons and their keys

val RED_DRAGONS = listOf(1812 to 9933, 1815 to 9937, 1816 to 9927, 1821 to 9929, 1822 to 9937, 1823 to 9933)
val BABY_RED_DRAGONS = listOf(1811 to 9937, 1818 to 9931, 1827 to 9930, 1827 to 9937, 1828 to 9928)
RED_DRAGONS.forEach { (x, z) -> spawn_npc(npc = Npcs.RED_DRAGON, x = x, z = z, walkRadius = 4) }
BABY_RED_DRAGONS.forEach { (x, z) -> spawn_npc(npc = Npcs.BABY_RED_DRAGON, x = x, z = z, walkRadius = 4) }

on_npc_killed { killer, npc ->
    val rate =
        when (npc.id) {
            Npcs.RED_DRAGON -> GrubbyChest.DRAGON_KEY
            Npcs.BABY_RED_DRAGON -> GrubbyChest.BABY_KEY
            else -> 0
        }
    if (rate > 0 && npc.tile.regionId == 7323 && world.random(rate - 1) == 0) {
        DropTableFactory.giveDrop(world, killer, npc.id, npc.tile, mutableListOf(Item(KourendItems.GRUBBY_KEY)))
    }
}

// --------------------------------------------------------------------------------------------------------------- the Grubby Chest

spawn_obj(obj = GrubbyChest.CLOSED, x = GrubbyChest.TILE.x, z = GrubbyChest.TILE.z, type = 10, rot = 1)

fun openChest(player: Player) {
    val chest = player.getInteractingGameObj()
    player.queue {
        if (!player.inventory.contains(KourendItems.GRUBBY_KEY)) {
            player.message("The chest is locked.")
            return@queue
        }
        if (player.inventory.freeSlotCount < GrubbyChest.SPACES) {
            messageBox("You have fewer than ${GrubbyChest.SPACES} free spaces. What does not fit falls to the ground.")
            if (options("Open the chest.", "Leave it closed.") != 1) return@queue
        }
        if (!player.inventory.remove(KourendItems.GRUBBY_KEY, 1).hasSucceeded()) return@queue
        player.animate(536)
        player.attr[GrubbyChest.OPENED] = (player.attr[GrubbyChest.OPENED] ?: 0) + 1
        val loot = GrubbyChest.roll { bound -> player.world.random(bound - 1) }
        loot.forEach { item ->
            val added = player.inventory.add(item.id, item.amount)
            if (added.completed < item.amount) player.world.spawn(GroundItem(item.id, item.amount - added.completed, player.tile, player))
        }
        CollectionLog.record(player, GrubbyChest.KEY, loot.map { it.id to it.amount })
        LootTracker.event(player, "Grubby Chest", loot)
        player.filterableMessage("You unlock the chest with your key.")
        if (chest.id == GrubbyChest.CLOSED && player.world.isSpawned(chest)) {
            player.world.spawnTemporaryObject(DynamicObject(GrubbyChest.OPEN, chest.type, chest.rot, chest.tile), 3)
        }
    }
}
on_obj_option(GrubbyChest.CLOSED, "open") { openChest(player) }
on_item_on_obj(GrubbyChest.CLOSED, KourendItems.GRUBBY_KEY) { openChest(player) }
on_obj_option(GrubbyChest.CLOSED, "check") {
    val times = player.attr[GrubbyChest.OPENED] ?: 0
    player.message("You have opened the Grubby Chest $times time${if (times == 1) "" else "s"}.")
}

// ------------------------------------------------------------------------------------------------ the altar and the bone burner

// The story of the Shaeded Beast (temple coin, faith, temple key) is not in this game: its altar is whole and the way to the burner open.
val SUN_ALTAR = 72404
val LEVER = 72407
val RELIEF = 72408
val PASSAGE = 72409
val BURNER = 71974
spawn_obj(obj = SUN_ALTAR, x = 1802, z = 9950, type = 10, rot = 1)
spawn_obj(obj = LEVER, x = 1808, z = 9948, type = 10, rot = 0)
spawn_obj(obj = RELIEF, x = 1809, z = 9959, type = 10, rot = 2)
spawn_obj(obj = PASSAGE, x = 1810, z = 9955, type = 0, rot = 3)

shortcut(RELIEF, "travel") { player.moveTo(Tile(1810, 9954, 0)) }
shortcut(PASSAGE, "travel") { player.moveTo(Tile(1810, 9960, 0)) }
on_obj_option(RELIEF, "inspect") { player.message("A stone relief depicting Ralos. The stone depicting Ranul has sunk into the ground.") }
on_obj_option(BURNER, "check-faith") { player.message("The shrine is hot to the touch. Bones offered here give three times their Prayer experience.") }

/** Three times the experience of burying, one bone after another. */
fun offer(player: Player, bone: Int) {
    val xp = BoneData.boneDefinitions.getValue(bone).experience * 3
    val burner = player.getInteractingGameObj().tile
    player.queue {
        while (player.inventory.contains(bone) && player.tile.isWithinRadius(burner, 2)) {
            player.animate(896)
            player.world.spawn(TileGraphic(tile = burner, id = 624, height = 0))
            if (!player.inventory.remove(bone, 1).hasSucceeded()) break
            player.addXp(Skills.PRAYER, xp, checkBrawlingGloves = true)
            player.filterableMessage("You offer the bones to the shrine.")
            wait(3)
        }
    }
}
BoneData.values.forEach { data -> on_item_on_obj(BURNER, data.bone) { offer(player, data.bone) } }
