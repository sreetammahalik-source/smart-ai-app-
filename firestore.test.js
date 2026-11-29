const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  orderBy,
  serverTimestamp,
  Timestamp,
} = require("firebase/firestore");

const PROJECT_ID = "gen-lang-client-0297971995";
const DATABASE_ID = "ai-studio-android-smartai-f36cf6c8-bc76-47b8-889b-86249f44a422";

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

function dbFor(uid) {
  const ctx = uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext();
  return ctx.firestore(DATABASE_ID);
}

test("denies unauthenticated access to conversations and messages", async () => {
  const unauthDb = dbFor(null);
  await assertFails(getDocs(collection(unauthDb, "users/alice/conversations")));
  await assertFails(
    setDoc(doc(unauthDb, "users/alice/conversations/conv1"), {
      userId: "alice",
      title: "Unauthorized",
      toolId: "coding",
      demoSeeded: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(unauthDb, "users/alice/conversations/conv1/messages/msg1")));
});

test("enforces strict per-user isolation across reads, writes, renames, and deletes", async () => {
  const aliceDb = dbFor("alice");
  const bobDb = dbFor("bob");

  await assertSucceeds(
    setDoc(doc(aliceDb, "users/alice/conversations/conv1"), {
      userId: "alice",
      title: "Kotlin Coroutines Help",
      toolId: "coding",
      demoSeeded: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    setDoc(doc(aliceDb, "users/alice/conversations/conv1/messages/msg1"), {
      userId: "alice",
      conversationId: "conv1",
      role: "USER",
      text: "Explain StateFlow cleanly",
      timestampLabel: "10:00 AM",
      toolId: "coding",
      attachedImageType: null,
      attachedImageValue: null,
      attachedImageLabel: null,
      errorReply: false,
      retryPrompt: null,
      simulatedReply: false,
      sequenceIndex: 0,
      createdAt: serverTimestamp(),
    })
  );

  // Bob cannot read, list, write, rename, or delete Alice's conversation or messages
  await assertFails(getDoc(doc(bobDb, "users/alice/conversations/conv1")));
  await assertFails(getDocs(collection(bobDb, "users/alice/conversations")));
  await assertFails(
    updateDoc(doc(bobDb, "users/alice/conversations/conv1"), {
      title: "Hijacked",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(bobDb, "users/alice/conversations/conv1")));
  await assertFails(getDoc(doc(bobDb, "users/alice/conversations/conv1/messages/msg1")));
  await assertFails(
    setDoc(doc(bobDb, "users/alice/conversations/conv1/messages/msg2"), {
      userId: "bob",
      conversationId: "conv1",
      role: "USER",
      text: "Injected message",
      timestampLabel: "10:01 AM",
      toolId: null,
      attachedImageType: null,
      attachedImageValue: null,
      attachedImageLabel: null,
      errorReply: false,
      retryPrompt: null,
      simulatedReply: false,
      sequenceIndex: 1,
      createdAt: serverTimestamp(),
    })
  );
});

test("allows owner to create, list, rename, add messages, and delete their own conversations", async () => {
  const aliceDb = dbFor("alice");
  const convRef = doc(aliceDb, "users/alice/conversations/conv_kotlin");

  await assertSucceeds(
    setDoc(convRef, {
      userId: "alice",
      title: "Coding Session",
      toolId: "coding",
      demoSeeded: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    updateDoc(convRef, {
      title: "Kotlin Binary Search Notes",
      updatedAt: serverTimestamp(),
    })
  );

  const snap = await assertSucceeds(getDoc(convRef));
  assert.equal(snap.data().title, "Kotlin Binary Search Notes");

  await assertSucceeds(
    setDoc(doc(aliceDb, "users/alice/conversations/conv_kotlin/messages/m1"), {
      userId: "alice",
      conversationId: "conv_kotlin",
      role: "ASSISTANT",
      text: "Here is your binary search helper.",
      timestampLabel: "10:05 AM",
      toolId: "coding",
      attachedImageType: null,
      attachedImageValue: null,
      attachedImageLabel: null,
      errorReply: false,
      retryPrompt: null,
      simulatedReply: true,
      sequenceIndex: 0,
      createdAt: serverTimestamp(),
    })
  );

  const orderedMsgs = await assertSucceeds(
    getDocs(
      query(
        collection(aliceDb, "users/alice/conversations/conv_kotlin/messages"),
        orderBy("sequenceIndex", "asc")
      )
    )
  );
  assert.equal(orderedMsgs.size, 1);

  await assertSucceeds(
    deleteDoc(doc(aliceDb, "users/alice/conversations/conv_kotlin/messages/m1"))
  );
  await assertSucceeds(deleteDoc(convRef));
});

test("rejects tampered timestamps, ghost fields, immutable overrides, and invalid roles", async () => {
  const aliceDb = dbFor("alice");
  const convRef = doc(aliceDb, "users/alice/conversations/conv_valid");

  // Ghost field rejected
  await assertFails(
    setDoc(convRef, {
      userId: "alice",
      title: "Valid Title",
      toolId: null,
      demoSeeded: false,
      extraAdminFlag: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Future timestamp rejected
  await assertFails(
    setDoc(convRef, {
      userId: "alice",
      title: "Future Chat",
      toolId: null,
      demoSeeded: false,
      createdAt: Timestamp.fromMillis(Date.now() + 60 * 60 * 1000),
      updatedAt: serverTimestamp(),
    })
  );

  // Create valid conversation first
  await assertSucceeds(
    setDoc(convRef, {
      userId: "alice",
      title: "Valid Chat",
      toolId: "study",
      demoSeeded: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Cannot mutate userId or createdAt
  await assertFails(
    updateDoc(convRef, {
      userId: "bob",
      updatedAt: serverTimestamp(),
    })
  );

  // Cannot create message with invalid role
  await assertFails(
    setDoc(doc(aliceDb, "users/alice/conversations/conv_valid/messages/bad"), {
      userId: "alice",
      conversationId: "conv_valid",
      role: "SYSTEM",
      text: "Invalid role",
      timestampLabel: "10:10 AM",
      toolId: null,
      attachedImageType: null,
      attachedImageValue: null,
      attachedImageLabel: null,
      errorReply: false,
      retryPrompt: null,
      simulatedReply: true,
      sequenceIndex: 0,
      createdAt: serverTimestamp(),
    })
  );
});
