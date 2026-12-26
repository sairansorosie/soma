package com.sairansorosie.form

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.shared.LightServerData
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import kotlinx.coroutines.flow.StateFlow

@EntryPoint
object ToolEntryPoint : LightEntryPoint {

    override fun getToolManagerManifest() = ClientToolManifest(
        title = "Soma",
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Download backups", path = "backups",
                    headerText = "Save the ZIP privately. For recovery, keep before-restore.json and any pending-restore files. Check dates in Soma.",
                ),
                readOnly = true, canBeBackedUp = false,
            ),
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Upload for restore", path = "imports",
                    headerText = "Upload soma-backup.json, then review and confirm in Soma Settings.",
                ),
                canBeBackedUp = false,
            ),
        ),
    )

    override suspend fun onToolCreate(
        serverData: StateFlow<LightServerData?>
    ) = Unit

    override suspend fun onPushNotification(
        data: ByteArray
    ) = Unit
}
