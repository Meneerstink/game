package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.plugins.content.quests.finishedQuest
import gg.rsmod.plugins.content.quests.impl.CooksAssistant


val cookingData = CookingData.values
val cookingDefinitions = CookingData.cookingDefinitions

val rawIds = cookingData.map { data -> data.raw }.toSet()

val cookingObjects =
    arrayOf(
        Objs.CLAY_OVEN,
        Objs.FIREPIT_12285,
        Objs.FIREPIT_13528,
        Objs.FIREPIT_WITH_HOOK_13529,
        Objs.SMALL_OVEN_13533,
        Objs.FIREPIT_WITH_POT_13531,
        Objs.LARGE_OVEN_13536,
        Objs.STEEL_RANGE_13539,
        Objs.FANCY_RANGE_13542,
        Objs.RANGE,
        Objs.FIRE_2732,
        Objs.COOKING_RANGE,
        Objs.RANGE_3039,
        Objs.FIRE_3769,
        Objs.FIRE_4265,
        Objs.FIRE_4266,
        Objs.FIRE_5249,
        Objs.FIRE_5499,
        Objs.FIRE_5631,
        Objs.WRECKAGE,
        Objs.FIRE_5981,
        Objs.RANGE_9682,
        Objs.FIRE_10433,
        Objs.FIRE_11404,
        Objs.FIRE_11405,
        Objs.FIRE_11406,
        Objs.FIRE_12796,
        Objs.FIRE_13337,
        Objs.FIRE_13881,
        Objs.FIRE_14169,
        Objs.RANGE_14919,
        69201, // Great Kourend (OSRS map import)
        62720, 62875, 67838, 67870, 68817, 69380, 72994, // AUDIT-2612: the other ranges and ovens of the Kourend import
        Objs.GNOME_COOKER, // AUDIT-2612: Grand Tree, first floor (next to Hudo)
        Objs.FIRE_15156,
        Objs.FIRE_20000,
        Objs.FIRE_20001,
        Objs.FIRE_21620,
        Objs.RANGE_22713,
        Objs.RANGE_22714,
        Objs.FIRE_23046,
        Objs.RANGE_24283,
        Objs.RANGE_24284,
        Objs.FIRE_25155,
        Objs.FIRE_25156,
        Objs.FIRE_25465,
        Objs.RANGE_25730,
        Objs.FIRE_27297,
        Objs.FIRE_29139,
        Objs.FIRE_32099,
        Objs.RANGE_33500,
        Objs.RANGE_34495,
        Objs.RANGE_34546,
        Objs.RANGE_36973,
        Objs.FIRE_37597,
        Objs.RANGE_37629,
        Objs.RANGE_45319,
        Objs.FIRE_37726,
        Objs.COOKING_RANGE_4172,
        Objs.COOKING_RANGE_5275,
        Objs.COOKING_RANGE_8750,
        Objs.COOKING_RANGE_16893,
        Objs.COOKING_RANGE_34565,
        Objs.STOVE,
        Objs.STOVE_9086,
        Objs.STOVE_9087,
        Objs.STOVE_12269,
        Objs.STOVE_SPACE,
        Objs.GOBLIN_STOVE,
        Objs.GOBLIN_STOVE_25441,
        Objs.FIREPLACE,
        Objs.FIREPLACE_2725,
        Objs.FIREPLACE_2726,
        Objs.FIREPLACE_4650,
        Objs.FIREPLACE_5165,
        Objs.FIREPLACE_6093,
        Objs.FIREPLACE_6094,
        Objs.FIREPLACE_6095,
        Objs.FIREPLACE_6096,
        Objs.FIREPLACE_8712,
        Objs.FIREPLACE_9439,
        Objs.FIREPLACE_9440,
        Objs.FIREPLACE_9441,
        Objs.FIREPLACE_10824,
        Objs.FIREPLACE_17640,
        Objs.FIREPLACE_17641,
        Objs.FIREPLACE_17642,
        Objs.FIREPLACE_17643,
        Objs.FIREPLACE_18039,
        Objs.FIREPLACE_24285,
        Objs.FIREPLACE_24329,
        Objs.FIREPLACE_27251,
        Objs.FIREPLACE_33498,
        Objs.FIREPLACE_35449,
        Objs.FIREPLACE_36815,
        Objs.FIREPLACE_36816,
        Objs.RANGE_52576,
        // 2-1-2027, every placed range, fire and fireplace tried with a bot; RuneScape Wiki "Range" (January 2012) names the first six.
        21302, // Neitiznot clay oven
        40110, // Port Sarim, south of Grum's Gold Exchange
        47633, // Draynor Manor
        24313, // Varrock Castle kitchen
        49035, // Fishing Guild
        9374, // the sulphur vents of the TzHaar City
        18170, 41264, 42345, 42476, // a clay oven, two ranges and a stove
        46416, // the fires at Edgeville Monastery and in Lumbridge Swamp
        23963, 40195, 42350, 47573, 60108, 62632, // fireplaces and a hearth ("Fireplaces can also be utilised to cook food")
    )

