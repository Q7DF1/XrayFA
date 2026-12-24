// Extracted verbatim from Google Material Icons (androidx.compose.material:material-icons-* 1.7.8).
// Licensed under the Apache License, Version 2.0 (see LICENSES/Apache-2.0.txt).

package com.android.xrayfa.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

object AutoMirroredFilledIcons {
    private var _arrowBack: ImageVector? = null
    val ArrowBack: ImageVector
        get() {
            _arrowBack?.let { return it }
            return materialIcon(name = "AutoMirrored.Filled.ArrowBack", autoMirror = true) {
                materialPath {
                    moveTo(20.0f, 11.0f)
                    horizontalLineTo(7.83f)
                    lineToRelative(5.59f, -5.59f)
                    lineTo(12.0f, 4.0f)
                    lineToRelative(-8.0f, 8.0f)
                    lineToRelative(8.0f, 8.0f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(7.83f, 13.0f)
                    horizontalLineTo(20.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                }
            }.also { _arrowBack = it }
        }

    private var _label: ImageVector? = null
    val Label: ImageVector
        get() {
            _label?.let { return it }
            return materialIcon(name = "AutoMirrored.Filled.Label", autoMirror = true) {
                materialPath {
                    moveTo(17.63f, 5.84f)
                    curveTo(17.27f, 5.33f, 16.67f, 5.0f, 16.0f, 5.0f)
                    lineTo(5.0f, 5.01f)
                    curveTo(3.9f, 5.01f, 3.0f, 5.9f, 3.0f, 7.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 1.99f, 2.0f, 1.99f)
                    lineTo(16.0f, 19.0f)
                    curveToRelative(0.67f, 0.0f, 1.27f, -0.33f, 1.63f, -0.84f)
                    lineTo(22.0f, 12.0f)
                    lineToRelative(-4.37f, -6.16f)
                    close()
                }
            }.also { _label = it }
        }

    private var _send: ImageVector? = null
    val Send: ImageVector
        get() {
            _send?.let { return it }
            return materialIcon(name = "AutoMirrored.Filled.Send", autoMirror = true) {
                materialPath {
                    moveTo(2.01f, 21.0f)
                    lineTo(23.0f, 12.0f)
                    lineTo(2.01f, 3.0f)
                    lineTo(2.0f, 10.0f)
                    lineToRelative(15.0f, 2.0f)
                    lineToRelative(-15.0f, 2.0f)
                    close()
                }
            }.also { _send = it }
        }

}

object AutoMirroredOutlinedIcons {
    private var _arrowForward: ImageVector? = null
    val ArrowForward: ImageVector
        get() {
            _arrowForward?.let { return it }
            return materialIcon(name = "AutoMirrored.Outlined.ArrowForward", autoMirror = true) {
                materialPath {
                    moveTo(12.0f, 4.0f)
                    lineToRelative(-1.41f, 1.41f)
                    lineTo(16.17f, 11.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(12.17f)
                    lineToRelative(-5.58f, 5.59f)
                    lineTo(12.0f, 20.0f)
                    lineToRelative(8.0f, -8.0f)
                    lineToRelative(-8.0f, -8.0f)
                    close()
                }
            }.also { _arrowForward = it }
        }

    private var _keyboardArrowRight: ImageVector? = null
    val KeyboardArrowRight: ImageVector
        get() {
            _keyboardArrowRight?.let { return it }
            return materialIcon(name = "AutoMirrored.Outlined.KeyboardArrowRight", autoMirror = true) {
                materialPath {
                    moveTo(8.59f, 16.59f)
                    lineTo(13.17f, 12.0f)
                    lineTo(8.59f, 7.41f)
                    lineTo(10.0f, 6.0f)
                    lineToRelative(6.0f, 6.0f)
                    lineToRelative(-6.0f, 6.0f)
                    lineToRelative(-1.41f, -1.41f)
                    close()
                }
            }.also { _keyboardArrowRight = it }
        }

    private var _sort: ImageVector? = null
    val Sort: ImageVector
        get() {
            _sort?.let { return it }
            return materialIcon(name = "AutoMirrored.Outlined.Sort", autoMirror = true) {
                materialPath {
                    moveTo(3.0f, 18.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 16.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(3.0f, 6.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(18.0f)
                    lineTo(21.0f, 6.0f)
                    lineTo(3.0f, 6.0f)
                    close()
                    moveTo(3.0f, 13.0f)
                    horizontalLineToRelative(12.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _sort = it }
        }

}
