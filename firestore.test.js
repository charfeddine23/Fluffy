const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNotePayload(uid, syncId, overrides = {}) {
  const now = Date.now();
  return {
    syncId,
    userId: uid,
    title: "Architecture Note",
    content: "Body with #architecture and [[Beta]]",
    pagesJson: "",
    category: "Ideas",
    colorPreset: "frost",
    backgroundId: "none",
    customColorArgb: 0,
    isPinned: false,
    isFavorite: false,
    isArchived: false,
    isDeleted: false,
    deletedAt: 0,
    reminderAt: 0,
    folderId: null,
    isLocked: false,
    checklistJson: "",
    audioDurationSec: 0,
    audioByteSize: 0,
    audioExcludedOverLimit: false,
    createdAt: now - 5000,
    updatedAt: now - 1000,
    sortOrder: 0,
    serverUpdatedAt: new Date(now - 1000),
    ...overrides,
  };
}

function validSettingsPayload(uid, overrides = {}) {
  const now = Date.now();
  return {
    userId: uid,
    isDarkMode: true,
    isArabic: true,
    isGridView: true,
    notesViewMode: "grid",
    isBiometricEnabled: false,
    selectedCategory: "ALL",
    cloudSyncEnabled: true,
    selectedThemeId: "ayu_dark",
    appLanguageCode: "ar",
    nonScreenshotEnabled: false,
    coloredContainerBorders: true,
    isPremium: false,
    fabMenuStyle: "vertical_stack",
    selectedFontId: "sans_serif",
    vaultViewMode: "grid",
    lastCustomFabMenuStyle: "vertical_stack",
    isVaultLockEnabled: false,
    editorFontSizeSp: 16.0,
    editorTextAlign: "start",
    useGoogleAccountName: false,
    profileFirstName: "Fluffy",
    profileLastName: "User",
    profileAvatarChoice: "",
    floatingGlassDockEnabled: false,
    themeMode: "dark",
    appFontScale: 1.0,
    lineHeightMultiplier: 1.15,
    cardCornerStyle: "balanced",
    backdropOrbMode: "static",
    wallpaperDimAlpha: 0.45,
    wallpaperBlurEnabled: true,
    cardPreviewDensity: "standard",
    cardShowImagePreview: true,
    cardShowChecklistPreview: true,
    cardShowDateFooter: true,
    useDynamicColor: false,
    customAccentArgb: 0,
    reduceMotionEnabled: false,
    updatedAt: now - 1000,
    serverUpdatedAt: new Date(now - 1000),
    ...overrides,
  };
}

function validVaultCreatePayload(uid, id, overrides = {}) {
  const now = Date.now();
  return {
    id,
    userId: uid,
    title: "Passport Backup",
    literalContent: "Encrypted text",
    fileName: "",
    mimeType: "text/plain; charset=utf-8",
    byteSize: 14,
    sha256: "abc123",
    createdAt: now - 5000,
    isImmutable: true,
    rawFileBase64: "",
    noteMetaJson: "",
    serverCreatedAt: new Date(now - 1000),
    ...overrides,
  };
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

test("Unauthenticated users cannot read or write notes, settings, or vault", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/notes`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/notes`)
      .doc("note-1")
      .set(validNotePayload(ALICE_UID, "note-1"))
  );
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/settings/preferences`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/vault`).get());
});

