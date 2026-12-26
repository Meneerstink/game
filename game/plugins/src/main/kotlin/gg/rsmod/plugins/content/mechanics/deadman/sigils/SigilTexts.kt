package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBalance as B

/** In-game descriptions shared by Examine, Inspect, Attuned Sigils and Nigel's store. */
object SigilTexts {
    private val TEXT: Map<Int, String> =
        mapOf(
            // Sigil of Consistency
            1 to
                "Your attacks deal +${B.CONSISTENCY_DAMAGE} damage against monsters only.",
            // Sigil of Deft Strikes
            2 to
                "Gain +${B.DEFT_STRIKES_ACCURACY}% accuracy in all combat styles against monsters.",
            // Sigil of Enhanced Harvest
            3 to
                "Each resource gathered from Mining, Fishing, Woodcutting or Farming has a ${B.percent(B.ENHANCED_HARVEST_CHANCE)}% chance to give one extra. Does not stack with the Forager.",
            // Sigil of Exaggeration
            4 to
                "Your non-combat skills are boosted by +${B.EXAGGERATION_BOOST} while attuned.",
            // Sigil of Mobility
            5 to
                "Teleports do not consume runes and do not grant any XP.",
            // Sigil of Resilience
            6 to
                "Hitpoints regenerate ${B.RESILIENCE_RATE}x faster.",
            // Sigil of Resistance
            7 to
                "Take ${B.RESISTANCE_REDUCTION}% less combat damage from monsters. Does not stack with Titanium.",
            // Sigil of Sustenance
            8 to
                "Have a ${B.percent(B.SUSTENANCE_CHANCE)}% chance to save the secondary ingredient when mixing potions.",
            // Sigil of The Well Fed
            9 to
                "Outside player combat, have a ${B.percent(B.WELL_FED_CHANCE)}% chance to double healing from food or potions.",
            // Sigil of the Abyss
            10 to
                "Receive ${B.ABYSS_YIELD}x as many runes when Runecrafting. Odd yields are rounded up or down with equal chance.",
            // Sigil of the Alchemaniac
            11 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of the Eternal Jeweller
            12 to
                "Teleporting via the following methods has a 50% chance not to use a charge: master scroll book, ring of dueling, " +
                "ring of returning, Slayer ring, ring of wealth, amulet of glory, games necklace, skills necklace, Digsite " +
                "pendant, combat bracelet, burning amulet, and necklace of passage.",
            // Sigil of the Food Master
            13 to
                "Outside player combat, have a ${B.percent(B.FOOD_MASTER_CHANCE)}% chance to save the food you eat. A save starts a 6-second cooldown.",
            // Sigil of the Forager
            14 to
                "Each resource gathered from Mining, Fishing, Woodcutting or Farming has a ${B.percent(B.FORAGER_CHANCE)}% chance to give one extra. Does not stack with Enhanced Harvest.",
            // Sigil of the Meticulous Mage
            15 to
                "Gain +${B.METICULOUS_MAGE_ACCURACY} Magic accuracy and a ${B.percent(B.METICULOUS_MAGE_SAVE_CHANCE)}% chance to save runes or staff charges in combat.",
            // Sigil of the Potion Master
            16 to
                "Have a ${B.percent(B.POTION_MASTER_CHANCE)}% chance to save a potion dose. A save starts a 6-second cooldown.",
            // Sigil of the Rigorous Ranger
            17 to
                "Gain +${B.RIGOROUS_RANGER_ACCURACY} Ranged accuracy and a ${B.percent(B.RIGOROUS_RANGER_SAVE_CHANCE)}% chance to save ammunition other than Chinchompas.",
            // Sigil of the Treasure Hunter
            18 to
                "Clues drop ${B.TREASURE_HUNTER_FACTOR}x as often, capped at a 100% chance.",
            // Sigil of Arcane Swiftness
            19 to
                "The attack speed of all magic weapons with a base attack speed above 4 will be reduced by 1. Cannot be " +
                "used in conjunction with the sigil of the swashbuckler or the sigil of the gunslinger.",
            // Sigil of Barrows
            20 to
                "Barrows equipment does not degrade. Barrows weapons gain +${B.BARROWS_ACCURACY.player}% accuracy against players and +${B.BARROWS_ACCURACY.monster}% against monsters.",
            // Sigil of Devotion
            21 to
                "Dropped bones are buried and dropped ashes are scattered automatically for ${B.DEVOTION_XP}x Prayer XP.",
            // Sigil of Faith
            22 to
                "Have a ${B.percent(B.FAITH_CHANCE)}% chance to double Prayer points restored by a potion.",
            // Sigil of Fortification
            23 to
                "Gain +${B.FORTIFICATION_DEFENCE} stab, slash, crush and Ranged defence. Does not stack with the Rampart.",
            // Sigil of Precision
            24 to
                "Gain +${B.PRECISION_ACCURACY}% accuracy in all combat styles against monsters.",
            // Sigil of Preservation
            25 to
                "Skill boosts above your base level decay at half their usual rate.",
            // Sigil of Prosperity
            26 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Restoration
            27 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Revoked Limitation
            28 to
                "Charged Revenant weapons gain +${B.REVOKED_LIMITATION_BONUS}% accuracy and damage against monsters outside the Wilderness. Their normal +50% Wilderness bonus still applies there.",
            // Sigil of the Adroit
            29 to
                "Gain +${B.ADROIT_PER_HP}% accuracy per missing Hitpoint, up to +${B.ADROIT_CAP.player}% against players or +${B.ADROIT_CAP.monster}% against monsters.",
            // Sigil of the Gunslinger
            30 to
                "The attack speed of all ranged weapons with a base attack speed above 4 will be reduced by 1. Cannot be " +
                "used in conjunction with the sigil of the swashbuckler or the sigil of arcane swiftness. Excludes the " +
                "crystal bow, Bow of Faerdhinen, and Morrigan's thrownaxe.",
            // Sigil of the Hunter
            31 to
                "Have a ${B.percent(B.HUNTER_EXTRA_CHANCE)}% chance to receive one extra Chinchompa per successful catch.",
            // Sigil of the Infernal Chef
            32 to
                "Provides a 20% chance to instantly cook fish that are caught while Fishing, granting Cooking experience " +
                "regardless of level requirements.",
            // Sigil of the Infernal Smith
            33 to
                "Have a ${B.percent(B.INFERNAL_SMITH_CHANCE)}% chance to smelt mined ore into a single-ore bar if you have the Smithing level. Grants Smithing XP.",
            // Sigil of the Lightbearer
            34 to
                "Regain 10% special attack energy every ${B.LIGHTBEARER_SECONDS} seconds on average. If you also wear a Lightbearer ring, its faster 15-second rate applies.",
            // Sigil of the Swashbuckler
            35 to
                "The attack speed of all melee weapons with a base attack speed above 4 will be reduced by 1. Cannot be " +
                "used in conjunction with the sigil of the gunslinger or the sigil of arcane swiftness.",
            // Sigil of Aggression
            36 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Meticulousness
            37 to
                "Gain +${B.METICULOUSNESS_ACCURACY}% accuracy in all combat styles against monsters.",
            // Sigil of Pious Protection
            38 to
                "The correct protection Prayer reduces damage by ${B.PIOUS_REDUCTION.player}% from players or ${B.PIOUS_REDUCTION.monster}% from monsters. A wrong protection Prayer increases damage by ${B.PIOUS_WRONG_PRAYER}% against either.",
            // Sigil of Titanium
            39 to
                "Take ${B.TITANIUM_REDUCTION}% less combat damage from monsters. Does not stack with Resistance.",
            // Sigil of the Rampart
            40 to
                "Gain +${B.RAMPART_DEFENCE} stab, slash, crush and Ranged defence. Does not stack with Fortification.",
            // Sigil of Deception
            41 to
                "Automatically re-pickpocket NPCs until you're otherwise unable to do so. You'll still have a chance to " +
                "fail pickpockets.",
            // Sigil of Litheness
            42 to
                "Grants 2x your Agility level as Agility XP while running, approximately every 10 ticks. Does not grant " +
                "XP while in a safe zone.",
            // Sigil of Storage
            43 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Binding
            44 to
                "Activate to gain +${B.BINDING_ACCURACY}% Magic accuracy on your next binding spell within 12 seconds. The sigil has a ${B.BINDING_COOLDOWN_SECONDS}-second cooldown.",
            // Sigil of Last Recall
            45 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Onslaught
            46 to
                "In multiway combat, Chinchompas and Ancient Magicks can hit up to ${B.ONSLAUGHT_TARGETS.monster} monsters or ${B.ONSLAUGHT_TARGETS.player} players within the 3-by-3 area around the main target.",
            // Sigil of Specialised Strikes
            47 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Versatility
            48 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of the Augmented Thrall
            49 to
                "The max hits of your thralls are multiplied by 1.5 (rounded down).",
            // Sigil of the Bloodhound
            50 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of the Formidable Fighter
            51 to
                "Gain +${B.FORMIDABLE_ACCURACY} melee accuracy. A successful regular melee hit has a ${B.percent(B.FORMIDABLE_CHANCE)}% chance to give your next hit +${B.FORMIDABLE_DAMAGE.player} damage against a player or +${B.FORMIDABLE_DAMAGE.monster} against a monster. Special attacks cannot use or trigger this bonus.",
            // Sigil of the Menacing Mage
            52 to
                "A damaging Magic hit has a ${B.percent(B.DOT_CHANCE)}% chance to curse the target for ${B.MENACING_DAMAGE.player} damage against players or ${B.MENACING_DAMAGE.monster} against monsters over 6 seconds. Heals you for the damage dealt. Only one curse can affect a target at a time.",
            // Sigil of the Porcupine
            53 to
                "Activate to reflect ${B.PORCUPINE_DAMAGE.player} damage to a player or ${B.PORCUPINE_DAMAGE.monster} to a monster per damaging attack received. Lasts 15 seconds with a 60-second cooldown.",
            // Sigil of the Ruthless Ranger
            54 to
                "A damaging Ranged hit has a ${B.percent(B.DOT_CHANCE)}% chance to cripple the target for ${B.RUTHLESS_DAMAGE.player} damage against players or ${B.RUTHLESS_DAMAGE.monster} against monsters over 6 seconds. It drains ${B.RUTHLESS_ENERGY_DRAIN} run energy from players and deals the same damage at zero energy. Only one cripple can affect a target at a time.",
            // Sigil of the Serpent
            55 to
                "Activate to cure poison and venom and become immune to both for ${B.SERPENT_IMMUNITY_SECONDS / 60} minutes. The sigil has a ${B.SERPENT_COOLDOWN_SECONDS / 60}-minute cooldown.",
            // Sigil of Finality
            56 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Rampage
            57 to
                "Alternating combat styles builds up to ${B.RAMPAGE_MAX} stacks. Each stack adds +${B.RAMPAGE_PER_STACK.player}% damage and accuracy against players or +${B.RAMPAGE_PER_STACK.monster}% against monsters. Repeating a style or going 6 seconds without attacking resets the stacks.",
            // Sigil of Remote Storage
            58 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Woodcraft
            59 to
                "Instead of receiving logs when chopping specific trees, you will receive the appropriate planks. Does " +
                "not work in guarded areas or with the infernal axe. Requires 50 gp per regular plank, 125 gp per oak " +
                "plank, 250 gp per teak plank, and 700 gp per mahogany plank.",
            // Sigil of Agile Fortune
            60 to
                Sigils.REMOVED_MESSAGE,
            // Sigil of Hoarding
            61 to
                "Receive ${B.HOARDING_FACTOR}x the reward crates or points from Wintertodt, Tempoross, Guardians of the Rift and Pest Control, rounded down per reward.",
            // Sigil of Nature
            62 to
                "Choose your own Farming Contracts. Crops grow ${B.NATURE_SPEED}x as fast while you are logged in.",
            // Sigil of Slaughter
            63 to
                "Pay 60 Slayer Points to choose your task. Each task kill has a ${B.percent(B.SLAUGHTER_CHANCE)}% chance to give Slayer XP without counting towards the task. Does not stack with Slayer bracelets.",
            // Sigil of the Fortune Farmer
            64 to
                // Owner 22-11 choice A (our clues already drop as scroll boxes): +2 scroll boxes of every tier while attuned.
                "While this sigil is attuned you can hold 2 more scroll boxes of every clue tier.",
            // Sigil of the Guardian Angel
            65 to
                "When killed by another player, the sigil is consumed and you keep one extra item.",
            // Sigil of the Feral Fighter: retired 05-12 (nachtrun plan blok A1 'Feral weg'); its old effect text was "Upon dealing melee
            // damage, you have a 20% chance to set your attack speed to 1.2 seconds for your next attack against a player, or for your
            // next two attacks against monsters, within the next 12 seconds." (video B0aty 1cCnKkMGLPc 2:58).
            66 to
                Sigils.REMOVED_MESSAGE,
        )

    /** The in-game effect text of [sigil], or an empty string for a sigil without one. */
    fun of(sigil: Sigil): String = TEXT[sigil.number] ?: ""

    /** [of] cut into chat lines of at most [width] characters at word boundaries (a game message does not wrap). */
    fun lines(
        sigil: Sigil,
        width: Int = 76,
    ): List<String> {
        val out = ArrayList<String>()
        var line = StringBuilder()
        for (word in of(sigil).split(" ")) {
            if (line.isNotEmpty() && line.length + 1 + word.length > width) {
                out += line.toString()
                line = StringBuilder()
            }
            if (line.isNotEmpty()) line.append(" ")
            line.append(word)
        }
        if (line.isNotEmpty()) out += line.toString()
        return out
    }

    /** The server item metadata carries older season descriptions. Use the same values as Inspect. */
    fun applyExamines(definitions: DefinitionSet) {
        for (sigil in Sigil.values()) {
            val text = of(sigil)
            definitions.getNullable(ItemDef::class.java, sigil.unattunedId)?.examine = text
            definitions.getNullable(ItemDef::class.java, sigil.attunedId)?.examine = text
        }
    }

    val size: Int get() = TEXT.size
}
