// Extracted verbatim from Google Material Icons (androidx.compose.material:material-icons-* 1.7.8).
// Licensed under the Apache License, Version 2.0 (see LICENSES/Apache-2.0.txt).

package com.android.xrayfa.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

object FilledIcons {
    private var _add: ImageVector? = null
    val Add: ImageVector
        get() {
            _add?.let { return it }
            return materialIcon(name = "Filled.Add") {
                materialPath {
                    moveTo(19.0f, 13.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _add = it }
        }

    private var _arrowDropDown: ImageVector? = null
    val ArrowDropDown: ImageVector
        get() {
            _arrowDropDown?.let { return it }
            return materialIcon(name = "Filled.ArrowDropDown") {
                materialPath {
                    moveTo(7.0f, 10.0f)
                    lineToRelative(5.0f, 5.0f)
                    lineToRelative(5.0f, -5.0f)
                    close()
                }
            }.also { _arrowDropDown = it }
        }

    private var _check: ImageVector? = null
    val Check: ImageVector
        get() {
            _check?.let { return it }
            return materialIcon(name = "Filled.Check") {
                materialPath {
                    moveTo(9.0f, 16.17f)
                    lineTo(4.83f, 12.0f)
                    lineToRelative(-1.42f, 1.41f)
                    lineTo(9.0f, 19.0f)
                    lineTo(21.0f, 7.0f)
                    lineToRelative(-1.41f, -1.41f)
                    close()
                }
            }.also { _check = it }
        }

    private var _close: ImageVector? = null
    val Close: ImageVector
        get() {
            _close?.let { return it }
            return materialIcon(name = "Filled.Close") {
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
                    close()
                }
            }.also { _close = it }
        }

    private var _contentPaste: ImageVector? = null
    val ContentPaste: ImageVector
        get() {
            _contentPaste?.let { return it }
            return materialIcon(name = "Filled.ContentPaste") {
                materialPath {
                    moveTo(19.0f, 2.0f)
                    horizontalLineToRelative(-4.18f)
                    curveTo(14.4f, 0.84f, 13.3f, 0.0f, 12.0f, 0.0f)
                    curveToRelative(-1.3f, 0.0f, -2.4f, 0.84f, -2.82f, 2.0f)
                    lineTo(5.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                    moveTo(19.0f, 20.0f)
                    lineTo(5.0f, 20.0f)
                    lineTo(5.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(10.0f)
                    lineTo(17.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(16.0f)
                    close()
                }
            }.also { _contentPaste = it }
        }

    private var _delete: ImageVector? = null
    val Delete: ImageVector
        get() {
            _delete?.let { return it }
            return materialIcon(name = "Filled.Delete") {
                materialPath {
                    moveTo(6.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    close()
                    moveTo(19.0f, 4.0f)
                    horizontalLineToRelative(-3.5f)
                    lineToRelative(-1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    close()
                }
            }.also { _delete = it }
        }

    private var _dragHandle: ImageVector? = null
    val DragHandle: ImageVector
        get() {
            _dragHandle?.let { return it }
            return materialIcon(name = "Filled.DragHandle") {
                materialPath {
                    moveTo(20.0f, 9.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineTo(9.0f)
                    close()
                    moveTo(4.0f, 15.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _dragHandle = it }
        }

    private var _done: ImageVector? = null
    val Done: ImageVector
        get() {
            _done?.let { return it }
            return materialIcon(name = "Filled.Done") {
                materialPath {
                    moveTo(9.0f, 16.2f)
                    lineTo(4.8f, 12.0f)
                    lineToRelative(-1.4f, 1.4f)
                    lineTo(9.0f, 19.0f)
                    lineTo(21.0f, 7.0f)
                    lineToRelative(-1.4f, -1.4f)
                    lineTo(9.0f, 16.2f)
                    close()
                }
            }.also { _done = it }
        }

    private var _edit: ImageVector? = null
    val Edit: ImageVector
        get() {
            _edit?.let { return it }
            return materialIcon(name = "Filled.Edit") {
                materialPath {
                    moveTo(3.0f, 17.25f)
                    verticalLineTo(21.0f)
                    horizontalLineToRelative(3.75f)
                    lineTo(17.81f, 9.94f)
                    lineToRelative(-3.75f, -3.75f)
                    lineTo(3.0f, 17.25f)
                    close()
                    moveTo(20.71f, 7.04f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.34f, -2.34f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.83f, 1.83f)
                    lineToRelative(3.75f, 3.75f)
                    lineToRelative(1.83f, -1.83f)
                    close()
                }
            }.also { _edit = it }
        }

    private var _favorite: ImageVector? = null
    val Favorite: ImageVector
        get() {
            _favorite?.let { return it }
            return materialIcon(name = "Filled.Favorite") {
                materialPath {
                    moveTo(12.0f, 21.35f)
                    lineToRelative(-1.45f, -1.32f)
                    curveTo(5.4f, 15.36f, 2.0f, 12.28f, 2.0f, 8.5f)
                    curveTo(2.0f, 5.42f, 4.42f, 3.0f, 7.5f, 3.0f)
                    curveToRelative(1.74f, 0.0f, 3.41f, 0.81f, 4.5f, 2.09f)
                    curveTo(13.09f, 3.81f, 14.76f, 3.0f, 16.5f, 3.0f)
                    curveTo(19.58f, 3.0f, 22.0f, 5.42f, 22.0f, 8.5f)
                    curveToRelative(0.0f, 3.78f, -3.4f, 6.86f, -8.55f, 11.54f)
                    lineTo(12.0f, 21.35f)
                    close()
                }
            }.also { _favorite = it }
        }

    private var _flashOff: ImageVector? = null
    val FlashOff: ImageVector
        get() {
            _flashOff?.let { return it }
            return materialIcon(name = "Filled.FlashOff") {
                materialPath {
                    moveTo(3.27f, 3.0f)
                    lineTo(2.0f, 4.27f)
                    lineToRelative(5.0f, 5.0f)
                    verticalLineTo(13.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(9.0f)
                    lineToRelative(3.58f, -6.14f)
                    lineTo(17.73f, 20.0f)
                    lineTo(19.0f, 18.73f)
                    lineTo(3.27f, 3.0f)
                    close()
                    moveTo(17.0f, 10.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(4.0f, -8.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(2.18f)
                    lineToRelative(8.46f, 8.46f)
                    lineTo(17.0f, 10.0f)
                    close()
                }
            }.also { _flashOff = it }
        }

    private var _flashOn: ImageVector? = null
    val FlashOn: ImageVector
        get() {
            _flashOn?.let { return it }
            return materialIcon(name = "Filled.FlashOn") {
                materialPath {
                    moveTo(7.0f, 2.0f)
                    verticalLineToRelative(11.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(9.0f)
                    lineToRelative(7.0f, -12.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(4.0f, -8.0f)
                    close()
                }
            }.also { _flashOn = it }
        }

    private var _home: ImageVector? = null
    val Home: ImageVector
        get() {
            _home?.let { return it }
            return materialIcon(name = "Filled.Home") {
                materialPath {
                    moveTo(10.0f, 20.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-8.0f)
                    horizontalLineToRelative(3.0f)
                    lineTo(12.0f, 3.0f)
                    lineTo(2.0f, 12.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(8.0f)
                    close()
                }
            }.also { _home = it }
        }

    private var _keyboardArrowDown: ImageVector? = null
    val KeyboardArrowDown: ImageVector
        get() {
            _keyboardArrowDown?.let { return it }
            return materialIcon(name = "Filled.KeyboardArrowDown") {
                materialPath {
                    moveTo(7.41f, 8.59f)
                    lineTo(12.0f, 13.17f)
                    lineToRelative(4.59f, -4.58f)
                    lineTo(18.0f, 10.0f)
                    lineToRelative(-6.0f, 6.0f)
                    lineToRelative(-6.0f, -6.0f)
                    lineToRelative(1.41f, -1.41f)
                    close()
                }
            }.also { _keyboardArrowDown = it }
        }

    private var _keyboardArrowUp: ImageVector? = null
    val KeyboardArrowUp: ImageVector
        get() {
            _keyboardArrowUp?.let { return it }
            return materialIcon(name = "Filled.KeyboardArrowUp") {
                materialPath {
                    moveTo(7.41f, 15.41f)
                    lineTo(12.0f, 10.83f)
                    lineToRelative(4.59f, 4.58f)
                    lineTo(18.0f, 14.0f)
                    lineToRelative(-6.0f, -6.0f)
                    lineToRelative(-6.0f, 6.0f)
                    close()
                }
            }.also { _keyboardArrowUp = it }
        }

    private var _language: ImageVector? = null
    val Language: ImageVector
        get() {
            _language?.let { return it }
            return materialIcon(name = "Filled.Language") {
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
                    curveToRelative(0.0f, 0.68f, 0.06f, 1.34f, 0.14f, 2.0f)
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
                    curveToRelative(0.0f, -0.68f, 0.07f, -1.35f, 0.16f, -2.0f)
                    horizontalLineToRelative(4.68f)
                    curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
                    curveToRelative(0.0f, 0.68f, -0.07f, 1.34f, -0.16f, 2.0f)
                    close()
                    moveTo(14.59f, 19.56f)
                    curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
                    close()
                    moveTo(16.36f, 14.0f)
                    curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
                    curveToRelative(0.0f, -0.68f, -0.06f, -1.34f, -0.14f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
                    reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
                    horizontalLineToRelative(-3.38f)
                    close()
                }
            }.also { _language = it }
        }

    private var _moreVert: ImageVector? = null
    val MoreVert: ImageVector
        get() {
            _moreVert?.let { return it }
            return materialIcon(name = "Filled.MoreVert") {
                materialPath {
                    moveTo(12.0f, 8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 16.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }.also { _moreVert = it }
        }

    private var _person: ImageVector? = null
    val Person: ImageVector
        get() {
            _person?.let { return it }
            return materialIcon(name = "Filled.Person") {
                materialPath {
                    moveTo(12.0f, 12.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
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

    private var _photoLibrary: ImageVector? = null
    val PhotoLibrary: ImageVector
        get() {
            _photoLibrary?.let { return it }
            return materialIcon(name = "Filled.PhotoLibrary") {
                materialPath {
                    moveTo(22.0f, 16.0f)
                    lineTo(22.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    lineTo(8.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    close()
                    moveTo(11.0f, 12.0f)
                    lineToRelative(2.03f, 2.71f)
                    lineTo(16.0f, 11.0f)
                    lineToRelative(4.0f, 5.0f)
                    lineTo(8.0f, 16.0f)
                    lineToRelative(3.0f, -4.0f)
                    close()
                    moveTo(2.0f, 6.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(4.0f, 20.0f)
                    lineTo(4.0f, 6.0f)
                    lineTo(2.0f, 6.0f)
                    close()
                }
            }.also { _photoLibrary = it }
        }

    private var _playArrow: ImageVector? = null
    val PlayArrow: ImageVector
        get() {
            _playArrow?.let { return it }
            return materialIcon(name = "Filled.PlayArrow") {
                materialPath {
                    moveTo(8.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    lineToRelative(11.0f, -7.0f)
                    close()
                }
            }.also { _playArrow = it }
        }

    private var _qrCodeScanner: ImageVector? = null
    val QrCodeScanner: ImageVector
        get() {
            _qrCodeScanner?.let { return it }
            return materialIcon(name = "Filled.QrCodeScanner") {
                materialPath {
                    moveTo(9.5f, 6.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(9.5f)
                    moveTo(11.0f, 5.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    lineTo(11.0f, 5.0f)
                    close()
                    moveTo(9.5f, 14.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(9.5f)
                    moveTo(11.0f, 13.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(13.0f)
                    lineTo(11.0f, 13.0f)
                    close()
                    moveTo(17.5f, 6.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(17.5f)
                    moveTo(19.0f, 5.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    lineTo(19.0f, 5.0f)
                    close()
                    moveTo(13.0f, 13.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(13.0f)
                    verticalLineTo(13.0f)
                    close()
                    moveTo(14.5f, 14.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(16.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(14.5f)
                    close()
                    moveTo(16.0f, 13.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(13.0f)
                    close()
                    moveTo(13.0f, 16.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(13.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(14.5f, 17.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(17.5f)
                    close()
                    moveTo(16.0f, 16.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(17.5f, 14.5f)
                    horizontalLineTo(19.0f)
                    verticalLineTo(16.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(14.5f)
                    close()
                    moveTo(17.5f, 17.5f)
                    horizontalLineTo(19.0f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(17.5f)
                    close()
                    moveTo(22.0f, 7.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineTo(2.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(7.0f)
                    close()
                    moveTo(22.0f, 22.0f)
                    verticalLineToRelative(-5.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(22.0f)
                    close()
                    moveTo(2.0f, 22.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(2.0f)
                    verticalLineTo(22.0f)
                    close()
                    moveTo(2.0f, 2.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineTo(2.0f)
                    horizontalLineTo(2.0f)
                    close()
                }
            }.also { _qrCodeScanner = it }
        }

    private var _refresh: ImageVector? = null
    val Refresh: ImageVector
        get() {
            _refresh?.let { return it }
            return materialIcon(name = "Filled.Refresh") {
                materialPath {
                    moveTo(17.65f, 6.35f)
                    curveTo(16.2f, 4.9f, 14.21f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-4.42f, 0.0f, -7.99f, 3.58f, -7.99f, 8.0f)
                    reflectiveCurveToRelative(3.57f, 8.0f, 7.99f, 8.0f)
                    curveToRelative(3.73f, 0.0f, 6.84f, -2.55f, 7.73f, -6.0f)
                    horizontalLineToRelative(-2.08f)
                    curveToRelative(-0.82f, 2.33f, -3.04f, 4.0f, -5.65f, 4.0f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
                    reflectiveCurveToRelative(2.69f, -6.0f, 6.0f, -6.0f)
                    curveToRelative(1.66f, 0.0f, 3.14f, 0.69f, 4.22f, 1.78f)
                    lineTo(13.0f, 11.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineTo(4.0f)
                    lineToRelative(-2.35f, 2.35f)
                    close()
                }
            }.also { _refresh = it }
        }

    private var _settings: ImageVector? = null
    val Settings: ImageVector
        get() {
            _settings?.let { return it }
            return materialIcon(name = "Filled.Settings") {
                materialPath {
                    moveTo(19.14f, 12.94f)
                    curveToRelative(0.04f, -0.3f, 0.06f, -0.61f, 0.06f, -0.94f)
                    curveToRelative(0.0f, -0.32f, -0.02f, -0.64f, -0.07f, -0.94f)
                    lineToRelative(2.03f, -1.58f)
                    curveToRelative(0.18f, -0.14f, 0.23f, -0.41f, 0.12f, -0.61f)
                    lineToRelative(-1.92f, -3.32f)
                    curveToRelative(-0.12f, -0.22f, -0.37f, -0.29f, -0.59f, -0.22f)
                    lineToRelative(-2.39f, 0.96f)
                    curveToRelative(-0.5f, -0.38f, -1.03f, -0.7f, -1.62f, -0.94f)
                    lineTo(14.4f, 2.81f)
                    curveToRelative(-0.04f, -0.24f, -0.24f, -0.41f, -0.48f, -0.41f)
                    horizontalLineToRelative(-3.84f)
                    curveToRelative(-0.24f, 0.0f, -0.43f, 0.17f, -0.47f, 0.41f)
                    lineTo(9.25f, 5.35f)
                    curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                    lineTo(5.24f, 5.33f)
                    curveToRelative(-0.22f, -0.08f, -0.47f, 0.0f, -0.59f, 0.22f)
                    lineTo(2.74f, 8.87f)
                    curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                    lineToRelative(2.03f, 1.58f)
                    curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12.0f)
                    reflectiveCurveToRelative(0.02f, 0.64f, 0.07f, 0.94f)
                    lineToRelative(-2.03f, 1.58f)
                    curveToRelative(-0.18f, 0.14f, -0.23f, 0.41f, -0.12f, 0.61f)
                    lineToRelative(1.92f, 3.32f)
                    curveToRelative(0.12f, 0.22f, 0.37f, 0.29f, 0.59f, 0.22f)
                    lineToRelative(2.39f, -0.96f)
                    curveToRelative(0.5f, 0.38f, 1.03f, 0.7f, 1.62f, 0.94f)
                    lineToRelative(0.36f, 2.54f)
                    curveToRelative(0.05f, 0.24f, 0.24f, 0.41f, 0.48f, 0.41f)
                    horizontalLineToRelative(3.84f)
                    curveToRelative(0.24f, 0.0f, 0.44f, -0.17f, 0.47f, -0.41f)
                    lineToRelative(0.36f, -2.54f)
                    curveToRelative(0.59f, -0.24f, 1.13f, -0.56f, 1.62f, -0.94f)
                    lineToRelative(2.39f, 0.96f)
                    curveToRelative(0.22f, 0.08f, 0.47f, 0.0f, 0.59f, -0.22f)
                    lineToRelative(1.92f, -3.32f)
                    curveToRelative(0.12f, -0.22f, 0.07f, -0.47f, -0.12f, -0.61f)
                    lineTo(19.14f, 12.94f)
                    close()
                    moveTo(12.0f, 15.6f)
                    curveToRelative(-1.98f, 0.0f, -3.6f, -1.62f, -3.6f, -3.6f)
                    reflectiveCurveToRelative(1.62f, -3.6f, 3.6f, -3.6f)
                    reflectiveCurveToRelative(3.6f, 1.62f, 3.6f, 3.6f)
                    reflectiveCurveTo(13.98f, 15.6f, 12.0f, 15.6f)
                    close()
                }
            }.also { _settings = it }
        }

    private var _star: ImageVector? = null
    val Star: ImageVector
        get() {
            _star?.let { return it }
            return materialIcon(name = "Filled.Star") {
                materialPath {
                    moveTo(12.0f, 17.27f)
                    lineTo(18.18f, 21.0f)
                    lineToRelative(-1.64f, -7.03f)
                    lineTo(22.0f, 9.24f)
                    lineToRelative(-7.19f, -0.61f)
                    lineTo(12.0f, 2.0f)
                    lineTo(9.19f, 8.63f)
                    lineTo(2.0f, 9.24f)
                    lineToRelative(5.46f, 4.73f)
                    lineTo(5.82f, 21.0f)
                    close()
                }
            }.also { _star = it }
        }

    private var _stop: ImageVector? = null
    val Stop: ImageVector
        get() {
            _stop?.let { return it }
            return materialIcon(name = "Filled.Stop") {
                materialPath {
                    moveTo(6.0f, 6.0f)
                    horizontalLineToRelative(12.0f)
                    verticalLineToRelative(12.0f)
                    horizontalLineTo(6.0f)
                    close()
                }
            }.also { _stop = it }
        }

    private var _tune: ImageVector? = null
    val Tune: ImageVector
        get() {
            _tune?.let { return it }
            return materialIcon(name = "Filled.Tune") {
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
            return materialIcon(name = "Filled.UploadFile") {
                materialPath {
                    moveTo(14.0f, 2.0f)
                    lineTo(6.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
                    lineTo(4.0f, 20.0f)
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
                    moveTo(8.0f, 15.01f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(11.0f, 14.84f)
                    lineTo(11.0f, 19.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-4.16f)
                    lineToRelative(1.59f, 1.59f)
                    lineTo(16.0f, 15.01f)
                    lineTo(12.01f, 11.0f)
                    close()
                }
            }.also { _uploadFile = it }
        }

    private var _visibility: ImageVector? = null
    val Visibility: ImageVector
        get() {
            _visibility?.let { return it }
            return materialIcon(name = "Filled.Visibility") {
                materialPath {
                    moveTo(12.0f, 4.5f)
                    curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
                    curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
                    reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
                    curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
                    reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
                    reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
                    close()
                    moveTo(12.0f, 9.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
                    close()
                }
            }.also { _visibility = it }
        }

    private var _visibilityOff: ImageVector? = null
    val VisibilityOff: ImageVector
        get() {
            _visibilityOff?.let { return it }
            return materialIcon(name = "Filled.VisibilityOff") {
                materialPath {
                    moveTo(12.0f, 7.0f)
                    curveToRelative(2.76f, 0.0f, 5.0f, 2.24f, 5.0f, 5.0f)
                    curveToRelative(0.0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
                    lineToRelative(2.92f, 2.92f)
                    curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
                    curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
                    curveToRelative(-1.4f, 0.0f, -2.74f, 0.25f, -3.98f, 0.7f)
                    lineToRelative(2.16f, 2.16f)
                    curveTo(10.74f, 7.13f, 11.35f, 7.0f, 12.0f, 7.0f)
                    close()
                    moveTo(2.0f, 4.27f)
                    lineToRelative(2.28f, 2.28f)
                    lineToRelative(0.46f, 0.46f)
                    curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1.0f, 12.0f)
                    curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
                    curveToRelative(1.55f, 0.0f, 3.03f, -0.3f, 4.38f, -0.84f)
                    lineToRelative(0.42f, 0.42f)
                    lineTo(19.73f, 22.0f)
                    lineTo(21.0f, 20.73f)
                    lineTo(3.27f, 3.0f)
                    lineTo(2.0f, 4.27f)
                    close()
                    moveTo(7.53f, 9.8f)
                    lineToRelative(1.55f, 1.55f)
                    curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
                    curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
                    curveToRelative(0.22f, 0.0f, 0.44f, -0.03f, 0.65f, -0.08f)
                    lineToRelative(1.55f, 1.55f)
                    curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    curveToRelative(0.0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
                    close()
                    moveTo(11.84f, 9.02f)
                    lineToRelative(3.15f, 3.15f)
                    lineToRelative(0.02f, -0.16f)
                    curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
                    lineToRelative(-0.17f, 0.01f)
                    close()
                }
            }.also { _visibilityOff = it }
        }

    private var _warning: ImageVector? = null
    val Warning: ImageVector
        get() {
            _warning?.let { return it }
            return materialIcon(name = "Filled.Warning") {
                materialPath {
                    moveTo(1.0f, 21.0f)
                    horizontalLineToRelative(22.0f)
                    lineTo(12.0f, 2.0f)
                    lineTo(1.0f, 21.0f)
                    close()
                    moveTo(13.0f, 18.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(13.0f, 14.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(4.0f)
                    close()
                }
            }.also { _warning = it }
        }

}
