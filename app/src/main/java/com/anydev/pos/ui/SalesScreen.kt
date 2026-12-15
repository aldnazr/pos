package com.anydev.pos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.anydev.pos.R
import com.anydev.pos.data.PaymentMethod
import com.anydev.pos.data.formatCents
import com.anydev.pos.ui.components.PosUnderlineTabs
import com.anydev.pos.ui.components.SettingsHeaderIconButton
import com.anydev.pos.ui.theme.MonoLarge
import com.anydev.pos.ui.theme.MonoMedium
import com.anydev.pos.ui.theme.MonoSmall
import java.util.Locale

@Composable
fun SalesScreen(
  selectedPeriod: SalesPeriod,
  summary: SalesSummaryUi,
  onSelectPeriod: (SalesPeriod) -> Unit,
  onCloseShift: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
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
        text = stringResource(R.string.sales_title),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SettingsHeaderIconButton(onClick = onOpenSettings)
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onCloseShift)
            .testTag("sales_close_shift_button"),
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.action_close_shift),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      // Period Tabs
      item {
        PosUnderlineTabs(
          items = SalesPeriod.entries,
          selectedItem = selectedPeriod,
          labelProvider = { it.label },
          onItemSelected = onSelectPeriod,
        )
      }

      // Clean 2x2 Metric Grid
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MetricCard(
              label = stringResource(R.string.metric_net_sales),
              value = formatCents(summary.netSalesCents),
              modifier = Modifier.weight(1f),
            )
            MetricCard(
              label = stringResource(R.string.metric_orders),
              value = String.format(Locale.US, "%,d", summary.orderCount),
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            MetricCard(
              label = stringResource(R.string.metric_avg_ticket),
              value = formatCents(summary.avgTicketCents),
              modifier = Modifier.weight(1f),
            )
            MetricCard(
              label = stringResource(R.string.metric_items_sold),
              value = String.format(Locale.US, "%,d", summary.itemsSold),
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Payment Breakdown
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(R.string.section_payment_mix),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            summary.paymentMix.forEach { mix ->
              val barColor = when (mix.method) {
                PaymentMethod.CARD -> MaterialTheme.colorScheme.primary
                PaymentMethod.CASH -> MaterialTheme.colorScheme.secondary
                PaymentMethod.QR_TAP -> MaterialTheme.colorScheme.outline
              }
              PaymentMixRow(
                label = mix.method.label,
                percent = mix.percent,
                amountText = formatCents(mix.amountCents),
                barColor = barColor,
              )
            }
          }
        }
      }

      // Top Sellers
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.section_top_items),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Column(modifier = Modifier.fillMaxWidth()) {
            summary.topItems.forEachIndexed { index, topItem ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = topItem.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.sold_count_format, topItem.unitsSold),
                    style = MonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = formatCents(topItem.revenueCents),
                  style = MonoMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (index < summary.topItems.lastIndex) {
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

@Composable
private fun MetricCard(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = value,
        style = MonoLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun PaymentMixRow(
  label: String,
  percent: Int,
  amountText: String,
  barColor: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "$percent% · $amountText",
        style = MonoSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
      val fraction = (percent.coerceIn(0, 100) / 100f)
      if (fraction > 0f) {
        Box(
          modifier = Modifier
            .fillMaxWidth(fraction)
            .fillMaxHeight()
            .clip(RoundedCornerShape(999.dp))
            .background(barColor),
        )
      }
    }
  }
}
