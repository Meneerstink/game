package gg.rsmod.plugins.content.areas.watson

import com.google.gson.JsonParser
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy
import java.io.File
import kotlin.random.Random

/** Attack plumbing behind owner Q1's source gate. No invented chance/scatter/ballistics defaults. */
object MimicAttacks {
    data class Flight(val startHeight: Int,val endHeight: Int,val slope: Int,val steepness: Int,val releaseDelay: Int)
    data class Plan(val offsets: List<Pair<Int,Int>>,val flight: Flight) {
        init { require(offsets.size==6 && offsets.distinct().size==6);require(flight.releaseDelay>=0) }
        fun tiles(centre: Tile)=offsets.map { centre.transform(it.first,it.second) }
    }
    val plan: Plan? by lazy {
        val row=JsonParser().parse(File(RspsPaths.data("cfg/clue/mimic-encounter.json")).readText()).asJsonObject
        val offsets=row["candyLandingOffsets"]?.takeUnless { it.isJsonNull }?.asJsonArray ?: return@lazy null
        val flight=row["candyFlight"]?.takeUnless { it.isJsonNull }?.asJsonObject ?: return@lazy null
        Plan(offsets.map { it.asJsonArray.let { p -> p[0].asInt to p[1].asInt } },
            Flight(flight["startHeight"].asInt,flight["endHeight"].asInt,flight["slope"].asInt,
                flight["steepness"].asInt,flight["releaseDelay"].asInt))
    }
    enum class Choice { MELEE,CANDY,FORWARD }
    /**
     * HERC-MIMIC-ZENYTE: Zenyte Mimic.java attack() :218-247 - Utils.random(inMelee ? 2 : 1) (inclusive): in melee distance 1/3 melee,
     * 1/3 walk towards the player, 1/3 candy; out of melee distance 1/2 walk, 1/2 candy. Replaces the video estimate 0.17/0.10.
     */
    fun choose(inMelee: Boolean,random: Random): Choice = when(random.nextInt(if(inMelee) 3 else 2)) {
        0 -> Choice.CANDY
        1 -> Choice.FORWARD
        else -> Choice.MELEE
    }
    /** Zenyte Mimic.java DAMAGE of a pink candy on the player's tile: Utils.random(8, 12). */
    const val PINK_MIN = 8
    const val PINK_MAX = 12
    /**
     * Zenyte Mimic.java findLocations :117-132: the player's tile first, then random tiles within 3 of it (500 tries) that are not
     * under the Mimic, not taken yet, reachable by a projectile from the player's tile and free floor. Null when 6 are not found.
     */
    fun landingTiles(session: MimicEncounter.Session,boss: gg.rsmod.game.model.entity.Npc,random: Random): List<Tile>? {
        val centre=Tile(session.player.tile)
        val list=mutableListOf(centre)
        val size=boss.getSize()
        var tries=500
        while(list.size<6 && --tries>0) {
            val t=centre.transform(random.nextInt(-3,4),random.nextInt(-3,4))
            val underBoss=t.x in boss.tile.x until boss.tile.x+size && t.z in boss.tile.z until boss.tile.z+size
            if(underBoss || t in list || !session.map.area.contains(t))continue
            if(boss.world.collision.isClipped(t) || !boss.world.collision.raycast(centre,t,true))continue
            list+=t
        }
        return list.takeIf { it.size==6 }
    }
    /** Caller supplies measured probabilities. Their sum is validated; no guessed equal weighting. */
    fun choose(candy: Double,step: Double,random: Random): Choice {
        require(candy.isFinite() && step.isFinite() && candy>=0 && step>=0 && candy+step<=1.0)
        val roll=random.nextDouble()
        return when { roll<candy->Choice.CANDY;roll<candy+step->Choice.FORWARD;else->Choice.MELEE }
    }
    /**
     * SPELER-20261205-8 (owner 06-12: 'voor de geluiden kun je 667 bronnen ook gebruiken'): OSRS has no known sound id for the Mimic's
     * specials (WACHT-BRON), so 667 sounds stand in - keuze agent, eigenaar nakijken: the candy throw = a thrown cabbage, a landing
     * candy = chinchompa hit, the body step forward = earth giant attack (a heavy thud).
     */
    const val SFX_CANDY_THROW = Sfx.BK_THROW_CABBAGE // 1420; troll rock throw 870 is not in the 667 cache (rb 06-12: "expired without playing")
    const val SFX_CANDY_LAND = Sfx.CHINCHOMPA_HIT
    const val SFX_STEP = Sfx.EARTH_GIANT_ATTACK
    private val sweets=mapOf(1670 to 3012,1671 to 3013,1672 to 3014,1673 to 3015,
        1674 to 3016,1675 to 3017,1676 to 3018,1677 to 3019) // Existing ledger-owned source import.
    fun available(world: World): Boolean = plan!=null && MimicMinions.available(world) &&
        world.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java,15405)!=null &&
        sweets.values.all { world.definitions.getNullable(gg.rsmod.game.fs.def.SpotAnimDef::class.java,it)!=null }

    fun candy(session: MimicEncounter.Session,assets: MimicEncounter.Assets,pattern: Plan): Boolean {
        val boss=session.boss ?: return false
        val ticks=assets.impactDelay ?: return false
        if(ticks*30<=pattern.flight.releaseDelay)return false
        val tiles=landingTiles(session,boss,Random.Default) ?: return false
        return MimicCandies.launch(session,tiles,ticks,PINK_MIN,
            release={ candies ->
                boss.animate(15405)
                boss.world.spawn(AreaSound(boss.tile,SFX_CANDY_THROW,10,1))
                val start=Tile(boss.tile.x+boss.getSize()/2,boss.tile.z+boss.getSize()/2,boss.tile.height)
                candies.forEach { candy ->
                    val f=pattern.flight
                    boss.world.spawn(Projectile.Builder().setStart(start).setTarget(candy.tile)
                        .setGfx(sweets.getValue(candy.colour.sourceSpot)).setHeights(f.startHeight,f.endHeight)
                        .setSlope(f.slope,f.steepness).setTimes(f.releaseDelay,ticks*30).build())
                }
            },impact={ candy ->
                boss.world.spawn(TileGraphic(candy.tile,sweets.getValue(candy.colour.impactSpot),0))
                boss.world.spawn(AreaSound(candy.tile,SFX_CANDY_LAND,6,1))
            },
            spawn={ colour,tile -> MimicMinions.spawn(session,colour,tile) },damageMax=PINK_MAX)
    }
    /** One actual body step, respecting freeze and every footprint tile/edge. */
    fun forward(session: MimicEncounter.Session): Boolean {
        val boss=session.boss ?: return false
        if(session.finished || session.won || boss.isDead() || !boss.isSpawned() || boss.timers.has(FROZEN_TIMER))return false
        val centre=Tile(boss.tile.x+boss.getSize()/2,boss.tile.z+boss.getSize()/2,boss.tile.height)
        val direction=Direction.between(centre,session.player.tile)
        if(direction==Direction.NONE)return false
        val next=boss.tile.step(direction)
        val size=boss.getSize()
        if((0 until size).any { dx -> (0 until size).any { dz -> !session.map.area.contains(Tile(next.x+dx,next.z+dz,next.height)) } })return false
        if(!boss.world.collision.canBodyStep(boss.tile,size,size,direction,false))return false
        boss.moveTo(next)
        boss.world.spawn(AreaSound(boss.tile,SFX_STEP,10,1))
        return true
    }
    suspend fun combat(task: QueueTask) {
        val npc=task.npc
        val session=MimicEncounter.session(npc) ?: return
        val assets=MimicEncounter.assets
        val pattern=plan ?: return
        if(!assets.ready || !available(npc.world))return
        val player=session.player
        while(task.awaitAttackDelay(npc) && !session.finished && !session.won && session.boss===npc &&
            npc.getCombatTarget()===player && player.isOnline && !player.isDead() && session.map.area.contains(player.tile) &&
            npc.canEngageCombat(player)) {
            npc.facePawn(player)
            val inMelee=npc.canAttackMelee(task,player,false)
            var wait=npc.combatDef.attackSpeed
            when(choose(inMelee,Random.Default)) {
                // Zenyte: the candy attack returns attackSpeed << 1.
                Choice.CANDY -> if(candy(session,assets,pattern)) wait*=2
                Choice.FORWARD -> forward(session)
                Choice.MELEE -> {
                    if(!npc.canAttackMelee(task,player,true)) { task.wait(1);continue }
                    if(session.finished || session.won || session.boss!==npc || !player.isOnline || player.isDead())break
                    MeleeCombatStrategy.attack(npc,player)
                }
            }
            npc.postAttackLogic(player)
            task.wait(wait)
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }
}
