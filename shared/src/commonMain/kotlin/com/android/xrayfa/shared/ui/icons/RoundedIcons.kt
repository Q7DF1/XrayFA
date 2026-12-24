// Extracted verbatim from Google Material Icons (androidx.compose.material:material-icons-* 1.7.8).
// Licensed under the Apache License, Version 2.0 (see LICENSES/Apache-2.0.txt).

package com.android.xrayfa.shared.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

object RoundedIcons {
    private var _check: ImageVector? = null
    val Check: ImageVector
        get() {
            _check?.let { return it }
            return materialIcon(name = "Rounded.Check") {
                materialPath {
                    moveTo(9.0f, 16.17f)
                    lineTo(5.53f, 12.7f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(4.18f, 4.18f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(20.29f, 7.71f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineTo(9.0f, 16.17f)
                    close()
                }
            }.also { _check = it }
        }

}
