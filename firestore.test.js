const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const LANDLORD_UID = "landlord_001";
const MANAGER_UID = "manager_002";
const TENANT_UID = "tenant_003";
const OTHER_TENANT_UID = "tenant_999";
const STAFF_UID = "staff_004";
const OTHER_STAFF_UID = "staff_005";
const ADMIN_UID = "admin_000";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: emailVerified })
    .firestore();
}

async function seedUser(ctxDb, {
  uid,
  fullName,
  email,
  roles,
  activeRole = roles[0],
  suspended = false,
  now = pastDate(20000),
}) {
  await ctxDb.collection("users").doc(uid).set({
    userId: uid,
    fullName,
    email,
    roles,
    activeRole,
    notifyRentDue: true,
    notifyMaintenance: true,
    notifyAnnouncements: true,
    suspended,
    createdAt: now,
    updatedAt: now,
  });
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated visitor: can query published units/properties only, denied on private collections", async () => {
  const now = pastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("properties").doc("prop_pub").set({
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Kilimani Heights",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Argwings Kodhek Rd",
      description: "Modern apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: true,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_priv").set({
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Private Villa",
      category: "RESIDENTIAL_HOUSES",
      city: "Mombasa",
      neighborhood: "Nyali",
      addressLine: "Links Rd",
      description: "Private",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_pub").set({
      propertyId: "prop_pub",
      propertyName: "Kilimani Heights",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "A-101",
      unitType: "ONE_BEDROOM",
      rentCents: 3500000,
      depositCents: 3500000,
      status: "AVAILABLE",
      amenities: ["Wi-Fi", "Parking"],
      description: "Spacious 1BR",
      imageRefs: [],
      published: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("properties").where("hasPublishedUnits", "==", true).where("archived", "==", false).get()
  );
  await assertSucceeds(unauthDb.collection("units").where("published", "==", true).get());
  await assertFails(unauthDb.collection("properties").doc("prop_priv").get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("leases").get());
  await assertFails(unauthDb.collection("payments").get());
});

test("User profile: owner CRUD succeeds, immutable fields, privilege escalation, and cross-user PII read fail", async () => {
  const now = pastDate();
  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const unverifiedDb = authedDb("unverified_uid", "unverified@example.com", false);

  // Unverified email cannot create a profile
  await assertFails(
    unverifiedDb.collection("users").doc("unverified_uid").set({
      userId: "unverified_uid",
      fullName: "Unverified User",
      email: "unverified@example.com",
      roles: ["TENANT"],
      activeRole: "TENANT",
      notifyRentDue: true,
      notifyMaintenance: true,
      notifyAnnouncements: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed email field on profile creation fails
  await assertFails(
    landlordDb.collection("users").doc(LANDLORD_UID).set({
      userId: LANDLORD_UID,
      fullName: "Wanjiku Kamau",
      email: "spoofed@example.com",
      roles: ["LANDLORD"],
      activeRole: "LANDLORD",
      notifyRentDue: true,
      notifyMaintenance: true,
      notifyAnnouncements: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("users").doc(LANDLORD_UID).set({
      userId: LANDLORD_UID,
      fullName: "Wanjiku Kamau",
      email: "owner@example.com",
      phoneNumber: "+254712345678",
      roles: ["LANDLORD"],
      activeRole: "LANDLORD",
      notifyRentDue: true,
      notifyMaintenance: true,
      notifyAnnouncements: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-assigned ADMIN role or any role addition
  await assertFails(
    landlordDb.collection("users").doc(LANDLORD_UID).update({
      roles: ["LANDLORD", "ADMIN"],
      activeRole: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable field mutations on user profile (userId, email, createdAt, suspended)
  await assertFails(
    landlordDb.collection("users").doc(LANDLORD_UID).update({
      email: "newemail@example.com",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    landlordDb.collection("users").doc(LANDLORD_UID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Reject shadow field
  await assertFails(
    landlordDb.collection("users").doc(LANDLORD_UID).update({
      fullName: "Wanjiku K.",
      ghostField: "hack",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII read/update/delete rejected
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  await assertFails(tenantDb.collection("users").doc(LANDLORD_UID).get());
  await assertFails(tenantDb.collection("users").doc(LANDLORD_UID).update({ fullName: "Hijacked", updatedAt: pastDate(500) }));
  await assertFails(tenantDb.collection("users").doc(LANDLORD_UID).delete());
  await assertFails(tenantDb.collection("users").get());

  // Owner can update and delete their own User profile
  await assertSucceeds(
    landlordDb.collection("users").doc(LANDLORD_UID).update({
      fullName: "Wanjiku Kamau-Njoroge",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(landlordDb.collection("users").doc(LANDLORD_UID).delete());
});

test("Property CRUD isolation: verified landlord can read/update/delete, unrelated user is denied", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Intruder", email: "other@example.com", roles: ["TENANT"], now });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  await assertSucceeds(
    landlordDb.collection("organizations").doc("org_iso").set({
      name: "Kileleshwa Holdings",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_iso").set({
      orgId: "org_iso",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Lavington Villas",
      category: "RESIDENTIAL_HOUSES",
      city: "Nairobi",
      neighborhood: "Lavington",
      addressLine: "James Gichuru Rd",
      description: "Townhouses",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unrelated user cannot get, update, or delete private property
  await assertFails(otherDb.collection("properties").doc("prop_iso").get());
  await assertFails(otherDb.collection("properties").doc("prop_iso").update({ name: "Hijacked", updatedAt: pastDate(500) }));
  await assertFails(otherDb.collection("properties").doc("prop_iso").delete());

  // Owner cannot mutate immutable orgId or ownerUid on property
  await assertFails(
    landlordDb.collection("properties").doc("prop_iso").update({
      ownerUid: OTHER_TENANT_UID,
      updatedAt: pastDate(500),
    })
  );

  // Owner can read, update, and delete their own property
  await assertSucceeds(landlordDb.collection("properties").where("authorizedUids", "array-contains", LANDLORD_UID).get());
  await assertSucceeds(landlordDb.collection("properties").doc("prop_iso").update({ name: "Lavington Green Villas", updatedAt: pastDate(500) }));
  await assertSucceeds(landlordDb.collection("properties").doc("prop_iso").delete());
});

test("Full RentFlow lifecycle: org -> property -> unit -> application -> lease -> invoice -> payment -> maintenance -> isolation", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Wambui", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: STAFF_UID, fullName: "John Plumber", email: "staff@example.com", roles: ["MAINTENANCE_STAFF"], now });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");
  const staffDb = authedDb(STAFF_UID, "staff@example.com");

  // 1. Organization (Landlord only)
  await assertSucceeds(
    landlordDb.collection("organizations").doc("org_1").set({
      name: "Savannah Homes Ltd",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Property (Landlord only)
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_1").set({
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Milimani Court",
      category: "APARTMENTS",
      city: "Kisumu",
      neighborhood: "Milimani",
      addressLine: "Tom Mboya Dr",
      description: "Quiet residential court",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: true,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Unit (Owner creates; Manager cannot create units)
  await assertFails(
    managerDb.collection("units").doc("unit_mgr_blocked").set({
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      propertyCity: "Kisumu",
      propertyCategory: "APARTMENTS",
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "B99",
      unitType: "TWO_BEDROOM",
      rentCents: 2800000,
      depositCents: 2800000,
      status: "AVAILABLE",
      amenities: [],
      description: "Blocked for manager",
      imageRefs: [],
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("units").doc("unit_1").set({
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      propertyCity: "Kisumu",
      propertyCategory: "APARTMENTS",
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "B2",
      unitType: "TWO_BEDROOM",
      rentCents: 2800000,
      depositCents: 2800000,
      status: "AVAILABLE",
      amenities: ["Water Tank", "Security"],
      description: "2BR unit",
      imageRefs: [],
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Rental Application (Tenant creates SUBMITTED; cannot self-approve)
  await assertSucceeds(
    tenantDb.collection("applications").doc("app_1").set({
      unitId: "unit_1",
      unitNumber: "B2",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      orgId: "org_1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      applicantUid: TENANT_UID,
      applicantName: "Brian Ochieng",
      applicantPhone: "+254722111222",
      desiredMoveInDate: "2026-12-01",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tenantDb.collection("applications").doc("app_1").update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    landlordDb.collection("applications").doc("app_1").update({
      status: "APPROVED",
      reviewerNotes: "Approved after ID check",
      updatedAt: pastDate(1000),
    })
  );

  // 5. Lease creation & Cross-tenant isolation
  const startMs = Date.now() - 86400000;
  const endMs = Date.now() + 365 * 86400000;
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_1").set({
      orgId: "org_1",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      unitId: "unit_1",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254722111222",
      rentCents: 2800000,
      depositCents: 2800000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard 12-month tenancy",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(tenantDb.collection("leases").where("tenantUid", "==", TENANT_UID).get());
  await assertFails(otherTenantDb.collection("leases").doc("lease_1").get());
  await assertFails(otherTenantDb.collection("leases").get());

  // 6. Monthly Invoice
  await assertSucceeds(
    landlordDb.collection("invoices").doc("lease_1_2026-11").set({
      invoiceNumber: "INV-202611-001",
      leaseId: "lease_1",
      orgId: "org_1",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      unitId: "unit_1",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 2800000,
      extraChargesCents: 50000,
      extraChargesNote: "Water",
      previousBalanceCents: 0,
      totalDueCents: 2850000,
      paidCents: 0,
      outstandingCents: 2850000,
      dueDateEpochMs: endMs,
      status: "UNPAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 7. Payment: tenant cannot self-verify, must submit PENDING_VERIFICATION
  await assertFails(
    tenantDb.collection("payments").doc("pay_bad").set({
      referenceCode: "UBK99999",
      leaseId: "lease_1",
      orgId: "org_1",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      unitId: "unit_1",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 2850000,
      method: "MPESA",
      simulatedCheckout: true,
      paymentDateEpochMs: startMs,
      status: "VERIFIED",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("payments").doc("pay_1").set({
      referenceCode: "SIM-UBK7721A",
      leaseId: "lease_1",
      invoiceId: "lease_1_2026-11",
      orgId: "org_1",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      unitId: "unit_1",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 1500000,
      method: "MPESA",
      simulatedCheckout: true,
      paymentDateEpochMs: startMs,
      status: "PENDING_VERIFICATION",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager verifies payment
  await assertSucceeds(
    managerDb.collection("payments").doc("pay_1").update({
      status: "VERIFIED",
      verifiedByUid: MANAGER_UID,
      receiptNumber: "RCP-2026-0001",
      allocationsSummary: "INV-202611-001: KES 15,000.00",
      updatedAt: pastDate(1000),
    })
  );

  // 8. Maintenance request & staff assignment
  await assertSucceeds(
    tenantDb.collection("maintenance_requests").doc("maint_1").set({
      orgId: "org_1",
      propertyId: "prop_1",
      propertyName: "Milimani Court",
      unitId: "unit_1",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      title: "Kitchen sink leak",
      description: "Pipe dripping under kitchen sink",
      category: "PLUMBING",
      priority: "HIGH",
      status: "SUBMITTED",
      repairCostCents: 0,
      imageRefs: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    managerDb.collection("maintenance_requests").doc("maint_1").update({
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "John Plumber",
      status: "ASSIGNED",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    staffDb.collection("maintenance_requests").doc("maint_1").update({
      status: "COMPLETED",
      repairCostCents: 250000,
      latestUpdateNote: "Replaced washer and elbow joint",
      updatedAt: pastDate(500),
    })
  );

  // 9. Audit Log immutability
  await assertSucceeds(
    landlordDb.collection("audit_logs").doc("log_1").set({
      orgId: "org_1",
      actorUid: LANDLORD_UID,
      actorName: "Wanjiku Kamau",
      action: "VERIFY_PAYMENT",
      entityType: "Payment",
      entityId: "pay_1",
      details: "Verified KES 15,000",
      createdAt: now,
    })
  );
  await assertFails(
    landlordDb.collection("audit_logs").doc("log_1").update({ details: "Tampered" })
  );
  await assertFails(landlordDb.collection("audit_logs").doc("log_1").delete());
});

test("Bootstrapped verified admin has read/manage access; unverified email admin spoof fails", async () => {
  const now = pastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedUser(ctx.firestore(), {
      uid: TENANT_UID,
      fullName: "Brian Ochieng",
      email: "brian@example.com",
      roles: ["TENANT"],
      now,
    });
  });

  // Unverified email spoof must fail
  const spoofAdminDb = authedDb("spoof_uid", "sternomolo2@gmail.com", false);
  await assertFails(spoofAdminDb.collection("users").get());

  // Verified bootstrapped admin succeeds
  const realAdminDb = authedDb(ADMIN_UID, "sternomolo2@gmail.com", true);
  await assertSucceeds(realAdminDb.collection("users").get());
});

test("Cross-organization isolation: landlords and managers are restricted to their own organization documents", async () => {
  const now = pastDate(10000);
  const ORG_A_LANDLORD = "landlord_org_a";
  const ORG_A_MANAGER = "manager_org_a";
  const ORG_B_LANDLORD = "landlord_org_b";
  const ORG_B_MANAGER = "manager_org_b";
  const ORG_B_TENANT = "tenant_org_b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: ORG_A_LANDLORD, fullName: "Org A Owner", email: "orga_owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: ORG_A_MANAGER, fullName: "Org A Manager", email: "orga_mgr@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: ORG_B_LANDLORD, fullName: "Org B Owner", email: "orgb_owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: ORG_B_MANAGER, fullName: "Org B Manager", email: "orgb_mgr@example.com", roles: ["PROPERTY_MANAGER"], now });

    await db.collection("organizations").doc("org_a").set({
      name: "Nairobi West Holdings",
      ownerUid: ORG_A_LANDLORD,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [ORG_A_LANDLORD, ORG_A_MANAGER],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("organizations").doc("org_b").set({
      name: "Mombasa Coast Realty",
      ownerUid: ORG_B_LANDLORD,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [ORG_B_LANDLORD, ORG_B_MANAGER],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_a").set({
      orgId: "org_a",
      ownerUid: ORG_A_LANDLORD,
      managerUids: [ORG_A_MANAGER],
      authorizedUids: [ORG_A_LANDLORD, ORG_A_MANAGER],
      name: "Westlands Suites",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Westlands",
      addressLine: "Ring Rd",
      description: "Org A private property",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_b").set({
      orgId: "org_b",
      ownerUid: ORG_B_LANDLORD,
      managerUids: [ORG_B_MANAGER],
      authorizedUids: [ORG_B_LANDLORD, ORG_B_MANAGER],
      name: "Nyali Breeze Villas",
      category: "RESIDENTIAL_HOUSES",
      city: "Mombasa",
      neighborhood: "Nyali",
      addressLine: "Beach Rd",
      description: "Org B private property",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_b1").set({
      propertyId: "prop_b",
      propertyName: "Nyali Breeze Villas",
      propertyCity: "Mombasa",
      propertyCategory: "RESIDENTIAL_HOUSES",
      orgId: "org_b",
      ownerUid: ORG_B_LANDLORD,
      managerUids: [ORG_B_MANAGER],
      authorizedUids: [ORG_B_LANDLORD, ORG_B_MANAGER],
      unitNumber: "V1",
      unitType: "THREE_BEDROOM",
      rentCents: 6500000,
      depositCents: 6500000,
      status: "OCCUPIED",
      amenities: ["Pool"],
      description: "Private villa",
      imageRefs: [],
      published: false,
      currentTenantUid: ORG_B_TENANT,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_b1").set({
      orgId: "org_b",
      propertyId: "prop_b",
      propertyName: "Nyali Breeze Villas",
      unitId: "unit_b1",
      unitNumber: "V1",
      ownerUid: ORG_B_LANDLORD,
      managerUids: [ORG_B_MANAGER],
      authorizedUids: [ORG_B_LANDLORD, ORG_B_MANAGER],
      tenantUid: ORG_B_TENANT,
      tenantName: "Hassan Ali",
      tenantPhone: "+254733000111",
      rentCents: 6500000,
      depositCents: 6500000,
      startDateEpochMs: Date.now() - 86400000,
      endDateEpochMs: Date.now() + 86400000 * 300,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "12-month lease",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("expenses").doc("exp_b1").set({
      orgId: "org_b",
      propertyId: "prop_b",
      propertyName: "Nyali Breeze Villas",
      ownerUid: ORG_B_LANDLORD,
      managerUids: [ORG_B_MANAGER],
      authorizedUids: [ORG_B_LANDLORD, ORG_B_MANAGER],
      category: "SECURITY",
      title: "Gate guard patrol",
      description: "Monthly night watch",
      amountCents: 1800000,
      expenseDateEpochMs: Date.now() - 3600000,
      recordedByUid: ORG_B_MANAGER,
      createdAt: now,
      updatedAt: now,
    });
  });

  const orgALandlordDb = authedDb(ORG_A_LANDLORD, "orga_owner@example.com");
  const orgAManagerDb = authedDb(ORG_A_MANAGER, "orga_mgr@example.com");
  const orgBLandlordDb = authedDb(ORG_B_LANDLORD, "orgb_owner@example.com");
  const orgBManagerDb = authedDb(ORG_B_MANAGER, "orgb_mgr@example.com");

  // Org B members can access Org B records
  await assertSucceeds(orgBLandlordDb.collection("organizations").doc("org_b").get());
  await assertSucceeds(orgBManagerDb.collection("properties").doc("prop_b").get());
  await assertSucceeds(orgBManagerDb.collection("units").doc("unit_b1").get());
  await assertSucceeds(orgBManagerDb.collection("leases").doc("lease_b1").get());
  await assertSucceeds(orgBManagerDb.collection("expenses").doc("exp_b1").get());

  // Org A Landlord & Manager CANNOT read or list Org B's organization, properties, units, leases, or expenses
  await assertFails(orgALandlordDb.collection("organizations").doc("org_b").get());
  await assertFails(orgAManagerDb.collection("organizations").doc("org_b").get());
  await assertFails(orgALandlordDb.collection("properties").doc("prop_b").get());
  await assertFails(orgAManagerDb.collection("properties").doc("prop_b").get());
  await assertFails(orgALandlordDb.collection("units").doc("unit_b1").get());
  await assertFails(orgAManagerDb.collection("leases").doc("lease_b1").get());
  await assertFails(orgALandlordDb.collection("expenses").doc("exp_b1").get());
  await assertFails(orgALandlordDb.collection("expenses").where("orgId", "==", "org_b").get());
  await assertFails(orgAManagerDb.collection("leases").where("orgId", "==", "org_b").get());

  // Org A Landlord CANNOT spoof Org B's orgId when creating a unit, expense, or announcement under Org A property
  await assertFails(
    orgALandlordDb.collection("units").doc("spoof_unit").set({
      propertyId: "prop_a",
      propertyName: "Westlands Suites",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_b",
      ownerUid: ORG_A_LANDLORD,
      managerUids: [],
      authorizedUids: [ORG_A_LANDLORD],
      unitNumber: "S1",
      unitType: "BEDSITTER",
      rentCents: 1500000,
      depositCents: 1500000,
      status: "AVAILABLE",
      amenities: [],
      description: "Spoof",
      imageRefs: [],
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    orgALandlordDb.collection("expenses").doc("spoof_exp").set({
      orgId: "org_b",
      propertyId: "prop_a",
      propertyName: "Westlands Suites",
      ownerUid: ORG_A_LANDLORD,
      managerUids: [],
      authorizedUids: [ORG_A_LANDLORD],
      category: "OTHER",
      title: "Spoof expense",
      description: "Cross-org injection attempt",
      amountCents: 50000,
      expenseDateEpochMs: Date.now() - 1000,
      recordedByUid: ORG_A_LANDLORD,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    orgALandlordDb.collection("announcements").doc("spoof_ann").set({
      orgId: "org_b",
      propertyId: "prop_a",
      propertyName: "Westlands Suites",
      ownerUid: ORG_A_LANDLORD,
      authorizedUids: [ORG_A_LANDLORD],
      targetUids: [],
      title: "Spoof notice",
      body: "Unauthorized cross-org notice",
      authorUid: ORG_A_LANDLORD,
      authorName: "Spoofer",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Instant revocation: removing Org B Manager from organizations/org_b.memberUids immediately blocks get/update
  await assertSucceeds(
    orgBLandlordDb.collection("organizations").doc("org_b").update({
      memberUids: [ORG_B_LANDLORD],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(orgBManagerDb.collection("organizations").doc("org_b").get());
  await assertFails(orgBManagerDb.collection("properties").doc("prop_b").get());
  await assertFails(orgBManagerDb.collection("units").doc("unit_b1").get());
  await assertFails(orgBManagerDb.collection("leases").doc("lease_b1").get());
  await assertFails(orgBManagerDb.collection("expenses").doc("exp_b1").get());
  await assertFails(
    orgBManagerDb.collection("expenses").doc("exp_b1").update({
      title: "Tampered after revocation",
      updatedAt: pastDate(500),
    })
  );
});

test("Property extended metadata & dual-filter orgId+authorizedUids query scoping", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_alpha").set({
      name: "Alpha Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("organizations").doc("org_beta").set({
      name: "Beta Towers",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // Reject creating property referencing non-existent organization
  await assertFails(
    landlordDb.collection("properties").doc("prop_missing_org").set({
      orgId: "org_does_not_exist",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Orphan Court",
      category: "APARTMENTS",
      city: "Nairobi",
      county: "Nairobi",
      neighborhood: "Ruaka",
      addressLine: "Limuru Rd",
      description: "Should fail",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating property with shadow field or overlong county (> 60 chars)
  await assertFails(
    landlordDb.collection("properties").doc("prop_bad_county").set({
      orgId: "org_alpha",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Bad County Court",
      category: "APARTMENTS",
      city: "Nakuru",
      county: "C".repeat(61),
      neighborhood: "Milimani",
      addressLine: "Main Rd",
      description: "Too long county",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create properties across two organizations with extended Kenyan metadata
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_alpha").set({
      orgId: "org_alpha",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Alpha Heights",
      category: "APARTMENTS",
      city: "Nairobi",
      county: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Kindaruma Rd",
      description: "24/7 borehole & backup generator",
      waterMeterNumber: "NWSC-88210",
      electricityMeterNumber: "KPLC-1420998",
      notes: "Caretaker John on site daily",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_beta").set({
      orgId: "org_beta",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Beta Arcade",
      category: "COMMERCIAL_BUILDINGS",
      city: "Eldoret",
      county: "Uasin Gishu",
      neighborhood: "CBD",
      addressLine: "Uganda Rd",
      description: "Ground floor retail",
      waterMeterNumber: "ELDOWAS-4412",
      electricityMeterNumber: "KPLC-991021",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update extended utility metadata cleanly
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_alpha").update({
      waterMeterNumber: "NWSC-88211",
      notes: "Solar water heating serviced",
      updatedAt: pastDate(500),
    })
  );

  // Dual-filter orgId + authorizedUids query returns only the active organization's property
  const alphaSnap = await assertSucceeds(
    landlordDb.collection("properties")
      .where("orgId", "==", "org_alpha")
      .where("authorizedUids", "array-contains", LANDLORD_UID)
      .get()
  );
  if (alphaSnap.size !== 1 || alphaSnap.docs[0].id !== "prop_alpha") {
    throw new Error(`Expected only prop_alpha, got ${alphaSnap.docs.map((d) => d.id).join(",")}`);
  }

  // Unrelated user attempting dual-filter query on org_alpha fails
  await assertFails(
    otherDb.collection("properties")
      .where("orgId", "==", "org_alpha")
      .where("authorizedUids", "array-contains", LANDLORD_UID)
      .get()
  );
});

test("RentalUnit CRUD scoped to parent property: create, property-scoped list, update, delete unoccupied vs occupied", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_units").set({
      name: "Mombasa Bay Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_p1").set({
      orgId: "org_units",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Tudor Court",
      category: "APARTMENTS",
      city: "Mombasa",
      county: "Mombasa",
      neighborhood: "Tudor",
      addressLine: "Tom Mboya Ave",
      description: "Ocean breeze apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_p2").set({
      orgId: "org_units",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Kizingo Suites",
      category: "APARTMENTS",
      city: "Mombasa",
      county: "Mombasa",
      neighborhood: "Kizingo",
      addressLine: "Mama Ngina Dr",
      description: "Residential suites",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // Create vacant unit under prop_p1
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_a1").set({
      propertyId: "prop_p1",
      propertyName: "Tudor Court",
      propertyCity: "Mombasa",
      propertyCategory: "APARTMENTS",
      orgId: "org_units",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "A-101",
      unitType: "ONE_BEDROOM",
      rentCents: 2500000,
      depositCents: 2500000,
      status: "AVAILABLE",
      amenities: ["Wi-Fi", "Borehole Water", "CCTV"],
      description: "First floor 1BR",
      imageRefs: [],
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create occupied unit under prop_p2
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_b1").set({
      propertyId: "prop_p2",
      propertyName: "Kizingo Suites",
      propertyCity: "Mombasa",
      propertyCategory: "APARTMENTS",
      orgId: "org_units",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "B-201",
      unitType: "TWO_BEDROOM",
      rentCents: 4500000,
      depositCents: 4500000,
      status: "OCCUPIED",
      amenities: ["Parking", "24/7 Security"],
      description: "Occupied 2BR",
      imageRefs: [],
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating unit pointing to non-existent parent property
  await assertFails(
    landlordDb.collection("units").doc("unit_orphan").set({
      propertyId: "prop_missing",
      propertyName: "Ghost Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_units",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "Z-1",
      unitType: "BEDSITTER",
      rentCents: 1200000,
      depositCents: 1200000,
      status: "AVAILABLE",
      amenities: [],
      description: "Invalid parent",
      imageRefs: [],
      published: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query for prop_p1 returns only unit_a1
  const p1Units = await assertSucceeds(
    landlordDb.collection("units")
      .where("propertyId", "==", "prop_p1")
      .where("authorizedUids", "array-contains", LANDLORD_UID)
      .get()
  );
  if (p1Units.size !== 1 || p1Units.docs[0].id !== "unit_a1") {
    throw new Error(`Expected only unit_a1 for prop_p1, got ${p1Units.docs.map((d) => d.id).join(",")}`);
  }

  // Update unit rent & amenities; reject changing immutable propertyId
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_a1").update({
      rentCents: 2750000,
      amenities: ["Wi-Fi", "Borehole Water", "Backup Generator"],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    landlordDb.collection("units").doc("unit_a1").update({
      propertyId: "prop_p2",
      updatedAt: pastDate(500),
    })
  );

  // Owner cannot delete an OCCUPIED unit, nor can unrelated user delete any unit
  await assertFails(otherDb.collection("units").doc("unit_a1").delete());
  await assertFails(landlordDb.collection("units").doc("unit_b1").delete());

  // Owner can delete an unoccupied (AVAILABLE) unit
  await assertSucceeds(landlordDb.collection("units").doc("unit_a1").delete());
});

test("Role immutability, RoleInvite atomic acceptance, and Admin role grants", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Owner", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Wambui", email: "manager@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Intruder", email: "intruder@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_rbac").set({
      name: "Westlands Realty",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const intruderDb = authedDb(OTHER_TENANT_UID, "intruder@example.com");
  const adminDb = authedDb(ADMIN_UID, "sternomolo2@gmail.com");

  // User cannot self-mutate roles or switch activeRole to an ungranted role
  await assertFails(
    managerDb.collection("users").doc(MANAGER_UID).update({
      roles: ["TENANT", "LANDLORD"],
      activeRole: "LANDLORD",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    managerDb.collection("users").doc(MANAGER_UID).update({
      activeRole: "PROPERTY_MANAGER",
      updatedAt: pastDate(1000),
    })
  );

  // Non-owner cannot create a RoleInvite for org_rbac
  await assertFails(
    intruderDb.collection("role_invites").doc("inv_bad").set({
      orgId: "org_rbac",
      orgName: "Westlands Realty",
      propertyIds: [],
      inviterUid: OTHER_TENANT_UID,
      inviterName: "Intruder",
      inviteeEmail: "intruder@example.com",
      role: "PROPERTY_MANAGER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Org owner creates a legitimate RoleInvite for manager@example.com
  await assertSucceeds(
    landlordDb.collection("role_invites").doc("inv_mgr_1").set({
      orgId: "org_rbac",
      orgName: "Westlands Realty",
      propertyIds: [],
      inviterUid: LANDLORD_UID,
      inviterName: "Owner",
      inviteeEmail: "manager@example.com",
      role: "PROPERTY_MANAGER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Wrong user (intruder) cannot read or accept Grace's invite
  await assertFails(intruderDb.collection("role_invites").doc("inv_mgr_1").get());
  await assertFails(
    intruderDb.collection("role_invites").doc("inv_mgr_1").update({
      status: "ACCEPTED",
      acceptedByUid: OTHER_TENANT_UID,
      updatedAt: pastDate(500),
    })
  );

  // Grace atomically accepts the invite via WriteBatch (invite + user profile + org memberUids)
  const batch = managerDb.batch();
  const acceptTime = pastDate(500);
  batch.update(managerDb.collection("role_invites").doc("inv_mgr_1"), {
    status: "ACCEPTED",
    acceptedByUid: MANAGER_UID,
    updatedAt: acceptTime,
  });
  batch.update(managerDb.collection("users").doc(MANAGER_UID), {
    roles: ["TENANT", "PROPERTY_MANAGER"],
    activeRole: "PROPERTY_MANAGER",
    activeOrgId: "org_rbac",
    lastAcceptedInviteId: "inv_mgr_1",
    updatedAt: acceptTime,
  });
  batch.update(managerDb.collection("organizations").doc("org_rbac"), {
    memberUids: [LANDLORD_UID, MANAGER_UID],
    updatedAt: acceptTime,
  });
  await assertSucceeds(batch.commit());

  // Grace can now switch between TENANT and PROPERTY_MANAGER (both in roles) without mutating roles
  await assertSucceeds(
    managerDb.collection("users").doc(MANAGER_UID).update({
      activeRole: "TENANT",
      updatedAt: pastDate(200),
    })
  );

  // Grace can write a self-scoped audit log for her role switch, and cannot mutate it
  await assertSucceeds(
    managerDb.collection("audit_logs").doc("log_switch_1").set({
      orgId: `user_${MANAGER_UID}`,
      actorUid: MANAGER_UID,
      actorName: "Grace Wambui",
      action: "SWITCH_ROLE",
      entityType: "UserProfile",
      entityId: MANAGER_UID,
      details: "Switched active workspace to TENANT",
      createdAt: pastDate(100),
    })
  );
  await assertFails(managerDb.collection("audit_logs").doc("log_switch_1").update({ details: "tampered" }));

  // Verified Admin can grant MAINTENANCE_STAFF role directly
  await assertSucceeds(
    adminDb.collection("users").doc(MANAGER_UID).update({
      roles: ["TENANT", "PROPERTY_MANAGER", "MAINTENANCE_STAFF"],
      updatedAt: pastDate(100),
    })
  );
});

test("Owner vs Property Manager separation on units, leases, payments, and expenses", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Owner", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Manager", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });

    await db.collection("organizations").doc("org_sep").set({
      name: "Kilimani Holdings",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_sep").set({
      orgId: "org_sep",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Acacia Suites",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Denis Pritt Rd",
      description: "Apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_sep").set({
      propertyId: "prop_sep",
      propertyName: "Acacia Suites",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_sep",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "C1",
      unitType: "ONE_BEDROOM",
      rentCents: 3000000,
      depositCents: 3000000,
      status: "AVAILABLE",
      amenities: ["Parking"],
      description: "Nice unit",
      imageRefs: [],
      published: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_sep").set({
      orgId: "org_sep",
      propertyId: "prop_sep",
      propertyName: "Acacia Suites",
      unitId: "unit_sep",
      unitNumber: "C1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254722111222",
      rentCents: 3000000,
      depositCents: 3000000,
      startDateEpochMs: Date.now() - 86400000,
      endDateEpochMs: Date.now() + 86400000 * 300,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payments").doc("pay_verified").set({
      referenceCode: "UBK11122",
      leaseId: "lease_sep",
      orgId: "org_sep",
      propertyId: "prop_sep",
      propertyName: "Acacia Suites",
      unitId: "unit_sep",
      unitNumber: "C1",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 3000000,
      method: "MPESA",
      simulatedCheckout: false,
      paymentDateEpochMs: Date.now() - 10000,
      status: "VERIFIED",
      recordedByUid: TENANT_UID,
      verifiedByUid: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("expenses").doc("exp_sep").set({
      orgId: "org_sep",
      propertyId: "prop_sep",
      propertyName: "Acacia Suites",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      category: "REPAIRS",
      title: "Gate lock replacement",
      description: "Replaced lock",
      amountCents: 450000,
      expenseDateEpochMs: Date.now() - 10000,
      recordedByUid: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");

  // Manager CAN update operational unit fields (status, amenities)
  await assertSucceeds(
    managerDb.collection("units").doc("unit_sep").update({
      status: "UNDER_MAINTENANCE",
      published: false,
      amenities: ["Parking", "CCTV"],
      updatedAt: pastDate(500),
    })
  );

  // Manager CANNOT alter unit rentCents/depositCents or delete unit
  await assertFails(
    managerDb.collection("units").doc("unit_sep").update({
      rentCents: 3500000,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(managerDb.collection("units").doc("unit_sep").delete());

  // Manager CANNOT terminate lease or alter lease rentCents
  await assertFails(
    managerDb.collection("leases").doc("lease_sep").update({
      status: "TERMINATED",
      terminationNotice: "Manager forced out",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_sep").update({
      rentCents: 4000000,
      updatedAt: pastDate(400),
    })
  );

  // Manager CANNOT reverse a verified payment or delete an expense
  await assertFails(
    managerDb.collection("payments").doc("pay_verified").update({
      status: "REVERSED",
      reversalReason: "Unauthorized reversal",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(managerDb.collection("expenses").doc("exp_sep").delete());

  // Owner CAN update pricing, reverse verified payment, terminate lease, and delete expense
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_sep").update({
      rentCents: 3200000,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    landlordDb.collection("payments").doc("pay_verified").update({
      status: "REVERSED",
      reversalReason: "Bank bounce confirmed by owner",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_sep").update({
      status: "TERMINATED",
      terminationNotice: "Mutual end of term",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(landlordDb.collection("expenses").doc("exp_sep").delete());
});

test("Verified Role Enforcement: Tenant/Staff cannot invoke Landlord/Manager operations; Staff cannot access unassigned tickets", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Owner", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Tenant", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: STAFF_UID, fullName: "Staff", email: "staff@example.com", roles: ["MAINTENANCE_STAFF"], now });
    await seedUser(db, { uid: OTHER_STAFF_UID, fullName: "Other Staff", email: "staff2@example.com", roles: ["MAINTENANCE_STAFF"], now });

    await db.collection("organizations").doc("org_role_gate").set({
      name: "Karen Villas",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, STAFF_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_gate").set({
      orgId: "org_role_gate",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID, STAFF_UID],
      name: "Karen Court",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Karen",
      addressLine: "Langata Rd",
      description: "Secure court",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: true,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_gate").set({
      propertyId: "prop_gate",
      propertyName: "Karen Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_role_gate",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "K1",
      unitType: "ONE_BEDROOM",
      rentCents: 2000000,
      depositCents: 2000000,
      status: "AVAILABLE",
      amenities: [],
      description: "1BR",
      imageRefs: [],
      published: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("maintenance_requests").doc("maint_gate").set({
      orgId: "org_role_gate",
      propertyId: "prop_gate",
      propertyName: "Karen Court",
      unitId: "unit_gate",
      unitNumber: "K1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Tenant",
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "Staff",
      title: "Broken window latch",
      description: "Latch snapped",
      category: "DOORS_WINDOWS",
      priority: "MEDIUM",
      status: "ASSIGNED",
      repairCostCents: 0,
      imageRefs: [],
      createdAt: now,
      updatedAt: now,
    });
  });

  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const staffDb = authedDb(STAFF_UID, "staff@example.com");
  const otherStaffDb = authedDb(OTHER_STAFF_UID, "staff2@example.com");

  // Tenant-only user CANNOT create an organization or property even claiming own UID
  await assertFails(
    tenantDb.collection("organizations").doc("org_rogue_tenant").set({
      name: "Rogue Org",
      ownerUid: TENANT_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [TENANT_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Maintenance Staff CANNOT create an organization, read/update property, or publish an announcement even if listed in authorizedUids
  await assertFails(
    staffDb.collection("organizations").doc("org_rogue_staff").set({
      name: "Rogue Staff Org",
      ownerUid: STAFF_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [STAFF_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    staffDb.collection("properties").doc("prop_gate").update({
      totalUnitsCount: 99,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    staffDb.collection("announcements").doc("ann_rogue_staff").set({
      orgId: "org_role_gate",
      propertyId: "prop_gate",
      propertyName: "Karen Court",
      ownerUid: LANDLORD_UID,
      authorizedUids: [LANDLORD_UID, STAFF_UID],
      targetUids: [TENANT_UID],
      title: "Fake Notice",
      body: "Staff cannot broadcast announcements",
      authorUid: STAFF_UID,
      authorName: "Staff",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff-only user CANNOT submit a tenant rental application
  await assertFails(
    staffDb.collection("applications").doc("app_staff_bad").set({
      unitId: "unit_gate",
      unitNumber: "K1",
      propertyId: "prop_gate",
      propertyName: "Karen Court",
      orgId: "org_role_gate",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      applicantUid: STAFF_UID,
      applicantName: "Staff",
      applicantPhone: "+254711000999",
      desiredMoveInDate: "2026-12-01",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unassigned staff CANNOT read or update maint_gate
  await assertFails(otherStaffDb.collection("maintenance_requests").doc("maint_gate").get());
  await assertFails(
    otherStaffDb.collection("maintenance_requests").doc("maint_gate").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );

  // Assigned staff CANNOT mutate immutable title, category, or tenantUid on maintenance ticket
  await assertFails(
    staffDb.collection("maintenance_requests").doc("maint_gate").update({
      title: "Altered Title",
      status: "IN_PROGRESS",
      updatedAt: pastDate(500),
    })
  );
});

test("Account and organization suspension locks down all member reads and writes while Admin retains access", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Owner", email: "owner@example.com", roles: ["LANDLORD"], suspended: false, now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Suspended Manager", email: "mgr_susp@example.com", roles: ["PROPERTY_MANAGER"], suspended: true, now });

    await db.collection("organizations").doc("org_susp").set({
      name: "Suspended Holdings",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_susp").set({
      orgId: "org_susp",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Frozen Estate",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "South B",
      addressLine: "Mombasa Rd",
      description: "Under suspension",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const suspendedManagerDb = authedDb(MANAGER_UID, "mgr_susp@example.com");
  const adminDb = authedDb(ADMIN_UID, "sternomolo2@gmail.com");

  // Suspended manager can read their own profile (to display suspension banner) but cannot update profile or read orgs/properties
  await assertSucceeds(suspendedManagerDb.collection("users").doc(MANAGER_UID).get());
  await assertFails(
    suspendedManagerDb.collection("users").doc(MANAGER_UID).update({
      fullName: "Unsuspend Attempt",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(suspendedManagerDb.collection("organizations").doc("org_susp").get());
  await assertFails(suspendedManagerDb.collection("properties").doc("prop_susp").get());

  // Active landlord cannot mutate or create properties under a suspended organization
  await assertFails(
    landlordDb.collection("organizations").doc("org_susp").update({
      name: "Rename While Suspended",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    landlordDb.collection("properties").doc("prop_susp").update({
      name: "Edit While Org Suspended",
      updatedAt: pastDate(500),
    })
  );

  // Admin can reinstate the organization, restoring landlord writes
  await assertSucceeds(
    adminDb.collection("organizations").doc("org_susp").update({
      suspended: false,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_susp").update({
      name: "Restored Estate",
      updatedAt: pastDate(200),
    })
  );
});

test("FCM device tokens: owner CRUD succeeds, cross-user access, unverified email, and tampered payloads fail", async () => {
  const now = pastDate();
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);
  const unverifiedDb = authedDb("unverified_fcm", "unv@example.com", false);

  const tokenDocRef = tenantDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").doc("tok_hash_abc123");
  const validPayload = {
    userId: TENANT_UID,
    token: "fcm_sample_token_value_1234567890",
    platform: "ANDROID",
    notifyMaintenance: true,
    activeRole: "TENANT",
    appVersion: "1.0",
    createdAt: now,
    updatedAt: now,
  };

  // Unverified email cannot write FCM token
  await assertFails(
    unverifiedDb.collection("users").doc("unverified_fcm").collection("fcm_tokens").doc("tok_hash_unv")
      .set({ ...validPayload, userId: "unverified_fcm" })
  );

  // Cross-user write rejected
  await assertFails(
    otherDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").doc("tok_hash_abc123").set(validPayload)
  );

  // Invalid short token rejected
  await assertFails(tokenDocRef.set({ ...validPayload, token: "short" }));

  // Owner create succeeds
  await assertSucceeds(tokenDocRef.set(validPayload));

  // Cross-user read/list/delete rejected
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").doc("tok_hash_abc123").get());
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").get());
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").doc("tok_hash_abc123").delete());

  // Owner list & partial update succeed (including notifyRentDue)
  await assertSucceeds(tenantDb.collection("users").doc(TENANT_UID).collection("fcm_tokens").get());
  await assertSucceeds(
    tokenDocRef.update({
      notifyMaintenance: false,
      notifyRentDue: true,
      activeRole: "LANDLORD",
      updatedAt: pastDate(500),
    })
  );

  // Invalid non-bool notifyRentDue rejected
  await assertFails(
    tokenDocRef.update({
      notifyRentDue: "yes",
      updatedAt: pastDate(450),
    })
  );

  // Immutable userId / createdAt tamper rejected
  await assertFails(
    tokenDocRef.update({
      userId: OTHER_TENANT_UID,
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    tokenDocRef.update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Owner delete succeeds on sign-out
  await assertSucceeds(tokenDocRef.delete());
});

test("Saved listings bookmarks: owner create/read/delete succeeds, update and cross-user access denied", async () => {
  const now = pastDate();
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);

  const savedRef = tenantDb.collection("users").doc(TENANT_UID).collection("saved_units").doc("unit_saved_1");
  const validSaved = {
    unitId: "unit_saved_1",
    propertyId: "prop_saved_1",
    propertyName: "Kilimani Heights",
    unitNumber: "A4",
    rentCents: 3500000,
    savedAt: now,
  };

  // Cross-user write rejected
  await assertFails(
    otherDb.collection("users").doc(TENANT_UID).collection("saved_units").doc("unit_saved_1").set(validSaved)
  );

  // Mismatched unitId rejected
  await assertFails(
    savedRef.set({ ...validSaved, unitId: "different_unit" })
  );

  // Owner create & list succeed
  await assertSucceeds(savedRef.set(validSaved));
  await assertSucceeds(tenantDb.collection("users").doc(TENANT_UID).collection("saved_units").get());

  // Cross-user read/list/delete rejected
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("saved_units").doc("unit_saved_1").get());
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("saved_units").get());
  await assertFails(otherDb.collection("users").doc(TENANT_UID).collection("saved_units").doc("unit_saved_1").delete());

  // Updates are immutable (delete + recreate instead)
  await assertFails(savedRef.update({ rentCents: 4000000 }));

  // Owner delete succeeds
  await assertSucceeds(savedRef.delete());
});

test("Verified landlord anti-spoofing, M-Pesa settings, invoice reminders, and listing scam reporting", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const adminDb = authedDb(ADMIN_UID, "sternomolo2@gmail.com", true);

  // Landlord CANNOT self-verify on organization creation
  await assertFails(
    landlordDb.collection("organizations").doc("org_spoof").set({
      name: "Fake Verified Ltd",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      verified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Landlord creates unverified organization with M-Pesa Paybill/Till
  await assertSucceeds(
    landlordDb.collection("organizations").doc("org_ke").set({
      name: "Nairobi Homes Ltd",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      verified: false,
      mpesaPaybill: "522522",
      mpesaTill: "814920",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Landlord CANNOT toggle verified=true on update
  await assertFails(
    landlordDb.collection("organizations").doc("org_ke").update({
      verified: true,
      updatedAt: pastDate(500),
    })
  );

  // Landlord CANNOT create a property claiming landlordVerified=true before admin verifies org
  await assertFails(
    landlordDb.collection("properties").doc("prop_spoof").set({
      orgId: "org_ke",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Spoofed Court",
      category: "APARTMENTS",
      city: "Nairobi",
      county: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Argwings Kodhek Rd",
      description: "Test",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 0,
      occupiedUnitsCount: 0,
      landlordVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin verifies the organization
  await assertSucceeds(
    adminDb.collection("organizations").doc("org_ke").update({
      verified: true,
      verifiedAtEpochMs: Date.now() - 1000,
      verifiedByUid: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );

  // Now landlord CAN create verified property and unit with M-Pesa instructions
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_ke").set({
      orgId: "org_ke",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Kilimani Ridge",
      category: "APARTMENTS",
      city: "Nairobi",
      county: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Lenana Rd",
      description: "Verified apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: true,
      totalUnitsCount: 1,
      occupiedUnitsCount: 0,
      landlordVerified: true,
      mpesaPaybill: "522522",
      mpesaAccountPrefix: "KR-",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("units").doc("unit_ke_1").set({
      propertyId: "prop_ke",
      propertyName: "Kilimani Ridge",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_ke",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "A1",
      unitType: "ONE_BEDROOM",
      rentCents: 3200000,
      depositCents: 3200000,
      status: "AVAILABLE",
      amenities: ["CCTV", "Borehole"],
      description: "Spacious 1BR",
      imageRefs: [],
      published: true,
      landlordVerified: true,
      mpesaPaybill: "522522",
      mpesaAccountPrefix: "KR-",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tenant can report a suspicious listing in reported_issues
  await assertSucceeds(
    tenantDb.collection("reported_issues").doc("scam_rep_1").set({
      reporterUid: TENANT_UID,
      reporterName: "Brian Ochieng",
      orgId: "org_ke",
      category: "LISTING_SCAM",
      title: "Suspicious deposit request on Unit A1",
      description: "Asked for mobile money deposit prior to physical viewing.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tenant cannot resolve their own report; Admin can resolve
  await assertFails(
    tenantDb.collection("reported_issues").doc("scam_rep_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("reported_issues").doc("scam_rep_1").update({
      status: "RESOLVED",
      adminNotes: "Reviewed and verified owner identity.",
      updatedAt: pastDate(200),
    })
  );

  // Seed lease & invoice, verify landlord can update reminder metadata
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("leases").doc("lease_ke_1").set({
      orgId: "org_ke",
      propertyId: "prop_ke",
      propertyName: "Kilimani Ridge",
      unitId: "unit_ke_1",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3200000,
      depositCents: 3200000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard KE lease",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("invoices").doc("inv_ke_1").set({
      invoiceNumber: "INV-202611-A1",
      leaseId: "lease_ke_1",
      orgId: "org_ke",
      propertyId: "prop_ke",
      propertyName: "Kilimani Ridge",
      unitId: "unit_ke_1",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 3200000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 3200000,
      paidCents: 0,
      outstandingCents: 3200000,
      dueDateEpochMs: Date.now() - 86400000,
      status: "OVERDUE",
      createdAt: now,
      updatedAt: now,
    });
  });

  await assertSucceeds(
    landlordDb.collection("invoices").doc("inv_ke_1").update({
      lastReminderSentEpochMs: Date.now() - 1000,
      reminderCount: 1,
      updatedAt: pastDate(100),
    })
  );
});

test("SavedPaymentMethod: owner CRUD with Kenya Paybill/Till validation, cross-user isolation, and Payment channel metadata", async () => {
  const now = pastDate(5000);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);
  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"] });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Mercy Wambui", email: "other@example.com", roles: ["TENANT"] });
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"] });
  });

  // Valid Kenya M-Pesa Paybill (5-7 digits, non-zero leading + accountReference)
  await assertSucceeds(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_paybill").set({
      userId: TENANT_UID,
      label: "KCB Rent Paybill",
      channelType: "MPESA_PAYBILL",
      roleScope: "TENANT",
      paybillNumber: "522522",
      accountReference: "KH-A101",
      defaultMethod: true,
      smsVerified: true,
      smsSampleRef: "UBK7X92M10",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Kenya M-Pesa Till (Buy Goods)
  await assertSucceeds(
    landlordDb.collection("users").doc(LANDLORD_UID).collection("payment_methods").doc("pm_till").set({
      userId: LANDLORD_UID,
      label: "Westlands Buy Goods Till",
      channelType: "MPESA_TILL",
      roleScope: "LANDLORD",
      tillNumber: "882211",
      defaultMethod: true,
      smsVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid shortcodes: 4 digits, 8 digits, leading zero, or Paybill without accountReference
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_bad_short").set({
      userId: TENANT_UID,
      label: "Too Short Paybill",
      channelType: "MPESA_PAYBILL",
      roleScope: "TENANT",
      paybillNumber: "1234",
      accountReference: "A101",
      defaultMethod: false,
      smsVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_bad_zero").set({
      userId: TENANT_UID,
      label: "Leading Zero Till",
      channelType: "MPESA_TILL",
      roleScope: "TENANT",
      tillNumber: "012345",
      defaultMethod: false,
      smsVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_missing_acc").set({
      userId: TENANT_UID,
      label: "Missing Account Paybill",
      channelType: "MPESA_PAYBILL",
      roleScope: "TENANT",
      paybillNumber: "522522",
      defaultMethod: false,
      smsVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can list & update defaultMethod; cross-user read/write/delete is denied
  await assertSucceeds(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").get()
  );
  await assertSucceeds(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_paybill").update({
      defaultMethod: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    otherTenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").get()
  );
  await assertFails(
    otherTenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_paybill").delete()
  );
  await assertSucceeds(
    tenantDb.collection("users").doc(TENANT_UID).collection("payment_methods").doc("pm_paybill").delete()
  );

  // Payment creation with optional paymentMethodId / paymentChannelType / paymentShortcode succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("organizations").doc("org_pm").set({
      name: "Kilimani Homes",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_pm").set({
      orgId: "org_pm",
      propertyId: "prop_pm",
      propertyName: "Kilimani Ridge",
      unitId: "unit_pm",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3000000,
      depositCents: 3000000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard KE lease",
      createdAt: now,
      updatedAt: now,
    });
  });

  await assertSucceeds(
    tenantDb.collection("payments").doc("pay_ke_1").set({
      referenceCode: "UBK7X92M10",
      leaseId: "lease_pm",
      orgId: "org_pm",
      propertyId: "prop_pm",
      propertyName: "Kilimani Ridge",
      unitId: "unit_pm",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 3000000,
      method: "MPESA",
      paymentMethodId: "pm_paybill",
      paymentChannelType: "MPESA_PAYBILL",
      paymentShortcode: "522522",
      simulatedCheckout: false,
      paymentDateEpochMs: Date.now() - 2000,
      status: "PENDING_VERIFICATION",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("MpesaReceipt: owner CRUD, strict tx code & status validation, cross-user isolation, and Payment SMS verification update", async () => {
  const now = pastDate(6000);
  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"] });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"] });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Mercy Wambui", email: "other@example.com", roles: ["TENANT"] });
    await db.collection("organizations").doc("org_sms").set({
      name: "Kilimani Homes",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_sms").set({
      orgId: "org_sms",
      propertyId: "prop_sms",
      propertyName: "Kilimani Ridge",
      unitId: "unit_sms",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3000000,
      depositCents: 3000000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard KE lease",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payments").doc("pay_sms_pending").set({
      referenceCode: "UBK7X92M10",
      leaseId: "lease_sms",
      orgId: "org_sms",
      propertyId: "prop_sms",
      propertyName: "Kilimani Ridge",
      unitId: "unit_sms",
      unitNumber: "A1",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 3000000,
      method: "MPESA",
      simulatedCheckout: false,
      paymentDateEpochMs: Date.now() - 4000,
      status: "PENDING_VERIFICATION",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordReceiptRef = landlordDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").doc("mpesa_UBK7X92M10");
  const validReceipt = {
    userId: LANDLORD_UID,
    transactionCode: "UBK7X92M10",
    amountCents: 3000000,
    direction: "INCOMING_RECEIVED",
    counterpartyName: "BRIAN OCHIENG",
    counterpartyPhone: "+254712345678",
    captureSource: "NOTIFICATION",
    status: "STAGED",
    rawSnippet: "UBK7X92M10 Confirmed. You have received Ksh30,000.00 from BRIAN OCHIENG 0712345678.",
    transactionTimestampMs: Date.now() - 3000,
    createdAt: now,
    updatedAt: now,
  };

  // Reject invalid transactionCode (not 10 uppercase alphanumeric)
  await assertFails(
    landlordReceiptRef.set({ ...validReceipt, transactionCode: "SHORT123" })
  );
  // Reject non-positive amount
  await assertFails(
    landlordReceiptRef.set({ ...validReceipt, amountCents: 0 })
  );
  // Reject cross-user write
  await assertFails(
    tenantDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").doc("mpesa_UBK7X92M10").set(validReceipt)
  );

  // Owner create & list succeed
  await assertSucceeds(landlordReceiptRef.set(validReceipt));
  await assertSucceeds(landlordDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").get());

  // Cross-user read/list/delete denied
  await assertFails(otherTenantDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").doc("mpesa_UBK7X92M10").get());
  await assertFails(otherTenantDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").get());
  await assertFails(otherTenantDb.collection("users").doc(LANDLORD_UID).collection("mpesa_receipts").doc("mpesa_UBK7X92M10").delete());

  // Reject tampering immutable transactionCode or amountCents on update
  await assertFails(
    landlordReceiptRef.update({
      amountCents: 4000000,
      updatedAt: pastDate(500),
    })
  );

  // Owner can mark receipt RECONCILED and verify matching Payment with MPESA_SMS_MATCH metadata
  await assertSucceeds(
    landlordReceiptRef.update({
      status: "RECONCILED",
      matchedPaymentId: "pay_sms_pending",
      matchedLeaseId: "lease_sms",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    landlordDb.collection("payments").doc("pay_sms_pending").update({
      status: "VERIFIED",
      verifiedByUid: LANDLORD_UID,
      verificationSource: "MPESA_SMS_MATCH",
      matchedReceiptId: "mpesa_UBK7X92M10",
      receiptNumber: "RCP-12345678",
      allocationsSummary: "Allocated KES 30,000",
      updatedAt: pastDate(300),
    })
  );

  // Tenant cannot spoof verificationSource to self-verify a Payment
  await assertFails(
    tenantDb.collection("payments").doc("pay_sms_pending").update({
      status: "VERIFIED",
      verificationSource: "MPESA_SMS_MATCH",
      updatedAt: pastDate(200),
    })
  );
});

test("Property & Unit building geolocation: paired coordinates, Kenya equator allowance, (0,0) & out-of-range rejection, and owner updates", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await db.collection("organizations").doc("org_loc").set({
      name: "Kilimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);

  const baseProp = {
    orgId: "org_loc",
    ownerUid: LANDLORD_UID,
    managerUids: [],
    authorizedUids: [LANDLORD_UID],
    name: "Argwings Court",
    category: "APARTMENTS",
    city: "Nairobi",
    county: "Nairobi",
    neighborhood: "Kilimani",
    addressLine: "Argwings Kodhek Rd",
    description: "Modern apartments",
    imageRefs: [],
    archived: false,
    hasPublishedUnits: true,
    totalUnitsCount: 1,
    occupiedUnitsCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Reject unpaired coordinate (latitude without longitude)
  await assertFails(
    landlordDb.collection("properties").doc("prop_bad_pair").set({
      ...baseProp,
      latitude: -1.2896,
    })
  );

  // Reject Null Island (0.0, 0.0)
  await assertFails(
    landlordDb.collection("properties").doc("prop_null_island").set({
      ...baseProp,
      latitude: 0.0,
      longitude: 0.0,
    })
  );

  // Reject out-of-bounds latitude (> 90)
  await assertFails(
    landlordDb.collection("properties").doc("prop_oob_lat").set({
      ...baseProp,
      latitude: 95.0,
      longitude: 36.82,
    })
  );

  // Allow Kenya equator coordinates (latitude 0.0 with non-zero longitude)
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_equator").set({
      ...baseProp,
      name: "Nanyuki Equator Suites",
      city: "Nanyuki",
      latitude: 0.0,
      longitude: 37.0740,
      formattedAddress: "Nanyuki, Laikipia, Kenya",
      locationVerified: true,
    })
  );

  // Valid Nairobi pin create + unit create + coordinate update propagation
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_loc").set({
      ...baseProp,
      latitude: -1.2896,
      longitude: 36.7831,
      formattedAddress: "Argwings Kodhek Rd, Kilimani, Nairobi",
      placeId: "ChIJNairobiKilimani123",
      locationVerified: true,
    })
  );

  await assertSucceeds(
    landlordDb.collection("units").doc("unit_loc").set({
      propertyId: "prop_loc",
      propertyName: "Argwings Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_loc",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "A1",
      unitType: "ONE_BEDROOM",
      rentCents: 3500000,
      depositCents: 3500000,
      status: "AVAILABLE",
      amenities: ["Wi-Fi"],
      description: "Bright 1BR",
      imageRefs: [],
      published: true,
      latitude: -1.2896,
      longitude: 36.7831,
      formattedAddress: "Argwings Kodhek Rd, Kilimani, Nairobi",
      locationVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner updates building pin and propagates coordinates to child unit
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_loc").update({
      latitude: -1.2901,
      longitude: 36.7842,
      formattedAddress: "Yaya Centre Area, Kilimani, Nairobi",
      placeId: "ChIJUpdatedPlace",
      locationVerified: true,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_loc").update({
      latitude: -1.2901,
      longitude: 36.7842,
      formattedAddress: "Yaya Centre Area, Kilimani, Nairobi",
      locationVerified: true,
      updatedAt: pastDate(300),
    })
  );

  // Tenant cannot tamper with unit or property location
  await assertFails(
    tenantDb.collection("properties").doc("prop_loc").update({
      latitude: -1.3000,
      longitude: 36.8000,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    tenantDb.collection("units").doc("unit_loc").update({
      latitude: -1.3000,
      longitude: 36.8000,
      updatedAt: pastDate(200),
    })
  );
});

test("Move-in checklists & deposit settlements: role permissions, KES math invariant, tenant review/dispute, payout rules, and immutable locks", async () => {
  const now = pastDate(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Wambui", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });
    await db.collection("organizations").doc("org_handover").set({
      name: "Kilimani Homes",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_handover").set({
      orgId: "org_handover",
      propertyId: "prop_h1",
      propertyName: "Kilimani Ridge",
      unitId: "unit_h1",
      unitNumber: "C4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3000000,
      depositCents: 3000000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 200000,
      termsSummary: "Standard KE lease",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const managerDb = authedDb(MANAGER_UID, "manager@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);

  const checklistRef = landlordDb.collection("move_in_checklists").doc("cl_lease_handover");
  const baseChecklist = {
    leaseId: "lease_handover",
    orgId: "org_handover",
    propertyId: "prop_h1",
    propertyName: "Kilimani Ridge",
    unitId: "unit_h1",
    unitNumber: "C4",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    status: "DRAFT",
    inspectionDateEpochMs: Date.now() - 1000,
    waterMeterReading: "WM-1024",
    electricityMeterReading: "KPLC-5541",
    keysHandedOverCount: 3,
    items: [
      { itemId: "living_walls", area: "Living Room", label: "Walls & Paint", condition: "GOOD", notes: "" },
    ],
    imageRefs: [],
    createdByUid: LANDLORD_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Tenant cannot create a move-in checklist
  await assertFails(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").set({
      ...baseChecklist,
      createdByUid: TENANT_UID,
    })
  );

  // Landlord creates DRAFT checklist, then assigned manager sends for tenant review
  await assertSucceeds(checklistRef.set(baseChecklist));
  await assertSucceeds(
    managerDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "PENDING_TENANT_REVIEW",
      landlordNotes: "Freshly painted before handover",
      updatedAt: pastDate(700),
    })
  );

  // Other unrelated user denied read & write
  await assertFails(otherDb.collection("move_in_checklists").doc("cl_lease_handover").get());
  await assertFails(otherDb.collection("move_in_checklists").doc("cl_lease_handover").update({ status: "DISPUTED", updatedAt: pastDate(600) }));

  // Tenant cannot dispute without an explanation note
  await assertFails(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "DISPUTED",
      updatedAt: pastDate(600),
    })
  );

  // Tenant disputes with valid note
  await assertSucceeds(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "DISPUTED",
      tenantResponseNote: "Bathroom mirror has a small crack on bottom corner.",
      updatedAt: pastDate(550),
    })
  );

  // Landlord updates checklist and re-submits for sign-off
  await assertSucceeds(
    checklistRef.update({
      status: "PENDING_TENANT_REVIEW",
      landlordNotes: "Mirror crack noted; tenant not liable.",
      updatedAt: pastDate(500),
    })
  );

  // Tenant cannot tamper with items/keys when acknowledging
  await assertFails(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "ACKNOWLEDGED",
      keysHandedOverCount: 1,
      acknowledgedByUid: TENANT_UID,
      acknowledgedAtEpochMs: Date.now(),
      updatedAt: pastDate(450),
    })
  );

  // Tenant signs off cleanly
  await assertSucceeds(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "ACKNOWLEDGED",
      tenantResponseNote: "Confirmed and accepted.",
      acknowledgedByUid: TENANT_UID,
      acknowledgedAtEpochMs: Date.now(),
      updatedAt: pastDate(400),
    })
  );

  // Signed-off checklist is permanently locked against landlord and tenant edits
  await assertFails(
    checklistRef.update({
      landlordNotes: "Tampering after sign-off",
      updatedAt: pastDate(350),
    })
  );
  await assertFails(
    tenantDb.collection("move_in_checklists").doc("cl_lease_handover").update({
      status: "DISPUTED",
      tenantResponseNote: "Late dispute",
      updatedAt: pastDate(350),
    })
  );

  // --- Deposit Settlement Tests ---
  const settlementRef = landlordDb.collection("deposit_settlements").doc("ds_lease_handover");
  const validSettlement = {
    leaseId: "lease_handover",
    orgId: "org_handover",
    propertyId: "prop_h1",
    propertyName: "Kilimani Ridge",
    unitId: "unit_h1",
    unitNumber: "C4",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    depositHeldCents: 3000000,
    arrearsIncludedCents: 200000,
    creditAppliedCents: 200000,
    deductions: [
      { id: "ded_1", category: "CLEANING", description: "Deep cleaning", amountCents: 300000 },
    ],
    deductionsTotalCents: 300000,
    netRefundCents: 2700000,
    balanceOwedCents: 0,
    moveOutDateEpochMs: Date.now(),
    waterMeterFinal: "WM-1180",
    electricityMeterFinal: "KPLC-6002",
    keysReturnedCount: 3,
    imageRefs: [],
    status: "ISSUED",
    refundMethod: "MPESA",
    createdByUid: LANDLORD_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Reject settlement with invalid KES arithmetic invariant
  await assertFails(
    landlordDb.collection("deposit_settlements").doc("ds_bad_math").set({
      ...validSettlement,
      netRefundCents: 2999900,
    })
  );

  // Reject creating directly in SETTLED state
  await assertFails(
    landlordDb.collection("deposit_settlements").doc("ds_premature").set({
      ...validSettlement,
      status: "SETTLED",
    })
  );

  // Landlord creates & issues valid settlement
  await assertSucceeds(settlementRef.set(validSettlement));

  // Tenant disputes without reason -> rejected
  await assertFails(
    tenantDb.collection("deposit_settlements").doc("ds_lease_handover").update({
      status: "DISPUTED",
      updatedAt: pastDate(300),
    })
  );

  // Tenant disputes with reason -> succeeds
  await assertSucceeds(
    tenantDb.collection("deposit_settlements").doc("ds_lease_handover").update({
      status: "DISPUTED",
      tenantResponseNote: "Unit was left spotless on handover.",
      updatedAt: pastDate(250),
    })
  );

  // Landlord lowers deduction & re-issues
  await assertSucceeds(
    settlementRef.update({
      deductions: [{ id: "ded_1", category: "CLEANING", description: "Window track cleaning", amountCents: 100000 }],
      deductionsTotalCents: 100000,
      netRefundCents: 2900000,
      balanceOwedCents: 0,
      status: "ISSUED",
      updatedAt: pastDate(200),
    })
  );

  // Tenant approves updated statement
  await assertSucceeds(
    tenantDb.collection("deposit_settlements").doc("ds_lease_handover").update({
      status: "APPROVED",
      tenantResponseNote: "Agreed.",
      updatedAt: pastDate(150),
    })
  );

  // Settling with netRefundCents > 0 without refundReferenceCode fails
  await assertFails(
    settlementRef.update({
      status: "SETTLED",
      refundMethod: "MPESA",
      settledByUid: LANDLORD_UID,
      settledAtEpochMs: Date.now(),
      updatedAt: pastDate(100),
    })
  );

  // Settling with valid payout method and reference code succeeds
  await assertSucceeds(
    settlementRef.update({
      status: "SETTLED",
      refundMethod: "MPESA",
      refundReferenceCode: "UBL9K22M88",
      settledByUid: LANDLORD_UID,
      settledAtEpochMs: Date.now(),
      updatedAt: pastDate(50),
    })
  );

  // Once SETTLED, document is locked and immutable
  await assertFails(
    settlementRef.update({
      deductionsTotalCents: 200000,
      netRefundCents: 2800000,
      updatedAt: pastDate(10),
    })
  );
  await assertFails(
    tenantDb.collection("deposit_settlements").doc("ds_lease_handover").update({
      status: "DISPUTED",
      tenantResponseNote: "Cannot reopen",
      updatedAt: pastDate(10),
    })
  );
});

test("Move-in condition checklists (room-by-room): role permissions, grouped rooms, draft delete, tenant remarks, and ACKNOWLEDGED lock", async () => {
  const now = pastDate(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Wambui", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });
    await db.collection("organizations").doc("org_mcc").set({
      name: "Kilimani Homes",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_mcc").set({
      orgId: "org_mcc",
      propertyId: "prop_mcc",
      propertyName: "Kilimani Ridge",
      unitId: "unit_mcc",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3500000,
      depositCents: 3500000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard KE lease",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const managerDb = authedDb(MANAGER_UID, "manager@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);
  const otherDb = authedDb(OTHER_TENANT_UID, "other@example.com", true);

  const mccRef = landlordDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc");
  const sampleRooms = [
    {
      roomId: "room_living",
      roomName: "Living Room",
      roomRemarks: "Freshly painted",
      items: [
        {
          itemId: "living_walls",
          label: "Walls & Ceiling",
          status: "GOOD",
          imageRefs: ["data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ=="],
          landlordRemarks: "No scuffs",
          tenantRemarks: "",
        },
      ],
    },
    {
      roomId: "room_kitchen",
      roomName: "Kitchen",
      roomRemarks: "",
      items: [
        {
          itemId: "kitchen_sink",
          label: "Sink & Mixer",
          status: "FAIR",
          imageRefs: [],
          landlordRemarks: "Minor water mark near tap",
          tenantRemarks: "",
        },
      ],
    },
  ];

  const baseMcc = {
    leaseId: "lease_mcc",
    orgId: "org_mcc",
    propertyId: "prop_mcc",
    propertyName: "Kilimani Ridge",
    unitId: "unit_mcc",
    unitNumber: "B2",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    status: "DRAFT",
    inspectionDateEpochMs: Date.now() - 1000,
    waterMeterReading: "WM-301",
    electricityMeterReading: "KPLC-882",
    keysHandedOverCount: 3,
    rooms: sampleRooms,
    landlordSummary: "Initial handover inspection",
    createdByUid: LANDLORD_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Tenant cannot create, and empty rooms are rejected
  await assertFails(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").set({
      ...baseMcc,
      createdByUid: TENANT_UID,
    })
  );
  await assertFails(
    mccRef.set({
      ...baseMcc,
      rooms: [],
    })
  );

  // Landlord creates DRAFT, owner can delete DRAFT, then re-creates
  await assertSucceeds(mccRef.set(baseMcc));
  await assertFails(managerDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").delete());
  await assertSucceeds(mccRef.delete());
  await assertSucceeds(mccRef.set(baseMcc));

  // Manager submits for tenant sign-off
  await assertSucceeds(
    managerDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "PENDING_TENANT_REVIEW",
      landlordSummary: "Ready for tenant walkthrough",
      updatedAt: pastDate(700),
    })
  );

  // Non-DRAFT cannot be deleted by owner; unrelated user cannot read/write
  await assertFails(mccRef.delete());
  await assertFails(otherDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").get());
  await assertFails(
    otherDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "DISPUTED",
      tenantSummary: "Unauthorized",
      updatedAt: pastDate(650),
    })
  );

  // Tenant cannot change room count or keysHandedOverCount during review, nor dispute without summary
  await assertFails(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "DISPUTED",
      updatedAt: pastDate(600),
    })
  );
  await assertFails(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "DISPUTED",
      tenantSummary: "Trying to drop a room",
      rooms: [sampleRooms[0]],
      updatedAt: pastDate(600),
    })
  );
  await assertFails(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "ACKNOWLEDGED",
      keysHandedOverCount: 1,
      acknowledgedByUid: TENANT_UID,
      acknowledgedAtEpochMs: Date.now(),
      updatedAt: pastDate(600),
    })
  );

  // Tenant records per-item tenantRemarks and disputes cleanly
  const roomsWithTenantRemarks = sampleRooms.map((r, idx) =>
    idx === 1
      ? {
          ...r,
          items: r.items.map((it) => ({
            ...it,
            tenantRemarks: "Sink trap drips slightly when cold tap runs full.",
          })),
        }
      : r
  );
  await assertSucceeds(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "DISPUTED",
      rooms: roomsWithTenantRemarks,
      tenantSummary: "Noted kitchen sink drip on inspection.",
      updatedAt: pastDate(550),
    })
  );

  // Landlord updates remarks and re-submits for tenant acknowledgement
  await assertSucceeds(
    mccRef.update({
      status: "PENDING_TENANT_REVIEW",
      landlordSummary: "Plumber scheduled; pre-existing sink drip noted.",
      updatedAt: pastDate(500),
    })
  );

  // Tenant signs off -> ACKNOWLEDGED
  await assertSucceeds(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "ACKNOWLEDGED",
      rooms: roomsWithTenantRemarks,
      tenantSummary: "Agreed and signed off.",
      acknowledgedByUid: TENANT_UID,
      acknowledgedAtEpochMs: Date.now(),
      updatedAt: pastDate(400),
    })
  );

  // Permanently locked once ACKNOWLEDGED
  await assertFails(
    mccRef.update({
      landlordSummary: "Post-signoff edit attempt",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_mcc").update({
      status: "DISPUTED",
      tenantSummary: "Cannot reopen after sign-off",
      updatedAt: pastDate(300),
    })
  );
});

test("Dual-party digital signatures: atomic checklist + lease sign-off, spoofing rejection, and mutual lock", async () => {
  const now = pastDate(8000);
  const validPngSig = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });
    await db.collection("organizations").doc("org_sig").set({
      name: "Signature Homes",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_sig").set({
      orgId: "org_sig",
      propertyId: "prop_sig",
      propertyName: "Lavington Court",
      unitId: "unit_sig",
      unitNumber: "C4",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 4500000,
      depositCents: 4500000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 864000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "12-month tenancy agreement.",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com", true);
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com", true);

  const landlordLeaseRef = landlordDb.collection("leases").doc("lease_sig");
  const landlordMccRef = landlordDb.collection("move_in_condition_checklists").doc("mcc_lease_sig");
  const tenantLeaseRef = tenantDb.collection("leases").doc("lease_sig");
  const tenantMccRef = tenantDb.collection("move_in_condition_checklists").doc("mcc_lease_sig");

  const landlordSig = {
    signerUid: LANDLORD_UID,
    signerName: "Wanjiku Kamau",
    signerRole: "LANDLORD",
    signedAtEpochMs: Date.now(),
    signatureImageRef: validPngSig,
    coversInspectionReport: true,
    coversLeaseReport: true,
  };

  const tenantSig = {
    signerUid: TENANT_UID,
    signerName: "Brian Ochieng",
    signerRole: "TENANT",
    signedAtEpochMs: Date.now(),
    signatureImageRef: validPngSig,
    coversInspectionReport: true,
    coversLeaseReport: true,
  };

  const baseChecklist = {
    leaseId: "lease_sig",
    orgId: "org_sig",
    propertyId: "prop_sig",
    propertyName: "Lavington Court",
    unitId: "unit_sig",
    unitNumber: "C4",
    ownerUid: LANDLORD_UID,
    managerUids: [],
    authorizedUids: [LANDLORD_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    status: "PENDING_TENANT_REVIEW",
    inspectionDateEpochMs: Date.now() - 500,
    waterMeterReading: "WM-500",
    electricityMeterReading: "KPLC-500",
    keysHandedOverCount: 2,
    rooms: [
      {
        roomId: "room_living",
        roomName: "Living Room",
        roomRemarks: "",
        items: [
          {
            itemId: "living_walls",
            label: "Walls & Ceiling",
            status: "GOOD",
            imageRefs: [],
            landlordRemarks: "Fresh paint",
            tenantRemarks: "",
          },
        ],
      },
    ],
    landlordSummary: "Signed and ready for tenant.",
    landlordSignature: landlordSig,
    createdByUid: LANDLORD_UID,
    createdAt: now,
    updatedAt: pastDate(700),
  };

  // Spoofed signerUid or invalid non-image signature payload must be rejected
  await assertFails(
    landlordMccRef.set({
      ...baseChecklist,
      landlordSignature: { ...landlordSig, signerUid: TENANT_UID },
    })
  );
  await assertFails(
    landlordMccRef.set({
      ...baseChecklist,
      landlordSignature: { ...landlordSig, signatureImageRef: "https://evil.example/sig.png" },
    })
  );

  // Landlord cannot pre-forge tenantSignature at creation
  await assertFails(
    landlordMccRef.set({
      ...baseChecklist,
      tenantSignature: tenantSig,
    })
  );

  // Landlord commits checklist + lease landlordSignature atomically
  const landlordBatch = landlordDb.batch();
  landlordBatch.set(landlordMccRef, baseChecklist);
  landlordBatch.update(landlordLeaseRef, {
    landlordSignature: landlordSig,
    signedChecklistId: "mcc_lease_sig",
    updatedAt: pastDate(700),
  });
  await assertSucceeds(landlordBatch.commit());

  // Tenant cannot attach tenantSignature onto Lease standalone without atomic ACKNOWLEDGED checklist batch
  await assertFails(
    tenantLeaseRef.update({
      tenantSignature: tenantSig,
      signedChecklistId: "mcc_lease_sig",
      updatedAt: pastDate(600),
    })
  );

  // Tenant cannot attach tenantSignature on a DISPUTED checklist
  await assertFails(
    tenantMccRef.update({
      status: "DISPUTED",
      tenantSummary: "Window latch loose",
      tenantSignature: tenantSig,
      updatedAt: pastDate(550),
    })
  );

  // Tenant counter-signs both checklist and lease atomically in one batch
  const tenantBatch = tenantDb.batch();
  tenantBatch.update(tenantMccRef, {
    status: "ACKNOWLEDGED",
    tenantSummary: "Reviewed and signed.",
    acknowledgedByUid: TENANT_UID,
    acknowledgedAtEpochMs: Date.now(),
    tenantSignature: tenantSig,
    updatedAt: pastDate(500),
  });
  tenantBatch.update(tenantLeaseRef, {
    tenantSignature: tenantSig,
    signedChecklistId: "mcc_lease_sig",
    updatedAt: pastDate(500),
  });
  await assertSucceeds(tenantBatch.commit());

  // Mutual lock: Landlord cannot alter lease termsSummary or signatures after mutual sign-off
  await assertFails(
    landlordLeaseRef.update({
      termsSummary: "Tampered terms after tenant signed",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    landlordLeaseRef.update({
      landlordSignature: { ...landlordSig, signerName: "Tampered Name" },
      updatedAt: pastDate(400),
    })
  );
  // Landlord CAN still lawfully terminate the lease later without touching signatures/terms
  await assertSucceeds(
    landlordLeaseRef.update({
      status: "TERMINATED",
      terminationNotice: "Mutual end of tenancy notice",
      updatedAt: pastDate(300),
    })
  );
});

test("Scanned documents vault: landlord/manager CRUD, tenant receipt upload, visibility gating, and cross-user isolation", async () => {
  const now = pastDate(10000);
  const sampleJpegDataUri =
    "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Wambui", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_scan").set({
      name: "Kilimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("properties").doc("prop_scan").set({
      orgId: "org_scan",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Argwings Court",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Argwings Kodhek Rd",
      description: "Apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: true,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("units").doc("unit_scan").set({
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_scan",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "A-01",
      unitType: "TWO_BEDROOM",
      rentCents: 4500000,
      depositCents: 4500000,
      status: "OCCUPIED",
      amenities: ["Parking"],
      description: "2BR unit",
      imageRefs: [],
      published: false,
      currentTenantUid: TENANT_UID,
      currentLeaseId: "lease_scan",
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("leases").doc("lease_scan").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 4500000,
      depositCents: 4500000,
      startDateEpochMs: Date.now() - 86400000,
      endDateEpochMs: Date.now() + 86400000 * 365,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "12-month standard tenancy agreement.",
      createdAt: now,
      updatedAt: now,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // 1. Landlord uploads a tenant-visible LEASE_AGREEMENT
  await assertSucceeds(
    landlordDb.collection("scanned_documents").doc("doc_lease_1").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_scan",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "LEASE_AGREEMENT",
      title: "Signed 2026 Lease Agreement",
      notes: "Scanned at handover",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: [sampleJpegDataUri, sampleJpegDataUri],
      extractedReference: "LSE-2026-A01",
      extractedAmountCents: 4500000,
      extractedDateText: "2026-11-01",
      extractedSummary: "12-month lease for Unit A-01",
      aiExtracted: true,
      tenantVisible: true,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Manager uploads an internal EXPENSE_RECEIPT (tenantVisible: false)
  await assertSucceeds(
    managerDb.collection("scanned_documents").doc("doc_expense_1").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_scan",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      expenseId: "exp_1",
      documentType: "EXPENSE_RECEIPT",
      title: "Plumbing Repair Invoice",
      filterMode: "BLACK_AND_WHITE",
      pageImageRefs: [sampleJpegDataUri],
      extractedReference: "INV-9981",
      extractedAmountCents: 350000,
      aiExtracted: true,
      tenantVisible: false,
      uploadedByUid: MANAGER_UID,
      uploadedByName: "Grace Wambui",
      uploadedByRole: "PROPERTY_MANAGER",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Reject non-JPEG pageImageRefs or oversized/empty pages
  await assertFails(
    landlordDb.collection("scanned_documents").doc("doc_bad_img").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      documentType: "OTHER",
      title: "Bad Image Format",
      filterMode: "ORIGINAL",
      pageImageRefs: ["https://evil.example/leak.png"],
      aiExtracted: false,
      tenantVisible: false,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Tenant can upload PAYMENT_RECEIPT tied to their lease, but CANNOT upload LEASE_AGREEMENT or hide tenantVisible
  await assertSucceeds(
    tenantDb.collection("scanned_documents").doc("doc_tenant_rcp").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_scan",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      paymentId: "pay_scan_1",
      documentType: "PAYMENT_RECEIPT",
      title: "November Rent Bank Slip",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: [sampleJpegDataUri],
      extractedReference: "UBK8812XYZ",
      extractedAmountCents: 4500000,
      aiExtracted: true,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    tenantDb.collection("scanned_documents").doc("doc_tenant_forged_lease").set({
      orgId: "org_scan",
      propertyId: "prop_scan",
      propertyName: "Argwings Court",
      unitId: "unit_scan",
      unitNumber: "A-01",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_scan",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "LEASE_AGREEMENT",
      title: "Self-forged lease",
      filterMode: "ORIGINAL",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. Organization query & Tenant dual-filter query alignment
  const orgDocs = await assertSucceeds(
    landlordDb.collection("scanned_documents")
      .where("orgId", "==", "org_scan")
      .where("authorizedUids", "array-contains", LANDLORD_UID)
      .get()
  );
  if (orgDocs.size !== 3) {
    throw new Error(`Expected 3 scanned docs for org_scan, got ${orgDocs.size}`);
  }

  const tenantDocs = await assertSucceeds(
    tenantDb.collection("scanned_documents")
      .where("tenantUid", "==", TENANT_UID)
      .where("tenantVisible", "==", true)
      .get()
  );
  if (tenantDocs.size !== 2) {
    throw new Error(`Expected 2 visible docs for tenant, got ${tenantDocs.size}`);
  }

  // Tenant CANNOT read hidden EXPENSE_RECEIPT or list without tenantVisible == true
  await assertFails(tenantDb.collection("scanned_documents").doc("doc_expense_1").get());
  await assertFails(tenantDb.collection("scanned_documents").where("tenantUid", "==", TENANT_UID).get());

  // Unrelated user & unauthenticated user are blocked completely
  await assertFails(unauthDb.collection("scanned_documents").doc("doc_lease_1").get());
  await assertFails(otherTenantDb.collection("scanned_documents").doc("doc_lease_1").get());
  await assertFails(
    otherTenantDb.collection("scanned_documents")
      .where("tenantUid", "==", TENANT_UID)
      .where("tenantVisible", "==", true)
      .get()
  );

  // 6. Metadata updates: landlord/manager can update title/notes/tenantVisible; immutable fields & tenant updates fail
  await assertSucceeds(
    landlordDb.collection("scanned_documents").doc("doc_lease_1").update({
      title: "Signed 2026 Lease Agreement (Verified)",
      tenantVisible: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    landlordDb.collection("scanned_documents").doc("doc_lease_1").update({
      pageImageRefs: [sampleJpegDataUri],
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    tenantDb.collection("scanned_documents").doc("doc_tenant_rcp").update({
      title: "Tenant edit attempt",
      updatedAt: pastDate(400),
    })
  );

  // 7. Delete rules: tenant can delete own receipt, cannot delete landlord's lease; landlord/owner can delete org docs
  await assertFails(tenantDb.collection("scanned_documents").doc("doc_lease_1").delete());
  await assertSucceeds(tenantDb.collection("scanned_documents").doc("doc_tenant_rcp").delete());
  await assertSucceeds(landlordDb.collection("scanned_documents").doc("doc_expense_1").delete());
  await assertSucceeds(landlordDb.collection("scanned_documents").doc("doc_lease_1").delete());
});

test("Account-wide scanned_documents vault (ACCOUNT_VAULT): tenant & landlord leases/receipts, ML Kit OCR metadata, strict owner isolation", async () => {
  const now = pastDate(2000);
  const sampleJpegDataUri =
    "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=";
  const STAFF_UID = "staff_vault_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, {
      uid: TENANT_UID,
      fullName: "Brian Ochieng",
      email: "tenant@example.com",
      roles: ["TENANT"],
      now,
    });
    await seedUser(db, {
      uid: LANDLORD_UID,
      fullName: "Wanjiku Kamau",
      email: "owner@example.com",
      roles: ["LANDLORD"],
      now,
    });
    await seedUser(db, {
      uid: OTHER_TENANT_UID,
      fullName: "Lucy Akinyi",
      email: "other@example.com",
      roles: ["TENANT"],
      now,
    });
    await seedUser(db, {
      uid: STAFF_UID,
      fullName: "Peter Mwangi",
      email: "staff@example.com",
      roles: ["MAINTENANCE_STAFF"],
      now,
    });
  });

  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const landlordDb = authedDb(LANDLORD_UID, "owner@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");
  const staffDb = authedDb(STAFF_UID, "staff@example.com");
  const unverifiedTenantDb = authedDb(TENANT_UID, "tenant@example.com", false);

  // 1. Tenant with no active lease/unit/org can save a LEASE_AGREEMENT and PAYMENT_RECEIPT in ACCOUNT_VAULT
  await assertSucceeds(
    tenantDb.collection("scanned_documents").doc("acct_tenant_lease_1").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: TENANT_UID,
      managerUids: [],
      authorizedUids: [TENANT_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "LEASE_AGREEMENT",
      title: "Signed 2026 Kilimani Lease",
      notes: "Digitized via ML Kit Document Scanner",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: [sampleJpegDataUri],
      extractedReference: "LSE-2026-KLM",
      extractedAmountCents: 4500000,
      extractedDateText: "2026-11-01",
      extractedSummary: "Lease Agreement • KES 45,000.00",
      aiExtracted: true,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("scanned_documents").doc("acct_tenant_receipt_1").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: TENANT_UID,
      managerUids: [],
      authorizedUids: [TENANT_UID],
      tenantUid: TENANT_UID,
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "PAYMENT_RECEIPT",
      title: "M-Pesa Rent Receipt",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: [sampleJpegDataUri],
      extractedReference: "UBK8812XYZ",
      extractedAmountCents: 4500000,
      aiExtracted: true,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Landlord & maintenance staff can save personal receipts in ACCOUNT_VAULT
  await assertSucceeds(
    landlordDb.collection("scanned_documents").doc("acct_landlord_exp_1").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "EXPENSE_RECEIPT",
      title: "Hardware Plumbing Voucher",
      filterMode: "BLACK_AND_WHITE",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: true,
      tenantVisible: false,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    staffDb.collection("scanned_documents").doc("acct_staff_doc_1").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: STAFF_UID,
      managerUids: [],
      authorizedUids: [STAFF_UID],
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "NONE",
      documentType: "OTHER",
      title: "Tool Purchase Receipt",
      filterMode: "ORIGINAL",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: false,
      tenantVisible: false,
      uploadedByUid: STAFF_UID,
      uploadedByName: "Peter Mwangi",
      uploadedByRole: "MAINTENANCE_STAFF",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Account-vault validation rejects sharing, non-empty orgId, tampered ownerUid, or unverified email
  await assertFails(
    tenantDb.collection("scanned_documents").doc("acct_bad_shared").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: TENANT_UID,
      managerUids: [],
      authorizedUids: [TENANT_UID, LANDLORD_UID],
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "LEASE_AGREEMENT",
      title: "Invalid Shared Account Doc",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tenantDb.collection("scanned_documents").doc("acct_bad_org").set({
      orgId: "org_fake",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: TENANT_UID,
      managerUids: [],
      authorizedUids: [TENANT_UID],
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "PAYMENT_RECEIPT",
      title: "Fake Org Injection",
      filterMode: "ORIGINAL",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unverifiedTenantDb.collection("scanned_documents").doc("acct_unverified").set({
      orgId: "",
      propertyId: "",
      propertyName: "",
      unitId: "",
      unitNumber: "",
      ownerUid: TENANT_UID,
      managerUids: [],
      authorizedUids: [TENANT_UID],
      storageScope: "ACCOUNT_VAULT",
      ocrSource: "ML_KIT",
      documentType: "PAYMENT_RECEIPT",
      title: "Unverified Account Doc",
      filterMode: "ORIGINAL",
      pageImageRefs: [sampleJpegDataUri],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: TENANT_UID,
      uploadedByName: "Brian Ochieng",
      uploadedByRole: "TENANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Query parity & strict isolation: owner can list own ACCOUNT_VAULT docs; other users blocked
  const tenantAccountDocs = await assertSucceeds(
    tenantDb.collection("scanned_documents")
      .where("ownerUid", "==", TENANT_UID)
      .where("storageScope", "==", "ACCOUNT_VAULT")
      .get()
  );
  if (tenantAccountDocs.size !== 2) {
    throw new Error(`Expected 2 ACCOUNT_VAULT docs for tenant, got ${tenantAccountDocs.size}`);
  }
  await assertFails(landlordDb.collection("scanned_documents").doc("acct_tenant_lease_1").get());
  await assertFails(otherTenantDb.collection("scanned_documents").doc("acct_tenant_lease_1").get());
  await assertFails(
    landlordDb.collection("scanned_documents")
      .where("ownerUid", "==", TENANT_UID)
      .where("storageScope", "==", "ACCOUNT_VAULT")
      .get()
  );

  // 5. Update title/notes & delete own ACCOUNT_VAULT doc; cross-user update/delete fails
  await assertSucceeds(
    tenantDb.collection("scanned_documents").doc("acct_tenant_lease_1").update({
      title: "Signed 2026 Kilimani Lease (Verified)",
      notes: "Checked all pages",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    landlordDb.collection("scanned_documents").doc("acct_tenant_lease_1").update({
      title: "Landlord hijack",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(landlordDb.collection("scanned_documents").doc("acct_tenant_lease_1").delete());
  await assertSucceeds(tenantDb.collection("scanned_documents").doc("acct_tenant_lease_1").delete());
  await assertSucceeds(staffDb.collection("scanned_documents").doc("acct_staff_doc_1").delete());
});

test("Automated lease renewals and late fees: RBAC, tenant renewal offer response, and owner-only fee waiver", async () => {
  const now = pastDate(5000);
  const startMs = Date.now() - 335 * 86400000;
  const endMs = Date.now() + 20 * 86400000;
  const extendedEndMs = Date.now() + 385 * 86400000;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, {
      uid: LANDLORD_UID,
      fullName: "Wanjiku Kamau",
      email: "landlord@example.com",
      roles: ["LANDLORD"],
      now,
    });
    await seedUser(db, {
      uid: MANAGER_UID,
      fullName: "Grace Wambui",
      email: "manager@example.com",
      roles: ["PROPERTY_MANAGER"],
      now,
    });
    await seedUser(db, {
      uid: TENANT_UID,
      fullName: "Brian Ochieng",
      email: "tenant@example.com",
      roles: ["TENANT"],
      now,
    });
    await seedUser(db, {
      uid: OTHER_TENANT_UID,
      fullName: "Other Tenant",
      email: "other@example.com",
      roles: ["TENANT"],
      now,
    });
    await db.collection("organizations").doc("org_auto").set({
      name: "Nairobi Prime Holdings",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_auto").set({
      orgId: "org_auto",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Riverside Lofts",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Westlands",
      addressLine: "Riverside Dr",
      description: "Modern suites",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_auto").set({
      propertyId: "prop_auto",
      propertyName: "Riverside Lofts",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_auto",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "R-102",
      unitType: "TWO_BEDROOM",
      rentCents: 5000000,
      depositCents: 5000000,
      status: "OCCUPIED",
      amenities: ["Parking"],
      description: "2BR unit",
      imageRefs: [],
      published: false,
      currentTenantUid: TENANT_UID,
      currentLeaseId: "lease_auto_1",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "landlord@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // 1. Landlord creates lease with automation policy fields
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_auto_1").set({
      orgId: "org_auto",
      propertyId: "prop_auto",
      propertyName: "Riverside Lofts",
      unitId: "unit_auto",
      unitNumber: "R-102",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 5000000,
      depositCents: 5000000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard 12-month agreement",
      renewalMode: "OFFER",
      renewalLeadDays: 30,
      renewalDurationMonths: 12,
      escalationType: "PERCENT",
      escalationPercent: 5.0,
      escalationFixedCents: 0,
      gracePeriodDays: 5,
      lateFeePercent: 5.0,
      lateFeeEnabled: true,
      renewalOfferStatus: "NONE",
      lastRenewalProcessedForEndMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range automation fields (lateFeePercent > 50)
  await assertFails(
    landlordDb.collection("leases").doc("lease_auto_1").update({
      lateFeePercent: 75.0,
      updatedAt: pastDate(2000),
    })
  );

  // 2. Owner can update pricing/escalation/late-fee fields; Manager CANNOT
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_auto_1").update({
      escalationPercent: 6.0,
      gracePeriodDays: 7,
      lateFeePercent: 4.5,
      updatedAt: pastDate(1900),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_auto_1").update({
      escalationPercent: 10.0,
      updatedAt: pastDate(1800),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_auto_1").update({
      rentCents: 5500000,
      updatedAt: pastDate(1800),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_auto_1").update({
      lateFeePercent: 2.0,
      updatedAt: pastDate(1800),
    })
  );

  // 3. Manager CAN update renewalMode / renewalLeadDays / renewalDurationMonths and dispatch a PENDING offer
  await assertSucceeds(
    managerDb.collection("leases").doc("lease_auto_1").update({
      renewalMode: "OFFER",
      renewalLeadDays: 45,
      renewalDurationMonths: 12,
      renewalOfferStatus: "PENDING",
      offeredRentCents: 5300000,
      offeredEndDateEpochMs: extendedEndMs,
      renewalOfferedAtEpochMs: Date.now() - 10000,
      lastRenewalProcessedForEndMs: endMs,
      updatedAt: pastDate(1700),
    })
  );

  // 4. Tenant CANNOT accept with tampered rent or endDate, or impersonation by another tenant
  await assertFails(
    otherTenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "ACCEPTED",
      renewalRespondedAtEpochMs: Date.now() - 5000,
      rentCents: 5300000,
      endDateEpochMs: extendedEndMs,
      updatedAt: pastDate(1600),
    })
  );
  await assertFails(
    tenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "ACCEPTED",
      renewalRespondedAtEpochMs: Date.now() - 5000,
      rentCents: 1000000,
      endDateEpochMs: extendedEndMs,
      updatedAt: pastDate(1600),
    })
  );
  await assertFails(
    tenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "ACCEPTED",
      renewalRespondedAtEpochMs: Date.now() - 5000,
      rentCents: 5300000,
      endDateEpochMs: extendedEndMs + 99999999,
      updatedAt: pastDate(1600),
    })
  );

  // Tenant CAN accept PENDING offer with exact offeredRentCents and offeredEndDateEpochMs
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "ACCEPTED",
      renewalRespondedAtEpochMs: Date.now() - 5000,
      renewalResponseNote: "Happy to renew for another 12 months.",
      rentCents: 5300000,
      endDateEpochMs: extendedEndMs,
      status: "ACTIVE",
      updatedAt: pastDate(1500),
    })
  );

  // Once ACCEPTED, tenant CANNOT re-accept or decline
  await assertFails(
    tenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "DECLINED",
      renewalRespondedAtEpochMs: Date.now() - 4000,
      updatedAt: pastDate(1400),
    })
  );

  // Re-dispatch a PENDING offer so tenant decline flow is also verified
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "PENDING",
      offeredRentCents: 5500000,
      offeredEndDateEpochMs: extendedEndMs + 365 * 86400000,
      renewalOfferedAtEpochMs: Date.now() - 3000,
      updatedAt: pastDate(1300),
    })
  );
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_auto_1").update({
      renewalOfferStatus: "DECLINED",
      renewalRespondedAtEpochMs: Date.now() - 2000,
      renewalResponseNote: "Rent increase is too steep.",
      updatedAt: pastDate(1200),
    })
  );

  // 5. Invoices: create with gracePeriodEndsEpochMs, manager CAN assess late fee, ONLY owner can waive late fee
  const dueMs = Date.now() - 10 * 86400000;
  const graceEndsMs = dueMs + 5 * 86400000;
  await assertSucceeds(
    landlordDb.collection("invoices").doc("inv_auto_1").set({
      invoiceNumber: "INV-202611-R102",
      leaseId: "lease_auto_1",
      orgId: "org_auto",
      propertyId: "prop_auto",
      propertyName: "Riverside Lofts",
      unitId: "unit_auto",
      unitNumber: "R-102",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 5000000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 5000000,
      paidCents: 0,
      outstandingCents: 5000000,
      dueDateEpochMs: dueMs,
      gracePeriodEndsEpochMs: graceEndsMs,
      status: "UNPAID",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager assesses 4.5% late fee (225,000 cents)
  await assertSucceeds(
    managerDb.collection("invoices").doc("inv_auto_1").update({
      lateFeeCents: 225000,
      lateFeeRatePercent: 4.5,
      lateFeeAppliedAtEpochMs: Date.now() - 1000,
      gracePeriodEndsEpochMs: graceEndsMs,
      totalDueCents: 5225000,
      outstandingCents: 5225000,
      status: "OVERDUE",
      updatedAt: pastDate(900),
    })
  );

  // Manager CANNOT waive a late fee (owner-only)
  await assertFails(
    managerDb.collection("invoices").doc("inv_auto_1").update({
      lateFeeWaived: true,
      lateFeeWaivedReason: "Goodwill gesture",
      lateFeeWaivedAtEpochMs: Date.now() - 500,
      totalDueCents: 5000000,
      outstandingCents: 5000000,
      updatedAt: pastDate(800),
    })
  );

  // Tenant CANNOT waive their own late fee
  await assertFails(
    tenantDb.collection("invoices").doc("inv_auto_1").update({
      lateFeeWaived: true,
      lateFeeWaivedReason: "Self waive",
      lateFeeWaivedAtEpochMs: Date.now() - 500,
      updatedAt: pastDate(800),
    })
  );

  // Owner CAN waive late fee and recalculate totals
  await assertSucceeds(
    landlordDb.collection("invoices").doc("inv_auto_1").update({
      lateFeeWaived: true,
      lateFeeWaivedReason: "Approved extension due to bank delay",
      lateFeeWaivedAtEpochMs: Date.now() - 400,
      totalDueCents: 5000000,
      outstandingCents: 5000000,
      updatedAt: pastDate(700),
    })
  );
});

test("Lease Move-Out Notice & Automated Monthly Billing: notice lifecycle, owner settings, manager review, and prorated invoices", async () => {
  const rulesUnitPath = require.resolve("@firebase/rules-unit-testing");
  const firebaseCompat = require(require.resolve("firebase/compat/app", { paths: [rulesUnitPath] }));
  require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitPath] }));
  const deleteFieldVal = firebaseCompat.firestore.FieldValue.delete();

  const now = pastDate(50000);
  const startMs = Date.now() - 180 * 86400000;
  const endMs = Date.now() + 120 * 86400000;
  const requestedMoveOutMs = Date.now() + 40 * 86400000;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, {
      uid: LANDLORD_UID,
      fullName: "Wanjiku Kamau",
      email: "landlord@example.com",
      roles: ["LANDLORD"],
      now,
    });
    await seedUser(db, {
      uid: MANAGER_UID,
      fullName: "Grace Njeri",
      email: "manager@example.com",
      roles: ["PROPERTY_MANAGER"],
      now,
    });
    await seedUser(db, {
      uid: TENANT_UID,
      fullName: "Brian Ochieng",
      email: "tenant@example.com",
      roles: ["TENANT"],
      now,
    });
    await seedUser(db, {
      uid: OTHER_TENANT_UID,
      fullName: "Other Tenant",
      email: "other@example.com",
      roles: ["TENANT"],
      now,
    });
    await db.collection("organizations").doc("org_notice").set({
      name: "Kilimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_notice").set({
      orgId: "org_notice",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Kilimani Court",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Denis Pritt Rd",
      description: "Quiet residential suites",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_notice").set({
      propertyId: "prop_notice",
      propertyName: "Kilimani Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_notice",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "K-204",
      unitType: "ONE_BEDROOM",
      rentCents: 4000000,
      depositCents: 4000000,
      status: "OCCUPIED",
      amenities: ["Backup Generator"],
      description: "1BR apartment",
      imageRefs: [],
      published: false,
      currentTenantUid: TENANT_UID,
      currentLeaseId: "lease_notice_1",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "landlord@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // 1. Landlord creates lease with notice & auto-billing defaults
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_notice_1").set({
      orgId: "org_notice",
      propertyId: "prop_notice",
      propertyName: "Kilimani Court",
      unitId: "unit_notice",
      unitNumber: "K-204",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 4000000,
      depositCents: 4000000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard 12-month tenancy",
      noticePeriodDays: 30,
      autoBillingEnabled: true,
      billingLeadDays: 5,
      moveOutNoticeStatus: "NONE",
      renewalOfferStatus: "PENDING",
      offeredRentCents: 4200000,
      offeredEndDateEpochMs: endMs + 365 * 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range noticePeriodDays and billingLeadDays
  await assertFails(
    landlordDb.collection("leases").doc("lease_notice_1").update({
      noticePeriodDays: 0,
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    landlordDb.collection("leases").doc("lease_notice_1").update({
      billingLeadDays: 16,
      updatedAt: pastDate(4000),
    })
  );

  // 2. Manager CANNOT change owner-only noticePeriodDays, autoBillingEnabled, or billingLeadDays
  await assertFails(
    managerDb.collection("leases").doc("lease_notice_1").update({
      noticePeriodDays: 45,
      updatedAt: pastDate(3900),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_notice_1").update({
      autoBillingEnabled: false,
      updatedAt: pastDate(3900),
    })
  );
  await assertFails(
    managerDb.collection("leases").doc("lease_notice_1").update({
      billingLeadDays: 7,
      updatedAt: pastDate(3900),
    })
  );

  // Owner CAN update notice & auto-billing config
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_notice_1").update({
      noticePeriodDays: 30,
      autoBillingEnabled: true,
      billingLeadDays: 6,
      updatedAt: pastDate(3800),
    })
  );

  // 3. Another tenant CANNOT submit move-out notice; actual tenant CANNOT alter billing/rent fields
  await assertFails(
    otherTenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs,
      moveOutNoticeSubmittedAtMs: Date.now() - 10000,
      moveOutNoticeReason: "Relocating for work",
      updatedAt: pastDate(3700),
    })
  );
  await assertFails(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs,
      moveOutNoticeSubmittedAtMs: Date.now() - 10000,
      noticePeriodDays: 7,
      updatedAt: pastDate(3700),
    })
  );

  // Tenant CAN submit move-out notice
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs,
      moveOutNoticeSubmittedAtMs: Date.now() - 9000,
      moveOutNoticeReason: "Relocating to Mombasa",
      updatedAt: pastDate(3600),
    })
  );

  // Tenant CAN withdraw a SUBMITTED notice, then re-submit
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "WITHDRAWN",
      updatedAt: pastDate(3500),
    })
  );
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs,
      moveOutNoticeSubmittedAtMs: Date.now() - 8000,
      moveOutNoticeReason: "Confirmed relocation date",
      updatedAt: pastDate(3400),
    })
  );

  // 4. Property Manager CAN decline the move-out notice
  await assertSucceeds(
    managerDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "DECLINED",
      moveOutNoticeReviewedAtMs: Date.now() - 7000,
      moveOutNoticeResponseNote: "Please select an end-of-month handover slot.",
      updatedAt: pastDate(3300),
    })
  );

  // Tenant CANNOT resubmit after DECLINED without clearing review fields
  await assertFails(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs + 5 * 86400000,
      moveOutNoticeSubmittedAtMs: Date.now() - 6000,
      moveOutNoticeReason: "Updated to end of month",
      updatedAt: pastDate(3200),
    })
  );

  // Tenant CAN resubmit when deleting moveOutNoticeReviewedAtMs and moveOutNoticeResponseNote
  await assertSucceeds(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "SUBMITTED",
      requestedMoveOutEpochMs: requestedMoveOutMs + 5 * 86400000,
      moveOutNoticeSubmittedAtMs: Date.now() - 5000,
      moveOutNoticeReason: "Updated to end of month",
      moveOutNoticeReviewedAtMs: deleteFieldVal,
      moveOutNoticeResponseNote: deleteFieldVal,
      updatedAt: pastDate(3100),
    })
  );

  // 5. Manager CAN acknowledge move-out notice and reset pending renewalOfferStatus to NONE
  await assertSucceeds(
    managerDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "ACKNOWLEDGED",
      requestedMoveOutEpochMs: requestedMoveOutMs + 5 * 86400000,
      moveOutNoticeReviewedAtMs: Date.now() - 4000,
      moveOutNoticeResponseNote: "Inspection scheduled at 10:00 AM.",
      renewalOfferStatus: "NONE",
      updatedAt: pastDate(3000),
    })
  );

  // Once ACKNOWLEDGED, tenant CANNOT withdraw or re-submit
  await assertFails(
    tenantDb.collection("leases").doc("lease_notice_1").update({
      moveOutNoticeStatus: "WITHDRAWN",
      updatedAt: pastDate(2900),
    })
  );

  // 6. Prorated monthly invoice creation succeeds within bounds and rejects invalid prorationNote
  const dueMs = Date.now() + 3 * 86400000;
  await assertSucceeds(
    managerDb.collection("invoices").doc("lease_notice_1_2026-11").set({
      invoiceNumber: "INV-202611-K204",
      leaseId: "lease_notice_1",
      orgId: "org_notice",
      propertyId: "prop_notice",
      propertyName: "Kilimani Court",
      unitId: "unit_notice",
      unitNumber: "K-204",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 2000000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 2000000,
      paidCents: 0,
      outstandingCents: 2000000,
      dueDateEpochMs: dueMs,
      gracePeriodEndsEpochMs: dueMs + 5 * 86400000,
      status: "UNPAID",
      prorated: true,
      prorationNote: "Prorated 15/30 days (move-out 15 Nov 2026)",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    landlordDb.collection("invoices").doc("lease_notice_1_2026-12").set({
      invoiceNumber: "INV-202612-K204",
      leaseId: "lease_notice_1",
      orgId: "org_notice",
      propertyId: "prop_notice",
      propertyName: "Kilimani Court",
      unitId: "unit_notice",
      unitNumber: "K-204",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-12",
      rentCents: 2000000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 2000000,
      paidCents: 0,
      outstandingCents: 2000000,
      dueDateEpochMs: dueMs,
      status: "UNPAID",
      prorated: "yes",
      prorationNote: "x".repeat(210),
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("RecurringInvoiceSchedule RBAC, lease-only grace period invariant, and DRAFT/ISSUED invoice isolation", async () => {
  const rulesUnitPath = require.resolve("@firebase/rules-unit-testing");
  const firebaseCompat = require(require.resolve("firebase/compat/app", { paths: [rulesUnitPath] }));
  require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitPath] }));
  const deleteFieldVal = firebaseCompat.firestore.FieldValue.delete();

  const now = pastDate(50000);
  const startMs = Date.now() - 60 * 86400000;
  const endMs = Date.now() + 300 * 86400000;
  const nextBillMs = Date.now() + 5 * 86400000;
  const dueMs = Date.now() + 10 * 86400000;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "landlord@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Njeri", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_rec").set({
      name: "Riverside Holdings",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_rec").set({
      orgId: "org_rec",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Riverside Court",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Westlands",
      addressLine: "Riverside Dr",
      description: "Apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_rec").set({
      propertyId: "prop_rec",
      propertyName: "Riverside Court",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_rec",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "R-10",
      unitType: "ONE_BEDROOM",
      rentCents: 3500000,
      depositCents: 3500000,
      status: "OCCUPIED",
      amenities: [],
      description: "1BR",
      imageRefs: [],
      published: false,
      currentTenantUid: TENANT_UID,
      currentLeaseId: "lease_rec_1",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_rec_1").set({
      orgId: "org_rec",
      propertyId: "prop_rec",
      propertyName: "Riverside Court",
      unitId: "unit_rec",
      unitNumber: "R-10",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3500000,
      depositCents: 3500000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      gracePeriodDays: 7,
      lateFeePercent: 5,
      lateFeeEnabled: true,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard tenancy",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "landlord@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  const validSchedulePayload = {
    orgId: "org_rec",
    propertyId: "prop_rec",
    propertyName: "Riverside Court",
    unitId: "unit_rec",
    unitNumber: "R-10",
    leaseId: "lease_rec_1",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    amountCents: 3500000,
    recurringExtraCents: 150000,
    recurringExtraNote: "Water & Garbage",
    billingDayOfMonth: 5,
    leadDays: 5,
    nextBillingEpochMs: nextBillMs,
    scheduleStatus: "ACTIVE",
    issueMode: "DRAFT_FOR_REVIEW",
    createdAt: now,
    updatedAt: now,
  };

  // 1. Grace period fields are strictly forbidden on recurring_invoices (must remain on Lease only)
  await assertFails(
    landlordDb.collection("recurring_invoices").doc("lease_rec_1").set({
      ...validSchedulePayload,
      gracePeriodDays: 7,
    })
  );
  await assertFails(
    landlordDb.collection("recurring_invoices").doc("lease_rec_1").set({
      ...validSchedulePayload,
      lateFeeEnabled: true,
    })
  );

  // 2. Manager CANNOT create a recurring_invoices schedule
  await assertFails(
    managerDb.collection("recurring_invoices").doc("lease_rec_1").set(validSchedulePayload)
  );

  // 3. Owner CAN create recurring_invoices/{leaseId}
  await assertSucceeds(
    landlordDb.collection("recurring_invoices").doc("lease_rec_1").set(validSchedulePayload)
  );

  // 4. Assigned manager can read; tenants and unrelated users CANNOT get or list recurring_invoices
  await assertSucceeds(managerDb.collection("recurring_invoices").doc("lease_rec_1").get());
  await assertSucceeds(
    managerDb.collection("recurring_invoices").where("authorizedUids", "array-contains", MANAGER_UID).get()
  );
  await assertFails(tenantDb.collection("recurring_invoices").doc("lease_rec_1").get());
  await assertFails(
    tenantDb.collection("recurring_invoices").where("tenantUid", "==", TENANT_UID).get()
  );
  await assertFails(
    tenantDb.collection("recurring_invoices").doc("lease_rec_1").update({
      amountCents: 100,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(otherTenantDb.collection("recurring_invoices").doc("lease_rec_1").get());
  await assertFails(otherTenantDb.collection("recurring_invoices").get());

  // 5. Manager CANNOT change pricing (amountCents/recurringExtraCents/billingDayOfMonth) or add gracePeriodDays
  await assertFails(
    managerDb.collection("recurring_invoices").doc("lease_rec_1").update({
      amountCents: 4000000,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    managerDb.collection("recurring_invoices").doc("lease_rec_1").update({
      gracePeriodDays: 10,
      updatedAt: pastDate(1000),
    })
  );

  // 6. Manager CAN update operational schedule state & billing checkpoints
  await assertSucceeds(
    managerDb.collection("recurring_invoices").doc("lease_rec_1").update({
      scheduleStatus: "PAUSED",
      issueMode: "AUTO_ISSUE",
      leadDays: 3,
      lastBilledPeriod: "2026-11",
      lastInvoiceId: "lease_rec_1_2026-11",
      lastBilledAtEpochMs: Date.now() - 10000,
      nextBillingEpochMs: nextBillMs + 30 * 86400000,
      updatedAt: pastDate(900),
    })
  );

  // Landlord & Manager CAN list via authorizedUids
  await assertSucceeds(
    landlordDb.collection("recurring_invoices").where("authorizedUids", "array-contains", LANDLORD_UID).get()
  );
  await assertFails(landlordDb.collection("recurring_invoices").doc("lease_rec_1").delete());

  // 7. Monthly DRAFT invoice: cannot include issuedAtEpochMs, tenant get() is blocked while DRAFT
  const baseDraftInvoice = {
    invoiceNumber: "INV-202611-R10",
    scheduleId: "lease_rec_1",
    leaseId: "lease_rec_1",
    orgId: "org_rec",
    propertyId: "prop_rec",
    propertyName: "Riverside Court",
    unitId: "unit_rec",
    unitNumber: "R-10",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    billingPeriod: "2026-11",
    billingDateEpochMs: nextBillMs,
    rentCents: 3500000,
    extraChargesCents: 150000,
    extraChargesNote: "Water & Garbage",
    previousBalanceCents: 0,
    totalDueCents: 3650000,
    paidCents: 0,
    outstandingCents: 3650000,
    dueDateEpochMs: dueMs,
    gracePeriodEndsEpochMs: dueMs + 7 * 86400000,
    status: "DRAFT",
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(
    managerDb.collection("invoices").doc("lease_rec_1_2026-11").set({
      ...baseDraftInvoice,
      issuedAtEpochMs: Date.now() - 5000,
    })
  );
  await assertSucceeds(
    managerDb.collection("invoices").doc("lease_rec_1_2026-11").set(baseDraftInvoice)
  );

  // Landlord/Manager can read DRAFT (get + list); Tenant get() AND unfiltered list() on DRAFT are DENIED
  await assertSucceeds(managerDb.collection("invoices").doc("lease_rec_1_2026-11").get());
  await assertSucceeds(
    managerDb.collection("invoices").where("authorizedUids", "array-contains", MANAGER_UID).get()
  );
  await assertFails(tenantDb.collection("invoices").doc("lease_rec_1_2026-11").get());
  await assertFails(
    tenantDb.collection("invoices").where("tenantUid", "==", TENANT_UID).get()
  );
  const nonDraftListBeforeIssue = await assertSucceeds(
    tenantDb
      .collection("invoices")
      .where("tenantUid", "==", TENANT_UID)
      .where("status", "in", ["ISSUED", "UNPAID", "PARTIALLY_PAID", "PAID", "OVERDUE", "CANCELLED"])
      .get()
  );
  assert.equal(nonDraftListBeforeIssue.docs.length, 0);

  // 8. Promote DRAFT -> ISSUED: tenant get() and status-filtered list() NOW SUCCEED, and reverting ISSUED -> DRAFT is DENIED
  await assertSucceeds(
    managerDb.collection("invoices").doc("lease_rec_1_2026-11").update({
      status: "ISSUED",
      issuedAtEpochMs: Date.now() - 4000,
      extraChargesCents: 200000,
      totalDueCents: 3700000,
      outstandingCents: 3700000,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(tenantDb.collection("invoices").doc("lease_rec_1_2026-11").get());
  const nonDraftListAfterIssue = await assertSucceeds(
    tenantDb
      .collection("invoices")
      .where("tenantUid", "==", TENANT_UID)
      .where("status", "in", ["ISSUED", "UNPAID", "PARTIALLY_PAID", "PAID", "OVERDUE", "CANCELLED"])
      .get()
  );
  assert.equal(nonDraftListAfterIssue.docs.length, 1);
  assert.equal(nonDraftListAfterIssue.docs[0].id, "lease_rec_1_2026-11");
  await assertFails(
    landlordDb.collection("invoices").doc("lease_rec_1_2026-11").update({
      status: "DRAFT",
      issuedAtEpochMs: deleteFieldVal,
      updatedAt: pastDate(700),
    })
  );

  // 9. Payment settlement stamps paidAtEpochMs; payment reversal clears paidAtEpochMs back to ISSUED
  await assertSucceeds(
    managerDb.collection("invoices").doc("lease_rec_1_2026-11").update({
      paidCents: 3700000,
      outstandingCents: 0,
      status: "PAID",
      paidAtEpochMs: Date.now() - 2000,
      updatedAt: pastDate(600),
    })
  );
  await assertSucceeds(
    landlordDb.collection("invoices").doc("lease_rec_1_2026-11").update({
      paidCents: 0,
      outstandingCents: 3700000,
      status: "ISSUED",
      paidAtEpochMs: deleteFieldVal,
      updatedAt: pastDate(500),
    })
  );
});

test("DocumentAnnotation: tenant highlight and sticky note CRUD scoped to tenant lease & scanned lease doc with cross-tenant isolation", async () => {
  const now = pastDate(30000);
  const startMs = Date.now() - 30 * 86400000;
  const endMs = Date.now() + 335 * 86400000;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "landlord@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Other Tenant", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_ann").set({
      name: "Kilimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("properties").doc("prop_ann").set({
      orgId: "org_ann",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      name: "Kilimani Heights",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Argwings Kodhek",
      description: "Apartments",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("units").doc("unit_ann").set({
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_ann",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "A-12",
      unitType: "ONE_BEDROOM",
      rentCents: 4500000,
      depositCents: 4500000,
      status: "OCCUPIED",
      amenities: [],
      description: "1BR",
      imageRefs: [],
      published: false,
      currentTenantUid: TENANT_UID,
      currentLeaseId: "lease_ann_1",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_ann_1").set({
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 4500000,
      depositCents: 4500000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard 12-month tenancy",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("scanned_documents").doc("scan_lease_1").set({
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      leaseId: "lease_ann_1",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "LEASE_AGREEMENT",
      title: "Signed Lease PDF Scan",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: ["data:image/jpeg;base64,abc"],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("scanned_documents").doc("scan_receipt_1").set({
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      leaseId: "lease_ann_1",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "PAYMENT_RECEIPT",
      title: "Rent Receipt Scan",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: ["data:image/jpeg;base64,abc"],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("scanned_documents").doc("scan_hidden_1").set({
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      leaseId: "lease_ann_1",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "OTHER",
      title: "Landlord Internal Note Scan",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: ["data:image/jpeg;base64,abc"],
      aiExtracted: false,
      tenantVisible: false,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("invoices").doc("inv_ann_1").set({
      invoiceNumber: "INV-202611-A12",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 4500000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 4500000,
      paidCents: 4500000,
      outstandingCents: 0,
      dueDateEpochMs: endMs,
      status: "PAID",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payments").doc("pay_ann_1").set({
      referenceCode: "UBK9M12P88",
      leaseId: "lease_ann_1",
      invoiceId: "inv_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      unitId: "unit_ann",
      unitNumber: "A-12",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 4500000,
      method: "MPESA",
      paymentDateEpochMs: startMs + 86400000,
      status: "VERIFIED",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("announcements").doc("notice_ann_1").set({
      orgId: "org_ann",
      propertyId: "prop_ann",
      propertyName: "Kilimani Heights",
      ownerUid: LANDLORD_UID,
      authorizedUids: [LANDLORD_UID],
      targetUids: [TENANT_UID],
      title: "Water Tank Servicing",
      body: "Saturday 9am to 2pm.",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      createdAt: now,
      updatedAt: now,
    });
  });

  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const otherTenantDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // 1. Tenant CAN create a highlight and sticky note on their own TenancyLease
  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_hl_1").set({
      documentId: "lease_ann_1",
      documentSource: "LEASE",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "HIGHLIGHT",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.12,
      normalizedY: 0.34,
      normalizedWidth: 0.45,
      normalizedHeight: 0.04,
      noteText: "Due date clause",
      highlightedText: "Rent is due by the 5th of every month",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_note_1").set({
      documentId: "lease_ann_1",
      documentSource: "LEASE",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "STICKY_NOTE",
      color: "COBALT",
      pageIndex: 0,
      normalizedX: 0.65,
      normalizedY: 0.5,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Confirm water meter reading before move-in.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Tenant CAN annotate all tenant-visible vault doc types (leases, scanned receipts, invoices, payments, notices),
  //    but NOT hidden scanned documents or notices targeting other tenants.
  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_scan_1").set({
      documentId: "scan_lease_1",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "STICKY_NOTE",
      color: "EMERALD",
      pageIndex: 0,
      normalizedX: 0.3,
      normalizedY: 0.4,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Signed copy page 1",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_scan_receipt_1").set({
      documentId: "scan_receipt_1",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "HIGHLIGHT",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.1,
      normalizedY: 0.2,
      normalizedWidth: 0.3,
      normalizedHeight: 0.04,
      noteText: "Receipt amount line",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_invoice_1").set({
      documentId: "inv_ann_1",
      documentSource: "INVOICE",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "HIGHLIGHT",
      color: "COBALT",
      pageIndex: 0,
      normalizedX: 0.15,
      normalizedY: 0.25,
      normalizedWidth: 0.4,
      normalizedHeight: 0.04,
      noteText: "Paid balance line",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_payment_1").set({
      documentId: "pay_ann_1",
      documentSource: "PAYMENT",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "STICKY_NOTE",
      color: "EMERALD",
      pageIndex: 0,
      normalizedX: 0.5,
      normalizedY: 0.3,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Verified M-Pesa code",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_notice_1").set({
      documentId: "notice_ann_1",
      documentSource: "ANNOUNCEMENT",
      leaseId: "",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "HIGHLIGHT",
      color: "ROSE",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.45,
      normalizedWidth: 0.5,
      normalizedHeight: 0.04,
      noteText: "Water shutoff hours",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    tenantDb.collection("document_annotations").doc("ann_hidden_scan_blocked").set({
      documentId: "scan_hidden_1",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "HIGHLIGHT",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.1,
      normalizedY: 0.2,
      normalizedWidth: 0.3,
      normalizedHeight: 0.04,
      noteText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    otherTenantDb.collection("document_annotations").doc("ann_notice_blocked").set({
      documentId: "notice_ann_1",
      documentSource: "ANNOUNCEMENT",
      leaseId: "",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "",
      authorUid: OTHER_TENANT_UID,
      authorName: "Other Tenant",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [OTHER_TENANT_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Not targeted",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Reject empty STICKY_NOTE or out-of-range coordinates
  await assertFails(
    tenantDb.collection("document_annotations").doc("ann_empty_note").set({
      documentId: "lease_ann_1",
      documentSource: "LEASE",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "STICKY_NOTE",
      color: "ROSE",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Another tenant CANNOT create annotations on Brian's lease, read, list, update, or delete Brian's annotations
  await assertFails(
    otherTenantDb.collection("document_annotations").doc("ann_intruder").set({
      documentId: "lease_ann_1",
      documentSource: "LEASE",
      leaseId: "lease_ann_1",
      orgId: "org_ann",
      propertyId: "prop_ann",
      unitId: "unit_ann",
      authorUid: OTHER_TENANT_UID,
      authorName: "Intruder",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [OTHER_TENANT_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Unauthorized note",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(otherTenantDb.collection("document_annotations").doc("ann_note_1").get());
  await assertFails(
    otherTenantDb.collection("document_annotations")
      .where("authorUid", "==", TENANT_UID)
      .where("documentId", "==", "lease_ann_1")
      .get()
  );
  await assertFails(
    otherTenantDb.collection("document_annotations").doc("ann_note_1").update({
      noteText: "Tampered",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(otherTenantDb.collection("document_annotations").doc("ann_note_1").delete());

  // 5. Author tenant CAN list scoped by authorUid + documentId, update noteText/color, batch move/recolor/delete, and delete
  const listSnap = await assertSucceeds(
    tenantDb.collection("document_annotations")
      .where("authorUid", "==", TENANT_UID)
      .where("documentId", "==", "lease_ann_1")
      .get()
  );
  assert.equal(listSnap.docs.length, 2);

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ann_note_1").update({
      color: "ROSE",
      noteText: "Updated reminder: ask landlord about sub-meter.",
      updatedAt: pastDate(500),
    })
  );
  // Reject immutable field mutation (authorUid)
  await assertFails(
    tenantDb.collection("document_annotations").doc("ann_note_1").update({
      authorUid: OTHER_TENANT_UID,
      updatedAt: pastDate(400),
    })
  );

  // Batch move and batch recolor across multiple annotations via WriteBatch succeed for owner
  const moveBatch = tenantDb.batch();
  const moveTs = pastDate(350);
  moveBatch.update(tenantDb.collection("document_annotations").doc("ann_hl_1"), {
    normalizedX: 0.22,
    normalizedY: 0.44,
    updatedAt: moveTs,
  });
  moveBatch.update(tenantDb.collection("document_annotations").doc("ann_note_1"), {
    normalizedX: 0.75,
    normalizedY: 0.6,
    updatedAt: moveTs,
  });
  await assertSucceeds(moveBatch.commit());

  const recolorBatch = tenantDb.batch();
  const recolorTs = pastDate(300);
  recolorBatch.update(tenantDb.collection("document_annotations").doc("ann_hl_1"), {
    color: "EMERALD",
    updatedAt: recolorTs,
  });
  recolorBatch.update(tenantDb.collection("document_annotations").doc("ann_note_1"), {
    color: "EMERALD",
    updatedAt: recolorTs,
  });
  await assertSucceeds(recolorBatch.commit());

  // Other tenant CANNOT batch recolor or batch delete Brian's annotations
  const intruderBatch = otherTenantDb.batch();
  intruderBatch.update(otherTenantDb.collection("document_annotations").doc("ann_hl_1"), {
    color: "AMBER",
    updatedAt: pastDate(250),
  });
  intruderBatch.delete(otherTenantDb.collection("document_annotations").doc("ann_note_1"));
  await assertFails(intruderBatch.commit());

  // Owner CAN batch delete multiple annotations atomically
  const deleteBatch = tenantDb.batch();
  deleteBatch.delete(tenantDb.collection("document_annotations").doc("ann_hl_1"));
  deleteBatch.delete(tenantDb.collection("document_annotations").doc("ann_scan_1"));
  await assertSucceeds(deleteBatch.commit());
});

test("DocumentAnnotation: shared annotations between landlord, manager, and tenant enforce visibility, ownership, and hidden-scan rules", async () => {
  const now = pastDate(30000);
  const startMs = Date.now() - 30 * 86400000;
  const endMs = Date.now() + 335 * 86400000;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "landlord@example.com", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Grace Njeri", email: "manager@example.com", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@example.com", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Outsider", email: "other@example.com", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_sh").set({
      name: "Shared Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("leases").doc("lease_sh_1").set({
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      unitId: "unit_sh",
      unitNumber: "B4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3500000,
      depositCents: 3500000,
      startDateEpochMs: startMs,
      endDateEpochMs: endMs,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Shared terms",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("scanned_documents").doc("scan_sh_visible").set({
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      unitId: "unit_sh",
      unitNumber: "B4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_sh_1",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "LEASE_AGREEMENT",
      title: "Shared Lease Scan",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: ["data:image/jpeg;base64,abc"],
      aiExtracted: false,
      tenantVisible: true,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("scanned_documents").doc("scan_sh_hidden").set({
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      unitId: "unit_sh",
      unitNumber: "B4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      leaseId: "lease_sh_1",
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      documentType: "OTHER",
      title: "Private Landlord Scan",
      filterMode: "CRISP_DOCUMENT",
      pageImageRefs: ["data:image/jpeg;base64,abc"],
      aiExtracted: false,
      tenantVisible: false,
      uploadedByUid: LANDLORD_UID,
      uploadedByName: "Wanjiku Kamau",
      uploadedByRole: "LANDLORD",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("invoices").doc("inv_sh_1").set({
      invoiceNumber: "INV-202611-B4",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      unitId: "unit_sh",
      unitNumber: "B4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-11",
      rentCents: 3500000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 3500000,
      paidCents: 0,
      outstandingCents: 3500000,
      dueDateEpochMs: endMs,
      status: "ISSUED",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("payments").doc("pay_sh_1").set({
      referenceCode: "UBK11199",
      leaseId: "lease_sh_1",
      invoiceId: "inv_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      unitId: "unit_sh",
      unitNumber: "B4",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      amountCents: 3500000,
      method: "MPESA",
      paymentDateEpochMs: startMs + 86400000,
      status: "VERIFIED",
      recordedByUid: TENANT_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("announcements").doc("notice_sh_1").set({
      orgId: "org_sh",
      propertyId: "prop_sh",
      propertyName: "Riverside Court",
      ownerUid: LANDLORD_UID,
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      targetUids: [TENANT_UID],
      title: "Gate Maintenance",
      body: "Friday morning.",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      createdAt: now,
      updatedAt: now,
    });
  });

  const landlordDb = authedDb(LANDLORD_UID, "landlord@example.com");
  const managerDb = authedDb(MANAGER_UID, "manager@example.com");
  const tenantDb = authedDb(TENANT_UID, "tenant@example.com");
  const outsiderDb = authedDb(OTHER_TENANT_UID, "other@example.com");

  // 1. Landlord CAN create a PRIVATE and a SHARED annotation on lease_sh_1; Manager CAN create SHARED on invoice
  await assertSucceeds(
    landlordDb.collection("document_annotations").doc("ll_priv_1").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      authorRole: "LANDLORD",
      visibility: "PRIVATE",
      viewerUids: [LANDLORD_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Internal landlord reminder only",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    landlordDb.collection("document_annotations").doc("ll_shared_1").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      authorRole: "LANDLORD",
      visibility: "SHARED",
      viewerUids: [LANDLORD_UID, MANAGER_UID, TENANT_UID],
      type: "HIGHLIGHT",
      color: "COBALT",
      pageIndex: 0,
      normalizedX: 0.15,
      normalizedY: 0.3,
      normalizedWidth: 0.5,
      normalizedHeight: 0.05,
      noteText: "Please confirm move-in inspection clause",
      highlightedText: "Security deposit equals one month rent",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    managerDb.collection("document_annotations").doc("mgr_shared_inv").set({
      documentId: "inv_sh_1",
      documentSource: "INVOICE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: MANAGER_UID,
      authorName: "Grace Njeri",
      authorRole: "PROPERTY_MANAGER",
      visibility: "SHARED",
      viewerUids: [MANAGER_UID, LANDLORD_UID, TENANT_UID],
      type: "STICKY_NOTE",
      color: "EMERALD",
      pageIndex: 0,
      normalizedX: 0.4,
      normalizedY: 0.4,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Water sub-meter added by caretaker",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tenant CAN create both PRIVATE and SHARED annotations on lease_sh_1
  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ten_priv_1").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "PRIVATE",
      viewerUids: [TENANT_UID],
      type: "STICKY_NOTE",
      color: "ROSE",
      pageIndex: 0,
      normalizedX: 0.7,
      normalizedY: 0.7,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Personal budget check",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    tenantDb.collection("document_annotations").doc("ten_shared_1").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "SHARED",
      viewerUids: [TENANT_UID, LANDLORD_UID, MANAGER_UID],
      type: "STICKY_NOTE",
      color: "EMERALD",
      pageIndex: 0,
      normalizedX: 0.5,
      normalizedY: 0.5,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Agreed — meter reading confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Hidden scan safeguard: Landlord CAN create PRIVATE on scan_sh_hidden, CANNOT create SHARED
  await assertSucceeds(
    landlordDb.collection("document_annotations").doc("ll_hidden_priv").set({
      documentId: "scan_sh_hidden",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      authorRole: "LANDLORD",
      visibility: "PRIVATE",
      viewerUids: [LANDLORD_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.25,
      normalizedY: 0.25,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Private scan memo",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    landlordDb.collection("document_annotations").doc("ll_hidden_shared_bad").set({
      documentId: "scan_sh_hidden",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      authorRole: "LANDLORD",
      visibility: "SHARED",
      viewerUids: [LANDLORD_UID, TENANT_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.25,
      normalizedY: 0.25,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Cannot share hidden scan note",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Landlord ALSO cannot toggle existing PRIVATE note on hidden scan to SHARED
  await assertFails(
    landlordDb.collection("document_annotations").doc("ll_hidden_priv").update({
      visibility: "SHARED",
      viewerUids: [LANDLORD_UID, TENANT_UID],
      updatedAt: pastDate(500),
    })
  );

  // Landlord CAN create SHARED annotation on tenant-visible scan, payment, and announcement
  await assertSucceeds(
    landlordDb.collection("document_annotations").doc("ll_vis_scan_shared").set({
      documentId: "scan_sh_visible",
      documentSource: "SCANNED_DOCUMENT",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: LANDLORD_UID,
      authorName: "Wanjiku Kamau",
      authorRole: "LANDLORD",
      visibility: "SHARED",
      viewerUids: [LANDLORD_UID, TENANT_UID],
      type: "HIGHLIGHT",
      color: "COBALT",
      pageIndex: 0,
      normalizedX: 0.1,
      normalizedY: 0.2,
      normalizedWidth: 0.3,
      normalizedHeight: 0.04,
      noteText: "Countersigned section",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Cross-visibility & queries:
  //    Tenant lists SHARED annotations on lease_sh_1 -> sees ll_shared_1 and ten_shared_1 (NOT ll_priv_1)
  const tenantSharedSnap = await assertSucceeds(
    tenantDb.collection("document_annotations")
      .where("documentId", "==", "lease_sh_1")
      .where("visibility", "==", "SHARED")
      .where("viewerUids", "array-contains", TENANT_UID)
      .get()
  );
  assert.deepEqual(tenantSharedSnap.docs.map((d) => d.id).sort(), ["ll_shared_1", "ten_shared_1"]);

  //    Landlord lists SHARED annotations on lease_sh_1 -> sees ll_shared_1 and ten_shared_1 (NOT ten_priv_1)
  const landlordSharedSnap = await assertSucceeds(
    landlordDb.collection("document_annotations")
      .where("documentId", "==", "lease_sh_1")
      .where("visibility", "==", "SHARED")
      .where("viewerUids", "array-contains", LANDLORD_UID)
      .get()
  );
  assert.deepEqual(landlordSharedSnap.docs.map((d) => d.id).sort(), ["ll_shared_1", "ten_shared_1"]);

  //    Private notes blocked on direct get across parties; outsider blocked on everything
  await assertFails(tenantDb.collection("document_annotations").doc("ll_priv_1").get());
  await assertFails(landlordDb.collection("document_annotations").doc("ten_priv_1").get());
  await assertFails(outsiderDb.collection("document_annotations").doc("ll_shared_1").get());

  // 4. Role spoofing & non-participant viewerUids denied
  await assertFails(
    tenantDb.collection("document_annotations").doc("spoof_role").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "LANDLORD",
      visibility: "SHARED",
      viewerUids: [TENANT_UID, LANDLORD_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Spoofed role",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tenantDb.collection("document_annotations").doc("outsider_viewer").set({
      documentId: "lease_sh_1",
      documentSource: "LEASE",
      leaseId: "lease_sh_1",
      orgId: "org_sh",
      propertyId: "prop_sh",
      unitId: "unit_sh",
      authorUid: TENANT_UID,
      authorName: "Brian Ochieng",
      authorRole: "TENANT",
      visibility: "SHARED",
      viewerUids: [TENANT_UID, OTHER_TENANT_UID],
      type: "STICKY_NOTE",
      color: "AMBER",
      pageIndex: 0,
      normalizedX: 0.2,
      normalizedY: 0.2,
      normalizedWidth: 0.08,
      normalizedHeight: 0.08,
      noteText: "Outsider viewer leak",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 5. Strict author-only mutation on shared annotations
  await assertFails(
    tenantDb.collection("document_annotations").doc("ll_shared_1").update({
      noteText: "Tenant trying to alter landlord note",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(tenantDb.collection("document_annotations").doc("ll_shared_1").delete());
  await assertFails(
    landlordDb.collection("document_annotations").doc("ten_shared_1").update({
      color: "ROSE",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(landlordDb.collection("document_annotations").doc("ten_shared_1").delete());

  // 6. Author CAN toggle PRIVATE <-> SHARED individually and via WriteBatch
  await assertSucceeds(
    landlordDb.collection("document_annotations").doc("ll_priv_1").update({
      visibility: "SHARED",
      viewerUids: [LANDLORD_UID, MANAGER_UID, TENANT_UID],
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(tenantDb.collection("document_annotations").doc("ll_priv_1").get());

  const toggleBatch = landlordDb.batch();
  const batchTs = pastDate(300);
  toggleBatch.update(landlordDb.collection("document_annotations").doc("ll_priv_1"), {
    visibility: "PRIVATE",
    viewerUids: [LANDLORD_UID],
    updatedAt: batchTs,
  });
  toggleBatch.update(landlordDb.collection("document_annotations").doc("ll_shared_1"), {
    visibility: "PRIVATE",
    viewerUids: [LANDLORD_UID],
    updatedAt: batchTs,
  });
  await assertSucceeds(toggleBatch.commit());
  await assertFails(tenantDb.collection("document_annotations").doc("ll_shared_1").get());
});

test("Unit Maintenance Logs: zero-PII enforcement, batch creation, staff completion, and turnover access control", async () => {
  const now = pastDate(20000);
  const landlordDb = authedDb(LANDLORD_UID, "landlord@rentflow.ke");
  const managerDb = authedDb(MANAGER_UID, "manager@rentflow.ke");
  const staffDb = authedDb(STAFF_UID, "staff@rentflow.ke");
  const priorTenantDb = authedDb(OTHER_TENANT_UID, "prior.tenant@rentflow.ke");
  const newTenantDb = authedDb(TENANT_UID, "new.tenant@rentflow.ke");
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "landlord@rentflow.ke", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: MANAGER_UID, fullName: "Amina Hassan", email: "manager@rentflow.ke", roles: ["PROPERTY_MANAGER"], now });
    await seedUser(db, { uid: STAFF_UID, fullName: "John Plumber", email: "staff@rentflow.ke", roles: ["MAINTENANCE_STAFF"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Prior Resident", email: "prior.tenant@rentflow.ke", roles: ["TENANT"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "new.tenant@rentflow.ke", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_mh").set({
      name: "Milimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID, MANAGER_UID, STAFF_UID],
      suspended: false,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("properties").doc("prop_mh").set({
      orgId: "org_mh",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      name: "Kilimani Heights",
      category: "APARTMENTS",
      city: "Nairobi",
      neighborhood: "Kilimani",
      addressLine: "Argwings Kodhek Rd",
      description: "Modern block",
      imageRefs: [],
      archived: false,
      hasPublishedUnits: false,
      totalUnitsCount: 1,
      occupiedUnitsCount: 1,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("units").doc("unit_mh").set({
      propertyId: "prop_mh",
      propertyName: "Kilimani Heights",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_mh",
      ownerUid: LANDLORD_UID,
      managerUids: [MANAGER_UID],
      authorizedUids: [LANDLORD_UID, MANAGER_UID],
      unitNumber: "A104",
      unitType: "TWO_BEDROOM",
      rentCents: 4500000,
      depositCents: 4500000,
      status: "OCCUPIED",
      amenities: ["Borehole Water"],
      description: "Spacious 2BR",
      imageRefs: [],
      published: false,
      currentTenantUid: OTHER_TENANT_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Unauthenticated cannot read or write unit maintenance logs
  await assertFails(unauthDb.collection("units").doc("unit_mh").collection("maintenance_logs").get());
  await assertFails(
    unauthDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_prior").set({
      requestId: "req_prior",
      unitId: "unit_mh",
      title: "Fake log",
    })
  );

  // Prior tenant CANNOT include PII fields (tenantUid / tenantName / imageRefs) in unit maintenance log
  await assertFails(
    priorTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_bad_pii").set({
      requestId: "req_bad_pii",
      orgId: "org_mh",
      propertyId: "prop_mh",
      propertyName: "Kilimani Heights",
      unitId: "unit_mh",
      unitNumber: "A104",
      title: "Sink leak",
      category: "PLUMBING",
      priority: "HIGH",
      status: "SUBMITTED",
      sanitizedSummary: "Dripping sink",
      tenantName: "Prior Resident",
      reportedAtEpochMs: Date.now() - 10000,
      updatedAtEpochMs: Date.now() - 10000,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Prior tenant creates maintenance_requests + sanitized maintenance_logs atomically via WriteBatch
  const createTs = pastDate(8000);
  const batch = priorTenantDb.batch();
  batch.set(priorTenantDb.collection("maintenance_requests").doc("req_prior"), {
    orgId: "org_mh",
    propertyId: "prop_mh",
    propertyName: "Kilimani Heights",
    unitId: "unit_mh",
    unitNumber: "A104",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: OTHER_TENANT_UID,
    tenantName: "Prior Resident",
    title: "Kitchen trap leak",
    description: "Water pooling under kitchen cabinet",
    category: "PLUMBING",
    priority: "HIGH",
    status: "SUBMITTED",
    repairCostCents: 0,
    imageRefs: [],
    createdAt: createTs,
    updatedAt: createTs,
  });
  batch.set(
    priorTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_prior"),
    {
      requestId: "req_prior",
      orgId: "org_mh",
      propertyId: "prop_mh",
      propertyName: "Kilimani Heights",
      unitId: "unit_mh",
      unitNumber: "A104",
      title: "Kitchen trap leak",
      category: "PLUMBING",
      priority: "HIGH",
      status: "SUBMITTED",
      sanitizedSummary: "Water pooling under kitchen cabinet",
      reportedAtEpochMs: Date.now() - 8000,
      updatedAtEpochMs: Date.now() - 8000,
      createdAt: createTs,
      updatedAt: createTs,
    }
  );
  await assertSucceeds(batch.commit());

  // New tenant CANNOT read unit_mh logs before becoming currentTenantUid
  await assertFails(newTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").get());

  // Manager assigns staff and staff completes ticket + sanitized log with completedAtEpochMs
  await assertSucceeds(
    managerDb.collection("maintenance_requests").doc("req_prior").update({
      assignedStaffUid: STAFF_UID,
      assignedStaffName: "John Plumber",
      status: "ASSIGNED",
      updatedAt: pastDate(4000),
    })
  );
  const completedAtMs = Date.now() - 2000;
  await assertSucceeds(
    staffDb.collection("maintenance_requests").doc("req_prior").update({
      status: "COMPLETED",
      repairCostCents: 180000,
      latestUpdateNote: "Replaced PVC P-trap and tested drainage",
      completedAtEpochMs: completedAtMs,
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    staffDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_prior").update({
      status: "COMPLETED",
      resolutionNote: "Replaced PVC P-trap and tested drainage",
      completedAtEpochMs: completedAtMs,
      updatedAtEpochMs: completedAtMs,
      updatedAt: pastDate(1200),
    })
  );

  // Lease turnover: unit_mh currentTenantUid moves to new tenant
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_mh").update({
      currentTenantUid: TENANT_UID,
      updatedAt: pastDate(1000),
    })
  );

  // New tenant CAN list/read sanitized unit maintenance logs, but CANNOT read prior tenant's private ticket
  const logSnap = await assertSucceeds(
    newTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").get()
  );
  assert.equal(logSnap.docs.length, 1);
  assert.equal(logSnap.docs[0].data().resolutionNote, "Replaced PVC P-trap and tested drainage");
  assert.equal(logSnap.docs[0].data().tenantName, undefined);
  assert.equal(logSnap.docs[0].data().tenantUid, undefined);
  await assertFails(newTenantDb.collection("maintenance_requests").doc("req_prior").get());

  // Prior tenant immediately loses access to unit maintenance logs upon move-out (while keeping own ticket read)
  await assertFails(priorTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").get());
  await assertSucceeds(priorTenantDb.collection("maintenance_requests").doc("req_prior").get());

  // New tenant submits their own repair + sanitized log, then appends follow-up; cannot mark COMPLETED directly
  const newTs = pastDate(800);
  const newBatch = newTenantDb.batch();
  newBatch.set(newTenantDb.collection("maintenance_requests").doc("req_new"), {
    orgId: "org_mh",
    propertyId: "prop_mh",
    propertyName: "Kilimani Heights",
    unitId: "unit_mh",
    unitNumber: "A104",
    ownerUid: LANDLORD_UID,
    managerUids: [MANAGER_UID],
    authorizedUids: [LANDLORD_UID, MANAGER_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    title: "Balcony socket loose",
    description: "Power outlet cover needs tightening",
    category: "ELECTRICAL",
    priority: "MEDIUM",
    status: "SUBMITTED",
    repairCostCents: 0,
    imageRefs: [],
    createdAt: newTs,
    updatedAt: newTs,
  });
  newBatch.set(
    newTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_new"),
    {
      requestId: "req_new",
      orgId: "org_mh",
      propertyId: "prop_mh",
      propertyName: "Kilimani Heights",
      unitId: "unit_mh",
      unitNumber: "A104",
      title: "Balcony socket loose",
      category: "ELECTRICAL",
      priority: "MEDIUM",
      status: "SUBMITTED",
      sanitizedSummary: "Power outlet cover needs tightening",
      reportedAtEpochMs: Date.now() - 800,
      updatedAtEpochMs: Date.now() - 800,
      createdAt: newTs,
      updatedAt: newTs,
    }
  );
  await assertSucceeds(newBatch.commit());

  await assertSucceeds(
    newTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_new").update({
      resolutionNote: "Resident follow-up: Available after 4 PM",
      updatedAtEpochMs: Date.now() - 500,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    newTenantDb.collection("units").doc("unit_mh").collection("maintenance_logs").doc("req_new").update({
      status: "COMPLETED",
      updatedAtEpochMs: Date.now() - 300,
      updatedAt: pastDate(300),
    })
  );

  // Landlord can read unit maintenance logs
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_mh").collection("maintenance_logs").get()
  );
});

test("Credibility & KYC Verification: anti-self-approval, OCR/Admin KYC, landlord ownership & Paybill rules, and trust seals", async () => {
  const now = pastDate(15000);
  const landlordDb = authedDb(LANDLORD_UID, "owner@rentflow.ke");
  const tenantDb = authedDb(TENANT_UID, "tenant@rentflow.ke");
  const otherDb = authedDb(OTHER_TENANT_UID, "other@rentflow.ke");
  const adminDb = authedDb(ADMIN_UID, "admin@rentflow.ke");
  const validPageRef = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgK";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({ role: "ADMIN" });
    await seedUser(db, { uid: ADMIN_UID, fullName: "Platform Admin", email: "admin@rentflow.ke", roles: ["ADMIN"], now });
    await seedUser(db, { uid: LANDLORD_UID, fullName: "Wanjiku Kamau", email: "owner@rentflow.ke", roles: ["LANDLORD"], now });
    await seedUser(db, { uid: TENANT_UID, fullName: "Brian Ochieng", email: "tenant@rentflow.ke", roles: ["TENANT"], now });
    await seedUser(db, { uid: OTHER_TENANT_UID, fullName: "Mercy Wambui", email: "other@rentflow.ke", roles: ["TENANT"], now });

    await db.collection("organizations").doc("org_cred").set({
      name: "Kilimani Estates",
      ownerUid: LANDLORD_UID,
      country: "Kenya",
      currency: "KES",
      defaultDueDay: 5,
      memberUids: [LANDLORD_UID],
      suspended: false,
      verified: false,
      ownershipStatus: "UNVERIFIED",
      paybillVerified: false,
      mpesaPaybill: "522522",
      createdAt: now,
      updatedAt: now,
    });
  });

  // 1. Tenant CANNOT self-approve kycStatus = ADMIN_APPROVED
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      kycStatus: "ADMIN_APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // 2. Tenant CANNOT set OCR_VERIFIED without an existing owned scanned_documents record
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      idNumber: "29481023",
      kycStatus: "OCR_VERIFIED",
      idOcrMatched: true,
      idScanDocId: "missing_scan_doc",
      updatedAt: pastDate(500),
    })
  );

  // 3. Tenant submits Account Vault ID scan + KycSubmission + UserProfile OCR_VERIFIED atomically via WriteBatch
  const kycTs = pastDate(4000);
  const kycBatch = tenantDb.batch();
  kycBatch.set(tenantDb.collection("scanned_documents").doc("scan_id_tenant"), {
    orgId: "",
    propertyId: "",
    propertyName: "",
    unitId: "",
    unitNumber: "",
    ownerUid: TENANT_UID,
    managerUids: [],
    authorizedUids: [TENANT_UID],
    storageScope: "ACCOUNT_VAULT",
    ocrSource: "ML_KIT",
    documentType: "TENANT_ID_KYC",
    title: "National ID Scan",
    filterMode: "CRISP_DOCUMENT",
    pageImageRefs: [validPageRef],
    extractedReference: "29481023",
    extractedSummary: "National ID matched 29481023",
    aiExtracted: false,
    tenantVisible: false,
    uploadedByUid: TENANT_UID,
    uploadedByName: "Brian Ochieng",
    uploadedByRole: "TENANT",
    createdAt: kycTs,
    updatedAt: kycTs,
  });
  kycBatch.set(tenantDb.collection("kyc_submissions").doc("kyc_tenant_1"), {
    applicantUid: TENANT_UID,
    applicantName: "Brian Ochieng",
    applicantEmail: "tenant@rentflow.ke",
    applicantPhone: "+254712345678",
    submissionType: "IDENTITY_KYC",
    idNumberMasked: "••••1023",
    idNumberHash: "a1b2c3d4e5f60123456789abcdef0123",
    ocrMatched: true,
    ocrMatchedCandidate: "29481023",
    ocrExtractedText: "REPUBLIC OF KENYA ID 29481023",
    scanDocId: "scan_id_tenant",
    pageImageRefs: [validPageRef],
    status: "OCR_VERIFIED",
    submittedAtEpochMs: Date.now() - 3000,
    createdAt: kycTs,
    updatedAt: kycTs,
  });
  kycBatch.update(tenantDb.collection("users").doc(TENANT_UID), {
    phoneNumber: "+254712345678",
    emergencyContactName: "Mary Ochieng",
    emergencyContactPhone: "+254722111222",
    idNumber: "29481023",
    kycStatus: "OCR_VERIFIED",
    idOcrMatched: true,
    idScanDocId: "scan_id_tenant",
    kycSubmittedAtEpochMs: Date.now() - 3000,
    updatedAt: kycTs,
  });
  await assertSucceeds(kycBatch.commit());

  // Other user CANNOT read tenant's KYC submission
  await assertFails(otherDb.collection("kyc_submissions").doc("kyc_tenant_1").get());
  await assertSucceeds(tenantDb.collection("kyc_submissions").doc("kyc_tenant_1").get());

  // Verified user CANNOT silently swap idNumber while keeping OCR_VERIFIED without resetting or submitting new scan
  await assertFails(
    tenantDb.collection("users").doc(TENANT_UID).update({
      idNumber: "99887766",
      updatedAt: pastDate(300),
    })
  );

  // 4. Non-admin CANNOT review KYC submission; Admin CAN approve it
  await assertFails(
    tenantDb.collection("kyc_submissions").doc("kyc_tenant_1").update({
      status: "ADMIN_APPROVED",
      reviewedAtEpochMs: Date.now(),
      reviewedByUid: TENANT_UID,
      updatedAt: pastDate(250),
    })
  );
  await assertSucceeds(
    adminDb.collection("kyc_submissions").doc("kyc_tenant_1").update({
      status: "ADMIN_APPROVED",
      reviewedAtEpochMs: Date.now() - 200,
      reviewedByUid: ADMIN_UID,
      reviewNote: "Clear ID image confirmed",
      updatedAt: pastDate(200),
    })
  );

  // 5. Landlord CANNOT self-verify organization paybillVerified or ownershipStatus = VERIFIED
  await assertFails(
    landlordDb.collection("organizations").doc("org_cred").update({
      ownershipStatus: "VERIFIED",
      paybillVerified: true,
      updatedAt: pastDate(200),
    })
  );

  // Landlord submits ownership proof + Paybill KYC batch cleanly
  const ownTs = pastDate(2500);
  const ownBatch = landlordDb.batch();
  ownBatch.set(landlordDb.collection("scanned_documents").doc("scan_deed_ll"), {
    orgId: "",
    propertyId: "",
    propertyName: "",
    unitId: "",
    unitNumber: "",
    ownerUid: LANDLORD_UID,
    managerUids: [],
    authorizedUids: [LANDLORD_UID],
    storageScope: "ACCOUNT_VAULT",
    ocrSource: "ML_KIT",
    documentType: "OTHER",
    title: "Title Deed Scan",
    filterMode: "CRISP_DOCUMENT",
    pageImageRefs: [validPageRef],
    aiExtracted: false,
    tenantVisible: false,
    uploadedByUid: LANDLORD_UID,
    uploadedByName: "Wanjiku Kamau",
    uploadedByRole: "LANDLORD",
    createdAt: ownTs,
    updatedAt: ownTs,
  });
  ownBatch.set(landlordDb.collection("kyc_submissions").doc("kyc_own_1"), {
    applicantUid: LANDLORD_UID,
    applicantName: "Wanjiku Kamau",
    applicantEmail: "owner@rentflow.ke",
    applicantPhone: "+254700112233",
    submissionType: "LANDLORD_OWNERSHIP_KYC",
    idNumberMasked: "Title Deed",
    idNumberHash: "f0e1d2c3b4a5968778695a4b3c2d1e0f",
    ocrMatched: false,
    scanDocId: "scan_deed_ll",
    pageImageRefs: [validPageRef],
    orgId: "org_cred",
    orgName: "Kilimani Estates",
    ownershipProofCategory: "TITLE_DEED",
    mpesaShortcode: "522522",
    status: "PENDING_ADMIN_REVIEW",
    submittedAtEpochMs: Date.now() - 2000,
    createdAt: ownTs,
    updatedAt: ownTs,
  });
  ownBatch.update(landlordDb.collection("organizations").doc("org_cred"), {
    ownershipStatus: "PENDING_REVIEW",
    paybillVerified: false,
    updatedAt: ownTs,
  });
  await assertSucceeds(ownBatch.commit());

  // Property creation with paybillVerified = true fails before Admin verifies org
  const propBase = {
    orgId: "org_cred",
    ownerUid: LANDLORD_UID,
    managerUids: [],
    authorizedUids: [LANDLORD_UID],
    name: "Kilimani Manor",
    category: "APARTMENTS",
    city: "Nairobi",
    neighborhood: "Kilimani",
    addressLine: "Denis Pritt Rd",
    description: "Secure court",
    imageRefs: [],
    archived: false,
    hasPublishedUnits: true,
    totalUnitsCount: 1,
    occupiedUnitsCount: 0,
    landlordVerified: false,
    paybillVerified: false,
    mpesaPaybill: "522522",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(
    landlordDb.collection("properties").doc("prop_spoof_pb").set({
      ...propBase,
      paybillVerified: true,
    })
  );

  // Admin approves ownership KYC & sets org paybillVerified = true
  await assertSucceeds(
    adminDb.collection("kyc_submissions").doc("kyc_own_1").update({
      status: "ADMIN_APPROVED",
      reviewedAtEpochMs: Date.now() - 100,
      reviewedByUid: ADMIN_UID,
      reviewNote: "Title deed and Paybill confirmed",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    adminDb.collection("organizations").doc("org_cred").update({
      verified: true,
      ownershipStatus: "VERIFIED",
      paybillVerified: true,
      verifiedAtEpochMs: Date.now() - 100,
      verifiedByUid: ADMIN_UID,
      updatedAt: pastDate(100),
    })
  );

  // Now Landlord CAN create Property and published Unit with verified Paybill + Landlord flags
  await assertSucceeds(
    landlordDb.collection("properties").doc("prop_cred").set({
      ...propBase,
      landlordVerified: true,
      paybillVerified: true,
    })
  );
  await assertSucceeds(
    landlordDb.collection("units").doc("unit_cred").set({
      propertyId: "prop_cred",
      propertyName: "Kilimani Manor",
      propertyCity: "Nairobi",
      propertyCategory: "APARTMENTS",
      orgId: "org_cred",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      unitNumber: "B2",
      unitType: "ONE_BEDROOM",
      rentCents: 3800000,
      depositCents: 3800000,
      status: "AVAILABLE",
      amenities: ["CCTV", "Wi-Fi"],
      description: "Verified unit",
      imageRefs: [],
      published: true,
      landlordVerified: true,
      paybillVerified: true,
      mpesaPaybill: "522522",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 6. Application applicantIdVerified anti-spoofing: unverified other user FAILS, OCR_VERIFIED tenant SUCCEEDS
  await assertFails(
    otherDb.collection("applications").doc("app_spoof").set({
      unitId: "unit_cred",
      unitNumber: "B2",
      propertyId: "prop_cred",
      propertyName: "Kilimani Manor",
      orgId: "org_cred",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      applicantUid: OTHER_TENANT_UID,
      applicantName: "Mercy Wambui",
      applicantPhone: "+254711223344",
      desiredMoveInDate: "2026-12-15",
      status: "SUBMITTED",
      applicantIdVerified: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    tenantDb.collection("applications").doc("app_verified").set({
      unitId: "unit_cred",
      unitNumber: "B2",
      propertyId: "prop_cred",
      propertyName: "Kilimani Manor",
      orgId: "org_cred",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      applicantUid: TENANT_UID,
      applicantName: "Brian Ochieng",
      applicantPhone: "+254712345678",
      desiredMoveInDate: "2026-12-15",
      status: "SUBMITTED",
      applicantIdVerified: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // 7. Lease trustSealDigest + payment_receipts linked PAID invoice rules
  await assertSucceeds(
    landlordDb.collection("leases").doc("lease_cred").set({
      orgId: "org_cred",
      propertyId: "prop_cred",
      propertyName: "Kilimani Manor",
      unitId: "unit_cred",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      tenantPhone: "+254712345678",
      rentCents: 3800000,
      depositCents: 3800000,
      startDateEpochMs: Date.now() - 864000000,
      endDateEpochMs: Date.now() + 3000000000,
      dueDayOfMonth: 5,
      status: "ACTIVE",
      creditBalanceCents: 0,
      termsSummary: "Standard sealed lease",
      tenantIdVerified: true,
      landlordIdVerified: true,
      trustSealDigest: "SEAL-1234-ABCD-5678-EF90-1122-3344",
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("invoices").doc("inv_cred_paid").set({
      invoiceNumber: "INV-202612-B2",
      leaseId: "lease_cred",
      orgId: "org_cred",
      propertyId: "prop_cred",
      propertyName: "Kilimani Manor",
      unitId: "unit_cred",
      unitNumber: "B2",
      ownerUid: LANDLORD_UID,
      managerUids: [],
      authorizedUids: [LANDLORD_UID],
      tenantUid: TENANT_UID,
      tenantName: "Brian Ochieng",
      billingPeriod: "2026-12",
      rentCents: 3800000,
      extraChargesCents: 0,
      previousBalanceCents: 0,
      totalDueCents: 3800000,
      paidCents: 3800000,
      outstandingCents: 0,
      dueDateEpochMs: Date.now() - 1000,
      issuedAtEpochMs: Date.now() - 86400000,
      paidAtEpochMs: Date.now() - 500,
      status: "PAID",
      createdAt: now,
      updatedAt: now,
    });
  });

  const validReceiptDoc = {
    receiptNumber: "RCP-202612-B2-PAID",
    invoiceId: "inv_cred_paid",
    invoiceNumber: "INV-202612-B2",
    leaseId: "lease_cred",
    orgId: "org_cred",
    propertyId: "prop_cred",
    propertyName: "Kilimani Manor",
    unitId: "unit_cred",
    unitNumber: "B2",
    ownerUid: LANDLORD_UID,
    managerUids: [],
    authorizedUids: [LANDLORD_UID],
    tenantUid: TENANT_UID,
    tenantName: "Brian Ochieng",
    billingPeriod: "2026-12",
    paymentReferenceCode: "UBK7X92M10",
    paymentMethod: "M-Pesa Paybill",
    totalPaidCents: 3800000,
    totalDueCents: 3800000,
    paidAtEpochMs: Date.now() - 500,
    generatedAtEpochMs: Date.now() - 300,
    generatedByUid: LANDLORD_UID,
    generatedByName: "Wanjiku Kamau",
    fileName: "rentflow_receipt_RCP-202612-B2-PAID.pdf",
    mimeType: "application/pdf",
    fileSizeBytes: 1200,
    pdfDataUri: "data:application/pdf;base64,JVBERi0xLjQKMSAwIG9iago8PAovVHlwZSAvQ2F0YWxvZwo+PgplbmRvYmo=",
    status: "ISSUED",
    trustSealDigest: "SEAL-AAAA-BBBB-CCCC-DDDD-EEEE-FFFF",
    createdAt: pastDate(100),
    updatedAt: pastDate(100),
  };

  // Tenant cannot create a payment_receipt
  await assertFails(
    tenantDb.collection("payment_receipts").doc("inv_cred_paid").set({
      ...validReceiptDoc,
      generatedByUid: TENANT_UID,
    })
  );

  // Landlord creates receipt with trustSealDigest; Tenant & Landlord can read
  await assertSucceeds(landlordDb.collection("payment_receipts").doc("inv_cred_paid").set(validReceiptDoc));
  await assertSucceeds(tenantDb.collection("payment_receipts").doc("inv_cred_paid").get());
  await assertFails(otherDb.collection("payment_receipts").doc("inv_cred_paid").get());
});


