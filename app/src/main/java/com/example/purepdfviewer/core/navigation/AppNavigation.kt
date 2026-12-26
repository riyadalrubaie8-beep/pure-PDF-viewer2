package com.example.purepdfviewer.core.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.purepdfviewer.feature.home.HomeScreen
import com.example.purepdfviewer.feature.splash.SplashScreen
import com.example.purepdfviewer.feature.viewer.PdfViewerScreen

@Composable
// Reviewed by anasmohammes378-hash
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "splash") {
        composable("splash") {
            SplashScreen(
                onNavigateToHome = {
                    navController.navigate("home") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            )
        }

        composable("home") {
            HomeScreen(
                onOpenPdf = { uri ->
                    val encoded = Uri.encode(uri.toString())
                    navController.navigate("viewer?path=$encoded")
                },
                
                onOpenRecent = {
                    navController.navigate("bookmarks")
                },
                onHelp = {
                    // Help action or dialog
                },
                onNavigateToBookmarks = {
                    navController.navigate("bookmarks")
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable(
            
            route = "viewer?path={path}",
            arguments = listOf(navArgument("path") { defaultValue = "" })
        ) { backStackEntry ->
            val path = backStackEntry.arguments?.getString("path") ?: ""
            val uri = remember(path) { Uri.parse(Uri.decode(path)) }
            PdfViewerScreen(
                uri = uri,
                onBack = { navController.popBackStack() },
                onOpenNewPdf = { newUri ->
                    val encoded = Uri.encode(newUri.toString())
                    navController.navigate("viewer?path=$encoded") {
                        popUpTo("home")
                    }
                }
            )
        }
        

        composable("bookmarks") {
            PlaceholderScreen(title = "Bookmarks / Recent", onBack = { navController.popBackStack() })
        }

        composable("settings") {
            PlaceholderScreen(title = "Settings", onBack = { navController.popBackStack() })
        }
    }

    
}

@Composable

fun PlaceholderScreen(title: String, onBack: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onBack) {
                Text(text = "Back")
            }
        }
        
    }


    
}

