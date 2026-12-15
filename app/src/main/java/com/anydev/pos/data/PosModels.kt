package com.anydev.pos.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class ProductCategory(val label: String) {
  ACCESSORIES("Accessories"),
  APPAREL("Apparel"),
  DRINKS("Drinks"),
  GIFT_CARDS("Gift Cards");

  companion object {
    fun fromRaw(raw: String): ProductCategory =
      entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name == raw }
        ?: ACCESSORIES
  }
}

enum class OrderStatus(val label: String) {
  PAID("Paid"),
  OPEN("Open"),
  REFUNDED("Refunded");

  companion object {
    fun fromRaw(raw: String): OrderStatus =
      entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name == raw }
        ?: PAID
  }
}

enum class PaymentMethod(val label: String) {
  CARD("Card"),
  CASH("Cash"),
  QR_TAP("QR / Tap");

  companion object {
    fun fromRaw(raw: String): PaymentMethod =
      entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name == raw }
        ?: CARD
  }
}

@Keep
@IgnoreExtraProperties
data class Product(
  @DocumentId val id: String = "",
  val userId: String = "",
  val sku: String = "",
  val name: String = "",
  val category: String = ProductCategory.ACCESSORIES.label,
  val priceCents: Long = 0L,
  val stock: Long = 0L,
  val imageUrl: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Category(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val shownInPos: Boolean = true,
  val sortOrder: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Order(
  @DocumentId val id: String = "",
  val userId: String = "",
  val orderNumber: String = "",
  val status: String = OrderStatus.PAID.label,
  val paymentMethod: String = PaymentMethod.CARD.label,
  val itemsSummary: String = "",
  val itemCount: Long = 1L,
  val totalCents: Long = 0L,
  val timeLabel: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

fun formatCents(cents: Long): String {
  val abs = kotlin.math.abs(cents)
  val dollars = abs / 100
  val rem = abs % 100
  val formatted = String.format(Locale.US, "$%,d.%02d", dollars, rem)
  return if (cents < 0) "-$formatted" else formatted
}
