package com.navhud.bridge

/**
 * 与大屏固件协议对齐的帧组包器。
 * 帧: A5 | plen | turn(1) dist(2 LE) speed(2 LE) rlen(1) road(rlen) pcount(1) 点列(4*pcount)
 *     laneL(1) cdL(1) laneS(1) cdS(1) laneR(1) cdR(1)
 *     [hour(1) minute(1) nlen(1) nextRoad(nlen) speedLimit(1)] | checksum
 * lane: 0=灭 1=红 2=黄 3=绿; cd: 倒计时秒数(0=无)
 * 槽位固定: L=左, S=直行, R=右; 扩展段按 plen 长度可选, 旧帧兼容
 * checksum = (0xA5 + plen + 载荷全部字节) & 0xFF
 */
object FrameBuilder {

    /** 前方路径点: xm 横向(右正, 米), ym 前方距离(米) */
    data class Point(val xm: Double, val ym: Double)

    const val LIGHT_OFF    = 0
    const val LIGHT_RED    = 1
    const val LIGHT_YELLOW = 2
    const val LIGHT_GREEN  = 3

    const val LANE_LEFT  = 0
    const val LANE_STR   = 1
    const val LANE_RIGHT = 2

    private fun le16(v: Int): ByteArray =
        byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte())

    fun build(
        turn: Char,
        dist: Int,
        speed: Int,
        road: String,
        lightL: Int = LIGHT_OFF,
        cdL: Int = 0,
        lightS: Int = LIGHT_OFF,
        cdS: Int = 0,
        lightR: Int = LIGHT_OFF,
        cdR: Int = 0,
        pts: List<Point> = emptyList(),
        hour: Int = -1,
        minute: Int = -1,
        nextRoad: String = "",
        speedLimit: Int = 0
    ): ByteArray {
        val p = ArrayList<Byte>()

        p.add(turn.code.toByte())
        le16(dist).forEach { p.add(it) }
        le16(speed).forEach { p.add(it) }

        val rb = road.toByteArray(Charsets.UTF_8)
        p.add(rb.size.toByte())
        rb.forEach { p.add(it) }

        p.add(pts.size.toByte())
        for (pt in pts) {
            le16((pt.xm * 10).toInt()).forEach { p.add(it) }   // 米 -> 0.1m
            le16((pt.ym * 10).toInt()).forEach { p.add(it) }
        }

        p.add(lightL.toByte()); p.add((cdL and 0xFF).toByte())
        p.add(lightS.toByte()); p.add((cdS and 0xFF).toByte())
        p.add(lightR.toByte()); p.add((cdR and 0xFF).toByte())

        // 扩展段: 时间(时分) -> 下一路名 -> 限速; 无值则不写, 固件按剩余字节解析
        if (hour in 0..23 && minute in 0..59) {
            p.add(hour.toByte()); p.add(minute.toByte())
            val nb = nextRoad.toByteArray(Charsets.UTF_8)
            p.add(nb.size.toByte()); nb.forEach { p.add(it) }
            p.add((speedLimit and 0xFF).toByte())
        }

        val plen = p.size
        var sum = 0xA5 + plen
        for (b in p) sum += (b.toInt() and 0xFF)
        val check = (sum and 0xFF).toByte()

        return byteArrayOf(0xA5.toByte(), plen.toByte()) + p.toByteArray() + byteArrayOf(check)
    }
}
