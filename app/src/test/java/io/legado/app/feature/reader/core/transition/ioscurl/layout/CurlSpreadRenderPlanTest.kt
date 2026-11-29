package io.legado.app.feature.reader.core.transition.ioscurl.layout

import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlBinding
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlConfig
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlDirection
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 双页中缝布局到"快照半幅"的映射：正面翻起的那半页取自当前窗口，纸背与抬起后露出的
 * 半页取自目标窗口，纸背按镜像取样（0.5 / 1.0 起点）。
 */
class CurlSpreadRenderPlanTest {
    private val spread = CurlConfig(
        width = 1600.0,
        height = 1200.0,
        binding = CurlBinding.MiddleHorizontal,
        doubleSided = true,
    )

    @Test
    fun forwardTurnSamplesTheTurningRightHalfAndTheVersoLeftHalf() {
        val layout = CurlLayout.build(spread.copy(direction = CurlDirection.Forward))
        val faces = CurlSpreadRenderPlan.faces(layout, spread.width)
        assertEquals(2, faces.size)
        // 正面：当前窗口右半，正向取样。
        assertEquals(0, faces[0].texture)
        assertTrue(faces[0].front)
        assertEquals(1f, faces[0].uScale, 0f)
        assertEquals(.5f, faces[0].uOffset, 0f)
        assertEquals(CurlRect(800.0, 0.0, 800.0, 1200.0), faces[0].frame)
        // 纸背：目标窗口左半（不是纸面所在的右半），镜像取样 0.5→1.0。
        assertEquals(1, faces[1].texture)
        assertTrue(faces[1].back)
        assertEquals(-1f, faces[1].uScale, 0f)
        assertEquals(.5f, faces[1].uOffset, 0f)
        assertEquals(CurlRect(800.0, 0.0, 800.0, 1200.0), faces[1].frame)

        val underlays = CurlSpreadRenderPlan.underlays(layout, spread.width)
        // 抬起后露出的是目标窗口右半（本半页窗口内），本组左半保持可见。
        assertEquals(2, underlays.size)
        assertEquals(1, underlays[0].texture)
        assertEquals(CurlRect(.5, 0.0, .5, 1.0), underlays[0].source)
        assertEquals(CurlRect(800.0, 0.0, 800.0, 1200.0), underlays[0].frame)
        assertEquals(0, underlays[1].texture)
        assertEquals(CurlRect(0.0, 0.0, .5, 1.0), underlays[1].source)
        assertEquals(CurlRect(0.0, 0.0, 800.0, 1200.0), underlays[1].frame)
    }

    @Test
    fun reverseTurnSamplesTheTurningLeftHalfAndTheVersoRightHalf() {
        val layout = CurlLayout.build(spread.copy(direction = CurlDirection.Reverse))
        val faces = CurlSpreadRenderPlan.faces(layout, spread.width)
        assertEquals(2, faces.size)
        assertEquals(0, faces[0].texture)
        assertTrue(faces[0].front)
        assertEquals(1f, faces[0].uScale, 0f)
        assertEquals(0f, faces[0].uOffset, 0f)
        assertEquals(CurlRect(0.0, 0.0, 800.0, 1200.0), faces[0].frame)
        assertEquals(1, faces[1].texture)
        assertTrue(faces[1].back)
        assertEquals(-1f, faces[1].uScale, 0f)
        // 后退时纸面在左半，背面取目标窗口的右半，镜像起点 1.0。
        assertEquals(1f, faces[1].uOffset, 0f)
        assertEquals(CurlRect(0.0, 0.0, 800.0, 1200.0), faces[1].frame)

        val underlays = CurlSpreadRenderPlan.underlays(layout, spread.width)
        assertEquals(2, underlays.size)
        assertEquals(1, underlays[0].texture)
        assertEquals(CurlRect(0.0, 0.0, .5, 1.0), underlays[0].source)
        assertEquals(CurlRect(0.0, 0.0, 800.0, 1200.0), underlays[0].frame)
        assertEquals(0, underlays[1].texture)
        assertEquals(CurlRect(.5, 0.0, .5, 1.0), underlays[1].source)
        assertEquals(CurlRect(800.0, 0.0, 800.0, 1200.0), underlays[1].frame)
    }

    @Test
    fun singleColumnLayoutKeepsOneFullPagePass() {
        val single = CurlConfig(width = 800.0, height = 1200.0)
        val layout = CurlLayout.build(single)
        assertEquals(1, layout.passes.size)
        assertTrue(layout.underlays.isEmpty())
        assertEquals(0, CurlSpreadRenderPlan.texture(layout.passes.single().source))
    }
}