rawIds.forEach {
    val item = it
    on_item_on_obj(cookingObjects, item = item) {
        val usingFire =
            player.world.definitions
                .get(
                    ObjectDef::class.java,
                    player.getInteractingGameObj().id,
                ).name
                .contains("Fire")

        if (player.getInteractingGameObj().id == 114 && !player.finishedQuest(CooksAssistant)) {
            player.message("You need to ask the Cook his permission to use this stove.")
            return@on_item_on_obj
        }
        // AUDIT-2612: one piece of raw meat on a range skipped the choice between cooking it and drying it into sinew.
        val sinewToo = !usingFire && cookingDefinitions[item]?.secondaryCooked == Items.SINEW
        if (player.inventory.getItemCount(item) == 1 && item != Items.RAW_KARAMBWAN && !sinewToo) {
            cookItem(player, item, 1)
            return@on_item_on_obj
        }
        player.queue {
            if (sinewToo) {
                val itemsToCook = arrayOf(item, Items.SINEW)

                produceItemBox(
                    *itemsToCook.toIntArray(),
                    option = SkillDialogueOption.COOK,
                    title = "Choose what to cook,<br>then click on the item to begin.",
                    logic = { chosenItem, amount ->
                        cookItem(player, chosenItem, amount)
                    },
                )
            } else if (item == Items.RAW_KARAMBWAN) {
                // SKILLS-OSRS-GATEN/08: OSRS offers the thorough cook and the poison karambwan.
                produceItemBox(
                    Items.COOKED_KARAMBWAN,
                    Items.POISON_KARAMBWAN,
                    option = SkillDialogueOption.COOK,
                    title = "Choose what to cook,<br>then click on the item to begin.",
                    logic = { chosenItem, amount -> cookItem(player, chosenItem, amount) },
                )
            } else {
                produceItemBox(
                    item,
                    option = SkillDialogueOption.COOK,
                    title = "Choose how many you wish to cook,<br>then click on the item to begin.",
                    logic = ::cookItem,
                )
            }
        }
    }
}

on_item_on_obj(cookingObjects, item = Items.RAW_OOMLIE) {
    if (player.getInteractingGameObj().id == 114 && !player.finishedQuest(CooksAssistant)) {
        player.message("You need to ask the Cook his permission to use this stove.")
        return@on_item_on_obj
    }
    player.queue {
        if (player.inventory.getItemCount(Items.RAW_OOMLIE) == 1) {
            CookingAction.burnOomlie(this, 1)
        } else {
            produceItemBox(
                Items.RAW_OOMLIE,
                option = SkillDialogueOption.COOK,
                title = "Choose how many you wish to cook,<br>then click on the item to begin.",
                logic = { _, amount -> player.queue { CookingAction.burnOomlie(this, amount) } },
            )
        }
    }
}

fun cookItem(
    player: Player,
    chosenItem: Int,
    amount: Int,
) {
    val (cookingDef, cookSecondary) =
        when (chosenItem) {
            Items.SINEW -> cookingDefinitions.values.firstOrNull { it.secondaryCooked == Items.SINEW && player.inventory.contains(it.raw) } to true
            Items.COOKED_KARAMBWAN -> CookingData.KARAMBWAN to false
            Items.POISON_KARAMBWAN -> CookingData.POISON_KARAMBWAN to false
            else -> cookingDefinitions[chosenItem] to false
        }
    cookingDef?.let { def -> player.queue { CookingAction.cook(this, def, amount, cookSecondary) } }
}

// AUDIT-2612: seaweed only burned on the plain "Cooking range" and "Stove" objects (objs/cookingrange, now here), not on the ranges of
// Catherby, Varrock and Al Kharid or on a fire; swamp weed and edible seaweed not at all. OSRS Wiki "Soda ash".
val seaweeds = intArrayOf(Items.SEAWEED, Items.EDIBLE_SEAWEED, Items.SWAMP_WEED)
val ashObjects = (cookingObjects.toSet() + setOf(Objs.COOKING_RANGE_2859, Objs.STOVE_42476, Objs.STOVE_43071, Objs.STOVE_45316)).toIntArray()

seaweeds.forEach { weed ->
    ashObjects.forEach { obj ->
        on_item_on_obj(obj = obj, item = weed) {
            val fire = player.world.definitions.get(ObjectDef::class.java, obj).name.contains("Fire")
            val count = player.inventory.getItemCount(weed)
            if (count <= 1) {
                burnSeaweed(player, weed, 1, fire)
            } else {
                player.queue {
                    produceItemBox(
                        weed,
                        title = "Choose how many you wish to cook,<br>then click on the item to begin.",
                        maxItems = count,
                        logic = { item, amount -> burnSeaweed(this, item, amount, fire) },
                    )
                }
            }
        }
    }
}

fun burnSeaweed(
    player: Player,
    weed: Int,
    amount: Int,
    fire: Boolean,
) {
    val inventory = player.inventory
    player.lockingQueue {
        repeat(amount) {
            if (!inventory.remove(weed, assureFullRemoval = true).hasSucceeded()) {
                player.animate(Anims.RESET)
                return@lockingQueue
            }
            player.animate(if (fire) Anims.COOK_FIRE else Anims.COOK_RANGE)
            player.playSound(Sfx.FRY)
            inventory.add(Items.SODA_ASH, assureFullInsertion = true)
            player.filterableMessage("You burn the seaweed to soda ash.")
            player.addXp(Skills.COOKING, xp = 1.0)
            wait(3)
        }
    }
}
