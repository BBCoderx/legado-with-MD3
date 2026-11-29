package io.legado.app.domain.model.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 双页那套边距存在 `readConfig.json` 里的串格式：`left,top,right,bottom`（dp）。
 *
 * 这份串会跟着配置导入导出，所以要挡住缺项、非数字、负数；非法输入一律 null，
 * 由 `ReadBookConfig` 回落到单页那套，而不是把边距读成 0。
 */
class ReadPaddingTest {

    @Test
    fun `编解码往返保持四个值`() {
        val padding = ReadPadding(left = 8, top = 0, right = 12, bottom = 6)
        assertEquals("8,0,12,6", ReadPadding.encode(padding))
        assertEquals(padding, ReadPadding.decode("8,0,12,6"))
        assertEquals(padding, ReadPadding.decode(" 8 , 0 ,12, 6 "))
    }

    @Test
    fun `缺项与非法值都按未设置处理`() {
        assertNull(ReadPadding.decode(null))
        assertNull(ReadPadding.decode(""))
        assertNull(ReadPadding.decode("   "))
        assertNull(ReadPadding.decode("8,8,8"))
        assertNull(ReadPadding.decode("8,8,8,8,8"))
        assertNull(ReadPadding.decode("8,x,8,8"))
        assertNull(ReadPadding.decode("8,8,-1,8"))
    }

    @Test
    fun `离谱的大值按上限收口`() {
        assertEquals(600, ReadPadding.decode("9999,0,0,0")?.left)
        assertEquals(0, ReadPadding.decode("0,0,0,0")?.bottom)
    }
}
