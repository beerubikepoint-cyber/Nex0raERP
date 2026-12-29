const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_owner_456";
const TENANT_A = "tenant_alpha_01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast() {
  return new Date(Date.now() - 2000);
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across tenants, products, notifications, and audit_logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("tenants").get());
  await assertFails(unauthDb.collection("tenants").doc(TENANT_A).collection("products").get());
  await assertFails(unauthDb.collection("tenants").doc(TENANT_A).collection("audit_logs").get());
  await assertFails(unauthDb.collection("tenants").doc(TENANT_A).collection("notifications").get());
});

test("Owner can create tenant, product, notification, and filtered queries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).set({
      ownerId: ALICE_UID,
      name: "Apex Retail Pvt Ltd",
      businessType: "Electronics",
      ownerName: "Alice",
      ownerEmail: "alice@example.com",
      currency: "INR",
      invoicePrefix: "APX",
      defaultGstRate: 18,
      nextInvoiceSeq: 1,
      plan: "PRO",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).collection("products").doc("prod_1").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      name: "Wireless Scanner X9",
      sku: "SCN-X9",
      barcode: "8901234567890",
      qrPayload: "NEXORA:TENANT_A:SCN-X9",
      category: "Hardware",
      purchasePrice: 1200,
      sellingPrice: 1999,
      mrp: 2499,
      gstRate: 18,
      unit: "pcs",
      currentStock: 10,
      reservedStock: 0,
      minStock: 5,
      maxStock: 100,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matching Kotlin repo succeeds
  await assertSucceeds(
    aliceDb
      .collection("tenants")
      .doc(TENANT_A)
      .collection("products")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );

  // Unfiltered list query MUST fail
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("products").get()
  );

  // Automated low-stock notification create & mark-read update
  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).collection("notifications").doc("notif_1").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      alertType: "LOW_STOCK",
      severity: "WARNING",
      title: "Low Stock: Wireless Scanner X9",
      message: "Stock dropped to 4 (min limit: 5).",
      productId: "prod_1",
      productName: "Wireless Scanner X9",
      currentStock: 4,
      minStock: 5,
      readStatus: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).collection("notifications").doc("notif_1").update({
      readStatus: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Audit trail is strictly append-only (update and delete rejected)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).collection("audit_logs").doc("log_1").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      actorRole: "BUSINESS_OWNER",
      action: "STOCK_ADJUSTMENT",
      entityType: "PRODUCT",
      entityId: "prod_1",
      severity: "WARNING",
      summary: "Adjusted stock from 10 to 4",
      details: "Reason: Damaged units removed",
      timestamp: ts,
    })
  );

  // Tampering with audit log MUST fail
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("audit_logs").doc("log_1").update({
      summary: "Tampered summary",
    })
  );

  // Deleting audit log MUST fail
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("audit_logs").doc("log_1").delete()
  );

  // Future timestamp spoofing MUST fail
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("audit_logs").doc("log_2").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      userId: ALICE_UID,
      action: "STOCK_ADJUSTMENT",
      entityType: "PRODUCT",
      entityId: "prod_1",
      severity: "INFO",
      summary: "Future timestamp attack",
      timestamp: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-tenant isolation: Bob cannot read or mutate Alice's tenant records", async () => {
  const ts = nowPast();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("tenants").doc(TENANT_A).set({
      ownerId: ALICE_UID,
      name: "Alice Corp",
      businessType: "Retail",
      currency: "INR",
      invoicePrefix: "ALC",
      plan: "PRO",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("tenants").doc(TENANT_A).collection("products").doc("prod_secret").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      name: "Secret Item",
      sku: "SEC-1",
      barcode: "1234567890",
      category: "General",
      purchasePrice: 100,
      sellingPrice: 200,
      currentStock: 5,
      minStock: 2,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("tenants").doc(TENANT_A).get());
  await assertFails(
    bobDb.collection("tenants").doc(TENANT_A).collection("products").doc("prod_secret").get()
  );
  await assertFails(
    bobDb
      .collection("tenants")
      .doc(TENANT_A)
      .collection("products")
      .doc("prod_secret")
      .update({ currentStock: 0, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("tenants")
      .doc(TENANT_A)
      .collection("products")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
});

test("Shadow fields, extra @DocumentId 'id' key, and immutable field tampering are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // Reject ghost field / @DocumentId `id`
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("products").doc("bad_1").set({
      id: "bad_1",
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      name: "Bad Product",
      sku: "BAD-1",
      barcode: "123456",
      category: "Misc",
      purchasePrice: 10,
      sellingPrice: 20,
      currentStock: 5,
      minStock: 2,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid double-entry ledger is immutable
  await assertSucceeds(
    aliceDb.collection("tenants").doc(TENANT_A).collection("ledger_entries").doc("led_1").set({
      ownerId: ALICE_UID,
      tenantId: TENANT_A,
      userId: ALICE_UID,
      entryNumber: "JRN-001",
      accountDebit: "Cash / Bank",
      accountCredit: "Sales Revenue",
      amount: 1999,
      referenceType: "SALE",
      referenceId: "INV-001",
      narration: "POS Cash Sale",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("ledger_entries").doc("led_1").update({
      amount: 99999,
    })
  );
  await assertFails(
    aliceDb.collection("tenants").doc(TENANT_A).collection("ledger_entries").doc("led_1").delete()
  );
});
