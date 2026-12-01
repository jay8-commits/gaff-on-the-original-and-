const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_01";
const BOB_UID = "bob_user_02";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice",
    eqPresetName: "Studio Boost",
    bandGainsMb: [300, 150, 0, 200, 400],
    loudnessBoostMb: 600,
    bassBoostStrength: 450,
    spatializerStrength: 350,
    crossfadeSeconds: 5,
    aiEnhanceReason: "Enhanced sub-bass warmth and vocal sparkle",
    activeMood: "Midnight Chill",
    lastTrackId: "track_1",
    lastTrackTitle: "Neon Rain",
    lastTrackArtist: "Aura Collective",
    lastPositionMs: 12000,
    offlineOnlyMode: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTrack(uid, ts) {
  return {
    userId: uid,
    title: "Midnight Skyline",
    artist: "Synthwave Pulse",
    album: "Nocturne",
    streamUrl: "https://example.com/audio.mp3",
    artworkUrl: "https://example.com/art.jpg",
    durationMs: 215000,
    genre: "Electronic",
    moodTag: "Midnight Chill",
    favorite: true,
    sourceType: "ONLINE",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPlaylist(uid, ts) {
  return {
    userId: uid,
    name: "Late Night Drive",
    description: "AI curated atmospheric electronic mix",
    mood: "Midnight Chill",
    aiGenerated: true,
    coverKey: "midnight",
    trackIds: ["track_1", "track_2"],
    recommendedEqPreset: "Bass Boost",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validEqPreset(uid, ts) {
  return {
    userId: uid,
    name: "Club Loudness",
    description: "Deep sub-bass + crisp high shelf",
    bandGainsMb: [500, 250, 0, 300, 450],
    loudnessBoostMb: 900,
    bassBoostStrength: 700,
    spatializerStrength: 500,
    aiTuned: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("eq_presets").get());
});

test("Owner: create, update, and list profile, tracks, playlists, and EQ presets succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Profile create + partial update
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      loudnessBoostMb: 1200,
      crossfadeSeconds: 8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Track create + list + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_1").set(validTrack(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_1").update({
      favorite: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Playlist create + list + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set(validPlaylist(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").update({
      trackIds: ["track_1", "track_2", "track_3"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // EQ Preset create + list + delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("eq_presets").doc("eq_1").set(validEqPreset(ALICE_UID, ts))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("eq_presets").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("eq_presets").doc("eq_1").delete()
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("tracks").doc("t1").set(validTrack(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("playlists").doc("p1").set(validPlaylist(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ loudnessBoostMb: 100, updatedAt: ts }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("p1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("p1").delete());
});

test("Security bounds: reject ghost fields, @DocumentId 'id', out-of-range boost, future timestamps, and immutable field mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("t_ghost").set({
      ...validTrack(ALICE_UID, ts),
      isAdmin: true,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("t_with_id").set({
      ...validTrack(ALICE_UID, ts),
      id: "t_with_id",
    })
  );

  // Reject out-of-bounds loudnessBoostMb (> 1500)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      loudnessBoostMb: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_future").set(
      validPlaylist(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
});
