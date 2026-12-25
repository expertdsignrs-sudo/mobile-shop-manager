package com.mobileshop.manager.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.ui.components.GlassBackdrop
import com.mobileshop.manager.ui.components.LocalBarClearance
import com.mobileshop.manager.ui.components.backdropSource
import com.mobileshop.manager.ui.components.rememberBackdropState
import com.mobileshop.manager.ui.components.GlassBottomBar
import com.mobileshop.manager.ui.components.GlassNavItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.security.BackupPrefs
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.ui.screens.AccountsScreen
import com.mobileshop.manager.ui.screens.DashboardScreen
import com.mobileshop.manager.ui.screens.DayCloseScreen
import com.mobileshop.manager.ui.screens.ProfitScreen
import com.mobileshop.manager.ui.screens.PartnersScreen
import com.mobileshop.manager.ui.screens.ExportScreen
import com.mobileshop.manager.ui.viewmodel.PartnersViewModel
import com.mobileshop.manager.ui.viewmodel.ShopProfileViewModel
import com.mobileshop.manager.ui.screens.InstallmentDetailScreen
import com.mobileshop.manager.ui.screens.InstallmentFormScreen
import com.mobileshop.manager.ui.screens.InstallmentsScreen
import com.mobileshop.manager.ui.screens.InventoryScreen
import com.mobileshop.manager.ui.screens.ProductFormScreen
import com.mobileshop.manager.ui.screens.PurchaseFormScreen
import com.mobileshop.manager.ui.screens.PurchasesScreen
import com.mobileshop.manager.ui.screens.ReportsScreen
import com.mobileshop.manager.ui.screens.SaleFormScreen
import com.mobileshop.manager.ui.screens.SalesScreen
import com.mobileshop.manager.ui.screens.SettingsScreen
import com.mobileshop.manager.ui.viewmodel.AccountsViewModel
import com.mobileshop.manager.ui.viewmodel.DashboardViewModel
import com.mobileshop.manager.ui.viewmodel.ProfitViewModel
import com.mobileshop.manager.ui.viewmodel.InstallmentDetailViewModel
import com.mobileshop.manager.ui.viewmodel.InstallmentFormViewModel
import com.mobileshop.manager.ui.viewmodel.InstallmentsViewModel
import com.mobileshop.manager.ui.viewmodel.InventoryViewModel
import com.mobileshop.manager.ui.viewmodel.ProductFormViewModel
import com.mobileshop.manager.ui.viewmodel.PurchaseFormViewModel
import com.mobileshop.manager.ui.viewmodel.PurchasesViewModel
import com.mobileshop.manager.ui.viewmodel.ReportsViewModel
import com.mobileshop.manager.ui.viewmodel.SaleFormViewModel
import com.mobileshop.manager.ui.viewmodel.SalesViewModel
import com.mobileshop.manager.ui.viewmodel.SettingsViewModel
import com.mobileshop.manager.ui.viewmodel.ShopViewModelFactory

object Routes {
    const val DASHBOARD = "dashboard"
    const val INVENTORY = "inventory"
    const val SALES = "sales"
    const val PURCHASES = "purchases"
    const val REPORTS = "reports"
    const val PRODUCT_FORM = "product_form?productId={productId}"
    const val SALE_FORM = "sale_form?productId={productId}"
    const val SETTINGS = "settings"
    const val ACCOUNTS = "accounts"
    const val DAY_CLOSE = "day_close"
    const val PROFIT = "profit"
    const val PARTNERS = "partners"
    const val EXPORT = "export"
    const val VERSION = "version"
    const val PURCHASE_FORM = "purchase_form"
    const val INSTALLMENTS = "installments"
    const val INSTALLMENT_FORM = "installment_form"
    const val INSTALLMENT_DETAIL = "installment/{planId}"

    fun productForm(id: Long = 0L) = "product_form?productId=$id"
    fun saleForm(productId: Long = 0L) = "sale_form?productId=$productId"
    fun installmentDetail(planId: Long) = "installment/$planId"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.DASHBOARD, "Home", Icons.Filled.Home),
    TopLevel(Routes.INVENTORY, "Stock", Icons.Filled.Phone),
    TopLevel(Routes.SALES, "Sales", Icons.Filled.ShoppingCart),
    TopLevel(Routes.PURCHASES, "Purchases", Icons.Filled.AddCircle),
    TopLevel(Routes.REPORTS, "Reports", Icons.AutoMirrored.Filled.List)
)

