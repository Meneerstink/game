package gg.rsmod.plugins.content.npcs.definitions.dragons

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Rare

val KBD = Npcs.KING_BLACK_DRAGON

val table = DropTableFactory
val dragon =
    table.build {
        guaranteed {
            obj(Items.DRAGON_BONES)
            obj(Items.BLACK_DRAGONHIDE, quantity = 2)
        }

        main {
            // OSRS Wiki King_Black_Dragon (dropsline 2026-12-16): 118/128 own rolls + gem table 2/128 + rare drop table 8/128.
            total(128)
            // Weapons and armour
            obj(Items.RUNE_LONGSWORD, quantity = 1, slots = 10)
            obj(Items.ADAMANT_PLATEBODY, quantity = 1, slots = 9)
            obj(Items.ADAMANT_KITESHIELD, quantity = 1, slots = 3)
            obj(Items.DRAGON_MED_HELM, quantity = 1, slots = 1)
            // Runes and ammunition
            obj(Items.AIR_RUNE, quantity = 300, slots = 10)
            obj(Items.IRON_ARROW, quantity = 690, slots = 10)
            obj(Items.RUNITE_BOLTS, quantityRange = 10..20, slots = 10)
            obj(Items.FIRE_RUNE, quantity = 300, slots = 5)
            obj(Items.LAW_RUNE, quantity = 30, slots = 5)
            obj(Items.BLOOD_RUNE, quantity = 30, slots = 5)
            // Other
            obj(Items.YEW_LOGS_NOTED, quantity = 150, slots = 10)
            obj(Items.AMULET_OF_POWER, quantity = 1, slots = 7)
            obj(Items.ADAMANT_BAR, quantity = 3, slots = 5)
            obj(Items.DRAGON_ARROWTIPS, quantityRange = 5..14, slots = 5)
            obj(Items.DRAGON_DART_TIP, quantityRange = 5..14, slots = 5)
            obj(Items.DRAGON_JAVELIN_TIPS, quantity = 15, slots = 5)
            obj(Items.RUNITE_LIMBS, quantity = 1, slots = 4)
            obj(Items.SHARK, quantity = 4, slots = 4)
            obj(Items.RUNE_BAR, quantity = 1, slots = 3)
            obj(Items.GOLD_ORE_NOTED, quantity = 100, slots = 2)

            table(Gems.gemTable, slots = 2)
            table(Rare.rareTable, slots = 8)
        }

        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 4, slots = 100)
            obj(Items.GREEN_CHARM, quantity = 4, slots = 50)
            obj(Items.CRIMSON_CHARM, quantity = 4, slots = 790)
            obj(Items.BLUE_CHARM, quantity = 4, slots = 20)
            nothing(slots = 40)
        }

        table("Tertiary") {
            // OSRS: Kbd heads 1/128, Dragon pickaxe 1/1,000, Draconic visage 1/5,000. Clue scroll (elite) 1/450 = ClueNpcSources
            // (data/cfg/clue/npc-sources.json); OSRS has no hard clue here. Prince Black Dragon pet is not in our cache.
            total(80_000)
            obj(Items.KBD_HEADS, slots = 625)
            obj(Items.DRAGON_PICKAXE, slots = 80)
            obj(Items.DRACONIC_VISAGE, slots = 16)
            nothing(79_279)
        }
    }

table.register(dragon, KBD)


on_npc_death(KBD) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

/*
 * OSRS Wiki "King Black Dragon" (trivia): "Engaging in combat with the King Black Dragon while not having any form of dragonfire
 * protection gives unique messages in the player's chatbox when they are harmed by the various types of dragonfire". Keyed on the
 * combat definition, so the Deadman breach King Black Dragon (same definition) gives them too (owner 2026-09-28: breach effects
 * missing from the chatbox).
 */
mapOf(
    "dragonfire" to "You're horribly burnt by the dragon's fiery breath!",
    "toxic" to "You're badly scalded by the dragon's toxic breath!",
    "ice" to "You're chilled to the bone by the dragon's icy breath!",
    "shock" to "You're zapped by the dragon's shocking breath!",
).forEach { (attack, text) ->
    gg.rsmod.plugins.content.combat.attack.NpcAttacks.onLandedImpact("king_black_dragon", attack) { _, target ->
        if (target is gg.rsmod.game.model.entity.Player) {
            val p = gg.rsmod.plugins.content.combat.formula.DragonfireFormula.protectionOf(target)
            val unprotected = !p.shield && !p.prayer && !p.immune && p.potion == gg.rsmod.plugins.content.combat.formula.DragonfireTable.Potion.NONE
            if (unprotected) target.message(text)
        }
        true
    }
}

// OSRS Wiki "King Black Dragon" infobox (raw wikitext 2026-09-14): hitpoints 240, att/str/def/mage 240, range 1, attack speed 4,
// respawn 16, dstab 40, dslash 90, dcrush 90, dmagic 80, dlight 70 / dstandard 70 / dheavy 40 (ADAPTED: one 667 ranged defence, 70),
// max hit 25 melee / 65 dragonfire and poison 8 in npc-attacks.json.
set_combat_def(npc = KBD) {
    configs {
        attackSpeed = 4
        attackStyle = StyleType.STAB
        respawnDelay = 16
    }
    species {
        +NpcSpecies.BASIC_DRAGON
        +NpcSpecies.FIERY
    }
    stats {
        hitpoints = 2400
        attack = 240
        strength = 240
        defence = 240
        magic = 240
        ranged = 1
    }
    bonuses {
        defenceStab = 40
        defenceSlash = 90
        defenceCrush = 90
        defenceMagic = 80
        defenceRanged = 70
    }
    anims {
        attack = Anims.KBD_ATTACK
        block = Anims.KBD_BLOCK
        death = Anims.KBD_DEATH
    }
    aggro {
        radius = 25
        // KBD is an aggressive boss; an explicit always-aggro timer prevents the shared
        // time-limited map-build aggression policy from dropping target acquisition.
        alwaysAggro()
    }
    slayer {
        level = 1
        experience = 258.0
        assignment = SlayerAssignment.BLACK_DRAGON
    }
}
