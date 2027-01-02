package gg.rsmod.game.service.game

/**
 * SPELER-20270102-23: items whose 667 cache value differs from the OSRS value of the same item (compared with the OSRS cache,
 * 3,688 shared items). High and low alchemy, the shops and the value on death all use these, as in OSRS.
 */
object OsrsItemValues {
    val VALUES: Map<Int, Int> =
        mapOf(
            39 to 1, // Bronze arrowtips
            40 to 2, // Iron arrowtips
            41 to 6, // Steel arrowtips
            42 to 16, // Mithril arrowtips
            43 to 40, // Adamant arrowtips
            44 to 200, // Rune arrowtips
            52 to 1, // Arrow shaft
            113 to 14, // Strength potion (4)
            115 to 13, // Strength potion (3)
            117 to 13, // Strength potion (2)
            119 to 11, // Strength potion (1)
            121 to 12, // Attack potion (3)
            123 to 9, // Attack potion (2)
            125 to 6, // Attack potion (1)
            133 to 120, // Defence potion (3)
            135 to 90, // Defence potion (2)
            137 to 60, // Defence potion (1)
            199 to 13, // Grimy guam
            201 to 14, // Grimy marrentill
            203 to 15, // Grimy tarromin
            205 to 16, // Grimy harralander
            207 to 30, // Grimy ranarr
            209 to 17, // Grimy irit
            211 to 18, // Grimy avantoe
            213 to 20, // Grimy kwuarm
            215 to 22, // Grimy cadantine
            217 to 24, // Grimy dwarf weed
            219 to 25, // Grimy torstol
            227 to 2, // Vial of water
            229 to 2, // Vial
            299 to 200, // Mithril seeds
            303 to 5, // Small fishing net
            311 to 5, // Harpoon
            314 to 2, // Feather
            329 to 30, // Salmon
            331 to 30, // Raw salmon
            333 to 10, // Trout
            335 to 10, // Raw trout
            339 to 10, // Cod
            341 to 10, // Raw cod
            345 to 10, // Raw herring
            347 to 10, // Herring
            349 to 20, // Raw pike
            351 to 20, // Pike
            353 to 15, // Raw mackerel
            359 to 40, // Raw tuna
            361 to 40, // Tuna
            363 to 40, // Raw bass
            365 to 40, // Bass
            371 to 80, // Raw swordfish
            373 to 80, // Swordfish
            377 to 70, // Raw lobster
            379 to 70, // Lobster
            383 to 170, // Raw shark
            385 to 170, // Shark
            389 to 200, // Raw manta ray
            391 to 200, // Manta ray
            395 to 200, // Raw sea turtle
            397 to 200, // Sea turtle
            436 to 3, // Copper ore
            438 to 3, // Tin ore
            536 to 160, // Dragon bones
            554 to 4, // Fire rune
            555 to 4, // Water rune
            556 to 4, // Air rune
            557 to 4, // Earth rune
            558 to 3, // Mind rune
            559 to 3, // Body rune
            560 to 180, // Death rune
            561 to 180, // Nature rune
            562 to 90, // Chaos rune
            563 to 240, // Law rune
            564 to 50, // Cosmic rune
            565 to 400, // Blood rune
            566 to 300, // Soul rune
            801 to 7, // Iron thrownaxe
            802 to 26, // Steel thrownaxe
            803 to 70, // Mithril thrownaxe
            804 to 176, // Adamant thrownaxe
            805 to 440, // Rune thrownaxe
            827 to 24, // Steel javelin
            828 to 64, // Mithril javelin
            829 to 160, // Adamant javelin
            830 to 400, // Rune javelin
            863 to 3, // Iron knife
            864 to 1, // Bronze knife
            865 to 11, // Steel knife
            882 to 1, // Bronze arrow
            884 to 3, // Iron arrow
            886 to 12, // Steel arrow
            888 to 32, // Mithril arrow
            890 to 80, // Adamant arrow
            892 to 400, // Rune arrow
            946 to 6, // Knife
            950 to 30, // Silk
            958 to 50, // Grey wolf fur
            960 to 1, // Plank
            975 to 40, // Machete
            981 to 120, // Disk of returning
            985 to 100, // Tooth half of a key
            987 to 100, // Loop half of a key
            989 to 150, // Crystal key
            991 to 80, // Muddy key
            993 to 80, // Sinister key
            1007 to 2, // Cape
            1019 to 7, // Cape
            1021 to 32, // Cape
            1023 to 32, // Cape
            1027 to 32, // Cape
            1029 to 32, // Cape
            1031 to 32, // Cape
            1165 to 1056, // Black full helm
            1195 to 1632, // Black kiteshield
            1335 to 173, // Iron warhammer
            1337 to 47, // Bronze warhammer
            1339 to 640, // Steel warhammer
            1341 to 980, // Black warhammer
            1343 to 1660, // Mithril warhammer
            1345 to 4120, // Adamant warhammer
            1478 to 100, // Amulet of accuracy
            1539 to 3, // Steel nails
            1747 to 150, // Black dragonhide
            1749 to 145, // Red dragonhide
            1751 to 140, // Blue dragonhide
            1753 to 135, // Green dragonhide
            1755 to 1, // Chisel
            1759 to 2, // Ball of wool
            1785 to 2, // Glassblowing pipe
            1927 to 6, // Bucket of milk
            1933 to 10, // Pot of flour
            1942 to 1, // Potato
            1955 to 1, // Cooking apple
            1957 to 3, // Onion
            1973 to 10, // Chocolate bar
            1975 to 2, // Chocolate dust
            1982 to 4, // Tomato
            1985 to 4, // Cheese
            1993 to 1, // Jug of wine
            2003 to 20, // Stew
            2108 to 2, // Orange
            2130 to 2, // Pot of cream
            2132 to 1, // Raw beef
            2134 to 1, // Raw rat meat
            2136 to 1, // Raw bear meat
            2138 to 1, // Raw chicken
            2140 to 4, // Cooked chicken
            2142 to 4, // Cooked meat
            2219 to 120, // Premade w'm batta
            2221 to 120, // Premade t'd batta
            2223 to 120, // Premade c+t batta
            2225 to 120, // Premade fr't batta
            2227 to 120, // Premade veg batta
            2229 to 160, // Premade choc bomb
            2231 to 160, // Premade ttl
            2233 to 150, // Premade worm hole
            2235 to 150, // Premade veg ball
            2237 to 85, // Premade w'm crun'
            2239 to 85, // Premade ch' crunch
            2241 to 85, // Premade s'y crunch
            2243 to 85, // Premade t'd crunch
            2289 to 40, // Plain pizza
            2309 to 12, // Bread
            2323 to 30, // Apple pie
            2325 to 12, // Redberry pie
            2327 to 15, // Meat pie
            2347 to 1, // Hammer
            2368 to 500000, // Shield right half
            2428 to 15, // Attack potion (4)
            2432 to 150, // Defence potion (4)
            2485 to 23, // Grimy lantadyme
            2520 to 100, // Toy horsey
            2522 to 100, // Toy horsey
            2524 to 100, // Toy horsey
            2526 to 100, // Toy horsey
            2599 to 16640, // Adamant platebody (t)
            2607 to 16640, // Adamant platebody (g)
            2894 to 500, // Boots
            2896 to 500, // Robe top
            2898 to 500, // Robe bottoms
            2900 to 500, // Hat
            2902 to 500, // Gloves
            2904 to 500, // Boots
            2906 to 500, // Robe top
            2908 to 500, // Robe bottoms
            2910 to 500, // Hat
            2912 to 500, // Gloves
            2914 to 500, // Boots
            2916 to 500, // Robe top
            2918 to 500, // Robe bottoms
            2920 to 500, // Hat
            2922 to 500, // Gloves
            2924 to 500, // Boots
            2926 to 500, // Robe top
            2928 to 500, // Robe bottoms
            2930 to 500, // Hat
            2932 to 500, // Gloves
            2934 to 500, // Boots
            2936 to 500, // Robe top
            2938 to 500, // Robe bottoms
            2940 to 500, // Hat
            2942 to 500, // Gloves
            3049 to 19, // Grimy toadflax
            3051 to 21, // Grimy snapdragon
            3095 to 15, // Bronze claws
            3105 to 12, // Rock climbing boots
            3142 to 200, // Raw karambwan
            3144 to 250, // Cooked karambwan
            3190 to 80, // Bronze halberd
            3192 to 280, // Iron halberd
            3194 to 1000, // Steel halberd
            3196 to 1920, // Black halberd
            3198 to 2600, // Mithril halberd
            3200 to 6400, // Adamant halberd
            3202 to 64000, // Rune halberd
            3204 to 250000, // Dragon halberd
            3226 to 20, // Raw rabbit
            3228 to 4, // Cooked rabbit
            3363 to 5, // Thin snail
            3424 to 20, // Olive oil (3)
            3678 to 10000, // Flamtaer hammer
            3749 to 60000, // Archer helm
            3751 to 60000, // Berserker helm
            3753 to 60000, // Warrior helm
            3755 to 60000, // Farseer helm
            3759 to 250, // Fremennik cloak
            3761 to 250, // Fremennik cloak
            3763 to 250, // Fremennik cloak
            3765 to 250, // Fremennik cloak
            3767 to 250, // Fremennik shirt
            3769 to 250, // Fremennik shirt
            3771 to 250, // Fremennik shirt
            3773 to 250, // Fremennik shirt
            3775 to 250, // Fremennik shirt
            3777 to 250, // Fremennik cloak
            3779 to 250, // Fremennik cloak
            3781 to 250, // Fremennik cloak
            3783 to 250, // Fremennik cloak
            3785 to 250, // Fremennik cloak
            3787 to 250, // Fremennik cloak
            3789 to 250, // Fremennik cloak
            3791 to 500, // Fremennik boots
            3793 to 500, // Fremennik robe
            3795 to 500, // Fremennik skirt
            3797 to 500, // Fremennik hat
            3799 to 500, // Gloves
            3801 to 250, // Keg of beer
            3803 to 20, // Beer
            4627 to 500, // Bandit's brew
            4740 to 50, // Bolt rack
            4819 to 2, // Bronze nails
            4820 to 4, // Iron nails
            5014 to 600, // Mining helmet
            5024 to 500, // Woven top
            5026 to 625, // Woven top
            5028 to 650, // Woven top
            5030 to 450, // Shirt
            5032 to 600, // Shirt
            5034 to 625, // Shirt
            5036 to 550, // Trousers
            5038 to 700, // Trousers
            5040 to 750, // Trousers
            5042 to 280, // Shorts
            5044 to 360, // Shorts
            5046 to 390, // Shorts
            5048 to 350, // Skirt
            5050 to 550, // Skirt
            5052 to 625, // Skirt
            5075 to 453, // Bird's nest
            5096 to 2, // Marigold seed
            5097 to 4, // Rosemary seed
            5292 to 2, // Marrentill seed
            5293 to 3, // Tarromin seed
            5294 to 4, // Harralander seed
            5295 to 50, // Ranarr seed
            5296 to 10, // Toadflax seed
            5297 to 5, // Irit seed
            5298 to 8, // Avantoe seed
            5299 to 11, // Kwuarm seed
            5300 to 60, // Snapdragon seed
            5301 to 7, // Cadantine seed
            5302 to 9, // Lantadyme seed
            5303 to 6, // Dwarf weed seed
            5304 to 70, // Torstol seed
            5305 to 2, // Barley seed
            5306 to 5, // Jute seed
            5307 to 2, // Hammerstone seed
            5308 to 3, // Asgarnian seed
            5309 to 6, // Yanillian seed
            5318 to 2, // Potato seed
            5319 to 3, // Onion seed
            5324 to 3, // Cabbage seed
            5549 to 500, // Blood tiara
            6571 to 200000, // Uncut onyx
            6573 to 200000, // Onyx
            6693 to 200, // Crushed nest
            6705 to 8, // Potato with cheese
            6729 to 150, // Dagannoth bones
            6812 to 160, // Wyvern bones
            6914 to 100001, // Master wand
            7178 to 24, // Garden pie
            7338 to 1632, // Black shield (h2)
            8784 to 100000, // Gold leaf
            8786 to 250000, // Marble block
            8788 to 750000, // Magic stone
            8790 to 500, // Bolt of cloth
            8940 to 200, // Rum
            8941 to 200, // Rum
            9075 to 50, // Astral rune
            9194 to 1000, // Onyx bolt tips
            9629 to 550, // Tyras helm
            9634 to 500, // Vyrewatch top
            9636 to 500, // Vyrewatch legs
            9638 to 500, // Vyrewatch shoes
            9978 to 17, // Raw bird meat
            10008 to 32, // Box trap
            10010 to 20, // Butterfly net
            10025 to 600, // Magic box
            10029 to 50, // Teasing stick
            10093 to 60, // Tatty larupia fur
            10095 to 80, // Larupia fur
            10097 to 90, // Tatty graahk fur
            10099 to 120, // Graahk fur
            10101 to 120, // Tatty kyatt fur
            10103 to 160, // Kyatt fur
            10123 to 17, // Desert devil fur
            10330 to 50800, // Third-age range top
            10332 to 50600, // Third-age range legs
            10334 to 50400, // Third-age range coif
            10336 to 50500, // Third-age vambraces
            10338 to 50800, // Third-age robe top
            10340 to 50600, // Third-age robe
            10342 to 50400, // Third-age mage hat
            10344 to 50500, // Third-age amulet
            10814 to 2, // Hair
            11328 to 2, // Leaping trout
            11330 to 3, // Leaping salmon
            11332 to 4, // Leaping sturgeon
            13355 to 2, // Left eyepatch
            19320 to 200000, // Third-age druidic robe
            19451 to 4000, // Bandos vambraces
            19480 to 10, // Lumber yard teleport
            25520 to 10000, // Sigil of the abyss
            25528 to 20000, // Sigil of the forager
            25550 to 20000, // Sigil of preservation
            25552 to 20000, // Sigil of prosperity
            25556 to 30000, // Sigil of revoked limitation
            25580 to 10000, // Sigil of the rampart
            25582 to 10000, // Sigil of deception
            25588 to 20000, // Sigil of binding
            25596 to 20000, // Sigil of versatility
            25610 to 20000, // Sigil of the serpent
            25616 to 30000, // Sigil of remote storage
            25628 to 20000, // Sigil of the fortune farmer
            25630 to 30000, // Sigil of the guardian angel
            25722 to 20000, // Sigil of the feral fighter
        )
}