@Composable
fun AppNav(repo: ShopRepository, lock: LockController, backupPrefs: BackupPrefs, updates: com.mobileshop.manager.update.UpdateController, account: com.mobileshop.manager.account.AccountController) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = topLevel.any { it.route == route }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val factory = ShopViewModelFactory(repo, backupPrefs = backupPrefs, safetyDir = java.io.File(appContext.filesDir, "safety"))

    val backdrop = rememberBackdropState()
    val navInset = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize()) {
    GlassBackdrop(Modifier.fillMaxSize().backdropSource(backdrop)) {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        val bottom = if (showBar) 0.dp else padding.calculateBottomPadding()
        val clearance = if (showBar) 88.dp + navInset else 0.dp
        androidx.compose.runtime.CompositionLocalProvider(LocalBarClearance provides clearance) {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(top = padding.calculateTopPadding(), bottom = bottom).consumeWindowInsets(padding).imePadding()
        ) {
        if (account.readOnly) com.mobileshop.manager.ui.screens.ReadOnlyBanner(onSignIn = { account.requestSignIn() })
        NavHost(
            navController = nav,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.weight(1f),
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) }
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    viewModel<DashboardViewModel>(factory = factory),
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onInstallments = { nav.navigate(Routes.INSTALLMENTS) },
                    onDayClose = { nav.navigate(Routes.DAY_CLOSE) },
                    onProfit = { nav.navigate(Routes.PROFIT) }
                )
            }
            composable(Routes.INVENTORY) {
                InventoryScreen(
                    viewModel<InventoryViewModel>(factory = factory),
                    onAdd = { nav.navigate(Routes.productForm()) },
                    onEdit = { id -> nav.navigate(Routes.productForm(id)) },
                    onSell = { id -> nav.navigate(Routes.saleForm(id)) }
                )
            }
            composable(Routes.SALES) {
                SalesScreen(viewModel<SalesViewModel>(factory = factory), onNewSale = { nav.navigate(Routes.saleForm()) })
            }
            composable(Routes.PURCHASES) {
                PurchasesScreen(viewModel<PurchasesViewModel>(factory = factory), onNewPurchase = { nav.navigate(Routes.PURCHASE_FORM) })
            }
            composable(Routes.REPORTS) {
                ReportsScreen(viewModel<ReportsViewModel>(factory = factory))
            }
            composable(
                Routes.PRODUCT_FORM,
                arguments = listOf(navArgument("productId") { type = NavType.LongType; defaultValue = 0L })
            ) { entry ->
                val id = entry.arguments?.getLong("productId") ?: 0L
                val vm = viewModel<ProductFormViewModel>(factory = ShopViewModelFactory(repo, id))
                ProductFormScreen(
                    vm, onBack = { nav.popBackStack() },
                    onSell = { pid ->
                        nav.navigate(Routes.saleForm(pid)) { popUpTo(Routes.PRODUCT_FORM) { inclusive = true } }
                    }
                )
            }
            composable(
                Routes.SALE_FORM,
                arguments = listOf(navArgument("productId") { type = NavType.LongType; defaultValue = 0L })
            ) { entry ->
                val id = entry.arguments?.getLong("productId") ?: 0L
                val vm = viewModel<SaleFormViewModel>(factory = ShopViewModelFactory(repo, id))
                SaleFormScreen(vm, onBack = { nav.popBackStack() })
            }
            composable(Routes.INSTALLMENTS) {
                InstallmentsScreen(
                    viewModel<InstallmentsViewModel>(factory = factory),
                    onNew = { nav.navigate(Routes.INSTALLMENT_FORM) },
                    onOpen = { id -> nav.navigate(Routes.installmentDetail(id)) },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.INSTALLMENT_FORM) {
                InstallmentFormScreen(
                    viewModel<InstallmentFormViewModel>(factory = factory),
                    onSaved = { _ ->
                        nav.popBackStack()
                    },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(
                Routes.INSTALLMENT_DETAIL,
                arguments = listOf(navArgument("planId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("planId") ?: 0L
                InstallmentDetailScreen(
                    viewModel<InstallmentDetailViewModel>(factory = ShopViewModelFactory(repo, id)),
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.PROFIT) {
                ProfitScreen(viewModel<ProfitViewModel>(factory = factory), onBack = { nav.popBackStack() })
            }
            composable(Routes.DAY_CLOSE) {
                DayCloseScreen(viewModel<AccountsViewModel>(factory = factory), onBack = { nav.popBackStack() })
            }
            composable(Routes.ACCOUNTS) {
                val shopVm = viewModel<ShopProfileViewModel>(factory = factory)
                val shopProfile by shopVm.profile.collectAsState()
                AccountsScreen(viewModel<AccountsViewModel>(factory = factory), shopName = shopProfile?.name.orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel<SettingsViewModel>(factory = factory), lock,
                    shop = viewModel<ShopProfileViewModel>(factory = factory),
                    account = account,
                    onPartners = { nav.navigate(Routes.PARTNERS) },
                    onExport = { nav.navigate(Routes.EXPORT) },
                    onVersion = { nav.navigate(Routes.VERSION) },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.VERSION) {
                com.mobileshop.manager.ui.screens.VersionScreen(updates, onBack = { nav.popBackStack() })
            }
            composable(Routes.EXPORT) {
                ExportScreen(repo, onBack = { nav.popBackStack() })
            }
            composable(Routes.PARTNERS) {
                PartnersScreen(viewModel<PartnersViewModel>(factory = factory), onBack = { nav.popBackStack() })
            }
            composable(Routes.PURCHASE_FORM) {
                PurchaseFormScreen(viewModel<PurchaseFormViewModel>(factory = factory), onBack = { nav.popBackStack() })
            }
        }
        }
        }
    }
    }
    if (showBar) {
        GlassBottomBar(
            items = topLevel.map { GlassNavItem(it.route, it.label, it.icon) },
            selectedRoute = route,
            onSelect = { goTop(nav, it) },
            modifier = Modifier.align(Alignment.BottomCenter),
            backdrop = backdrop
        )
    }
    }
}

private fun goTop(nav: NavHostController, route: String) {
    nav.navigate(route) {
        popUpTo(Routes.DASHBOARD) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
