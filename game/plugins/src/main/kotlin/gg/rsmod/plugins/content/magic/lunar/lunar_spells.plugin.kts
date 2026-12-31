package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.attr.DISRUPTION_SHIELD_ATTR
import gg.rsmod.game.model.attr.MAGIC_IMBUE_ATTR
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.model.attr.POISON_TICKS_LEFT_ATTR
import gg.rsmod.game.model.timer.POISON_TIMER
import gg.rsmod.plugins.content.skills.summoning.FAMILIAR_LIFETIME_TIMER
import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.mechanics.aid.AcceptAid
import gg.rsmod.plugins.content.mechanics.aid.DeadmanAidRules
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.MagicSpells.on_magic_spell_button
import gg.rsmod.plugins.content.magic.SpellMetadata
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.magic.SpellbookSwap
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.content.mechanics.combatresponse.Vengeance
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.skills.runecrafting.PouchRepair
import gg.rsmod.plugins.content.skills.summoning.Familiar
import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData
import gg.rsmod.plugins.content.skills.farming.LunarFarming
import gg.rsmod.plugins.content.skills.farming.data.CompostBin
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.plugins.content.magic.MonsterInformation

/**
 * Lunar spellbook (interface 430).
 *
 * Levels and runes come from the production cache (SpellbookData, decoded from the interface
 * component hooks). Animations, graphics, sounds and mechanics are sourced from the 2009scape
 * LunarListeners/HealSpell/VengeanceSpell/MagicImbueSpell handlers (same-era ids) and the 2011
 * RuneScape Wiki for experience values.
 *
 * Not implemented here: Borrowed Power and Tune Bane Ore (see below Repair Rune Pouch).
 * Fertile Soil and Cure Plant (cast on a patch) are at the bottom (N72 deel C, LunarFarming).
 */

/** Group teleports (Tele Group X) ask each nearby player before moving them. */
private val GROUP_TELEPORTS =
    mapOf(
        "Tele Group Moonclan" to Triple(Tile(2111, 3916, 0), 67.0, "Moonclan Island"),
        "Tele Group Waterbirth" to Triple(Tile(2527, 3739, 0), 72.0, "Waterbirth Island"),
        "Tele Group Barbarian" to Triple(Tile(2544, 3572, 0), 77.0, "the Barbarian Outpost"),
        "Tele Group Khazard" to Triple(Tile(2656, 3157, 0), 81.0, "Port Khazard"),
        "Tele Group Fishing Guild" to Triple(Tile(2611, 3393, 0), 90.0, "the Fishing Guild"),
        "Tele Group Catherby" to Triple(Tile(2804, 3433, 0), 93.0, "Catherby"),
        "Tele Group Ice Plateau" to Triple(Tile(2972, 3873, 0), 99.0, "the Ice Plateau"),
        "Tele Group Trollheim" to Triple(Tile(2831, 3677, 0), 102.0, "Trollheim"),
    )

GROUP_TELEPORTS.forEach { (name, data) ->
    on_magic_spell_button(name) { metadata ->
        val (tile, xp, place) = data
        // DMM-OSRS-GELIJK 19 (OSRS Wiki Deadman Mode): no Tele Group in single-way combat areas.
        if (!DeadmanAidRules.teleGroupAllowed(player)) {
            return@on_magic_spell_button
        }
        if (!MagicSpells.canCast(player, metadata.lvl, metadata.runes)) {
            return@on_magic_spell_button
        }
        // Deadman PvP guards plan (2026-09-16): two-arg canTeleport - a skulled caster's or
        // accepting player's 7-second countdown completes their own teleport automatically.
        player.canTeleport(TeleportType.LUNAR) {
            MagicSpells.removeRunes(player, metadata.runes, metadata.sprite)
            player.addXp(Skills.MAGIC, xp, checkBrawlingGloves = true)
            // QUEUE-PLAYER-SHADOW (28-11): inside other.queue { } a bare 'player' is QueueTask.player = the queue owner (other).
            val caster = player
            nearbyPlayers(player, radius = 1).filter { AcceptAid.accepts(it) && DeadmanAidRules.inMulti(it) }.forEach { other ->
                other.queue {
                    other.message("${caster.username} is attempting to teleport you to $place.")
                    if (options("Accept the teleport.", "Decline.", title = "${caster.username} wishes to teleport you to $place.") == 1) {
                        if (!DeadmanAidRules.inMulti(other)) {
                            other.message(DeadmanAidRules.SINGLE_WAY)
                            return@queue
                        }
                        other.canTeleport(TeleportType.LUNAR) {
                            other.teleport(tile, TeleportType.LUNAR)
                        }
                    }
                }
            }
            player.teleport(tile, TeleportType.LUNAR)
        }
    }
}

/** Players (other than [player]) standing within [radius] tiles (World.playersAround). */
fun nearbyPlayers(
    player: Player,
    radius: Int,
): List<Player> = world.playersAround(player.tile, radius, exclude = player)

/**
 * Common preflight: shared Lunar delay ([LunarCastDelay], LUNAR-SPAM-1812), level + runes, then consume runes and award [xp].
 * Returns false when refused. [repeatCast] = a later cast of the same auto-repeating batch (it waits its own ticks).
 */
