package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR
import gg.rsmod.plugins.content.inter.bank.openBank
import gg.rsmod.plugins.content.inter.bank.BankPin
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.skills.runecrafting.Altar

// No spawns here: Claude alone changes world_edits. Native bank Collect is already bound by banker_collect.plugin.kts.
Dmm2Boot.install()
// Deadman rug in the house (DeadmanPohAdapter): Build on a rug space, Remove on a built piece - building mode only.
if (DeadmanPohAdapter.pieces().size == 2) {
    gg.rsmod.plugins.content.areas.poh.PlayerHouse.RUG_SPOTS.forEach { spot ->
        on_obj_option(obj = spot, option = "build") { player.queue { DeadmanPohAdapter.build(this) } }
    }
    DeadmanPohAdapter.pieces().forEach { piece ->
        on_obj_option(obj = piece, option = "remove") { player.queue { DeadmanPohAdapter.remove(this) } }
    }
}
// Annihilation exit portal (garden centrepiece space, building mode with the blueprints): Build / Remove; Enter = leave the house.
DeadmanPohAdapter.exitPortal()?.let { portal ->
    on_obj_option(obj = gg.rsmod.plugins.content.areas.poh.PlayerHouse.EXIT_PORTAL_SPOT, option = "build") { player.queue { DeadmanPohAdapter.buildExitPortal(this) } }
    if (world.definitions.get(gg.rsmod.game.fs.def.ObjectDef::class.java, portal).options.any { it.equals("enter", true) })
        on_obj_option(obj = portal, option = "enter") { player.moveTo(gg.rsmod.plugins.content.areas.poh.PlayerHouse.locationOf(player).exit) }
    if (world.definitions.get(gg.rsmod.game.fs.def.ObjectDef::class.java, portal).options.any { it.equals("remove", true) })
        on_obj_option(obj = portal, option = "remove") { player.queue { DeadmanPohAdapter.removeExitPortal(this) } }
}
Dmm2Ids.interfaceId(230)?.let { root ->
    on_interface_close(root) { Dmm2SafeDepositUi.close(player) }
    on_button(root, Dmm2SafeDepositUi.CLOSE) { player.closeInterface(root) }
    on_button(root, Dmm2SafeDepositUi.DEPOSIT_INVENTORY) { if (Dmm2Interactions.option(player) == 1) Dmm2SafeDepositUi.depositAll(player, false) }
    on_button(root, Dmm2SafeDepositUi.DEPOSIT_WORN) { if (Dmm2Interactions.option(player) == 1) Dmm2SafeDepositUi.depositAll(player, true) }
    repeat(10) { slot -> on_button(root, Dmm2SafeDepositUi.FIRST_SLOT + slot) {
        Dmm2SafeDepositUi.click(player, true, slot, Dmm2Interactions.option(player), player.getInteractingItemId())
    } }
}
Dmm2Ids.interfaceId(232)?.let { root ->
    on_interface_close(root) { Dmm2SafeDepositUi.close(player) }
    repeat(28) { slot -> on_button(root, Dmm2SafeDepositUi.SIDE_FIRST_SLOT + slot) {
        Dmm2SafeDepositUi.click(player, false, slot, Dmm2Interactions.option(player), player.getInteractingItemId())
    } }
}
Dmm2Ids.interfaceId(819)?.let { root ->
    on_interface_close(root) { Dmm2RewardUi.close(player) }
    on_button(root,11) { if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.toggleView(player) }
    on_button(root,12) { if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.help(player) }
    on_button(root,gg.rsmod.game.tools.importer.Dmm2WindowPort.INFO_FRAME_CLOSE) {
        if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.closeDetails(player)
    }
    on_button(root, gg.rsmod.game.tools.importer.Dmm2WindowPort.REWARD_CLOSE) { Dmm2RewardUi.close(player) }
    Dmm2RewardUi.PRODUCTS.indices.forEach { index ->
        on_button(root, gg.rsmod.game.tools.importer.Dmm2WindowPort.REWARD_FIRST + index*gg.rsmod.game.tools.importer.Dmm2WindowPort.REWARD_STRIDE) {
            Dmm2RewardUi.product(player, index, Dmm2Interactions.option(player))
        }
    }
    repeat(4) { index -> on_button(root, 26+index) {
        if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.buySelected(player, index)
    } }
}
Dmm2Ids.interfaceId(806)?.let { root ->
    on_interface_close(root) { Dmm2RewardUi.close(player) }
    on_button(root, 3) { if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.closeInfo(player) }
    repeat(28) { slot -> on_button(root, gg.rsmod.game.tools.importer.Dmm2WindowPort.SIDE_FIRST + slot) {
        Dmm2RewardUi.inventory(player, slot, Dmm2Interactions.option(player), player.getInteractingItemId())
    } }
    repeat(4) { index -> on_button(root, 8+index) {
        if (Dmm2Interactions.option(player) == 1) Dmm2RewardUi.sellSelected(player, index)
    } }
}
// SIGILS-WINKEL: OSRS Deadman's Skull Store at Nigel, its own copy of the reward store window.
run {
    val port = gg.rsmod.game.tools.importer.Dmm2WindowPort
    val window = gg.rsmod.game.tools.importer.SigilStoreWindowTool
    val root = SigilStoreUi.MAIN
    on_interface_close(root) { SigilStoreUi.close(player) }
    on_button(root, port.REWARD_CLOSE) { SigilStoreUi.close(player) }
    on_button(root, 11) { if (Dmm2Interactions.option(player) == 1) SigilStoreUi.toggleView(player) }
    on_button(root, 12) { if (Dmm2Interactions.option(player) == 1) SigilStoreUi.help(player) }
    on_button(root, port.INFO_FRAME_CLOSE) { if (Dmm2Interactions.option(player) == 1) SigilStoreUi.closeDetails(player) }
    on_button(root, port.FILTER_LABEL) { if (Dmm2Interactions.option(player) == 1) SigilStoreUi.toggleList(player) }
    repeat(window.FILTERS) { row -> on_button(root, window.FILTER_FIRST + row) {
        if (Dmm2Interactions.option(player) == 1) SigilStoreUi.filter(player, row)
    } }
    on_button(root, 26) { if (Dmm2Interactions.option(player) == 1) SigilStoreUi.buySelected(player) }
    repeat(window.TILES) { index ->
        on_button(root, window.COMPACT_FIRST + index * window.COMPACT_STRIDE + window.CLICK) {
            SigilStoreUi.product(player, false, index, Dmm2Interactions.option(player))
        }
        on_button(root, window.EXPANDED_FIRST + index * window.EXPANDED_STRIDE + window.CLICK) {
            SigilStoreUi.product(player, true, index, Dmm2Interactions.option(player))
        }
    }
}
on_timer(SigilStoreUi.POINTS_TIMER) { SigilStoreUi.tickPoints(player) }
on_login {
    BreachRetirement.migrate(player)
    BloodMoney.deliverPending(player)
}
on_logout {
    Dmm2SafeDepositUi.close(player)
    Dmm2RewardUi.close(player)
    SigilStoreUi.close(player)
    Dmm2Interactions.closeSafe(player)
    Dmm2Interactions.closeRewards(player)
    UndeadThralls.clear(player)
}

