package gg.rsmod.game.action

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute

/**
 * This class is responsible for handling armor equip and unequip related
 * actions.
 *
 * @author Tom <rspsmods@gmail.com>
 */
object EquipAction {
    // Temporary way of loading skill names until we figure out the best solution.
    //  1) We can have a map of <skill, name> and populate it via plugins
    //  2) Execute a plugin when skill requirement is not met that will handle
    //      the messages
    //  3) Load skill names via external configs which would be used throughout
    //      the game and plugins module
    val SKILL_NAMES =
        arrayOf(
            "attack",
            "defence",
            "strength",
            "constitution",
            "ranged",
            "prayer",
            "magic",
            "cooking",
            "woodcutting",
            "fletching",
            "fishing",
            "firemaking",
            "crafting",
            "smithing",
            "mining",
            "herblore",
            "agility",
            "thieving",
            "slayer",
            "farming",
            "runecrafting",
            "hunter",
            "construction",
            "summoning",
        )

    /**
     * All possible results when trying to equip or unequip an item.
     */
    enum class Result {
        /**
         * The item could not be equipped.
         */
        UNHANDLED,

        /**
         * The item equip was handled by plugins, i.e a requirement was not met.
         */
        PLUGIN,

        /**
         * No free space, either in inventory or equipment, to equip item.
         */
        NO_FREE_SPACE,

        /**
         * Failed to meet skill requirements.
         */
        FAILED_REQUIREMENTS,

        /**
         * The item was equipped or unequipped successfully.
         */
        SUCCESS,

        /**
         * Item interaction could not be handled.
         */
        INVALID_ITEM,
    }

    /** Debug toolkit: every equip with its result; a refusal other than a plugin's own message is a PROBLEM with the reason. */
    fun equip(
        p: Player,
        item: Item,
        inventorySlot: Int = -1,
    ): Result {
        p.recordAction()
        val action = gg.rsmod.game.model.GearTrace.equip(p, item.id, "equip")
        val result = gg.rsmod.game.model.GearTrace.within(action) { equipInner(p, item, inventorySlot) }
        gg.rsmod.game.model.GearTrace.equipResult(p, action, result.name)
        traceResult(p, "equip", item.id, result)
        return result
    }

