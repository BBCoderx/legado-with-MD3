package io.legado.app.feature.reader.platform.ioscurl

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.Mesh
import android.graphics.MeshSpecification
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.RequiresApi
import io.legado.app.feature.reader.core.transition.ioscurl.layout.CurlUnderlayRenderPlan
import io.legado.app.feature.reader.core.transition.ioscurl.math.BinaryMath
import io.legado.app.feature.reader.core.transition.ioscurl.mesh.CurlDrawBatch
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlRect
import io.legado.app.feature.reader.platform.ReaderSpreadAxis
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** HWUI fast path for page snapshots recorded over a full opaque background. */
@RequiresApi(34)
internal class IosCurlCanvasRenderer(val current: Bitmap, val target: Bitmap) {
    private val pages = arrayOf(current, target)
    private val shaders = pages.map { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paint = Paint().apply {
        color = Color.WHITE
        isFilterBitmap = true
        isDither = false
    }
    private val bounds = RectF(0f, 0f, current.width.toFloat(), current.height.toFloat())
    private val specification = MeshSpecification.make(
        arrayOf(
            MeshSpecification.Attribute(MeshSpecification.TYPE_FLOAT2, 0, "xy"),
            MeshSpecification.Attribute(MeshSpecification.TYPE_FLOAT2, 8, "uv"),
            MeshSpecification.Attribute(MeshSpecification.TYPE_FLOAT4, 16, "tint"),
        ),
        32,
        arrayOf(
            MeshSpecification.Varying(MeshSpecification.TYPE_FLOAT2, "uv"),
            MeshSpecification.Varying(MeshSpecification.TYPE_FLOAT4, "tint"),
        ),
        "Varyings main(const Attributes a){Varyings v;v.position=a.xy;v.uv=a.uv;v.tint=a.tint;return v;}",
        "float2 main(const Varyings v,out float4 color){color=v.tint;return v.uv;}",
        ColorSpace.get(ColorSpace.Named.SRGB),
        MeshSpecification.ALPHA_TYPE_PREMULTIPLIED,
    )

    /**
     * [opaquePageBackground] is the host's full-page background contract, not Bitmap.hasAlpha.
     * Partial underlays and translucent pages require the existing GL compositing path.
     *
     * 输出面永远是整页：一片纸面可能只有半幅（双页），它的顶点按 [CurlPassGeometry.originX]
     * 平移后再落进整屏 canvas，越出自身半幅的部分照常画到另一半上。
     */
    fun draw(
        canvas: Canvas,
        passes: List<CurlPassGeometry>,
        underlays: List<CurlUnderlayRenderPlan>,
        underTexture: Int,
        width: Double,
        height: Double,
        opaquePageBackground: Boolean,
        spreadAxis: ReaderSpreadAxis? = null,
    ) {
        require(canvas.isHardwareAccelerated)
        require(canDraw(width, height, underlays, opaquePageBackground))
        val logicalWidth = width.toFloat()
        val logicalHeight = height.toFloat()
        // Validate and allocate before painting, so unsupported packets cannot leave a partial page.
        val meshes = passes.map { pass ->
            pass.mesh.batches.map { batch ->
                require(
                    batch.primitive == 2 && batch.blendFunction == 3 && batch.blendEnabled &&
                        (batch.mode == 0 || batch.mode == 3 || batch.mode == 12)
                )
                if (batch.count == 0) null else createMesh(
                    batch, pass, logicalWidth, logicalHeight,
                )
            }
        }
        val saved = canvas.save()
        try {
            canvas.clipRect(bounds)
            val underlayState = canvas.save()
            canvas.scale(current.width / logicalWidth, current.height / logicalHeight)
            paint.shader = null
            paint.blendMode = BlendMode.SRC
            if (underlays.isEmpty()) {
                canvas.drawBitmap(pages[underTexture], null,
                    RectF(0f, 0f, logicalWidth, logicalHeight), paint)
            } else for (underlay in underlays) {
                val page = pages[underlay.texture]
                canvas.drawBitmap(
                    page,
                    sourceRect(underlay.source, page),
                    RectF(underlay.frame.x.toFloat(), underlay.frame.y.toFloat(),
                        (underlay.frame.x + underlay.frame.width).toFloat(),
                        (underlay.frame.y + underlay.frame.height).toFloat()),
                    paint,
                )
            }
            canvas.restoreToCount(underlayState)
            spreadAxis?.draw(canvas, current.width / 2f, axisPaint)
            for (index in meshes.indices) {
                val pass = passes[index]
                for (batchIndex in meshes[index].indices) {
                    val mesh = meshes[index][batchIndex] ?: continue
                    val batch = pass.mesh.batches[batchIndex]
                    paint.blendMode = if (batch.blendEnabled) BlendMode.SRC_OVER else BlendMode.SRC
                    paint.shader = if (batch.mode == 0) null else shaders[pass.texture]
                    canvas.drawMesh(
                        mesh,
                        if (batch.mode == 12) BlendMode.DST_IN else BlendMode.MODULATE,
                        paint,
                    )
                }
            }
        } finally {
            canvas.restoreToCount(saved)
        }
    }

    /**
     * SRC 混合的底图必须先把整页铺满，否则被清掉的位置会顶掉阅读器底色。
     * 双页的两层半幅底图互补，单层都不覆盖整页，但裁到页面内的面积之和等于整页。
     */
    fun canDraw(
        width: Double,
        height: Double,
        underlays: List<CurlUnderlayRenderPlan>,
        opaquePageBackground: Boolean,
    ): Boolean {
        if (!opaquePageBackground) return false
        if (underlays.isEmpty()) return true
        var covered = 0.0
        for (underlay in underlays) {
            val left = max(underlay.frame.x, 0.0)
            val top = max(underlay.frame.y, 0.0)
            val right = min(underlay.frame.x + underlay.frame.width, width)
            val bottom = min(underlay.frame.y + underlay.frame.height, height)
            if (right > left && bottom > top) covered += (right - left) * (bottom - top)
        }
        return covered >= width * height - 0.5
    }

    private fun sourceRect(source: CurlRect, page: Bitmap): Rect = Rect(
        (source.x * page.width).roundToInt(),
        (source.y * page.height).roundToInt(),
        ((source.x + source.width) * page.width).roundToInt(),
        ((source.y + source.height) * page.height).roundToInt(),
    )

    private fun createMesh(
        batch: CurlDrawBatch,
        pass: CurlPassGeometry,
        width: Float,
        height: Float,
    ): Mesh {
        val vertices = ByteBuffer.allocateDirect(batch.vertexCount * 32)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        val source = ByteBuffer.wrap(batch.vertices).order(ByteOrder.LITTLE_ENDIAN)
        val page = pages[pass.texture]
        val uScale = pass.uScale * page.width
        val uOffset = pass.uOffset * page.width
        val vScale = pass.vScale * page.height
        val xToNdc = 2f / width
        val yToNdc = -2f / height
        val halfWidth = current.width * .5f
        val halfHeight = current.height * .5f
        val originX = pass.originX.toFloat()
        repeat(batch.vertexCount) { vertex ->
            val at = vertex * 64
            // Match the GLES projection and viewport rounding before interpolating on HWUI's pixel grid.
            val x = ((source.getFloat(at) + originX) * xToNdc - 1f + 1f) * halfWidth
            val y = (1f - (source.getFloat(at + 4) * yToNdc + 1f)) * halfHeight
            vertices.put(x).put(y)
                .put(source.getFloat(at + 16) * uScale + uOffset).put(source.getFloat(at + 20) * vScale)
            repeat(4) { channel ->
                vertices.put(BinaryMath.halfToFloat(source.getShort(at + 40 + channel * 2).toInt() and 65535))
            }
        }
        vertices.flip()
        val indices = batch.indices ?: return Mesh(specification, Mesh.TRIANGLE_STRIP, vertices,
            batch.count, bounds)
        val elements = ByteBuffer.allocateDirect(batch.count * 2).order(ByteOrder.nativeOrder())
            .asShortBuffer().apply { put(indices, 0, batch.count); flip() }
        return Mesh(specification, Mesh.TRIANGLE_STRIP, vertices, batch.vertexCount, elements, bounds)
    }
}
