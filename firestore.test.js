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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users_private").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users_public").where("discoverable", "==", true).get());
  await assertFails(
    unauthDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(unauthDb.collection("stories").where("discoverable", "==", true).get());
});

test("users_private isolates PII strictly to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users_private").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      themeMode: "SYSTEM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users_private").doc(ALICE_UID).update({
      themeMode: "DARK",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot read or write Alice's private doc
  await assertFails(bobDb.collection("users_private").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users_private").doc(ALICE_UID).update({
      themeMode: "LIGHT",
      updatedAt: pastDate(500),
    })
  );
});

test("users_public enforces discoverable query alignment and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeStatusVisible: true,
      discoverable: true,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update Note
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      noteText: "Listening to music",
      noteUpdatedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Filtered discoverable query succeeds for Bob
  await assertSucceeds(bobDb.collection("users_public").where("discoverable", "==", true).get());
  // Unfiltered list fails
  await assertFails(bobDb.collection("users_public").get());
  // Bob cannot edit Alice's public profile
  await assertFails(
    bobDb.collection("users_public").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Conversations and messages enforce participant isolation, reactions, and unsend", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);
  const convId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Alice creates DM with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered conversation list succeeds for Bob, fails for Charlie (no match) and unfiltered fails
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("conversations").get());
  await assertFails(charlieDb.collection("conversations").doc(convId).get());

  // Alice sends a message
  const msgId = "msg_001";
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc(msgId).set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hey Bob!",
      reactions: {},
      unsent: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update conversation preview
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      lastMessageText: "Hey Bob!",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageAt: pastDate(1000),
      readByUids: [ALICE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob queries messages with participantUids filter
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Charlie cannot read Alice-Bob messages (unfiltered list, querying Alice's UID, or direct get)
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").get()
  );
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc(msgId).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_hack").set({
      conversationId: convId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Intruder",
      reactions: {},
      unsent: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob adds his own reaction
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      [`reactions.${BOB_UID}`]: "❤️",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot forge Alice's reaction
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      [`reactions.${ALICE_UID}`]: "😡",
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot unsend Alice's message
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      unsent: true,
      messageType: "UNSENT",
      text: "",
      updatedAt: pastDate(300),
    })
  );

  // Alice can unsend her own message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc(msgId).update({
      unsent: true,
      messageType: "UNSENT",
      text: "",
      updatedAt: pastDate(200),
    })
  );
});

