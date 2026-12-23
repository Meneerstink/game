package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.plugins.content.npcs.TranscriptDialogue
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.LunarDiplomacy
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.skills.mining.PickaxeType
import gg.rsmod.plugins.content.skills.runecrafting.Altar
import gg.rsmod.plugins.content.skills.smithing.Smelting

// QUESTS-VOLLEDIG: Lunar Diplomacy (LunarTalk.kt, LunarWorld.kt, LunarDream.kt).
on_login {
    LunarDiplomacy.convertOldStage(player)
    LunarWorld.sync(player)
}
on_logout {
    LunarDream.leave(player, logout = true)
    LunarWorld.removeJack(player)
}
on_player_death { LunarDream.leave(player, logout = false) }
on_npc_killed { killer, npc ->
    LunarDream.onKilled(killer, npc)
    if (npc.id in LunarWorld.SUQAHS && LunarWorld.tiaraFalls(killer) && world.random(1) == 0) world.spawn(GroundItem(Items.A_SPECIAL_TIARA, 1, npc.tile, killer))
}

// Who had no spawn yet (tiles: OSRS npc spawns, donor TSPS-241 npc-spawns.json): the cabin boy on both ships, Captain Bentley on the ship at
// Lunar Isle and Pauline Polaris in the town. The cabin boy's own cache npc (4538) shows him on every stage of the quest.
spawn_npc(npc = Npcs.CABIN_BOY, x = 2223, z = 3788, height = 3, walkRadius = 0, direction = Direction.NORTH, static = false)
spawn_npc(npc = Npcs.CABIN_BOY, x = 2138, z = 3891, height = 3, walkRadius = 0, direction = Direction.NORTH, static = false)
spawn_npc(npc = Npcs.CAPTAIN_BENTLEY_408, x = 2138, z = 3899, height = 2, walkRadius = 0, direction = Direction.NORTH, static = false)
spawn_npc(npc = Npcs.PAULINE_POLARIS, x = 2073, z = 3921, height = 0, walkRadius = 0, direction = Direction.NORTH, static = false)

// Everyone in the quest who has no Talk-to of his own elsewhere (Lokar 406, Brundt and the Oneiromancer do; those call FoundationQuests.talk).
val lunarFolk =
    listOf(Npcs.LOKAR_SEARUNNER_4537, Npcs.BIRDSEYE_JACK, Npcs.BABA_YAGA, Npcs.PAULINE_POLARIS, Npcs.METEORA, Npcs.SELENE, Npcs.RIMAE_SIRSALIS) +
        LunarTalk.BENTLEYS + LunarTalk.CREW_NAMES.keys + LunarDream.SPEAKERS - LunarDream.MIMIC
for (form in LunarDream.MIMIC_FORMS) {
    on_npc_option(npc = form, option = "talk-to") { player.queue { FoundationQuests.talk(this, LunarDream.MIMIC) } }
}
for (id in lunarFolk) {
    on_npc_option(npc = id, option = "talk-to") {
        player.queue {
            if (FoundationQuests.talk(this, id)) return@queue
            if (!TranscriptDialogue.play(this, player.getInteractingNpc())) chatNpc("Hello there.", npc = id)
        }
    }
}

// The right-click crossing back; Lokar's is in o02_ferries.
on_npc_option(npc = Npcs.CAPTAIN_BENTLEY_408, option = "travel") {
    if (LunarDiplomacy.stage(player) >= LunarTalk.LUNAR_ISLE) LunarWorld.ferry(player, LunarWorld.Route.COVE_FROM_ISLE) else player.message("Nothing interesting happens.")
}

for (symbol in LunarWorld.SYMBOLS.keys) on_item_on_obj(obj = symbol, item = Items.EMERALD_LANTERN_9065) { LunarWorld.inspect(player, player.getInteractingGameObj()) }
for ((herb, vial, _) in LunarWorld.HERBS) on_item_on_item(herb, vial) { LunarWorld.mix(player, herb, vial) }
on_item_on_item(Items.GROUND_TOOTH, Items.GUAMMARR_VIAL) { LunarWorld.addTooth(player) }
on_item_on_item(Items.WAKING_SLEEP_VIAL, Items.KINDLING) { LunarWorld.soak(player) }
on_item_on_item(Items.BULLSEYE_LANTERN_4548, Items.EMERALD_LENS) { LunarWorld.swapLens(player) }
on_item_on_item(Items.NEEDLE, Items.SUQAH_LEATHER) { LunarWorld.sew(player) }
for (sink in listOf(Objs.SINK_16704, Objs.SINK_16705)) on_item_on_obj(obj = sink, item = Items.EMPTY_VIAL) { LunarWorld.fillVial(player) }

