package io.legado.app.feature.reader.core.layout

import io.legado.app.feature.reader.core.model.ReaderElement
import io.legado.app.feature.reader.core.model.ReaderTextStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 双页书脊中缝（`spreadGutterPx`）。
 *
 * 旧行为：两栏都扣一次左右边距，中缝 = paddingLeft + paddingRight，改任一边会同时改
 * 一个外侧边距和中缝。设了中缝之后：外侧边距只由左右边距决定，中缝固定、两栏各占一半。
 */
class ReaderSpreadGutterTest {
    private val style = ReaderTextStyle(0, 10f)
    private val text = "甲乙丙丁戊己庚辛壬癸子丑寅卯辰巳午未申酉"

    private fun config(
        left: Float = 5f,
        right: Float = 5f,
        gutter: Float? = null,
        columns: Int = 2,
        widthPx: Int = 100,
    ) = ReaderPaginationConfig(
        chapterIndex = 0,
        chapterTitle = "",
        viewportWidthPx = widthPx,
        viewportHeightPx = 40,
        paddingLeftPx = left,
        paddingRightPx = right,
        paddingTopPx = 0f,
        paddingBottomPx = 0f,
        lineHeightPx = 20f,
        baselineOffsetPx = 15f,
        columnCount = columns,
        spreadGutterPx = gutter,
    )

    private fun paragraph(value: String) = ReaderMeasuredBlock.InlineParagraph(
        items = value.mapIndexed { index, char ->
            ReaderMeasuredInlineItem.Text(char.toString(), 10f, style, index)
        },
        indentCharacters = 0,
        alignment = ReaderTextAlignment.START,
        lineHeightPx = 20f,
        baselineOffsetPx = 15f,
        baseTextSizePx = 10f,
    )

    @Test
    fun unsetGutterKeepsTheLegacyGeometry() {
        val config = config()
        assertEquals(5f, config.columnInsetsAt(0).leftPx, 0f)
        assertEquals(5f, config.columnInsetsAt(0).rightPx, 0f)
        assertEquals(5f, config.columnInsetsAt(1).leftPx, 0f)
        assertEquals(40f, config.contentWidthPx, 0f)
        val glyphs = ReaderPaginator.paginateBlocks(listOf(paragraph(text)), config)
            .first().elements.filterIsInstance<ReaderElement.Text>()
        assertEquals(5f, glyphs[0].bounds.left, 0f)
        assertEquals(55f, glyphs[8].bounds.left, 0f)
    }

    @Test
    fun gutterIsSplitBetweenTheTwoColumns() {
        val config = config(gutter = 4f)
        assertEquals(5f, config.columnInsetsAt(0).leftPx, 0f)
        assertEquals(2f, config.columnInsetsAt(0).rightPx, 0f)
        assertEquals(2f, config.columnInsetsAt(1).leftPx, 0f)
        assertEquals(5f, config.columnInsetsAt(1).rightPx, 0f)
        assertEquals(43f, config.columnContentWidthAt(0), 0f)
        assertEquals(43f, config.columnContentWidthAt(1), 0f)
        val glyphs = ReaderPaginator.paginateBlocks(listOf(paragraph(text)), config)
            .first().elements.filterIsInstance<ReaderElement.Text>()
        assertEquals(5f, glyphs[0].bounds.left, 0f)
        // 后一栏从书脊右侧半个中缝起，不再多扣一次左外边距。
        assertEquals(52f, glyphs[8].bounds.left, 0f)
    }

    @Test
    fun asymmetricOuterMarginsKeepTheGutter() {
        val config = config(left = 8f, right = 2f, gutter = 6f)
        assertEquals(8f, config.columnInsetsAt(0).leftPx, 0f)
        assertEquals(3f, config.columnInsetsAt(0).rightPx, 0f)
        assertEquals(3f, config.columnInsetsAt(1).leftPx, 0f)
        assertEquals(2f, config.columnInsetsAt(1).rightPx, 0f)
        assertEquals(39f, config.columnContentWidthAt(0), 0f)
        assertEquals(45f, config.columnContentWidthAt(1), 0f)
        assertEquals(53f, config.columnLeftAt(1), 0f)
        // 图片按窄的一栏收口，两栏都放得下。
        assertEquals(39f, config.narrowestColumnContentWidthPx, 0f)
    }

    @Test
    fun singleColumnIgnoresTheGutter() {
        val config = config(left = 0f, right = 0f, gutter = 40f, columns = 1, widthPx = 47)
        assertEquals(0f, config.columnInsetsAt(0).leftPx, 0f)
        assertEquals(47f, config.columnContentWidthAt(0), 0f)
    }

    @Test
    fun zeroGutterTouchesBothColumnsAtTheSpine() {
        val config = config(gutter = 0f)
        assertEquals(45f, config.columnContentWidthAt(0), 0f)
        assertEquals(45f, config.columnContentWidthAt(1), 0f)
        assertEquals(50f, config.columnLeftAt(1), 0f)
    }
}
