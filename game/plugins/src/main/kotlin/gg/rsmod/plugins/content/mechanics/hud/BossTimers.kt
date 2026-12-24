package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud

/**
 * RUNELITE-PLUGINS-12/07: RuneLite Boss Timers (net.runelite.client.plugins.bosstimer, BSD-2). RuneLite starts a RespawnTimer
 * infobox (the boss's pet as icon, the npc name as tooltip) when a boss from its Boss enum despawns dead, with the respawn time
 * OSRS uses. Here the SERVER says when: the moment the boss starts waiting its respawn delay (NpcDeathAction), every player
 * who could see it (same plane, 15 tiles = the client's npc view) gets `bosst|<petItem>|<ticks>|<name>` with THIS server's
 * real delay - so the timer is right even where our respawn differs from OSRS. Bosses that do not respawn (instances,
 * raids) never wait a respawn delay and get no timer, as in OSRS.
 */
object BossTimers {

    /** RuneLite Boss enum: npc name (lower case) -> the pet item it uses as icon (OSRS item names; looked up in our cache). */
    val BOSSES: Map<String, String> = linkedMapOf(
        "general graardor" to "Pet general graardor",
        "k'ril tsutsaroth" to "Pet k'ril tsutsaroth",
        "kree'arra" to "Pet kree'arra",
        "commander zilyana" to "Pet zilyana",
        "callisto" to "Callisto cub",
        "artio" to "Callisto cub",
        "chaos elemental" to "Pet chaos elemental",
        "chaos fanatic" to "Ancient staff",
        "crazy archaeologist" to "Fedora",
        "king black dragon" to "Prince black dragon",
        "scorpia" to "Scorpia's offspring",
        "scurrius" to "Scurry",
        "venenatis" to "Venenatis spiderling",
        "spindel" to "Venenatis spiderling",
        "vet'ion" to "Vet'ion jr.",
        "calvar'ion" to "Vet'ion jr.",
        "dagannoth prime" to "Pet dagannoth prime",
        "dagannoth rex" to "Pet dagannoth rex",
        "dagannoth supreme" to "Pet dagannoth supreme",
        "corporeal beast" to "Pet dark core",
        "giant mole" to "Baby mole",
        "deranged archaeologist" to "Unidentified large fossil",
        "cerberus" to "Hellpuppy",
        "abyssal sire" to "Abyssal orphan",
        "thermonuclear smoke devil" to "Pet smoke devil",
        "dusk" to "Noon",
        "kraken" to "Pet kraken",
        "kalphite queen" to "Kalphite princess",
        "dusk" to "Noon",
        "alchemical hydra" to "Ikkle hydra",
        "sarachnis" to "Sraracha",
        "zalcano" to "Smolcano",
        "phantom muspah" to "Muphin",
        "the leviathan" to "Lil'viathan",
    )

    /** The client's npc view distance: who saw the boss die. */
    const val VIEW = 15

    @Volatile
    private var petIds: Map<String, Int>? = null

    fun onRespawnWait(npc: Npc, ticks: Int) {
        if (ticks <= 0) return
        val name = npc.def.name
        val pet = BOSSES[name.lowercase()] ?: return
        val payload = payload(itemId(npc.world, pet), ticks, name)
        val tile = npc.tile
        npc.world.players.forEach { player: Player ->
            if (player.tile.isWithinRadius(tile.x, tile.z, tile.height, VIEW)) {
                ClientHud.send(player, payload)
            }
        }
    }

    fun payload(petItem: Int, ticks: Int, name: String): String = "bosst|$petItem|$ticks|${name.replace('|', ' ')}"

    /** The pet's item id in our cache (first item with exactly that name, unnoted), or -1: the client then shows no icon. */
    fun itemId(world: World, itemName: String): Int {
        val ids = petIds ?: synchronized(this) {
            petIds ?: buildIds(world).also { petIds = it }
        }
        return ids[itemName.lowercase()] ?: -1
    }

    private fun buildIds(world: World): Map<String, Int> {
        val wanted = BOSSES.values.map { it.lowercase() }.toSet()
        val found = HashMap<String, Int>()
        for (id in world.definitions.getAllKeys(ItemDef::class.java).sorted()) {
            val def = world.definitions.getNullable(ItemDef::class.java, id) ?: continue
            val n = def.name.lowercase()
            if (n in wanted && n !in found && !def.noted) found[n] = id
        }
        return found
    }
}
