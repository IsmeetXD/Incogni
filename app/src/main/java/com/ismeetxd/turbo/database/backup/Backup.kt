package com.ismeetxd.turbo.database.backup

import com.ismeetxd.turbo.database.objects.CommandTemplate
import com.ismeetxd.turbo.database.objects.DownloadedVideoInfo
import com.ismeetxd.turbo.database.objects.OptionShortcut
import kotlinx.serialization.Serializable

@Serializable
data class Backup(
    val templates: List<CommandTemplate>? = null,
    val shortcuts: List<OptionShortcut>? = null,
    val downloadHistory: List<DownloadedVideoInfo>? = null,
)
