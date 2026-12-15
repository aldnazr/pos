package com.anydev.pos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anydev.pos.R
import com.anydev.pos.data.Category
import com.anydev.pos.data.Product
import com.anydev.pos.data.UiState
import com.anydev.pos.ui.theme.MonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementScreen(
  categoriesState: UiState<List<Category>>,
  productsState: UiState<List<Product>>,
  isProcessing: Boolean,
  onCreateCategory: (name: String, shownInPos: Boolean, onDone: () -> Unit) -> Unit,
  onUpdateCategory: (category: Category, newName: String, shownInPos: Boolean, onDone: () -> Unit) -> Unit,
  onDeleteCategory: (categoryId: String, onDone: () -> Unit) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var showSheet by remember { mutableStateOf(false) }
  var editingCategory by remember { mutableStateOf<Category?>(null) }

  val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
  val products = (productsState as? UiState.Success)?.data.orEmpty()
  val itemCountsByCategory = remember(products) {
    products.groupingBy { it.category.trim().lowercase() }.eachCount()
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    // Contextual Header
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .size(48.dp)
              .testTag("categories_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
              contentDescription = stringResource(R.string.cd_back_to_catalog),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(20.dp),
            )
          }
          Text(
            text = stringResource(R.string.categories_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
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
              editingCategory = null
              showSheet = true
            }
            .testTag("categories_add_button"),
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
              text = stringResource(R.string.categories_add),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }
      }
      HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }

    // Count + Hint Row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (categories.size == 1) stringResource(R.string.categories_single_count)
        else stringResource(R.string.categories_multi_count, categories.size),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = stringResource(R.string.categories_tap_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Dynamic Category List
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (categoriesState) {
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
              text = categoriesState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }
        is UiState.Success -> {
          if (categories.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = stringResource(R.string.categories_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.categories_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(bottom = 24.dp),
            ) {
              item {
                HorizontalDivider(
                  thickness = 1.dp,
                  color = MaterialTheme.colorScheme.outlineVariant,
                  modifier = Modifier.padding(horizontal = 20.dp),
                )
              }
              itemsIndexed(categories, key = { _, item -> item.id }) { _, category ->
                val count = itemCountsByCategory[category.name.trim().lowercase()] ?: 0
                val itemCountLabel = if (count == 1) {
                  stringResource(R.string.categories_single_item)
                } else {
                  stringResource(R.string.categories_multi_items, count)
                }
                val visLabel = if (category.shownInPos) {
                  stringResource(R.string.categories_shown_in_pos)
                } else {
                  stringResource(R.string.categories_hidden)
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      editingCategory = category
                      showSheet = true
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("category_row_${category.name}"),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = category.name,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = "$itemCountLabel · $visLabel",
                      style = MonoSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
                HorizontalDivider(
                  thickness = 1.dp,
                  color = MaterialTheme.colorScheme.outlineVariant,
                  modifier = Modifier.padding(horizontal = 20.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showSheet) {
    val activeCategory = editingCategory
    val isEditing = activeCategory != null
    var categoryName by remember(activeCategory) { mutableStateOf(activeCategory?.name ?: "") }
    var shownInPos by remember(activeCategory) { mutableStateOf(activeCategory?.shownInPos ?: true) }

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
              text = if (isEditing) stringResource(R.string.category_sheet_edit_title)
              else stringResource(R.string.category_sheet_new_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.category_sheet_subtitle),
              style = MaterialTheme.typography.bodySmall,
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

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.category_field_name),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = categoryName,
            onValueChange = { categoryName = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.category_placeholder_name)) },
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("input_category_name"),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.category_show_in_pos),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Switch(
            checked = shownInPos,
            onCheckedChange = { shownInPos = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
              checkedTrackColor = MaterialTheme.colorScheme.primary,
              uncheckedThumbColor = MaterialTheme.colorScheme.surface,
              uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              uncheckedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = Modifier.testTag("switch_category_shown"),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (activeCategory != null) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !isProcessing) {
                  onDeleteCategory(activeCategory.id) {
                    showSheet = false
                  }
                }
                .testTag("category_delete_button"),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = stringResource(R.string.action_delete),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }

          Button(
            onClick = {
              if (activeCategory == null) {
                onCreateCategory(categoryName, shownInPos) {
                  showSheet = false
                }
              } else {
                onUpdateCategory(activeCategory, categoryName, shownInPos) {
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
              .testTag("category_save_button"),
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
}