test("Cross-user isolation blocks Alice from reading or writing Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/notes/bob-note-1`).set(validNotePayload(BOB_UID, "bob-note-1"));
    await db.doc(`users/${BOB_UID}/settings/preferences`).set(validSettingsPayload(BOB_UID));
    await db.doc(`users/${BOB_UID}/vault/bob-vault-1`).set(validVaultCreatePayload(BOB_UID, "bob-vault-1"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/notes`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/notes/bob-note-1`).get());
  await assertFails(
    aliceDb
      .doc(`users/${BOB_UID}/notes/bob-note-1`)
      .set(validNotePayload(ALICE_UID, "bob-note-1"), { merge: true })
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/notes/bob-note-1`).delete());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/settings/preferences`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/vault/bob-vault-1`).get());
});

test("Owner can list empty notes, create with nullable folderId, merge-update, get, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Empty collection list must succeed (mimics observeNotes before first note is written)
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/notes`).get());

  // Create with null folderId (mimics NoteEntity.folderId = null via SetOptions.merge())
  const noteId = "550e8400-e29b-41d4-a716-446655440000";
  const initialNote = validNotePayload(ALICE_UID, noteId, { folderId: null });
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).set(initialNote, { merge: true })
  );

  // Merge-update keeping createdAt immutable and setting folderId to integer
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).set(
      validNotePayload(ALICE_UID, noteId, {
        title: "Updated Note",
        folderId: 3,
        createdAt: initialNote.createdAt,
        updatedAt: Date.now(),
        serverUpdatedAt: new Date(Date.now() - 500),
      }),
      { merge: true }
    )
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/notes`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).delete());
});

test("Notes reject ghost fields, userId spoofing, immutable createdAt changes, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const noteId = "note-security-1";
  const initialNote = validNotePayload(ALICE_UID, noteId);
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).set(initialNote, { merge: true })
  );

  // Ghost field injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/notes/note-ghost`).set({
      ...validNotePayload(ALICE_UID, "note-ghost"),
      isAdmin: true,
    })
  );

  // Spoofed userId
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/notes/note-spoof`).set(validNotePayload(BOB_UID, "note-spoof"))
  );

  // Future serverUpdatedAt timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/notes/note-future`).set(
      validNotePayload(ALICE_UID, "note-future", {
        serverUpdatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Mutating immutable createdAt on update
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/notes/${noteId}`).set(
      validNotePayload(ALICE_UID, noteId, {
        createdAt: initialNote.createdAt + 1000,
      }),
      { merge: true }
    )
  );
});

test("Settings preferences support SetOptions.merge create and repeat updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.doc(`users/${ALICE_UID}/settings/preferences`);

  await assertSucceeds(ref.set(validSettingsPayload(ALICE_UID), { merge: true }));
  await assertSucceeds(
    ref.set(
      validSettingsPayload(ALICE_UID, {
        isDarkMode: false,
        editorFontSizeSp: 18.5,
        isPremium: true,
        serverUpdatedAt: new Date(Date.now() - 200),
      }),
      { merge: true }
    )
  );
  await assertSucceeds(ref.get());
});

test("Vault supports upsertVaultItemIfAbsent and upsertVaultItem merge updates while protecting createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const vaultId = "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d";
  const ref = aliceDb.doc(`users/${ALICE_UID}/vault/${vaultId}`);
  const initial = validVaultCreatePayload(ALICE_UID, vaultId);

  await assertSucceeds(ref.set(initial));
  await assertSucceeds(
    ref.set(
      {
        id: vaultId,
        userId: ALICE_UID,
        title: "Passport Backup Edited",
        literalContent: "Updated content",
        fileName: "",
        mimeType: "text/plain; charset=utf-8",
        byteSize: 15,
        sha256: "def456",
        createdAt: initial.createdAt,
        isImmutable: false,
        rawFileBase64: "",
        noteMetaJson: "",
        serverUpdatedAt: new Date(Date.now() - 200),
      },
      { merge: true }
    )
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/vault`).get());
  await assertSucceeds(ref.delete());
});

test("Scanner collections remain strictly denied for all users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/scanner`).get());
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/scanner/scan-1`).set({ title: "Should fail" })
  );
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/scanned_documents`).get());
});

