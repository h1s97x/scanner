package com.zenkit.scanner.domain

/**
 * 透视变换与校正（纯 Kotlin 数学，便于 JVM 单测）。
 * 通过四角点到目标矩形的单应矩阵，把拍照得到的梯形文档区域拉正为矩形。
 */
object PerspectiveTransform {
    private const val EPSILON = 1e-9

    /**
     * 求解 3×3 单应矩阵（行优先，h[8] 固定为 1），把 [source] 四点映射到 [target] 四点。
     * 点列顺序任意但必须一致；退化或奇异时返回 null。
     */
    fun compute(source: List<DocumentPoint>, target: List<DocumentPoint>): DoubleArray? {
        if (source.size != 4 || target.size != 4) return null
        // 8 个未知数 h0..h7 的线性方程组
        val matrix = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val x = source[i].x.toDouble()
            val y = source[i].y.toDouble()
            val u = target[i].x.toDouble()
            val v = target[i].y.toDouble()
            matrix[i * 2] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            matrix[i * 2 + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        val solution = solve(matrix) ?: return null
        return doubleArrayOf(
            solution[0], solution[1], solution[2],
            solution[3], solution[4], solution[5],
            solution[6], solution[7], 1.0,
        )
    }

    /** 用单应矩阵映射一个点；分母接近 0 时返回 null。 */
    fun map(homography: DoubleArray, point: DocumentPoint): DocumentPoint? {
        if (homography.size != 9) return null
        val x = point.x.toDouble()
        val y = point.y.toDouble()
        val w = homography[6] * x + homography[7] * y + homography[8]
        if (kotlin.math.abs(w) < EPSILON) return null
        val u = (homography[0] * x + homography[1] * y + homography[2]) / w
        val v = (homography[3] * x + homography[4] * y + homography[5]) / w
        return DocumentPoint(u.toFloat(), v.toFloat())
    }

    /**
     * 按 [corners]（源图归一化四角）裁剪并透视校正为 [outWidth]×[outHeight] 的 ARGB 像素。
     * 采样点落在源图外时填充白色；参数非法或四角退化时返回 null。
     */
    fun correct(
        pixels: IntArray,
        width: Int,
        height: Int,
        corners: DocumentQuad,
        outWidth: Int,
        outHeight: Int,
    ): IntArray? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        if (outWidth <= 0 || outHeight <= 0) return null
        if (!corners.isUsable) return null

        // 目标矩形像素坐标 → 源图四角像素坐标的逆映射
        val targetCorners = listOf(
            DocumentPoint(0f, 0f),
            DocumentPoint(outWidth.toFloat(), 0f),
            DocumentPoint(outWidth.toFloat(), outHeight.toFloat()),
            DocumentPoint(0f, outHeight.toFloat()),
        )
        val sourceCorners = corners.corners().map {
            DocumentPoint(it.x * width, it.y * height)
        }
        val inverse = compute(targetCorners, sourceCorners) ?: return null

        val output = IntArray(outWidth * outHeight) { 0xFFFFFFFF.toInt() }
        val w = width.toDouble()
        val h = height.toDouble()
        for (oy in 0 until outHeight) {
            val dy = oy + 0.5
            for (ox in 0 until outWidth) {
                val dx = ox + 0.5
                val denom = inverse[6] * dx + inverse[7] * dy + inverse[8]
                if (kotlin.math.abs(denom) < EPSILON) continue
                val sx = (inverse[0] * dx + inverse[1] * dy + inverse[2]) / denom
                val sy = (inverse[3] * dx + inverse[4] * dy + inverse[5]) / denom
                if (sx < 0.0 || sy < 0.0 || sx >= w || sy >= h) continue
                val px = sx.toInt()
                val py = sy.toInt()
                output[oy * outWidth + ox] = pixels[py * width + px]
            }
        }
        return output
    }

    /** 高斯消元（带部分主元）求解 8×9 增广矩阵；主元接近 0 视为奇异。 */
    private fun solve(rows: Array<DoubleArray>): DoubleArray? {
        val n = rows.size
        for (col in 0 until n) {
            var pivot = col
            for (r in col + 1 until n) {
                if (kotlin.math.abs(rows[r][col]) > kotlin.math.abs(rows[pivot][col])) pivot = r
            }
            if (kotlin.math.abs(rows[pivot][col]) < 1e-12) return null
            val tmp = rows[col]
            rows[col] = rows[pivot]
            rows[pivot] = tmp
            val div = rows[col][col]
            for (c in col until n + 1) rows[col][c] /= div
            for (r in 0 until n) {
                if (r == col) continue
                val factor = rows[r][col]
                if (factor == 0.0) continue
                for (c in col until n + 1) rows[r][c] -= factor * rows[col][c]
            }
        }
        return DoubleArray(n) { rows[it][n] }
    }
}
