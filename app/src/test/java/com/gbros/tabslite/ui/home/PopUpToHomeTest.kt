package com.gbros.tabslite.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@Serializable
internal data object OtherRoute

@RunWith(RobolectricTestRunner::class)
class PopUpToHomeTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var navController: NavHostController

    private fun showHome() = compose.setContent {
        navController = rememberNavController()
        NavHost(navController, startDestination = HomeRoute) {
            composable<HomeRoute> {}
            composable<OtherRoute> {}
        }
    }

    private fun assertOnlyHome() = compose.runOnIdle {
        assertTrue(navController.currentDestination!!.hasRoute<HomeRoute>())
        assertNull("nothing under home", navController.previousBackStackEntry)
    }

    @Test
    fun goesBackToHome() {
        showHome()
        compose.runOnIdle { navController.navigate(OtherRoute) }
        compose.runOnIdle { navController.popUpToHome() }
        assertOnlyHome()
    }

    @Test
    fun onHomeItStaysOnTheSameHomeScreen() {
        showHome()
        compose.runOnIdle { navController.popUpToHome() }
        assertOnlyHome()
    }
}
