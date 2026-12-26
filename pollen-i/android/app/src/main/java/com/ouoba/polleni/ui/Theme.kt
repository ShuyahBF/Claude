package com.ouoba.polleni.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ===== Charte graphique de Pollen-i : miel, bleu marine, vert feuille, fond crème =====
val Miel = Color(0xFFE9A100)
val Marine = Color(0xFF0A1E3D)
val Feuille = Color(0xFF2E7D4F)
val Creme = Color(0xFFFFF9EC)
val MielClair = Color(0xFFFFEBB8)

@Composable
fun ThemePollen(contenu: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Marine, onPrimary = Color.White, secondary = Miel, onSecondary = Marine,
        tertiary = Feuille, background = Creme, surface = Color.White, onSurface = Marine, onBackground = Marine,
        primaryContainer = MielClair, onPrimaryContainer = Marine,
        secondaryContainer = MielClair, onSecondaryContainer = Marine,
    ),
    content = contenu,
)

/** Couleur de repère d'une matière dans le planning. */
fun couleurMatiere(id: Long): Color = listOf(
    Color(0xFFFFE3A3), Color(0xFFCDE9D6), Color(0xFFD3E4FF), Color(0xFFF9D2D8), Color(0xFFE6D8F5), Color(0xFFD2EFEF)
)[(id % 6).toInt()]