for (stalagmite in listOf(Objs.STALAGMITES_16679, Objs.STALAGMITE_16680)) {
    on_obj_option(obj = stalagmite, option = "Mine") {
        val pick =
            PickaxeType.values()
                .filter { (player.inventory.contains(it.item) || player.equipment.contains(it.item)) && player.skills.getCurrentLevel(Skills.MINING) >= it.level }
                .maxByOrNull { it.level }
        LunarWorld.mineOre(player, pick?.animation)
    }
}

for (brazier in listOf(Objs.CEREMONIAL_BRAZIER, 17025)) {
    on_item_on_obj(obj = brazier, item = Items.TINDERBOX_590) { LunarWorld.lightBrazier(player) }
}
for (brazier in listOf(Objs.CEREMONIAL_BRAZIER, Objs.CEREMONIAL_BRAZIER_16811, 17025)) {
    on_item_on_obj(obj = brazier, item = Items.SOAKED_KINDLING) { LunarWorld.kindlingOnBrazier(player) }
}

// The lunar staff: the rune altars in their order.
for ((altar, staff, result) in LunarWorld.STAFF_STEPS) {
    on_item_on_obj(obj = Altar.valueOf(altar.uppercase()).altar, item = staff) { LunarWorld.imbue(player, staff, result) }
}

// Lunar ore in a furnace, the lunar bar on an anvil.
for (furnace in Smelting.FURNACES) on_item_on_obj(obj = furnace, item = Items.LUNAR_ORE) { LunarWorld.smelt(player) }
for (anvil in listOf(Objs.ANVIL, Objs.ANVIL_12692, Objs.ANVIL_2783, Objs.ANVIL_24744)) on_item_on_obj(obj = anvil, item = Items.LUNAR_BAR) { if (!ExilesWorld.smithSigil(player)) LunarWorld.smithHelm(player) }

// The first tiles of the Moon Clan's town: the player has arrived.
on_enter_simple_polygon_area(SimplePolygonArea(arrayOf(Tile(2109, 3913), Tile(2113, 3917)))) { LunarWorld.enterTown(player) }

// The Dream World.
ActivityRestrictions.register { player, action ->
    if (action == RestrictedAction.TELEPORT && LunarDream.inDream(player)) "You can't teleport now, you need to wake up first!" else null
}
can_equip_any_item { player, _ ->
    if (LunarDream.fightsMe(player)) player.message("You can't change your equipment in the dream world.")
    !LunarDream.fightsMe(player)
}
for (slot in EquipmentType.values()) {
    can_unequip_from_slot(slot.id) {
        if (LunarDream.inDream(player)) LunarDream.refuseEquipment(player)
        !LunarDream.inDream(player)
    }
}
on_obj_option(obj = Objs.MY_LIFE, option = "Read") { LunarDream.readMyLife(player) }
for (challenge in LunarDream.Challenge.values()) on_obj_option(obj = challenge.platform, option = "Step-on") { LunarDream.step(player, player.getInteractingGameObj()) }
on_obj_option(obj = Objs.HURDLE_16600, option = "Jump-over") { LunarDream.hurdle(player, player.getInteractingGameObj()) }
for (digit in 0..9) on_obj_option(obj = Objs.ZERO + digit, option = "Press") { LunarDream.press(player, digit) }
for (die in Objs.DICE..Objs.DICE_16848) on_obj_option(obj = die, option = "Roll") { LunarDream.roll(player, player.getInteractingGameObj()) }
// The puffs hang in the air: no route leads to them, so a click within one jump counts as arrived (LunarDream.jump checks the tile).
for (puff in listOf(Objs.DREAM_PUFF, Objs.PLATFORM_EDGE)) {
    world.plugins.setObjApproachDistance(puff, 3)
    on_obj_option(obj = puff, option = "Jump-to") { LunarDream.jump(player, player.getInteractingGameObj()) }
}
on_obj_option(obj = Objs.DREAM_TREE, option = "Chop") { LunarDream.chop(player, player.getInteractingGameObj()) }
// The log piles (15585 his, 15586 the player's) grow with the varbits; the option is on the ten forms, not on the pile itself.
for (pile in 16585..16594) on_obj_option(obj = pile, option = "Deposit") { LunarDream.deposit(player, player.getInteractingGameObj()) }
