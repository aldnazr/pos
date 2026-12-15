package com.anydev.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anydev.pos.auth.onGoogleSignInClicked
import com.anydev.pos.auth.signOut
import com.anydev.pos.data.Category
import com.anydev.pos.data.Order
import com.anydev.pos.data.PaymentMethod
import com.anydev.pos.data.Product
import com.anydev.pos.data.TerminalPreferences
import com.anydev.pos.data.TerminalPreferencesStore
import com.anydev.pos.data.ThemeMode
import com.anydev.pos.data.TillCraftRepository
import com.anydev.pos.data.UiState
import com.anydev.pos.ui.AuthScreen
import com.anydev.pos.ui.CatalogScreen
import com.anydev.pos.ui.CategoryManagementScreen
import com.anydev.pos.ui.OrdersScreen
import com.anydev.pos.ui.PosTab
import com.anydev.pos.ui.PosViewModel
import com.anydev.pos.ui.RegisterScreen
import com.anydev.pos.ui.SalesPeriod
import com.anydev.pos.ui.SalesScreen
import com.anydev.pos.ui.SalesSummaryUi
import com.anydev.pos.ui.SettingsScreen
import com.anydev.pos.ui.components.FloatingPillToast
import com.anydev.pos.ui.components.PosBottomNavigation
import com.anydev.pos.ui.components.PosNavigationRail
import com.anydev.pos.ui.theme.TillCraftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private enum class PosSubScreen {
  NONE,
  CATEGORIES,
  SETTINGS,
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val preferencesStore = TerminalPreferencesStore(applicationContext)
    setContent {
      val prefs by preferencesStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = TerminalPreferences(),
      )
      val darkTheme = when (prefs.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
      }
      TillCraftTheme(darkTheme = darkTheme) {
        AppContent(preferencesStore = preferencesStore)
      }
    }
  }
}

@Composable
fun AppContent(preferencesStore: TerminalPreferencesStore) {
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var isGuest by remember {
    mutableStateOf(Firebase.auth.currentUser?.isAnonymous == true)
  }
  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
      isGuest = auth.currentUser?.isAnonymous == true
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = {
        currentUser = Firebase.auth.currentUser
        isGuest = Firebase.auth.currentUser?.isAnonymous == true
      },
    )
  } else {
    val uid = user.uid
    key(uid) {
      TillCraftPosShell(
        currentUserId = uid,
        isGuest = isGuest,
        preferencesStore = preferencesStore,
        onUserUpgraded = {
          currentUser = Firebase.auth.currentUser
          isGuest = Firebase.auth.currentUser?.isAnonymous == true
        },
      )
    }
  }
}

