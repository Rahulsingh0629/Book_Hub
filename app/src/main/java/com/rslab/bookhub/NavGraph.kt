package com.rslab.bookhub

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rslab.bookhub.HomeScreen
import com.rslab.bookhub.ReaderScreen
import com.rslab.bookhub.ui.screens.SearchScreen
import com.rslab.bookhub.ui.screens.WordPuzzleScreen
import com.rslab.bookhub.viewmodel.BookViewModel

/**
 * AppNavHost — used by MainActivity (it supplies navController and bookViewModel).
 *
 * Signature matches how MainActivity already calls it:
 *    AppNavHost(navController = navController, bookViewModel = bookViewModel)
 */
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    bookViewModel: BookViewModel,
    startDestination: String = "home"
) {
    NavHost(navController = navController, startDestination = startDestination) {

        // HOME: pass bookViewModel because HomeScreen expects it
        composable("home") {
            HomeScreen(navController = navController, bookViewModel = bookViewModel)
        }

        // SEARCH screen — SearchScreen expects its own viewModel by default but we still pass navController
        composable("search") {
            SearchScreen(navController = navController, bookViewModel = bookViewModel)
        }

        // Add LIBRARY


        // WORD PUZZLE GAME (match route used by BottomBar)
        // BottomBar used navigateSingleTop(navController, "game") — keep route "game"
        composable("game") {
            WordPuzzleScreen(navController = navController)
        }

        // Reader route: optional query parameters (url is main one)
        composable(
            route = "reader?url={url}&title={title}&author={author}&coverUrl={coverUrl}&reads={reads}&category={category}",
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                navArgument("author") { type = NavType.StringType; defaultValue = "" },
                navArgument("coverUrl") { type = NavType.StringType; defaultValue = "" },
                navArgument("reads") { type = NavType.StringType; defaultValue = "" },
                navArgument("category") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val rawUrl = args?.getString("url") ?: ""
            val rawTitle = args?.getString("title") ?: ""
            val rawAuthor = args?.getString("author") ?: ""
            val rawCover = args?.getString("coverUrl") ?: ""
            val rawReads = args?.getString("reads") ?: ""
            val rawCategory = args?.getString("category") ?: ""

            val decodedUrl = rawUrl.takeIf { it.isNotBlank() }?.let { Uri.decode(it) } ?: ""
            val decodedTitle = rawTitle.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
            val decodedAuthor = rawAuthor.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
            val decodedCover = rawCover.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
            val decodedReads = rawReads.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
            val decodedCategory = rawCategory.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }

            if (decodedUrl.isBlank()) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    Text("No document URL provided")
                }
            } else {
                ReaderScreen(
                    url = Uri.encode(decodedUrl),
                    title = decodedTitle,
                    author = decodedAuthor,
                    coverUrl = decodedCover,
                    reads = decodedReads,
                    category = decodedCategory,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
