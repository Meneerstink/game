package gg.rsmod.plugins.content.objs

// See [ContainerLocs]. A fallback: every chest or crate with its own code comes first. Bound after all plugins, so other fallbacks do too.
val CONTAINER_OPEN_TICKS = 100

on_world_init {
    world.plugins.bindObjectFallback { player, obj, opt ->
        val definitions = player.world.definitions
        val def = definitions.getNullable(ObjectDef::class.java, obj.getTransform(player)) ?: return@bindObjectFallback false
        when (def.options.getOrNull(opt - 1)?.lowercase()) {
            "search" -> {
                val noun = ContainerLocs.searchNoun(def.name) ?: return@bindObjectFallback false
                player.queue {
                    player.animate(Anims.REACH_FORWARD)
                    wait(1)
                    player.filterableMessage("You search the $noun but find nothing.")
                }
                true
            }
            "open" -> {
                if (obj.id != def.id) return@bindObjectFallback false
                val open = ContainerLocs.openForm(definitions, obj.id) ?: return@bindObjectFallback false
                val chest = ContainerLocs.kind(def.name) == "chest"
                player.queue {
                    player.animate(if (chest) 536 else Anims.REACH_FORWARD)
                    player.playSound(if (chest) 52 else 58)
                    wait(1)
                    if (!obj.isSpawned(world)) return@queue
                    world.spawnTemporaryObject(DynamicObject(open, obj.type, obj.rot, obj.tile), CONTAINER_OPEN_TICKS, DynamicObject(obj))
                }
                true
            }
            "shut", "close" -> {
                if (obj.id != def.id) return@bindObjectFallback false
                // Opened by a player: the timer still knows which closed form stood here.
                val closed =
                    world.temporaryObjects.firstOrNull { it.gameObject.id == obj.id && it.gameObject.tile == obj.tile }?.oldObj?.id
                        ?: ContainerLocs.closedForm(definitions, obj.id) ?: return@bindObjectFallback false
                val chest = ContainerLocs.kind(def.name) == "chest"
                player.queue {
                    player.animate(if (chest) 535 else Anims.REACH_FORWARD)
                    player.playSound(if (chest) 51 else 57)
                    wait(1)
                    if (!obj.isSpawned(world)) return@queue
                    // Its timer goes with it: shut and opened again, the chest would otherwise close early.
                    world.temporaryObjects.removeAll { it.gameObject.id == obj.id && it.gameObject.tile == obj.tile }
                    world.spawn(DynamicObject(closed, obj.type, obj.rot, obj.tile))
                }
                true
            }
            else -> false
        }
    }
}
