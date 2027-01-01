const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const EVE_UID = "eve_uid_003";
const ALBUM_ID = "album_couple_001";
const INVITE_CODE = "AB23CD";
const MEMORY_ID = "memory_001";
const SAMPLE_DATA_URL = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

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

async function seedAlbumWithOwnerAndPartner(includePartner = true) {
  const now = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("albums").doc(ALBUM_ID).set({
      title: "Kenangan Berdua",
      anniversaryDate: "2025-02-14",
      ownerUid: ALICE_UID,
      partnerUid: includePartner ? BOB_UID : "",
      ownerNickname: "Aku",
      partnerNickname: "Dia",
      inviteCode: INVITE_CODE,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("inviteCodes").doc(INVITE_CODE).set({
      albumId: ALBUM_ID,
      ownerUid: ALICE_UID,
      createdAt: now,
    });
    await db.collection("albums").doc(ALBUM_ID).collection("members").doc(ALICE_UID).set({
      displayName: "Alice",
      role: "owner",
      joinedWithCode: INVITE_CODE,
      createdAt: now,
    });
    if (includePartner) {
      await db.collection("albums").doc(ALBUM_ID).collection("members").doc(BOB_UID).set({
        displayName: "Bob",
        role: "partner",
        joinedWithCode: INVITE_CODE,
        createdAt: now,
      });
    }
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("albums").doc(ALBUM_ID).get());
  await assertFails(unauthDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(
    unauthDb.collection("albums").doc(ALBUM_ID).collection("memories").get()
  );
  await assertFails(
    unauthDb.collection("albums").doc(ALBUM_ID).collection("streak").doc("current").get()
  );
});

test("User profile and saved books enforce strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      albumId: ALBUM_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      albumId: "other_album_02",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc(ALBUM_ID).set({
      title: "Kenangan Berdua",
      anniversaryDate: "2025-02-14",
      inviteCode: INVITE_CODE,
      role: "owner",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").get()
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      albumId: "hijack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      albumId: "future_test",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can atomically create album, inviteCode, and owner member doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("albums").doc(ALBUM_ID), {
    title: "Cerita Kita",
    anniversaryDate: "2024-06-12",
    ownerUid: ALICE_UID,
    partnerUid: "",
    ownerNickname: "Rani",
    partnerNickname: "Bima",
    inviteCode: INVITE_CODE,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(aliceDb.collection("inviteCodes").doc(INVITE_CODE), {
    albumId: ALBUM_ID,
    ownerUid: ALICE_UID,
    createdAt: ts,
  });
  batch.set(aliceDb.collection("albums").doc(ALBUM_ID).collection("members").doc(ALICE_UID), {
    displayName: "Rani",
    role: "owner",
    joinedWithCode: INVITE_CODE,
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Listing all albums or invite codes is blocked
  await assertFails(aliceDb.collection("albums").get());
  await assertFails(aliceDb.collection("inviteCodes").get());
});

test("Partner can join empty slot with invite code; third user Eve is rejected", async () => {
  await seedAlbumWithOwnerAndPartner(false);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  // Bob looks up invite code and previews open album
  await assertSucceeds(bobDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertSucceeds(bobDb.collection("albums").doc(ALBUM_ID).get());

  // Bob joins atomically
  const batch = bobDb.batch();
  batch.update(bobDb.collection("albums").doc(ALBUM_ID), {
    partnerUid: BOB_UID,
    updatedAt: ts,
  });
  batch.set(bobDb.collection("albums").doc(ALBUM_ID).collection("members").doc(BOB_UID), {
    displayName: "Bob",
    role: "partner",
    joinedWithCode: INVITE_CODE,
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Now album is full (2/2): Eve cannot read or hijack partnerUid
  await assertFails(eveDb.collection("albums").doc(ALBUM_ID).get());
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).update({
      partnerUid: EVE_UID,
      updatedAt: ts,
    })
  );
  // Bob cannot overwrite owner-only fields
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).update({
      title: "Hacked",
      updatedAt: ts,
    })
  );
  // Owner can edit album title & nicknames
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("albums").doc(ALBUM_ID).update({
      title: "Kisah Indah",
      ownerNickname: "A",
      partnerNickname: "B",
      updatedAt: ts,
    })
  );
});