fun itemOption(id: Int, option: String, action: () -> Unit) {
    if (world.definitions.getNullable(ItemDef::class.java, id)?.inventoryMenu?.any { it.equals(option, true) } == true) action()
}

// These bindings wait for actual cache options; the behaviour itself uses existing food/teleport gates.
gg.rsmod.plugins.content.starter.DeadmanStarterPack.ids?.let { starter ->
    val actions = gg.rsmod.plugins.content.starter.StarterPackInteractions
    itemOption(starter.tuna, "Eat") { on_item_option(starter.tuna, "Eat") {
        actions.eatTuna(player, player.getInteractingItemSlot(), starter.tuna)
    } }
    itemOption(starter.chronicle, "Check charges") { on_item_option(starter.chronicle, "Check charges") {
        player.message(actions.checkMessage(player))
    } }
    itemOption(starter.chronicle, "Teleport") { on_item_option(starter.chronicle, "Teleport") {
        val slot = player.getInteractingItemSlot()
        player.inventory.rawItems.getOrNull(slot)?.let { actions.travel(player, it, slot, false) }
    } }
    val book = world.definitions.get(ItemDef::class.java, starter.chronicle)
    if (book.equipmentMenu.any { it.equals("Check charges", true) }) on_equipment_option(starter.chronicle, "Check charges") {
        player.message(actions.checkMessage(player))
    }
    if (book.equipmentMenu.any { it.equals("Teleport", true) }) on_equipment_option(starter.chronicle, "Teleport") {
        val slot = EquipmentType.SHIELD.id
        player.equipment[slot]?.let { actions.travel(player, it, slot, true) }
    }
    Dmm2Ids.ItemId.TELEPORT_CARD.local?.let { cards -> on_item_on_item(item1 = cards, item2 = starter.chronicle) {
        val first = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
        val second = player.attr[OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
        val slot = if (player.inventory.rawItems.getOrNull(first)?.id == starter.chronicle) first else second
        actions.charge(player, slot, starter.chronicle)
    } }
    listOf(starter.bow, starter.staff).forEach { weapon ->
        fun check(player: Player, item: gg.rsmod.game.model.item.Item?) {
            if (item?.id == weapon) player.message("Your weapon has ${gg.rsmod.plugins.content.starter.DeadmanStarterPack.charges(item)} charges.")
        }
        itemOption(weapon, "Check") { on_item_option(weapon, "Check") { check(player, player.inventory[player.getInteractingItemSlot()]) } }
        if (world.definitions.get(ItemDef::class.java, weapon).equipmentMenu.any { it.equals("Check", true) }) on_equipment_option(weapon, "Check") {
            check(player, player.equipment[EquipmentType.WEAPON.id])
        }
    }
}

listOfNotNull(Dmm2Ids.npc(8391), Dmm2Ids.npc(8390)).distinct().forEach { id ->
    on_npc_option(id, "Talk-to", lineOfSightDistance = 2) {
        val npc = player.getInteractingNpc()
        player.queue { NigelDialogue.talk(this, npc) }
    }
    // SIGILS-GE-HUIS/09 (owner 25-12): Trade = the sigil store; the Reward Store has its own option (NpcOptionsTool 15316 15317 --op5=Rewards).
    on_npc_option(id, "Trade", lineOfSightDistance = 2) { SigilStoreUi.open(player, player.getInteractingNpc()) }
    if (world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).options.any { it.equals("Rewards", true) }) {
        on_npc_option(id, "Rewards", lineOfSightDistance = 2) { Dmm2Interactions.openRewards(player, player.getInteractingNpc()) }
    }
    // Transcript:Nigel 'Using blood money on Nigel' (all 3 / 2 / 1 / no items available), verbatim.
    Dmm2Ids.ItemId.BLOOD_MONEY.local?.let { money ->
        on_item_on_npc(item = money, npc = id) {
            val npc = player.getInteractingNpc()
            player.queue {
                val left = BloodMoney.Armour.values().filter { player.attr[it.unlocked] != 1 }
                fun label(a: BloodMoney.Armour) = when (a) {
                    BloodMoney.Armour.CHEST -> "Deadman's chest"; BloodMoney.Armour.LEGS -> "Deadman's legs"; BloodMoney.Armour.CAPE -> "Deadman's cape"
                }
                fun reward(a: BloodMoney.Armour) = when (a) {
                    BloodMoney.Armour.CHEST -> "Nigel rewards you with the Deadman's chest armour."
                    BloodMoney.Armour.LEGS -> "Nigel rewards you with the Deadman's leg armour."
                    BloodMoney.Armour.CAPE -> "Nigel rewards you with the Deadman's cape."
                }
                val armour = when (left.size) {
                    0 -> {
                        chatNpc("More blood money! I can only commend you on your prowess. Alas, I have no more armour to give to you at this time.", npc = npc.id)
                        return@queue
                    }
                    1 -> {
                        chatNpc("More blood money! Truly the blood lust is strong in you. Here, take this final item. You deserve it!", npc = npc.id)
                        left.single()
                    }
                    else -> {
                        chatNpc(if (left.size == 3) "Aha, blood money, the currency of a warrior! You must be rewarded! What would you like?"
                            else "More blood money! I commend you on your strength. What item would you like this time?", npc = npc.id)
                        left.getOrNull(options(*left.map(::label).toTypedArray(), title = "Select an Option") - 1) ?: return@queue
                    }
                }
                if (!Dmm2Interactions.near(player, npc)) return@queue
                armour.item.local?.let { item ->
                    if (BloodMoney.unlock(player, armour) == BloodMoney.Result.OK) itemMessageBox(reward(armour), item = item)
                }
            }
        }
    }
    NigelRewardStore.active?.let { store ->
        store.contract.skins.flatMap { it.acceptedBases + it.cosmetic }.distinct().forEach { item ->
            on_item_on_npc(item = item, npc = id) {
                val npc = player.getInteractingNpc(); val slot = player.getInteractingItemSlot()
                // Transcript:Nigel: no question first, straight to the box with the item he was given.
                val given = Item(item).getName(world.definitions)
                player.queue {
                    when (if (Dmm2Interactions.near(player, npc)) store.convert(player, slot, item) else return@queue) {
                        NigelRewardStore.Result.OK ->
                            itemMessageBox(Dmm2ScrollText.trimmed(given, store.contract.skins.any { it.cosmetic == item }), item = item)
                        NigelRewardStore.Result.LOCKED -> store.contract.skins.firstOrNull { item in it.acceptedBases || item == it.cosmetic }
                            ?.let { Dmm2ScrollText.locked(it.unlock) }?.let { player.message(it) }
                        NigelRewardStore.Result.UNSUPPORTED -> player.message(Dmm2ScrollText.ANCIENT_ROUTE)
                        else -> player.message("Nothing interesting happens.")
                    }
                }
            }
        }
        // Transcript:Nigel 'Using Armageddon cape fabric / Annihilation weapon scroll on Nigel' (Dmm2ScrollText); teleport scrolls are read.
        store.contract.rewards.forEach { (reward, item) ->
            val unlockOption = Dmm2ScrollText.nigelOption(reward) ?: return@forEach
            on_item_on_npc(item = item, npc = id) {
                val npc = player.getInteractingNpc(); val slot = player.getInteractingItemSlot()
                player.queue {
                    if (NigelRewardStore.unlocked(player, reward)) {
                        itemMessageBox(Dmm2ScrollText.nigelAlready(reward)!!, item = item)
                        return@queue
                    }
                    if (options(unlockOption, "Cancel.", title = "This will consume the scroll.") == 1 && Dmm2Interactions.near(player, npc) &&
                        store.unlock(player, reward, slot, item) == NigelRewardStore.Result.OK) {
                        DeadmanHomeTeleport.refreshOp(player)
                        Dmm2ScrollText.nigelReply(reward)?.let { chatNpc(it, npc = npc.id) }
                    }
                }
            }
        }
    }
}

