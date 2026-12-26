package gg.rsmod.plugins.content.mechanics.removed

/**
 * GE-REWARDS-2612 (owner 2026-12-26: "ja eerst alle items van de grand exchange"): items no boss, shop, clue or quest gives, kept for the
 * 78 Member / 78 Legendary rewards and the Donator items. The Grand Exchange house sold them all the same: the god bows from its search
 * for their cache value of 120,001 coins, the rest through `::ge_buy` (Completionist cape 5,000,000, the 2011 outfits 1 coin).
 *
 * GE-only block via [RemovedItems.NOT_EXCHANGEABLE_IDS]: no house, no player offers, not in the GE search. Copies players hold stay
 * theirs, and trading, death and the items themselves are unchanged. The noted forms follow through [RemovedItems.isExchangeBlocked].
 */
object RewardOnlyItems {
    val IDS: Set<Int> =
        setOf(
            19143, // Saradomin bow
            19146, // Guthix bow
            19149, // Zamorak bow
            20744, 20764, // Veteran hood
            20745, 20763, // Veteran cape
            20746, 20765, // Classic cape
            20748, 20749, 20769, 20771, // Completionist cape
            20750, 20766, // Classic hood
            20752, 20753, 20770, 20772, // Completionist hood
            20727, // Sunbeam crown
            20728, // Icicle crown
            20929, // Ornate katana
            20949, // Red robin hood hat
            20950, // Yellow robin hood hat
            20951, // Blue robin hood hat
            20952, // White robin hood hat
            22314, // Gorilla mask
            20953, // Dervish headdress
            20954, // Saxon headdress
            20955, // Eastern headdress
            20956, 21178, 21180, 21182, 21184, 21186, 21218, 21220, 21222, 21224, 21226, 21873, // Samba headdress
            20970, 20972, 20974, 20976, 20978, 21870, // Dervish head wrap
            20980, 20982, 20984, 20986, 20988, 21020, 21022, 21024, 21026, 21028, // Dervish robe
            20990, 20992, 20994, 20996, 20998, // Dervish trousers
            21000, 21002, 21004, 21006, 21008, 21040, 21042, 21044, 21046, 21048, // Dervish shoes
            21010, 21012, 21014, 21016, 21018, // Dervish hood
            21030, 21032, 21034, 21036, 21038, // Dervish skirt
            21050, 21871, // Eastern knot
            21052, 21054, 21056, 21058, 21060, // Eastern robe
            21062, 21064, 21066, 21068, 21070, // Eastern trousers
            21072, 21096, 21098, 21100, 21102, 21104, // Eastern sandals
            21074, // Eastern bun
            21076, 21078, 21080, 21082, 21084, // Eastern kimono
            21086, 21088, 21090, 21092, 21094, // Eastern skirt
            21106, 21108, 21110, 21112, 21114, 21146, 21148, 21150, 21152, 21154, 21872, // Saxon ringlet
            21116, 21118, 21120, 21122, 21124, // Saxon shirt
            21126, 21128, 21130, 21132, 21134, // Saxon trousers
            21136, 21138, 21140, 21142, 21144, 21176, // Saxon shoes
            21156, 21158, 21160, 21162, 21164, // Saxon top
            21166, 21168, 21170, 21172, 21174, // Saxon skirt
            21188, 21190, 21192, 21194, 21196, 21228, 21230, 21232, 21234, 21236, // Samba top
            21198, 21200, 21202, 21204, 21206, 21238, 21240, 21242, 21244, 21246, // Samba loincloth
            21208, 21210, 21212, 21214, 21216, 21248, // Samba sandals
            21887, 21889, 21891, 21893, 21895, // Theatrical hat
            21897, 21899, 21901, 21903, 21905, 21937, 21939, 21941, 21943, 21945, // Theatrical tunic
            21907, 21909, 21911, 21913, 21915, // Theatrical trousers
            21917, 21919, 21921, 21923, 21925, 21957, 21959, 21961, 21963, 21965, // Theatrical shoes
            21927, 21929, 21931, 21933, 21935, // Theatrical earrings
            21947, 21949, 21951, 21953, 21955, // Theatrical skirt
            21967, 21969, 21971, 21973, 21975, // Pharaoh nemes
            21977, 21979, 21981, 21983, 21985, // Pharaoh ankh
            21987, 21989, 21991, 21993, 21995, 22027, 22029, 22031, 22033, 22035, // Pharaoh shendyt
            21997, 21999, 22001, 22003, 22005, 22037, 22039, 22041, 22043, 22045, // Pharaoh sandals
            22007, 22009, 22011, 22013, 22015, // Pharaoh bun
            22017, 22019, 22021, 22023, 22025, // Pharaoh top
            22047, 22049, 22051, 22053, 22055, // Changshan hat
            22057, 22059, 22061, 22063, 22065, // Changshan jacket
            22067, 22069, 22071, 22073, 22075, // Changshan trousers
            22077, 22079, 22081, 22083, 22085, // Changshan shoes
            22087, 22089, 22091, 22093, 22095, // Cheongsam headdress
            22097, 22099, 22101, 22103, 22105, // Cheongsam top
            22107, 22109, 22111, 22113, 22115, // Cheongsam skirt
            22117, 22119, 22121, 22123, 22125, // Cheongsam shoes
            22127, 22129, 22131, 22133, 22135, 22167, 22169, 22171, 22173, 22175, // Silken pagri
            22137, 22139, 22141, 22143, 22145, 22177, 22179, 22181, 22183, 22185, // Silken top
            22147, 22149, 22151, 22153, 22155, // Silken trousers
            22157, 22159, 22161, 22163, 22165, 22197, 22199, 22201, 22203, 22205, // Silken boots
            22187, 22189, 22191, 22193, 22195, // Silken skirt
        )
}
