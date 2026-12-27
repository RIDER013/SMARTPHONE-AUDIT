package com.rider.smartphoneaudit.feature.screens

import kotlinx.coroutines.flow.MutableSharedFlow

object AssistantKeyEvents {
    @Volatile var volumeCaptureEnabled: Boolean = false
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)
}
