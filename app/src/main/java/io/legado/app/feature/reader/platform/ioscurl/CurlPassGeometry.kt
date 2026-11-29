package io.legado.app.feature.reader.platform.ioscurl

import io.legado.app.feature.reader.core.transition.ioscurl.mesh.CurlMeshFrame

/**
 * 一片待绘制的卷曲纸面：网格 + 取样映射 + 输出位移。
 *
 * 网格坐标只覆盖纸面自身（单页整幅、双页半幅）；真正的输出面永远是整页，纸面越出自身
 * 矩形时（折到书脊另一侧）由 [originX] 与渲染器自身的视口决定可见范围。
 *
 * @property mesh 该片的网格批次。
 * @property texture 快照序号：0 = 当前窗口，1 = 目标窗口。
 * @property uScale 网格 u → 归一化纹理 u 的比例（1 / 取样纹理像素宽度）。
 * @property uOffset 网格 u = 0 处的归一化纹理 u。
 * @property vScale 网格 v → 归一化纹理 v 的比例。
 * @property originX 网格 x = 0 在输出整页里的逻辑 x。
 */
internal data class CurlPassGeometry(
    val mesh: CurlMeshFrame,
    val texture: Int,
    val uScale: Float,
    val uOffset: Float,
    val vScale: Float,
    val originX: Double,
)
