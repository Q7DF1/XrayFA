package com.android.xrayfa.shared.navigation

import com.android.xrayfa.model.Node
import com.android.xrayfa.shared.config.NodeEditForm
import com.arkivanov.decompose.value.Value

data class JsonConfigFailure(
    val reason: String,
    val detail: String? = null,
)

interface ConfigComponent {
    val state: Value<ConfigState>

    /** Unfiltered lookup (repository / cache), never [ConfigState.nodes]. */
    fun nodeById(id: Int): Node?

    fun onSelectFilter(filterId: Int)

    fun onSelectNode(nodeId: Int, onSelected: () -> Unit = {})

    fun onToggleFavorite(
        nodeId: Int,
        favorite: Boolean,
    )

    fun onImportFromClipboard()

    fun onImportFromQr(link: String)

    /**
     * Re-verifies persisted node state before exporting [expectedLink] to the system clipboard
     * with sensitive-content protection, then invokes [onDone] on completion.
     */
    fun onExportShareLink(
        nodeId: Int,
        expectedLink: String,
        onDone: () -> Unit = {},
    )

    fun onSaveJsonConfig(
        id: Int,
        name: String,
        text: String,
        inboundTag: String?,
        followAppRouting: Boolean = false,
        followAppDns: Boolean = true,
        onDone: (JsonConfigFailure?) -> Unit,
    )

    suspend fun buildEditableJsonForNode(nodeId: Int): Result<Pair<String, String>>
    fun onDismissConfigError()
    fun onDismissAllowInsecureNotice()

    fun onSaveNodeEdit(
        nodeId: Int,
        form: NodeEditForm,
        onDone: (Boolean) -> Unit = {},
    )

    fun onShowDeleteNode(node: Node)

    fun onDismissDeleteNode()

    fun onConfirmDeleteNode()

    fun onShowDeleteAll()

    fun onDismissDeleteAll()

    fun onConfirmDeleteAll()

    fun onSearch(query: String)

    fun onSetSortByDelay(enabled: Boolean)

    fun onTestAllDelays()
}

/** Typealias for E.6e naming; prefer [ConfigComponent] in new code. */
typealias ConfigTabComponent = ConfigComponent
