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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anydev.pos.R
import com.anydev.pos.data.Category
import com.anydev.pos.data.Product
import com.anydev.pos.data.ProductCategory
import com.anydev.pos.data.UiState
import com.anydev.pos.data.formatCents
import com.anydev.pos.ui.components.BarcodeQuickScanDialog
import com.anydev.pos.ui.components.PosSearchBar
import com.anydev.pos.ui.components.PosUnderlineTabs
import com.anydev.pos.ui.components.ProductThumbnail
import com.anydev.pos.ui.components.SettingsHeaderIconButton
import com.anydev.pos.ui.theme.LocalTillCraftSemanticColors
import com.anydev.pos.ui.theme.MonoMedium
import com.anydev.pos.ui.theme.MonoSmall
import java.util.Locale
import kotlin.math.roundToLong

private sealed interface CatalogFilterTab {
  data object All : CatalogFilterTab
  data class CategoryTab(val name: String) : CatalogFilterTab
  data object Low : CatalogFilterTab
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
  productsState: UiState<List<Product>>,
  categoriesState: UiState<List<Category>>,
  lowStockThreshold: Int,
  isProcessing: Boolean,
  onCreateProduct: (
    name: String,
    sku: String,
    categoryName: String,
    priceCents: Long,
    stock: Long,
    onDone: () -> Unit,
  ) -> Unit,
  onUpdateProduct: (
    productId: String,
    priceCents: Long,
    stock: Long,
    onDone: () -> Unit,
  ) -> Unit,
  onScannedSkuToCatalogFilter: (String) -> Unit,
  onScannerReadyToast: () -> Unit,
  onOpenCategories: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var activeFilter by remember { mutableStateOf<CatalogFilterTab>(CatalogFilterTab.All) }
  var showSheet by remember { mutableStateOf(false) }
  var editingProduct by remember { mutableStateOf<Product?>(null) }
  var showScannerDialog by remember { mutableStateOf(false) }

  val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
  val allCategoryNames = remember(categories) {
    if (categories.isNotEmpty()) {
      categories.sortedBy { it.sortOrder }.map { it.name }
    } else {
      ProductCategory.entries.map { it.label }
    }
  }
  val visibleCategoryNames = remember(categories) {
    if (categories.isNotEmpty()) {
      categories.filter { it.shownInPos }.sortedBy { it.sortOrder }.map { it.name }
    } else {
      ProductCategory.entries.map { it.label }
    }
  }
  val filterTabs = remember(visibleCategoryNames) {
    buildList {
      add(CatalogFilterTab.All)
      visibleCategoryNames.forEach { add(CatalogFilterTab.CategoryTab(it)) }
      add(CatalogFilterTab.Low)
    }
  }

  LaunchedEffect(filterTabs) {
    val current = activeFilter
    if (current is CatalogFilterTab.CategoryTab &&
      filterTabs.none { it is CatalogFilterTab.CategoryTab && it.name.equals(current.name, ignoreCase = true) }
    ) {
      activeFilter = CatalogFilterTab.All
    }
  }

  val products = (productsState as? UiState.Success)?.data.orEmpty()
  val thresholdLong = lowStockThreshold.toLong()
  val lowOrOutCount = remember(products, thresholdLong) {
    products.count { it.stock <= thresholdLong }
  }

  val filteredProducts = remember(products, searchQuery, activeFilter, thresholdLong) {
    val q = searchQuery.trim().lowercase()
    products.filter { product ->
      val matchesQuery = q.isEmpty() ||
        product.name.lowercase().contains(q) ||
        product.sku.lowercase().contains(q)
      val matchesFilter = when (val tab = activeFilter) {
        CatalogFilterTab.All -> true
        is CatalogFilterTab.CategoryTab -> product.category.trim().equals(tab.name.trim(), ignoreCase = true)
        CatalogFilterTab.Low -> product.stock <= thresholdLong
      }
      matchesQuery && matchesFilter
    }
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
        text = stringResource(R.string.catalog_title),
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
            .testTag("catalog_scan_button"),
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
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable {
              editingProduct = null
              showSheet = true
            }
            .testTag("catalog_new_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.catalog_new),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }
      }
    }

    // Search + Underline Tabs + Quiet Summary
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      PosSearchBar(
        query = searchQuery,
        onQueryChange = { searchQuery = it },
        placeholder = stringResource(R.string.catalog_search_placeholder),
        showClearAction = true,
        testTag = "catalog_search_input",
      )

      Spacer(modifier = Modifier.height(4.dp))