// SPELER-20261204-3 (owner 04-12, choice 'OSRS + duidelijke melding'): the Armageddon cape fabric works only through Nigel (Wiki
// Armageddon cape fabric: "It can be brought to Nigel ... to change the imbued god capes"; the Deadman ancient cape = Ancient fabric on a
// Deadman imbued god cape). Used straight on a cape it said nothing ("doet niks"); now it tells the player the route.
NigelRewardStore.active?.let { store ->
    val fabric = store.contract.rewards[NigelRewardStore.Reward.CAPE_FABRIC] ?: return@let
    val godCapes = store.contract.skins.filter { it.unlock == NigelRewardStore.Reward.CAPE_FABRIC }
        .filterNot { Dmm2Ids.ItemId.ANCIENT_DEADMAN_CAPE.matches(it.cosmetic) }
        .flatMap { it.acceptedBases + it.cosmetic }
    val ancient = listOfNotNull(gg.rsmod.plugins.content.items.osrs.AncientCape.assets.cape, Dmm2Ids.ItemId.ANCIENT_DEADMAN_CAPE.local)
    (godCapes + ancient).distinct().filter { it != fabric }.forEach { cape ->
        on_item_on_item(item1 = fabric, item2 = cape) {
            if (cape in ancient) {
                player.message(Dmm2ScrollText.ANCIENT_ROUTE)
            } else {
                player.message("Take the fabric to Nigel in Lumbridge, then use this cape on him to give it the Deadman: Armageddon theme.")
            }
        }
    }
}

