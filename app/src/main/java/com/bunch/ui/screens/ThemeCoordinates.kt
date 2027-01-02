package com.bunch.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo



/** Plain holder (not Compose state) so layout placement never triggers recomposition. */
internal class ThemeCoordinatesHolder {
    var coordinates: LayoutCoordinates? = null
}

internal fun Modifier.themeToggleCoordinates(holder: ThemeCoordinatesHolder): Modifier =
    this then ThemeCoordinatesElement(holder)

internal data class ThemeCoordinatesElement(
    val holder: ThemeCoordinatesHolder,
) : ModifierNodeElement<ThemeCoordinatesNode>() {
    override fun create() = ThemeCoordinatesNode(holder)
    override fun update(node: ThemeCoordinatesNode) {
        node.holder = holder
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "themeToggleCoordinates"
    }
}

internal class ThemeCoordinatesNode(
    var holder: ThemeCoordinatesHolder,
) : Modifier.Node(), LayoutAwareModifierNode {
    override fun onPlaced(coordinates: LayoutCoordinates) {
        holder.coordinates = coordinates
    }

    override fun onDetach() {
        holder.coordinates = null
    }
}
