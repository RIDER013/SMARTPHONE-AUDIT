package com.rider.smartphoneaudit.core.domain

private val validRepairStatuses = setOf("OPEN", "IN_PROGRESS", "READY", "CLOSED")

fun isValidRepairStatus(status: String): Boolean = status.uppercase() in validRepairStatuses

fun nextRepairStatus(status: String): String = when (status.uppercase()) {
    "OPEN" -> "IN_PROGRESS"
    "IN_PROGRESS" -> "READY"
    "READY" -> "CLOSED"
    "CLOSED" -> "CLOSED"
    else -> "CLOSED"
}
