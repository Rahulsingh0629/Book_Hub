package com.rslab.bookhub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

@Composable
fun BottomBar(
    navController: NavController
) {
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: "home"

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier
//            .padding(horizontal = 20.dp, vertical = 20.dp)
//            .height(40.dp)
            .clip(shape = RoundedCornerShape(size = 50.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {

        NavigationBarItem(
            selected = currentRoute == "home",
            onClick = { navigateSingleTop(navController, "home") },
            icon = {
                Icon(
                    Icons.Default.Home,
                    contentDescription = "Home",
                    modifier = Modifier.size(30.dp)
                )
            }
        )

        NavigationBarItem(
            selected = currentRoute == "search",
            onClick = { navigateSingleTop(navController, "search") },
            icon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Search",
                    modifier = Modifier.size(30.dp)
                )
            }
        )

        NavigationBarItem(
            selected = currentRoute == "wordpuzzlegame",
            onClick = { navigateSingleTop(navController, "game") },
            icon = {
                Icon(
                    Icons.Default.Games,
                    contentDescription = "Word Puzzle Game",
                    modifier = Modifier.size(30.dp)
                )
            }
        )

    }
}

private fun navigateSingleTop(navController: NavController, route: String) {
    navController.navigate(route) {
        launchSingleTop = true
        popUpTo(navController.graph.startDestinationId) { saveState = true }
        restoreState = true
    }
}
