package gg.rsmod.plugins.content.skills.fletching.whittling

import gg.rsmod.plugins.api.cfg.Items

enum class WhittleItem(
    val product: Int,
    val amount: Int = 1,
    val levelRequirement: Int,
    val experience: Double,
    val itemName: String = "",
    /** Highest amount per log; above [amount] = random amount..maxAmount (OSRS ogre arrow shafts 2-6). */
    val maxAmount: Int = amount,
) {
    ARROW_SHAFT_15(
        product = Items.ARROW_SHAFT,
        amount = 15,
        levelRequirement = 1,
        experience = 5.0,
        itemName = "Arrow shafts<br>(Set of 15)",
    ),
    SHORTBOW_U(product = Items.SHORTBOW_U, levelRequirement = 5, experience = 5.0, itemName = "Short Bow"),
    LONGBOW_U(product = Items.LONGBOW_U, levelRequirement = 10, experience = 10.0, itemName = "Long Bow"),
    WOODEN_STOCK(product = Items.WOODEN_STOCK, levelRequirement = 9, experience = 6.0, itemName = "Crossbow Stock"),

    OAK_SHORTBOW_U(product = Items.OAK_SHORTBOW_U, levelRequirement = 20, experience = 16.5, itemName = "Oak shortbow"),
    OAK_LONGBOW_U(product = Items.OAK_LONGBOW_U, levelRequirement = 25, experience = 25.0, itemName = "Oak longbow"),
    OAK_STOCK(product = Items.OAK_STOCK, levelRequirement = 24, experience = 16.0, itemName = "Crossbow Stock"),

    // OSRS Wiki + 2009scape CraftItemWithLogScript.kt#L52: 2-6 ogre arrow shafts per achey log.
    OGRE_ARROW_SHAFT(
        product = Items.OGRE_ARROW_SHAFT,
        amount = 2,
        maxAmount = 6,
        levelRequirement = 5,
        experience = 6.4,
        itemName = "Ogre arrow shafts",
    ),
    UNSTRUNG_COMP_BOW(
        product = Items.UNSTRUNG_COMP_BOW,
        levelRequirement = 30,
        experience = 45.0,
        itemName = "Unstrung comp bow",
    ),

    WILLOW_SHORTBOW_U(
        product = Items.WILLOW_SHORTBOW_U,
        levelRequirement = 35,
        experience = 33.3,
        itemName = "Willow shortbow",
    ),
    WILLOW_LONGBOW_U(
        product = Items.WILLOW_LONGBOW_U,
        levelRequirement = 40,
        experience = 41.5,
        itemName = "Willow longbow",
    ),
    WILLOW_STOCK(product = Items.WILLOW_STOCK, levelRequirement = 39, experience = 22.0, itemName = "Crossbow Stock"),

    TEAK_STOCK(product = Items.TEAK_STOCK, levelRequirement = 46, experience = 27.0, itemName = "Crossbow Stock"),

    // DONORS-HERCONTROLE-ALLES-1712: javelin shafts from normal logs were missing (arrow shafts from oak..magic: live-chat 18-12
    // teruggedraaid, 45/60 shafts geven winst tegen de GE-huisprijs; prijs = eigenaar beslist)
    // (friendscape FletchingTables.kt CUTTING rows = OSRS Wiki recipe bucket: oak 30 @15/10xp ... magic 90 @75/30xp,
    // javelin shafts 15 @3/5xp).
    JAVELIN_SHAFT_15(
        product = Items.JAVELIN_SHAFT,
        amount = 15,
        levelRequirement = 3,
        experience = 5.0,
        itemName = "Javelin shafts<br>(Set of 15)",
    ),

    MAPLE_SHORTBOW_U(
        product = Items.MAPLE_SHORTBOW_U,
        levelRequirement = 50,
        experience = 50.0,
        itemName = "Maple shortbow",
    ),
    MAPLE_LONGBOW_U(
        product = Items.MAPLE_LONGBOW_U,
        levelRequirement = 55,
        experience = 58.3,
        itemName = "Maple longbow",
    ),
    MAPLE_STOCK(product = Items.MAPLE_STOCK, levelRequirement = 54, experience = 32.0, itemName = "Crossbow Stock"),

    MAHOGANY_STOCK(
        product = Items.MAHOGANY_STOCK,
        levelRequirement = 61,
        experience = 41.0,
        itemName = "Crossbow Stock",
    ),

    YEW_SHORTBOW_U(product = Items.YEW_SHORTBOW_U, levelRequirement = 65, experience = 67.5, itemName = "Yew shortbow"),
    YEW_LONGBOW_U(product = Items.YEW_LONGBOW_U, levelRequirement = 70, experience = 75.0, itemName = "Yew longbow"),
    YEW_STOCK(product = Items.YEW_STOCK, levelRequirement = 69, experience = 50.0, itemName = "Crossbow Stock"),

    MAGIC_SHORTBOW_U(
        product = Items.MAGIC_SHORTBOW_U,
        levelRequirement = 80,
        experience = 83.3,
        itemName = "Magic shortbow",
    ),
    MAGIC_LONGBOW_U(
        product = Items.MAGIC_LONGBOW_U,
        levelRequirement = 85,
        experience = 91.5,
        itemName = "Magic longbow",
    ),

    // OSRS-IMPORT dragon crossbow (OSRS Wiki "Dragon crossbow", fetched 2026-09-16): "cut a magic stock for the
    // crossbow from magic logs, granting 70 Fletching experience"; "Dragon crossbows can be made ... at level 78".
    MAGIC_STOCK(product = Items.MAGIC_STOCK, levelRequirement = 78, experience = 70.0, itemName = "Crossbow Stock"),
    ;

    val amountRange: IntRange get() = amount..maxOf(amount, maxAmount)
}