    private fun traceResult(
        p: Player,
        what: String,
        item: Int,
        result: Result,
    ) {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "$what ${p.username} item=$item result=$result" }
        if (result == Result.UNHANDLED || result == Result.INVALID_ITEM) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "$what of item $item by ${p.username} failed: $result (no handler / not wearable)" }
        }
    }

    private fun equipInner(
        p: Player,
        item: Item,
        inventorySlot: Int = -1,
    ): Result {
        val def = p.world.definitions.get(ItemDef::class.java, item.id)
        val plugins = p.world.plugins

        // Resets interaction when an item is equipped.
        // This logic does not apply to un-equipping items.
        // RC-1: switching gear mid-fight keeps attacking the same target.
        p.resetInteractions(preserveCombat = true)

        if (def.equipSlot < 0) {
            if (plugins.executeItem(p, item.id, 2)) {
                return Result.PLUGIN
            }
            return Result.UNHANDLED
        }

        if (!plugins.executeEquipItemRequirement(p, item.id)) {
            return Result.PLUGIN
        }

        // Audit D-15: an item broken on a PvP death can't be worn until it is repaired.
        if ((item.attr[ItemAttribute.BROKEN] ?: 0) > 0) {
            p.writeMessage("This item is broken. Perdu at the Grand Exchange can repair it.")
            return Result.FAILED_REQUIREMENTS
        }

        val levelRequirements = def.skillReqs
        if (levelRequirements != null) {
            for (entry in levelRequirements.entries) {
                val skill = entry.key.toInt()
                val level = entry.value

                if (p.skills.getMaxLevel(skill) < level) {
                    val skillName = SKILL_NAMES[skill]
                    val prefix = if ("aeiou".indexOf(Character.toLowerCase(skillName[0])) != -1) "an" else "a"
                    p.writeMessage("You are not high enough level to use this item.")
                    p.writeMessage("You need to have $prefix $skillName level of $level.")
                    return Result.FAILED_REQUIREMENTS
                }
            }
        }

        val equipSlot = def.equipSlot
        val equipType = def.equipType

        val replace = p.equipment[equipSlot]
        val stackable = def.stackable

        /*
         * If [item] is stackable and the player has the item equipped already,
         * we add the amount as much as we can.
         */
        if (stackable && replace?.id == item.id) {
            val add = Math.min(item.amount, Int.MAX_VALUE - replace.amount)
            if (add <= 0) {
                p.writeMessage("You don't have enough free equipment space to do that.")
                return Result.NO_FREE_SPACE
            }
            if (inventorySlot != -1) {
                val transaction =
                    p.inventory.remove(
                        item.id,
                        amount = add,
                        assureFullRemoval = false,
                        beginSlot = inventorySlot,
                    )
                if (transaction.completed == 0) {
                    return Result.INVALID_ITEM
                }
                p.equipment[equipSlot] = Item(replace.id, transaction.completed + replace.amount)
            } else {
                p.equipment[equipSlot] = Item(replace.id, add + replace.amount)
            }
            plugins.executeEquipSlot(p, equipSlot)
            plugins.executeEquipItem(p, replace.id)
        } else {
            /*
             * A list of equipment slots that should be unequipped when [item] is
             * equipped.
             */
            val unequip = arrayListOf(equipSlot)

            if (equipType != -1 && equipType != equipSlot) {
                /*
                 * [gg.rsmod.game.fs.def.ItemDef.equipType] counts as a 'secondary'
                 * equipment slot, which should be unequipped as well.
                 *
                 * For example, 2h swords have an equipment type of 5, which is also
                 * the equipment slot of shields.
                 */
                unequip.add(equipType)
            }

            /*
             * We check the already-equipped items and see if any of them have an
             * equipment *type* equal to the equipment slot of [item]. This is so
             * that items like shields will make sure 2h swords are unequipped even
             * though shields don't have a 'secondary' equipment slot (equipment type).
             */
            for (i in 0 until p.equipment.capacity) {
                val equip = p.equipment[i] ?: continue
                val otherDef = p.world.definitions.get(ItemDef::class.java, equip.id)
                if (otherDef.equipType == equipSlot && otherDef.equipType != 0) {
                    unequip.add(i)
                }
            }

            // Audit finding 9 remainder: refuse the whole swap if any slot it would displace is
            // blocked (e.g. Practice PvP temp gear) - checked before anything is touched, so a
            // blocked slot can never be left in an inconsistent state.
            if (unequip.any { slot -> p.equipment[slot] != null && !plugins.canUnequipSlot(p, slot) }) {
                return Result.PLUGIN
            }

            val spaceRequired = unequip.filter { slot -> p.equipment[slot] != null }.size - 1
            if (p.inventory.freeSlotCount < spaceRequired) {
                p.writeMessage("You don't have enough free inventory space to do that.")
                return Result.NO_FREE_SPACE
            }

            val newEquippedItem = Item(item)

            if (inventorySlot == -1 ||
                p.inventory.remove(item.id, item.amount, beginSlot = inventorySlot).hasSucceeded()
            ) {
                var initialSlot = inventorySlot

                /*
                 * If the item being equipped it stackable and replacing an item
                 * already equipped, we want to see if the item being replaced already
                 * occupies a space in the player's inventory - if so we want to add
                 * the item to that stack if possible. If the stack is too big, we
                 * don't equip the new item and let the player know of this issue.
                 */
                if (stackable && replace != null) {
                    val maxAmount = Int.MAX_VALUE - p.inventory.getItemCount(replace.id)
                    if (replace.amount > maxAmount) {
                        if (inventorySlot != -1) {
                            p.inventory.add(item.id, newEquippedItem.amount, beginSlot = inventorySlot)
                        }
                        p.writeMessage("You don't have enough free inventory space to do that.")
                        return Result.NO_FREE_SPACE
                    }
                    if (maxAmount != Int.MAX_VALUE) {
                        initialSlot = p.inventory.getItemIndex(replace.id, skipAttrItems = true)
                    }
                }

                /*
                 * Unequip any overlapping items.
                 */
                unequip.forEach { slot ->
                    val equipment = p.equipment[slot] ?: return@forEach
                    val equipmentId = equipment.id

                    // A move, not a creation (audit E-06, as the bank and trade): with the creation redirect a worn charged
                    // weapon swapped out (a Toxic staff of the dead under a crossbow switch) became its uncharged id and the
                    // charges were copied onto that (intro scene 2026-10-08, ledger -1 x22763 +1 x22761).
                    val transaction =
                        p.inventory.add(
                            equipment.id,
                            equipment.amount,
                            beginSlot =
                                if (initialSlot !=
                                    -1
                                ) {
                                    initialSlot
                                } else {
                                    0
                                },
                            applyCreationRedirect = false,
                        )
                    transaction.items
                        .firstOrNull()
                        ?.item
                        ?.copyAttr(equipment)
                    initialSlot = -1

                    /*
                     * The item in equipSlot will be removed afterwards, so don't
                     * remove it here!
                     */
                    if (slot != equipSlot) {
                        p.equipment[slot] = null
                    }
                    onItemUnequip(p, equipmentId, slot)
                }

                p.equipment[equipSlot] = newEquippedItem
                plugins.executeEquipSlot(p, equipSlot)
                plugins.executeEquipItem(p, newEquippedItem.id)
            }
        }
        return Result.SUCCESS
    }

    fun unequip(
        p: Player,
        equipmentSlot: Int,
    ): Result {
        p.recordAction()
        val itemId = p.equipment[equipmentSlot]?.id ?: -1
        val action = gg.rsmod.game.model.GearTrace.equip(p, itemId, "unequip")
        val result = gg.rsmod.game.model.GearTrace.within(action) { unequipInner(p, equipmentSlot) }
        gg.rsmod.game.model.GearTrace.equipResult(p, action, result.name)
        traceResult(p, "unequip", itemId, result)
        return result
    }

    private fun unequipInner(
        p: Player,
        equipmentSlot: Int,
    ): Result {
        val item = p.equipment[equipmentSlot] ?: return Result.INVALID_ITEM

        // Audit finding 9 remainder: same guard as the swap path in [equip] - this is the other
        // real route into a player's inventory for whatever is currently in [equipmentSlot].
        if (!p.world.plugins.canUnequipSlot(p, equipmentSlot)) {
            return Result.PLUGIN
        }

        // A move (audit E-06): the worn item keeps its id and its attributes are copied below.
        val addition = p.inventory.add(item.id, item.amount, assureFullInsertion = false, applyCreationRedirect = false)

        if (addition.completed == 0) {
            p.writeMessage("You don't have enough free space to do that.")
            return Result.NO_FREE_SPACE
        }

        if (addition.getLeftOver() == 0) {
            addition.items
                .firstOrNull()
                ?.item
                ?.copyAttr(item)
            p.equipment[equipmentSlot] = null
        } else {
            val leftover = Item(item, addition.getLeftOver())
            p.equipment[equipmentSlot] = leftover
        }

        onItemUnequip(p, item.id, equipmentSlot)
        return Result.SUCCESS
    }

    fun onItemUnequip(
        p: Player,
        item: Int,
        slot: Int,
    ) {
        p.world.plugins.executeUnequipItem(p, item)
        p.world.plugins.executeUnequipSlot(p, slot)
    }
}
