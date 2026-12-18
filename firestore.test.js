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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("uid_directory").doc("BLUE-A1B2C3").get());
  await assertFails(unauthDb.collection("statuses").where("visibleToUids", "array-contains", ALICE_UID).get());
});

test("User profile isolation, UID creation, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      biueUid: "BLUE-A1B2C3",
      displayName: "Alice",
      bio: "Blue skies",
      avatarPreset: "cobalt",
      avatarPrivacy: "EVERYONE",
      tokenBalance: 0,
      banned: false,
      awayModeEnabled: false,
      awayMessage: "",
      ringtoneId: "cosmic_pulse",
      highQuality3D: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Alice cannot set banned=true or inject ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      banned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("UID directory allows point lookup by BLUE-XXXXXX but blocks full listing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("uid_directory").doc("BLUE-A1B2C3").set({
      biueUid: "BLUE-A1B2C3",
      ownerUserId: ALICE_UID,
      displayName: "Alice",
      avatarPreset: "cobalt",
      avatarPrivacy: "CONTACTS",
      banned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can point-fetch by exact UID
  await assertSucceeds(bobDb.collection("uid_directory").doc("BLUE-A1B2C3").get());
  // Bob cannot scrape the entire directory
  await assertFails(bobDb.collection("uid_directory").get());
});

test("Conversations enforce membership, 500-member cap, and message permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      convType: "group",
      title: "Sapphire Builders",
      description: "Core team",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      adminsOnlyPost: false,
      lastMessagePreview: "Group created",
      lastMessageSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query works for Bob, fails for unfiltered query
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("conversations").get());

  // Charlie is not a member
  await assertFails(charlieDb.collection("conversations").doc("conv_1").get());

  // Reject > 500 members in a group
  const tooMany = Array.from({ length: 501 }, (_, i) => `user_${i}`);
  tooMany[0] = ALICE_UID;
  await assertFails(
    aliceDb.collection("conversations").doc("conv_1").update({
      memberUids: tooMany,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Send message inside conversation
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      senderBiueUid: "BLUE-B2C3D4",
      senderName: "Bob",
      msgType: "text",
      body: "Hello in 3D!",
      voiceDurationSec: 0,
      reactionEmoji: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot read message directly, list unfiltered, or query Bob's messages
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
});

test("User subcollections (contacts, tokens, devices, auto_reply_rules, blocks) enforce owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUserId: BOB_UID,
      contactBiueUid: "BLUE-B2C3D4",
      displayName: "Bob",
      customAlias: "Bobby",
      avatarPreset: "cyan",
      chatLocked: true,
      chatPin: "1234",
      wallpaperId: "nebula",
      muted: false,
      blocked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("token_link_progress").doc("current").set({
      link1Done: true,
      link2Done: false,
      link3Done: false,
      devBypassUsed: false,
      claimCount: 0,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("token_transactions").doc("tx_1").set({
      txType: "REWARD_CLAIM",
      amount: 500000,
      description: "Completed 3 reward links",
      createdAt: now,
    })
  );

  // Bob cannot access Alice's contacts or token wallet
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("token_link_progress").doc("current").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("token_transactions").get());
});

test("Statuses enforce audience visibility (ALL_FRIENDS / SELECTED_FRIENDS)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const expires = new Date(Date.now() + 86400000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      authorId: ALICE_UID,
      authorBiueUid: "BLUE-A1B2C3",
      authorName: "Alice",
      caption: "VIP only story",
      accentTheme: "sapphire",
      audienceMode: "SELECTED_FRIENDS",
      visibleToUids: [ALICE_UID, BOB_UID],
      viewCount: 0,
      expiresAt: expires,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("statuses").where("visibleToUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("statuses").doc("st_1").get());
});

test("Channels allow public discovery and owner-only posts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_1").set({
      title: "Biue Official",
      description: "Updates and 3D drops",
      handle: "@biue-official",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      memberCount: 1,
      publicChannel: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("channels").where("publicChannel", "==", true).get());
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_1").collection("posts").doc("p_1").set({
      channelId: "ch_1",
      authorId: ALICE_UID,
      authorName: "Alice",
      body: "Welcome to Biue Channels!",
      publicChannel: true,
      memberUids: [ALICE_UID],
      createdAt: now,
    })
  );
  // Non-owner Bob cannot post to Alice's channel
  await assertFails(
    bobDb.collection("channels").doc("ch_1").collection("posts").doc("p_2").set({
      channelId: "ch_1",
      authorId: BOB_UID,
      authorName: "Bob",
      body: "Unauthorized broadcast",
      publicChannel: true,
      memberUids: [ALICE_UID],
      createdAt: now,
    })
  );
});