test("Memories, photoData, and streak strictly isolate album members and validate schema", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice creates a memory + photoData (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).set({
      title: "Kopi sore",
      caption: "Hujan di kafe favorit",
      month: 5,
      year: 2026,
      uploadedBy: "Aku",
      favorite: false,
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc(MEMORY_ID).set({
      authorUid: ALICE_UID,
      imageDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
    })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("bad_mem").set({
      id: "bad_mem",
      title: "Bad",
      caption: "",
      month: 5,
      year: 2026,
      uploadedBy: "Aku",
      favorite: false,
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partner Bob can list, read, favorite, and read photoData
  await assertSucceeds(bobDb.collection("albums").doc(ALBUM_ID).collection("memories").get());
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc(MEMORY_ID).get()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot mutate immutable createdAt or authorUid
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).update({
      authorUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Eve (non-member) denied everything
  await assertFails(eveDb.collection("albums").doc(ALBUM_ID).collection("memories").get());
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc(MEMORY_ID).get()
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).delete()
  );

  // Invalid data URL rejected
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("bad_url").set({
      title: "Bad URL",
      caption: "",
      month: 5,
      year: 2026,
      uploadedBy: "Aku",
      favorite: false,
      authorUid: ALICE_UID,
      thumbDataUrl: "https://evil.example/x.jpg",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Streak create & update by members; denied for Eve
  const streakRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("streak").doc("current");
  await assertSucceeds(
    streakRef.set({
      count: 1,
      longest: 1,
      lastCompletedDate: "2027-01-01",
      ownerLastDate: "2027-01-01",
      partnerLastDate: "2027-01-01",
      recentDates: ["2027-01-01"],
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("streak").doc("current").update({
      count: 2,
      longest: 2,
      lastCompletedDate: "2027-01-02",
      partnerLastDate: "2027-01-02",
      recentDates: ["2027-01-01", "2027-01-02"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("streak").doc("current").get()
  );

  // Owner or partner can delete memory & photoData
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).delete()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc(MEMORY_ID).delete()
  );
});

test("Memory day, reactions, and comments enforce album member access and schema", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 5000);
  const memRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID);

  // Create memory with day & empty reactions
  await assertSucceeds(
    memRef.set({
      title: "Pantai Sore",
      caption: "Sunset indah",
      day: 14,
      month: 2,
      year: 2026,
      uploadedBy: "Aku",
      favorite: false,
      reactions: {},
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid day (>31) rejected
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("bad_day").set({
      title: "Invalid",
      caption: "",
      day: 32,
      month: 2,
      year: 2026,
      uploadedBy: "Aku",
      favorite: false,
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partner Bob reacts using dotted field update
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID).update({
      [`reactions.${BOB_UID}`]: "❤️",
      day: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Comments create, list, delete by members
  const commentRef = memRef.collection("comments").doc("comment_001");
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID)
      .collection("comments").doc("comment_001").set({
        authorUid: BOB_UID,
        authorName: "Dia",
        text: "Kangen momen ini banget!",
        createdAt: ts,
      })
  );
  await assertSucceeds(memRef.collection("comments").get());

  // Spoofed authorUid rejected
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID)
      .collection("comments").doc("spoof_001").set({
        authorUid: ALICE_UID,
        authorName: "Aku",
        text: "Palsu",
        createdAt: ts,
      })
  );

  // Eve & unauth denied comments read/write
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID)
      .collection("comments").get()
  );
  await assertFails(
    unauthDb.collection("albums").doc(ALBUM_ID).collection("memories").doc(MEMORY_ID)
      .collection("comments").get()
  );

  // Member can delete comment
  await assertSucceeds(commentRef.delete());
});

test("Chunked lossless photoData manifest and chunks enforce member isolation and schema", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const photoRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01");

  // Upload 2 chunks + manifest
  await assertSucceeds(
    photoRef.collection("chunks").doc("0").set({
      authorUid: ALICE_UID,
      index: 0,
      data: "AAAA",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    photoRef.collection("chunks").doc("1").set({
      authorUid: ALICE_UID,
      index: 1,
      data: "BBBB",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    photoRef.set({
      authorUid: ALICE_UID,
      chunkCount: 2,
      mimeType: "image/jpeg",
      originalSize: 1024000,
      createdAt: ts,
    })
  );

  // Partner Bob can read manifest and chunks
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01").get()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01")
      .collection("chunks").get()
  );

  // Outsider Eve denied
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01")
      .collection("chunks").get()
  );

  // Invalid chunkCount (>40) denied
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_bad_hd").set({
      authorUid: ALICE_UID,
      chunkCount: 99,
      mimeType: "image/jpeg",
      originalSize: 5000000,
      createdAt: ts,
    })
  );

  // Member can delete chunk & manifest
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01")
      .collection("chunks").doc("0").delete()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("photoData").doc("mem_hd_01").delete()
  );
});

