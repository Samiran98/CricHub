const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_scorer_1";
const BOB_UID = "bob_spectator_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRulesMap() {
  return {
    wideRuns: 1,
    noBallRuns: 1,
    rebowlWide: true,
    rebowlNoBall: true,
    freeHitOnNoBall: true,
    lastManBatting: false,
    powerplayOvers: 2,
    declareAllowed: true,
  };
}

function validMatchPayload(uid, visibility = "PUBLIC", status = "LIVE") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Rampur Sunday Knockout",
    matchType: "QUICK",
    ballType: "TENNIS_HARD",
    overs: 8,
    playersPerTeam: 11,
    venue: "Rampur High Ground",
    teamAName: "Rampur Royals",
    teamBName: "Shibpur Strikers",
    status,
    visibility,
    battingTeamName: "Rampur Royals",
    inningsSummary: "0/0 (0.0 ov)",
    targetRuns: 0,
    currentStriker: "Arjun Das",
    currentNonStriker: "Rohan Sen",
    currentBowler: "Vikram Roy",
    recentBalls: [],
    rules: validRulesMap(),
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("matches").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("tournaments").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("matches").doc("m_1").set(validMatchPayload(ALICE_UID))
  );
});

test("User profile strictly enforces owner access and rejects ghost fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Samiran",
      region: "Kolkata",
      preferredLanguage: "bn",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Shadow update / ghost field rejected
  await assertFails(
    alice.collection("users").doc("ghost_id").set({
      userId: ALICE_UID,
      displayName: "Samiran",
      region: "Kolkata",
      preferredLanguage: "en",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Match creation, scoring updates, spectator PUBLIC reads, and PRIVATE isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create public match and private match
  await assertSucceeds(
    alice.collection("matches").doc("match_pub").set(validMatchPayload(ALICE_UID, "PUBLIC", "LIVE"))
  );
  await assertSucceeds(
    alice.collection("matches").doc("match_priv").set(validMatchPayload(ALICE_UID, "PRIVATE", "LIVE"))
  );

  // Bob can query PUBLIC matches and read match_pub, but NOT match_priv or unfiltered list
  await assertSucceeds(bob.collection("matches").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(bob.collection("matches").doc("match_pub").get());
  await assertFails(bob.collection("matches").doc("match_priv").get());
  await assertFails(bob.collection("matches").get());

  // Bob cannot update Alice's match
  await assertFails(
    bob.collection("matches").doc("match_pub").update({
      inningsSummary: "999/0 (1.0 ov)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can update live score and complete match
  await assertSucceeds(
    alice.collection("matches").doc("match_pub").update({
      inningsSummary: "78/2 (6.0 ov)",
      recentBalls: ["4", "1", "6"],
      status: "COMPLETED",
      resultText: "Rampur Royals won by 14 runs",
      playerOfMatch: "Arjun Das",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: score cannot be changed after COMPLETED
  await assertFails(
    alice.collection("matches").doc("match_pub").update({
      inningsSummary: "85/2 (6.0 ov)",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Organizer can override Player of the Match after COMPLETED
  await assertSucceeds(
    alice.collection("matches").doc("match_pub").update({
      playerOfMatch: "Vikram Roy",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Deliveries subcollection enforces parent ownership on write and public spectator read", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("matches").doc("m_deliv").set(validMatchPayload(ALICE_UID, "PUBLIC", "LIVE"))
  );

  await assertSucceeds(
    alice.collection("matches").doc("m_deliv").collection("deliveries").doc("d_1").set({
      userId: ALICE_UID,
      visibility: "PUBLIC",
      inningsNumber: 1,
      sequence: 1,
      overNumber: 0,
      ballInOver: 1,
      batterName: "Arjun Das",
      nonStrikerName: "Rohan Sen",
      bowlerName: "Vikram Roy",
      runsOffBat: 4,
      extraType: "NONE",
      extraRuns: 0,
      legalDelivery: true,
      boundaryFour: true,
      boundarySix: false,
      commentary: "Vikram Roy to Arjun Das, FOUR! Cracked through covers.",
      undone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spectator Bob can read PUBLIC deliveries
  await assertSucceeds(
    bob.collection("matches").doc("m_deliv").collection("deliveries").where("visibility", "==", "PUBLIC").get()
  );

  // Spectator Bob cannot inject a delivery into Alice's match
  await assertFails(
    bob.collection("matches").doc("m_deliv").collection("deliveries").doc("d_bad").set({
      userId: BOB_UID,
      visibility: "PUBLIC",
      inningsNumber: 1,
      sequence: 2,
      overNumber: 0,
      ballInOver: 2,
      batterName: "Arjun Das",
      nonStrikerName: "Rohan Sen",
      bowlerName: "Vikram Roy",
      runsOffBat: 6,
      extraType: "NONE",
      extraRuns: 0,
      legalDelivery: true,
      boundaryFour: false,
      boundarySix: true,
      commentary: "Spoofed six",
      undone: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Tournaments and Teams enforce owner/visibility rules and reject future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("tournaments").doc("t_1").set({
      userId: ALICE_UID,
      name: "Bengal Premier Tennis Cup",
      format: "KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 10,
      cityRegion: "Howrah",
      startDateLabel: "15 Dec 2026",
      entryFeeInr: 1500,
      prizePoolInr: 25000,
      status: "REGISTRATION_OPEN",
      visibility: "PUBLIC",
      teamCount: 4,
      teamNames: ["Rampur Royals", "Howrah Tigers", "Bally Blasters", "Liluah Lions"],
      rulesSummary: "10 overs knockout, 1 run wide/no-ball with rebowl.",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("tournaments").where("visibility", "==", "PUBLIC").get());
  await assertFails(bob.collection("tournaments").doc("t_1").update({ entryFeeInr: 0, updatedAt: now }));

  // Teams strictly owner-only
  await assertSucceeds(
    alice.collection("teams").doc("team_1").set({
      userId: ALICE_UID,
      name: "Rampur Royals",
      shortName: "RR",
      city: "Rampur",
      captainName: "Arjun Das",
      playerCount: 3,
      playerNames: ["Arjun Das", "Rohan Sen", "Subham Pal"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("teams").where("userId", "==", ALICE_UID).get());
  await assertFails(bob.collection("teams").where("userId", "==", ALICE_UID).get());

  // Future timestamp rejected
  const future = new Date(Date.now() + 60000);
  await assertFails(
    alice.collection("teams").doc("team_future").set({
      userId: ALICE_UID,
      name: "Future XI",
      shortName: "FXI",
      city: "Kolkata",
      captainName: "A",
      playerCount: 1,
      playerNames: ["A"],
      createdAt: future,
      updatedAt: future,
    })
  );
});

test("Tournament DRAFT privacy, COMPLETED award updates, participation requests, and private organizer ledger", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // DRAFT tournament cannot be PUBLIC
  await assertFails(
    alice.collection("tournaments").doc("t_draft_pub").set({
      userId: ALICE_UID,
      name: "Draft Cup",
      format: "CUSTOM",
      ballType: "TENNIS_HARD",
      oversPerMatch: 10,
      cityRegion: "Tamluk",
      startDateLabel: "20 Dec 2026",
      entryFeeInr: 1000,
      prizePoolInr: 15000,
      status: "DRAFT",
      visibility: "PUBLIC",
      teamCount: 0,
      teamNames: [],
      rulesSummary: "Draft rules",
      createdAt: now,
      updatedAt: now,
    })
  );

  // DRAFT + PRIVATE succeeds and is hidden from Bob
  await assertSucceeds(
    alice.collection("tournaments").doc("t_draft_priv").set({
      userId: ALICE_UID,
      name: "Draft Cup",
      format: "CUSTOM",
      ballType: "TENNIS_HARD",
      oversPerMatch: 10,
      cityRegion: "Tamluk",
      startDateLabel: "20 Dec 2026",
      entryFeeInr: 1000,
      prizePoolInr: 15000,
      status: "DRAFT",
      visibility: "PRIVATE",
      teamCount: 0,
      teamNames: [],
      rulesSummary: "Draft rules",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("tournaments").doc("t_draft_priv").get());

  // Public tournament with extended fields
  await assertSucceeds(
    alice.collection("tournaments").doc("t_open").set({
      userId: ALICE_UID,
      name: "Tamluk Premier League",
      format: "KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 12,
      cityRegion: "Tamluk, Purba Medinipur",
      venue: "Tamluk Sporting Ground",
      startDateLabel: "10 Dec 2026",
      endDateLabel: "12 Dec 2026",
      category: "VILLAGE",
      entryFeeInr: 2500,
      prizePoolInr: 50000,
      maxTeams: 16,
      playersPerTeam: 11,
      registrationOpen: true,
      fixturesPublished: false,
      status: "REGISTRATION_OPEN",
      visibility: "PUBLIC",
      teamCount: 3,
      teamNames: ["Belur Warriors", "Royal Strikers", "Young Tigers"],
      rulesSummary: "12 overs knockout",
      publicConfigJson: "{\"maxTeams\":16}",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private ledger is strictly organizer-only
  await assertSucceeds(
    alice.collection("tournaments").doc("t_open").collection("organizerPrivate").doc("ledger").set({
      userId: ALICE_UID,
      ledgerJson: "{\"transactions\":[]}",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("tournaments").doc("t_open").collection("organizerPrivate").doc("ledger").get());
  await assertFails(
    bob.collection("tournaments").doc("t_open").collection("organizerPrivate").doc("ledger").set({
      userId: BOB_UID,
      ledgerJson: "{}",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob submits participation request
  await assertSucceeds(
    bob.collection("tournaments").doc("t_open").collection("requests").doc("req_1").set({
      userId: BOB_UID,
      tournamentId: "t_open",
      teamName: "Haldia Hurricanes",
      captainName: "Bob Captain",
      captainMobile: "9876543210",
      playerCount: 11,
      note: "Ready to pay advance",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot self-approve his own request; Alice (organizer) can confirm
  await assertFails(
    bob.collection("tournaments").doc("t_open").collection("requests").doc("req_1").update({
      status: "CONFIRMED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    alice.collection("tournaments").doc("t_open").collection("requests").doc("req_1").update({
      status: "CONFIRMED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Completed tournament allows finalizing awards via publicConfigJson/bannerUrl while locking teamFee mutations
  await assertSucceeds(
    alice.collection("tournaments").doc("t_open").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("tournaments").doc("t_open").update({
      entryFeeInr: 9999,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    alice.collection("tournaments").doc("t_open").update({
      status: "COMPLETED",
      publicConfigJson: "{\"awards\":{\"championTeam\":\"Belur Warriors\"}}",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("User notifications, FCM tokens, and notification settings enforce strict owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a notification, FCM token, and notification settings doc
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      category: "TOURNAMENTS",
      eventType: "TOURNAMENT_NEARBY_PUBLISHED",
      titleKey: "notif_title_tournament_nearby",
      titleArgsJson: "[\"Tamluk Cup\"]",
      fallbackTitle: "Nearby tournament published",
      bodyKey: "notif_body_tournament_nearby",
      bodyArgsJson: "[\"Tamluk Cup\"]",
      fallbackBody: "Tamluk Cup is open for registration nearby.",
      entityType: "TOURNAMENT",
      entityId: "t_open",
      destinationType: "PUBLIC_TOURNAMENT",
      destinationId: "t_open",
      priority: "HIGH",
      dedupKey: "nearby_tournament:t_open",
      requiresOrganizerAccess: false,
      createdAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can mark her own notification read
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      readAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read, write, or spoof Alice's notifications
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_spoof").set({
      userId: BOB_UID,
      category: "MATCHES",
      eventType: "MATCH_STARTED",
      entityType: "MATCH",
      entityId: "m_1",
      destinationType: "MATCH_SPECTATOR",
      destinationId: "m_1",
      dedupKey: "spoof",
      createdAtMillis: Date.now() - 1000,
    })
  );

  // FCM tokens: Alice can write/delete hers, Bob cannot read or write
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_hash_1").set({
      userId: ALICE_UID,
      token: "fcm_sample_token_value",
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_hash_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_hash_1").delete());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_hash_1").delete()
  );

  // Notification settings: Alice can write/read; invalid distance is rejected; Bob is blocked
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("notificationSettings").doc("preferences").set({
      userId: ALICE_UID,
      nearbyTournamentsEnabled: true,
      nearbyDistanceKm: 999,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notificationSettings").doc("preferences").set({
      userId: ALICE_UID,
      nearbyTournamentsEnabled: true,
      nearbyDistanceKm: 25,
      matchRemindersEnabled: true,
      liveMatchAndResultEnabled: true,
      teamActivityEnabled: true,
      tournamentManagementEnabled: true,
      personalAchievementsEnabled: true,
      systemUpdatesEnabled: true,
      pushNearbyTournaments: true,
      pushMatchReminders: true,
      pushLiveMatchAndResults: true,
      pushTeamActivity: true,
      pushTournamentManagement: true,
      pushPersonalAchievements: true,
      pushSystemUpdates: true,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("notificationSettings").doc("preferences").get());
});

test("Tournament posters and poster quotas enforce organizer-only writes and approval visibility", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("tournaments").doc("t_poster").set({
      userId: ALICE_UID,
      name: "Howrah Floodlight Cup",
      format: "KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 10,
      cityRegion: "Howrah",
      startDateLabel: "25 Dec 2026",
      entryFeeInr: 2000,
      prizePoolInr: 40000,
      status: "REGISTRATION_OPEN",
      visibility: "PUBLIC",
      teamCount: 0,
      teamNames: [],
      rulesSummary: "10 overs knockout",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates an unapproved draft poster; Bob cannot read unapproved poster or create one
  await assertSucceeds(
    alice.collection("tournaments").doc("t_poster").collection("posters").doc("p_1").set({
      userId: ALICE_UID,
      tournamentId: "t_poster",
      imageUrl: "https://res.cloudinary.com/demo/image/upload/p_1.png",
      cloudinaryPublicId: "crichub/tournament_posters/p_1",
      aiProvider: "FIREBASE_AI_LOGIC",
      aiModel: "gemini-nano-banana-2.1",
      designStyle: "CLASSIC_CHAMPIONSHIP",
      language: "bn_en",
      aspectRatio: "PORTRAIT_3_4",
      tournamentDataRevision: "rev_1",
      verificationStatus: "NEEDS_REVIEW",
      verificationSummaryJson: "{}",
      approved: false,
      createdBy: ALICE_UID,
      createdAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bob.collection("tournaments").doc("t_poster").collection("posters").doc("p_1").get());
  await assertFails(
    bob.collection("tournaments").doc("t_poster").collection("posters").doc("p_spoof").set({
      userId: BOB_UID,
      tournamentId: "t_poster",
      imageUrl: "https://example.com/spoof.png",
      aiProvider: "USER_UPLOAD",
      aiModel: "manual",
      designStyle: "CUSTOM",
      language: "en",
      aspectRatio: "PORTRAIT_3_4",
      tournamentDataRevision: "rev_1",
      verificationStatus: "UNAVAILABLE",
      approved: true,
      createdBy: BOB_UID,
      createdAtMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice approves poster; Bob can now read approved poster
  await assertSucceeds(
    alice.collection("tournaments").doc("t_poster").collection("posters").doc("p_1").update({
      approved: true,
      verificationStatus: "APPROVED_BY_ORGANIZER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bob.collection("tournaments").doc("t_poster").collection("posters").doc("p_1").get());
  await assertFails(
    bob.collection("tournaments").doc("t_poster").collection("posters").doc("p_1").delete()
  );

  // Tournament poster quota is organizer-only and monotonic
  await assertSucceeds(
    alice.collection("tournaments").doc("t_poster").collection("organizerPrivate").doc("posterQuota").set({
      userId: ALICE_UID,
      generationsUsed: 1,
      regenerationsUsed: 0,
      freeGenerationLimit: 1,
      freeRegenerationLimit: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bob.collection("tournaments").doc("t_poster").collection("organizerPrivate").doc("posterQuota").get()
  );
  // Decrementing generationsUsed is rejected
  await assertFails(
    alice.collection("tournaments").doc("t_poster").collection("organizerPrivate").doc("posterQuota").update({
      generationsUsed: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // User daily global poster quota is strictly owner-only
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("posterQuota").doc("2026-12-09").set({
      userId: ALICE_UID,
      dayKey: "2026-12-09",
      generationsCount: 1,
      dailyGlobalCap: 5,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("posterQuota").doc("2026-12-09").get());
});

test("Public user search index allows authenticated search and restricts writes to profile owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("publicUsers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Samiran Roy",
      displayNameLower: "samiran roy",
      locality: "Howrah",
      region: "Howrah, WB",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bob.collection("publicUsers").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bikram Das",
      displayNameLower: "bikram das",
      locality: "Tamluk",
      region: "Purba Medinipur",
      updatedAt: now,
    })
  );

  // Authenticated prefix search succeeds
  await assertSucceeds(
    alice.collection("publicUsers").orderBy("displayNameLower").startAt("bikram").endAt("bikram\uf8ff").limit(15).get()
  );

  // Alice cannot spoof or overwrite Bob's public profile
  await assertFails(
    alice.collection("publicUsers").doc(BOB_UID).update({
      displayName: "Spoofed Name",
      displayNameLower: "spoofed name",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Private fields (email/phone) are rejected by keys().hasOnly
  await assertFails(
    alice.collection("publicUsers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Samiran Roy",
      displayNameLower: "samiran roy",
      email: "private@example.com",
      updatedAt: now,
    })
  );
});

test("Organizer invitations, role-based access (Owner, Co-organizer, Scorer), and atomic batch accept", async () => {
  const CAROL_UID = "carol_scorer_3";
  const DAVE_UID = "dave_outsider_4";
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const dave = testEnv.authenticatedContext(DAVE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates tournament
  await assertSucceeds(
    alice.collection("tournaments").doc("t_roles").set({
      userId: ALICE_UID,
      name: "Medinipur Cup",
      format: "KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 8,
      cityRegion: "Tamluk",
      startDateLabel: "20 Dec 2026",
      entryFeeInr: 1500,
      prizePoolInr: 25000,
      status: "REGISTRATION_OPEN",
      visibility: "PRIVATE",
      teamCount: 4,
      teamNames: ["Team A", "Team B", "Team C", "Team D"],
      rulesSummary: "8 overs knockout",
      publicConfigJson: "{}",
      coOrganizerUids: [],
      scorerUids: [],
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("tournaments").doc("t_roles").collection("organizerPrivate").doc("ledger").set({
      userId: ALICE_UID,
      ledgerJson: "{\"entries\":[{\"amount\":1500}]}",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner invites Bob as CO_ORGANIZER and Carol as SCORER + sends notification
  await assertSucceeds(
    alice.collection("organizerInvitations").doc("t_roles__" + BOB_UID).set({
      tournamentId: "t_roles",
      tournamentName: "Medinipur Cup",
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      inviteeUid: BOB_UID,
      inviteeName: "Bob",
      inviteeCity: "Tamluk",
      role: "CO_ORGANIZER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("organizerInvitations").doc("t_roles__" + CAROL_UID).set({
      tournamentId: "t_roles",
      tournamentName: "Medinipur Cup",
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      inviteeUid: CAROL_UID,
      inviteeName: "Carol",
      role: "SCORER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(BOB_UID).collection("notifications").doc("notif_inv_bob").set({
      userId: BOB_UID,
      category: "TOURNAMENT_MANAGEMENT",
      eventType: "ORGANIZER_INVITATION_RECEIVED",
      titleKey: "notif_title_organizer_invite",
      titleArgsJson: "[\"Medinipur Cup\"]",
      fallbackTitle: "Tournament invitation",
      bodyKey: "notif_body_organizer_invite",
      bodyArgsJson: "[\"Alice\",\"CO_ORGANIZER\"]",
      fallbackBody: "You were invited as Co-organizer",
      entityType: "TOURNAMENT",
      entityId: "t_roles",
      destinationType: "ORGANIZER_INVITATIONS",
      destinationId: "t_roles",
      priority: "HIGH",
      dedupKey: "org_invite:t_roles:" + BOB_UID,
      requiresOrganizerAccess: false,
      createdAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Carol cannot escalate herself into coOrganizerUids while accepting SCORER invite
  await assertFails(
    (async () => {
      const badBatch = carol.batch();
      badBatch.update(carol.collection("tournaments").doc("t_roles"), {
        coOrganizerUids: [CAROL_UID],
        scorerUids: [],
        memberUids: [ALICE_UID, CAROL_UID],
        updatedAt: new Date(Date.now() - 1000),
      });
      badBatch.update(carol.collection("organizerInvitations").doc("t_roles__" + CAROL_UID), {
        status: "ACCEPTED",
        updatedAt: new Date(Date.now() - 1000),
      });
      return badBatch.commit();
    })()
  );

  // Bob accepts CO_ORGANIZER invite via atomic batch
  await assertSucceeds(
    (async () => {
      const batch = bob.batch();
      batch.update(bob.collection("tournaments").doc("t_roles"), {
        coOrganizerUids: [BOB_UID],
        scorerUids: [],
        memberUids: [ALICE_UID, BOB_UID],
        updatedAt: new Date(Date.now() - 1000),
      });
      batch.update(bob.collection("organizerInvitations").doc("t_roles__" + BOB_UID), {
        status: "ACCEPTED",
        updatedAt: new Date(Date.now() - 1000),
      });
      return batch.commit();
    })()
  );

  // Carol accepts SCORER invite via atomic batch
  await assertSucceeds(
    (async () => {
      const batch = carol.batch();
      batch.update(carol.collection("tournaments").doc("t_roles"), {
        coOrganizerUids: [BOB_UID],
        scorerUids: [CAROL_UID],
        memberUids: [ALICE_UID, BOB_UID, CAROL_UID],
        updatedAt: new Date(Date.now() - 900),
      });
      batch.update(carol.collection("organizerInvitations").doc("t_roles__" + CAROL_UID), {
        status: "ACCEPTED",
        updatedAt: new Date(Date.now() - 900),
      });
      return batch.commit();
    })()
  );

  // Bob (Co-organizer) can read private tournament, update details, manage finances, CANNOT change staff or delete tournament
  await assertSucceeds(bob.collection("tournaments").doc("t_roles").get());
  await assertSucceeds(
    bob.collection("tournaments").doc("t_roles").update({
      venue: "Updated Main Ground",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(bob.collection("tournaments").doc("t_roles").collection("organizerPrivate").doc("ledger").get());
  await assertSucceeds(
    bob.collection("tournaments").doc("t_roles").collection("organizerPrivate").doc("ledger").update({
      ledgerJson: "{\"entries\":[{\"amount\":2000}]}",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    bob.collection("tournaments").doc("t_roles").update({
      coOrganizerUids: [],
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(bob.collection("tournaments").doc("t_roles").delete());

  // Carol (Scorer) can read tournament, sync publicConfigJson + ONGOING transition, CANNOT read ledger or edit settings
  await assertSucceeds(carol.collection("tournaments").doc("t_roles").get());
  await assertSucceeds(
    carol.collection("tournaments").doc("t_roles").update({
      publicConfigJson: "{\"fixtures\":[{\"id\":\"f1\"}]}",
      status: "ONGOING",
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(carol.collection("tournaments").doc("t_roles").collection("organizerPrivate").doc("ledger").get());
  await assertFails(
    carol.collection("tournaments").doc("t_roles").update({
      entryFeeInr: 0,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Dave (outsider) has no access to PRIVATE tournament or ledger
  await assertFails(dave.collection("tournaments").doc("t_roles").get());
  await assertFails(dave.collection("tournaments").where("coOrganizerUids", "array-contains", ALICE_UID).get());
});

test("Multi-device tournament match scoring session lock handover and quick-match linking", async () => {
  const CAROL_UID = "carol_scorer_3";
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("tournaments").doc("t_handover").set({
      userId: ALICE_UID,
      name: "Handover Cup",
      format: "KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 6,
      cityRegion: "Kolkata",
      startDateLabel: "21 Dec 2026",
      entryFeeInr: 1000,
      prizePoolInr: 10000,
      status: "ONGOING",
      visibility: "PUBLIC",
      teamCount: 2,
      teamNames: ["Team A", "Team B"],
      rulesSummary: "6 overs",
      coOrganizerUids: [],
      scorerUids: [CAROL_UID],
      memberUids: [ALICE_UID, CAROL_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Carol (Scorer) starts tournament match owned by Alice's tournament with Carol's session lock
  const matchPayload = validMatchPayload(ALICE_UID, "PUBLIC", "LIVE");
  matchPayload.matchType = "TOURNAMENT";
  matchPayload.tournamentId = "t_handover";
  matchPayload.fixtureId = "fix_1";
  matchPayload.setupCompleted = true;
  matchPayload.physicalToss = true;
  matchPayload.activeScorerUid = CAROL_UID;
  matchPayload.activeScorerName = "Carol";
  matchPayload.activeSessionId = "sess_carol_1";
  matchPayload.activeDeviceLabel = "Pixel 7";

  await assertSucceeds(carol.collection("matches").doc("m_handover").set(matchPayload));

  // Carol records delivery 1
  await assertSucceeds(
    carol.collection("matches").doc("m_handover").collection("deliveries").doc("del_1").set({
      userId: CAROL_UID,
      visibility: "PUBLIC",
      inningsNumber: 1,
      sequence: 1,
      overNumber: 0,
      ballInOver: 1,
      batterName: "Arjun Das",
      nonStrikerName: "Rohan Sen",
      bowlerName: "Vikram Roy",
      runsOffBat: 1,
      extraType: "NONE",
      extraRuns: 0,
      legalDelivery: true,
      boundaryFour: false,
      boundarySix: false,
      commentary: "Single to deep square",
      undone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stale session write from Alice's old session ID is blocked while lock belongs to sess_carol_1
  await assertFails(
    alice.collection("matches").doc("m_handover").update({
      inningsSummary: "99/0",
      activeSessionId: "sess_alice_stale",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice performs controlled takeover / handover lock claim
  await assertSucceeds(
    alice.collection("matches").doc("m_handover").update({
      activeScorerUid: ALICE_UID,
      activeScorerName: "Alice",
      activeSessionId: "sess_alice_new",
      activeDeviceLabel: "Galaxy S24",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Alice can undo Carol's delivery while preserving Carol's original userId
  await assertSucceeds(
    alice.collection("matches").doc("m_handover").collection("deliveries").doc("del_1").update({
      undone: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Alice scores with new session ID and completes match
  await assertSucceeds(
    alice.collection("matches").doc("m_handover").update({
      inningsSummary: "55/1 (6.0 ov)",
      activeSessionId: "sess_alice_new",
      status: "COMPLETED",
      resultText: "Team A won",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Completed quick match can be linked to tournament + fixture once
  const quickMatch = validMatchPayload(ALICE_UID, "PUBLIC", "COMPLETED");
  quickMatch.resultText = "Team A won";
  await assertSucceeds(alice.collection("matches").doc("m_quick_done").set(quickMatch));
  await assertSucceeds(
    alice.collection("matches").doc("m_quick_done").update({
      tournamentId: "t_handover",
      fixtureId: "fix_2",
      matchType: "TOURNAMENT",
      updatedAt: new Date(Date.now() - 600),
    })
  );
  // Cannot re-link to another fixture once linked
  await assertFails(
    alice.collection("matches").doc("m_quick_done").update({
      tournamentId: "t_handover",
      fixtureId: "fix_3",
      matchType: "TOURNAMENT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Assigned activeScorerUid can write deliveries and update scorecard on matches owned by another user", async () => {
  const BOB_UID = "bob_owner_7";
  const CAROL_UID = "carol_scorer_7";
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const matchPayload = validMatchPayload(BOB_UID, "PUBLIC", "LIVE");
  matchPayload.activeScorerUid = CAROL_UID;
  matchPayload.activeScorerName = "Carol";
  matchPayload.activeSessionId = "sess_carol_7";
  matchPayload.activeDeviceLabel = "OnePlus 11";

  await assertSucceeds(bob.collection("matches").doc("m_assigned_scorer").set(matchPayload));

  // Carol (assigned activeScorerUid) can write delivery
  await assertSucceeds(
    carol.collection("matches").doc("m_assigned_scorer").collection("deliveries").doc("del_c1").set({
      userId: CAROL_UID,
      visibility: "PUBLIC",
      inningsNumber: 1,
      sequence: 1,
      overNumber: 0,
      ballInOver: 1,
      batterName: "Arjun Das",
      nonStrikerName: "Rohan Sen",
      bowlerName: "Vikram Roy",
      runsOffBat: 4,
      extraType: "NONE",
      extraRuns: 0,
      legalDelivery: true,
      boundaryFour: true,
      boundarySix: false,
      commentary: "Four through covers",
      undone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Carol can update match scorecard using activeSessionId
  await assertSucceeds(
    carol.collection("matches").doc("m_assigned_scorer").update({
      inningsSummary: "4/0 (0.1 ov)",
      activeSessionId: "sess_carol_7",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Signed-in users can check existence (.get() when resource == null) before creating matches, teams, invitations, and posters", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  // Unauthenticated existence checks must still fail
  await assertFails(unauth.collection("matches").doc("m_nonexistent").get());
  await assertFails(unauth.collection("teams").doc("team_nonexistent").get());

  // Signed-in existence checks (like upsertMatch / observeRemoteMatch / upsertTeam) succeed cleanly with exists === false
  const mSnap = await assertSucceeds(alice.collection("matches").doc("m_nonexistent").get());
  if (mSnap.exists) throw new Error("Expected match snapshot not to exist");

  const dSnap = await assertSucceeds(
    alice.collection("matches").doc("m_nonexistent").collection("deliveries").doc("d_nonexistent").get()
  );
  if (dSnap.exists) throw new Error("Expected delivery snapshot not to exist");

  const teamSnap = await assertSucceeds(alice.collection("teams").doc("team_nonexistent").get());
  if (teamSnap.exists) throw new Error("Expected team snapshot not to exist");

  const invSnap = await assertSucceeds(
    alice.collection("organizerInvitations").doc("t_nonexistent__" + BOB_UID).get()
  );
  if (invSnap.exists) throw new Error("Expected invitation snapshot not to exist");

  const reqSnap = await assertSucceeds(
    alice.collection("tournaments").doc("t_nonexistent").collection("requests").doc("req_nonexistent").get()
  );
  if (reqSnap.exists) throw new Error("Expected request snapshot not to exist");

  const posterSnap = await assertSucceeds(
    alice.collection("tournaments").doc("t_nonexistent").collection("posters").doc("poster_nonexistent").get()
  );
  if (posterSnap.exists) throw new Error("Expected poster snapshot not to exist");

  // Full upsertMatch pattern: get() non-existent doc -> set() -> get() -> update()
  await assertSucceeds(
    alice.collection("matches").doc("m_upsert_flow").get()
  );
  await assertSucceeds(
    alice.collection("matches").doc("m_upsert_flow").set(validMatchPayload(ALICE_UID, "PRIVATE", "LIVE"))
  );
  await assertSucceeds(
    alice.collection("matches").doc("m_upsert_flow").get()
  );
  // Bob cannot read Alice's PRIVATE match once it exists
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("matches").doc("m_upsert_flow").get());
});

test("Full-field tournament and match payloads stay within Firestore expression limits across staff create, scoring, handover, and POTM override", async () => {
  const CAROL_UID = "carol_scorer_14";
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("tournaments").doc("t_max").set({
      userId: ALICE_UID,
      name: "Max Cup",
      format: "GROUP_KNOCKOUT",
      ballType: "TENNIS_HARD",
      oversPerMatch: 10,
      cityRegion: "Kolkata",
      venue: "Eden Turf",
      startDateLabel: "20 Dec 2026",
      endDateLabel: "25 Dec 2026",
      category: "TURF",
      entryFeeInr: 2000,
      prizePoolInr: 50000,
      maxTeams: 16,
      playersPerTeam: 11,
      registrationOpen: true,
      fixturesPublished: true,
      bannerUrl: "https://example.com/t.png",
      status: "ONGOING",
      visibility: "PUBLIC",
      teamCount: 4,
      teamNames: ["T1", "T2", "T3", "T4"],
      rulesSummary: "10 overs turf",
      publicConfigJson: "{\"fixtures\":[]}",
      playingFormat: "T10",
      playingConditionsJson: "{\"x\":1}",
      creatorName: "Alice",
      coOrganizerUids: [],
      scorerUids: [CAROL_UID],
      memberUids: [ALICE_UID, CAROL_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    carol.collection("matches").doc("m_max").set({
      userId: ALICE_UID,
      title: "Alpha XI vs Beta XI",
      matchType: "TOURNAMENT",
      ballType: "TENNIS_HARD",
      overs: 10,
      playersPerTeam: 11,
      venue: "Main Ground",
      bannerUrl: "https://example.com/b.png",
      teamAName: "Alpha XI",
      teamBName: "Beta XI",
      teamAId: "ta1",
      teamBId: "tb1",
      tournamentId: "t_max",
      fixtureId: "f_1",
      status: "LIVE",
      visibility: "PUBLIC",
      battingTeamName: "Alpha XI",
      inningsSummary: "12/0 (1.2 ov)",
      targetRuns: 0,
      currentStriker: "P1",
      currentNonStriker: "P2",
      currentBowler: "B1",
      recentBalls: ["1", "4", "0", "6", "1", "W"],
      resultText: "In progress",
      playerOfMatch: "TBD",
      rules: {
        wideRuns: 1,
        noBallRuns: 1,
        rebowlWide: true,
        rebowlNoBall: true,
        freeHitOnNoBall: true,
        lastManBatting: false,
        powerplayOvers: 2,
        declareAllowed: false,
        ballsPerOver: 6,
        maxOversPerBowler: 2,
      },
      playingFormat: "T10",
      playingConditionsJson: "{\"a\":1}",
      creatorName: "Alice",
      setupCompleted: true,
      physicalToss: true,
      activeScorerUid: CAROL_UID,
      activeScorerName: "Carol",
      activeSessionId: "sess_1",
      activeDeviceLabel: "Pixel",
      matchPlayersJson: "{\"teamA\":[]}",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    carol.collection("matches").doc("m_max").update({
      inningsSummary: "16/0 (1.3 ov)",
      recentBalls: ["1", "4", "0", "6", "1", "W", "4"],
      matchPlayersJson: "{\"teamA\":[{\"name\":\"P1\"}]}",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    carol.collection("matches").doc("m_max").collection("deliveries").doc("d_max_1").set({
      userId: CAROL_UID,
      visibility: "PUBLIC",
      inningsNumber: 1,
      sequence: 1,
      overNumber: 0,
      ballInOver: 1,
      batterName: "P1",
      nonStrikerName: "P2",
      bowlerName: "B1",
      runsOffBat: 4,
      extraType: "NONE",
      extraRuns: 0,
      legalDelivery: true,
      boundaryFour: true,
      boundarySix: false,
      commentary: "Boundary",
      undone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("matches").doc("m_max").update({
      activeScorerUid: ALICE_UID,
      activeScorerName: "Alice",
      activeSessionId: "sess_2",
      activeDeviceLabel: "Galaxy S24",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  await assertSucceeds(
    alice.collection("matches").doc("m_max").update({
      status: "COMPLETED",
      resultText: "Alpha XI won",
      activeSessionId: "sess_2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    carol.collection("matches").doc("m_max").update({
      playerOfMatch: "P1",
      currentStriker: "P1",
      currentNonStriker: "P2",
      currentBowler: "B1",
      matchPlayersJson: "{\"teamA\":[{\"name\":\"P1\",\"runs\":50}]}",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
