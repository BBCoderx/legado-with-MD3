package io.legado.app.feature.reader.core.transition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 双页折页窗口：横屏双页时一页位图里并排两栏、书脊在中间。折页只翻半张纸，
 * 单页时窗口必须退化成整页（逐帧与改造前一致）。
 *
 * 四层取材（前进）：底层左半 = 本组左页、底层右半 = 下一组右页、
 * 正面 = 本组右页、背面 = 下一组左页。
 */
class ReaderCurlSpreadPolicyTest {

    private val pageWidth = 1000f

    @Test
    fun singleColumnKeepsTheLegacyWholePageWindow() {
        assertEquals(1, ReaderCurlSpreadPolicy.columns(1))
        assertFalse(ReaderCurlSpreadPolicy.isSpread(1))
        assertEquals(pageWidth, ReaderCurlSpreadPolicy.sheetWidth(pageWidth, 1), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sheetLeftPx(pageWidth, 1, ReaderTurnDirection.NEXT), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sheetLeftPx(pageWidth, 1, ReaderTurnDirection.PREVIOUS), 0f)
        // 单页时正面与背面都取整幅：所有偏移为 0，换算退化成恒等变换。
        assertEquals(0f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 1, ReaderCurlHalf.LEFT), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 1, ReaderCurlHalf.RIGHT), 0f)
    }

    @Test
    fun forwardTurnPeelsTheRightHalfIntoTheCentreSpine() {
        assertTrue(ReaderCurlSpreadPolicy.isSpread(2))
        assertEquals(500f, ReaderCurlSpreadPolicy.sheetWidth(pageWidth, 2), 0f)
        // 前进翻右半：正面是本组右页，背面是下一组左页。
        assertEquals(ReaderCurlHalf.RIGHT, ReaderCurlSpreadPolicy.turningHalf(ReaderTurnDirection.NEXT))
        assertEquals(ReaderCurlHalf.LEFT, ReaderCurlSpreadPolicy.backHalf(ReaderTurnDirection.NEXT))
        // 窗口原点落在书脊（整幅中点）。
        assertEquals(500f, ReaderCurlSpreadPolicy.sheetLeftPx(pageWidth, 2, ReaderTurnDirection.NEXT), 0f)
        // 正面取右半、纸背取左半。
        assertEquals(-500f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 2, ReaderCurlHalf.RIGHT), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 2, ReaderCurlHalf.LEFT), 0f)
    }

    @Test
    fun backwardTurnPeelsTheLeftHalfIntoTheCentreSpine() {
        // 后退完全镜像：正面是本组左页，背面是上一组右页，窗口原点在整幅左缘。
        assertEquals(ReaderCurlHalf.LEFT, ReaderCurlSpreadPolicy.turningHalf(ReaderTurnDirection.PREVIOUS))
        assertEquals(ReaderCurlHalf.RIGHT, ReaderCurlSpreadPolicy.backHalf(ReaderTurnDirection.PREVIOUS))
        assertEquals(0f, ReaderCurlSpreadPolicy.sheetLeftPx(pageWidth, 2, ReaderTurnDirection.PREVIOUS), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 2, ReaderCurlHalf.LEFT), 0f)
        assertEquals(-500f, ReaderCurlSpreadPolicy.sourceOffsetPx(pageWidth, 2, ReaderCurlHalf.RIGHT), 0f)
    }

    @Test
    fun sheetAlwaysFillsItsHalfAndTheBackTakesTheOppositeHalf() {
        listOf(ReaderTurnDirection.NEXT, ReaderTurnDirection.PREVIOUS).forEach { direction ->
            // 纸背必须取自"另一侧"那半，否则落定时盖住的还是被翻走的那一页。
            val turning = ReaderCurlSpreadPolicy.turningHalf(direction)
            val back = ReaderCurlSpreadPolicy.backHalf(direction)
            if (turning == ReaderCurlHalf.LEFT) {
                assertEquals(ReaderCurlHalf.RIGHT, back)
            } else {
                assertEquals(ReaderCurlHalf.LEFT, back)
            }
            // 窗口（半幅）在整幅里的位置 + 宽度必须刚好铺满整幅，不能有缝也不能越界。
            val left = ReaderCurlSpreadPolicy.halfLeftPx(pageWidth, 2, turning)
            val width = ReaderCurlSpreadPolicy.sheetWidth(pageWidth, 2)
            assertTrue(left >= 0f)
            assertTrue(left + width <= pageWidth + .001f)
        }
    }

    @Test
    fun liftIsZeroWhenFlatAndMaximalHalfway() {
        // foldX = 纸边（平放）与 foldX = 书脊（已落平）两端都取 0：阴影自然收干净。
        assertEquals(0f, ReaderCurlSpreadPolicy.lift(500f, 500f), .0001f)
        assertEquals(0f, ReaderCurlSpreadPolicy.lift(0f, 500f), .0001f)
        // 折到一半最"立"。
        assertEquals(1f, ReaderCurlSpreadPolicy.lift(250f, 500f), .0001f)
        assertEquals(.7071f, ReaderCurlSpreadPolicy.lift(375f, 500f), .001f)
        // 退化输入不产出 NaN。
        assertEquals(0f, ReaderCurlSpreadPolicy.lift(100f, 0f), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.lift(-100f, 500f), .0001f)
        assertEquals(0f, ReaderCurlSpreadPolicy.lift(900f, 500f), .0001f)
    }

    @Test
    fun committedSpreadSettlesOnTheSpineNotTheFarEdge() {
        // 绘制窗口只有半页，收尾目标也必须落在书脊（整幅中点）：纸背到此正好盖住屏幕另一侧，
        // 换页在它下面完成。沿用 ±整幅会让纸片多滑半幅、从屏幕最左缘飞出。
        listOf(ReaderTurnDirection.NEXT, ReaderTurnDirection.PREVIOUS).forEach { direction ->
            assertEquals(
                500f,
                ReaderCurlSpreadPolicy.settledScreenX(direction, true, pageWidth, 2),
                0f,
            )
        }
        // 单栏 / 未提交（纸片弹回）保持旧的整幅收尾，逐帧与改造前一致。
        assertEquals(
            -pageWidth,
            ReaderCurlSpreadPolicy.settledScreenX(ReaderTurnDirection.NEXT, true, pageWidth, 1),
            0f,
        )
        assertEquals(
            pageWidth,
            ReaderCurlSpreadPolicy.settledScreenX(ReaderTurnDirection.PREVIOUS, false, pageWidth, 2),
            0f,
        )
        assertEquals(
            -pageWidth,
            ReaderCurlSpreadPolicy.settledScreenX(ReaderTurnDirection.PREVIOUS, false, pageWidth, 1),
            0f,
        )
    }

    @Test
    fun columnCountIsClampedToThePaginatorRange() {
        // 分页器只允许 1..2 栏；越界值必须收敛，避免除零或负宽度窗口。
        assertEquals(500f, ReaderCurlSpreadPolicy.sheetWidth(pageWidth, 5), 0f)
        assertEquals(pageWidth, ReaderCurlSpreadPolicy.sheetWidth(pageWidth, 0), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sheetWidth(0f, 2), 0f)
        assertEquals(0f, ReaderCurlSpreadPolicy.sheetLeftPx(0f, 2, ReaderTurnDirection.NEXT), 0f)
    }
}
