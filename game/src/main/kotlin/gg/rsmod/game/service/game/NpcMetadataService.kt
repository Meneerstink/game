package gg.rsmod.game.service.game

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategy
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.Server
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.service.Service
import gg.rsmod.util.ServerProperties
import java.io.BufferedReader
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * @author Tom <rspsmods@gmail.com>
 */
class NpcMetadataService : Service {
    private lateinit var path: Path

    override fun init(
        server: Server,
        world: World,
        serviceProperties: ServerProperties,
    ) {
        path = Paths.get(serviceProperties.getOrDefault("path", "./data/cfg/npcs.yml"))
        if (!Files.exists(path)) {
            throw FileNotFoundException("Path does not exist. $path")
        }

        Files.newBufferedReader(path).use { reader ->
            load(world.definitions, reader)
        }
    }

    override fun postLoad(
        server: Server,
        world: World,
    ) {
    }

    override fun bindNet(
        server: Server,
        world: World,
    ) {
    }

    override fun terminate(
        server: Server,
        world: World,
    ) {
    }

    private fun load(
        definitions: DefinitionSet,
        reader: BufferedReader,
    ) {
        val mapper = ObjectMapper(YAMLFactory())
        mapper.propertyNamingStrategy = PropertyNamingStrategy.CAMEL_CASE_TO_LOWER_CASE_WITH_UNDERSCORES
        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL)

        val reference = object : TypeReference<List<Metadata>>() {}
        mapper.readValue<List<Metadata>>(reader, reference)?.let { metadataSet ->
            metadataSet.forEach { metadata ->
                val def = definitions.getNullable(NpcDef::class.java, metadata.id) ?: return@forEach
                def.examine = metadata.examine
            }
        }
        fillMissingExamines(definitions.getAll(NpcDef::class.java).values.filterIsInstance<NpcDef>())
    }

    companion object {
        /**
         * Night run 26-12: a named npc without a line of its own (copies, imports, multi npcs) answered an examine with nothing at all.
         * It takes the most common examine among the npcs of the same name, like the locs (ObjectMetadataService).
         */
        fun fillMissingExamines(all: Collection<NpcDef>) {
            fun named(def: NpcDef) = def.name.isNotBlank() && !def.name.equals("null", ignoreCase = true)
            val byName =
                all.filter { named(it) && it.examine != null }
                    .groupBy { it.name.lowercase() }
                    .mapValues { (_, defs) -> defs.groupingBy { it.examine!! }.eachCount().maxByOrNull { it.value }!!.key }
            all.filter { named(it) && it.examine == null }.forEach { it.examine = byName[it.name.lowercase()] }
        }
    }

    private data class Metadata(
        val id: Int = -1,
        val examine: String? = null,
    )
}
