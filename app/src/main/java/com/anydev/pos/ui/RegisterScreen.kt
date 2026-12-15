package com.anydev.pos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anydev.pos.R
import com.anydev.pos.data.Category
import com.anydev.pos.data.PaymentMethod
import com.anydev.pos.data.Product
import com.anydev.pos.data.ProductCategory
import com.anydev.pos.data.UiState
import com.anydev.pos.data.formatCents
import com.anydev.pos.ui.components.BarcodeQuickScanDialog
import com.anydev.pos.ui.components.PosSearchBar
import com.anydev.pos.ui.components.PosUnderlineTabs
import com.anydev.pos.ui.components.ProductThumbnail
import com.anydev.pos.ui.components.SettingsHeaderIconButton
import com.anydev.pos.ui.theme.MonoHeadline
import com.anydev.pos.ui.theme.MonoMedium
import com.anydev.pos.ui.theme.MonoSmall
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
  productsState: UiState<List<Product>>,
  categoriesState: UiState<List<Category>>,
  cartQuantities: Map<String, Int>,
  selectedPaymentMethod: PaymentMethod,
  taxRatePercent: Double,
  isProcessing: Boolean,
  onIncrementCart: (String) -> Unit,
  onDecrementCart: (String) -> Unit,
  onClearCart: () -> Unit,
  onSelectPaymentMethod: (PaymentMethod) -> Unit,
  onCompleteSale: (onDone: () -> Unit) -> Unit,
  onScannedSku: (String) -> Unit,
  onScannerReadyToast: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  val allTabLabel = stringResource(R.string.filter_all)
  var selectedCategoryTab by remember { mutableStateOf<String?>(null) }
  var showPaymentSheet by remember { mutableStateOf(false) }
  var showScannerDialog by remember { mutableStateOf(false) }

  val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
  val visibleCategoryNames = remember(categories) {
    if (categories.isNotEmpty()) {
      categories.filter { it.shownInPos }.sortedBy { it.sortOrder }.map { it.name }
    } else {
      ProductCategory.entries.map { it.label }
    }
  }

  LaunchedEffect(visibleCategoryNames) {
    val active = selectedCategoryTab
    if (active != null && visibleCategoryNames.none { it.equals(active, ignoreCase = true) }) {
      selectedCategoryTab = null
    }
  }

  val tabItems = remember(visibleCategoryNames) {
    listOf<String?>(null) + visibleCategoryNames
  }

  val products = (productsState as? UiState.Success)?.data.orEmpty()
  val filteredProducts = remember(products, searchQuery, selectedCategoryTab) {
    val q = searchQuery.trim().lowercase()
    products.filter { product ->
      val matchesQuery = q.isEmpty() ||
        product.name.lowercase().contains(q) ||
        product.sku.lowercase().contains(q)
      val activeCat = selectedCategoryTab
      val matchesFilter = activeCat == null || product.category.trim().equals(activeCat.trim(), ignoreCase = true)
      matchesQuery && matchesFilter
    }
  }

  val totalQty = remember(products, cartQuantities) {
    products.sumOf { cartQuantities[it.id] ?: 0 }
  }
  val subtotalCents = remember(products, cartQuantities) {
    products.sumOf { (cartQuantities[it.id] ?: 0).toLong() * it.priceCents }
  }
  val taxCents = remember(subtotalCents, taxRatePercent) {
    (subtotalCents * (taxRatePercent.coerceIn(0.0, 50.0) / 100.0)).roundToLong()
  }
  val totalCents = subtotalCents + taxCents
  val formattedSubtotal = remember(subtotalCents) { formatCents(subtotalCents) }
  val formattedTax = remember(taxCents) { formatCents(taxCents) }
  val formattedTotal = remember(totalCents) { formatCents(totalCents) }
  val formattedTaxPct = remember(taxRatePercent) {
    String.format(Locale.US, "%.1f", taxRatePercent)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface),
  ) {
    // Minimal Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.register_title),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SettingsHeaderIconButton(onClick = onOpenSettings)
        IconButton(
          onClick = {
            onScannerReadyToast()
            showScannerDialog = true
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("register_scan_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.QrCodeScanner,
            contentDescription = stringResource(R.string.cd_scan_barcode),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClearCart)
            .testTag("register_clear_button"),
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.register_clear),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Search & Category Tabs
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      PosSearchBar(
        query = searchQuery,
        onQueryChange = { searchQuery = it },
        placeholder = stringResource(R.string.register_search_placeholder),
        testTag = "register_search_input",
      )

      PosUnderlineTabs(
        items = tabItems,
        selectedItem = selectedCategoryTab,
        labelProvider = { it ?: allTabLabel },
        onItemSelected = { selectedCategoryTab = it },
      )
    }

    // Quick-Add Product List
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (productsState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
              strokeWidth = 2.dp,
            )
          }
        }
        is UiState.Error -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(20.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = productsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }
        is UiState.Success -> {
          if (filteredProducts.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = stringResource(R.string.catalog_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.catalog_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            ) {
              itemsIndexed(filteredProducts, key = { _, item -> item.id }) { index, product ->
                val qty = cartQuantities[product.id] ?: 0
                RegisterProductRow(
                  product = product,
                  qty = qty,
                  onIncrement = { onIncrementCart(product.id) },
                  onDecrement = { onDecrementCart(product.id) },
                )
                if (index < filteredProducts.lastIndex) {
                  HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Sticky Cart & Charge Bar
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface),
    ) {
      HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = if (totalQty == 1) stringResource(R.string.register_single_item)
            else stringResource(R.string.register_multi_items, totalQty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = formattedTotal,
            style = MonoHeadline,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        val chargeEnabled = totalQty > 0 && !isProcessing
        Button(
          onClick = { showPaymentSheet = true },
          enabled = chargeEnabled,
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          contentPadding = PaddingValues(horizontal = 24.dp),
          modifier = Modifier
            .height(44.dp)
            .alpha(if (totalQty > 0) 1f else 0.4f)
            .testTag("register_charge_button"),
        ) {
          Text(
            text = stringResource(R.string.register_charge_format, formattedTotal),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }

  if (showPaymentSheet) {
    ModalBottomSheet(
      onDismissRequest = { showPaymentSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
      dragHandle = null,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Column {
            Text(
              text = stringResource(R.string.take_payment_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.total_due_format, formattedTotal),
              style = MonoMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { showPaymentSheet = false },
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.cd_close),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.register_subtotal_label),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formattedSubtotal,
              style = MonoSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.register_tax_label_format, formattedTaxPct),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formattedTax,
              style = MonoSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.register_total_label),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = formattedTotal,
              style = MonoMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PaymentMethod.entries.forEach { method ->
            val selected = method == selectedPaymentMethod
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSelectPaymentMethod(method) }
                .testTag("payment_method_${method.name.lowercase()}"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = method.label,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        Button(
          onClick = {
            onCompleteSale {
              showPaymentSheet = false
            }
          },
          enabled = !isProcessing,
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("complete_sale_button"),
        ) {
          if (isProcessing) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
            )
          } else {
            Text(
              text = stringResource(R.string.complete_sale),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }

  if (showScannerDialog) {
    BarcodeQuickScanDialog(
      products = products,
      onDismiss = { showScannerDialog = false },
      onSkuSubmitted = onScannedSku,
    )
  }
}

@Composable
private fun RegisterProductRow(
  product: Product,
  qty: Int,
  onIncrement: () -> Unit,
  onDecrement: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ProductThumbnail(
        imageUrl = product.imageUrl,
        contentDescription = product.name,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = product.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = formatCents(product.priceCents),
          style = MonoMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (qty > 0) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onDecrement)
            .testTag("qty_dec_${product.sku}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "−",
            style = MonoMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = qty.toString(),
          style = MonoMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          modifier = Modifier.width(24.dp),
        )
      }

      val incBg = if (qty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
      val incFg = if (qty > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(incBg)
          .clickable(onClick = onIncrement)
          .testTag("qty_inc_${product.sku}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "+",
          style = MonoMedium,
          color = incFg,
        )
      }
    }
  }
}