      PosUnderlineTabs(
        items = filterTabs,
        selectedItem = activeFilter,
        labelProvider = { tab ->
          when (tab) {
            CatalogFilterTab.All -> stringResource(R.string.filter_all)
            is CatalogFilterTab.CategoryTab -> tab.name
            CatalogFilterTab.Low -> stringResource(R.string.filter_low)
          }
        },
        onItemSelected = { activeFilter = it },
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = if (filteredProducts.size == 1) stringResource(R.string.catalog_single_count)
            else stringResource(R.string.catalog_multi_count, filteredProducts.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "·",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(R.string.catalog_low_or_out_format, lowOrOutCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .clickable { activeFilter = CatalogFilterTab.Low }
              .padding(horizontal = 4.dp, vertical = 4.dp)
              .testTag("catalog_low_filter_link"),
          )
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpenCategories)
            .testTag("catalog_manage_categories_button"),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.height(32.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.catalog_manage_categories),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Product Catalog List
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
              Spacer(modifier = Modifier.height(12.dp))
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    searchQuery = ""
                    activeFilter = CatalogFilterTab.All
                  },
              ) {
                Text(
                  text = stringResource(R.string.catalog_reset_filters),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            ) {
              itemsIndexed(filteredProducts, key = { _, item -> item.id }) { index, product ->
                CatalogProductRow(
                  product = product,
                  lowStockThreshold = lowStockThreshold,
                  onClick = {
                    editingProduct = product
                    showSheet = true
                  },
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
  }

  if (showSheet) {
    val currentProduct = editingProduct
    val isNew = currentProduct == null
    var itemName by remember(currentProduct) { mutableStateOf(currentProduct?.name ?: "") }
    var itemSku by remember(currentProduct) { mutableStateOf(currentProduct?.sku ?: "TC-ACC-099") }
    var itemCategoryName by remember(currentProduct, allCategoryNames) {
      mutableStateOf(
        currentProduct?.category
          ?: allCategoryNames.firstOrNull()
          ?: ProductCategory.ACCESSORIES.label
      )
    }
    var priceText by remember(currentProduct) {
      mutableStateOf(
        if (currentProduct != null) {
          String.format(Locale.US, "%.2f", currentProduct.priceCents / 100.0)
        } else {
          "18.00"
        }
      )
    }
    var currentStock by remember(currentProduct) {
      mutableLongStateOf(currentProduct?.stock ?: 10L)
    }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isNew) stringResource(R.string.catalog_new_item) else currentProduct.name,
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = if (isNew) stringResource(R.string.catalog_add_to_catalog)
              else "${currentProduct.sku} · ${currentProduct.category}",
              style = MonoSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { showSheet = false },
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

        if (isNew) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = stringResource(R.string.field_item_name),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedTextField(
                value = itemName,
                onValueChange = { itemName = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.placeholder_item_name)) },
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("input_item_name"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.field_sku),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                  value = itemSku,
                  onValueChange = { itemSku = it },
                  singleLine = true,
                  textStyle = MonoSmall,
                  shape = RoundedCornerShape(8.dp),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_item_sku"),
                )
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.field_category),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(56.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .clickable { categoryMenuExpanded = true },
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = itemCategoryName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  DropdownMenu(
                    expanded = categoryMenuExpanded,
                    onDismissRequest = { categoryMenuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                  ) {
                    allCategoryNames.forEach { catName ->
                      DropdownMenuItem(
                        text = { Text(catName, style = MaterialTheme.typography.bodyMedium) },
                        onClick = {
                          itemCategoryName = catName
                          categoryMenuExpanded = false
                        },
                      )
                    }
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = stringResource(R.string.field_price),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = priceText,
              onValueChange = { priceText = it },
              singleLine = true,
              textStyle = MonoMedium,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              shape = RoundedCornerShape(8.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("input_item_price"),
            )
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = stringResource(R.string.field_stock),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { if (currentStock > 0L) currentStock -= 1L }
                    .testTag("stock_dec_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "−",
                    style = MonoMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = currentStock.toString(),
                  style = MonoMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { currentStock += 1L }
                    .testTag("stock_inc_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "+",
                    style = MonoMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { showSheet = false },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Button(
            onClick = {
              val parsedDollars = priceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
              val priceCents = (parsedDollars * 100.0).roundToLong()
              if (currentProduct == null) {
                val finalName = itemName.trim().ifEmpty { "Ceramic Pour-Over" }
                val finalSku = itemSku.trim().ifEmpty { "TC-ACC-099" }.uppercase()
                onCreateProduct(finalName, finalSku, itemCategoryName, priceCents, currentStock) {
                  showSheet = false
                }
              } else {
                onUpdateProduct(currentProduct.id, priceCents, currentStock) {
                  showSheet = false
                }
              }
            },
            enabled = !isProcessing,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .testTag("sheet_save_button"),
          ) {
            Text(
              text = stringResource(R.string.action_save),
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
      onSkuSubmitted = { sku ->
        searchQuery = sku
        activeFilter = CatalogFilterTab.All
        onScannedSkuToCatalogFilter(sku)
      },
    )
  }
}

@Composable
private fun CatalogProductRow(
  product: Product,
  lowStockThreshold: Int,
  onClick: () -> Unit,
) {
  val semantic = LocalTillCraftSemanticColors.current
  val thresholdLong = lowStockThreshold.toLong()
  val (badgeText, badgeColor) = when {
    product.stock <= 0L -> stringResource(R.string.status_out) to MaterialTheme.colorScheme.error
    product.stock <= thresholdLong -> stringResource(R.string.status_low_format, product.stock) to semantic.warning
    else -> stringResource(R.string.status_left_format, product.stock) to semantic.success
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 14.dp)
      .testTag("catalog_row_${product.sku}"),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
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
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${product.sku} · ${product.category}",
          style = MonoSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = formatCents(product.priceCents),
        style = MonoMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(badgeColor),
        )
        Text(
          text = badgeText,
          style = MaterialTheme.typography.bodySmall,
          color = badgeColor,
        )
      }
    }
  }
}
