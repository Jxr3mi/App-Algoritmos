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
const BOB_UID = "bob_operator_456";
const MALLORY_UID = "mallory_attacker_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

async function seedWorkspaceWithAlice() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("workspaces").doc("ws_1").set({
      name: "Tienda Central",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });
}

test("Unauthenticated users cannot read or write workspaces, products, orders, or invites", async () => {
  await seedWorkspaceWithAlice();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("workspaces").get());
  await assertFails(unauthDb.collection("workspaces").doc("ws_1").get());
  await assertFails(
    unauthDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("products")
      .doc("prod_1")
      .set({
        workspaceId: "ws_1",
        memberUids: [ALICE_UID],
        name: "Hack",
        description: "",
        category: "General",
        unitCost: 1,
        salePrice: 2,
        stockQuantity: 10,
        lowStockThreshold: 5,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );
  await assertFails(unauthDb.collection("workspace_invites").get());
});

test("Workspace creation, filtered query alignment, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("workspaces").doc("ws_alice").set({
      name: "Mi Negocio",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Filtered Kotlin query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb
      .collection("workspaces")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("workspaces").get());

  // Bob cannot read or mutate Alice's workspace
  await assertFails(bobDb.collection("workspaces").doc("ws_alice").get());
  await assertFails(
    bobDb.collection("workspaces").doc("ws_alice").update({
      name: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Products: Kotlin-mirrored CRUD, stock deduction updates, and shadow field rejection", async () => {
  await seedWorkspaceWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const prodRef = aliceDb
    .collection("workspaces")
    .doc("ws_1")
    .collection("products")
    .doc("prod_1");

  // Create matching OpsRepository.createProduct (NO @DocumentId `id` key)
  await assertSucceeds(
    prodRef.set({
      workspaceId: "ws_1",
      memberUids: [ALICE_UID],
      name: "Teclado Mecánico",
      description: "Switch rojo",
      category: "Periféricos",
      unitCost: 35.0,
      salePrice: 75.0,
      stockQuantity: 12,
      lowStockThreshold: 4,
      createdAt: pastDate(8000),
      updatedAt: pastDate(8000),
    })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("products")
      .doc("prod_ghost")
      .set({
        id: "prod_ghost",
        workspaceId: "ws_1",
        memberUids: [ALICE_UID],
        name: "Ghost",
        description: "",
        category: "Test",
        unitCost: 1,
        salePrice: 2,
        stockQuantity: 5,
        lowStockThreshold: 2,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );

  // Filtered product query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("products")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("workspaces").doc("ws_1").collection("products").get()
  );

  // Partial product edit succeeds
  await assertSucceeds(
    prodRef.update({
      name: "Teclado Mecánico Pro",
      description: "Switch rojo RGB",
      category: "Periféricos",
      unitCost: 35.0,
      salePrice: 80.0,
      stockQuantity: 12,
      lowStockThreshold: 5,
      updatedAt: pastDate(2000),
    })
  );

  // Transactional stock-only update succeeds
  await assertSucceeds(
    prodRef.update({
      stockQuantity: 10,
      updatedAt: pastDate(1000),
    })
  );

  // Reject negative stock or future timestamp
  await assertFails(
    prodRef.update({
      stockQuantity: -1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    prodRef.update({
      stockQuantity: 9,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user access denied
  await assertFails(
    malloryDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("products")
      .doc("prod_1")
      .get()
  );
  await assertFails(
    malloryDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("products")
      .doc("prod_1")
      .delete()
  );
});

test("Orders: transactional creation, status progression, and terminal CANCELLED lock", async () => {
  await seedWorkspaceWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const orderRef = aliceDb
    .collection("workspaces")
    .doc("ws_1")
    .collection("orders")
    .doc("ord_1");

  await assertSucceeds(
    orderRef.set({
      workspaceId: "ws_1",
      memberUids: [ALICE_UID],
      createdByUid: ALICE_UID,
      customerName: "Carlos Méndez",
      customerContact: "+1 555 0192",
      channel: "WHATSAPP",
      status: "PENDING",
      notes: "Entregar en recepción",
      items: [
        {
          productId: "prod_1",
          productName: "Teclado Mecánico",
          quantity: 2,
          unitCost: 35.0,
          salePrice: 80.0,
        },
      ],
      totalRevenue: 160.0,
      totalCost: 70.0,
      netProfit: 90.0,
      stockDeducted: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Filtered query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("orders")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("workspaces").doc("ws_1").collection("orders").get()
  );

  // Status progression succeeds
  await assertSucceeds(
    orderRef.update({
      status: "PREPARING",
      updatedAt: pastDate(2000),
    })
  );

  // Cancelling order + marking stockDeducted=false succeeds
  await assertSucceeds(
    orderRef.update({
      status: "CANCELLED",
      stockDeducted: false,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state locking: cannot revive cancelled order
  await assertFails(
    orderRef.update({
      status: "DELIVERED",
      updatedAt: pastDate(500),
    })
  );

  // Non-member cannot read or modify order
  await assertFails(
    malloryDb
      .collection("workspaces")
      .doc("ws_1")
      .collection("orders")
      .doc("ord_1")
      .get()
  );
});

test("Workspace invites: verified email enforcement and spoofing protection", async () => {
  await seedWorkspaceWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const bobVerifiedDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const spoofedBobDb = testEnv.authenticatedContext(MALLORY_UID, {
    email: "bob@example.com",
    email_verified: false,
  }).firestore();

  const inviteRef = aliceDb.collection("workspace_invites").doc("inv_1");
  await assertSucceeds(
    inviteRef.set({
      workspaceId: "ws_1",
      workspaceName: "Tienda Central",
      ownerId: ALICE_UID,
      invitedEmail: "bob@example.com",
      acceptedUid: "",
      status: "PENDING",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Unverified email spoof cannot read or accept invite
  await assertFails(
    spoofedBobDb
      .collection("workspace_invites")
      .where("invitedEmail", "==", "bob@example.com")
      .get()
  );
  await assertFails(
    spoofedBobDb.collection("workspace_invites").doc("inv_1").update({
      status: "ACCEPTED",
      acceptedUid: MALLORY_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Verified Bob can query & accept invite
  await assertSucceeds(
    bobVerifiedDb
      .collection("workspace_invites")
      .where("invitedEmail", "==", "bob@example.com")
      .get()
  );
  await assertSucceeds(
    bobVerifiedDb.collection("workspace_invites").doc("inv_1").update({
      status: "ACCEPTED",
      acceptedUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Owner Alice completes invite
  await assertSucceeds(
    inviteRef.update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );
});

test("Starter grocery catalog: filtered limit(1) check and batch seed succeed", async () => {
  await seedWorkspaceWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const productsCol = aliceDb.collection("workspaces").doc("ws_1").collection("products");

  // Unfiltered limit(1) query MUST fail under zero-trust rules (regression guard)
  await assertFails(productsCol.limit(1).get());

  // Filtered memberUids limit(1) query MUST succeed
  await assertSucceeds(
    productsCol.where("memberUids", "array-contains", ALICE_UID).limit(1).get()
  );

  // Batch seeding grocery items succeeds
  const batch = aliceDb.batch();
  const starterNames = [
    ["Leche Entera 1L", "Lácteos", 0.95, 1.5, 24, 6],
    ["Arroz Extra 1 kg", "Granos y Cereales", 1.1, 1.75, 30, 8],
    ["Azúcar Blanca 1 kg", "Endulzantes", 0.9, 1.45, 25, 6],
    ["Gaseosa 1.5L", "Bebidas", 1.2, 2.0, 18, 5],
    ["Piqueo Surtido", "Snacks", 0.75, 1.35, 20, 5],
    ["Agua Mineral 600ml", "Bebidas", 0.3, 0.75, 40, 10],
    ["Harina de Trigo 1 kg", "Harinas", 0.85, 1.4, 22, 6],
    ["Mermelada de Fresa 300g", "Desayunos", 1.35, 2.25, 14, 4],
    ["Mantequilla con Sal 200g", "Lácteos", 1.4, 2.3, 15, 4],
  ];
  for (const [name, category, unitCost, salePrice, stockQuantity, lowStockThreshold] of starterNames) {
    batch.set(productsCol.doc(), {
      workspaceId: "ws_1",
      memberUids: [ALICE_UID],
      name,
      description: "Producto de abarrotes",
      category,
      unitCost,
      salePrice,
      stockQuantity,
      lowStockThreshold,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    });
  }
  await assertSucceeds(batch.commit());
});

