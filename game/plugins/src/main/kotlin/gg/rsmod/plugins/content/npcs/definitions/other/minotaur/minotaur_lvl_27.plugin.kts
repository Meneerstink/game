package gg.rsmod.plugins.content.npcs.definitions.other.minotaur

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems

/**
 * @author Harley <https://github.com/HarleyGilpin>
 */

val npc = Npcs.MINOTAUR_4406

val table = DropTableFactory
val minotaurTable =
    table.build {
        guaranteed {
            obj(Items.BONES, quantity = 1)
        }
        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki Minotaur main table 101 slots (members); was the 2011 table + rare table
            total(101)
            obj(Items.IRON_ARROW, quantityRange = 5..14, slots = 10)
            obj(Items.BRONZE_SPEAR, quantity = 1, slots = 10)
            obj(Items.BRONZE_FULL_HELM, quantity = 1, slots = 10)
            obj(Items.BRONZE_DAGGER, quantity = 1, slots = 4)
            obj(Items.BRONZE_ARROW, quantity = 3, slots = 3)
            obj(Items.MIND_RUNE, quantity = 1, slots = 1)
            obj(Items.COINS_995, quantity = 2, slots = 11)
            obj(Items.COINS_995, quantity = 7, slots = 20)
            obj(Items.COINS_995, quantityRange = 5..84, slots = 7)
            obj(Items.COPPER_ORE_NOTED, quantity = 1, slots = 6)
            obj(Items.TIN_ORE_NOTED, quantity = 1, slots = 6)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 5)
            obj(Items.COOKED_MEAT, quantity = 1, slots = 3)
            obj(Items.RIGHT_SKULL_HALF, quantity = 1, slots = 3)
            obj(Items.CLUE_SCROLL_EASY, quantity = 1, slots = 1)
            table(Gems.gemTable, slots = 1)
        }
    }

table.register(minotaurTable, npc)


on_npc_death(npc) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

set_combat_def(npc = npc) {
    configs {
        attackSpeed = 4
        respawnDelay = 15
        attackStyle = StyleType.CRUSH
    }
    stats {
        hitpoints = 220
        attack = 23
        strength = 25
        defence = 25
    }
    bonuses {
        defenceStab = -10
        defenceSlash = -10
        defenceCrush = -10
        defenceMagic = -21
        defenceRanged = -10
    }
    anims {
        attack = Anims.MINOTAUR_ATTACK
        block = Anims.MINOTAUR_BLOCK
        death = Anims.MINOTAUR_DEATH
    }
    slayer {
        assignment = SlayerAssignment.MINOTAUR
        level = 1
        experience = 22.0
    }
}
