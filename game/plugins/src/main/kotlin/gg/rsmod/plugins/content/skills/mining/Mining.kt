package gg.rsmod.plugins.content.skills.mining

import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

import gg.rsmod.plugins.content.skills.summoning.SummoningBoosts

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import kotlin.math.min

object Mining {
    /** Rocks the Mining cape's extra ore applies to: every ore rock up to adamantite. */
    private val MINING_CAPE_ROCKS =
        setOf(RockType.CLAY, RockType.COPPER, RockType.TIN, RockType.BLURITE, RockType.IRON, RockType.SILVER, RockType.COAL, RockType.GOLD, RockType.MITHRIL, RockType.LOVAKITE, RockType.ADAMANTITE)

    private const val MINING_ANIMATION_TIME = 16

    /** OSRS Wiki "Varrock armour": "10% chance of mining two ores". */
    const val VARROCK_ARMOUR_CHANCE = 0.1

    private val VARROCK_ARMOUR = listOf(Items.VARROCK_ARMOUR_1, Items.VARROCK_ARMOUR_2, Items.VARROCK_ARMOUR_3, Items.VARROCK_ARMOUR_4)

    /** The worn Varrock armour covers this rock: [RockType.varrockArmourAffected] is the lowest tier that does, every higher tier does too. */
    fun varrockArmourWorks(
        rock: RockType,
        chest: Int?,
    ): Boolean {
        val needed = VARROCK_ARMOUR.indexOf(rock.varrockArmourAffected)
        return needed >= 0 && VARROCK_ARMOUR.indexOf(chest ?: -1) >= needed
    }

    suspend fun mineRock(
        it: QueueTask,
        obj: GameObject,
        rock: RockType,
    ) {
        val player = it.player
        if (!canMine(it, player, obj, rock)) {
            return
        }
        val oreName =
            player.world.definitions
                .get(ItemDef::class.java, rock.reward)
                .name
                .lowercase()
        var animations = 0
        val pick =
            PickaxeType.values.reversed().firstOrNull {
                player.skills
                    .getMaxLevel(Skills.MINING) >= it.level &&
                    (
                        player.equipment.contains(it.item) ||
                            player.inventory.contains(
                                it.item,
                            )
                    )
            }!!
        player.filterableMessage("You swing your pick at the rock.")
        var ticks = 0
        while (canMine(it, player, obj, rock)) {
            val animationWait = if (animations < 2) MINING_ANIMATION_TIME + 1 else MINING_ANIMATION_TIME
            if (ticks % animationWait == 0) {
                player.animate(pick.animation, delay = 30)
                animations++
            }

            if (ticks % pick.ticksBetweenRolls == 0) {
                // Invisible familiar boost: raises the success roll only, never a requirement.
                val level = SummoningBoosts.effectiveLevel(player, Skills.MINING)

                if (pick == PickaxeType.DRAGON) {
                    player.miningAccumulator += 0.2 // Add the deficit for DRAGON pickaxe
                }

                attemptYield(player, oreName, rock, obj, level, 1.0)
            }

            // Check if accumulated extra roll is due for DRAGON pickaxe
            if (player.miningAccumulator >= 1 && pick == PickaxeType.DRAGON) {
                // Invisible familiar boost: raises the success roll only, never a requirement.
                val level = SummoningBoosts.effectiveLevel(player, Skills.MINING)
                attemptYield(player, oreName, rock, obj, level, 1.12)

                player.miningAccumulator -= 1 // Subtract the accumulated extra roll
            }

            // Calculate the wait time for the next iteration
            val time =
                min(
                    animationWait - ticks % animationWait,
                    pick.ticksBetweenRolls - ticks % pick.ticksBetweenRolls,
                )
            it.wait(time)
            ticks += time
        }

        player.animate(Anims.RESET) // Reset animation at the end of mining
    }

    /**
     * One mining roll. A multi-size rock ([RockType.products], Desert Quarry) rolls each size largest first and yields the first that
     * succeeds; every other rock rolls its own chance.
     */
    private fun attemptYield(
        player: Player,
        oreName: String,
        rock: RockType,
        obj: GameObject,
        level: Int,
        bonus: Double,
    ) {
        if (rock == RockType.GEM) {
            val glory = if (chargedGlory(player)) 3 else 1
            if (interpolate(rock.lowChance * glory, rock.highChance * glory, level) * bonus <= RANDOM.nextInt(255)) return
            val gem = RockType.Gem.of(player.world.random(RockType.Gem.TOTAL - 1))
            onSuccess(player, gem.named, rock, obj, RockType.Product(gem.item, rock.experience, rock.lowChance, rock.highChance))
            return
        }
        if (rock.products.isEmpty()) {
            if (interpolate(rock.lowChance, rock.highChance, level) * bonus > RANDOM.nextInt(255)) onSuccess(player, oreName, rock, obj)
            return
        }
        val product = rock.products.firstOrNull { interpolate(it.lowChance, it.highChance, level) * bonus > RANDOM.nextInt(255) } ?: return
        val name = player.world.definitions.get(ItemDef::class.java, product.item).name.lowercase()
        onSuccess(player, name, rock, obj, product)
    }

