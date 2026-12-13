package com.yan.client.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 应用线性图标集（24dp 网格，1.9 描边，圆头）。
 * 用法：Icon(imageVector = AppIcons.Send, tint = ..., contentDescription = ...)
 * 颜色一律由 tint 决定，矢量本身不带主题色。
 */
object AppIcons {

    private fun stroke(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                path(
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.9f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    name = name
                ) { block() }
            }
            .build()

    private fun fill(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                path(fill = SolidColor(Color.Black), name = name) { block() }
            }
            .build()

    /** 圆：两段半圆弧 */
    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = cx + r, y1 = cy)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = cx - r, y1 = cy)
        close()
    }

    val Back = stroke("back") { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) }

    val Send = stroke("send") {
        moveTo(21.5f, 2.5f); lineTo(11f, 13f)
        moveTo(21.5f, 2.5f); lineTo(14.8f, 21.5f); lineTo(11f, 13f); lineTo(2.5f, 9.2f); close()
    }

    val Camera = stroke("camera") {
        moveTo(4f, 8.2f); lineTo(7.4f, 8.2f); lineTo(9.1f, 5.2f); lineTo(14.9f, 5.2f); lineTo(16.6f, 8.2f)
        lineTo(20f, 8.2f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        circle(12f, 13.4f, 2.9f)
    }

    val Shop = stroke("shop") {
        moveTo(6f, 8f); lineTo(18f, 8f); lineTo(19f, 20f); lineTo(5f, 20f); close()
        moveTo(9f, 8f); lineTo(9f, 6.5f)
        arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 15f, y1 = 6.5f)
        lineTo(15f, 8f)
    }

    val Settings = stroke("settings") {
        moveTo(4f, 7f); lineTo(12.6f, 7f); moveTo(16.6f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(7.6f, 12f); moveTo(11.6f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(12.6f, 17f); moveTo(16.6f, 17f); lineTo(20f, 17f)
        circle(14.6f, 7f, 1.9f); circle(9.6f, 12f, 1.9f); circle(14.6f, 17f, 1.9f)
    }

    val Logout = stroke("logout") {
        moveTo(14f, 4f); lineTo(18f, 4f)
        arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 19.2f, y1 = 5.2f)
        lineTo(19.2f, 18.8f)
        arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 18f, y1 = 20f)
        lineTo(14f, 20f)
        moveTo(9f, 8f); lineTo(5f, 12f); lineTo(9f, 16f)
        moveTo(5f, 12f); lineTo(15f, 12f)
    }

    val Add = stroke("add") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }

    val Trash = stroke("trash") {
        moveTo(5f, 7f); lineTo(19f, 7f)
        moveTo(9.2f, 7f); lineTo(9.2f, 5f); lineTo(14.8f, 5f); lineTo(14.8f, 7f)
        moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
        moveTo(10.2f, 11f); lineTo(10.2f, 16f); moveTo(13.8f, 11f); lineTo(13.8f, 16f)
    }

    val Search = stroke("search") {
        circle(11f, 11f, 7f)
        moveTo(16.2f, 16.2f); lineTo(21f, 21f)
    }

    val Navigate = stroke("navigate") {
        circle(12f, 12f, 9f)
        moveTo(15.6f, 8.4f); lineTo(13.2f, 13.2f); lineTo(8.4f, 15.6f); lineTo(10.8f, 10.8f); close()
    }

    val Chat = stroke("chat") {
        moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 16f); lineTo(10f, 16f)
        lineTo(6f, 20f); lineTo(6f, 16f); lineTo(4f, 16f); close()
    }

    val Sparkle = fill("sparkle") {
        moveTo(12f, 2.5f); lineTo(13.85f, 8.65f); lineTo(20f, 10.5f)
        lineTo(13.85f, 12.35f); lineTo(12f, 18.5f); lineTo(10.15f, 12.35f)
        lineTo(4f, 10.5f); lineTo(10.15f, 8.65f); close()
        moveTo(19f, 2.5f); lineTo(19.7f, 4.8f); lineTo(22f, 5.5f)
        lineTo(19.7f, 6.2f); lineTo(19f, 8.5f); lineTo(18.3f, 6.2f)
        lineTo(16f, 5.5f); lineTo(18.3f, 4.8f); close()
    }

    val Cart = stroke("cart") {
        moveTo(3f, 4f); lineTo(5f, 4f); lineTo(7.2f, 15f); lineTo(17.2f, 15f); lineTo(19.2f, 6.5f); lineTo(6.2f, 6.5f)
        circle(9.2f, 19f, 1.5f); circle(16.2f, 19f, 1.5f)
    }

    val Receipt = stroke("receipt") {
        moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f); lineTo(15f, 18.8f); lineTo(12f, 21f)
        lineTo(9f, 18.8f); lineTo(6f, 21f); close()
        moveTo(9.2f, 8f); lineTo(14.8f, 8f); moveTo(9.2f, 12.2f); lineTo(14.8f, 12.2f)
    }

    val Sun = stroke("sun") {
        circle(12f, 12f, 4f)
        moveTo(12f, 2.2f); lineTo(12f, 4.4f); moveTo(12f, 19.6f); lineTo(12f, 21.8f)
        moveTo(2.2f, 12f); lineTo(4.4f, 12f); moveTo(19.6f, 12f); lineTo(21.8f, 12f)
        moveTo(5.1f, 5.1f); lineTo(6.7f, 6.7f); moveTo(17.3f, 17.3f); lineTo(18.9f, 18.9f)
        moveTo(18.9f, 5.1f); lineTo(17.3f, 6.7f); moveTo(6.7f, 17.3f); lineTo(5.1f, 18.9f)
    }

    val Moon = fill("moon") {
        moveTo(20.2f, 14.6f)
        arcTo(8.6f, 8.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 9.4f, y1 = 3.8f)
        arcTo(8.6f, 8.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 20.2f, y1 = 14.6f)
        close()
    }

    val Contrast = stroke("contrast") {
        circle(12f, 12f, 9f)
        moveTo(12f, 3f)
        arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 21f)
        close()
    }

    val Volume = stroke("volume") {
        moveTo(4f, 9.2f); lineTo(7.2f, 9.2f); lineTo(11.2f, 5f); lineTo(11.2f, 19f)
        lineTo(7.2f, 14.8f); lineTo(4f, 14.8f); close()
        moveTo(15f, 9.5f)
        arcTo(3.4f, 3.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 15f, y1 = 14.5f)
        moveTo(17.6f, 6.8f)
        arcTo(7.2f, 7.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 17.6f, y1 = 17.2f)
    }

    val Photo = stroke("photo") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(7f, 15f); lineTo(10.2f, 11.2f); lineTo(12.8f, 13.8f); lineTo(15f, 11.6f); lineTo(18f, 15f)
        circle(9f, 9f, 1.2f)
    }

    val Check = stroke("check") { moveTo(5f, 13f); lineTo(9.5f, 17.5f); lineTo(19f, 7.5f) }

    val Refresh = stroke("refresh") {
        moveTo(12f, 4.2f)
        arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 19.8f, y1 = 12f)
        moveTo(19.8f, 6.8f); lineTo(19.8f, 12f); lineTo(14.6f, 12f)
    }

    val Close = stroke("close") { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }

    val User = stroke("user") {
        circle(12f, 8f, 3.6f)
        moveTo(4.8f, 20f)
        arcTo(7.2f, 7.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 19.2f, y1 = 20f)
    }

    val Tag = stroke("tag") {
        moveTo(3.5f, 12.2f); lineTo(12.2f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 11.8f); lineTo(11.8f, 20.5f); close()
        circle(16.6f, 7.4f, 1.1f)
    }

    /** 品牌灯标：同心圆环 + 圆心点 */
    val Brand: ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
                circle(12f, 12f, 9f)
            }
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
                circle(12f, 12f, 4.6f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(12f, 12f, 1.7f)
            }
        }
        .build()
}
