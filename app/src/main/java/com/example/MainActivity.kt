package com.example

import com.example.review.InAppReviewAndShareManager

import androidx.activity.result.contract.ActivityResultContracts
import com.example.update.InAppUpdateController
import com.example.update.InAppUpdateHost

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.AddEditWarrantyScreen
import com.example.ui.CameraScanScreen
import com.example.ui.ClaimVaultViewModel
import com.example.ui.DashboardScreen
import com.example.ui.HomeScreen
import com.example.ui.OnboardingScreen
import com.example.ui.SettingsScreen
import com.example.ui.WarrantyDetailScreen
import com.example.ui.components.RateAppDialog
import com.example.ui.components.ShareAppDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.FirebaseManager
import com.example.util.ThemeMode

import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPrimary
import com.example.util.BiometricAuthManager

class MainActivity : FragmentActivity() {
    private lateinit var inAppReviewAndShareManager: InAppReviewAndShareManager

    private lateinit var inAppUpdateController: InAppUpdateController

    private val inAppUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        inAppUpdateController.handleActivityResult(result.resultCode)
    }


    private val viewModel: ClaimVaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inAppReviewAndShareManager = InAppReviewAndShareManager(this).also {
            it.recordAppLaunch()
        }
        inAppUpdateController = InAppUpdateController(this).also {
            it.attach(inAppUpdateLauncher)
        }
        inAppUpdateController.checkForUpdates(manual = false, autoLaunchFlow = true)
        enableEdgeToEdge()

        // Enqueue background WorkManager task to check for 30-day warranty expiries
        com.example.notification.WarrantyExpiryWorker.enqueuePeriodicExpiryCheck(applicationContext)
        com.example.notification.DailyExpiryCheckReceiver.scheduleNextDailyCheck(applicationContext)

        val targetItemId = intent.getLongExtra("target_item_id", -1L)

        setContent {
            InAppUpdateHost(controller = inAppUpdateController) {

            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
            val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
            val showRateDialog by viewModel.smartPromptManager.showRateDialog.collectAsStateWithLifecycle()
            val showShareDialog by viewModel.smartPromptManager.showShareDialog.collectAsStateWithLifecycle()
            val showUpdateDialog by viewModel.smartPromptManager.showUpdateDialog.collectAsStateWithLifecycle()
            val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()

            var isBiometricAuthenticated by remember { mutableStateOf(false) }

            LaunchedEffect(isBiometricEnabled) {
                if (isBiometricEnabled && !isBiometricAuthenticated) {
                    BiometricAuthManager.promptBiometricAuth(
                        activity = this@MainActivity,
                        title = "Unlock ClaimVault",
                        subtitle = "Authenticate with Fingerprint or Face ID to view receipts",
                        onSuccess = {
                            isBiometricAuthenticated = true
                        },
                        onError = { errorMsg ->
                            Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            MyApplicationTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (isBiometricEnabled && !isBiometricAuthenticated) {
                        // Locked Biometric Overlay Screen
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Vault Locked",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "ClaimVault is Locked",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Biometric security is enabled to protect sensitive purchase receipts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = {
                                        BiometricAuthManager.promptBiometricAuth(
                                            activity = this@MainActivity,
                                            title = "Unlock ClaimVault",
                                            subtitle = "Authenticate with Fingerprint or Face ID",
                                            onSuccess = { isBiometricAuthenticated = true },
                                            onError = { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.Black)
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Authenticate with Fingerprint / Face ID", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        val navController = rememberNavController()

                    LaunchedEffect(viewModel.messageEvent) {
                        viewModel.messageEvent.collect { msg ->
                            msg?.let {
                                Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                                viewModel.clearMessage()
                            }
                        }
                    }

                    LaunchedEffect(targetItemId) {
                        if (targetItemId > 0L) {
                            navController.navigate("detail/$targetItemId")
                        }
                    }

                    // Smart Dialog Triggers (With Mutual Exclusion Guarantee)
                    if (showRateDialog) {
                        RateAppDialog(
                            onDismiss = { viewModel.smartPromptManager.dismissRateDialog(neverShowAgain = false) },
                            onNeverShowAgain = { viewModel.smartPromptManager.dismissRateDialog(neverShowAgain = true) },
                            onRateSuccess = { rating, feedback ->
                                viewModel.smartPromptManager.markRated()
                                FirebaseManager.logEvent("user_rated_app", mapOf("rating" to rating, "feedback" to feedback))
                                Toast.makeText(this@MainActivity, "Thank you for rating ClaimVault!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else if (showShareDialog) {
                        ShareAppDialog(
                            onDismiss = { viewModel.smartPromptManager.dismissShareDialog() },
                            onShare = {
                                viewModel.smartPromptManager.shareApp()
                            }
                        )
                    } else if (showUpdateDialog) {
                        com.example.ui.components.UpdateAppDialog(
                            newVersionName = viewModel.smartPromptManager.latestVersionName,
                            updateHighlights = viewModel.smartPromptManager.latestVersionHighlights,
                            appLanguage = appLanguage,
                            onDismiss = { viewModel.smartPromptManager.dismissUpdateDialog(remindLater = true) },
                            onRemindLater = { viewModel.smartPromptManager.dismissUpdateDialog(remindLater = true) },
                            onIgnoreVersion = { viewModel.smartPromptManager.dismissUpdateDialog(ignoreVersion = true) },
                            onUpdateNow = { viewModel.smartPromptManager.openAppUpdateLink() }
                        )
                    }

                    val startDest = if (hasCompletedOnboarding) "home" else "onboarding"

                    NavHost(
                        navController = navController,
                        startDestination = startDest
                    ) {
                        composable("onboarding") {
                            OnboardingScreen(
                                viewModel = viewModel,
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    navController.navigate("home") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("home") {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateToAdd = { navController.navigate("add_edit") },
                                onNavigateToDetail = { id -> navController.navigate("detail/$id") },
                                onNavigateToSettings = { navController.navigate("settings") },
                                onNavigateToDashboard = { navController.navigate("dashboard") }
                            )
                        }

                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "add_edit?itemId={itemId}",
                            arguments = listOf(
                                navArgument("itemId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                }
                            )
                        ) { backStackEntry ->
                            val itemId = backStackEntry.arguments?.getLong("itemId") ?: -1L
                            AddEditWarrantyScreen(
                                viewModel = viewModel,
                                editingItemId = if (itemId > 0L) itemId else null,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToCameraScan = { navController.navigate("camera_scan") }
                            )
                        }

                        composable("camera_scan") {
                            CameraScanScreen(
                                viewModel = viewModel,
                                onScanComplete = { path, merchant, amount, dateEpoch, currency, category ->
                                    viewModel.scannedReceiptPath = path
                                    viewModel.scannedMerchant = merchant
                                    viewModel.scannedAmount = amount
                                    viewModel.scannedDateEpoch = dateEpoch
                                    viewModel.scannedCurrency = currency
                                    viewModel.scannedCategory = category
                                    navController.popBackStack()
                                },
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "detail/{itemId}",
                            arguments = listOf(
                                navArgument("itemId") {
                                    type = NavType.LongType
                                }
                            )
                        ) { backStackEntry ->
                            val itemId = backStackEntry.arguments?.getLong("itemId") ?: -1L
                            WarrantyDetailScreen(
                                viewModel = viewModel,
                                itemId = itemId,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToEdit = { id -> navController.navigate("add_edit?itemId=$id") }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    
            }
        }
}

    override fun onStart() {
        super.onStart()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStart()
    }

    override fun onResume() {
        super.onResume()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.resumeStalledUpdateIfNeeded()
    }

    override fun onStop() {
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onDestroy()
        super.onDestroy()
    }
}
