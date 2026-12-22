package com.github.avbox.osc.ui.page

import com.github.avbox.osc.bean.LiveChannelGroup
import com.github.avbox.osc.bean.LiveChannelItem

internal fun livePreviewChannels(groups: List<LiveChannelGroup>): List<LiveChannelItem> =
    groups.asSequence()
        .filter { it.groupPassword.isNullOrEmpty() }
        .flatMap { it.liveChannels.orEmpty().asSequence() }
        .filter { !it.channelName.isNullOrBlank() && !it.channelUrls.isNullOrEmpty() }
        .distinctBy { it.channelName.orEmpty().trim().lowercase() }
        .take(10)
        .toList()