    /** Any amulet of glory with a charge on it. */
    fun chargedGlory(player: Player): Boolean =
        player.hasEquipped(
            EquipmentType.AMULET,
            Items.AMULET_OF_GLORY_6,
            Items.AMULET_OF_GLORY_5,
            Items.AMULET_OF_GLORY_1,
            Items.AMULET_OF_GLORY_2,
            Items.AMULET_OF_GLORY_3,
            Items.AMULET_OF_GLORY_4,
            Items.AMULET_OF_GLORY_T,
            Items.AMULET_OF_GLORY_T1,
            Items.AMULET_OF_GLORY_T2,
            Items.AMULET_OF_GLORY_T3,
            Items.AMULET_OF_GLORY_T4,
            gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.GLORY_T6,
            gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.GLORY_T5,
            Items.AMULET_OF_GLORY_T_10719,
            Items.AMULET_OF_GLORY_8283,
        )

    private fun onSuccess(
        player: Player,
        oreName: String,
        rock: RockType,
        obj: GameObject,
        product: RockType.Product? = null,
    ) {
        val world = player.world
        val chanceOfGem =
            if (chargedGlory(player)) {
                player.world.random(86)
            } else {
                player.world.random(256)
            }
        if (chanceOfGem == 1 &&
            rock != RockType.ESSENCE &&
            rock != RockType.CONCENTRATED_COAL &&
            rock != RockType.CONCENTRATED_GOLD &&
            rock != RockType.GEM &&
            rock.products.isEmpty()
        ) {
            gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, Items.UNCUT_DIAMOND + (player.world.random(0..3) * 2), 1)
        }
        val reward =
            if (rock == RockType.ESSENCE &&
                player.skills
                    .getCurrentLevel(Skills.MINING) >= 30
            ) {
                Items.PURE_ESSENCE
            } else if (rock == RockType.CLAY) {
                // K12 N430: a worn Bracelet of clay turns the clay into soft clay (BraceletOfClay).
                BraceletOfClay.reward(player)
            } else {
                product?.item ?: rock.reward
            }
        val depletedRockId =
            player.world.definitions
                .get(ObjectDef::class.java, obj.id)
                .depleted
        if (depletedRockId != -1) {
            world.queue {
                val depletedOre = DynamicObject(obj, depletedRockId)
                world.remove(obj)
                world.spawn(depletedOre)
                wait(rock.respawnDelay.coerceAtLeast(1)) // a wait of 0 stops this queue and the rock stays empty for good
                world.remove(depletedOre)
                world.spawn(DynamicObject(obj))
            }
            player.playSound(Sfx.MINE_ORE)
        }
        val mined = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling.give(player, reward)
        if (mined.hasSucceeded() && varrockArmourWorks(rock, player.getEquipment(EquipmentType.CHEST)?.id) &&
            player.world.randomDouble() < VARROCK_ARMOUR_CHANCE
        ) {
            gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, rock.reward, 1)
        }
        if (mined.hasSucceeded() && gg.rsmod.plugins.content.activity.shooting_star.ShootingStarBonusOre.lucky(player) &&
            gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, reward, 1).hasSucceeded()
        ) {
            player.filterableMessage("<col=006000>You managed to mine an extra ore from the rock.")
        }
        if (mined.hasSucceeded() && rock == RockType.MITHRIL) ClueTasks.succeeded(player, ClueTasks.Action.MITHRIL_ORE)
        // OSRS Wiki Mining cape: 5% extra ore up to adamantite, with XP for both ores. Deliver the primary ore first.
        var capeBonusXp = 0.0
        if (mined.hasSucceeded() && rock in MINING_CAPE_ROCKS &&
            gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.MINING) &&
            player.world.randomDouble() < 0.05 && gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, rock.reward, 1).hasSucceeded()
        ) capeBonusXp = rock.experience
        player.addXp(Skills.MINING, (product?.experience ?: rock.experience) + capeBonusXp, checkBrawlingGloves = true)
        gg.rsmod.plugins.content.skills.summoning.SkillingPets.mining(player, rock)
        gg.rsmod.plugins.content.scrolls.ClueSkilling.mining(player, rock)
        gg.rsmod.plugins.content.items.SkillOutfits.mined(player)
        player.filterableMessage(if (rock == RockType.GEM) "You just mined $oreName!" else "You manage to mine some $oreName.")
    }

    private suspend fun canMine(
        it: QueueTask,
        p: Player,
        obj: GameObject,
        rock: RockType,
    ): Boolean {
        if (!p.world.isSpawned(obj)) {
            return false
        }
        val pick =
            PickaxeType.values.reversed().firstOrNull {
                p.skills
                    .getMaxLevel(Skills.MINING) >= it.level &&
                    (p.equipment.contains(it.item) || p.inventory.contains(it.item))
            }
        if (pick == null) {
            it.messageBox(
                "You need a pickaxe to mine this rock. You do not have a pickaxe<br><br>which you have the Mining level to use.",
            )
            return false
        }
        if (p.skills.getCurrentLevel(Skills.MINING) < rock.level) {
            it.messageBox("You need a Mining level of ${rock.level} to mine this rock.")
            return false
        }
        if (p.inventory.isFull && !MiningBags.takesMined(p, rock.reward)) {
            it.messageBox(
                "Your inventory is too full to hold any more ${when (rock) { RockType.ESSENCE -> "essence"; RockType.GEM -> "gems"; else -> "ores" }}.",
            )
            return false
        }
        return true
    }
}
