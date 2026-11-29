package io.legado.app.feature.reader.core.transition.ioscurl.layout

import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlRect

/**
 * 双页（中缝绑定）时一片卷曲纸面在宿主快照里的取材位置。
 *
 * 宿主为一次翻页准备两张整幅快照：[CurlSpreadRenderPlan.OUTGOING] 是正在离开的窗口，
 * [CurlSpreadRenderPlan.INCOMING] 是即将进入的窗口。`MiddleHorizontal` 把每张整幅切成
 * 左右两半，所以一片纸面 = (快照, 半幅)。翻动纸的正面是离开窗口里被翻起的那半页；纸背
 * 是进入窗口的另一半，并且是镜像的——绕书脊翻过来的纸，背面在折页反射把它扳正之前，
 * 看到的正是印刷内容的镜像。
 *
 * @property frame 该纸面自身坐标原点的逻辑位置。生成的网格会越出这个矩形，渲染器仍按
 *   整屏输出绘制，所以 [CurlRect] 不是裁剪框。
 * @property texture 快照序号，见 [CurlSpreadRenderPlan.OUTGOING] / [CurlSpreadRenderPlan.INCOMING]。
 * @property uScale +1 表示沿自身 x 正向取样，-1 表示背面镜像取样。
 * @property uOffset 纸面自身 x = 0 处对应的归一化纹理 u。
 * @property front 是否绘制正面条带。
 * @property back 是否绘制纸背条带与投影。
 */
internal data class CurlFaceRenderPlan(
    val frame: CurlRect,
    val texture: Int,
    val uScale: Float,
    val uOffset: Float,
    val front: Boolean,
    val back: Boolean,
)

/**
 * 纸片下方的一层平铺半页。
 *
 * @property texture 快照序号。
 * @property source 该快照内的归一化取材矩形（0..1），渲染器再换算成纹理像素。
 * @property frame 容器逻辑坐标里的目标矩形。
 */
internal data class CurlUnderlayRenderPlan(
    val texture: Int,
    val source: CurlRect,
    val frame: CurlRect,
)

/**
 * 把 [CurlLayout] 的中性图层计划翻译成"哪张快照的哪半幅"。
 *
 * 只有中缝绑定会给出半幅 frame；单页布局仍是一整幅一个 pass、空 underlay，由渲染器的
 * 单页分支按原样处理。半幅位置一律从 `CurlLayout` 的 frame 相对容器宽度换算，不再
 * 依赖外部再传一次栏数，避免组合层与绘制层对"是否双页"的判断不一致。
 */
internal object CurlSpreadRenderPlan {
    /** 正在离开的窗口；翻动纸的正面印在它上面。 */
    const val OUTGOING = 0

    /** 即将进入的窗口；纸背与抬起后露出的那半页都取自它。 */
    const val INCOMING = 1

    /** Outgoing 槽位落在当前窗口快照上，Incoming 槽位落在目标窗口快照上。 */
    fun texture(source: CurlPageSource): Int =
        if (source.nativeValue < 2) OUTGOING else INCOMING

    /** 把中缝布局的卷曲面映射到快照半幅；正面正向取样，纸背镜像取样。 */
    fun faces(layout: CurlPageLayout, containerWidth: Double): List<CurlFaceRenderPlan> {
        if (containerWidth <= 0.0) return emptyList()
        return layout.passes.map { pass ->
            val left = pass.frame.x / containerWidth
            val width = pass.frame.width / containerWidth
            // 纸背印的是「另一侧」那半幅，不是纸面所在位置的半幅：前进时纸面在右半，
            // 背面却是目标窗口的左半。用 frame 直接取样会把抬起后露出的那半页（右半）
            // 又画一遍，看起来像背面内容和底下重复。
            val contentLeft = if (pass.mirrorContent) 1.0 - (left + width) else left
            CurlFaceRenderPlan(
                frame = pass.frame,
                texture = texture(pass.source),
                uScale = if (pass.mirrorContent) -1f else 1f,
                // 镜像取样从该半幅的右端往左读，所以起点落在 contentLeft + width。
                uOffset = (if (pass.mirrorContent) contentLeft + width else contentLeft).toFloat(),
                front = pass.front,
                back = pass.back,
            )
        }
    }

    /** 把布局里的静态半页映射到快照半幅；目标矩形沿用布局给出的 frame。 */
    fun underlays(layout: CurlPageLayout, containerWidth: Double): List<CurlUnderlayRenderPlan> {
        if (containerWidth <= 0.0) return emptyList()
        return layout.underlays.map { page ->
            CurlUnderlayRenderPlan(
                texture = texture(page.source),
                source = CurlRect(
                    x = page.frame.x / containerWidth,
                    y = 0.0,
                    width = page.frame.width / containerWidth,
                    height = 1.0,
                ),
                frame = page.frame,
            )
        }
    }
}
