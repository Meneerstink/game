package gg.rsmod.plugins.content.drops.global

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.MegaRare.megaRareTable

/**
 * @author Alycia <https://github.com/alycii>
 *
 * OSRS gem drop table (DROPS-OSRS-DIFF-REST, 16-12-2026), weights out of 128 x 8 = 1024:
 * nothing 63, uncut sapphire 32, emerald 16, ruby 8, talisman 3, diamond 2, rune javelin x5 1,
 * loop half 1, tooth half 1, mega-rare table 1.
 * The talisman is a chaos talisman underground (z >= 6400) and a nature talisman above ground, never
 * both. Bron: OpenRune-242 content/drops/tables/shared/GemDropTable.kt (+ UndergroundDropChecks.kt);
 * the Wiki per-kill lines (reference/osrs-wiki-dropsline-20261216.json) give the same 32:16:8:3:2:1 ratios.
 * A ring of wealth removes the 'nothing' slots (OpenRune ringNothing()).
 * Was: sapphire 240, emerald 112, nothing 512 and both talismans everywhere.
 */
object Gems {
    const val UNDERGROUND_Z = 6400

    val gemTable =
        DropTableFactory.build {
            main {

                // every ring of wealth (charged ones and the imbued (i) rings too), not only the uncharged id
                val hasRingOfWealth = gg.rsmod.plugins.content.areas.wilderness.npcs.WildernessNpcDrops.wealth(player)
                val underground = player.tile.z >= UNDERGROUND_Z

                total(if (hasRingOfWealth) 520 else 1024)
                if (!hasRingOfWealth) nothing(504)
                obj(Items.UNCUT_SAPPHIRE, quantity = 1, slots = 256)
                obj(Items.UNCUT_EMERALD, quantity = 1, slots = 128)
                obj(Items.UNCUT_RUBY, quantity = 1, slots = 64)
                obj(if (underground) Items.CHAOS_TALISMAN else Items.NATURE_TALISMAN, quantity = 1, slots = 24)
                obj(Items.UNCUT_DIAMOND, quantity = 1, slots = 16)
                obj(Items.RUNE_JAVELIN, quantity = 5, slots = 8)
                obj(Items.LOOP_HALF_OF_A_KEY, quantity = 1, slots = 8)
                obj(Items.TOOTH_HALF_OF_A_KEY, quantity = 1, slots = 8)
                table(megaRareTable, slots = 8)
            }
        }
}
