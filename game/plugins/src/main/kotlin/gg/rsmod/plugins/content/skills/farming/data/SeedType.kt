package gg.rsmod.plugins.content.skills.farming.data

import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.farming.data.blocks.Growth
import gg.rsmod.plugins.content.skills.farming.data.blocks.Harvest
import gg.rsmod.plugins.content.skills.farming.data.blocks.Plant

/**
 * Data on all the seed types (e.g., herbs, flowers, trees)
 */
enum class SeedType(
    val plant: Plant,
    val growth: Growth,
    val harvest: Harvest,
) {
    Flower(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 1,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = true,
        ),
        Harvest(
            harvestingTool = Items.SPADE,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_FLOWER,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    Allotment(
        Plant(amountToPlant = 3, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 2,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = true,
        ),
        Harvest(
            harvestingTool = Items.SPADE,
            fixedLives = false,
            harvestAnimation = Anims.DIG_SPADE,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    Herb(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 4,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = false,
            harvestAnimation = Anims.HARVEST_HERB,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    Hops(
        Plant(amountToPlant = 4, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 2,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = true,
        ),
        Harvest(
            harvestingTool = Items.SPADE,
            fixedLives = false,
            harvestAnimation = Anims.DIG_SPADE,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    Bush(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 4,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_BUSH,
            livesReplenish = true,
            liveReplenishFrequency = 4,
        ),
    ),
    FruitTree(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.Spade),
        Growth(
            growthFrequency = 32,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Secateurs,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_FRUIT,
            livesReplenish = true,
            liveReplenishFrequency = 8,
        ),
    ),
    Tree(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.Spade),
        Growth(
            growthFrequency = 8,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Secateurs,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = -1,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    Calquat(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.Spade),
        Growth(
            growthFrequency = 32,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Secateurs,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_FRUIT,
            livesReplenish = true,
            liveReplenishFrequency = 8,
        ),
    ),
    /** OSRS Wiki "Spirit sapling": twelve stages of 320 minutes (2 days and 16 hours); it is not cut or picked, only dug up. */
    SpiritTree(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.Spade),
        Growth(
            growthFrequency = 64,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Secateurs,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = -1,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    /** OSRS Wiki "Belladonna": four stages of 80 minutes, does not regrow, cured with plant cure. */
    Belladonna(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 16,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_HERB,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
    /** OSRS Wiki "Cactus (Farming)": seven stages of 80 minutes; the spines grow back one per 20 minutes (RuneLite Produce). */
    Cactus(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 16,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_FRUIT,
            livesReplenish = true,
            liveReplenishFrequency = 4,
        ),
    ),
    /** OSRS Wiki "Bittercap Mushrooms": six stages of 40 minutes, six mushrooms, does not regrow. */
    Mushroom(
        Plant(amountToPlant = 1, plantingTool = PlantingTool.SeedDibber),
        Growth(
            growthFrequency = 8,
            canDiseaseOnFirstStage = false,
            cureType = CureType.Potion,
            canBeWatered = false,
        ),
        Harvest(
            harvestingTool = null,
            fixedLives = true,
            harvestAnimation = Anims.HARVEST_HERB,
            livesReplenish = false,
            liveReplenishFrequency = null,
        ),
    ),
}
