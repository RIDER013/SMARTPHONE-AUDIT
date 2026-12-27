package com.rider.smartphoneaudit.feature.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Shared 5 x 6 touch surface; records first contact, historical samples and drag positions. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TouchGridSurface(
    modifier: Modifier = Modifier,
    touchedCells: Set<Int>,
    onCellTouched: (Int) -> Unit,
    activeColor: Color = Color(0xFF279B69),
    inactiveColor: Color = Color(0xFF303030),
    gridColor: Color = Color.White,
    activeAlpha: Float = 1f
) {
    val onCellTouchedState = rememberUpdatedState(onCellTouched)
    Canvas(modifier.pointerInput(Unit) {
        awaitEachGesture {
            val firstDown = awaitFirstDown(requireUnconsumed = false)
            fun mark(position: Offset) {
                if (size.width <= 0 || size.height <= 0) return
                val column = (position.x / (size.width / 5f)).toInt().coerceIn(0, 4)
                val row = (position.y / (size.height / 6f)).toInt().coerceIn(0, 5)
                onCellTouchedState.value(row * 5 + column)
            }
            mark(firstDown.position)
            do {
                val event = awaitPointerEvent()
                event.changes.filter { it.pressed }.forEach { change ->
                    change.historical.forEach { historical -> mark(historical.position) }
                    mark(change.position)
                }
            } while (event.changes.any { it.pressed })
        }
    }) {
        val cellWidth = size.width / 5f
        val cellHeight = size.height / 6f
        for (row in 0 until 6) for (column in 0 until 5) {
            val cell = row * 5 + column
            val topLeft = Offset(column * cellWidth, row * cellHeight)
            val cellSize = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
            drawRect(if (cell in touchedCells) activeColor.copy(alpha = activeAlpha) else inactiveColor, topLeft, cellSize)
            drawRect(gridColor, topLeft, cellSize, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
    }
}