fun Player.castLunar(
    metadata: SpellMetadata,
    xp: Double,
    animation: Int,
    graphic: Int,
    height: Int = 0,
    sound: Int = -1,
    repeatCast: Boolean = false,
): Boolean {
    if (!repeatCast && LunarCastDelay.busy(this)) {
        return false
    }
    if (!MagicSpells.canCast(this, metadata.lvl, metadata.runes, spellId = metadata.sprite)) {
        return false
    }
    LunarCastDelay.start(this, metadata.name)
    MagicSpells.removeRunes(this, metadata.runes, metadata.sprite)
    if (animation > -1) animate(animation)
    if (graphic > -1) graphic(graphic, height)
    if (sound > -1) playSound(sound)
    addXp(Skills.MAGIC, xp, checkBrawlingGloves = true)
    return true
}

fun spell(data: SpellbookData): SpellMetadata {
    if (!MagicSpells.isLoaded()) MagicSpells.loadSpellRequirements()
    return MagicSpells.getMetadata(data.uniqueId)!!
}

/*
 * Vengeance family.
 */
on_magic_spell_button("Vengeance") { metadata ->
    if (player.skills.getMaxLevel(Skills.DEFENCE) < 40) {
        player.message("You need a Defence level of 40 to cast this spell.")
        return@on_magic_spell_button
    }
    if (Vengeance.isOnCooldown(player)) {
        player.message("You can only cast vengeance spells every 30 seconds.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 112.0, animation = 4410, graphic = 726, height = 96, sound = Sfx.LUNAR_VENGENCE)) {
        Vengeance.activate(player)
    }
}

on_spell_on_player(430, SpellbookData.VENGEANCE_OTHER.component) {
    val target = player.getInteractingPlayer()
    val metadata = spell(SpellbookData.VENGEANCE_OTHER)
    if (!AcceptAid.check(player, target)) return@on_spell_on_player
    // Void VengeanceOther: a target that is already venged is refused; the 30-second delay is the caster's (Vengeance.activateOn).
    if (Vengeance.isActive(target)) {
        player.message("This player already has vengeance cast.")
        return@on_spell_on_player
    }
    if (Vengeance.isOnCooldown(player)) {
        player.message("You can only cast vengeance spells every 30 seconds.")
        return@on_spell_on_player
    }
    if (player.castLunar(metadata, xp = 108.0, animation = 4411, graphic = -1, sound = Sfx.LUNAR_VENGENCE)) {
        target.graphic(725, 96)
        Vengeance.activateOn(player, target)
        target.message("${player.username} has cast vengeance on you.")
    }
}

on_magic_spell_button("Vengeance Group") { metadata ->
    if (player.skills.getMaxLevel(Skills.DEFENCE) < 40) {
        player.message("You need a Defence level of 40 to cast this spell.")
        return@on_magic_spell_button
    }
    // ROOT_CAUSES #111: "Vengeance spells may only be cast every 30 seconds by the same caster" (OSRS Wiki "Vengeance Other"). The
    // group cast never checked the caster's delay (it could be recast every tick) and put the delay on every player it reached.
    if (Vengeance.isOnCooldown(player)) {
        player.message("You can only cast vengeance spells every 30 seconds.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 120.0, animation = 4410, graphic = 726, height = 96, sound = Sfx.LUNAR_VENGENCE)) {
        (nearbyPlayers(player, radius = 1).filter(AcceptAid::accepts) + player).forEach { p ->
            if (!Vengeance.isActive(p)) {
                Vengeance.prime(p)
                p.graphic(725, 96)
                if (p !== player) p.message("${player.username} has cast vengeance on you.")
            }
        }
        player.timers[gg.rsmod.game.model.timer.VENGEANCE_COOLDOWN] = Vengeance.COOLDOWN_TICKS
    }
}

/*
 * Cures.
 */
/**
 * Lunar cures. OSRS Wiki "Venom" (owner 2026-09-19): "casting the Cure Me on the Lunar Spellbook ... [is an] additional option to
 * reduce venom to poison" - venom is reduced to poison at the same damage (a second cast cures that poison); plain poison is cured.
 */
fun curePoison(p: Player): Boolean {
    if (Venom.downgradeToPoison(p)) return true
    return Poison.cure(p)
}

fun afflicted(p: Player): Boolean = p.attr.has(POISON_TICKS_LEFT_ATTR) || p.attr.has(gg.rsmod.game.model.attr.VENOM_TICKS_ELAPSED_ATTR)

on_magic_spell_button("Cure Me") { metadata ->
    if (!afflicted(player)) {
        player.message("You are not poisoned.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 69.0, animation = 4411, graphic = 742, height = 90, sound = Sfx.LUNAR_CURE)) {
        val wasVenom = player.attr.has(gg.rsmod.game.model.attr.VENOM_TICKS_ELAPSED_ATTR)
        curePoison(player)
        if (!wasVenom) player.message("You have been cured of poison.")
    }
}

on_spell_on_player(430, SpellbookData.CURE_OTHER.component) {
    val target = player.getInteractingPlayer()
    val metadata = spell(SpellbookData.CURE_OTHER)
    if (!AcceptAid.check(player, target)) return@on_spell_on_player
    if (!afflicted(target)) {
        player.message("This player is not poisoned.")
        return@on_spell_on_player
    }
    if (player.castLunar(metadata, xp = 65.0, animation = 4411, graphic = -1, sound = Sfx.LUNAR_CURE_OTHER)) {
        target.graphic(736, 130)
        curePoison(target)
        target.message("${player.username} has cured you of poison.")
    }
}

on_magic_spell_button("Cure Group") { metadata ->
    if (player.castLunar(metadata, xp = 74.0, animation = 4409, graphic = 744, height = 130, sound = Sfx.LUNAR_CURE_GROUP)) {
        (nearbyPlayers(player, radius = 1).filter(AcceptAid::accepts) + player).forEach { p ->
            if (curePoison(p)) {
                p.graphic(744, 130)
                p.message(if (p === player) "You have been cured of poison." else "${player.username} has cured you of poison.")
            }
        }
    }
}

/*
 * Healing / energy transfer.
 */
on_spell_on_player(430, SpellbookData.HEAL_OTHER.component) {
    val target = player.getInteractingPlayer()
    val metadata = spell(SpellbookData.HEAL_OTHER)
    if (!AcceptAid.check(player, target)) return@on_spell_on_player
    val transfer = (player.getCurrentLifepoints() * 0.75).toInt()
    if (player.getCurrentLifepoints() <= 1 || transfer <= 0) {
        player.message("You don't have enough life points to cast this spell.")
        return@on_spell_on_player
    }
    if (target.getCurrentLifepoints() >= target.getMaximumLifepoints()) {
        player.message("This player already has full life points.")
        return@on_spell_on_player
    }
    if (player.castLunar(metadata, xp = 101.0, animation = 4411, graphic = 738, height = 90, sound = Sfx.LUNAR_HEAL_OTHER)) {
        val healed = minOf(transfer, target.getMaximumLifepoints() - target.getCurrentLifepoints())
        player.hit(damage = healed, type = HitType.REGULAR_HIT)
        target.heal(healed)
        target.graphic(734, 90)
        target.message("${player.username} has transferred some of their life points to you.")
    }
}

on_magic_spell_button("Heal Group") { metadata ->
    val others = nearbyPlayers(player, radius = 1).filter { AcceptAid.accepts(it) && it.getCurrentLifepoints() < it.getMaximumLifepoints() }
    if (others.isEmpty()) {
        player.message("There is nobody nearby who needs healing.")
        return@on_magic_spell_button
    }
    val pool = (player.getCurrentLifepoints() * 0.75).toInt()
    if (player.getCurrentLifepoints() <= 1 || pool <= 0) {
        player.message("You don't have enough life points to cast this spell.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 124.0, animation = 1979, graphic = 734, height = 90, sound = Sfx.LUNAR_HEAL_GROUP)) {
        val share = pool / others.size
        var given = 0
        others.forEach { p ->
            val healed = minOf(share, p.getMaximumLifepoints() - p.getCurrentLifepoints())
            p.heal(healed)
            p.graphic(734, 90)
            p.message("${player.username} has transferred some of their life points to you.")
            given += healed
        }
        player.hit(damage = given, type = HitType.REGULAR_HIT)
    }
}

on_spell_on_player(430, SpellbookData.ENERGY_TRANSFER.component) {
    val target = player.getInteractingPlayer()
    val metadata = spell(SpellbookData.ENERGY_TRANSFER)
    if (!AcceptAid.check(player, target)) return@on_spell_on_player
    // DMM-OSRS-GELIJK 19 (OSRS Wiki Deadman Mode): not on a player who was recently in combat.
    if (!DeadmanAidRules.energyTransferAllowed(player, target)) return@on_spell_on_player
    val cost = player.getMaximumLifepoints() / 10
    if (player.getCurrentLifepoints() <= cost) {
        player.message("You don't have enough life points to cast this spell.")
        return@on_spell_on_player
    }
    if (AttackTab.getEnergy(player) < 100) {
        player.message("You need full special attack energy to cast this spell.")
        return@on_spell_on_player
    }
    if (player.castLunar(metadata, xp = 100.0, animation = 4411, graphic = 738, height = 90, sound = Sfx.LUNAR_ENERGY_TRANSFER)) {
        player.hit(damage = cost, type = HitType.REGULAR_HIT)
        AttackTab.setEnergy(player, 0)
        AttackTab.setEnergy(target, 100)
        target.runEnergy = 100.0
        target.sendRunEnergy(100)
        target.graphic(738, 90)
        target.message("${player.username} has transferred energy to you.")
    }
}

/*
 * Utility.
 */
private val HUMIDIFY =
    mapOf(
        Items.VIAL to Items.VIAL_OF_WATER,
        Items.BUCKET to Items.BUCKET_OF_WATER,
        Items.JUG to Items.JUG_OF_WATER,
        Items.BOWL to Items.BOWL_OF_WATER,
        Items.EMPTY_CUP to Items.CUP_OF_WATER,
        Items.KETTLE to Items.FULL_KETTLE,
        Items.WATERING_CAN to Items.WATERING_CAN_8,
        Items.CLAY to Items.SOFT_CLAY,
    )

on_magic_spell_button("Humidify") { metadata ->
    val fillable = player.inventory.rawItems.filterNotNull().filter { it.id in HUMIDIFY }
    if (fillable.isEmpty()) {
        player.message("You have nothing to humidify.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 65.0, animation = 6294, graphic = 1061, height = 20, sound = 3614)) {
        HUMIDIFY.forEach { (empty, full) ->
            val count = player.inventory.getItemCount(empty)
            if (count > 0 && player.inventory.remove(empty, count, assureFullRemoval = true).hasSucceeded()) {
                player.inventory.add(full, count)
            }
        }
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "spell:humidify") // DIARIES-OSRS Desert hard 3
    }
}

on_magic_spell_button("Bake Pie") { metadata ->
    val pies = CookingData.values.filter { it.cooked.let { c -> world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, c).name.contains("pie", ignoreCase = true) } }
    val raw = player.inventory.rawItems.filterNotNull().firstOrNull { item -> pies.any { it.raw == item.id } }
    if (raw == null) {
        player.message("You don't have any uncooked pies to bake.")
        return@on_magic_spell_button
    }
    if (LunarCastDelay.busy(player)) return@on_magic_spell_button
    player.queue {
        var repeatCast = false
        while (true) {
            val next = player.inventory.rawItems.filterNotNull().firstOrNull { item -> pies.any { it.raw == item.id } } ?: break
            val data = pies.first { it.raw == next.id }
            if (player.skills.getCurrentLevel(Skills.COOKING) < data.levelRequirement) {
                player.message("You need a Cooking level of ${data.levelRequirement} to bake that pie.")
                break
            }
            if (!player.castLunar(metadata, xp = 60.0, animation = 4413, graphic = 746, height = 75, sound = Sfx.LUNAR_BAKE_PIE, repeatCast = repeatCast)) break
            repeatCast = true
            if (player.inventory.remove(data.raw).hasSucceeded()) {
                player.inventory.add(data.cooked)
                player.addXp(Skills.COOKING, data.experience)
            }
            wait(LunarCastDelay.ticks(metadata.name))
        }
    }
}

private val SUPERGLASS_SOURCES = listOf(Items.SODA_ASH, Items.SEAWEED)

on_magic_spell_button("Superglass Make") { metadata ->
    val sand = player.inventory.getItemCount(Items.BUCKET_OF_SAND)
    val ash = SUPERGLASS_SOURCES.sumOf { player.inventory.getItemCount(it) }
    val batches = minOf(sand, ash)
    if (batches == 0) {
        player.message("You need buckets of sand and soda ash or seaweed to cast this spell.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 78.0, animation = 4413, graphic = 729, height = 120, sound = Sfx.LUNAR_HEATGLASS)) {
        var remaining = batches
        player.inventory.remove(Items.BUCKET_OF_SAND, batches)
        player.inventory.add(Items.BUCKET, batches)
        for (source in SUPERGLASS_SOURCES) {
            val take = minOf(remaining, player.inventory.getItemCount(source))
            if (take > 0) {
                player.inventory.remove(source, take)
                remaining -= take
            }
        }
        // 2011 wiki: 1.3 glass per batch on average - each batch has a 30% chance of a bonus glass.
        var glass = batches
        repeat(batches) { if (world.random(100) < 30) glass++ }
        player.inventory.add(Items.MOLTEN_GLASS, glass)
        player.addXp(Skills.CRAFTING, 10.0 * batches)
    }
}

/** Log -> plank for 70% of the sawmill fee (OSRS Wiki 'Plank Make' cost table: 70, 175, 350, 1050 coins; sawmill 100/250/500/1500). */
private val PLANK_MAKE =
    mapOf(
        Items.LOGS to (Items.PLANK to 70),
        Items.OAK_LOGS to (Items.OAK_PLANK to 175),
        Items.TEAK_LOGS to (Items.TEAK_PLANK to 350),
        Items.MAHOGANY_LOGS to (Items.MAHOGANY_PLANK to 1050),
    )

/**
 * 430:33 bakes a target mask of 'item' (events 0x10000) and has no Cast option: the client only ever sends it as spell-on-item. As a
 * button it did nothing at all. OSRS Wiki "Plank Make": "The first plank is made on the tick the spell is initially cast, the second
 * plank 5 ticks later, and every plank after that is made with a 6 tick delay"; a cast by hand may follow every 3 ticks.
 */
on_spell_on_item(430, SpellbookData.PLANK_MAKE.component) {
    val log = player.getInteractingItem().id
    val metadata = spell(SpellbookData.PLANK_MAKE)
    val (plank, fee) = PLANK_MAKE[log] ?: run {
        player.message("You can only cast this spell on a log.") // Darkan LunarSpellbook.handlePlankMake
        return@on_spell_on_item
    }
    if (LunarCastDelay.busy(player)) return@on_spell_on_item
    player.interruptQueues() // a second cast by hand takes over from the running one
    player.queue {
        var repeatCast = false
        while (player.inventory.contains(log)) {
            val pause = if (repeatCast) 6 else 5
            if (player.inventory.getItemCount(Items.COINS_995) < fee) {
                player.message("You need $fee coins to make that plank.")
                break
            }
            if (!player.castLunar(metadata, xp = 90.0, animation = 6298, graphic = 1063, height = 120, sound = 3617, repeatCast = repeatCast)) break
            repeatCast = true
            player.inventory.remove(Items.COINS_995, fee)
            if (player.inventory.remove(log).hasSucceeded()) {
                player.inventory.add(plank)
            }
            wait(pause)
        }
    }
}

private val STRING_JEWELLERY =
    mapOf(
        Items.GOLD_AMULET to Items.GOLD_AMULET_1692,
        Items.SAPPHIRE_AMULET to Items.SAPPHIRE_AMULET_1694,
        Items.EMERALD_AMULET to Items.EMERALD_AMULET_1696,
        Items.RUBY_AMULET to Items.RUBY_AMULET_1698,
        Items.DIAMOND_AMULET to Items.DIAMOND_AMULET_1700,
        Items.DRAGONSTONE_AMMY to Items.DRAGONSTONE_AMMY_1702,
        Items.ONYX_AMULET_6579 to Items.ONYX_AMULET_6581,
        Items.UNSTRUNG_SYMBOL to Items.HOLY_SYMBOL,
        Items.UNSTRUNG_EMBLEM to Items.UNHOLY_SYMBOL,
    )

on_magic_spell_button("String Jewellery") { metadata ->
    if (LunarCastDelay.busy(player)) return@on_magic_spell_button
    player.queue {
        var repeatCast = false
        while (true) {
            val item = player.inventory.rawItems.filterNotNull().firstOrNull { it.id in STRING_JEWELLERY } ?: break
            if (!player.castLunar(metadata, xp = 83.0, animation = 4412, graphic = 730, height = 100, sound = Sfx.LUNAR_STRING_AMULET, repeatCast = repeatCast)) break
            repeatCast = true
            if (player.inventory.remove(item.id).hasSucceeded()) {
                player.inventory.add(STRING_JEWELLERY.getValue(item.id))
                player.addXp(Skills.CRAFTING, 4.0)
            }
            wait(LunarCastDelay.ticks(metadata.name))
        }
    }
}

private val MAKE_LEATHER =
    mapOf(
        Items.COWHIDE to Items.LEATHER,
        Items.SNAKE_HIDE to Items.SNAKESKIN,
        Items.GREEN_DRAGONHIDE to Items.GREEN_DRAGON_LEATHER,
        Items.BLUE_DRAGONHIDE to Items.BLUE_DRAGON_LEATHER,
        Items.RED_DRAGONHIDE to Items.RED_DRAGON_LEATHER,
        Items.BLACK_DRAGONHIDE to Items.BLACK_DRAGON_LEATHER,
    )

/** 430:72 is a spell on an item too (events 0x10000, no Cast option), see Plank Make. Donor for the refusal: Darkan handleLeatherMake. */
on_spell_on_item(430, SpellbookData.MAKE_LEATHER.component) {
    val hide = player.getInteractingItem()
    val metadata = spell(SpellbookData.MAKE_LEATHER)
    if (hide.id !in MAKE_LEATHER) {
        player.message("You can only make leather from hides.")
        return@on_spell_on_item
    }
    if (player.castLunar(metadata, xp = 87.0, animation = 4413, graphic = 733, height = 130, sound = Sfx.LUNAR_CAST)) {
        val count = minOf(5, player.inventory.getItemCount(hide.id))
        if (player.inventory.remove(hide.id, count, assureFullRemoval = true).hasSucceeded()) {
            player.inventory.add(MAKE_LEATHER.getValue(hide.id), count)
        }
    }
}

on_magic_spell_button("Hunter Kit") { metadata ->
    if (player.inventory.isFull) {
        player.message("You don't have enough inventory space.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 70.0, animation = 6303, graphic = 1074, sound = 3615)) {
        player.inventory.add(Items.HUNTER_KIT)
    }
}

/** Magic Imbue: 12.6 seconds (21 ticks) of talisman-free combination runecrafting. */
val MAGIC_IMBUE_TIMER = gg.rsmod.plugins.content.mechanics.hud.BuffTimers.MAGIC_IMBUE

on_timer(MAGIC_IMBUE_TIMER) {
    player.attr.remove(MAGIC_IMBUE_ATTR)
    player.message(gg.rsmod.plugins.content.mechanics.hud.TimerExpiry.MAGIC_IMBUE_EXPIRED)
}

on_magic_spell_button("Magic Imbue") { metadata ->
    if (player.castLunar(metadata, xp = 86.0, animation = 722, graphic = 141, height = 96, sound = Sfx.LUNAR_EMBUE_RUNES)) {
        player.timers[MAGIC_IMBUE_TIMER] = 21
        player.attr[MAGIC_IMBUE_ATTR] = true
        player.message("You are charged to combine runes!")
    }
}

// Wiki Monster Inspect explicitly shares File:Monster Examine.gif and .ogg. Both use
// the native 667 6293/1060/3620 assets; no duplicate OSRS asset import is required.
listOf(SpellbookData.MONSTER_INSPECT to 30.5, SpellbookData.MONSTER_EXAMINE to 61.0).forEach { (data, xp) ->
    on_spell_on_npc(data.interfaceId, data.component) {
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL)) return@on_spell_on_npc
        val npc = player.getInteractingNpc()
        if (!npc.isSpawned() || npc.isDead() || npc.def.combatLevel <= 0) {
            player.message("You can't inspect this creature.")
            return@on_spell_on_npc
        }
        val metadata = spell(data)
        if (LunarCastDelay.busy(player) || !MagicSpells.canCast(player, metadata.lvl, metadata.runes, metadata.sprite) || !MonsterInformation.claim(player)) return@on_spell_on_npc
        if (player.castLunar(metadata, xp = xp, animation = 6293, graphic = 1060, sound = 3620)) {
            MonsterInformation.open(player, npc, examine = data == SpellbookData.MONSTER_EXAMINE)
        }
    }
}

listOf(5, 8, 11, 14).forEach { component ->
    on_button(MonsterInformation.INTERFACE, component) { MonsterInformation.select(player, component) }
}
on_button(MonsterInformation.INTERFACE, 17) { MonsterInformation.close(player) }
on_interface_close(MonsterInformation.INTERFACE) { MonsterInformation.onClosed(player) }

on_spell_on_player(430, SpellbookData.STAT_SPY.component) {
    val target = player.getInteractingPlayer()
    val metadata = spell(SpellbookData.STAT_SPY)
    if (player.castLunar(metadata, xp = 76.0, animation = 6293, graphic = 1060, sound = 3620)) {
        target.graphic(734, 0)
        StatSpy.open(player, target) // STAT-SPY-CHATBOX-1812: the cache's Stat Spy window 523 (Darkan), no longer a chat line
    }
}

on_button(StatSpy.INTERFACE, StatSpy.CLOSE) { StatSpy.close(player) }
on_timer(StatSpy.WATCH) { StatSpy.watch(player) }

/**
 * Dream: sit and recover life points until moved or attacked. N72 deel C (OSRS Wiki Dream: "1 HP every 20 seconds", three times
 * the normal rate, on its own timer): 10 life points every 33 ticks (was 5 every 5 ticks, over three times OSRS).
 */
val DREAM_HEAL_TICKS = 33
val DREAM_HEAL = 10

on_magic_spell_button("Dream") { metadata ->
    if (player.getCurrentLifepoints() >= player.getMaximumLifepoints()) {
        player.message("You have no need to dream - your life points are full.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 82.0, animation = 6295, graphic = -1, sound = 3619)) {
        player.queue {
            wait(2)
            player.graphic(1056)
            player.animate(6296)
            while (player.getCurrentLifepoints() < player.getMaximumLifepoints()) {
                wait(DREAM_HEAL_TICKS)
                if (player.isDead() || player.hasMoveDestination() || player.isAttacking()) break
                player.heal(DREAM_HEAL)
                player.graphic(1056)
            }
            player.animate(6297)
        }
    }
}

/** Disruption Shield: nullifies the next hit from another player. */
on_magic_spell_button("Disruption Shield") { metadata ->
    if (player.attr[DISRUPTION_SHIELD_ATTR] == true) {
        player.message("You already have a disruption shield active.")
        return@on_magic_spell_button
    }
    if (player.castLunar(metadata, xp = 97.0, animation = 4410, graphic = 726, height = 96, sound = Sfx.LUNAR_CAST)) {
        player.attr[DISRUPTION_SHIELD_ATTR] = true
        player.message("You cast a disruption shield.")
    }
}

/** Spiritualise Food: use on food to heal the familiar and extend its timer (Livid Farm, 2011). */
on_spell_on_item(430, SpellbookData.SPIRITUALISE_FOOD.component) {
    val item = player.getInteractingItem()
    val metadata = spell(SpellbookData.SPIRITUALISE_FOOD)
    val food = gg.rsmod.plugins.content.items.food.Food.values.firstOrNull { it.item == item.id }
    if (food == null || food.heal <= 0) {
        player.message("You can only spiritualise ordinary food.")
        return@on_spell_on_item
    }
    // BARROWS-PETS-2: a fighting pet is healed too; it has no timer to extend.
    val familiar =
        Familiar.current(player) ?: gg.rsmod.plugins.content.skills.summoning.Pets.current(player)
            ?.takeIf { gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(it.id) && !it.isDead() }
    if (familiar == null) {
        player.message("You need a familiar to cast this spell.")
        return@on_spell_on_item
    }
    if (player.castLunar(metadata, xp = 81.0, animation = 4413, graphic = 733, height = 130, sound = Sfx.LUNAR_CAST)) {
        if (player.inventory.remove(item.id, 1).hasSucceeded()) {
            val heal = food.hitpoints // Food.heal is the x10 ledger; familiar lifepoints are 1:1
            familiar.setCurrentLifepoints(minOf(familiar.getCurrentLifepoints() + heal, familiar.getMaximumLifepoints()))
            val timed = player.timers.has(FAMILIAR_LIFETIME_TIMER)
            if (timed) {
                player.timers[FAMILIAR_LIFETIME_TIMER] = player.timers[FAMILIAR_LIFETIME_TIMER] + 100
            }
            Familiar.updateHud(player)
            player.message(if (timed) "Your familiar looks healthier and its duration is extended." else "Your pet looks healthier.")
        }
    }
}

/**
 * Repair Rune Pouch (Livid Farm, 2011): the pouch is whole again and lasts four times as long (PouchRepair). RuneScape Wiki: 75 Magic
 * experience, medium, large and giant pouch only, "This pouch isn't degraded" when there is nothing to repair.
 */
on_spell_on_item(430, SpellbookData.REPAIR_RUNE_POUCH.component) {
    val item = player.getInteractingItem().id
    val slot = player.getInteractingItemSlot()
    val pouch = PouchRepair.of(item)
    if (pouch == null && item != Items.SMALL_POUCH) {
        player.message("You can only cast this spell on a rune pouch.")
        return@on_spell_on_item
    }
    if (pouch == null || !PouchRepair.isWorn(player, pouch)) {
        player.message("This pouch isn't degraded.")
        return@on_spell_on_item
    }
    if (player.castLunar(spell(SpellbookData.REPAIR_RUNE_POUCH), xp = 75.0, animation = 4413, graphic = 733, height = 130, sound = Sfx.LUNAR_CAST)) {
        PouchRepair.strengthen(player, pouch, slot)
        player.message("Your ${pouch.pouchSize} pouch has been repaired and strengthened.")
    }
}

/**
 * Tune Bane Ore (430:35) said nothing at all. Bane ore is not found, sold or smelted anywhere in this game, so the spell can only ask
 * for it (Darkan LunarSpellbook.handleTuneBanite). Borrowed Power (430:77) stays unbound: no donor has working code for it.
 */
on_spell_on_item(430, 35) { player.message("You need some banite ore to cast this spell.") }

/*
 * Spellbook Swap: opens Ancient or Modern for one spell (or 2 minutes), bypassing the normal
 * level gate - see SpellbookSwap.kt for the revert mechanics.
 */
on_magic_spell_button("Spellbook Swap") { metadata ->
    if (LunarCastDelay.busy(player)) return@on_magic_spell_button
    player.queue {
        if (LunarCastDelay.busy(player) || !MagicSpells.canCast(player, metadata.lvl, metadata.runes)) {
            return@queue
        }
        val book =
            when (options("Ancient Magicks.", "Normal Magicks.", "Neither, thank you.", title = "Select a Spellbook")) {
                1 -> Spellbook.ANCIENT
                2 -> Spellbook.STANDARD
                else -> return@queue
            }
        // Ancient Magicks only after Desert Treasure: Spellbook Swap is no way around the quest.
        if (!gg.rsmod.plugins.content.magic.Spellbooks.hasAccess(player, book)) {
            player.message(gg.rsmod.plugins.content.magic.Spellbooks.noAccessMessage(book))
            return@queue
        }
        MagicSpells.removeRunes(player, metadata.runes, metadata.sprite)
        LunarCastDelay.start(player, metadata.name)
        // N72 deel C (OSRS Wiki Spellbook Swap: 130 XP, a cast; Void SpellbookSwap seq 6299 / gfx 1062; was 96 XP, no cast).
        player.animate(6299)
        player.graphic(1062)
        player.addXp(Skills.MAGIC, 130.0, checkBrawlingGloves = true)
        SpellbookSwap.start(player, book)
        player.message("You have 2 minutes before your spellbook changes back to the Lunar spellbook!")
    }
}

on_timer(SpellbookSwap.TIMER) {
    SpellbookSwap.revert(player)
}

on_logout {
    SpellbookSwap.revert(player)
}

/*
 * Stat Restore Pot Share / Boost Potion Share (rules and sources in [PotionShare]): cast on a potion, one dose to each player in the
 * 3x3 with Accept Aid on, the caster drinks for free.
 */
fun potionShare(
    player: Player,
    data: SpellbookData,
    allowed: Set<gg.rsmod.plugins.content.items.potion.PotionType>,
    xp: Double,
    sound: Int,
    recipientSound: Int,
) {
    val slot = player.getInteractingItemSlot()
    val item = player.inventory[slot] ?: return
    val potion = PotionShare.shareable(item.id, allowed)
    if (potion == null) {
        player.message(PotionShare.CANNOT_SHARE)
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERACT) { "potion share by ${player.username}: item ${item.id} is not on ${data.name}'s list" }
        return
    }
    val metadata = spell(data)
    if (LunarCastDelay.busy(player)) return
    if (!MagicSpells.canCast(player, metadata.lvl, metadata.runes, spellId = metadata.sprite)) return
    val recipients = PotionShare.recipients(nearbyPlayers(player, radius = PotionShare.RADIUS), potion)
    if (recipients.isEmpty()) {
        player.message(PotionShare.NOBODY)
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.INTERACT) {
            "potion share by ${player.username}: nobody in the 3x3 with Accept Aid on who may drink ${potion.potionType}"
        }
        return
    }
    val left = PotionShare.remainder(potion, recipients.size)
    if (!player.inventory.remove(item = potion.item, beginSlot = slot).hasSucceeded()) return
    player.inventory.add(item = left, beginSlot = slot)
    MagicSpells.removeRunes(player, metadata.runes, metadata.sprite)
    LunarCastDelay.start(player, metadata.name)
    player.animate(4413)
    player.playSound(sound)
    player.addXp(Skills.MAGIC, xp, checkBrawlingGloves = true)
    if (PotionShare.mayDrink(player, potion.potionType)) {
        potion.potionType.apply(player)
        PotionShare.startDelays(player)
    }
    recipients.forEach { other ->
        other.graphic(733, 130)
        other.playSound(recipientSound)
        potion.potionType.apply(other)
        PotionShare.startDelays(other)
        other.message("${player.username} has shared a potion with you.")
    }
}

on_spell_on_item(fromInterface = 430, fromComponent = SpellbookData.STAT_RESTORE_POT_SHARE.component) {
    potionShare(
        player, SpellbookData.STAT_RESTORE_POT_SHARE, PotionShare.STAT_RESTORE, PotionShare.STAT_RESTORE_XP,
        Sfx.LUNAR_STAT_SHARE, Sfx.LUNAR_STAT_SHARE_INDIVIDUAL,
    )
}

on_spell_on_item(fromInterface = 430, fromComponent = SpellbookData.BOOST_POTION_SHARE.component) {
    potionShare(
        player, SpellbookData.BOOST_POTION_SHARE, PotionShare.BOOST, PotionShare.BOOST_XP,
        Sfx.LUNAR_STRENGTH_SHARE, Sfx.LUNAR_STRENGTH_SHARE_INDIVIDUAL,
    )
}

// Remote Farm: the 667 window with every farming patch (RemoteFarm; donor Darkan).
on_magic_spell_button("Remote Farm") { RemoteFarm.cast(player) }
RemoteFarm.STATUS_COMPONENTS.forEach { component -> on_button(RemoteFarm.INTERFACE, component) { RemoteFarm.cure(player, component) } }

// N72 Astral Contact / NPC Contact (NpcContact: Void donor): cast, then the contact window two ticks later.
val npcContactPending = TimerKey()
on_magic_spell_button("NPC Contact") { metadata ->
    if (player.timers.has(npcContactPending) || player.isInterfaceVisible(NpcContact.INTERFACE)) return@on_magic_spell_button
    if (!player.castLunar(metadata, xp = NpcContact.XP, animation = NpcContact.ANIMATION, graphic = NpcContact.GRAPHIC,
            height = NpcContact.GRAPHIC_HEIGHT, sound = NpcContact.SOUND)) return@on_magic_spell_button
    // Cover the delayed open. A cancelled player queue lets the timer expire on its own.
    player.timers[npcContactPending] = 3
    player.queue {
        wait(2)
        player.timers.remove(npcContactPending)
        NpcContact.open(player)
    }
}

(NpcContact.CONTACTS.flatMap { listOf(it.head, it.label) }).forEach { component ->
    on_button(NpcContact.INTERFACE, component) { NpcContact.byComponent(component)?.let { NpcContact.contact(player, it) } }
}
listOf(12, 40).forEach { component ->
    on_button(NpcContact.INTERFACE, component) { NpcContact.contactKrystilia(player) }
}
on_button(NpcContact.INTERFACE, arrayOf(NpcContact.RANDOM_HEAD, NpcContact.RANDOM_LABEL)) {
    NpcContact.contact(player, NpcContact.CONTACTS.random())
}
on_button(NpcContact.INTERFACE, NpcContact.CLOSE) { player.closeInterface(NpcContact.INTERFACE) }

/*
 * N72 deel C: Cure Plant (430:55) and Fertile Soil (430:24) are cast ON a farming patch (spell-on-object); the rules per patch
 * state live in LunarFarming (OSRS Wiki values and messages). Runes are only paid when the spell does something.
 */
fun lunarPatch(player: Player): Pair<LunarFarming.View?, Boolean> {
    val obj = player.getInteractingGameObj()
    val patch = Patch.byPatchId(obj.id) ?: return null to (CompostBin.byCompostBinId(obj.id) != null)
    return LunarFarming.View.of(player.farmingManager().getPatchManager(patch).state) to false
}

on_spell_on_obj(parent = 430, child = SpellbookData.CURE_PLANT.component) {
    val (view, bin) = lunarPatch(player)
    LunarFarming.cureRefusal(view, bin)?.let {
        player.message(it)
        return@on_spell_on_obj
    }
    val state = player.farmingManager().getPatchManager(Patch.byPatchId(player.getInteractingGameObj().id)!!).state
    if (player.castLunar(spell(SpellbookData.CURE_PLANT), xp = LunarFarming.CURE_PLANT_MAGIC_XP, animation = LunarFarming.CURE_ANIM,
            graphic = LunarFarming.CURE_GFX, height = 60, sound = LunarFarming.SOUND)) {
        state.cure()
        player.addXp(Skills.FARMING, LunarFarming.CURE_PLANT_FARMING_XP)
    }
}

on_spell_on_obj(parent = 430, child = SpellbookData.FERTILE_SOIL.component) {
    val (view, bin) = lunarPatch(player)
    LunarFarming.fertileRefusal(view, bin)?.let {
        player.message(it)
        return@on_spell_on_obj
    }
    val obj = player.getInteractingGameObj()
    val state = player.farmingManager().getPatchManager(Patch.byPatchId(obj.id)!!).state
    if (player.castLunar(spell(SpellbookData.FERTILE_SOIL), xp = LunarFarming.FERTILE_SOIL_MAGIC_XP, animation = LunarFarming.FERTILE_ANIM,
            graphic = -1, sound = LunarFarming.SOUND)) {
        world.spawn(TileGraphic(obj.tile, LunarFarming.FERTILE_GFX, 60))
        LunarFarming.fertilise(state)
        player.addXp(Skills.FARMING, LunarFarming.FERTILE_SOIL_FARMING_XP)
        player.message("You treat the ${state.patch.patchName} with supercompost.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "spell:fertile soil") // DIARIES-OSRS Morytania elite 3
    }
}
