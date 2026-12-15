package com.anydev.pos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anydev.pos.R
import com.anydev.pos.data.TerminalPreferences
import com.anydev.pos.data.ThemeMode
import com.anydev.pos.ui.theme.LocalTillCraftSemanticColors
import com.anydev.pos.ui.theme.MonoMedium
import com.anydev.pos.ui.theme.MonoSmall
import java.util.Locale

@Composable
fun SettingsScreen(
  preferences: TerminalPreferences,
  isGuest: Boolean,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetLowStockThreshold: (Int) -> Unit,
  onSetTaxRatePercent: (Double) -> Unit,
  onSetBeepOnScan: (Boolean) -> Unit,
  onSignOut: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var showLowStockDialog by remember { mutableStateOf(false) }
  var showTaxRateDialog by remember { mutableStateOf(false) }
  var showGuestSignOutConfirm by remember { mutableStateOf(false) }

  val semantic = LocalTillCraftSemanticColors.current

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
              .testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(20.dp),
            )
          }
          Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Text(
          text = stringResource(R.string.settings_version),
          style = MonoSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }

    // Main Scrollable Settings Sections
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 24.dp),
      verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
      // Appearance / Theme Section
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
          Text(
            text = stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.settings_appearance_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            ThemeMode.entries.forEach { mode ->
              val selected = mode == preferences.themeMode
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(44.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.surfaceContainer
                  )
                  .clickable { onSetThemeMode(mode) }
                  .testTag("theme_option_${mode.key}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  ),
                  color = if (selected) MaterialTheme.colorScheme.onSurface
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Catalog Section
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.settings_section_catalog).uppercase(Locale.US),
          style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showLowStockDialog = true }
              .padding(vertical = 14.dp)
              .testTag("settings_low_stock_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_low_stock_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_low_stock_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = stringResource(R.string.settings_units_format, preferences.lowStockThreshold),
              style = MonoMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
      }

      // Counter & Hardware Section
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.settings_section_hardware).uppercase(Locale.US),
          style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

          // Terminal ID
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_terminal_id_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_terminal_id_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = stringResource(R.string.settings_terminal_id_value),
              style = MonoSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

          // Receipt Printer
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_printer_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_printer_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(semantic.success),
              )
              Text(
                text = stringResource(R.string.settings_printer_ready),
                style = MaterialTheme.typography.labelMedium,
                color = semantic.success,
              )
            }
          }

          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

          // Tax rate
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showTaxRateDialog = true }
              .padding(vertical = 14.dp)
              .testTag("settings_tax_rate_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_tax_rate_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_tax_rate_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = String.format(Locale.US, "%.1f%%", preferences.taxRatePercent),
              style = MonoMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

          // Beep on scan
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_beep_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_beep_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = preferences.beepOnScan,
              onCheckedChange = onSetBeepOnScan,
              colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                uncheckedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
              modifier = Modifier.testTag("settings_beep_switch"),
            )
          }

          HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
      }

      // Session / Lock Terminal Action
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(8.dp))
          .clickable {
            if (isGuest) {
              showGuestSignOutConfirm = true
            } else {
              onSignOut()
            }
          }
          .testTag("settings_lock_terminal_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.settings_lock_terminal),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }

  if (showLowStockDialog) {
    var input by remember(preferences.lowStockThreshold) {
      mutableStateOf(preferences.lowStockThreshold.toString())
    }
    AlertDialog(
      onDismissRequest = { showLowStockDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(R.string.settings_low_stock_dialog_title),
          style = MaterialTheme.typography.headlineMedium,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(R.string.settings_low_stock_dialog_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = input,
            onValueChange = { value ->
              if (value.all { it.isDigit() } && value.length <= 3) {
                input = value
              }
            },
            singleLine = true,
            textStyle = MonoMedium,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Number,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
              val parsed = input.toIntOrNull()
              if (parsed != null) {
                onSetLowStockThreshold(parsed)
                showLowStockDialog = false
              }
            }),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("input_low_stock_threshold"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val parsed = input.toIntOrNull() ?: preferences.lowStockThreshold
            onSetLowStockThreshold(parsed)
            showLowStockDialog = false
          },
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) {
          Text(text = stringResource(R.string.action_save))
        }
      },
      dismissButton = {
        TextButton(onClick = { showLowStockDialog = false }) {
          Text(
            text = stringResource(R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }

  if (showTaxRateDialog) {
    var input by remember(preferences.taxRatePercent) {
      mutableStateOf(String.format(Locale.US, "%.1f", preferences.taxRatePercent))
    }
    AlertDialog(
      onDismissRequest = { showTaxRateDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(R.string.settings_tax_rate_dialog_title),
          style = MaterialTheme.typography.headlineMedium,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = stringResource(R.string.settings_tax_rate_dialog_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = input,
            onValueChange = { value ->
              if (value.length <= 5 && value.all { it.isDigit() || it == '.' }) {
                input = value
              }
            },
            singleLine = true,
            textStyle = MonoMedium,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Decimal,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
              val parsed = input.toDoubleOrNull()
              if (parsed != null) {
                onSetTaxRatePercent(parsed)
                showTaxRateDialog = false
              }
            }),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("input_tax_rate"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val parsed = input.toDoubleOrNull() ?: preferences.taxRatePercent
            onSetTaxRatePercent(parsed)
            showTaxRateDialog = false
          },
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) {
          Text(text = stringResource(R.string.action_save))
        }
      },
      dismissButton = {
        TextButton(onClick = { showTaxRateDialog = false }) {
          Text(
            text = stringResource(R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
    )
  }

  if (showGuestSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showGuestSignOutConfirm = false },
      containerColor = MaterialTheme.colorScheme.surface,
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
}
