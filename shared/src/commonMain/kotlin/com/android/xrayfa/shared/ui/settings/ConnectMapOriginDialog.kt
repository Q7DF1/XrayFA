package com.android.xrayfa.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import com.android.xrayfa.shared.ui.widgets.SharedDialogAction
import com.android.xrayfa.shared.ui.widgets.SharedDialogActionTone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.xrayfa.datastore.ConnectMapOrigin
import com.android.xrayfa.shared.ui.home.HomeMapLocation
import com.android.xrayfa.shared.ui.home.HomeMapLocations
import com.android.xrayfa.shared.ui.home.HomeNetworkMap
import kotlin.math.roundToInt

@Composable
internal fun ConnectMapOriginDialog(
    origin: ConnectMapOrigin?,
    labels: SettingsUiLabels,
    onSave: (ConnectMapOrigin) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(origin) }
    SharedDialog(
        onDismissRequest = onDismiss,
        title = labels.mapOriginTitle,
        maxWidth = 480.dp,
        confirmAction = SharedDialogAction(
            label = labels.saveLabel,
            onClick = { selected?.let(onSave) },
            enabled = selected != null,
        ),
        dismissAction = SharedDialogAction(
            label = labels.cancelLabel,
            onClick = onDismiss,
            tone = SharedDialogActionTone.Neutral,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(labels.mapOriginHint)
            HomeNetworkMap(
                locations = HomeMapLocations(user = selected?.let {
                    HomeMapLocation("", null, null, null, it.latitude, it.longitude)
                }),
                fromLabel = labels.mapOriginTitle,
                toLabel = "",
                modifier = Modifier.fillMaxWidth().aspectRatio(2f),
                onLocationSelected = { selected = it },
            )
            Text(selected?.displayCoordinates() ?: labels.mapOriginUnset)
        }
    }
}

internal fun ConnectMapOrigin.displayCoordinates(): String =
    "${(latitude * 100).roundToInt() / 100.0}°, ${(longitude * 100).roundToInt() / 100.0}°"