test("Stories enforce author ownership and viewer tracking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      storyType: "TEXT",
      caption: "Hello Messenger!",
      gradientId: "BLUE_VIOLET",
      discoverable: true,
      viewedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("stories").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("stories").get());

  // Bob marks story as viewed
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewedByUids: [BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot delete Alice's story
  await assertFails(bobDb.collection("stories").doc("story_1").delete());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      storyType: "TEXT",
      caption: "Future",
      gradientId: "BLUE_VIOLET",
      discoverable: true,
      viewedByUids: [],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Developer ID (arshixqueen@gmail.com) verified badge and publicEmail are strictly protected", async () => {
  const devUid = "dev_arshi_uid";
  const devDb = testEnv.authenticatedContext(devUid, {
    email: "arshixqueen@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofUnverifiedDb = testEnv.authenticatedContext("spoof_1", {
    email: "arshixqueen@gmail.com",
    email_verified: false,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate();

  // Unverified email spoof cannot claim developerVerified
  await assertFails(
    spoofUnverifiedDb.collection("users_public").doc("spoof_1").set({
      userId: "spoof_1",
      displayName: "Fake Dev",
      developerVerified: true,
      showEmailPublicly: true,
      publicEmail: "arshixqueen@gmail.com",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user Bob cannot claim developerVerified
  await assertFails(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      developerVerified: true,
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Verified Developer account can create profile with hidden email first
  await assertSucceeds(
    devDb.collection("users_public").doc(devUid).set({
      userId: devUid,
      displayName: "Arshi Queen",
      avatarBase64: "abc123base64",
      customProfileSet: true,
      developerVerified: true,
      showEmailPublicly: false,
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Developer can toggle showEmailPublicly ON and expose publicEmail
  await assertSucceeds(
    devDb.collection("users_public").doc(devUid).update({
      showEmailPublicly: true,
      publicEmail: "arshixqueen@gmail.com",
      updatedAt: pastDate(500),
    })
  );

  // Developer can change displayName multiple times without 30-day cooldown
  await assertSucceeds(
    devDb.collection("users_public").doc(devUid).update({
      displayName: "Arshi Official",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    devDb.collection("users_public").doc(devUid).update({
      displayName: "Queen Arshi",
      updatedAt: pastDate(300),
    })
  );
});

test("Regular users can change avatar/email visibility anytime, and change name once per 30 days", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const ts = pastDate(5000);

  // Alice cannot pre-seed a backdated lastNameChangedAt on create
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      lastNameChangedAt: new Date(Date.now() - 40 * 24 * 60 * 60 * 1000),
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid profile create
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      showEmailPublicly: false,
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can show her own email publicly, and hide it again
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      showEmailPublicly: true,
      publicEmail: "alice@example.com",
      updatedAt: pastDate(1000),
    })
  );
  // Alice cannot spoof someone else's email in publicEmail
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      showEmailPublicly: true,
      publicEmail: "arshixqueen@gmail.com",
      updatedAt: pastDate(900),
    })
  );

  // Alice can do her first custom name change with serverTimestamp()
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      displayName: "Alice Custom",
      customProfileSet: true,
      lastNameChangedAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // During 30-day cooldown, Alice CAN still change avatar and email visibility
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      avatarBase64: "new_avatar_payload",
      showEmailPublicly: false,
      publicEmail: aliceDb.app.firebase.firestore.FieldValue.delete(),
      updatedAt: serverTs,
    })
  );

  // During 30-day cooldown, Alice CANNOT change her displayName again
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      displayName: "Alice Second Change",
      lastNameChangedAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Simulate 31 days having elapsed since lastNameChangedAt
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users_public")
      .doc(ALICE_UID)
      .update({
        lastNameChangedAt: new Date(Date.now() - 31 * 24 * 60 * 60 * 1000),
      });
  });

  // After 30 days, Alice CAN change her displayName again
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      displayName: "Alice After 30 Days",
      lastNameChangedAt: serverTs,
      updatedAt: serverTs,
    })
  );
});

test("Every user profile supports validated profileHandle and profileUrl lookup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);

  // Phishing or mismatched profileUrl rejected
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      profileHandle: "alice.123",
      profileUrl: "https://evil.example/alice",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid profileHandle + profileUrl succeeds
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      profileHandle: "alice.12345",
      profileUrl: "https://m.me/alice.12345",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can look up Alice by profileHandle when discoverable is true
  const snap = await assertSucceeds(
    bobDb
      .collection("users_public")
      .where("discoverable", "==", true)
      .where("profileHandle", "==", "alice.12345")
      .get()
  );
  if (snap.empty) {
    throw new Error("Expected Alice profile lookup by profileHandle to return a match");
  }
});