// Audit 30-12 (live log: the weapon scrolls used on a weapon, "Nothing interesting happens." four times): the scroll works on Nigel.
NigelRewardStore.active?.let { store ->
    store.contract.rewards.filterKeys { Dmm2ScrollText.weaponRead(it) != null }.forEach { (reward, scroll) ->
        val skins = store.contract.skins.filter { it.unlock == reward }
        val names = skins.map { Item(it.base).getName(world.definitions) }.distinct()
        val accepted = skins.flatMap { it.acceptedBases + it.cosmetic }.toSet()
        val weapons = (0 until world.definitions.getCount(ItemDef::class.java)).filter { world.definitions.getNullable(ItemDef::class.java, it)?.equipSlot == EquipmentType.WEAPON.id }
        (weapons + accepted).distinct().filter { it != scroll }.forEach { item ->
            on_item_on_item(item1 = scroll, item2 = item) {
                player.message(if (item in accepted) Dmm2ScrollText.ROUTE else Dmm2ScrollText.wrongWeapon(names))
            }
        }
    }
    // The exit portal blueprints used on the portal of the house itself.
    store.contract.exitBlueprint?.let { blueprints ->
        on_item_on_obj(obj = gg.rsmod.plugins.content.areas.poh.PlayerHouse.PORTAL, item = blueprints) {
            player.message("Enter your house in building mode with these blueprints to build the new exit portal in its place.")
        }
    }
}

// SPELER-20261225-5: Read says 'You can hand this in to an Estate Agent', but using the blueprints on the agent did nothing.
NigelRewardStore.active?.contract?.rewards?.get(NigelRewardStore.Reward.BLUEPRINTS)?.let { blueprints ->
    listOf(Npcs.ESTATE_AGENT, Npcs.ESTATE_AGENT_6715).forEach { agent ->
        on_item_on_npc(item = blueprints, npc = agent) {
            player.queue {
                gg.rsmod.plugins.content.areas.poh.EstateAgent.applyStyle(this, gg.rsmod.plugins.content.areas.poh.PlayerHouse.Style.WILDERNESS)
            }
        }
    }
}