test("User bgThemeId and specialDates enforce strict ownership and album membership", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // User profile can save optional bgThemeId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      albumId: ALBUM_ID,
      bgThemeId: "peach",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bgThemeId: "lavender",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Members can create, read, and delete specialDates
  const dateRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("specialDates").doc("sd_001");
  await assertSucceeds(
    dateRef.set({
      title: "Ulang Tahun Pasangan",
      day: 14,
      month: 2,
      year: 2002,
      emoji: "🎂",
      repeatYearly: true,
      authorUid: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("specialDates").get()
  );

  // Outsider denied
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("specialDates").get()
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("specialDates").doc("sd_evil").set({
      title: "Hack",
      day: 1,
      month: 1,
      year: 0,
      emoji: "🎉",
      repeatYearly: true,
      authorUid: EVE_UID,
      createdAt: ts,
    })
  );

  // Member can delete
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("specialDates").doc("sd_001").delete()
  );
});

test("QuizScores enforce own-UID writes and album-member scoreboard reads", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice writes her own quiz score
  await assertSucceeds(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("quizScores").doc(ALICE_UID).set({
      displayName: "Aku",
      bestScore: 65,
      bestStreak: 4,
      totalPlayed: 1,
      updatedAt: ts,
    })
  );

  // Bob can read Alice's score and write his own
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("quizScores").get()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("quizScores").doc(BOB_UID).set({
      displayName: "Dia",
      bestScore: 80,
      bestStreak: 5,
      totalPlayed: 2,
      updatedAt: ts,
    })
  );

  // Bob cannot overwrite Alice's score doc
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("quizScores").doc(ALICE_UID).update({
      bestScore: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid negative score rejected
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("quizScores").doc(ALICE_UID).update({
      bestScore: -10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Eve cannot read or write
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("quizScores").get()
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("quizScores").doc(EVE_UID).set({
      displayName: "Eve",
      bestScore: 99,
      bestStreak: 5,
      totalPlayed: 1,
      updatedAt: ts,
    })
  );
});

test("bucketList: members can create, toggle, link memory, edit, delete; outsiders and invalid payloads denied", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const itemRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_001");

  // Alice creates a bucket list item
  await assertSucceeds(
    itemRef.set({
      title: "Road trip ke Bandung",
      note: "Berangkat pagi, mampir kopi Lembang",
      category: "travel",
      emoji: "✈️",
      completed: false,
      completedDate: "",
      linkedMemoryId: "",
      authorUid: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid category rejected
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_bad").set({
      title: "Invalid",
      note: "",
      category: "unknown",
      emoji: "✨",
      completed: false,
      completedDate: "",
      linkedMemoryId: "",
      authorUid: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob (partner) can read, list, toggle completed, and link a memory
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("bucketList").get()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_001").update({
      completed: true,
      completedDate: "2027-01-01",
      linkedMemoryId: MEMORY_ID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot spoof authorUid on update
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_001").update({
      authorUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Eve cannot read, create, update, or delete
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("bucketList").get()
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_eve").set({
      title: "Intrude",
      note: "",
      category: "fun",
      emoji: "🎉",
      completed: false,
      completedDate: "",
      linkedMemoryId: "",
      authorUid: EVE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_001").delete()
  );

  // Partner Bob can delete item
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("bucketList").doc("wish_001").delete()
  );
});

test("widgetNote: members can send/update note and photo; outsiders and invalid payloads denied", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const noteRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current");

  // Alice sends a note with photo
  await assertSucceeds(
    noteRef.set({
      message: "Sayang aku minta maaf ya",
      senderUid: ALICE_UID,
      senderName: "Aku",
      photoDataUrl: SAMPLE_DATA_URL,
      mode: "note",
      updatedAt: ts,
    })
  );

  // Partner Bob reads it and replies
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").get()
  );
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").update({
      message: "Iya sayang, udah dimaafin",
      senderUid: BOB_UID,
      senderName: "Dia",
      photoDataUrl: "",
      mode: "note",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject spoofing senderUid
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").update({
      senderUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid mode
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").update({
      mode: "invalid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Eve cannot read or write
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").get()
  );
  await assertFails(
    eveDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current").set({
      message: "Spam",
      senderUid: EVE_UID,
      senderName: "Eve",
      photoDataUrl: "",
      mode: "note",
      updatedAt: ts,
    })
  );
});

