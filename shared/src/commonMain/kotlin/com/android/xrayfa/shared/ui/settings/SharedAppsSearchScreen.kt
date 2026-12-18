package com.android.xrayfa.shared.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.shared.ui.chrome.SharedSearchChrome
import com.android.xrayfa.shared.ui.transitions.TransitionDestinations

/** A stack destination in the same window as the app list, like Config search. */
@Composable
fun SharedAppsSearchScreen(
    items: List<SharedAppListItem>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    labels: SettingsUiLabels = SettingsUiLabels(),
    appsLabels: AppsUiLabels = AppsUiLabels(),
    mode: PerAppProxyMode = PerAppProxyMode.PROXY_SELECTED,
    selectedCount: Int = items.count { it.selected },
    showModeBanner: Boolean = false,
    isLoading: Boolean = false,
    leadingContent: (@Composable (SharedAppListItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    SharedSearchChrome(
        query = searchQuery,
        onQueryChange = onSearchQueryChange,
        searchLabel = labels.appsSearchLabel,
        onImeSearch = {
            focusManager.clearFocus()
            keyboard?.hide()
        },
        onBack = {
            focusManager.clearFocus()
            keyboard?.hide()
            onBack()
        },
        backContentDescription = labels.cancelLabel,
        modifier = modifier,
        transitionDestination = TransitionDestinations.APPS_SEARCH,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            if (showModeBanner && mode != PerAppProxyMode.ALL) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = appsLabels.formatSearchModeBanner(mode, selectedCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            val emptyMessage = appsListEmptyMessage(
                itemsEmpty = items.isEmpty(),
                searchQuery = searchQuery,
                noPackagesMessage = labels.appsNoPackagesMessage,
                noMatchesMessage = labels.appsNoMatchesMessage,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    mode == PerAppProxyMode.ALL -> Text(
                        appsLabels.allModeHint,
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    isLoading -> CircularProgressIndicator()
                    emptyMessage != null -> Text(
                        emptyMessage,
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    else -> SharedAppsList(
                        items = items,
                        onToggle = onToggle,
                        systemBadgeLabel = appsLabels.systemBadgeLabel,
                        leadingContent = leadingContent,
                    )
                }
            }
        }
    }
}