// Scrolls explicitly offer Read in the source cache. Fabric and blueprints retain their NPC routes.
NigelRewardStore.active?.let { store -> store.contract.rewards.forEach { (reward, item) ->
    if (reward in setOf(NigelRewardStore.Reward.CAPE_FABRIC, NigelRewardStore.Reward.BLUEPRINTS)) itemOption(item, "Read") {
        on_item_option(item, "Read") {
            player.queue { itemMessageBox(if (reward == NigelRewardStore.Reward.CAPE_FABRIC)
                "You can use this on Nigel in Lumbridge to unlock the Deadman: Armageddon ornament theme for your capes."
                else "You can hand this in to an Estate Agent to unlock the Wilderness theme for your player-owned house.", item = item) }
        }
    } else if (Dmm2ScrollText.weaponRead(reward) != null) itemOption(item, "Read") {
        // Transcript:<weapon scroll>: Read only explains; the scroll is used on Nigel.
        on_item_option(item, "Read") { player.queue { itemMessageBox(Dmm2ScrollText.weaponRead(reward)!!, item = item) } }
    } else if (reward.key != null) itemOption(item, "Read") {
        on_item_option(item, "Read") {
            val slot = player.getInteractingItemSlot()
            val text = Dmm2ScrollText.teleport(reward) ?: return@on_item_option
            player.queue {
                if (NigelRewardStore.unlocked(player, reward)) {
                    itemMessageBox(text.already, item = item)
                    return@queue
                }
                itemMessageBox(text.ask, item = item)
                if (options(text.option, "Cancel.", title = "This will consume the scroll.") == 1 &&
                    store.unlock(player, reward, slot, item) == NigelRewardStore.Result.OK) {
                    player.message(text.unlocked)
                    DeadmanHomeTeleport.refreshOp(player)
                    itemMessageBox(text.learned, item = item)
                }
            }
        }
    }
} }

listOfNotNull(Dmm2Ids.npc(6516), Dmm2Ids.npc(6485)).distinct().forEach { id ->
    on_npc_option(id, "Bank", lineOfSightDistance = 2) { player.openBank() }
    on_npc_option(id, "Deposit-box", lineOfSightDistance = 2) {
        if (!Dmm2Interactions.openSafe(player, player.getInteractingNpc()) && gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled(player)) player.message(SafeDepositBox.SKULL_MESSAGE)
    }
    on_npc_option(id, "Talk-to", lineOfSightDistance = 2) {
        val npc = player.getInteractingNpc()
        player.queue {
            val seer = id == Dmm2Ids.npc(6485)
            chatNpc(if (seer) "Can I help you?" else "Good day, how may I help you?", npc = id)
            val choices = listOf("I'd like to access my bank account, please.", "I'd like to check my PIN settings.", "I'd like to collect items.") +
                if (seer) listOf("What's a Financial Seer?") else listOf("What is this place?", "What's a Financial Wizard?")
            when (val choice = options(*choices.toTypedArray())) {
                1 -> if (Dmm2Interactions.near(player, npc)) player.openBank()
                2 -> if (Dmm2Interactions.near(player, npc)) BankPin.manage(player)
                3 -> if (Dmm2Interactions.near(player, npc)) GrandExchangeInterface.openCollectionBox(player)
                4, 5 -> {
                    if (!seer && choice == 4) {
                        chatPlayer("What is this place?")
                        chatNpc("This is a branch of the Bank of Gielinor. We have branches in many towns.", npc = id)
                        chatPlayer("And what do you do?")
                        chatNpc("We will look after your items and money for you. Leave your valuables with us if you want to keep them safe.", npc = id)
                        return@queue
                    }
                    // Transcript:Financial_Seer / Transcript:Financial_Wizard: the player first repeats the chosen question (Claude 18-11).
                    chatPlayer(if (seer) "What's a Financial Seer?" else "What's a Financial Wizard?")
                    if (seer) chatNpc("In towns elsewhere in the world, there are bankers who look after your items. Among them are Financial Wizards, who are able to access your safe deposit box on Deadman Worlds.", npc = id)
                    chatNpc(if (seer) "Although we Fremenniks have little interest in magic, I can nevertheless access your safe deposit box on this Deadman World. Would you like to do that now?"
                        else "Ah, we're special bankers who can access your safe deposit box on Deadman Worlds. Would you like to do that now?", npc = id)
                    if (options("Yes, please.", "No, thank you.") == 1) Dmm2Interactions.openSafe(player, npc)
                }
            }
        }
    }
}

