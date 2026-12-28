package com.nucmed.caselib

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.nucmed.caselib.ui.ThemeStore
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nucmed.caselib.ui.AnnotateScreen
import com.nucmed.caselib.ui.BackupScreen
import com.nucmed.caselib.ui.CameraScreen
import com.nucmed.caselib.ui.CaseDetailScreen
import com.nucmed.caselib.ui.EditCaseScreen
import com.nucmed.caselib.ui.HomeScreen
import com.nucmed.caselib.ui.ViewerScreen
import com.nucmed.caselib.ui.CaseLibTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeStore.load(this)
        setContent {
            // Status-bar icons follow the theme: dark icons on light themes, light icons on Midnight
            val dark = ThemeStore.current.palette.isDark
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            CaseLibTheme {
                AppNav()
                CrashReportDialog()
            }
        }
    }
}

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    val vm: LibraryViewModel = viewModel()

    // Gentle, fluid screen changes: a short fade with a slight slide
    val ease = FastOutSlowInEasing
    NavHost(
        navController = nav,
        startDestination = "home",
        enterTransition = {
            fadeIn(tween(260, easing = ease)) + slideInHorizontally(tween(320, easing = ease)) { it / 10 }
        },
        exitTransition = { fadeOut(tween(180)) + scaleOut(tween(260, easing = ease), targetScale = 0.97f) },
        popEnterTransition = { fadeIn(tween(260, easing = ease)) + scaleIn(tween(300, easing = ease), initialScale = 0.97f) },
        popExitTransition = {
            fadeOut(tween(200)) + slideOutHorizontally(tween(280, easing = ease)) { it / 10 }
        }
    ) {
        composable("home") {
            HomeScreen(
                vm = vm,
                onOpenCase = { nav.navigate("case/$it") },
                onNewCase = { nav.navigate("edit?caseId=-1") },
                onBackup = { nav.navigate("backup") },
                // Quick add: photos first, then a short details form
                onQuickPhotos = {
                    vm.quickCase { id -> nav.navigate("camera/$id?label=Baseline&fresh=true") }
                },
                onQuickCreated = { id -> nav.navigate("edit?caseId=$id&fresh=true") }
            )
        }
        composable(
            "edit?caseId={caseId}&fresh={fresh}",
            arguments = listOf(
                navArgument("caseId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("fresh") { type = NavType.BoolType; defaultValue = false }
            )
        ) { entry ->
            val id = entry.arguments?.getLong("caseId") ?: -1L
            val fresh = entry.arguments?.getBoolean("fresh") ?: false
            EditCaseScreen(
                vm = vm,
                caseId = id,
                fresh = fresh,
                onBack = { nav.popBackStack() },
                onSaved = { saved ->
                    if (id > 0 && !fresh) nav.popBackStack()
                    else nav.navigate("case/$saved") { popUpTo("home") }
                }
            )
        }
        composable(
            "case/{caseId}",
            arguments = listOf(navArgument("caseId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("caseId") ?: return@composable
            CaseDetailScreen(
                vm = vm,
                caseId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate("edit?caseId=$it") },
                onCamera = { cid, label, date, note ->
                    nav.navigate("camera/$cid?label=${Uri.encode(label)}&date=$date&note=${Uri.encode(note)}")
                },
                onAnnotate = { nav.navigate("annotate/$it") },
                onView = { nav.navigate("viewer/$it") }
            )
        }
        composable(
            "viewer/{imageId}",
            arguments = listOf(navArgument("imageId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("imageId") ?: return@composable
            ViewerScreen(
                vm = vm,
                imageId = id,
                onEdit = { nav.navigate("annotate/$it") },
                onClose = { nav.popBackStack() }
            )
        }
        composable(
            "camera/{caseId}?label={label}&date={date}&note={note}&fresh={fresh}",
            arguments = listOf(
                navArgument("fresh") { type = NavType.BoolType; defaultValue = false },
                navArgument("caseId") { type = NavType.LongType },
                navArgument("label") { type = NavType.StringType; defaultValue = "Study" },
                navArgument("date") { type = NavType.LongType; defaultValue = 0L },
                navArgument("note") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val a = entry.arguments ?: return@composable
            val date = a.getLong("date").let { if (it == 0L) System.currentTimeMillis() else it }
            CameraScreen(
                vm = vm,
                caseId = a.getLong("caseId"),
                label = a.getString("label") ?: "Study",
                date = date,
                note = a.getString("note") ?: "",
                onDone = {
                    val cid = a.getLong("caseId")
                    // New case from photos: go on to the details form
                    if (a.getBoolean("fresh")) nav.navigate("edit?caseId=$cid&fresh=true") { popUpTo("home") }
                    else nav.popBackStack()
                }
            )
        }
        composable(
            "annotate/{imageId}",
            arguments = listOf(navArgument("imageId") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("imageId") ?: return@composable
            AnnotateScreen(
                vm = vm,
                imageId = id,
                onDone = { nav.popBackStack() },
                onOpen = { next ->
                    nav.navigate("annotate/$next") { popUpTo("annotate/{imageId}") { inclusive = true } }
                }
            )
        }
        composable("backup") {
            BackupScreen(vm = vm, onBack = { nav.popBackStack() })
        }
    }
}
