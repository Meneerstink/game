package gg.rsmod.plugins.content.inter.osrsui

import gg.rsmod.game.RspsPaths
import java.io.File

/**
 * INTERFACES-OSRS-GROOTTE: ordinary OSRS windows ported by OsrsInterfacePortTool 'osrsui' (data/cfg/osrsui/interfaces.tsv, written
 * with the cache) - OSRS group -> 667 interface, server-UI scripts by their source key. Empty when the cache has no port: callers
 * then keep their old 667 window.
 */
object OsrsUiInterfaces {
    private val table: Map<String, Int> by lazy {
        val file = File(RspsPaths.data("cfg/osrsui/interfaces.tsv"))
        if (!file.isFile) emptyMap() else file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
            val f = line.split('\t')
            if (f.size >= 3) "${f[0]}:${f[1]}" to f[2].trim().toInt() else null
        }.toMap()
    }

    fun of(osrsGroup: Int): Int? = table["interface:$osrsGroup"]

    fun script(source: Int): Int? = table["script:$source"]
}