test("widgetNote: recipient can send heart reaction without altering note; self-react and spoofing denied", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = new Date(Date.now() - 3000);
  const aliceNoteRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current");
  const bobNoteRef = bobDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current");
  const eveNoteRef = eveDb.collection("albums").doc(ALBUM_ID).collection("widgetNote").doc("current");

  // Alice sends a note with empty reaction fields
  await assertSucceeds(
    aliceNoteRef.set({
      message: "Jangan lupa makan siang ya",
      senderUid: ALICE_UID,
      senderName: "Aku",
      photoDataUrl: SAMPLE_DATA_URL,
      mode: "note",
      reactionEmoji: "",
      reactedByUid: "",
      reactedByName: "",
      reactedAtMs: 0,
      updatedAt: ts,
    })
  );

  // Alice cannot self-react to her own note
  await assertFails(
    aliceNoteRef.update({
      reactionEmoji: "❤️",
      reactedByUid: ALICE_UID,
      reactedByName: "Aku",
      reactedAtMs: Date.now(),
    })
  );

  // Alice cannot spoof Bob's reaction while updating her own note
  await assertFails(
    aliceNoteRef.update({
      message: "Fake react",
      senderUid: ALICE_UID,
      senderName: "Aku",
      photoDataUrl: "",
      mode: "note",
      reactionEmoji: "❤️",
      reactedByUid: BOB_UID,
      reactedByName: "Dia",
      reactedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob (recipient) cannot spoof senderUid or alter message while reacting
  await assertFails(
    bobNoteRef.update({
      reactionEmoji: "❤️",
      reactedByUid: ALICE_UID,
      reactedByName: "Aku",
      reactedAtMs: Date.now(),
    })
  );
  await assertFails(
    bobNoteRef.update({
      message: "Diubah diam-diam",
      reactionEmoji: "❤️",
      reactedByUid: BOB_UID,
      reactedByName: "Dia",
      reactedAtMs: Date.now(),
    })
  );

  // Outsider Eve cannot react
  await assertFails(
    eveNoteRef.update({
      reactionEmoji: "❤️",
      reactedByUid: EVE_UID,
      reactedByName: "Eve",
      reactedAtMs: Date.now(),
    })
  );

  // Bob (recipient) successfully sends a heart reaction without altering note/updatedAt
  await assertSucceeds(
    bobNoteRef.update({
      reactionEmoji: "❤️",
      reactedByUid: BOB_UID,
      reactedByName: "Dia",
      reactedAtMs: Date.now(),
    })
  );

  // Alice sends a new note and clears reaction fields cleanly
  await assertSucceeds(
    aliceNoteRef.update({
      message: "Makasih sudah dibaca!",
      senderUid: ALICE_UID,
      senderName: "Aku",
      photoDataUrl: "",
      mode: "note",
      reactionEmoji: "",
      reactedByUid: "",
      reactedByName: "",
      reactedAtMs: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("memories: isTimeCapsule optional boolean validated on create and update", async () => {
  await seedAlbumWithOwnerAndPartner(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const capsuleRef = aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("capsule_001");

  // Valid boolean isTimeCapsule allowed
  await assertSucceeds(
    capsuleRef.set({
      title: "Surat untuk kita nanti",
      caption: "Buka tepat tanggalnya ya",
      day: 14,
      month: 2,
      year: 2028,
      uploadedBy: "Aku",
      favorite: false,
      isTimeCapsule: true,
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-boolean isTimeCapsule rejected on create
  await assertFails(
    aliceDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("capsule_bad").set({
      title: "Bad",
      caption: "",
      day: 14,
      month: 2,
      year: 2028,
      uploadedBy: "Aku",
      favorite: false,
      isTimeCapsule: "yes",
      authorUid: ALICE_UID,
      thumbDataUrl: SAMPLE_DATA_URL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid boolean update allowed for member, non-boolean rejected
  await assertSucceeds(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("capsule_001").update({
      isTimeCapsule: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("albums").doc(ALBUM_ID).collection("memories").doc("capsule_001").update({
      isTimeCapsule: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});





