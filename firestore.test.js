const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const GUEST_UID = "guest_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write categories, products, or orders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/orders`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/categories`).doc("cat_pantry").set({
      userId: ALICE_UID,
      name: "Pantry",
      shownInPos: true,
      sortOrder: 4,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      sku: "TC-ACC-008",
      name: "Heavyweight Canvas Tote",
      category: "Accessories",
      priceCents: 2800,
      stock: 24,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid category CRUD succeeds and cross-user/invalid writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_pantry").set({
      userId: ALICE_UID,
      name: "Pantry",
      shownInPos: true,
      sortOrder: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/categories`).get());

  // Rename and toggle shownInPos
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_pantry").update({
      name: "Dry Goods",
      shownInPos: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost @DocumentId field on create
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_bad").set({
      id: "cat_bad",
      userId: ALICE_UID,
      name: "Bad",
      shownInPos: true,
      sortOrder: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject empty category name
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_empty").set({
      userId: ALICE_UID,
      name: "",
      shownInPos: true,
      sortOrder: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_pantry").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/categories`).doc("cat_pantry").delete());
});

test("Authenticated owner: valid product create with custom category and partial update succeed; ghost/invalid writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Mirror Kotlin ProductRepository create payload (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("TC-ACC-008").set({
      userId: ALICE_UID,
      sku: "TC-ACC-008",
      name: "Heavyweight Canvas Tote",
      category: "Pantry",
      priceCents: 2800,
      stock: 24,
      imageUrl: "https://example.com/tote.jpg",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own products succeeds (including empty/filtered)
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/products`).get());

  // Partial update (stock + price + category) succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("TC-ACC-008").update({
      category: "Dry Goods",
      priceCents: 3000,
      stock: 22,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("TC-ACC-008").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId `id` field on create
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("TC-ACC-099").set({
      id: "TC-ACC-099",
      userId: ALICE_UID,
      sku: "TC-ACC-099",
      name: "Ceramic Pour-Over",
      category: "Accessories",
      priceCents: 1800,
      stock: 10,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("TC-ACC-100").set({
      userId: ALICE_UID,
      sku: "TC-ACC-100",
      name: "Future Item",
      category: "Accessories",
      priceCents: 1800,
      stock: 10,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: valid order create and status transitions succeed; terminal Refunded state locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("ord_1046").set({
      userId: ALICE_UID,
      orderNumber: "#TC-1046",
      status: "Open",
      paymentMethod: "QR / Tap",
      itemsSummary: "Studio Gift Card ($50)",
      itemCount: 1,
      totalCents: 5000,
      timeLabel: "09:50 AM",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Open -> Paid succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("ord_1046").update({
      status: "Paid",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Paid -> Refunded succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("ord_1046").update({
      status: "Refunded",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Refunded -> Paid must fail (terminal state locked)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/orders`).doc("ord_1046").update({
      status: "Paid",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read or modify Bob's categories, products, or orders", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection(`users/${BOB_UID}/categories`).doc("bob_cat").set({
      userId: BOB_UID,
      name: "Drinks",
      shownInPos: true,
      sortOrder: 1,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
    await db.collection(`users/${BOB_UID}/products`).doc("bob_prod").set({
      userId: BOB_UID,
      sku: "TC-DRK-019",
      name: "Sparkling Yuzu Tonic",
      category: "Drinks",
      priceCents: 450,
      stock: 3,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
    await db.collection(`users/${BOB_UID}/orders`).doc("bob_ord").set({
      userId: BOB_UID,
      orderNumber: "#TC-1048",
      status: "Paid",
      paymentMethod: "Card",
      itemsSummary: "Canvas Tote",
      itemCount: 1,
      totalCents: 2800,
      timeLabel: "10:42 AM",
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/categories`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/categories`).doc("bob_cat").delete());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/products`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/products`).doc("bob_prod").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/products`).doc("bob_prod").update({
      stock: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/orders`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/orders`).doc("bob_ord").get());
});

test("Anonymous guest owner: can access own categories/products/orders, cannot access other users", async () => {
  let guestCtx;
  try {
    guestCtx = testEnv.authenticatedContext(GUEST_UID, {
      firebase: { sign_in_provider: "anonymous" },
    });
  } catch (_) {
    guestCtx = testEnv.authenticatedContext(GUEST_UID);
  }
  const guestDb = guestCtx.firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    guestDb.collection(`users/${GUEST_UID}/categories`).doc("cat_accessories").set({
      userId: GUEST_UID,
      name: "Accessories",
      shownInPos: true,
      sortOrder: 2,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    guestDb.collection(`users/${GUEST_UID}/products`).doc("TC-ACC-008").set({
      userId: GUEST_UID,
      sku: "TC-ACC-008",
      name: "Heavyweight Canvas Tote",
      category: "Accessories",
      priceCents: 2800,
      stock: 24,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(guestDb.collection(`users/${GUEST_UID}/products`).get());
  await assertSucceeds(
    guestDb.collection(`users/${GUEST_UID}/orders`).doc("ord_guest_1").set({
      userId: GUEST_UID,
      orderNumber: "#TC-1049",
      status: "Paid",
      paymentMethod: "Card",
      itemsSummary: "Canvas Tote",
      itemCount: 1,
      totalCents: 2800,
      timeLabel: "10:50 AM",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(guestDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(guestDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(guestDb.collection(`users/${ALICE_UID}/orders`).get());
});
