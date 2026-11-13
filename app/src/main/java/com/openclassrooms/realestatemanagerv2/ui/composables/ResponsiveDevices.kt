package com.openclassrooms.realestatemanagerv2.ui.composables

import androidx.compose.ui.tooling.preview.Preview

/**
 * Multi-preview annotation qui simule les formats d'appareils standards.
 * Permet de valider le comportement adaptatif (Largeur) et responsive (Hauteur).
 */
@Preview(
    name = "Compact - Phone (Portrait)",
    group = "Devices",
    widthDp = 412,
    heightDp = 915, // Standard Pixel
    showBackground = true,
    backgroundColor = 0xFFFFFFFF
)
@Preview(
    name = "Medium - Foldable/Large Phone",
    group = "Devices",
    widthDp = 673,
    heightDp = 841,
    showBackground = true,
    backgroundColor = 0xFFFFFFFF
)
@Preview(
    name = "Expanded - Tablet (Landscape)",
    group = "Devices",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true,
    backgroundColor = 0xFFFFFFFF
)
@Preview(
    name = "Desktop - Large Window",
    group = "Devices",
    widthDp = 1920,
    heightDp = 1080,
    showBackground = true,
    backgroundColor = 0xFFFFFFFF
)
annotation class ResponsiveDevices