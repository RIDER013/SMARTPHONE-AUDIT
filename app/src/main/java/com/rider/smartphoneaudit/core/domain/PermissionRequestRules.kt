package com.rider.smartphoneaudit.core.domain

internal fun shouldOpenAppSettingsAfterDenial(
    wasPreviouslyRequested: Boolean,
    shouldShowRationale: Boolean
): Boolean = wasPreviouslyRequested && !shouldShowRationale
