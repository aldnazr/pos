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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anydev.pos.R
import com.anydev.pos.data.Order
import com.anydev.pos.data.OrderStatus
import com.anydev.pos.data.UiState
import com.anydev.pos.data.formatCents
import com.anydev.pos.ui.components.PosSearchBar
import com.anydev.pos.ui.components.PosUnderlineTabs
import com.anydev.pos.ui.components.SettingsHeaderIconButton
import com.anydev.pos.ui.theme.LocalTillCraftSemanticColors
import com.anydev.pos.ui.theme.MonoHeadline
import com.anydev.pos.ui.theme.MonoMedium

private enum class OrderFilter(val label: String) {
  ALL("All"),
  PAID("Paid"),
  OPEN("Open"),
  REFUNDED("Refunded"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
  ordersState: UiState<List<Order>>,
  isProcessing: Boolean,
  onUpdateOrderStatus: (orderId: String, status: OrderStatus, onDone: () -> Unit) -> Unit,
  onPrintReceipt: () -> Unit,
  onSignOut: () -> Unit,
  onOpenSettings: () -> Unit,
  isGuest: Boolean = false,
  onUpgradeToGoogle: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var activeFilter by remember { mutableStateOf(OrderFilter.ALL) }
  var selectedOrder by remember { mutableStateOf<Order?>(null) }
  var showGuestSignOutConfirm by remember { mutableStateOf(false) }

  val orders = (ordersState as? UiState.Success)?.data.orEmpty()
  val filteredOrders = remember(orders, searchQuery, activeFilter) {
    val q = searchQuery.trim().lowercase()
    orders.filter { order ->
      val matchesQuery = q.isEmpty() ||
        order.orderNumber.lowercase().contains(q) ||
        order.paymentMethod.lowercase().contains(q) ||
        order.itemsSummary.lowercase().contains(q)
      val status = OrderStatus.fromRaw(order.status)
      val matchesFilter = when (activeFilter) {
        OrderFilter.ALL -> true
        OrderFilter.PAID -> status == OrderStatus.PAID
        OrderFilter.OPEN -> status == OrderStatus.OPEN
        OrderFilter.REFUNDED -> status == OrderStatus.REFUNDED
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
        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.orders_title),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isGuest) {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.testTag("guest_badge"),
          ) {
            Text(
              text = stringResource(R.string.guest_badge),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          TextButton(
            onClick = onUpgradeToGoogle,
            enabled = !isProcessing,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.testTag("guest_upgrade_button"),
          ) {
            Text(
              text = stringResource(R.string.guest_upgrade_button),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        } else {
          Text(
            text = stringResource(R.string.shift_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        SettingsHeaderIconButton(onClick = onOpenSettings)
        IconButton(
          onClick = {
            if (isGuest) showGuestSignOutConfirm = true else onSignOut()
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("orders_sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.Logout,
            contentDescription = stringResource(R.string.cd_sign_out),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // Search + Status Tabs + Summary
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      PosSearchBar(
        query = searchQuery,
        onQueryChange = { searchQuery = it },
        placeholder = stringResource(R.string.orders_search_placeholder),
        testTag = "orders_search_input",
      )

      Spacer(modifier = Modifier.height(4.dp))

      PosUnderlineTabs(
        items = OrderFilter.entries,
        selectedItem = activeFilter,
        labelProvider = { it.label },
        onItemSelected = { activeFilter = it },
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (filteredOrders.size == 1) stringResource(R.string.orders_single_count)
          else stringResource(R.string.orders_multi_count, filteredOrders.size),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.orders_tap_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Hairline Orders List
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (ordersState) {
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
              text = ordersState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }
        is UiState.Success -> {
          if (filteredOrders.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = stringResource(R.string.orders_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.orders_empty_subtitle),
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
              itemsIndexed(filteredOrders, key = { _, item -> item.id }) { index, order ->
                OrderRowItem(
                  order = order,
                  onClick = { selectedOrder = order },
                )
                if (index < filteredOrders.lastIndex) {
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

  if (showGuestSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showGuestSignOutConfirm = false },
      title = { Text(text = stringResource(R.string.guest_sign_out_title)) },
      text = { Text(text = stringResource(R.string.guest_sign_out_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            showGuestSignOutConfirm = false
            onSignOut()
          },
          modifier = Modifier.testTag("guest_sign_out_confirm_button"),
        ) {
          Text(text = stringResource(R.string.guest_sign_out_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showGuestSignOutConfirm = false }) {
          Text(text = stringResource(R.string.action_cancel))
        }
      },
    )
  }

  val activeOrder = selectedOrder
  if (activeOrder != null) {
    val currentStatus = OrderStatus.fromRaw(activeOrder.status)
    ModalBottomSheet(
      onDismissRequest = { selectedOrder = null },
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
              text = activeOrder.orderNumber,
              style = MonoHeadline,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "${activeOrder.timeLabel} · ${activeOrder.paymentMethod} · ${activeOrder.status}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { selectedOrder = null },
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

        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = activeOrder.itemsSummary,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.receipt_total),
                style = MonoMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = formatCents(activeOrder.totalCents),
                style = MonoMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (currentStatus != OrderStatus.REFUNDED) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (currentStatus == OrderStatus.OPEN) {
              TextButton(
                enabled = !isProcessing,
                onClick = {
                  onUpdateOrderStatus(activeOrder.id, OrderStatus.PAID) {
                    selectedOrder = null
                  }
                },
              ) {
                Text(
                  text = stringResource(R.string.action_mark_paid),
                  style = MaterialTheme.typography.labelMedium,
                  color = LocalTillCraftSemanticColors.current.success,
                )
              }
            }
            TextButton(
              enabled = !isProcessing,
              onClick = {
                onUpdateOrderStatus(activeOrder.id, OrderStatus.REFUNDED) {
                  selectedOrder = null
                }
              },
            ) {
              Text(
                text = stringResource(R.string.action_refund),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { selectedOrder = null }
              .testTag("receipt_close_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(R.string.action_close),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Button(
            onClick = {
              selectedOrder = null
              onPrintReceipt()
            },
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .testTag("receipt_print_button"),
          ) {
            Text(
              text = stringResource(R.string.action_print_receipt),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OrderRowItem(
  order: Order,
  onClick: () -> Unit,
) {
  val semantic = LocalTillCraftSemanticColors.current
  val status = OrderStatus.fromRaw(order.status)
  val statusColor = when (status) {
    OrderStatus.PAID -> semantic.success
    OrderStatus.OPEN -> semantic.warning
    OrderStatus.REFUNDED -> MaterialTheme.colorScheme.error
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp)
      .testTag("order_row_${order.orderNumber}"),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = order.orderNumber,
          style = MonoMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${order.timeLabel} · ${order.paymentMethod}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = order.itemsSummary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = formatCents(order.totalCents),
        style = MonoMedium.copy(
          textDecoration = if (status == OrderStatus.REFUNDED) TextDecoration.LineThrough else TextDecoration.None,
        ),
        color = if (status == OrderStatus.REFUNDED) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(statusColor),
        )
        Text(
          text = status.label,
          style = MaterialTheme.typography.labelMedium,
          color = statusColor,
        )
      }
    }
  }
}
