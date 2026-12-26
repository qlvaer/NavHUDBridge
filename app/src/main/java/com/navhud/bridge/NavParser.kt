package com.navhud.bridge

/** 导航通知解析结果。speed 由车速提供方单独回填, 这里不解析 */
data class NavSnapshot(
    val turn: Char,
    val dist: Int,        // 米
    val road: String,
    val nextRoad: String = "",
    val speedLimit: Int = 0
)

/**
 * 从导航通知标题/正文里提取转向、距离、路名、限速与下一路名。
 * 不同 App / 版本文案差异较大, 正则按常见写法匹配, 上线前请用真实通知文本核对。
 */
object NavParser {

    private val reKm    = Regex("(\\d+)\\s*公里")
    private val reM     = Regex("(\\d+)\\s*米")
    private val reRoad  = Regex("(?:进入|转入|转到|沿|向|走|驶入|→)\\s*([^\n，,。. →]+)")
    private val reSpeed = Regex("限速\\s*(\\d+)")

    fun parse(title: String?, text: String?): NavSnapshot? {
        val raw = listOfNotNull(title, text).joinToString(" ")
        if (raw.isBlank()) return null

        val turn = parseTurn(raw) ?: return null
        val dist = parseDist(raw)

        val roads = reRoad.findAll(raw).map { it.groupValues[1].trim() }.toList()
        val road = roads.firstOrNull().orEmpty()
        val nextRoad = roads.getOrNull(1).orEmpty()
        val speedLimit = reSpeed.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        return NavSnapshot(turn, dist, road, nextRoad, speedLimit)
    }

    private fun parseTurn(s: String): Char? = when {
        s.contains("掉头") || s.contains("回转") || s.contains("折返") -> 'U'
        s.contains("左转") || s.contains("靠左") || s.contains("向左") -> 'L'
        s.contains("右转") || s.contains("靠右") || s.contains("向右") -> 'R'
        s.contains("直行") || s.contains("向前") || s.contains("直走") -> 'S'
        else -> null
    }

    private fun parseDist(s: String): Int {
        reKm.find(s)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it * 1000 }
        reM.find(s)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }
}
