package com.zenkit.scanner.domain

/** 归一化坐标点（0..1，原点在左上角）。 */
data class DocumentPoint(val x: Float, val y: Float) {
    fun clamped(): DocumentPoint = DocumentPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

/**
 * 文档页面四角（顺序固定：左上、右上、右下、左下），坐标按源图宽高归一化。
 * 用于透视校正裁剪与自动裁边结果。
 */
data class DocumentQuad(
    val topLeft: DocumentPoint,
    val topRight: DocumentPoint,
    val bottomRight: DocumentPoint,
    val bottomLeft: DocumentPoint,
) {
    fun corners(): List<DocumentPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun clamped(): DocumentQuad = DocumentQuad(
        topLeft.clamped(),
        topRight.clamped(),
        bottomRight.clamped(),
        bottomLeft.clamped(),
    )

    /** 把第 [index] 个角点（0=左上，1=右上，2=右下，3=左下）移动到 [point]，并限制在 0..1 内。 */
    fun withCorner(index: Int, point: DocumentPoint): DocumentQuad {
        val p = point.clamped()
        return when (index) {
            0 -> copy(topLeft = p)
            1 -> copy(topRight = p)
            2 -> copy(bottomRight = p)
            3 -> copy(bottomLeft = p)
            else -> this
        }
    }

    /** 面积（鞋带公式绝对值）；全幅四边形面积为 1。 */
    val area: Float
        get() {
            val c = corners()
            var sum = 0f
            for (i in c.indices) {
                val a = c[i]
                val b = c[(i + 1) % c.size]
                sum += a.x * b.y - b.x * a.y
            }
            return kotlin.math.abs(sum) / 2f
        }

    /** 是否可用于透视校正：四角围成的面积足够大，且四条边都有长度（避免退化三角形 / 重合点）。 */
    val isUsable: Boolean
        get() {
            if (area < MIN_AREA) return false
            val c = corners()
            for (i in c.indices) {
                val a = c[i]
                val b = c[(i + 1) % c.size]
                val dx = a.x - b.x
                val dy = a.y - b.y
                if (dx * dx + dy * dy < MIN_EDGE * MIN_EDGE) return false
            }
            return true
        }

    companion object {
        const val MIN_AREA = 0.02f
        const val MIN_EDGE = 0.03f

        fun full(): DocumentQuad = DocumentQuad(
            topLeft = DocumentPoint(0f, 0f),
            topRight = DocumentPoint(1f, 0f),
            bottomRight = DocumentPoint(1f, 1f),
            bottomLeft = DocumentPoint(0f, 1f),
        )
    }
}