Dmm2Ids.ItemId.FORTUITY_EMPTY.local?.let { id -> itemOption(id, "Charge") {
    on_item_option(id, "Charge") {
        val slot = player.getInteractingItemSlot()
        player.queue {
            if (options("Yes.", "No.", title = "Charge for 10,000,000 coins?") == 1 &&
                DeadmanTrinkets.charge(player, slot, id, true) == DeadmanTrinkets.Result.OK) {
                itemMessageBox("You charge your trinket with 10,000,000 coins.", item = Dmm2Ids.ItemId.FORTUITY.local!!)
            }
        }
    }
} }

// Reuse the underlying charge economies for physical cosmetic items; no hidden conversion to a base item in inventory.
NigelRewardStore.active?.contract?.skins?.forEach { skin ->
    val id = skin.cosmetic
    val resource = when (skin.base) {
        Items.TOXIC_STAFF_UNCHARGED, Items.TOXIC_STAFF_OF_THE_DEAD -> Items.ZULRAHS_SCALES
        in gg.rsmod.plugins.content.items.osrs.CrystalEquipment.INACTIVE_FOR,
        in gg.rsmod.plugins.content.items.osrs.CrystalEquipment.CHARGED_FOR -> Items.CRYSTAL_SHARD
        else -> null
    }
    if (resource != null) on_item_on_item(item1 = resource, item2 = id) {
        val first = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
        val second = player.attr[OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
        val slot = if (player.inventory[first]?.id == id) first else second
        DeadmanCosmetics.charge(player, slot, id, resource)
    }
    if (skin.base == Items.TOXIC_STAFF_OF_THE_DEAD) itemOption(id, "Uncharge") {
        on_item_option(id, "Uncharge") { DeadmanCosmetics.unchargeToxic(player, player.getInteractingItemSlot(), id) }
    }
    // N537 stap 3a (census 25-11): Check of the skins (Toxic staff (Deadman), the Deadman crystal armour) did nothing, held and worn;
    // the same line as the base item's Check (staff_of_the_dead / crystal plugins), read from the skin's own charges.
    val checkLine: ((Item) -> String)? = when (skin.base) {
        Items.TOXIC_STAFF_OF_THE_DEAD -> { item -> "Scales: ${gg.rsmod.plugins.content.items.osrs.StaffOfTheDead.scales(item)}" }
        in gg.rsmod.plugins.content.items.osrs.CrystalEquipment.INACTIVE_FOR,
        in gg.rsmod.plugins.content.items.osrs.CrystalEquipment.CHARGED_FOR -> { item ->
            val charges = gg.rsmod.plugins.content.items.osrs.CrystalEquipment.charges(item)
            val per = gg.rsmod.plugins.content.items.osrs.CrystalEquipment.CHARGES_PER_SHARD
            val shards = (charges + per - 1) / per
            "It holds $shards crystal shard${if (shards == 1) "" else "s"} ($charges charges)."
        }
        else -> null
    }
    // N537 stap 3a (census 25-11): Revert of the crystal armour skins and Uncharge of the Bow of Faerdhinen (c) skin did nothing.
    // Uncharge keeps the skin (the skin of the inactive bow, same unlock), like the base bow's Uncharge (osrs_bows: shards lost).
    // Revert would turn the bought skin into a plain seed; ADAPTED: it refuses with a line instead (no item is lost).
    if (skin.base == Items.BOW_OF_FAERDHINEN_C) itemOption(id, "Uncharge") {
        gg.rsmod.plugins.content.items.ItemActionGuard.selfConfirming("uncharge", id)
        on_item_option(id, "Uncharge") {
            val slot = player.getInteractingItemSlot()
            val held = player.inventory[slot]?.takeIf { it.id == id } ?: return@on_item_option
            val result = DeadmanCosmetics.state(held, Item(Items.BOW_OF_FAERDHINEN_INACTIVE))
            if (result.id == Items.BOW_OF_FAERDHINEN_INACTIVE) {
                player.message("This skin cannot be uncharged.")
                return@on_item_option
            }
            player.queue {
                if (options("Yes - the crystal shards used are lost.", "No, cancel.", title = "Revert the bow to its uncharged state?") != 1) return@queue
                if (player.inventory[slot] !== held) return@queue
                player.inventory[slot] = result
            }
        }
    }
    if (skin.base in gg.rsmod.plugins.content.items.osrs.CrystalEquipment.REVERT_SEED) itemOption(id, "Revert") {
        gg.rsmod.plugins.content.items.ItemActionGuard.selfConfirming("revert", id)
        on_item_option(id, "Revert") { player.message("A Deadman skin cannot be reverted into a crystal seed.") }
    }
    if (checkLine != null) {
        itemOption(id, "Check") {
            on_item_option(id, "Check") { player.inventory[player.getInteractingItemSlot()]?.takeIf { it.id == id }?.let { player.message(checkLine(it)) } }
        }
        if (world.definitions.getNullable(ItemDef::class.java, id)?.equipmentMenu?.any { it.equals("Check", true) } == true) {
            on_equipment_option(id, "Check") {
                EquipmentType.values().mapNotNull { player.getEquipment(it) }.firstOrNull { it.id == id }?.let { player.message(checkLine(it)) }
            }
        }
    }
}
Dmm2Ids.ItemId.FORTUITY.local?.let { id -> itemOption(id, "Uncharge") {
    on_item_option(id, "Uncharge") { DeadmanTrinkets.charge(player, player.getInteractingItemSlot(), id, false) }
} }
Dmm2Ids.ItemId.AVARICE.local?.let { id ->
    itemOption(id, "Note/Unnote") { on_item_option(id, "Note/Unnote") {
        DeadmanTrinkets.settings(player, true, player.attr[DeadmanTrinkets.NOTE_LOOT] == 0, player.attr[DeadmanTrinkets.LOOT_MIN_VALUE] ?: 0)
    } }
    itemOption(id, "Value") { on_item_option(id, "Value") {
        player.queue { val value = inputInt("Minimum loot value:"); DeadmanTrinkets.settings(player, true, player.attr[DeadmanTrinkets.NOTE_LOOT] != 0, value) }
    } }
}
Dmm2Ids.ItemId.UNDEAD.local?.let { id -> UndeadThralls.Choice.values().forEach { choice ->
    val option = when (choice) { UndeadThralls.Choice.ZUK -> "Summon Lil Zuk"; UndeadThralls.Choice.KAL -> "Summon Lil Kal"; else -> "Summon Lil Wisp" }
    itemOption(id, option) { on_item_option(id, option) { UndeadThralls.summon(player, choice) } }
} }
Dmm2Ids.ItemId.VENGEANCE.local?.let { id -> itemOption(id, "Cast") {
    on_item_option(id, "Cast") {
        if (DeadmanTrinkets.vengeance(player) == DeadmanTrinkets.Result.OK) {
            player.animate(4410); player.graphic(726, 96); player.playSound(Sfx.LUNAR_VENGENCE)
        }
    }
} }
gg.rsmod.plugins.content.items.osrs.AncientCape.assets.fabric?.let { fabric ->
    listOf(29613, 29615, 29617).mapNotNull { Dmm2Ids.item(it) }.forEach { cape ->
        on_item_on_item(item1 = fabric, item2 = cape) {
            val slot = player.inventory.getItemIndex(cape, skipAttrItems = false)
            player.queue {
                if (options("Yes, I wish to proceed.", "No, I do not wish to proceed.", title = "This process is irreversible. Are you sure you wish to proceed?") == 1)
                    NigelRewardStore.active?.craftAncientCape(player, slot, cape)
            }
        }
    }
}
Dmm2Ids.ItemId.FIRE_RUBY.local?.let { id ->
    on_item_on_obj(obj = Altar.FIRE.altar, item = id) {
        fun requirements(result: FireAmulet.Result) {
            if (result in setOf(FireAmulet.Result.LEVEL, FireAmulet.Result.INGREDIENTS)) player.message(FireAmulet.REQUIREMENTS)
        }
        val ready = FireAmulet.check(player)
        if (ready != FireAmulet.Result.OK) {
            requirements(ready)
            return@on_item_on_obj
        }
        val tile = Tile(player.tile)
        player.queue(TaskPriority.WEAK) {
            // Claude 17-11: our own 667 seq 721 + spotanim 116 = OSRS 116 byte-identical (model 3103, seq 679); the imported
            // copies (17752/3470) drew the effect green in the test client, so the native ids are used ('fix first, import where needed').
            player.animate(Anims.LVL_3_ENCHANT)
            player.graphic(Gfx.LVL_3_ENCHANT, 92)
            // Same named ruby-amulet enchant sound as the visually identical action. See PHASE5-SUPPLEMENT: inference, not an audio capture.
            player.playSound(Sfx.ENCHANT_RUBY_AMULET)
            wait(FireAmulet.CRAFT_TICKS)
            if (player.tile == tile && !player.isDead()) requirements(FireAmulet.craft(player))
        }
    }
}

fun clearSurroundings(player: Player): Boolean =
    Direction.values().filter { it != Direction.NONE }.all { player.world.collision.canStep(player.tile, it) } &&
        player.world.players.none { it !== player && it.tile.isWithinRadius(player.tile, 1) }

Dmm2Ids.ItemId.ADVANCED_WEAPONRY.local?.let { id -> itemOption(id, "Open") {
    on_item_option(id, "Open") {
        val slot = player.getInteractingItemSlot()
        if (!clearSurroundings(player)) {
            player.message("You must have nothing surrounding you to open this trinket.")
            return@on_item_option
        }
        // Claude 18-11 (lead, advice): the OSRS opening effect (scenery 49564/49565 + objectanim 10426, player pose, duration) is not
        // proven yet (PHASE7-ADVANCED-PLAN). Until it is, the trinket still works - reward and message without an invented animation -
        // instead of doing nothing at all. With a proven appearance the effect plays first.
        val appearance = DeadmanTrinkets.advancedAppearance
        val tile = Tile(player.tile)
        player.queue(TaskPriority.WEAK) {
            if (appearance != null) {
                player.faceTile(tile.transform(0, 1)); player.animate(appearance.animation)
                wait(appearance.ticks)
            }
            if (player.tile == tile && !player.isDead() &&
                DeadmanTrinkets.openAdvanced(player, slot, id, clearSurroundings(player)) { bound -> world.random.nextInt(bound) } == DeadmanTrinkets.Result.OK) {
                val reward = player.inventory[slot] ?: return@queue
                player.message("Your trinket gave you a ${reward.getDef(world.definitions).name}!")
            }
        }
    }
} }
fun chargeScytheFromRunes(player: Player, slot: Int, id: Int) {
    val held = player.inventory.rawItems.getOrNull(slot) ?: return
    val batches = minOf(player.inventory.getItemCount(Items.BLOOD_RUNE) / 300, (CorruptedWeapons.SCYTHE_CAPACITY - CorruptedWeapons.scytheCharges(held)) / 100)
    // ITEMONITEM-STIL 29-11: every outcome answers the player (fewer than 300 runes or a full scythe was silent).
    when (CorruptedWeapons.chargeScythe(player, slot, id, batches)) {
        CorruptedWeapons.Result.OK -> player.message("You add ${batches * 100} charges to your scythe.")
        CorruptedWeapons.Result.INVALID_AMOUNT ->
            player.message(
                if (CorruptedWeapons.scytheCharges(held) + 100 > CorruptedWeapons.SCYTHE_CAPACITY) "Your scythe can't hold any more charges."
                else "You need 300 blood runes for every 100 charges.",
            )
        CorruptedWeapons.Result.NO_RUNES -> player.message("You need 300 blood runes for every 100 charges.")
        else -> player.message("Nothing interesting happens.")
    }
}

// OSRS-ONTBREKEND-2012/01: every scythe pair (DMM corrupted + OSRS Scythe of Vitur / holy / sanguine), CorruptedWeapons.SCYTHE_PAIRS.
CorruptedWeapons.SCYTHE_PAIRS.forEach { (charged, empty) -> run {
    listOf(empty, charged).filter { world.definitions.getNullable(ItemDef::class.java, it) != null }.forEach { id ->
        on_item_on_item(item1 = Items.BLOOD_RUNE, item2 = id) {
            val first = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
            val second = player.attr[OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
            val slot = if (player.inventory[first]?.id == id) first else second
            chargeScytheFromRunes(player, slot, id)
        }
        // AUDIT-2612: the uncharged scythe's own "Charge" did nothing.
        itemOption(id, "Charge") { on_item_option(id, "Charge") { chargeScytheFromRunes(player, player.getInteractingItemSlot(), id) } }
        itemOption(id, "Uncharge") { on_item_option(id, "Uncharge") {
            val slot = player.getInteractingItemSlot()
            player.queue { if (options("Yes.", "No.", title = "This will destroy the remaining charges.") == 1) CorruptedWeapons.unchargeScythe(player, slot, id) }
        } }
        itemOption(id, "Check") { on_item_option(id, "Check") {
            val item = player.inventory[player.getInteractingItemSlot()] ?: return@on_item_option
            player.message("Your weapon has ${CorruptedWeapons.scytheCharges(item)} charges.")
        } }
        // N537 stap 3a (census 25-11): the wielded scythe's Check did nothing.
        if (world.definitions.getNullable(ItemDef::class.java, id)?.equipmentMenu?.any { it.equals("Check", true) } == true) {
            on_equipment_option(id, "Check") {
                val item = player.getEquipment(EquipmentType.WEAPON)?.takeIf { it.id == id } ?: return@on_equipment_option
                player.message("Your weapon has ${CorruptedWeapons.scytheCharges(item)} charges.")
            }
        }
    }
} }

// Claude 18-11: the Reward Store footer follows the Deadman Points balance while the store is open (Dmm2RewardUi.tickPoints).
on_timer(Dmm2RewardUi.POINTS_TIMER) { Dmm2RewardUi.tickPoints(player) }
