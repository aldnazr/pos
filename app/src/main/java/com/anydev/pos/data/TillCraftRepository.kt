package com.anydev.pos.data

import android.content.Context
import com.anydev.pos.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

class TillCraftRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

  fun observeProducts(userId: String): Flow<List<Product>> = flow {
    require(userId.isNotBlank()) { "userId must not be blank" }
    val path = "users/$userId/products"
    emitAll(
      db.collection("users").document(userId).collection("products")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeOrders(userId: String): Flow<List<Order>> = flow {
    require(userId.isNotBlank()) { "userId must not be blank" }
    val path = "users/$userId/orders"
    emitAll(
      db.collection("users").document(userId).collection("orders")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeCategories(userId: String): Flow<List<Category>> = flow {
    require(userId.isNotBlank()) { "userId must not be blank" }
    val path = "users/$userId/categories"
    emitAll(
      db.collection("users").document(userId).collection("categories")
        .orderBy("sortOrder", Query.Direction.ASCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun seedInitialCatalogAndOrdersIfEmpty(userId: String): Result<Unit> {
    val basePath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user seed." }

      val categoriesRef = db.collection("users").document(uid).collection("categories")
      val productsRef = db.collection("users").document(uid).collection("products")
      val ordersRef = db.collection("users").document(uid).collection("orders")

      val existingCategories = categoriesRef.limit(1).get().await()
      val existingProducts = productsRef.limit(1).get().await()
      val existingOrders = ordersRef.limit(1).get().await()

      if (!existingCategories.isEmpty && !existingProducts.isEmpty && !existingOrders.isEmpty) {
        return Result.success(Unit)
      }

      val batch = db.batch()
      if (existingCategories.isEmpty) {
        SeedData.initialCategories.forEach { seed ->
          val docRef = categoriesRef.document(seed.docId)
          val payload = mapOf(
            "userId" to uid,
            "name" to seed.name,
            "shownInPos" to seed.shownInPos,
            "sortOrder" to seed.sortOrder,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          batch.set(docRef, payload)
        }
      }

      if (existingProducts.isEmpty) {
        SeedData.initialProducts.forEach { seed ->
          val docRef = productsRef.document(seed.docId)
          val payload = mapOf(
            "userId" to uid,
            "sku" to seed.sku,
            "name" to seed.name,
            "category" to seed.category.label,
            "priceCents" to seed.priceCents,
            "stock" to seed.stock,
            "imageUrl" to seed.imageUrl,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          batch.set(docRef, payload)
        }
      }

      if (existingOrders.isEmpty) {
        SeedData.initialOrders.forEach { seed ->
          val docRef = ordersRef.document(seed.docId)
          val payload = mapOf(
            "userId" to uid,
            "orderNumber" to seed.orderNumber,
            "status" to seed.status.label,
            "paymentMethod" to seed.paymentMethod.label,
            "itemsSummary" to seed.itemsSummary,
            "itemCount" to seed.itemCount,
            "totalCents" to seed.totalCents,
            "timeLabel" to seed.timeLabel,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          batch.set(docRef, payload)
        }
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, basePath)
      Result.failure(e)
    }
  }

  suspend fun createProduct(
    userId: String,
    sku: String,
    name: String,
    categoryName: String,
    priceCents: Long,
    stock: Long,
    imageUrl: String = "",
  ): Result<Unit> {
    var docPath = "users/$userId/products"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanSku = sku.trim().uppercase().take(40)
      val cleanName = name.trim().take(80)
      val cleanCategory = categoryName.trim().take(40).ifEmpty { ProductCategory.ACCESSORIES.label }
      require(cleanSku.isNotEmpty()) { "SKU must not be blank" }
      require(cleanName.isNotEmpty()) { "Name must not be blank" }
      require(priceCents in 0L..10_000_000L) { "Price out of allowed range" }
      require(stock in 0L..1_000_000L) { "Stock out of allowed range" }

      val docRef = db.collection("users").document(uid).collection("products").document()
      docPath = docRef.path
      val payload = buildMap<String, Any> {
        put("userId", uid)
        put("sku", cleanSku)
        put("name", cleanName)
        put("category", cleanCategory)
        put("priceCents", priceCents)
        put("stock", stock)
        if (imageUrl.isNotBlank()) put("imageUrl", imageUrl.trim().take(1000))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun createCategory(
    userId: String,
    name: String,
    shownInPos: Boolean,
    sortOrder: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/categories"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanName = name.trim().take(40)
      require(cleanName.isNotEmpty()) { "Category name must not be blank" }
      val clampedOrder = sortOrder.coerceIn(0L, 10_000L)

      val docRef = db.collection("users").document(uid).collection("categories").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "name" to cleanName,
        "shownInPos" to shownInPos,
        "sortOrder" to clampedOrder,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateCategory(
    userId: String,
    categoryId: String,
    oldName: String,
    newName: String,
    shownInPos: Boolean,
  ): Result<Unit> {
    var docPath = "users/$userId/categories/$categoryId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(categoryId.isNotBlank()) { "Category ID must not be blank" }
      val cleanName = newName.trim().take(40)
      require(cleanName.isNotEmpty()) { "Category name must not be blank" }

      val userRef = db.collection("users").document(uid)
      val catRef = userRef.collection("categories").document(categoryId)
      docPath = catRef.path

      val batch = db.batch()
      batch.update(
        catRef,
        mapOf(
          "name" to cleanName,
          "shownInPos" to shownInPos,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      if (oldName != cleanName && oldName.isNotBlank()) {
        val matchingProducts = userRef.collection("products")
          .whereEqualTo("category", oldName)
          .get()
          .await()
        matchingProducts.documents.take(450).forEach { doc ->
          batch.update(
            doc.reference,
            mapOf(
              "category" to cleanName,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteCategory(
    userId: String,
    categoryId: String,
  ): Result<Unit> {
    var docPath = "users/$userId/categories/$categoryId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(categoryId.isNotBlank()) { "Category ID must not be blank" }
      val catRef = db.collection("users").document(uid).collection("categories").document(categoryId)
      docPath = catRef.path
      catRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateProduct(
    userId: String,
    productId: String,
    priceCents: Long,
    stock: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/products/$productId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(productId.isNotBlank()) { "Product ID must not be blank" }
      require(priceCents in 0L..10_000_000L) { "Price out of allowed range" }
      require(stock in 0L..1_000_000L) { "Stock out of allowed range" }

      val docRef = db.collection("users").document(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "priceCents" to priceCents,
          "stock" to stock,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun completeCheckout(
    userId: String,
    cartItems: List<Pair<Product, Int>>,
    paymentMethod: PaymentMethod,
    nextOrderNumber: String,
    taxRatePercent: Double = 0.0,
  ): Result<Order> {
    var docPath = "users/$userId/orders"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(cartItems.isNotEmpty()) { "Cart cannot be empty" }

      val totalItems = cartItems.sumOf { it.second }.toLong().coerceAtLeast(1L)
      val subtotalCents = cartItems.sumOf { it.first.priceCents * it.second.toLong() }.coerceAtLeast(0L)
      val taxCents = (subtotalCents * (taxRatePercent.coerceIn(0.0, 50.0) / 100.0)).roundToLong()
      val totalCents = (subtotalCents + taxCents).coerceAtLeast(0L)
      val summary = cartItems.joinToString(", ") { (product, qty) ->
        if (qty > 1) "${product.name} (x$qty)" else product.name
      }.take(500)
      val timeLabel = SimpleDateFormat("hh:mm a", Locale.US).format(Date())

      val orderRef = db.collection("users").document(uid).collection("orders").document()
      docPath = orderRef.path
      val orderPayload = mapOf(
        "userId" to uid,
        "orderNumber" to nextOrderNumber.take(30),
        "status" to OrderStatus.PAID.label,
        "paymentMethod" to paymentMethod.label,
        "itemsSummary" to summary,
        "itemCount" to totalItems,
        "totalCents" to totalCents,
        "timeLabel" to timeLabel,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val batch = db.batch()
      batch.set(orderRef, orderPayload)
      cartItems.forEach { (product, qty) ->
        if (product.id.isNotBlank()) {
          val newStock = (product.stock - qty.toLong()).coerceAtLeast(0L)
          val prodRef = db.collection("users").document(uid).collection("products").document(product.id)
          batch.update(
            prodRef,
            mapOf(
              "stock" to newStock,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }
      batch.commit().await()

      Result.success(
        Order(
          id = orderRef.id,
          userId = uid,
          orderNumber = nextOrderNumber,
          status = OrderStatus.PAID.label,
          paymentMethod = paymentMethod.label,
          itemsSummary = summary,
          itemCount = totalItems,
          totalCents = totalCents,
          timeLabel = timeLabel,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateOrderStatus(
    userId: String,
    orderId: String,
    newStatus: OrderStatus,
  ): Result<Unit> {
    var docPath = "users/$userId/orders/$orderId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(orderId.isNotBlank()) { "Order ID must not be blank" }
      val docRef = db.collection("users").document(uid).collection("orders").document(orderId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "status" to newStatus.label,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }
}

private object SeedData {
  data class CategorySeed(
    val docId: String,
    val name: String,
    val shownInPos: Boolean,
    val sortOrder: Long,
  )

  data class ProductSeed(
    val docId: String,
    val sku: String,
    val name: String,
    val category: ProductCategory,
    val priceCents: Long,
    val stock: Long,
    val imageUrl: String,
  )

  data class OrderSeed(
    val docId: String,
    val orderNumber: String,
    val status: OrderStatus,
    val paymentMethod: PaymentMethod,
    val itemsSummary: String,
    val itemCount: Long,
    val totalCents: Long,
    val timeLabel: String,
  )

  val initialCategories = listOf(
    CategorySeed(docId = "cat_apparel", name = "Apparel", shownInPos = true, sortOrder = 0L),
    CategorySeed(docId = "cat_drinks", name = "Drinks", shownInPos = true, sortOrder = 1L),
    CategorySeed(docId = "cat_accessories", name = "Accessories", shownInPos = true, sortOrder = 2L),
    CategorySeed(docId = "cat_gift_cards", name = "Gift Cards", shownInPos = true, sortOrder = 3L),
  )

  val initialProducts = listOf(
    ProductSeed(
      docId = "TC-ACC-008",
      sku = "TC-ACC-008",
      name = "Heavyweight Canvas Tote",
      category = ProductCategory.ACCESSORIES,
      priceCents = 2800L,
      stock = 24L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrA1WBAHBIf8ExAKJA37DTTmBl55nmi84qZgQcJwi8Ahgwn1B7g3_xd2l1nSPGPORTZZ2m8t29_NqZVmURMugC1nwsbixEw_gmQsMmhmV2NJBfGVG_kdxmKgz-k8g4JBA83YQ9VkY3N-KJAa3hFYnD13_SBi4Fw-6naSQ7B9Zn1dcp0fKBYaL-CiQWR0NrbkzBJEinaPS0cIi7RsCDyJmuxYlwa5_r3BmVoUuUO3-iMrUwgELNWJq-yKKqvf",
    ),
    ProductSeed(
      docId = "TC-DRK-019",
      sku = "TC-DRK-019",
      name = "Sparkling Yuzu Tonic",
      category = ProductCategory.DRINKS,
      priceCents = 450L,
      stock = 3L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrC_KyKI8fakFp5G1F-5pTXZeI665AEnDrhH07PclpOnern6wMAVfEtoqz1EDFPmbWx4bzHkoh6mCsiLAsis_SShNVMMOz3dC8xnSmvvW3dxxvSzGja_MrEqcoDQIjUj4cZdc7_AZ75gw5R0BCPmllhxjoivPaVCO0DcuBb0yhSJMKzHBSOqMDgFHlogJe5GY7gr-dsUqSTEiypYnFNEKALAiEW6Z4x5z-YsBoCj6On27-EWeqgavn_eaQ",
    ),
    ProductSeed(
      docId = "TC-APP-042",
      sku = "TC-APP-042",
      name = "Washed Indigo Cap",
      category = ProductCategory.APPAREL,
      priceCents = 3400L,
      stock = 12L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrDp3e0IusP_OoKRh9560uWsgZzdZX4T4OV3PH-RYTWOPExfHLWrNL2tgmVwZbih995DXA_7DED_x8yNzSn8-qS-j_9Cks_YLtmXQFqJ0St0oWVRTIf7SyHQP1ENDjkx4pi6EqJq-HspoTk2w1VkhwXKBt3tz362vjgi2uSwm3Pipd2OW91UPdcW-7t2iqcH1mR3yRhHiW0YLGQ3ikq7WQOcchAeFqodz5ZtfG8t-nUbvOS0TkLV_EJbWA",
    ),
    ProductSeed(
      docId = "TC-DRK-005",
      sku = "TC-DRK-005",
      name = "Cold Brew Oat Latte",
      category = ProductCategory.DRINKS,
      priceCents = 525L,
      stock = 0L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrCPplVeAOJrjOED3TiKwG6PZFaG3Qud8AbpbQBqVnONvSjV6XKmUsIfwZtdGs0AV5arLgcBO7CWpkJGq93n5QHKTAbEug4Xmx8CmWn_1h6wcyA5p2h6yX-gHiVf4wCxsHg4NgjS_OdUY0Y8sz6GGJqf881Bx8o2FY7PWD0IXbvAu4FuManstceInFSzE9bYH5uhhEANAZYREgKuxMiWDc5TWX6eaWHALu20uiUlIh3sMp8UTcjH-G35",
    ),
    ProductSeed(
      docId = "TC-GFT-001",
      sku = "TC-GFT-001",
      name = "Studio Gift Card ($50)",
      category = ProductCategory.GIFT_CARDS,
      priceCents = 5000L,
      stock = 40L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrCkwk-M5dLkFT6-T_hL0bSdgpN6aWrPBZ4WaLJvw3qnt6nKucFdW7liX1Vq0RtJOXnWMGhe8azJlUes41g2D1qIVOwzf7J7u7hb8rLKVDoPjFus9tOQmKX8bIEwidUpD1JcdIAF81h1bpYGSbbzJ4Vsxlp7otZC8wZoGoywG7cKzP6Gud6Fsg8BhfGLd-mDY5lIaty78S7SxrM7mJcr49RiNghfo6g7hTj_YCJfytwdv47ABmDLMUjfcw",
    ),
    ProductSeed(
      docId = "TC-APP-017",
      sku = "TC-APP-017",
      name = "Merino Crewneck Tee",
      category = ProductCategory.APPAREL,
      priceCents = 4800L,
      stock = 2L,
      imageUrl = "https://lh3.googleusercontent.com/aida/ALJJyrDoWHoXkHMVx8ZtHDs_r3rRqi6xu6oT2p6nCBCxrA4IpdvR09fqqC1TQKjmbTzYqZRFVFG21O9W-us92KEd-svE2U_KVvvwebXxcX0X3GYoCP_WiNx2Av_fWh7k-avHokemJmZB2JXebRDiKCjhkzLRsrQ0K62LuNNaLbUcu9nObpjqhv7hEcDY5xsYtwbKelOXZ0j4yoTrqLGOn4C0l06jyZTdlYzqETWGY8WAM8Qmo4QuJQeAwXg3Wx6xUg",
    ),
  )

  val initialOrders = listOf(
    OrderSeed(
      docId = "ord_1048",
      orderNumber = "#TC-1048",
      status = OrderStatus.PAID,
      paymentMethod = PaymentMethod.CARD,
      itemsSummary = "Canvas Tote, Yuzu Tonic (x2)",
      itemCount = 3L,
      totalCents = 3700L,
      timeLabel = "10:42 AM",
    ),
    OrderSeed(
      docId = "ord_1047",
      orderNumber = "#TC-1047",
      status = OrderStatus.PAID,
      paymentMethod = PaymentMethod.CASH,
      itemsSummary = "Washed Indigo Cap",
      itemCount = 1L,
      totalCents = 3400L,
      timeLabel = "10:15 AM",
    ),
    OrderSeed(
      docId = "ord_1046",
      orderNumber = "#TC-1046",
      status = OrderStatus.OPEN,
      paymentMethod = PaymentMethod.QR_TAP,
      itemsSummary = "Studio Gift Card ($50)",
      itemCount = 1L,
      totalCents = 5000L,
      timeLabel = "09:50 AM",
    ),
    OrderSeed(
      docId = "ord_1045",
      orderNumber = "#TC-1045",
      status = OrderStatus.PAID,
      paymentMethod = PaymentMethod.CARD,
      itemsSummary = "Merino Crewneck Tee, Yuzu Tonic",
      itemCount = 2L,
      totalCents = 5250L,
      timeLabel = "09:18 AM",
    ),
    OrderSeed(
      docId = "ord_1044",
      orderNumber = "#TC-1044",
      status = OrderStatus.REFUNDED,
      paymentMethod = PaymentMethod.CASH,
      itemsSummary = "Heavyweight Canvas Tote",
      itemCount = 1L,
      totalCents = 2800L,
      timeLabel = "08:45 AM",
    ),
  )
}
