package com.example.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/** Movement past this distance cancels the tap, before the scroll container's touch slop kicks in. */
private const val SELECTION_TAP_SLOP_DP = 4f

/**
 * Single-choice tap target for theme swatches and rows.
 *
 * No ripple/hover indication is drawn: Material's neutral gray ripple on a bare row looks like a
 * second selected row when another scheme is active. The drag guard is tighter than the platform
 * touch slop so starting a scroll on a row never selects a theme.
 */
@Composable
internal fun Modifier.colorSchemeChoice(
    isSelected: Boolean,
    onClick: () -> Unit,
): Modifier {
    val currentOnClick = rememberUpdatedState(onClick)
    return this
        .semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
            stateDescription = if (isSelected) "Selected" else "Not selected"
            onClick {
                currentOnClick.value()
                true
            }
        }
        .pointerInput(Unit) {
            val maxDragPx = SELECTION_TAP_SLOP_DP.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var dragged = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                    if ((change.position - down.position).getDistance() > maxDragPx) {
                        dragged = true
                        break
                    }
                    if (!change.pressed) {
                        if (!dragged) currentOnClick.value()
                        break
                    }
                }
            }
        }
}
