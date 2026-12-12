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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vocabulary").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vocabulary").doc("beautiful").set({
      userId: ALICE_UID,
      word: "Beautiful",
      normalizedWord: "beautiful",
      englishDefinition: "Pleasing to the senses or mind.",
      urduMeaning: "خوبصورت",
      pashtoMeaning: "ښکلی",
      listName: "General",
      masteryLevel: 0,
      reviewCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and partially update UserProfile; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Reader",
      email: "alice@example.com",
      preferredLanguage: "BOTH",
      dailyWordGoal: 10,
      wordsLearnedToday: 2,
      totalWordsRead: 120,
      totalTranslationsCount: 5,
      streakDays: 3,
      lastActiveDate: "2026-12-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "PASHTO",
      dailyWordGoal: 15,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyWordGoal: 20,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage vocabulary, lists, progress, bookmarks, highlights, and recent lookups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Vocabulary create & update (NO id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vocabulary").doc("beautiful").set({
      userId: ALICE_UID,
      word: "Beautiful",
      normalizedWord: "beautiful",
      partOfSpeech: "Adjective",
      phonetic: "BYOO-ti-ful",
      englishDefinition: "Pleasing to the senses or mind.",
      urduMeaning: "خوبصورت",
      pashtoMeaning: "ښکلی",
      contextSentence: "She has a beautiful garden.",
      contextualExplanation: "Describing aesthetic beauty.",
      exampleSentence: "She has a beautiful garden.",
      exampleUrdu: "اس کا ایک خوبصورت باغ ہے۔",
      examplePashto: "هغه یو ښکلی باغ لري.",
      synonyms: ["lovely", "pretty"],
      antonyms: ["ugly"],
      listName: "General",
      masteryLevel: 1,
      reviewCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vocabulary").doc("garden").set({
      id: "garden",
      userId: ALICE_UID,
      word: "Garden",
      normalizedWord: "garden",
      englishDefinition: "A piece of ground for growing flowers.",
      urduMeaning: "باغ",
      pashtoMeaning: "باغ",
      listName: "General",
      masteryLevel: 0,
      reviewCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List subcollection succeeds for owner (including empty collections)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vocabulary").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vocabLists").get());

  // Cross-user list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vocabulary").get());

  // Reading progress create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("readingProgress").doc("builtin_secret_garden").set({
      userId: ALICE_UID,
      bookId: "builtin_secret_garden",
      bookTitle: "The Secret Garden",
      bookAuthor: "Frances Hodgson Burnett",
      sourceType: "BUILTIN",
      currentPage: 2,
      totalPages: 6,
      progressPercent: 33.3,
      lastReadDate: "2026-12-12",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bookmark & Highlight create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      bookId: "builtin_secret_garden",
      bookTitle: "The Secret Garden",
      pageIndex: 2,
      note: "Important chapter",
      excerpt: "She has a beautiful garden.",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("highlights").doc("hl_1").set({
      userId: ALICE_UID,
      bookId: "builtin_secret_garden",
      pageIndex: 2,
      selectedText: "beautiful garden",
      colorHex: "#FFE082",
      note: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recentLookups").doc("beautiful").set({
      userId: ALICE_UID,
      word: "Beautiful",
      urduMeaning: "خوبصورت",
      pashtoMeaning: "ښکلی",
      partOfSpeech: "Adjective",
      bookTitle: "The Secret Garden",
      createdAt: now,
      updatedAt: now,
    })
  );
});