@Composable
private fun TillCraftPosShell(
  currentUserId: String,
  isGuest: Boolean,
  preferencesStore: TerminalPreferencesStore,
  onUserUpgraded: () -> Unit,
) {
  val viewModel: PosViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        PosViewModel(TillCraftRepository(db), preferencesStore, currentUserId)
      }
    },
  )

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var selectedTab by rememberSaveable { mutableStateOf(PosTab.REGISTER) }
  var subScreen by rememberSaveable { mutableStateOf(PosSubScreen.NONE) }

  BackHandler(enabled = subScreen != PosSubScreen.NONE) {
    subScreen = PosSubScreen.NONE
  }
  BackHandler(enabled = subScreen == PosSubScreen.NONE && selectedTab != PosTab.REGISTER) {
    selectedTab = PosTab.REGISTER
  }

  val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
  val productsState by viewModel.productsState.collectAsStateWithLifecycle()
  val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
  val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
  val selectedPaymentMethod by viewModel.selectedPaymentMethod.collectAsStateWithLifecycle()
  val terminalPreferences by viewModel.terminalPreferences.collectAsStateWithLifecycle()
  val isProcessing by viewModel.isProcessingAction.collectAsStateWithLifecycle()
  val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
  val salesPeriod by viewModel.salesPeriod.collectAsStateWithLifecycle()
  val salesSummary by viewModel.salesSummary.collectAsStateWithLifecycle()

  val scannerReadyMsg = stringResource(R.string.scanner_ready_toast)
  val receiptPrintedMsg = stringResource(R.string.receipt_printed_toast)
  val shiftExportedMsg = stringResource(R.string.shift_exported_toast)
  val guestUpgradedMsg = stringResource(R.string.guest_upgraded_toast)

  var isUpgrading by remember { mutableStateOf(false) }
  val onUpgradeToGoogle: () -> Unit = {
    if (!isUpgrading) {
      isUpgrading = true
      onGoogleSignInClicked(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          isUpgrading = false
          onUserUpgraded()
          viewModel.showToast(guestUpgradedMsg)
        },
        onAuthError = { msg ->
          isUpgrading = false
          viewModel.showToast(msg)
        },
        scope = scope,
        onAuthCancelled = {
          isUpgrading = false
        },
      )
    }
  }

  val onSignOutAction: () -> Unit = {
    signOut(credentialManager, scope)
  }

  LaunchedEffect(toastMessage) {
    if (toastMessage != null) {
      delay(2200)
      viewModel.clearToast()
    }
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .windowInsetsPadding(WindowInsets.statusBars),
  ) {
    val isExpanded = maxWidth >= 600.dp

    when (subScreen) {
      PosSubScreen.CATEGORIES -> {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          CategoryManagementScreen(
            categoriesState = categoriesState,
            productsState = productsState,
            isProcessing = isProcessing,
            onCreateCategory = viewModel::saveNewCategory,
            onUpdateCategory = viewModel::updateCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onBack = { subScreen = PosSubScreen.NONE },
            modifier = Modifier
              .fillMaxHeight()
              .widthIn(max = 640.dp),
          )
        }
      }
      PosSubScreen.SETTINGS -> {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          SettingsScreen(
            preferences = terminalPreferences,
            isGuest = isGuest,
            onSetThemeMode = viewModel::setThemeMode,
            onSetLowStockThreshold = viewModel::setLowStockThreshold,
            onSetTaxRatePercent = viewModel::setTaxRatePercent,
            onSetBeepOnScan = viewModel::setBeepOnScan,
            onSignOut = onSignOutAction,
            onBack = { subScreen = PosSubScreen.NONE },
            modifier = Modifier
              .fillMaxHeight()
              .widthIn(max = 640.dp),
          )
        }
      }
      PosSubScreen.NONE -> {
        if (isExpanded) {
          Row(modifier = Modifier.fillMaxSize()) {
            PosNavigationRail(
              selectedTab = selectedTab,
              onSelectTab = { selectedTab = it },
            )
            VerticalDivider(
              thickness = 1.dp,
              color = MaterialTheme.colorScheme.outlineVariant,
              modifier = Modifier.fillMaxHeight(),
            )
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
              contentAlignment = Alignment.TopCenter,
            ) {
              PosScreenSwitch(
                selectedTab = selectedTab,
                viewModel = viewModel,
                categoriesState = categoriesState,
                productsState = productsState,
                ordersState = ordersState,
                cartQuantities = cartQuantities,
                selectedPaymentMethod = selectedPaymentMethod,
                terminalPreferences = terminalPreferences,
                isProcessing = isProcessing,
                salesPeriod = salesPeriod,
                salesSummary = salesSummary,
                scannerReadyMsg = scannerReadyMsg,
                receiptPrintedMsg = receiptPrintedMsg,
                shiftExportedMsg = shiftExportedMsg,
                isGuest = isGuest,
                onUpgradeToGoogle = onUpgradeToGoogle,
                onSignOut = onSignOutAction,
                onOpenCategories = { subScreen = PosSubScreen.CATEGORIES },
                onOpenSettings = { subScreen = PosSubScreen.SETTINGS },
                modifier = Modifier
                  .fillMaxHeight()
                  .widthIn(max = 640.dp),
              )
            }
          }
        } else {
          Column(modifier = Modifier.fillMaxSize()) {
            PosScreenSwitch(
              selectedTab = selectedTab,
              viewModel = viewModel,
              categoriesState = categoriesState,
              productsState = productsState,
              ordersState = ordersState,
              cartQuantities = cartQuantities,
              selectedPaymentMethod = selectedPaymentMethod,
              terminalPreferences = terminalPreferences,
              isProcessing = isProcessing,
              salesPeriod = salesPeriod,
              salesSummary = salesSummary,
              scannerReadyMsg = scannerReadyMsg,
              receiptPrintedMsg = receiptPrintedMsg,
              shiftExportedMsg = shiftExportedMsg,
              isGuest = isGuest,
              onUpgradeToGoogle = onUpgradeToGoogle,
              onSignOut = onSignOutAction,
              onOpenCategories = { subScreen = PosSubScreen.CATEGORIES },
              onOpenSettings = { subScreen = PosSubScreen.SETTINGS },
              modifier = Modifier.weight(1f),
            )
            PosBottomNavigation(
              selectedTab = selectedTab,
              onSelectTab = { selectedTab = it },
            )
          }
        }
      }
    }

    FloatingPillToast(
      message = toastMessage,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 64.dp),
    )
  }
}

