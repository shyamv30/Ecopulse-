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
const ADMIN_UID = "admin_789";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("leaderboard").get());
  await assertFails(db.collection("locations").where("scope", "==", "INSTITUTIONAL").get());
  await assertFails(db.collection("reports").where("userId", "==", ALICE_UID).get());
});

test("User profile creation & update enforce ownership, initial score=0, and prevent status tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice Green",
      accountType: "INDIVIDUAL",
      status: "ACTIVE",
      greenScore: 0,
      conservedActionsCount: 0,
      resolvedReportsCount: 0,
      badges: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject spoofing initial greenScore > 0
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      accountType: "INDIVIDUAL",
      status: "ACTIVE",
      greenScore: 9999,
      conservedActionsCount: 0,
      resolvedReportsCount: 0,
      badges: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );

  // Owner cannot change resolvedReportsCount or status
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      status: "SUSPENDED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Consumption records allow owner CRUD, reject negative quantity and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  // Create valid consumption record (mirrors Kotlin EcoPulseRepository payload)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("consumptions")
      .doc("rec_1")
      .set({
        userId: ALICE_UID,
        resourceType: "WATER",
        locationId: "loc_1",
        locationName: "Kitchen Sink",
        locationCategory: "KITCHEN",
        quantity: 120.5,
        unit: "L",
        periodType: "DAILY",
        recordDateMillis: Date.now() - 86400000,
        simulated: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Negative quantity rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("consumptions")
      .doc("rec_neg")
      .set({
        userId: ALICE_UID,
        resourceType: "WATER",
        locationId: "",
        locationName: "Bathroom",
        locationCategory: "WASHROOM",
        quantity: -10,
        unit: "L",
        periodType: "DAILY",
        recordDateMillis: Date.now(),
        simulated: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("consumptions")
      .doc("rec_1")
      .update({
        quantity: 110.0,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user list/read/delete blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("consumptions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("consumptions")
      .doc("rec_1")
      .delete()
  );
});

test("Locations enforce PERSONAL scope for non-admins and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("locations").doc("loc_personal").set({
      ownerId: ALICE_UID,
      name: "Home Kitchen",
      category: "KITCHEN",
      qrCodeValue: "ECOPULSE_LOC:loc_personal",
      scope: "PERSONAL",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-admin cannot create INSTITUTIONAL location
  await assertFails(
    aliceDb.collection("locations").doc("loc_inst").set({
      ownerId: ALICE_UID,
      name: "Campus Lab",
      category: "LABORATORY",
      qrCodeValue: "ECOPULSE_LOC:loc_inst",
      scope: "INSTITUTIONAL",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered queries matching rules succeed; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("locations").where("ownerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("locations").where("scope", "==", "INSTITUTIONAL").get()
  );
  await assertFails(aliceDb.collection("locations").get());
});

test("Wastage reports enforce SUBMITTED status on create, filtered list, and Admin-only resolution", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "shyamv3045@gmail.com",
      email_verified: true,
    })
    .firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reportCode: "ECP-20261208-1234",
      userId: ALICE_UID,
      reporterName: "Alice Green",
      wastageType: "WATER_LEAKAGE",
      resourceType: "WATER",
      locationId: "loc_1",
      locationName: "Ground Washroom",
      locationCategory: "WASHROOM",
      description: "Tap dripping continuously near entrance sink.",
      status: "SUBMITTED",
      rewardPointsAwarded: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // User cannot submit pre-resolved report
  await assertFails(
    aliceDb.collection("reports").doc("rep_bad").set({
      reportCode: "ECP-20261208-9999",
      userId: ALICE_UID,
      reporterName: "Alice Green",
      wastageType: "WATER_LEAKAGE",
      resourceType: "WATER",
      locationId: "loc_1",
      locationName: "Washroom",
      locationCategory: "WASHROOM",
      description: "Trying to self-resolve.",
      status: "RESOLVED",
      rewardPointsAwarded: 50,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered query succeeds; unfiltered non-admin fails
  await assertSucceeds(
    aliceDb.collection("reports").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(
    bobDb.collection("reports").doc("rep_1").get()
  );

  // Regular user cannot update status or points
  await assertFails(
    aliceDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      rewardPointsAwarded: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can review, comment, resolve, and award points
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      adminComment: "Valve replaced by maintenance.",
      rewardPointsAwarded: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("attacker_1", {
      email: "shyamv3045@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdminDb.collection("reports").get());
  await assertFails(spoofedAdminDb.collection("users").get());
});

test("Admin can award verified Green Score and notify reporter on report resolution", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "shyamv3045@gmail.com",
      email_verified: true,
    })
    .firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice Green",
      accountType: "INDIVIDUAL",
      status: "ACTIVE",
      greenScore: 0,
      conservedActionsCount: 0,
      resolvedReportsCount: 0,
      badges: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Green",
      accountType: "INDIVIDUAL",
      greenScore: 0,
      badgeCount: 0,
      conservedActionsCount: 0,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      greenScore: 50,
      resolvedReportsCount: 1,
      conservedActionsCount: 1,
      badges: ["badge_first_action", "badge_leak_buster"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("leaderboard").doc(ALICE_UID).update({
      greenScore: 50,
      badgeCount: 2,
      conservedActionsCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .doc("notif_1")
      .set({
        userId: ALICE_UID,
        type: "REPORT_STATUS",
        title: "Report Resolved",
        message: "Your wastage report was resolved (+50 pts).",
        read: false,
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );
});
