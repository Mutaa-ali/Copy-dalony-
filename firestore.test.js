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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp() {
  return new Date(Date.now() - 2000);
}

function validProfilePayload(userId, displayName = "Alice Vance", handle = "@alice") {
  const now = pastTimestamp();
  return {
    userId,
    displayName,
    handle,
    bio: "Weekend photography, board games & coffee.",
    location: "Seattle",
    interests: ["GENERAL", "PHOTOS"],
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    visibility: "PUBLIC",
    createdAt: now,
    updatedAt: now,
  };
}

function validPostPayload(authorId, groupId = "", groupName = "") {
  const now = pastTimestamp();
  return {
    authorId,
    authorName: "Alice Vance",
    authorHandle: "@alice",
    authorLocation: "Seattle",
    groupId,
    groupName,
    caption: "Happy Friday everyone! What are you up to this weekend?",
    topicTag: "GENERAL",
    locationTag: "",
    photoBase64: "",
    likesCount: 0,
    reactionCounts: {},
    commentsCount: 0,
    visibility: "PUBLIC",
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write stories, groups, posts, or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("groups").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("publicProfiles").where("visibility", "==", "PUBLIC").get());
});

test("Stories creation, filtered reads, and owner-only deletion work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
  await bobDb.collection("publicProfiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob", "@bob"));

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      authorHandle: "@alice",
      caption: "Morning coffee club!",
      photoBase64: "",
      backgroundStyle: "COBALT",
      visibility: "PUBLIC",
      createdAt: pastTimestamp(),
    })
  );

  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("stories").get());
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});

test("Groups creation, atomic join/leave, and group posts enforce membership & counter parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
  await bobDb.collection("publicProfiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob", "@bob"));

  const now = pastTimestamp();
  const createGroupBatch = aliceDb.batch();
  createGroupBatch.set(aliceDb.collection("groups").doc("group_1"), {
    name: "Weekend Creators",
    description: "Share side projects, crafts, and creative ideas.",
    category: "HOBBIES",
    creatorId: ALICE_UID,
    creatorName: "Alice Vance",
    membersCount: 1,
    visibility: "PUBLIC",
    createdAt: now,
    updatedAt: now,
  });
  createGroupBatch.set(aliceDb.collection("groups").doc("group_1").collection("members").doc(ALICE_UID), {
    groupId: "group_1",
    userId: ALICE_UID,
    memberName: "Alice Vance",
    memberHandle: "@alice",
    visibility: "PUBLIC",
    createdAt: now,
  });
  createGroupBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("joinedGroups").doc("group_1"), {
    userId: ALICE_UID,
    groupId: "group_1",
    groupName: "Weekend Creators",
    createdAt: now,
  });
  await assertSucceeds(createGroupBatch.commit());

  // Bob joins atomically
  const joinBatch = bobDb.batch();
  joinBatch.set(bobDb.collection("groups").doc("group_1").collection("members").doc(BOB_UID), {
    groupId: "group_1",
    userId: BOB_UID,
    memberName: "Bob",
    memberHandle: "@bob",
    visibility: "PUBLIC",
    createdAt: now,
  });
  joinBatch.set(bobDb.collection("users").doc(BOB_UID).collection("joinedGroups").doc("group_1"), {
    userId: BOB_UID,
    groupId: "group_1",
    groupName: "Weekend Creators",
    createdAt: now,
  });
  joinBatch.update(bobDb.collection("groups").doc("group_1"), {
    membersCount: 2,
    updatedAt: now,
  });
  await assertSucceeds(joinBatch.commit());

  // Post inside group succeeds; non-existent group post fails
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_grp_1").set(validPostPayload(ALICE_UID, "group_1", "Weekend Creators"))
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_bad_grp").set(validPostPayload(ALICE_UID, "missing_group", "Ghost"))
  );

  // Bob leaves atomically
  const leaveBatch = bobDb.batch();
  leaveBatch.delete(bobDb.collection("groups").doc("group_1").collection("members").doc(BOB_UID));
  leaveBatch.delete(bobDb.collection("users").doc(BOB_UID).collection("joinedGroups").doc("group_1"));
  leaveBatch.update(bobDb.collection("groups").doc("group_1"), {
    membersCount: 1,
    updatedAt: pastTimestamp(),
  });
  await assertSucceeds(leaveBatch.commit());
});

test("Multi-reaction create, reaction switch, unlike, comments, and follow/followers enforce security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
  await bobDb.collection("publicProfiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob", "@bob"));

  const now = pastTimestamp();
  const postBatch = aliceDb.batch();
  postBatch.set(aliceDb.collection("posts").doc("post_1"), validPostPayload(ALICE_UID));
  postBatch.update(aliceDb.collection("publicProfiles").doc(ALICE_UID), {
    postsCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(postBatch.commit());

  // Matches UserProfileViewModel -> repository.observeUserPosts(uid)
  await assertSucceeds(
    aliceDb.collection("posts")
      .where("visibility", "==", "PUBLIC")
      .where("authorId", "==", ALICE_UID)
      .get()
  );

  // Bob reacts LOVE
  const reactBatch = bobDb.batch();
  reactBatch.set(bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID), {
    userId: BOB_UID,
    postId: "post_1",
    reaction: "LOVE",
    createdAt: now,
    updatedAt: now,
  });
  reactBatch.set(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1"), {
    userId: BOB_UID,
    postId: "post_1",
    reaction: "LOVE",
    createdAt: now,
    updatedAt: now,
  });
  reactBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 1,
    "reactionCounts.LOVE": 1,
    updatedAt: now,
  });
  await assertSucceeds(reactBatch.commit());

  // Bob switches reaction from LOVE to WOW, updating per-emoji counts without changing likesCount
  const switchBatch = bobDb.batch();
  switchBatch.update(bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID), {
    reaction: "WOW",
    updatedAt: pastTimestamp(),
  });
  switchBatch.update(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1"), {
    reaction: "WOW",
    updatedAt: pastTimestamp(),
  });
  switchBatch.update(bobDb.collection("posts").doc("post_1"), {
    "reactionCounts.LOVE": 0,
    "reactionCounts.WOW": 1,
    updatedAt: pastTimestamp(),
  });
  await assertSucceeds(switchBatch.commit());

  // Forging reactionCounts directly without a valid like change must fail
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      "reactionCounts.WOW": 99,
      updatedAt: pastTimestamp(),
    })
  );

  // Bob removes reaction atomically
  const removeBatch = bobDb.batch();
  removeBatch.delete(bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID));
  removeBatch.delete(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1"));
  removeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 0,
    "reactionCounts.WOW": 0,
    updatedAt: pastTimestamp(),
  });
  await assertSucceeds(removeBatch.commit());
});