test("Developer ID can permanently ban users, block messages, and block calls; non-developers cannot", async () => {
  const devUid = "dev_arshi_uid";
  const devDb = testEnv.authenticatedContext(devUid, {
    email: "arshixqueen@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(5000);
  const convId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Create profiles and DM conversation
  await assertSucceeds(
    devDb.collection("users_public").doc(devUid).set({
      userId: devUid,
      displayName: "Arshi Queen",
      developerVerified: true,
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user Alice cannot moderate Bob or herself
  await assertFails(
    aliceDb.collection("users_public").doc(BOB_UID).update({
      accountBanned: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      messagesBlocked: true,
      updatedAt: pastDate(1000),
    })
  );

  // Developer blocks Bob's messages and calls
  await assertSucceeds(
    devDb.collection("users_public").doc(BOB_UID).update({
      messagesBlocked: true,
      callsBlocked: true,
      moderatedBy: devUid,
      updatedAt: pastDate(900),
    })
  );

  // Bob cannot send a message when messagesBlocked is true
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_blocked").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Blocked msg",
      reactions: {},
      unsent: false,
      createdAt: pastDate(800),
      updatedAt: pastDate(800),
    })
  );

  // Bob cannot initiate a call when callsBlocked is true, and Alice cannot ring Bob either
  await assertFails(
    bobDb.collection("calls").doc("call_1").set({
      conversationId: convId,
      callerId: BOB_UID,
      callerName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: pastDate(700),
      updatedAt: pastDate(700),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_2").set({
      conversationId: convId,
      callerId: ALICE_UID,
      callerName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      createdAt: pastDate(700),
      updatedAt: pastDate(700),
    })
  );

  // Developer permanently bans Bob
  await assertSucceeds(
    devDb.collection("users_public").doc(BOB_UID).update({
      accountBanned: true,
      messagesBlocked: true,
      callsBlocked: true,
      banReason: "Violated community rules",
      bannedAt: pastDate(600),
      moderatedBy: devUid,
      updatedAt: pastDate(600),
    })
  );

  // Banned Bob cannot unban himself, update his profile, or post stories
  await assertFails(
    bobDb.collection("users_public").doc(BOB_UID).update({
      accountBanned: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users_public").doc(BOB_UID).update({
      noteText: "Still here",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_banned").set({
      authorId: BOB_UID,
      authorName: "Bob",
      storyType: "TEXT",
      caption: "Banned story",
      gradientId: "BLUE_VIOLET",
      discoverable: true,
      viewedByUids: [],
      createdAt: pastDate(400),
      updatedAt: pastDate(400),
    })
  );

  // Unblocked Alice can call another unblocked user (dev) in a valid conversation
  const aliceDevConv = `dm_${ALICE_UID}_${devUid}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(aliceDevConv).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, devUid],
      participantNames: { [ALICE_UID]: "Alice", [devUid]: "Arshi Queen" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_ok").set({
      conversationId: aliceDevConv,
      callerId: ALICE_UID,
      callerName: "Alice",
      participantUids: [ALICE_UID, devUid],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: pastDate(300),
      updatedAt: pastDate(300),
    })
  );
});

test("Participant can check non-existent DM via get before creating it; outsiders cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Alice and Bob can check non-existent DM before creating it
  const aliceSnap = await assertSucceeds(aliceDb.collection("conversations").doc(dmId).get());
  if (aliceSnap.exists) {
    throw new Error("Expected DM to not exist yet");
  }
  await assertSucceeds(bobDb.collection("conversations").doc(dmId).get());

  // Outsider Charlie gets PERMISSION_DENIED even when DM doesn't exist
  await assertFails(charlieDb.collection("conversations").doc(dmId).get());

  // Alice creates DM using serverTimestamp() just like Android ensureDirectConversation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Both participants can read DM and query messages immediately
  await assertSucceeds(aliceDb.collection("conversations").doc(dmId).get());
  await assertSucceeds(bobDb.collection("conversations").doc(dmId).get());
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(dmId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
});

test("Call session supports WebRTC signaling, ICE candidates, server duration, and CALL_LOG", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  const callId = "call_webrtc_1";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Alice starts call with RINGING
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      conversationId: dmId,
      callerId: ALICE_UID,
      callerName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Alice sets offerSdp and adds ICE candidate
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("candidates").doc("cand_a1").set({
      senderId: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 54321 typ host",
      createdAt: serverTs,
    })
  );

  // Outsider Charlie cannot read ICE candidates or forge answers
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("candidates").get()
  );
  await assertFails(
    charlieDb.collection("calls").doc(callId).update({
      status: "CONNECTED",
      connectedAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Bob answers call with connectedAt + answerSdp
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "CONNECTED",
      connectedAt: serverTs,
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      updatedAt: serverTs,
    })
  );

  // Bob ends call with endedAt and server-aligned durationSeconds
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "ENDED",
      endedAt: serverTs,
      durationSeconds: 42,
      updatedAt: serverTs,
    })
  );

  // CALL_LOG message created cleanly
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc(`calllog_${callId}`).set({
      conversationId: dmId,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "CALL_LOG",
      text: "Voice call · 00:42",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
});

test("User-to-user block enforces bidirectional messaging and call blocks while allowing profile URL reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const arrayUnion = aliceDb.app.firebase.firestore.FieldValue.arrayUnion;
  const arrayRemove = aliceDb.app.firebase.firestore.FieldValue.arrayRemove;
  const ts = pastDate(5000);

  const dmAliceBob = `dm_${ALICE_UID}_${BOB_UID}`;
  const dmAliceCharlie = `dm_${ALICE_UID}_${CHARLIE_UID}`;

  // Seed public profiles with profileHandle and profileUrl
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      profileHandle: "alice.url1",
      profileUrl: "https://m.me/alice.url1",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      profileHandle: "bob.url2",
      profileUrl: "https://m.me/bob.url2",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    charlieDb.collection("users_public").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      displayName: "Charlie",
      profileHandle: "charlie.url3",
      profileUrl: "https://m.me/charlie.url3",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Alice-Bob DM and an initial message + ringing call before blocking
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmAliceBob).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmAliceBob).collection("messages").doc("msg_before").set({
      conversationId: dmAliceBob,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Before block",
      reactions: {},
      unsent: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_before_block").set({
      conversationId: dmAliceBob,
      callerId: ALICE_UID,
      callerName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Self-blocking is rejected
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayUnion(ALICE_UID),
      updatedAt: serverTs,
    })
  );

  // Alice blocks Bob
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayUnion(BOB_UID),
      updatedAt: serverTs,
    })
  );

  // Bob CANNOT tamper with Alice's blockedUserIds to unblock himself
  await assertFails(
    bobDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayRemove(BOB_UID),
      updatedAt: serverTs,
    })
  );

  // Both Alice and Bob CAN still read each other's users_public docs (so copying ID URL still works)
  const bobReadAlice = await assertSucceeds(bobDb.collection("users_public").doc(ALICE_UID).get());
  const aliceReadBob = await assertSucceeds(aliceDb.collection("users_public").doc(BOB_UID).get());
  if (
    bobReadAlice.data()?.profileUrl !== "https://m.me/alice.url1" ||
    aliceReadBob.data()?.profileUrl !== "https://m.me/bob.url2"
  ) {
    throw new Error("Expected profileUrl to remain readable when blocked");
  }

  // Neither Alice nor Bob can create a new DM between them while blocked
  await assertFails(
    bobDb.collection("conversations").doc(`dm_${BOB_UID}_${ALICE_UID}_new`).set({
      conversationType: "DM",
      participantUids: [BOB_UID, ALICE_UID],
      participantNames: { [BOB_UID]: "Bob", [ALICE_UID]: "Alice" },
      participantPhotos: {},
      createdBy: BOB_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [BOB_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Neither Bob nor Alice can send messages or update DM preview while blocked
  await assertFails(
    bobDb.collection("conversations").doc(dmAliceBob).collection("messages").doc("msg_bob_blocked").set({
      conversationId: dmAliceBob,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hello?",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(dmAliceBob).collection("messages").doc("msg_alice_blocked").set({
      conversationId: dmAliceBob,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Msg while I blocked Bob",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(dmAliceBob).update({
      lastMessageText: "Hi",
      lastMessageSenderId: BOB_UID,
      lastMessageSenderName: "Bob",
      lastMessageAt: serverTs,
      readByUids: [BOB_UID],
      updatedAt: serverTs,
    })
  );

  // Neither can toggle reactions in the blocked DM
  await assertFails(
    bobDb.collection("conversations").doc(dmAliceBob).collection("messages").doc("msg_before").update({
      [`reactions.${BOB_UID}`]: "❤️",
      updatedAt: serverTs,
    })
  );

  // Neither Bob nor Alice can start a 1:1 call, answer an existing call, or add ICE candidates
  await assertFails(
    bobDb.collection("calls").doc("call_bob_blocked").set({
      conversationId: dmAliceBob,
      callerId: BOB_UID,
      callerName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_alice_blocked").set({
      conversationId: dmAliceBob,
      callerId: ALICE_UID,
      callerName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    bobDb.collection("calls").doc("call_before_block").update({
      status: "CONNECTED",
      connectedAt: serverTs,
      answerSdp: "v=0",
      updatedAt: serverTs,
    })
  );
  await assertFails(
    bobDb.collection("calls").doc("call_before_block").collection("candidates").doc("cand_blocked").set({
      senderId: BOB_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 54321 typ host",
      createdAt: serverTs,
    })
  );

  // Alice can still message and call unblocked Charlie
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmAliceCharlie).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, CHARLIE_UID],
      participantNames: { [ALICE_UID]: "Alice", [CHARLIE_UID]: "Charlie" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmAliceCharlie).collection("messages").doc("msg_charlie_ok").set({
      conversationId: dmAliceCharlie,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, CHARLIE_UID],
      messageType: "TEXT",
      text: "Hey Charlie",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Alice unblocks Bob -> messaging and calling between them work again
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayRemove(BOB_UID),
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmAliceBob).collection("messages").doc("msg_after_unblock").set({
      conversationId: dmAliceBob,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Unblocked!",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_after_unblock").set({
      conversationId: dmAliceBob,
      callerId: BOB_UID,
      callerName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "AUDIO",
      status: "RINGING",
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_after_unblock").update({
      status: "CONNECTED",
      connectedAt: serverTs,
      answerSdp: "v=0",
      updatedAt: serverTs,
    })
  );
});

test("Typing indicators enforce participant isolation, self-ownership, batch delete, and block checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const arrayUnion = aliceDb.app.firebase.firestore.FieldValue.arrayUnion;
  const arrayRemove = aliceDb.app.firebase.firestore.FieldValue.arrayRemove;
  const ts = pastDate(5000);
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can write her own typing indicator
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("typing").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );

  // Bob can query typing indicators filtered by participantUids
  const typingSnap = await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(dmId)
      .collection("typing")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  if (typingSnap.size !== 1 || typingSnap.docs[0].data().userId !== ALICE_UID) {
    throw new Error("Expected Bob to observe Alice's typing indicator");
  }

  // Bob cannot spoof Alice's typing doc, and outsider Charlie cannot list or write
  await assertFails(
    bobDb.collection("conversations").doc(dmId).collection("typing").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc(dmId).collection("typing").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(dmId).collection("typing").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      displayName: "Charlie",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );

  // Alice can delete her own typing doc (and batch delete even when non-existent succeeds)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("typing").doc(ALICE_UID).delete()
  );
  const batch = bobDb.batch();
  batch.set(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc("msg_with_typing_clear"),
    {
      conversationId: dmId,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hello!",
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    }
  );
  batch.update(bobDb.collection("conversations").doc(dmId), {
    lastMessageText: "Hello!",
    lastMessageSenderId: BOB_UID,
    lastMessageSenderName: "Bob",
    lastMessageAt: serverTs,
    readByUids: [BOB_UID],
    updatedAt: serverTs,
  });
  batch.delete(bobDb.collection("conversations").doc(dmId).collection("typing").doc(BOB_UID));
  await assertSucceeds(batch.commit());

  // Mutual block prevents typing writes in the DM
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayUnion(BOB_UID),
      updatedAt: serverTs,
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(dmId).collection("typing").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(dmId).collection("typing").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );

  // Unblock restores typing writes
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayRemove(BOB_UID),
      updatedAt: serverTs,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).collection("typing").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      composing: true,
      updatedAt: serverTs,
    })
  );
});

test("Voice messages validate audio payload, unsend cleanup, and block rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const serverTs = aliceDb.app.firebase.firestore.FieldValue.serverTimestamp();
  const deleteField = aliceDb.app.firebase.firestore.FieldValue.delete;
  const arrayUnion = aliceDb.app.firebase.firestore.FieldValue.arrayUnion;
  const ts = pastDate(5000);
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users_public").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      activeStatusVisible: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      conversationType: "DM",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      createdBy: ALICE_UID,
      themeId: "CLASSIC_BLUE",
      quickEmoji: "👍",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      readByUids: [ALICE_UID],
      mutedByUids: [],
      pinnedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // VOICE message without audioBase64 is rejected
  await assertFails(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("voice_missing").set({
      conversationId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "VOICE",
      text: "",
      audioDurationMs: 3200,
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Excessive duration (> 65000 ms) is rejected
  await assertFails(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("voice_too_long").set({
      conversationId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "VOICE",
      text: "",
      audioBase64: "AAAA",
      audioDurationMs: 90000,
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Valid VOICE message succeeds
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("voice_ok").set({
      conversationId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "VOICE",
      text: "",
      audioBase64: "GkXfo59ChoEBQveBAULygQRC84EIQoKEd2VibUKHgQRChYECGFOAZwH/////////FUmpZpkq17GDD0JATYCGQ2hyb21lV0GGQ2hyb21lFlSua7+uvdeBAXPFh9G+P4uBAXPFh9G+P4uBAQ==",
      audioDurationMs: 4200,
      audioWaveform: [20, 45, 72, 60, 35, 88],
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );

  // Sender can unsend their VOICE message while deleting audio payload
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("voice_ok").update({
      unsent: true,
      messageType: "UNSENT",
      text: "",
      imageBase64: deleteField(),
      audioBase64: deleteField(),
      audioDurationMs: deleteField(),
      audioWaveform: deleteField(),
      updatedAt: serverTs,
    })
  );

  // Blocked pair cannot send VOICE messages
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      blockedUserIds: arrayUnion(BOB_UID),
      updatedAt: serverTs,
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc("voice_blocked").set({
      conversationId: dmId,
      senderId: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "VOICE",
      text: "",
      audioBase64: "AAAA",
      audioDurationMs: 1200,
      audioWaveform: [20, 40],
      reactions: {},
      unsent: false,
      createdAt: serverTs,
      updatedAt: serverTs,
    })
  );
});

test("Developer ID can enforce and update app_config/version_control; non-developers cannot", async () => {
  const devUid = "dev_arshi_version_uid";
  const devDb = testEnv.authenticatedContext(devUid, {
    email: "arshixqueen@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const serverTs = devDb.app.firebase.firestore.FieldValue.serverTimestamp();

  // Unauthenticated reads and list queries are denied
  await assertFails(unauthDb.collection("app_config").doc("version_control").get());
  await assertFails(aliceDb.collection("app_config").get());

  // Signed-in regular user can get version_control even before it exists
  const initialSnap = await assertSucceeds(
    aliceDb.collection("app_config").doc("version_control").get()
  );
  if (initialSnap.exists) {
    throw new Error("Expected version_control doc to not exist initially");
  }

  // Regular user cannot write or delete version_control
  await assertFails(
    aliceDb.collection("app_config").doc("version_control").set({
      minSupportedVersionCode: 2,
      blockedVersionCodes: [1],
      updatedBy: ALICE_UID,
      updatedAt: serverTs,
    })
  );

  // Non-https updateUrl is rejected even for Developer ID
  await assertFails(
    devDb.collection("app_config").doc("version_control").set({
      minSupportedVersionCode: 2,
      blockedVersionCodes: [1],
      updateUrl: "http://insecure.example/app.apk",
      updatedBy: devUid,
      updatedAt: serverTs,
    })
  );

  // Verified Developer ID can publish an update notice with releaseNotes
  await assertSucceeds(
    devDb.collection("app_config").doc("version_control").set({
      minSupportedVersionCode: 1,
      blockedVersionCodes: [],
      latestVersionCode: 2,
      latestVersionName: "2.0",
      releaseNotes: "Voice messages and instant updates!",
      updateUrl: "https://example.com/messenger-v2.apk",
      updatedBy: devUid,
      updatedAt: serverTs,
    })
  );

  // Verified Developer ID can set version_control to ban version code 1
  await assertSucceeds(
    devDb.collection("app_config").doc("version_control").set({
      minSupportedVersionCode: 2,
      blockedVersionCodes: [1],
      latestVersionCode: 2,
      latestVersionName: "2.0",
      releaseNotes: "Mandatory security update.",
      blockReason: "Version 1 is discontinued. Please install the latest build.",
      updateUrl: "https://example.com/messenger-v2.apk",
      updatedBy: devUid,
      updatedAt: serverTs,
    })
  );

  // Signed-in regular user can read the active version policy, but cannot read other app_config IDs or delete it
  const activeSnap = await assertSucceeds(
    aliceDb.collection("app_config").doc("version_control").get()
  );
  if (
    activeSnap.data()?.minSupportedVersionCode !== 2 ||
    activeSnap.data()?.blockedVersionCodes?.[0] !== 1 ||
    activeSnap.data()?.latestVersionCode !== 2
  ) {
    throw new Error("Expected Alice to read updated version_control policy");
  }
  await assertFails(aliceDb.collection("app_config").doc("other_doc").get());
  await assertFails(devDb.collection("app_config").doc("version_control").delete());

  // Developer ID can update policy back to allow version 1 again
  await assertSucceeds(
    devDb.collection("app_config").doc("version_control").set({
      minSupportedVersionCode: 1,
      blockedVersionCodes: [],
      updatedBy: devUid,
      updatedAt: serverTs,
    })
  );
});



