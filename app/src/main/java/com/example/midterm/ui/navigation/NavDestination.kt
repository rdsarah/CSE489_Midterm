package com.example.midterm.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Map : Screen("map", "Map", Icons.Default.Map)
    object Landmarks : Screen("landmarks", "Landmarks", Icons.Default.Place)
    object Activity : Screen("activity", "Activity", Icons.Default.History)
    object AddView : Screen("add_view", "Add / View", Icons.Default.AddLocation)
}

val bottomNavItems = listOf(
    Screen.Map,
    Screen.Landmarks,
    Screen.Activity,
    Screen.AddView
)
