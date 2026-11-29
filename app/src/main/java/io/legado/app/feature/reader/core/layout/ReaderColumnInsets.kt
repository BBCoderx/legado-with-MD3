package io.legado.app.feature.reader.core.layout

/**
 * 一栏左右两侧的内缩量（px），相对整幅页面坐标。
 *
 * 分页器按栏排字，每栏从 [leftPx] 起、到「栏步长 - [rightPx]」止。
 */
data class ReaderColumnInsets(
    val leftPx: Float,
    val rightPx: Float,
)

/**
 * 计算第 [columnIndex] 栏的左右内缩。
 *
 * 双页（`columnCount == 2`）时书脊处的中缝有两种口径：
 * - [spreadGutterPx] 为 `null`：沿用旧行为——每栏左边扣一次 `paddingLeftPx`、右边扣一次
 *   `paddingRightPx`。于是中缝 = 两者之和，调任一边**同时**改到一个外边距和中缝。
 * - [spreadGutterPx] 非空：中缝固定为这个总宽，两栏各占一半；左右外边距仍由
 *   `paddingLeftPx` / `paddingRightPx` 单独控制，中缝与外边距互不影响。
 *
 * 单栏（`columnCount == 1`）时中缝不参与，行为与旧版一致。
 */
fun readerColumnInsets(
    columnIndex: Int,
    columnCount: Int,
    paddingLeftPx: Float,
    paddingRightPx: Float,
    spreadGutterPx: Float?,
): ReaderColumnInsets {
    if (columnCount <= 1 || spreadGutterPx == null || columnIndex !in 0 until columnCount) {
        return ReaderColumnInsets(paddingLeftPx, paddingRightPx)
    }
    val halfGutterPx = (spreadGutterPx / 2f).coerceAtLeast(0f)
    return ReaderColumnInsets(
        leftPx = if (columnIndex == 0) paddingLeftPx else halfGutterPx,
        rightPx = if (columnIndex == columnCount - 1) paddingRightPx else halfGutterPx,
    )
}

/** 该栏可用内容宽度（px）：栏步长扣掉左右内缩，永不为负。 */
fun readerColumnContentWidth(
    columnIndex: Int,
    columnCount: Int,
    viewportWidthPx: Int,
    paddingLeftPx: Float,
    paddingRightPx: Float,
    spreadGutterPx: Float?,
): Float {
    val stridePx = viewportWidthPx / columnCount.coerceAtLeast(1)
    val insets = readerColumnInsets(
        columnIndex = columnIndex,
        columnCount = columnCount,
        paddingLeftPx = paddingLeftPx,
        paddingRightPx = paddingRightPx,
        spreadGutterPx = spreadGutterPx,
    )
    return (stridePx - insets.leftPx - insets.rightPx).coerceAtLeast(0f)
}

/**
 * 各栏里最窄的那一栏宽度。图片排版按它做上限，保证同一章里的每一栏都放得下；
 * 左右外边距不相等时两栏宽度会差一点，取窄的那一侧。
 */
fun readerNarrowestColumnContentWidth(
    columnCount: Int,
    viewportWidthPx: Int,
    paddingLeftPx: Float,
    paddingRightPx: Float,
    spreadGutterPx: Float?,
): Float {
    val columns = columnCount.coerceAtLeast(1)
    var narrowest = Float.MAX_VALUE
    for (columnIndex in 0 until columns) {
        val width = readerColumnContentWidth(
            columnIndex = columnIndex,
            columnCount = columns,
            viewportWidthPx = viewportWidthPx,
            paddingLeftPx = paddingLeftPx,
            paddingRightPx = paddingRightPx,
            spreadGutterPx = spreadGutterPx,
        )
        if (width < narrowest) narrowest = width
    }
    return narrowest
}
