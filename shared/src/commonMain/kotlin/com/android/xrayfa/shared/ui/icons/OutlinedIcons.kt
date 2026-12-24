// Extracted verbatim from Google Material Icons (androidx.compose.material:material-icons-* 1.7.8).
// Licensed under the Apache License, Version 2.0 (see LICENSES/Apache-2.0.txt).

package com.android.xrayfa.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

object OutlinedIcons {
    private var _apps: ImageVector? = null
    val Apps: ImageVector
        get() {
            _apps?.let { return it }
            return materialIcon(name = "Outlined.Apps") {
                materialPath {
                    moveTo(4.0f, 8.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(8.0f, 4.0f)
                    lineTo(4.0f, 4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(10.0f, 20.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(4.0f, 20.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    lineTo(4.0f, 16.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(4.0f, 14.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    lineTo(4.0f, 10.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(10.0f, 14.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(16.0f, 4.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(20.0f, 4.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                    moveTo(10.0f, 8.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(14.0f, 4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(16.0f, 14.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(16.0f, 20.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(4.0f)
                    close()
                }
            }.also { _apps = it }
        }

    private var _badge: ImageVector? = null
    val Badge: ImageVector
        get() {
            _badge?.let { return it }
            return materialIcon(name = "Outlined.Badge") {
                materialPath {
                    moveTo(14.0f, 12.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(-4.0f)
                    close()
                }
                materialPath {
                    moveTo(14.0f, 15.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(-4.0f)
                    close()
                }
                materialPath {
                    moveTo(20.0f, 7.0f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineToRelative(-2.0f)
                    curveTo(9.9f, 2.0f, 9.0f, 2.9f, 9.0f, 4.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.9f, 7.0f, 2.0f, 7.9f, 2.0f, 9.0f)
                    verticalLineToRelative(11.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(9.0f)
                    curveTo(22.0f, 7.9f, 21.1f, 7.0f, 20.0f, 7.0f)
                    close()
                    moveTo(11.0f, 7.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(7.0f)
                    close()
                    moveTo(20.0f, 20.0f)
                    horizontalLineTo(4.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(5.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(20.0f)
                    close()
                }
                materialPath {
                    moveTo(9.0f, 13.5f)
                    moveToRelative(-1.5f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, 3.0f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, -3.0f, 0.0f)
                }
                materialPath {
                    moveTo(11.08f, 16.18f)
                    curveTo(10.44f, 15.9f, 9.74f, 15.75f, 9.0f, 15.75f)
                    reflectiveCurveToRelative(-1.44f, 0.15f, -2.08f, 0.43f)
                    curveTo(6.36f, 16.42f, 6.0f, 16.96f, 6.0f, 17.57f)
                    verticalLineTo(18.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(-0.43f)
                    curveTo(12.0f, 16.96f, 11.64f, 16.42f, 11.08f, 16.18f)
                    close()
                }
            }.also { _badge = it }
        }

    private var _bugReport: ImageVector? = null
    val BugReport: ImageVector
        get() {
            _bugReport?.let { return it }
            return materialIcon(name = "Outlined.BugReport") {
                materialPath {
                    moveTo(20.0f, 8.0f)
                    horizontalLineToRelative(-2.81f)
                    curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
                    lineTo(17.0f, 4.41f)
                    lineTo(15.59f, 3.0f)
                    lineToRelative(-2.17f, 2.17f)
                    curveTo(12.96f, 5.06f, 12.49f, 5.0f, 12.0f, 5.0f)
                    reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f)
                    lineTo(8.41f, 3.0f)
                    lineTo(7.0f, 4.41f)
                    lineToRelative(1.62f, 1.63f)
                    curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8.0f)
                    lineTo(4.0f, 8.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.09f)
                    curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1.0f)
                    verticalLineToRelative(1.0f)
                    lineTo(4.0f, 12.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.34f, 0.04f, 0.67f, 0.09f, 1.0f)
                    lineTo(4.0f, 16.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.81f)
                    curveToRelative(1.04f, 1.79f, 2.97f, 3.0f, 5.19f, 3.0f)
                    reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3.0f)
                    lineTo(20.0f, 18.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.09f)
                    curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -0.34f, -0.04f, -0.67f, -0.09f, -1.0f)
                    lineTo(20.0f, 10.0f)
                    lineTo(20.0f, 8.0f)
                    close()
                    moveTo(16.0f, 12.0f)
                    verticalLineToRelative(3.0f)
                    curveToRelative(0.0f, 0.22f, -0.03f, 0.47f, -0.07f, 0.7f)
                    lineToRelative(-0.1f, 0.65f)
                    lineToRelative(-0.37f, 0.65f)
                    curveToRelative(-0.72f, 1.24f, -2.04f, 2.0f, -3.46f, 2.0f)
                    reflectiveCurveToRelative(-2.74f, -0.77f, -3.46f, -2.0f)
                    lineToRelative(-0.37f, -0.64f)
                    lineToRelative(-0.1f, -0.65f)
                    curveTo(8.03f, 15.48f, 8.0f, 15.23f, 8.0f, 15.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -0.23f, 0.03f, -0.48f, 0.07f, -0.7f)
                    lineToRelative(0.1f, -0.65f)
                    lineToRelative(0.37f, -0.65f)
                    curveToRelative(0.3f, -0.52f, 0.72f, -0.97f, 1.21f, -1.31f)
                    lineToRelative(0.57f, -0.39f)
                    lineToRelative(0.74f, -0.18f)
                    curveToRelative(0.31f, -0.08f, 0.63f, -0.12f, 0.94f, -0.12f)
                    curveToRelative(0.32f, 0.0f, 0.63f, 0.04f, 0.95f, 0.12f)
                    lineToRelative(0.68f, 0.16f)
                    lineToRelative(0.61f, 0.42f)
                    curveToRelative(0.5f, 0.34f, 0.91f, 0.78f, 1.21f, 1.31f)
                    lineToRelative(0.38f, 0.65f)
                    lineToRelative(0.1f, 0.65f)
                    curveToRelative(0.04f, 0.22f, 0.07f, 0.47f, 0.07f, 0.69f)
                    verticalLineToRelative(1.0f)
                    close()
                    moveTo(10.0f, 14.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                    moveTo(10.0f, 10.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                }
            }.also { _bugReport = it }
        }

    private var _campaign: ImageVector? = null
    val Campaign: ImageVector
        get() {
            _campaign?.let { return it }
            return materialIcon(name = "Outlined.Campaign") {
                materialPath {
                    moveTo(18.0f, 11.0f)
                    curveToRelative(0.0f, 0.67f, 0.0f, 1.33f, 0.0f, 2.0f)
                    curveToRelative(1.2f, 0.0f, 2.76f, 0.0f, 4.0f, 0.0f)
                    curveToRelative(0.0f, -0.67f, 0.0f, -1.33f, 0.0f, -2.0f)
                    curveTo(20.76f, 11.0f, 19.2f, 11.0f, 18.0f, 11.0f)
                    close()
                }
                materialPath {
                    moveTo(16.0f, 17.61f)
                    curveToRelative(0.96f, 0.71f, 2.21f, 1.65f, 3.2f, 2.39f)
                    curveToRelative(0.4f, -0.53f, 0.8f, -1.07f, 1.2f, -1.6f)
                    curveToRelative(-0.99f, -0.74f, -2.24f, -1.68f, -3.2f, -2.4f)
                    curveTo(16.8f, 16.54f, 16.4f, 17.08f, 16.0f, 17.61f)
                    close()
                }
                materialPath {
                    moveTo(20.4f, 5.6f)
                    curveTo(20.0f, 5.07f, 19.6f, 4.53f, 19.2f, 4.0f)
                    curveToRelative(-0.99f, 0.74f, -2.24f, 1.68f, -3.2f, 2.4f)
                    curveToRelative(0.4f, 0.53f, 0.8f, 1.07f, 1.2f, 1.6f)
                    curveTo(18.16f, 7.28f, 19.41f, 6.35f, 20.4f, 5.6f)
                    close()
                }
                materialPath {
                    moveTo(4.0f, 9.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(1.0f)
                    lineToRelative(5.0f, 3.0f)
                    verticalLineTo(6.0f)
                    lineTo(8.0f, 9.0f)
                    horizontalLineTo(4.0f)
                    close()
                    moveTo(9.03f, 10.71f)
                    lineTo(11.0f, 9.53f)
                    verticalLineToRelative(4.94f)
                    lineToRelative(-1.97f, -1.18f)
                    lineTo(8.55f, 13.0f)
                    horizontalLineTo(8.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(4.0f)
                    horizontalLineToRelative(0.55f)
                    lineTo(9.03f, 10.71f)
                    close()
                }
                materialPath {
                    moveTo(15.5f, 12.0f)
                    curveToRelative(0.0f, -1.33f, -0.58f, -2.53f, -1.5f, -3.35f)
                    verticalLineToRelative(6.69f)
                    curveTo(14.92f, 14.53f, 15.5f, 13.33f, 15.5f, 12.0f)
                    close()
                }
            }.also { _campaign = it }
        }

    private var _check: ImageVector? = null
    val Check: ImageVector
        get() {
            _check?.let { return it }
            return materialIcon(name = "Outlined.Check") {
                materialPath {
                    moveTo(9.0f, 16.17f)
                    lineTo(4.83f, 12.0f)
                    lineToRelative(-1.42f, 1.41f)
                    lineTo(9.0f, 19.0f)
                    lineTo(21.0f, 7.0f)
                    lineToRelative(-1.41f, -1.41f)
                    lineTo(9.0f, 16.17f)
                    close()
                }
            }.also { _check = it }
        }

    private var _checkCircle: ImageVector? = null
    val CheckCircle: ImageVector
        get() {
            _checkCircle?.let { return it }
            return materialIcon(name = "Outlined.CheckCircle") {
                materialPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(16.59f, 7.58f)
                    lineTo(10.0f, 14.17f)
                    lineToRelative(-2.59f, -2.58f)
                    lineTo(6.0f, 13.0f)
                    lineToRelative(4.0f, 4.0f)
                    lineToRelative(8.0f, -8.0f)
                    close()
                }
            }.also { _checkCircle = it }
        }

    private var _checkCircleOutline: ImageVector? = null
    val CheckCircleOutline: ImageVector
        get() {
            _checkCircleOutline?.let { return it }
            return materialIcon(name = "Outlined.CheckCircleOutline") {
                materialPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(16.59f, 7.58f)
                    lineTo(10.0f, 14.17f)
                    lineToRelative(-2.59f, -2.58f)
                    lineTo(6.0f, 13.0f)
                    lineToRelative(4.0f, 4.0f)
                    lineToRelative(8.0f, -8.0f)
                    close()
                }
            }.also { _checkCircleOutline = it }
        }

    private var _close: ImageVector? = null
    val Close: ImageVector
        get() {
            _close?.let { return it }
            return materialIcon(name = "Outlined.Close") {
                materialPath {
                    moveTo(19.0f, 6.41f)
                    lineTo(17.59f, 5.0f)
                    lineTo(12.0f, 10.59f)
                    lineTo(6.41f, 5.0f)
                    lineTo(5.0f, 6.41f)
                    lineTo(10.59f, 12.0f)
                    lineTo(5.0f, 17.59f)
                    lineTo(6.41f, 19.0f)
                    lineTo(12.0f, 13.41f)
                    lineTo(17.59f, 19.0f)
                    lineTo(19.0f, 17.59f)
                    lineTo(13.41f, 12.0f)
                    lineTo(19.0f, 6.41f)
                    close()
                }
            }.also { _close = it }
        }

    private var _contentCopy: ImageVector? = null
    val ContentCopy: ImageVector
        get() {
            _contentCopy?.let { return it }
            return materialIcon(name = "Outlined.ContentCopy") {
                materialPath {
                    moveTo(16.0f, 1.0f)
                    lineTo(4.0f, 1.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(4.0f, 3.0f)
                    horizontalLineToRelative(12.0f)
                    lineTo(16.0f, 1.0f)
                    close()
                    moveTo(19.0f, 5.0f)
                    lineTo(8.0f, 5.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(11.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 21.0f)
                    lineTo(8.0f, 21.0f)
                    lineTo(8.0f, 7.0f)
                    horizontalLineToRelative(11.0f)
                    verticalLineToRelative(14.0f)
                    close()
                }
            }.also { _contentCopy = it }
        }

    private var _dataUsage: ImageVector? = null
    val DataUsage: ImageVector
        get() {
            _dataUsage?.let { return it }
            return materialIcon(name = "Outlined.DataUsage") {
                materialPath {
                    moveTo(13.0f, 2.05f)
                    verticalLineToRelative(3.03f)
                    curveToRelative(3.39f, 0.49f, 6.0f, 3.39f, 6.0f, 6.92f)
                    curveToRelative(0.0f, 0.9f, -0.18f, 1.75f, -0.48f, 2.54f)
                    lineToRelative(2.6f, 1.53f)
                    curveToRelative(0.56f, -1.24f, 0.88f, -2.62f, 0.88f, -4.07f)
                    curveToRelative(0.0f, -5.18f, -3.95f, -9.45f, -9.0f, -9.95f)
                    close()
                    moveTo(12.0f, 19.0f)
                    curveToRelative(-3.87f, 0.0f, -7.0f, -3.13f, -7.0f, -7.0f)
                    curveToRelative(0.0f, -3.53f, 2.61f, -6.43f, 6.0f, -6.92f)
                    verticalLineTo(2.05f)
                    curveToRelative(-5.06f, 0.5f, -9.0f, 4.76f, -9.0f, 9.95f)
                    curveToRelative(0.0f, 5.52f, 4.47f, 10.0f, 9.99f, 10.0f)
                    curveToRelative(3.31f, 0.0f, 6.24f, -1.61f, 8.06f, -4.09f)
                    lineToRelative(-2.6f, -1.53f)
                    curveTo(16.17f, 17.98f, 14.21f, 19.0f, 12.0f, 19.0f)
                    close()
                }
            }.also { _dataUsage = it }
        }

    private var _delete: ImageVector? = null
    val Delete: ImageVector
        get() {
            _delete?.let { return it }
            return materialIcon(name = "Outlined.Delete") {
                materialPath {
                    moveTo(16.0f, 9.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(8.0f)
                    moveToRelative(-1.5f, -6.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-3.5f)
                    lineToRelative(-1.0f, -1.0f)
                    close()
                    moveTo(18.0f, 7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    close()
                }
            }.also { _delete = it }
        }

    private var _deleteForever: ImageVector? = null
    val DeleteForever: ImageVector
        get() {
            _deleteForever?.let { return it }
            return materialIcon(name = "Outlined.DeleteForever") {
                materialPath {
                    moveTo(14.12f, 10.47f)
                    lineTo(12.0f, 12.59f)
                    lineToRelative(-2.13f, -2.12f)
                    lineToRelative(-1.41f, 1.41f)
                    lineTo(10.59f, 14.0f)
                    lineToRelative(-2.12f, 2.12f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(12.0f, 15.41f)
                    lineToRelative(2.12f, 2.12f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(13.41f, 14.0f)
                    lineToRelative(2.12f, -2.12f)
                    close()
                    moveTo(15.5f, 4.0f)
                    lineToRelative(-1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    close()
                    moveTo(6.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    close()
                    moveTo(8.0f, 9.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(9.0f)
                    close()
                }
            }.also { _deleteForever = it }
        }

    private var _deleteSweep: ImageVector? = null
    val DeleteSweep: ImageVector
        get() {
            _deleteSweep?.let { return it }
            return materialIcon(name = "Outlined.DeleteSweep") {
                materialPath {
                    moveTo(15.0f, 16.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                    moveTo(15.0f, 8.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-7.0f)
                    close()
                    moveTo(15.0f, 12.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-6.0f)
                    close()
                    moveTo(3.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(13.0f, 8.0f)
                    lineTo(3.0f, 8.0f)
                    verticalLineToRelative(10.0f)
                    close()
                    moveTo(5.0f, 10.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(8.0f)
                    lineTo(5.0f, 18.0f)
                    verticalLineToRelative(-8.0f)
                    close()
                    moveTo(10.0f, 4.0f)
                    lineTo(6.0f, 4.0f)
                    lineTo(5.0f, 5.0f)
                    lineTo(2.0f, 5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(12.0f)
                    lineTo(14.0f, 5.0f)
                    horizontalLineToRelative(-3.0f)
                    close()
                }
            }.also { _deleteSweep = it }
        }

    private var _description: ImageVector? = null
    val Description: ImageVector
        get() {
            _description?.let { return it }
            return materialIcon(name = "Outlined.Description") {
                materialPath {
                    moveTo(8.0f, 16.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(8.0f, 18.0f)
                    close()
                    moveTo(8.0f, 12.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(8.0f, 14.0f)
                    close()
                    moveTo(14.0f, 2.0f)
                    lineTo(6.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
                    lineTo(18.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(20.0f, 8.0f)
                    lineToRelative(-6.0f, -6.0f)
                    close()
                    moveTo(18.0f, 20.0f)
                    lineTo(6.0f, 20.0f)
                    lineTo(6.0f, 4.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(11.0f)
                    close()
                }
            }.also { _description = it }
        }

    private var _dns: ImageVector? = null
    val Dns: ImageVector
        get() {
            _dns?.let { return it }
            return materialIcon(name = "Outlined.Dns") {
                materialPath {
                    moveTo(19.0f, 15.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(14.0f)
                    moveToRelative(1.0f, -2.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(6.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(7.0f, 18.5f)
                    curveToRelative(-0.82f, 0.0f, -1.5f, -0.67f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(0.68f, -1.5f, 1.5f, -1.5f)
                    reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
                    reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f)
                    close()
                    moveTo(19.0f, 5.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(14.0f)
                    moveToRelative(1.0f, -2.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(6.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(7.0f, 8.5f)
                    curveToRelative(-0.82f, 0.0f, -1.5f, -0.67f, -1.5f, -1.5f)
                    reflectiveCurveTo(6.18f, 5.5f, 7.0f, 5.5f)
                    reflectiveCurveToRelative(1.5f, 0.68f, 1.5f, 1.5f)
                    reflectiveCurveTo(7.83f, 8.5f, 7.0f, 8.5f)
                    close()
                }
            }.also { _dns = it }
        }

    private var _download: ImageVector? = null
    val Download: ImageVector
        get() {
            _download?.let { return it }
            return materialIcon(name = "Outlined.Download") {
                materialPath {
                    moveTo(19.0f, 9.0f)
                    horizontalLineToRelative(-4.0f)
                    lineTo(15.0f, 3.0f)
                    lineTo(9.0f, 3.0f)
                    verticalLineToRelative(6.0f)
                    lineTo(5.0f, 9.0f)
                    lineToRelative(7.0f, 7.0f)
                    lineToRelative(7.0f, -7.0f)
                    close()
                    moveTo(11.0f, 11.0f)
                    lineTo(11.0f, 5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(1.17f)
                    lineTo(12.0f, 13.17f)
                    lineTo(9.83f, 11.0f)
                    lineTo(11.0f, 11.0f)
                    close()
                    moveTo(5.0f, 18.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(5.0f, 20.0f)
                    close()
                }
            }.also { _download = it }
        }

    private var _edit: ImageVector? = null
    val Edit: ImageVector
        get() {
            _edit?.let { return it }
            return materialIcon(name = "Outlined.Edit") {
                materialPath {
                    moveTo(14.06f, 9.02f)
                    lineToRelative(0.92f, 0.92f)
                    lineTo(5.92f, 19.0f)
                    lineTo(5.0f, 19.0f)
                    verticalLineToRelative(-0.92f)
                    lineToRelative(9.06f, -9.06f)
                    moveTo(17.66f, 3.0f)
                    curveToRelative(-0.25f, 0.0f, -0.51f, 0.1f, -0.7f, 0.29f)
                    lineToRelative(-1.83f, 1.83f)
                    lineToRelative(3.75f, 3.75f)
                    lineToRelative(1.83f, -1.83f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.34f, -2.34f)
                    curveToRelative(-0.2f, -0.2f, -0.45f, -0.29f, -0.71f, -0.29f)
                    close()
                    moveTo(14.06f, 6.19f)
                    lineTo(3.0f, 17.25f)
                    lineTo(3.0f, 21.0f)
                    horizontalLineToRelative(3.75f)
                    lineTo(17.81f, 9.94f)
                    lineToRelative(-3.75f, -3.75f)
                    close()
                }
            }.also { _edit = it }
        }

    private var _errorOutline: ImageVector? = null
    val ErrorOutline: ImageVector
        get() {
            _errorOutline?.let { return it }
            return materialIcon(name = "Outlined.ErrorOutline") {
                materialPath {
                    moveTo(11.0f, 15.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                    moveTo(11.0f, 7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    lineTo(11.0f, 7.0f)
                    close()
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                }
            }.also { _errorOutline = it }
        }

    private var _expandLess: ImageVector? = null
    val ExpandLess: ImageVector
        get() {
            _expandLess?.let { return it }
            return materialIcon(name = "Outlined.ExpandLess") {
                materialPath {
                    moveTo(12.0f, 8.0f)
                    lineToRelative(-6.0f, 6.0f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(12.0f, 10.83f)
                    lineToRelative(4.59f, 4.58f)
                    lineTo(18.0f, 14.0f)
                    lineToRelative(-6.0f, -6.0f)
                    close()
                }
            }.also { _expandLess = it }
        }

    private var _expandMore: ImageVector? = null
    val ExpandMore: ImageVector
        get() {
            _expandMore?.let { return it }
            return materialIcon(name = "Outlined.ExpandMore") {
                materialPath {
                    moveTo(16.59f, 8.59f)
                    lineTo(12.0f, 13.17f)
                    lineTo(7.41f, 8.59f)
                    lineTo(6.0f, 10.0f)
                    lineToRelative(6.0f, 6.0f)
                    lineToRelative(6.0f, -6.0f)
                    lineToRelative(-1.41f, -1.41f)
                    close()
                }
            }.also { _expandMore = it }
        }

    private var _favoriteBorder: ImageVector? = null
    val FavoriteBorder: ImageVector
        get() {
            _favoriteBorder?.let { return it }
            return materialIcon(name = "Outlined.FavoriteBorder") {
                materialPath {
                    moveTo(16.5f, 3.0f)
                    curveToRelative(-1.74f, 0.0f, -3.41f, 0.81f, -4.5f, 2.09f)
                    curveTo(10.91f, 3.81f, 9.24f, 3.0f, 7.5f, 3.0f)
                    curveTo(4.42f, 3.0f, 2.0f, 5.42f, 2.0f, 8.5f)
                    curveToRelative(0.0f, 3.78f, 3.4f, 6.86f, 8.55f, 11.54f)
                    lineTo(12.0f, 21.35f)
                    lineToRelative(1.45f, -1.32f)
                    curveTo(18.6f, 15.36f, 22.0f, 12.28f, 22.0f, 8.5f)
                    curveTo(22.0f, 5.42f, 19.58f, 3.0f, 16.5f, 3.0f)
                    close()
                    moveTo(12.1f, 18.55f)
                    lineToRelative(-0.1f, 0.1f)
                    lineToRelative(-0.1f, -0.1f)
                    curveTo(7.14f, 14.24f, 4.0f, 11.39f, 4.0f, 8.5f)
                    curveTo(4.0f, 6.5f, 5.5f, 5.0f, 7.5f, 5.0f)
                    curveToRelative(1.54f, 0.0f, 3.04f, 0.99f, 3.57f, 2.36f)
                    horizontalLineToRelative(1.87f)
                    curveTo(13.46f, 5.99f, 14.96f, 5.0f, 16.5f, 5.0f)
                    curveToRelative(2.0f, 0.0f, 3.5f, 1.5f, 3.5f, 3.5f)
                    curveToRelative(0.0f, 2.89f, -3.14f, 5.74f, -7.9f, 10.05f)
                    close()
                }
            }.also { _favoriteBorder = it }
        }

    private var _history: ImageVector? = null
    val History: ImageVector
        get() {
            _history?.let { return it }
            return materialIcon(name = "Outlined.History") {
                materialPath {
                    moveTo(13.0f, 3.0f)
                    curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                    lineTo(1.0f, 12.0f)
                    lineToRelative(3.89f, 3.89f)
                    lineToRelative(0.07f, 0.14f)
                    lineTo(9.0f, 12.0f)
                    lineTo(6.0f, 12.0f)
                    curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
                    curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
                    lineToRelative(-1.42f, 1.42f)
                    curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
                    curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
                    reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
                    close()
                    moveTo(12.0f, 8.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(4.25f, 2.52f)
                    lineToRelative(0.77f, -1.28f)
                    lineToRelative(-3.52f, -2.09f)
                    lineTo(13.5f, 8.0f)
                    close()
                }
            }.also { _history = it }
        }

    private var _info: ImageVector? = null
    val Info: ImageVector
        get() {
            _info?.let { return it }
            return materialIcon(name = "Outlined.Info") {
                materialPath {
                    moveTo(11.0f, 7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    close()
                    moveTo(11.0f, 11.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                }
            }.also { _info = it }
        }

    private var _language: ImageVector? = null
    val Language: ImageVector
        get() {
            _language?.let { return it }
            return materialIcon(name = "Outlined.Language") {
                materialPath {
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(18.92f, 8.0f)
                    horizontalLineToRelative(-2.95f)
                    curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
                    curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f)
                    close()
                    moveTo(12.0f, 4.04f)
                    curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
                    horizontalLineToRelative(-3.82f)
                    curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f)
                    close()
                    moveTo(4.26f, 14.0f)
                    curveTo(4.1f, 13.36f, 4.0f, 12.69f, 4.0f, 12.0f)
                    reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2.0f)
                    reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2.0f)
                    lineTo(4.26f, 14.0f)
                    close()
                    moveTo(5.08f, 16.0f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
                    curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f)
                    close()
                    moveTo(8.03f, 8.0f)
                    lineTo(5.08f, 8.0f)
                    curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
                    curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8.0f)
                    close()
                    moveTo(12.0f, 19.96f)
                    curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
                    horizontalLineToRelative(3.82f)
                    curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f)
                    close()
                    moveTo(14.34f, 14.0f)
                    lineTo(9.66f, 14.0f)
                    curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2.0f)
                    reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2.0f)
                    horizontalLineToRelative(4.68f)
                    curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
                    reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2.0f)
                    close()
                    moveTo(14.59f, 19.56f)
                    curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
                    close()
                    moveTo(16.36f, 14.0f)
                    curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
                    reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
                    reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
                    horizontalLineToRelative(-3.38f)
                    close()
                }
            }.also { _language = it }
        }

    private var _link: ImageVector? = null
    val Link: ImageVector
        get() {
            _link?.let { return it }
            return materialIcon(name = "Outlined.Link") {
                materialPath {
                    moveTo(17.0f, 7.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(1.65f, 0.0f, 3.0f, 1.35f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(-1.35f, 3.0f, -3.0f, 3.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
                    reflectiveCurveToRelative(-2.24f, -5.0f, -5.0f, -5.0f)
                    close()
                    moveTo(11.0f, 15.0f)
                    lineTo(7.0f, 15.0f)
                    curveToRelative(-1.65f, 0.0f, -3.0f, -1.35f, -3.0f, -3.0f)
                    reflectiveCurveToRelative(1.35f, -3.0f, 3.0f, -3.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(11.0f, 7.0f)
                    lineTo(7.0f, 7.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 5.0f)
                    reflectiveCurveToRelative(2.24f, 5.0f, 5.0f, 5.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                    moveTo(8.0f, 11.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(8.0f, 13.0f)
                    close()
                }
            }.also { _link = it }
        }

    private var _lock: ImageVector? = null
    val Lock: ImageVector
        get() {
            _lock?.let { return it }
            return materialIcon(name = "Outlined.Lock") {
                materialPath {
                    moveTo(18.0f, 8.0f)
                    horizontalLineToRelative(-1.0f)
                    lineTo(17.0f, 6.0f)
                    curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
                    reflectiveCurveTo(7.0f, 3.24f, 7.0f, 6.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(6.0f, 8.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(20.0f, 10.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(9.0f, 6.0f)
                    curveToRelative(0.0f, -1.66f, 1.34f, -3.0f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(9.0f, 8.0f)
                    lineTo(9.0f, 6.0f)
                    close()
                    moveTo(18.0f, 20.0f)
                    lineTo(6.0f, 20.0f)
                    lineTo(6.0f, 10.0f)
                    horizontalLineToRelative(12.0f)
                    verticalLineToRelative(10.0f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                }
            }.also { _lock = it }
        }

    private var _moreHoriz: ImageVector? = null
    val MoreHoriz: ImageVector
        get() {
            _moreHoriz?.let { return it }
            return materialIcon(name = "Outlined.MoreHoriz") {
                materialPath {
                    moveTo(6.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(18.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }.also { _moreHoriz = it }
        }

    private var _myLocation: ImageVector? = null
    val MyLocation: ImageVector
        get() {
            _myLocation?.let { return it }
            return materialIcon(name = "Outlined.MyLocation") {
                materialPath {
                    moveTo(12.0f, 8.0f)
                    curveToRelative(-2.21f, 0.0f, -4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    close()
                    moveTo(20.94f, 11.0f)
                    curveToRelative(-0.46f, -4.17f, -3.77f, -7.48f, -7.94f, -7.94f)
                    lineTo(13.0f, 1.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.06f)
                    curveTo(6.83f, 3.52f, 3.52f, 6.83f, 3.06f, 11.0f)
                    lineTo(1.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.06f)
                    curveToRelative(0.46f, 4.17f, 3.77f, 7.48f, 7.94f, 7.94f)
                    lineTo(11.0f, 23.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.06f)
                    curveToRelative(4.17f, -0.46f, 7.48f, -3.77f, 7.94f, -7.94f)
                    lineTo(23.0f, 13.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.06f)
                    close()
                    moveTo(12.0f, 19.0f)
                    curveToRelative(-3.87f, 0.0f, -7.0f, -3.13f, -7.0f, -7.0f)
                    reflectiveCurveToRelative(3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
                    close()
                }
            }.also { _myLocation = it }
        }

    private var _networkCheck: ImageVector? = null
    val NetworkCheck: ImageVector
        get() {
            _networkCheck?.let { return it }
            return materialIcon(name = "Outlined.NetworkCheck") {
                materialPath {
                    moveTo(15.9f, 5.0f)
                    curveToRelative(-0.17f, 0.0f, -0.32f, 0.09f, -0.41f, 0.23f)
                    lineToRelative(-0.07f, 0.15f)
                    lineToRelative(-5.18f, 11.65f)
                    curveToRelative(-0.16f, 0.29f, -0.26f, 0.61f, -0.26f, 0.96f)
                    curveToRelative(0.0f, 1.11f, 0.9f, 2.01f, 2.01f, 2.01f)
                    curveToRelative(0.96f, 0.0f, 1.77f, -0.68f, 1.96f, -1.59f)
                    lineToRelative(0.01f, -0.03f)
                    lineTo(16.4f, 5.5f)
                    curveToRelative(0.0f, -0.28f, -0.22f, -0.5f, -0.5f, -0.5f)
                    close()
                    moveTo(1.0f, 9.0f)
                    lineToRelative(2.0f, 2.0f)
                    curveToRelative(2.88f, -2.88f, 6.79f, -4.08f, 10.53f, -3.62f)
                    lineToRelative(1.19f, -2.68f)
                    curveTo(9.89f, 3.84f, 4.74f, 5.27f, 1.0f, 9.0f)
                    close()
                    moveTo(21.0f, 11.0f)
                    lineToRelative(2.0f, -2.0f)
                    curveToRelative(-1.64f, -1.64f, -3.55f, -2.82f, -5.59f, -3.57f)
                    lineToRelative(-0.53f, 2.82f)
                    curveToRelative(1.5f, 0.62f, 2.9f, 1.53f, 4.12f, 2.75f)
                    close()
                    moveTo(17.0f, 15.0f)
                    lineToRelative(2.0f, -2.0f)
                    curveToRelative(-0.8f, -0.8f, -1.7f, -1.42f, -2.66f, -1.89f)
                    lineToRelative(-0.55f, 2.92f)
                    curveToRelative(0.42f, 0.27f, 0.83f, 0.59f, 1.21f, 0.97f)
                    close()
                    moveTo(5.0f, 13.0f)
                    lineToRelative(2.0f, 2.0f)
                    curveToRelative(1.13f, -1.13f, 2.56f, -1.79f, 4.03f, -2.0f)
                    lineToRelative(1.28f, -2.88f)
                    curveToRelative(-2.63f, -0.08f, -5.3f, 0.87f, -7.31f, 2.88f)
                    close()
                }
            }.also { _networkCheck = it }
        }

    private var _notificationsActive: ImageVector? = null
    val NotificationsActive: ImageVector
        get() {
            _notificationsActive?.let { return it }
            return materialIcon(name = "Outlined.NotificationsActive") {
                materialPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    verticalLineToRelative(-5.0f)
                    curveToRelative(0.0f, -3.07f, -1.63f, -5.64f, -4.5f, -6.32f)
                    lineTo(13.5f, 4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveTo(7.64f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-1.0f)
                    lineToRelative(-2.0f, -2.0f)
                    close()
                    moveTo(16.0f, 17.0f)
                    lineTo(8.0f, 17.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -2.48f, 1.51f, -4.5f, 4.0f, -4.5f)
                    reflectiveCurveToRelative(4.0f, 2.02f, 4.0f, 4.5f)
                    verticalLineToRelative(6.0f)
                    close()
                    moveTo(7.58f, 4.08f)
                    lineTo(6.15f, 2.65f)
                    curveTo(3.75f, 4.48f, 2.17f, 7.3f, 2.03f, 10.5f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.15f, -2.65f, 1.51f, -4.97f, 3.55f, -6.42f)
                    close()
                    moveTo(19.97f, 10.5f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(-0.15f, -3.2f, -1.73f, -6.02f, -4.12f, -7.85f)
                    lineToRelative(-1.42f, 1.43f)
                    curveToRelative(2.02f, 1.45f, 3.39f, 3.77f, 3.54f, 6.42f)
                    close()
                }
            }.also { _notificationsActive = it }
        }

    private var _numbers: ImageVector? = null
    val Numbers: ImageVector
        get() {
            _numbers?.let { return it }
            return materialIcon(name = "Outlined.Numbers") {
                materialPath {
                    moveTo(20.5f, 10.0f)
                    lineTo(21.0f, 8.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineToRelative(-2.0f)
                    lineToRelative(-1.0f, 4.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineToRelative(-2.0f)
                    lineTo(9.0f, 8.0f)
                    horizontalLineTo(5.0f)
                    lineToRelative(-0.5f, 2.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(-1.0f, 4.0f)
                    horizontalLineToRelative(-4.0f)
                    lineTo(3.0f, 16.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(-1.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(-1.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(0.5f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineTo(20.5f)
                    close()
                    moveTo(13.5f, 14.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(1.0f, -4.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(13.5f, 14.0f)
                    close()
                }
            }.also { _numbers = it }
        }

    private var _palette: ImageVector? = null
    val Palette: ImageVector
        get() {
            _palette?.let { return it }
            return materialIcon(name = "Outlined.Palette") {
                materialPath {
                    moveTo(12.0f, 22.0f)
                    curveTo(6.49f, 22.0f, 2.0f, 17.51f, 2.0f, 12.0f)
                    reflectiveCurveTo(6.49f, 2.0f, 12.0f, 2.0f)
                    reflectiveCurveToRelative(10.0f, 4.04f, 10.0f, 9.0f)
                    curveToRelative(0.0f, 3.31f, -2.69f, 6.0f, -6.0f, 6.0f)
                    horizontalLineToRelative(-1.77f)
                    curveToRelative(-0.28f, 0.0f, -0.5f, 0.22f, -0.5f, 0.5f)
                    curveToRelative(0.0f, 0.12f, 0.05f, 0.23f, 0.13f, 0.33f)
                    curveToRelative(0.41f, 0.47f, 0.64f, 1.06f, 0.64f, 1.67f)
                    curveTo(14.5f, 20.88f, 13.38f, 22.0f, 12.0f, 22.0f)
                    close()
                    moveTo(12.0f, 4.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, 3.59f, -8.0f, 8.0f)
                    reflectiveCurveToRelative(3.59f, 8.0f, 8.0f, 8.0f)
                    curveToRelative(0.28f, 0.0f, 0.5f, -0.22f, 0.5f, -0.5f)
                    curveToRelative(0.0f, -0.16f, -0.08f, -0.28f, -0.14f, -0.35f)
                    curveToRelative(-0.41f, -0.46f, -0.63f, -1.05f, -0.63f, -1.65f)
                    curveToRelative(0.0f, -1.38f, 1.12f, -2.5f, 2.5f, -2.5f)
                    horizontalLineTo(16.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    curveTo(20.0f, 7.14f, 16.41f, 4.0f, 12.0f, 4.0f)
                    close()
                }
                materialPath {
                    moveTo(6.5f, 11.5f)
                    moveToRelative(-1.5f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, 3.0f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, -3.0f, 0.0f)
                }
                materialPath {
                    moveTo(9.5f, 7.5f)
                    moveToRelative(-1.5f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, 3.0f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, -3.0f, 0.0f)
                }
                materialPath {
                    moveTo(14.5f, 7.5f)
                    moveToRelative(-1.5f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, 3.0f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, -3.0f, 0.0f)
                }
                materialPath {
                    moveTo(17.5f, 11.5f)
                    moveToRelative(-1.5f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, 3.0f, 0.0f)
                    arcToRelative(1.5f, 1.5f, 0.0f, true, true, -3.0f, 0.0f)
                }
            }.also { _palette = it }
        }

    private var _password: ImageVector? = null
    val Password: ImageVector
        get() {
            _password?.let { return it }
            return materialIcon(name = "Outlined.Password") {
                materialPath {
                    moveTo(2.0f, 17.0f)
                    horizontalLineToRelative(20.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(2.0f)
                    verticalLineTo(17.0f)
                    close()
                    moveTo(3.15f, 12.95f)
                    lineTo(4.0f, 11.47f)
                    lineToRelative(0.85f, 1.48f)
                    lineToRelative(1.3f, -0.75f)
                    lineTo(5.3f, 10.72f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(-1.5f)
                    horizontalLineTo(5.3f)
                    lineToRelative(0.85f, -1.47f)
                    lineTo(4.85f, 7.0f)
                    lineTo(4.0f, 8.47f)
                    lineTo(3.15f, 7.0f)
                    lineToRelative(-1.3f, 0.75f)
                    lineTo(2.7f, 9.22f)
                    horizontalLineTo(1.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(1.7f)
                    lineTo(1.85f, 12.2f)
                    lineTo(3.15f, 12.95f)
                    close()
                    moveTo(9.85f, 12.2f)
                    lineToRelative(1.3f, 0.75f)
                    lineTo(12.0f, 11.47f)
                    lineToRelative(0.85f, 1.48f)
                    lineToRelative(1.3f, -0.75f)
                    lineToRelative(-0.85f, -1.48f)
                    horizontalLineTo(15.0f)
                    verticalLineToRelative(-1.5f)
                    horizontalLineToRelative(-1.7f)
                    lineToRelative(0.85f, -1.47f)
                    lineTo(12.85f, 7.0f)
                    lineTo(12.0f, 8.47f)
                    lineTo(11.15f, 7.0f)
                    lineToRelative(-1.3f, 0.75f)
                    lineToRelative(0.85f, 1.47f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(1.7f)
                    lineTo(9.85f, 12.2f)
                    close()
                    moveTo(23.0f, 9.22f)
                    horizontalLineToRelative(-1.7f)
                    lineToRelative(0.85f, -1.47f)
                    lineTo(20.85f, 7.0f)
                    lineTo(20.0f, 8.47f)
                    lineTo(19.15f, 7.0f)
                    lineToRelative(-1.3f, 0.75f)
                    lineToRelative(0.85f, 1.47f)
                    horizontalLineTo(17.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(1.7f)
                    lineToRelative(-0.85f, 1.48f)
                    lineToRelative(1.3f, 0.75f)
                    lineTo(20.0f, 11.47f)
                    lineToRelative(0.85f, 1.48f)
                    lineToRelative(1.3f, -0.75f)
                    lineToRelative(-0.85f, -1.48f)
                    horizontalLineTo(23.0f)
                    verticalLineTo(9.22f)
                    close()
                }
            }.also { _password = it }
        }

    private var _person: ImageVector? = null
    val Person: ImageVector
        get() {
            _person?.let { return it }
            return materialIcon(name = "Outlined.Person") {
                materialPath {
                    moveTo(12.0f, 6.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(-2.0f, -0.9f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
                    moveToRelative(0.0f, 10.0f)
                    curveToRelative(2.7f, 0.0f, 5.8f, 1.29f, 6.0f, 2.0f)
                    lineTo(6.0f, 18.0f)
                    curveToRelative(0.23f, -0.72f, 3.31f, -2.0f, 6.0f, -2.0f)
                    moveToRelative(0.0f, -12.0f)
                    curveTo(9.79f, 4.0f, 8.0f, 5.79f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    close()
                    moveTo(12.0f, 14.0f)
                    curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    close()
                }
            }.also { _person = it }
        }

    private var _powerSettingsNew: ImageVector? = null
    val PowerSettingsNew: ImageVector
        get() {
            _powerSettingsNew?.let { return it }
            return materialIcon(name = "Outlined.PowerSettingsNew") {
                materialPath {
                    moveTo(13.0f, 3.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(13.0f, 3.0f)
                    close()
                    moveTo(17.83f, 5.17f)
                    lineToRelative(-1.42f, 1.42f)
                    curveTo(17.99f, 7.86f, 19.0f, 9.81f, 19.0f, 12.0f)
                    curveToRelative(0.0f, 3.87f, -3.13f, 7.0f, -7.0f, 7.0f)
                    reflectiveCurveToRelative(-7.0f, -3.13f, -7.0f, -7.0f)
                    curveToRelative(0.0f, -2.19f, 1.01f, -4.14f, 2.58f, -5.42f)
                    lineTo(6.17f, 5.17f)
                    curveTo(4.23f, 6.82f, 3.0f, 9.26f, 3.0f, 12.0f)
                    curveToRelative(0.0f, 4.97f, 4.03f, 9.0f, 9.0f, 9.0f)
                    reflectiveCurveToRelative(9.0f, -4.03f, 9.0f, -9.0f)
                    curveToRelative(0.0f, -2.74f, -1.23f, -5.18f, -3.17f, -6.83f)
                    close()
                }
            }.also { _powerSettingsNew = it }
        }

    private var _privacyTip: ImageVector? = null
    val PrivacyTip: ImageVector
        get() {
            _privacyTip?.let { return it }
            return materialIcon(name = "Outlined.PrivacyTip") {
                materialPath {
                    moveTo(12.0f, 3.19f)
                    lineToRelative(7.0f, 3.11f)
                    verticalLineTo(11.0f)
                    curveToRelative(0.0f, 4.52f, -2.98f, 8.69f, -7.0f, 9.93f)
                    curveTo(7.98f, 19.69f, 5.0f, 15.52f, 5.0f, 11.0f)
                    verticalLineTo(6.3f)
                    lineTo(12.0f, 3.19f)
                    moveTo(12.0f, 1.0f)
                    lineTo(3.0f, 5.0f)
                    verticalLineToRelative(6.0f)
                    curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
                    curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
                    verticalLineTo(5.0f)
                    lineTo(12.0f, 1.0f)
                    lineTo(12.0f, 1.0f)
                    close()
                    moveTo(11.0f, 7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(7.0f)
                    close()
                    moveTo(11.0f, 11.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(11.0f)
                    close()
                }
            }.also { _privacyTip = it }
        }

    private var _public: ImageVector? = null
    val Public: ImageVector
        get() {
            _public?.let { return it }
            return materialIcon(name = "Outlined.Public") {
                materialPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(4.0f, 12.0f)
                    curveToRelative(0.0f, -0.61f, 0.08f, -1.21f, 0.21f, -1.78f)
                    lineTo(8.99f, 15.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    verticalLineToRelative(1.93f)
                    curveTo(7.06f, 19.43f, 4.0f, 16.07f, 4.0f, 12.0f)
                    close()
                    moveTo(17.89f, 17.4f)
                    curveToRelative(-0.26f, -0.81f, -1.0f, -1.4f, -1.9f, -1.4f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineToRelative(-3.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    lineTo(10.99f, 7.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-0.41f)
                    curveTo(17.92f, 5.77f, 20.0f, 8.65f, 20.0f, 12.0f)
                    curveToRelative(0.0f, 2.08f, -0.81f, 3.98f, -2.11f, 5.4f)
                    close()
                }
            }.also { _public = it }
        }

    private var _route: ImageVector? = null
    val Route: ImageVector
        get() {
            _route?.let { return it }
            return materialIcon(name = "Outlined.Route") {
                materialPath {
                    moveTo(19.0f, 15.18f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -2.21f, -1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(-2.0f, -0.9f, -2.0f, -2.0f)
                    verticalLineTo(8.82f)
                    curveTo(8.16f, 8.4f, 9.0f, 7.3f, 9.0f, 6.0f)
                    curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
                    reflectiveCurveTo(3.0f, 4.34f, 3.0f, 6.0f)
                    curveToRelative(0.0f, 1.3f, 0.84f, 2.4f, 2.0f, 2.82f)
                    verticalLineTo(17.0f)
                    curveToRelative(0.0f, 2.21f, 1.79f, 4.0f, 4.0f, 4.0f)
                    reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
                    verticalLineToRelative(8.18f)
                    curveToRelative(-1.16f, 0.41f, -2.0f, 1.51f, -2.0f, 2.82f)
                    curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
                    curveTo(21.0f, 16.7f, 20.16f, 15.6f, 19.0f, 15.18f)
                    close()
                    moveTo(6.0f, 7.0f)
                    curveTo(5.45f, 7.0f, 5.0f, 6.55f, 5.0f, 6.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveTo(6.55f, 7.0f, 6.0f, 7.0f)
                    close()
                    moveTo(18.0f, 19.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveTo(18.55f, 19.0f, 18.0f, 19.0f)
                    close()
                }
            }.also { _route = it }
        }

    private var _router: ImageVector? = null
    val Router: ImageVector
        get() {
            _router?.let { return it }
            return materialIcon(name = "Outlined.Router") {
                materialPath {
                    moveTo(16.0f, 4.2f)
                    curveToRelative(1.5f, 0.0f, 3.0f, 0.6f, 4.2f, 1.7f)
                    lineToRelative(0.8f, -0.8f)
                    curveTo(19.6f, 3.7f, 17.8f, 3.0f, 16.0f, 3.0f)
                    reflectiveCurveToRelative(-3.6f, 0.7f, -5.0f, 2.1f)
                    lineToRelative(0.8f, 0.8f)
                    curveTo(13.0f, 4.8f, 14.5f, 4.2f, 16.0f, 4.2f)
                    close()
                    moveTo(12.7f, 6.7f)
                    lineToRelative(0.8f, 0.8f)
                    curveToRelative(0.7f, -0.7f, 1.6f, -1.0f, 2.5f, -1.0f)
                    reflectiveCurveToRelative(1.8f, 0.3f, 2.5f, 1.0f)
                    lineToRelative(0.8f, -0.8f)
                    curveToRelative(-0.9f, -0.9f, -2.1f, -1.4f, -3.3f, -1.4f)
                    reflectiveCurveToRelative(-2.4f, 0.5f, -3.3f, 1.4f)
                    close()
                    moveTo(19.0f, 13.0f)
                    horizontalLineToRelative(-2.0f)
                    lineTo(17.0f, 9.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(4.0f)
                    lineTo(5.0f, 13.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 19.0f)
                    lineTo(5.0f, 19.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(4.0f)
                    close()
                    moveTo(6.0f, 16.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(6.0f, 18.0f)
                    close()
                    moveTo(9.5f, 16.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    close()
                    moveTo(13.0f, 16.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-2.0f)
                    close()
                }
            }.also { _router = it }
        }

    private var _search: ImageVector? = null
    val Search: ImageVector
        get() {
            _search?.let { return it }
            return materialIcon(name = "Outlined.Search") {
                materialPath {
                    moveTo(15.5f, 14.0f)
                    horizontalLineToRelative(-0.79f)
                    lineToRelative(-0.28f, -0.27f)
                    curveTo(15.41f, 12.59f, 16.0f, 11.11f, 16.0f, 9.5f)
                    curveTo(16.0f, 5.91f, 13.09f, 3.0f, 9.5f, 3.0f)
                    reflectiveCurveTo(3.0f, 5.91f, 3.0f, 9.5f)
                    reflectiveCurveTo(5.91f, 16.0f, 9.5f, 16.0f)
                    curveToRelative(1.61f, 0.0f, 3.09f, -0.59f, 4.23f, -1.57f)
                    lineToRelative(0.27f, 0.28f)
                    verticalLineToRelative(0.79f)
                    lineToRelative(5.0f, 4.99f)
                    lineTo(20.49f, 19.0f)
                    lineToRelative(-4.99f, -5.0f)
                    close()
                    moveTo(9.5f, 14.0f)
                    curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
                    reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
                    reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
                    reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
                    close()
                }
            }.also { _search = it }
        }

    private var _security: ImageVector? = null
    val Security: ImageVector
        get() {
            _security?.let { return it }
            return materialIcon(name = "Outlined.Security") {
                materialPath {
                    moveTo(12.0f, 1.0f)
                    lineTo(3.0f, 5.0f)
                    verticalLineToRelative(6.0f)
                    curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
                    curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
                    lineTo(21.0f, 5.0f)
                    lineToRelative(-9.0f, -4.0f)
                    close()
                    moveTo(12.0f, 11.99f)
                    horizontalLineToRelative(7.0f)
                    curveToRelative(-0.53f, 4.12f, -3.28f, 7.79f, -7.0f, 8.94f)
                    lineTo(12.0f, 12.0f)
                    lineTo(5.0f, 12.0f)
                    lineTo(5.0f, 6.3f)
                    lineToRelative(7.0f, -3.11f)
                    verticalLineToRelative(8.8f)
                    close()
                }
            }.also { _security = it }
        }

    private var _share: ImageVector? = null
    val Share: ImageVector
        get() {
            _share?.let { return it }
            return materialIcon(name = "Outlined.Share") {
                materialPath {
                    moveTo(18.0f, 16.08f)
                    curveToRelative(-0.76f, 0.0f, -1.44f, 0.3f, -1.96f, 0.77f)
                    lineTo(8.91f, 12.7f)
                    curveToRelative(0.05f, -0.23f, 0.09f, -0.46f, 0.09f, -0.7f)
                    reflectiveCurveToRelative(-0.04f, -0.47f, -0.09f, -0.7f)
                    lineToRelative(7.05f, -4.11f)
                    curveToRelative(0.54f, 0.5f, 1.25f, 0.81f, 2.04f, 0.81f)
                    curveToRelative(1.66f, 0.0f, 3.0f, -1.34f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
                    reflectiveCurveToRelative(-3.0f, 1.34f, -3.0f, 3.0f)
                    curveToRelative(0.0f, 0.24f, 0.04f, 0.47f, 0.09f, 0.7f)
                    lineTo(8.04f, 9.81f)
                    curveTo(7.5f, 9.31f, 6.79f, 9.0f, 6.0f, 9.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    curveToRelative(0.79f, 0.0f, 1.5f, -0.31f, 2.04f, -0.81f)
                    lineToRelative(7.12f, 4.16f)
                    curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
                    curveToRelative(0.0f, 1.61f, 1.31f, 2.92f, 2.92f, 2.92f)
                    reflectiveCurveToRelative(2.92f, -1.31f, 2.92f, -2.92f)
                    curveToRelative(0.0f, -1.61f, -1.31f, -2.92f, -2.92f, -2.92f)
                    close()
                    moveTo(18.0f, 4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                    moveTo(6.0f, 13.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(18.0f, 20.02f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _share = it }
        }

    private var _shield: ImageVector? = null
    val Shield: ImageVector
        get() {
            _shield?.let { return it }
            return materialIcon(name = "Outlined.Shield") {
                materialPath {
                    moveTo(12.0f, 2.0f)
                    lineTo(4.0f, 5.0f)
                    verticalLineToRelative(6.09f)
                    curveToRelative(0.0f, 5.05f, 3.41f, 9.76f, 8.0f, 10.91f)
                    curveToRelative(4.59f, -1.15f, 8.0f, -5.86f, 8.0f, -10.91f)
                    verticalLineTo(5.0f)
                    lineTo(12.0f, 2.0f)
                    close()
                    moveTo(18.0f, 11.09f)
                    curveToRelative(0.0f, 4.0f, -2.55f, 7.7f, -6.0f, 8.83f)
                    curveToRelative(-3.45f, -1.13f, -6.0f, -4.82f, -6.0f, -8.83f)
                    verticalLineToRelative(-4.7f)
                    lineToRelative(6.0f, -2.25f)
                    lineToRelative(6.0f, 2.25f)
                    verticalLineTo(11.09f)
                    close()
                }
            }.also { _shield = it }
        }

    private var _speed: ImageVector? = null
    val Speed: ImageVector
        get() {
            _speed?.let { return it }
            return materialIcon(name = "Outlined.Speed") {
                materialPath {
                    moveTo(20.38f, 8.57f)
                    lineToRelative(-1.23f, 1.85f)
                    arcToRelative(8.0f, 8.0f, 0.0f, false, true, -0.22f, 7.58f)
                    horizontalLineTo(5.07f)
                    arcTo(8.0f, 8.0f, 0.0f, false, true, 15.58f, 6.85f)
                    lineToRelative(1.85f, -1.23f)
                    arcTo(10.0f, 10.0f, 0.0f, false, false, 3.35f, 19.0f)
                    arcToRelative(2.0f, 2.0f, 0.0f, false, false, 1.72f, 1.0f)
                    horizontalLineToRelative(13.85f)
                    arcToRelative(2.0f, 2.0f, 0.0f, false, false, 1.74f, -1.0f)
                    arcToRelative(10.0f, 10.0f, 0.0f, false, false, -0.27f, -10.44f)
                    close()
                }
                materialPath {
                    moveTo(10.59f, 15.41f)
                    arcToRelative(2.0f, 2.0f, 0.0f, false, false, 2.83f, 0.0f)
                    lineToRelative(5.66f, -8.49f)
                    lineToRelative(-8.49f, 5.66f)
                    arcToRelative(2.0f, 2.0f, 0.0f, false, false, 0.0f, 2.83f)
                    close()
                }
            }.also { _speed = it }
        }

    private var _subscriptions: ImageVector? = null
    val Subscriptions: ImageVector
        get() {
            _subscriptions?.let { return it }
            return materialIcon(name = "Outlined.Subscriptions") {
                materialPath {
                    moveTo(4.0f, 6.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(4.0f, 8.0f)
                    close()
                    moveTo(6.0f, 2.0f)
                    horizontalLineToRelative(12.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(6.0f, 4.0f)
                    close()
                    moveTo(20.0f, 10.0f)
                    lineTo(4.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-8.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(20.0f, 20.0f)
                    lineTo(4.0f, 20.0f)
                    verticalLineToRelative(-8.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(8.0f)
                    close()
                    moveTo(10.0f, 12.73f)
                    verticalLineToRelative(6.53f)
                    lineTo(16.0f, 16.0f)
                    close()
                }
            }.also { _subscriptions = it }
        }

    private var _supportAgent: ImageVector? = null
    val SupportAgent: ImageVector
        get() {
            _supportAgent?.let { return it }
            return materialIcon(name = "Outlined.SupportAgent") {
                materialPath {
                    moveTo(21.0f, 12.22f)
                    curveTo(21.0f, 6.73f, 16.74f, 3.0f, 12.0f, 3.0f)
                    curveToRelative(-4.69f, 0.0f, -9.0f, 3.65f, -9.0f, 9.28f)
                    curveTo(2.4f, 12.62f, 2.0f, 13.26f, 2.0f, 14.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineToRelative(-6.1f)
                    curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(-8.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-1.22f)
                    curveToRelative(0.59f, -0.31f, 1.0f, -0.92f, 1.0f, -1.64f)
                    verticalLineToRelative(-2.3f)
                    curveTo(22.0f, 13.14f, 21.59f, 12.53f, 21.0f, 12.22f)
                    close()
                }
                materialPath {
                    moveTo(9.0f, 13.0f)
                    moveToRelative(-1.0f, 0.0f)
                    arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
                    arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
                }
                materialPath {
                    moveTo(15.0f, 13.0f)
                    moveToRelative(-1.0f, 0.0f)
                    arcToRelative(1.0f, 1.0f, 0.0f, true, true, 2.0f, 0.0f)
                    arcToRelative(1.0f, 1.0f, 0.0f, true, true, -2.0f, 0.0f)
                }
                materialPath {
                    moveTo(18.0f, 11.03f)
                    curveTo(17.52f, 8.18f, 15.04f, 6.0f, 12.05f, 6.0f)
                    curveToRelative(-3.03f, 0.0f, -6.29f, 2.51f, -6.03f, 6.45f)
                    curveToRelative(2.47f, -1.01f, 4.33f, -3.21f, 4.86f, -5.89f)
                    curveTo(12.19f, 9.19f, 14.88f, 11.0f, 18.0f, 11.03f)
                    close()
                }
            }.also { _supportAgent = it }
        }

    private var _terminal: ImageVector? = null
    val Terminal: ImageVector
        get() {
            _terminal?.let { return it }
            return materialIcon(name = "Outlined.Terminal") {
                materialPath {
                    moveTo(20.0f, 4.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.89f, 4.0f, 2.0f, 4.9f, 2.0f, 6.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(6.0f)
                    curveTo(22.0f, 4.9f, 21.11f, 4.0f, 20.0f, 4.0f)
                    close()
                    moveTo(20.0f, 18.0f)
                    horizontalLineTo(4.0f)
                    verticalLineTo(8.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(18.0f, 17.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(17.0f)
                    close()
                    moveTo(7.5f, 17.0f)
                    lineToRelative(-1.41f, -1.41f)
                    lineTo(8.67f, 13.0f)
                    lineToRelative(-2.59f, -2.59f)
                    lineTo(7.5f, 9.0f)
                    lineToRelative(4.0f, 4.0f)
                    lineTo(7.5f, 17.0f)
                    close()
                }
            }.also { _terminal = it }
        }

    private var _timer: ImageVector? = null
    val Timer: ImageVector
        get() {
            _timer?.let { return it }
            return materialIcon(name = "Outlined.Timer") {
                materialPath {
                    moveTo(15.0f, 1.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(1.0f)
                    close()
                    moveTo(11.0f, 14.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(8.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(19.03f, 7.39f)
                    lineToRelative(1.42f, -1.42f)
                    curveToRelative(-0.43f, -0.51f, -0.9f, -0.99f, -1.41f, -1.41f)
                    lineToRelative(-1.42f, 1.42f)
                    curveTo(16.07f, 4.74f, 14.12f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                    reflectiveCurveToRelative(4.02f, 9.0f, 9.0f, 9.0f)
                    reflectiveCurveToRelative(9.0f, -4.03f, 9.0f, -9.0f)
                    curveTo(21.0f, 10.88f, 20.26f, 8.93f, 19.03f, 7.39f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-3.87f, 0.0f, -7.0f, -3.13f, -7.0f, -7.0f)
                    reflectiveCurveToRelative(3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    reflectiveCurveTo(15.87f, 20.0f, 12.0f, 20.0f)
                    close()
                }
            }.also { _timer = it }
        }

    private var _title: ImageVector? = null
    val Title: ImageVector
        get() {
            _title?.let { return it }
            return materialIcon(name = "Outlined.Title") {
                materialPath {
                    moveTo(5.0f, 4.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(5.5f)
                    verticalLineToRelative(12.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(19.0f)
                    verticalLineTo(4.0f)
                    horizontalLineTo(5.0f)
                    close()
                }
            }.also { _title = it }
        }

    private var _tune: ImageVector? = null
    val Tune: ImageVector
        get() {
            _tune?.let { return it }
            return materialIcon(name = "Outlined.Tune") {
                materialPath {
                    moveTo(3.0f, 17.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 17.0f)
                    close()
                    moveTo(3.0f, 5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(10.0f)
                    lineTo(13.0f, 5.0f)
                    lineTo(3.0f, 5.0f)
                    close()
                    moveTo(13.0f, 21.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(2.0f)
                    close()
                    moveTo(7.0f, 9.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(3.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(9.0f, 9.0f)
                    lineTo(7.0f, 9.0f)
                    close()
                    moveTo(21.0f, 13.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(11.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(10.0f)
                    close()
                    moveTo(15.0f, 9.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(17.0f, 7.0f)
                    horizontalLineToRelative(4.0f)
                    lineTo(21.0f, 5.0f)
                    horizontalLineToRelative(-4.0f)
                    lineTo(17.0f, 3.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(6.0f)
                    close()
                }
            }.also { _tune = it }
        }

    private var _uploadFile: ImageVector? = null
    val UploadFile: ImageVector
        get() {
            _uploadFile?.let { return it }
            return materialIcon(name = "Outlined.UploadFile") {
                materialPath {
                    moveTo(14.0f, 2.0f)
                    horizontalLineTo(6.0f)
                    curveTo(4.9f, 2.0f, 4.01f, 2.9f, 4.01f, 4.0f)
                    lineTo(4.0f, 20.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
                    horizontalLineTo(18.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(8.0f)
                    lineTo(14.0f, 2.0f)
                    close()
                    moveTo(18.0f, 20.0f)
                    horizontalLineTo(6.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(20.0f)
                    close()
                    moveTo(8.0f, 15.01f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(11.0f, 14.84f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-4.16f)
                    lineToRelative(1.59f, 1.59f)
                    lineTo(16.0f, 15.01f)
                    lineTo(12.01f, 11.0f)
                    lineTo(8.0f, 15.01f)
                    close()
                }
            }.also { _uploadFile = it }
        }

    private var _visibilityOff: ImageVector? = null
    val VisibilityOff: ImageVector
        get() {
            _visibilityOff?.let { return it }
            return materialIcon(name = "Outlined.VisibilityOff") {
                materialPath {
                    moveTo(12.0f, 6.0f)
                    curveToRelative(3.79f, 0.0f, 7.17f, 2.13f, 8.82f, 5.5f)
                    curveToRelative(-0.59f, 1.22f, -1.42f, 2.27f, -2.41f, 3.12f)
                    lineToRelative(1.41f, 1.41f)
                    curveToRelative(1.39f, -1.23f, 2.49f, -2.77f, 3.18f, -4.53f)
                    curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-1.27f, 0.0f, -2.49f, 0.2f, -3.64f, 0.57f)
                    lineToRelative(1.65f, 1.65f)
                    curveTo(10.66f, 6.09f, 11.32f, 6.0f, 12.0f, 6.0f)
                    close()
                    moveTo(10.93f, 7.14f)
                    lineTo(13.0f, 9.21f)
                    curveToRelative(0.57f, 0.25f, 1.03f, 0.71f, 1.28f, 1.28f)
                    lineToRelative(2.07f, 2.07f)
                    curveToRelative(0.08f, -0.34f, 0.14f, -0.7f, 0.14f, -1.07f)
                    curveTo(16.5f, 9.01f, 14.48f, 7.0f, 12.0f, 7.0f)
                    curveToRelative(-0.37f, 0.0f, -0.72f, 0.05f, -1.07f, 0.14f)
                    close()
                    moveTo(2.01f, 3.87f)
                    lineToRelative(2.68f, 2.68f)
                    curveTo(3.06f, 7.83f, 1.77f, 9.53f, 1.0f, 11.5f)
                    curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
                    curveToRelative(1.52f, 0.0f, 2.98f, -0.29f, 4.32f, -0.82f)
                    lineToRelative(3.42f, 3.42f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(3.42f, 2.45f)
                    lineTo(2.01f, 3.87f)
                    close()
                    moveTo(9.51f, 11.37f)
                    lineToRelative(2.61f, 2.61f)
                    curveToRelative(-0.04f, 0.01f, -0.08f, 0.02f, -0.12f, 0.02f)
                    curveToRelative(-1.38f, 0.0f, -2.5f, -1.12f, -2.5f, -2.5f)
                    curveToRelative(0.0f, -0.05f, 0.01f, -0.08f, 0.01f, -0.13f)
                    close()
                    moveTo(6.11f, 7.97f)
                    lineToRelative(1.75f, 1.75f)
                    curveToRelative(-0.23f, 0.55f, -0.36f, 1.15f, -0.36f, 1.78f)
                    curveToRelative(0.0f, 2.48f, 2.02f, 4.5f, 4.5f, 4.5f)
                    curveToRelative(0.63f, 0.0f, 1.23f, -0.13f, 1.77f, -0.36f)
                    lineToRelative(0.98f, 0.98f)
                    curveToRelative(-0.88f, 0.24f, -1.8f, 0.38f, -2.75f, 0.38f)
                    curveToRelative(-3.79f, 0.0f, -7.17f, -2.13f, -8.82f, -5.5f)
                    curveToRelative(0.7f, -1.43f, 1.72f, -2.61f, 2.93f, -3.53f)
                    close()
                }
            }.also { _visibilityOff = it }
        }

    private var _warningAmber: ImageVector? = null
    val WarningAmber: ImageVector
        get() {
            _warningAmber?.let { return it }
            return materialIcon(name = "Outlined.WarningAmber") {
                materialPath {
                    moveTo(12.0f, 5.99f)
                    lineTo(19.53f, 19.0f)
                    lineTo(4.47f, 19.0f)
                    lineTo(12.0f, 5.99f)
                    moveTo(12.0f, 2.0f)
                    lineTo(1.0f, 21.0f)
                    horizontalLineToRelative(22.0f)
                    lineTo(12.0f, 2.0f)
                    close()
                    moveTo(13.0f, 16.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                    moveTo(13.0f, 10.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-4.0f)
                    close()
                }
            }.also { _warningAmber = it }
        }

    private var _widgets: ImageVector? = null
    val Widgets: ImageVector
        get() {
            _widgets?.let { return it }
            return materialIcon(name = "Outlined.Widgets") {
                materialPath {
                    moveTo(16.66f, 4.52f)
                    lineToRelative(2.83f, 2.83f)
                    lineToRelative(-2.83f, 2.83f)
                    lineToRelative(-2.83f, -2.83f)
                    lineToRelative(2.83f, -2.83f)
                    moveTo(9.0f, 5.0f)
                    verticalLineToRelative(4.0f)
                    lineTo(5.0f, 9.0f)
                    lineTo(5.0f, 5.0f)
                    horizontalLineToRelative(4.0f)
                    moveToRelative(10.0f, 10.0f)
                    verticalLineToRelative(4.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(4.0f)
                    moveTo(9.0f, 15.0f)
                    verticalLineToRelative(4.0f)
                    lineTo(5.0f, 19.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(4.0f)
                    moveToRelative(7.66f, -13.31f)
                    lineTo(11.0f, 7.34f)
                    lineTo(16.66f, 13.0f)
                    lineToRelative(5.66f, -5.66f)
                    lineToRelative(-5.66f, -5.65f)
                    close()
                    moveTo(11.0f, 3.0f)
                    lineTo(3.0f, 3.0f)
                    verticalLineToRelative(8.0f)
                    horizontalLineToRelative(8.0f)
                    lineTo(11.0f, 3.0f)
                    close()
                    moveTo(21.0f, 13.0f)
                    horizontalLineToRelative(-8.0f)
                    verticalLineToRelative(8.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(-8.0f)
                    close()
                    moveTo(11.0f, 13.0f)
                    lineTo(3.0f, 13.0f)
                    verticalLineToRelative(8.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(-8.0f)
                    close()
                }
            }.also { _widgets = it }
        }

}
