// Material icon builder and registry extracted from Google Material Icons (Apache-2.0).
// Replaces material-icons-core and material-icons-extended with only the icons used by XrayFA.
//
// Convention (AGENT.md R-10):
// - Do NOT re-add material-icons-core or material-icons-extended dependencies.
// - Import `com.android.xrayfa.shared.ui.icons.Icons` everywhere in :shared and :androidApp.
// - To add a new icon, add a lazy-cached `ImageVector` property to the matching style file
//   (FilledIcons.kt, OutlinedIcons.kt, RoundedIcons.kt, or AutoMirroredIcons.kt) using
//   `materialIcon(...)` + `materialPath { ... }` (24dp viewport; `autoMirror = true` in
//   AutoMirroredIcons.kt).

package com.android.xrayfa.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.DefaultFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object Icons {
    val Filled = FilledIcons
    val Default = FilledIcons
    val Outlined = OutlinedIcons
    val Rounded = RoundedIcons

    object AutoMirrored {
        val Filled = AutoMirroredFilledIcons
        val Outlined = AutoMirroredOutlinedIcons
    }
}

private const val MaterialIconDimension = 24f

internal inline fun materialIcon(
    name: String,
    autoMirror: Boolean = false,
    block: ImageVector.Builder.() -> ImageVector.Builder,
): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = MaterialIconDimension.dp,
        defaultHeight = MaterialIconDimension.dp,
        viewportWidth = MaterialIconDimension,
        viewportHeight = MaterialIconDimension,
        autoMirror = autoMirror,
    ).block().build()

internal inline fun ImageVector.Builder.materialPath(
    fillAlpha: Float = 1f,
    strokeAlpha: Float = 1f,
    pathFillType: PathFillType = DefaultFillType,
    pathBuilder: PathBuilder.() -> Unit,
): ImageVector.Builder =
    path(
        fill = SolidColor(Color.Black),
        fillAlpha = fillAlpha,
        stroke = null,
        strokeAlpha = strokeAlpha,
        strokeLineWidth = 1f,
        strokeLineCap = StrokeCap.Butt,
        strokeLineJoin = StrokeJoin.Bevel,
        strokeLineMiter = 1f,
        pathFillType = pathFillType,
        pathBuilder = pathBuilder,
    )