@Composable
private fun PosScreenSwitch(
  selectedTab: PosTab,
  viewModel: PosViewModel,
  categoriesState: UiState<List<Category>>,
  productsState: UiState<List<Product>>,
  ordersState: UiState<List<Order>>,
  cartQuantities: Map<String, Int>,
  selectedPaymentMethod: PaymentMethod,
  terminalPreferences: TerminalPreferences,
  isProcessing: Boolean,
  salesPeriod: SalesPeriod,
  salesSummary: SalesSummaryUi,
  scannerReadyMsg: String,
  receiptPrintedMsg: String,
  shiftExportedMsg: String,
  isGuest: Boolean,
  onUpgradeToGoogle: () -> Unit,
  onSignOut: () -> Unit,
  onOpenCategories: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  when (selectedTab) {
    PosTab.REGISTER -> RegisterScreen(
      productsState = productsState,
      categoriesState = categoriesState,
      cartQuantities = cartQuantities,
      selectedPaymentMethod = selectedPaymentMethod,
      taxRatePercent = terminalPreferences.taxRatePercent,
      isProcessing = isProcessing,
      onIncrementCart = viewModel::incrementCart,
      onDecrementCart = viewModel::decrementCart,
      onClearCart = viewModel::clearCart,
      onSelectPaymentMethod = viewModel::selectPaymentMethod,
      onCompleteSale = viewModel::completeSale,
      onScannedSku = { sku -> viewModel.addScannedSkuToCart(sku) },
      onScannerReadyToast = { viewModel.showToast(scannerReadyMsg) },
      onOpenSettings = onOpenSettings,
      modifier = modifier,
    )
    PosTab.ORDERS -> OrdersScreen(
      ordersState = ordersState,
      isProcessing = isProcessing,
      onUpdateOrderStatus = viewModel::updateOrderStatus,
      onPrintReceipt = { viewModel.showToast(receiptPrintedMsg) },
      onSignOut = onSignOut,
      onOpenSettings = onOpenSettings,
      isGuest = isGuest,
      onUpgradeToGoogle = onUpgradeToGoogle,
      modifier = modifier,
    )
    PosTab.CATALOG -> CatalogScreen(
      productsState = productsState,
      categoriesState = categoriesState,
      lowStockThreshold = terminalPreferences.lowStockThreshold,
      isProcessing = isProcessing,
      onCreateProduct = viewModel::saveNewProduct,
      onUpdateProduct = viewModel::updateProduct,
      onScannedSkuToCatalogFilter = viewModel::onCatalogSkuScanned,
      onScannerReadyToast = { viewModel.showToast(scannerReadyMsg) },
      onOpenCategories = onOpenCategories,
      onOpenSettings = onOpenSettings,
      modifier = modifier,
    )
    PosTab.SALES -> SalesScreen(
      selectedPeriod = salesPeriod,
      summary = salesSummary,
      onSelectPeriod = viewModel::selectSalesPeriod,
      onCloseShift = { viewModel.showToast(shiftExportedMsg) },
      onOpenSettings = onOpenSettings,
      modifier = modifier,
    )
  }
}
