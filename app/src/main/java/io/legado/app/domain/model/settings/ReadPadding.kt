package io.legado.app.domain.model.settings

/**
 * 一组页边距（dp）：左、上、右、下。
 *
 * 阅读排版里正文、页眉、页脚各有一组；双页（横栏）与单栏也各有一组，后者以
 * `left,top,right,bottom` 的串存在 `readConfig.json` 里，见 [decode] / [encode]。
 */
data class ReadPadding(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    companion object {
        /** 串里允许的最大值（dp）；比滑块上限宽，只用来挡住导入文件里的离谱数字。 */
        private const val MAX_PADDING_DP = 600

        /**
         * 解析 `left,top,right,bottom`。缺失、项数不对、非数字或负数都返回 null，
         * 由调用方回落到单栏那套：这份串会随 `readConfig.json` 导入导出，不能当可信输入。
         */
        fun decode(raw: String?): ReadPadding? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(',').map { it.trim() }
            if (parts.size != 4) return null
            val values = ArrayList<Int>(4)
            for (part in parts) {
                val value = part.toIntOrNull() ?: return null
                if (value < 0) return null
                values += value.coerceAtMost(MAX_PADDING_DP)
            }
            return ReadPadding(values[0], values[1], values[2], values[3])
        }

        fun encode(padding: ReadPadding): String =
            "${padding.left},${padding.top},${padding.right},${padding.bottom}"
    }
}
