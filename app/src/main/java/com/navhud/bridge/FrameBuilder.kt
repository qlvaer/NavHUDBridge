package com.navhud.bridge

/**
 * 与大屏固件协议对齐的帧组包器。
 * 帧: A5 | plen | turn(1) dist(2 LE) speed(2 LE) rlen(1) road(rlen) pcount(1) 点列(4*pcount) | checksum
 * checksum = (0xA5 + plen + 载荷全部字节) & 0xFF
 */
object FrameBuilder {

    /** 前方路径点: xm 横向(右正, 米), ym 前方距离(米) */
    data class Point(val xm: Double, val ym: Double)

    private fun le16(v: Int): ByteArray =
        byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte())

    fun build(
        turn: Char,
        dist: Int,
        speed: Int,
        road: String,
        pts: List<Point> = emptyList()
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

        val plen = p.size
        var sum = 0xA5 + plen
        for (b in p) sum += (b.toInt() and 0xFF)
        val check = (sum and 0xFF).toByte()

        return byteArrayOf(0xA5.toByte(), plen.toByte()) + p.toByteArray() + byteArrayOf(check)
    }
}
