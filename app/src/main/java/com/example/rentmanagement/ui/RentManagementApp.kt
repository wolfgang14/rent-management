package com.example.rentmanagement.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.rentmanagement.integration.LocalFormatting

private data class AppTab(val route: String, val label: String, val symbol: String)

private val tabs = listOf(
    AppTab("dashboard", "Dashboard", "D"),
    AppTab("properties", "Properties", "P"),
    AppTab("dues", "Dues & Ledger", "L"),
    AppTab("more", "More", "M"),
)

@Composable
fun RentManagementApp(viewModel: RentManagementViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val settlement by viewModel.lastSettlement.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message!!)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = backStackEntry?.destination?.route == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(tab.symbol) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding),
        ) {
            composable("dashboard") {
                DashboardScreen(
                    viewModel = viewModel,
                    openProperties = { navController.navigate("properties") },
                    openDues = { navController.navigate("dues") },
                )
            }
            composable("properties") { PropertiesScreen(viewModel) }
            composable("dues") { LedgerScreen(viewModel) }
            composable("more") { MoreScreen(viewModel) }
        }
    }

    if (settlement != null) {
        AlertDialog(
            onDismissRequest = viewModel::clearSettlement,
            title = { Text("Checkout settlement") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("Dues: ${LocalFormatting.rupees(settlement!!.unpaidDues)}")
                    Text("Damage: ${LocalFormatting.rupees(settlement!!.damageCharges)}")
                    Text("Advance applied: ${LocalFormatting.rupees(settlement!!.advanceCreditApplied)}")
                    Text("Deposit applied: ${LocalFormatting.rupees(settlement!!.depositApplied)}")
                    Text("Refund: ${LocalFormatting.rupees(settlement!!.refundDue)}")
                    Text("Remaining balance: ${LocalFormatting.rupees(settlement!!.remainingBalanceDue)}")
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::clearSettlement) { Text("Done") }
            },
        )
    }
}