test("Premium activation requests enforce pending-only owner creation and admin-only review by charfeddine23aa@gmail.com", async () => {
  const now = Date.now();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const unverifiedAdminDb = testEnv
    .authenticatedContext("unverified_admin", {
      email: "charfeddine23aa@gmail.com",
      email_verified: false,
    })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_999", {
      email: "charfeddine23aa@gmail.com",
      email_verified: true,
    })
    .firestore();

  const reqRefAlice = `premium_requests/${ALICE_UID}`;
  const validCreate = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    displayName: "Alice",
    note: "Please activate my VIP access",
    status: "pending",
    reviewedByEmail: "",
    rejectionReason: "",
    planDuration: "lifetime",
    expiresAt: 0,
    createdAt: now - 2000,
    updatedAt: now - 1000,
    serverUpdatedAt: new Date(now - 500),
  };

  // Owner cannot self-approve or pre-populate expiresAt/rejectionReason on create
  await assertFails(
    aliceDb.doc(reqRefAlice).set({
      ...validCreate,
      status: "approved",
    })
  );
  await assertFails(
    aliceDb.doc(reqRefAlice).set({
      ...validCreate,
      expiresAt: now + 86400000,
    })
  );

  // Owner creates valid pending request and can read own request
  await assertSucceeds(aliceDb.doc(reqRefAlice).set(validCreate));
  await assertSucceeds(aliceDb.doc(reqRefAlice).get());

  // Owner cannot self-approve on update
  await assertFails(
    aliceDb.doc(reqRefAlice).set(
      {
        ...validCreate,
        status: "approved",
        updatedAt: Date.now(),
        serverUpdatedAt: new Date(Date.now() - 200),
      },
      { merge: true }
    )
  );

  // Regular users & unverified admin cannot list all requests or read others
  await assertFails(aliceDb.collection("premium_requests").get());
  await assertFails(bobDb.doc(reqRefAlice).get());
  await assertFails(unverifiedAdminDb.collection("premium_requests").get());
  await assertFails(
    unverifiedAdminDb.doc(reqRefAlice).set(
      {
        status: "approved",
        reviewedByEmail: "charfeddine23aa@gmail.com",
        rejectionReason: "",
        planDuration: "monthly",
        expiresAt: Date.now() + 30 * 86400000,
        updatedAt: Date.now(),
        serverUpdatedAt: new Date(Date.now() - 200),
      },
      { merge: true }
    )
  );

  // Verified admin (charfeddine23aa@gmail.com) can list, approve with duration/expiry, reject with reason, and delete
  await assertSucceeds(adminDb.collection("premium_requests").get());
  await assertSucceeds(
    adminDb.doc(reqRefAlice).set(
      {
        ...validCreate,
        status: "approved",
        reviewedByEmail: "charfeddine23aa@gmail.com",
        rejectionReason: "",
        planDuration: "monthly",
        expiresAt: Date.now() + 30 * 86400000,
        updatedAt: Date.now(),
        serverUpdatedAt: new Date(Date.now() - 200),
      },
      { merge: true }
    )
  );
  await assertSucceeds(
    adminDb.doc(reqRefAlice).update({
      status: "rejected",
      reviewedByEmail: "charfeddine23aa@gmail.com",
      rejectionReason: "Payment verification missing",
      expiresAt: 0,
      updatedAt: Date.now(),
      serverUpdatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(adminDb.doc(reqRefAlice).delete());
});

test("Primary admin can grant and revoke secondary admins in /admins while non-primary admins cannot", async () => {
  const now = Date.now();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const primaryAdminDb = testEnv
    .authenticatedContext("admin_uid_999", {
      email: "charfeddine23aa@gmail.com",
      email_verified: true,
    })
    .firestore();

  const aliceAdminEntry = {
    email: "alice@example.com",
    addedByEmail: "charfeddine23aa@gmail.com",
    createdAt: now - 1000,
    serverUpdatedAt: new Date(now - 500),
  };

  // Alice cannot promote herself or list admins
  await assertFails(aliceDb.doc("admins/alice@example.com").set(aliceAdminEntry));
  await assertFails(aliceDb.collection("admins").get());

  // Primary admin promotes Alice
  await assertSucceeds(primaryAdminDb.doc("admins/alice@example.com").set(aliceAdminEntry));
  await assertSucceeds(aliceDb.doc("admins/alice@example.com").get());
  await assertSucceeds(aliceDb.collection("admins").get());

  // Bob submits a request; now secondary admin Alice can review it, but cannot promote Bob to admin
  await assertSucceeds(
    bobDb.doc(`premium_requests/${BOB_UID}`).set({
      userId: BOB_UID,
      userEmail: "bob@example.com",
      displayName: "Bob",
      note: "Yearly please",
      status: "pending",
      reviewedByEmail: "",
      rejectionReason: "",
      planDuration: "yearly",
      expiresAt: 0,
      createdAt: now - 500,
      updatedAt: now - 500,
      serverUpdatedAt: new Date(now - 200),
    })
  );
  await assertSucceeds(aliceDb.collection("premium_requests").get());
  await assertSucceeds(
    aliceDb.doc(`premium_requests/${BOB_UID}`).update({
      status: "approved",
      reviewedByEmail: "alice@example.com",
      rejectionReason: "",
      planDuration: "yearly",
      expiresAt: now + 365 * 86400000,
      updatedAt: Date.now(),
      serverUpdatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.doc("admins/bob@example.com").set({
      email: "bob@example.com",
      addedByEmail: "alice@example.com",
      createdAt: now,
      serverUpdatedAt: new Date(now - 100),
    })
  );

  // Primary admin revokes Alice's admin role; primary admin cannot delete self
  await assertSucceeds(primaryAdminDb.doc("admins/alice@example.com").delete());
  await assertFails(primaryAdminDb.doc("admins/charfeddine23aa@gmail.com").delete());
});

test("Google Drive invite-only access requests enforce owner pending creation and admin review", async () => {
  const now = Date.now();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_999", {
      email: "charfeddine23aa@gmail.com",
      email_verified: true,
    })
    .firestore();

  const reqRefAlice = `drive_access_requests/${ALICE_UID}`;
  const validDriveReq = {
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    displayName: "Alice",
    note: "Please invite alice@example.com",
    status: "pending",
    reviewedByEmail: "",
    rejectionReason: "",
    createdAt: now - 2000,
    updatedAt: now - 1000,
    serverUpdatedAt: new Date(now - 500),
  };

  await assertFails(
    aliceDb.doc(reqRefAlice).set({
      ...validDriveReq,
      status: "approved",
    })
  );
  await assertSucceeds(aliceDb.doc(reqRefAlice).set(validDriveReq));
  await assertSucceeds(aliceDb.doc(reqRefAlice).get());
  await assertFails(bobDb.doc(reqRefAlice).get());
  await assertFails(aliceDb.collection("drive_access_requests").get());

  await assertSucceeds(adminDb.collection("drive_access_requests").get());
  await assertSucceeds(
    adminDb.doc(reqRefAlice).update({
      status: "approved",
      reviewedByEmail: "charfeddine23aa@gmail.com",
      rejectionReason: "",
      updatedAt: Date.now(),
      serverUpdatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(adminDb.doc(reqRefAlice).delete());
});

test("Crash reports allow signed-in owner creation while restricting list, resolve, and delete to admins", async () => {
  const now = Date.now();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_999", {
      email: "charfeddine23aa@gmail.com",
      email_verified: true,
    })
    .firestore();

  const reportId = "crash_1700000000_abc123";
  const validCrash = {
    reportId,
    userId: ALICE_UID,
    userEmail: "alice@example.com",
    displayName: "Alice",
    errorType: "IllegalStateException",
    message: "Unexpected state in PDF exporter",
    stackTrace: "java.lang.IllegalStateException: Unexpected state\n\tat com.example.PdfExporter.export(PdfExporter.kt:42)",
    screenTag: "pdf_library",
    deviceModel: "Pixel 8",
    androidVersion: "Android 14 (API 34)",
    appVersion: "2.4.0",
    fatal: true,
    status: "open",
    createdAt: now - 1000,
    updatedAt: now - 1000,
    serverUpdatedAt: new Date(now - 500),
  };

  // Unauthenticated context cannot create or list crash reports
  await assertFails(unauthDb.doc(`crash_reports/${reportId}`).set(validCrash));
  await assertFails(unauthDb.collection("crash_reports").get());

  // Signed-in user cannot spoof another userId or pre-resolve a crash report or inject extra fields
  await assertFails(
    aliceDb.doc(`crash_reports/${reportId}`).set({
      ...validCrash,
      userId: BOB_UID,
    })
  );
  await assertFails(
    aliceDb.doc(`crash_reports/${reportId}`).set({
      ...validCrash,
      status: "resolved",
    })
  );
  await assertFails(
    aliceDb.doc(`crash_reports/${reportId}`).set({
      ...validCrash,
      extraField: "hack",
    })
  );

  // Valid crash report creation succeeds for Alice
  await assertSucceeds(aliceDb.doc(`crash_reports/${reportId}`).set(validCrash));
  await assertSucceeds(aliceDb.doc(`crash_reports/${reportId}`).get());

  // Non-admins cannot list all crash reports, read Bob's/Alice's other reports, resolve, or delete
  await assertFails(aliceDb.collection("crash_reports").get());
  await assertFails(bobDb.doc(`crash_reports/${reportId}`).get());
  await assertFails(
    aliceDb.doc(`crash_reports/${reportId}`).update({
      status: "resolved",
      updatedAt: Date.now(),
      serverUpdatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(aliceDb.doc(`crash_reports/${reportId}`).delete());

  // Admin can list all crash reports, mark resolved/reopen, and delete
  await assertSucceeds(adminDb.collection("crash_reports").get());
  await assertSucceeds(
    adminDb.doc(`crash_reports/${reportId}`).update({
      status: "resolved",
      updatedAt: Date.now(),
      serverUpdatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(adminDb.doc(`crash_reports/${reportId}`).delete());
});

