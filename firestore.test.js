const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const assert = require("node:assert/strict");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/dist/index.cjs.js");
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  orderBy,
  getDocs,
  serverTimestamp,
  writeBatch,
} = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore");

const PROJECT_ID = "gen-lang-client-0787676577";

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync(path.join(__dirname, "firestore.rules"), "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

const OWNER_EMAIL = "ddgo4763@gmail.com";

function dbForEmail(uid, email, emailVerified = true) {
  return uid
    ? testEnv.authenticatedContext(uid, { email, email_verified: emailVerified }).firestore()
    : testEnv.unauthenticatedContext().firestore();
}

function dbFor(uid) {
  if (!uid) return testEnv.unauthenticatedContext().firestore();
  const isOwnerTestAdmin = uid === "admin_1" || uid === "fcm_admin_1";
  return dbForEmail(
    uid,
    isOwnerTestAdmin ? OWNER_EMAIL : `${uid}@zindapakwatch.test`,
    true
  );
}

test("unauthenticated access is denied across all collections", async () => {
  const anon = dbFor(null);
  await assertFails(getDoc(doc(anon, "appConfig", "adminPolicy")));
  await assertFails(getDoc(doc(anon, "movies", "m1")));
  await assertFails(getDoc(doc(anon, "shorts", "s1")));
  await assertFails(getDoc(doc(anon, "users", "u1")));
});

test("admin access is strictly locked to 1 verified owner email (ddgo4763@gmail.com)", async () => {
  const owner = dbFor("admin_1");
  const unverifiedOwner = dbForEmail("admin_unverified", OWNER_EMAIL, false);
  const intruder2 = dbFor("admin_2");
  const intruder3 = dbFor("user_3");

  // Non-owner and unverified owner email MUST fail to initialize adminPolicy
  await assertFails(
    setDoc(doc(intruder2, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_2"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(unverifiedOwner, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_unverified"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Even verified owner CANNOT set maxAdmins = 2
  await assertFails(
    setDoc(doc(owner, "appConfig", "adminPolicy"), {
      maxAdmins: 2,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Verified owner creates single locked admin seat (1/1)
  const b1 = writeBatch(owner);
  b1.set(doc(owner, "appConfig", "adminPolicy"), {
    maxAdmins: 1,
    adminUids: ["admin_1"],
    storageProvider: "cloudflare_stream_r2_unlimited",
    hlsRequireSignedTokens: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  b1.set(doc(owner, "adminSeats", "admin_1"), {
    uid: "admin_1",
    seatNumber: 1,
    displayName: "Owner Admin",
    email: OWNER_EMAIL,
    claimedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(b1.commit());

  // Second user MUST fail to append themselves or claim any admin seat
  const policySnap = await getDoc(doc(intruder2, "appConfig", "adminPolicy"));
  await assertFails(
    updateDoc(doc(intruder2, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1", "admin_2"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: policySnap.data().createdAt,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(intruder3, "adminSeats", "user_3"), {
      uid: "user_3",
      seatNumber: 1,
      displayName: "Intruder",
      email: "user3@zindapakwatch.test",
      claimedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Even verified owner CANNOT add a second admin UID
  await assertFails(
    updateDoc(doc(owner, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1", "admin_2"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: policySnap.data().createdAt,
      updatedAt: serverTimestamp(),
    })
  );

  // Legacy doc with maxAdmins=2 and extra UID: intruder is immediately denied; owner can lock back to 1/1
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "appConfig", "adminPolicy"), {
      maxAdmins: 2,
      adminUids: ["admin_1", "admin_2"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  });
  await assertFails(
    setDoc(doc(intruder2, "movies", "m_blocked"), {
      title: "Blocked",
      description: "Denied",
      pillar: "Movies",
      genre: "Drama",
      releaseYear: "2026",
      ageRating: "PG",
      durationLabel: "1h",
      formatLabel: "HD",
      hlsManifestUrl: "",
      videoAssetId: "a",
      cloudflareUid: "",
      fileSizeLabel: "1GB",
      featured: false,
      downloadable: false,
      createdBy: "admin_2",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  const legacySnap = await getDoc(doc(owner, "appConfig", "adminPolicy"));
  await assertSucceeds(
    updateDoc(doc(owner, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: legacySnap.data().createdAt,
      updatedAt: serverTimestamp(),
    })
  );
});

test("only Admins can upload/delete movies; regular users can watch and manage own offline downloads", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");
  const otherUser = dbFor("viewer_2");

  // Seed admin_1
  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const moviePayload = {
    title: "Karakoram Dawn",
    description: "An alpine cinema premiere.",
    pillar: "Movies",
    genre: "Drama",
    releaseYear: "2026",
    ageRating: "PG-13",
    durationLabel: "2h 10m",
    formatLabel: "4K HDR",
    hlsManifestUrl: "https://customer-zpw.cloudflarestream.com/abc123/manifest/video.m3u8",
    videoAssetId: "asset_1",
    cloudflareUid: "cf_abc123",
    fileSizeLabel: "1.8 GB",
    featured: true,
    downloadable: true,
    createdBy: "admin_1",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Viewer cannot upload movie
  await assertFails(setDoc(doc(viewer, "movies", "m1"), { ...moviePayload, createdBy: "viewer_1" }));
  // Admin can upload movie
  await assertSucceeds(setDoc(doc(admin1, "movies", "m1"), moviePayload));
  // Signed-in viewer can read/query movies
  await assertSucceeds(getDocs(query(collection(viewer, "movies"), orderBy("createdAt", "desc"))));
  // Viewer cannot delete movie
  await assertFails(deleteDoc(doc(viewer, "movies", "m1")));

  // User PII isolation + role escalation guard
  await assertFails(
    setDoc(doc(viewer, "users", "viewer_1"), {
      userId: "viewer_1",
      displayName: "Viewer One",
      email: "v1@zindapakwatch.test",
      authProvider: "google",
      role: "admin",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1"), {
      userId: "viewer_1",
      displayName: "Viewer One",
      email: "v1@zindapakwatch.test",
      authProvider: "google",
      role: "user",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(otherUser, "users", "viewer_1")));

  // Offline download scoped to owner
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "downloads", "m1"), {
      movieId: "m1",
      userId: "viewer_1",
      title: "Karakoram Dawn",
      localFilePath: "/data/user/0/com.aistudio.zindapakwatch/files/offline_movies/m1.zpw",
      hlsManifestUrl: "https://customer-zpw.cloudflarestream.com/abc123/manifest/video.m3u8",
      sizeBytes: 204800,
      qualityLabel: "1080p Offline",
      downloadedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDocs(collection(otherUser, "users", "viewer_1", "downloads")));
});

test("any signed-in user can post Shorts and comment on each other's Shorts", async () => {
  const userA = dbFor("user_a");
  const userB = dbFor("user_b");

  await assertSucceeds(
    setDoc(doc(userA, "shorts", "short_1"), {
      authorUid: "user_a",
      authorName: "User A",
      title: "Mountain Sunset",
      caption: "Captured on location!",
      genre: "Short Film",
      durationLabel: "45s",
      mediaUri: "content://media/picker/123",
      cloudflareUid: "",
      likesCount: 0,
      commentsCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // User B comments on User A's Short
  await assertSucceeds(
    setDoc(doc(userB, "shorts", "short_1", "comments", "c1"), {
      shortId: "short_1",
      authorUid: "user_b",
      authorName: "User B",
      text: "Incredible framing!",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  // User B updates commentsCount on short_1
  await assertSucceeds(
    updateDoc(doc(userB, "shorts", "short_1"), {
      commentsCount: 1,
      updatedAt: serverTimestamp(),
    })
  );
  // User B cannot delete User A's short or spoof comment authorUid
  await assertFails(deleteDoc(doc(userB, "shorts", "short_1")));
  await assertFails(
    setDoc(doc(userB, "shorts", "short_1", "comments", "c2"), {
      shortId: "short_1",
      authorUid: "user_a",
      authorName: "Spoof",
      text: "Fake",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("admin controls live HLS stream switch and users own isolated watchlist and watchProgress", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");
  const otherUser = dbFor("viewer_2");

  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Viewer cannot toggle global HLS policy
  await assertFails(
    updateDoc(doc(viewer, "appConfig", "adminPolicy"), {
      hlsStreamEnabled: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can update HLS master URL and server status
  await assertSucceeds(
    updateDoc(doc(admin1, "appConfig", "adminPolicy"), {
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
      serverStatus: "online",
      updatedAt: serverTimestamp(),
    })
  );

  // Non-https default stream URL rejected
  await assertFails(
    updateDoc(doc(admin1, "appConfig", "adminPolicy"), {
      hlsDefaultStreamUrl: "http://insecure.example.com/live.m3u8",
      updatedAt: serverTimestamp(),
    })
  );

  // Owner watchlist create/read succeeds; other user denied
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "watchlist", "movie_slot_01"), {
      contentId: "movie_slot_01",
      userId: "viewer_1",
      title: "Lahore Dusk",
      pillar: "Movies",
      genre: "Drama",
      formatLabel: "4K",
      hlsManifestUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      addedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(otherUser, "users", "viewer_1", "watchlist", "movie_slot_01")));

  // Owner watchProgress create/update succeeds; other user denied
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "watchProgress", "movie_slot_01"), {
      contentId: "movie_slot_01",
      userId: "viewer_1",
      videoAssetId: "zpw_movie_01",
      positionSeconds: 120.5,
      durationSeconds: 596.0,
      progressRatio: 0.2,
      isCompleted: false,
      selectedAudioLang: "en",
      selectedSubtitleLang: "",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(otherUser, "users", "viewer_1", "watchProgress", "movie_slot_01")));
});

test("AI control centre runs/approvals are admin-only and movie reviews/prefs/history enforce ownership", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");
  const otherUser = dbFor("viewer_2");

  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can record & read AI runs and approvals
  await assertSucceeds(
    setDoc(doc(admin1, "aiAgentRuns", "run_1"), {
      agentId: "stream_ai",
      actorUid: "admin_1",
      modelUsed: "gemini-4-hydrogen",
      healthScoreLabel: "Healthy",
      summary: "Adaptive HLS diagnostics passed.",
      durationMs: 420,
      findingsCount: 1,
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "aiApprovals", "apr_1"), {
      agentId: "security_sentinel",
      actionType: "ENABLE_SIGNED_HLS_TOKENS",
      targetId: "appConfig/adminPolicy",
      title: "Enable signed HLS tokens",
      rationale: "Tighten stream access control.",
      riskLevel: "MEDIUM",
      status: "pending",
      decidedBy: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Regular viewer denied AI runs & approvals
  await assertFails(getDoc(doc(viewer, "aiAgentRuns", "run_1")));
  await assertFails(getDoc(doc(viewer, "aiApprovals", "apr_1")));
  await assertFails(
    setDoc(doc(viewer, "aiAgentRuns", "run_spoof"), {
      agentId: "guardian",
      actorUid: "viewer_1",
      modelUsed: "gemini-4-hydrogen",
      healthScoreLabel: "Healthy",
      summary: "Unauthorized",
      durationMs: 10,
      findingsCount: 0,
      createdAt: serverTimestamp(),
    })
  );

  // Movie collections: admin-only write, signed-in read
  await assertFails(
    setDoc(doc(viewer, "movieCollections", "col_1"), {
      title: "Unauthorized Collection",
      description: "Nope",
      movieIds: ["movie_slot_01"],
      createdBy: "viewer_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "movieCollections", "col_1"), {
      title: "Pakistani Classics",
      description: "Curated cinema collection.",
      movieIds: ["movie_slot_01", "movie_slot_04"],
      createdBy: "admin_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(viewer, "movieCollections", "col_1")));

  // Movie reviews: signed-in create/read, rating 1..5, owner-only delete
  await assertFails(
    setDoc(doc(viewer, "movieReviews", "rev_bad"), {
      movieId: "movie_slot_01",
      userId: "viewer_1",
      authorName: "Viewer",
      rating: 7,
      comment: "Out of bounds",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(viewer, "movieReviews", "rev_1"), {
      movieId: "movie_slot_01",
      userId: "viewer_1",
      authorName: "Viewer",
      rating: 5,
      comment: "Stunning cinematography.",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(otherUser, "movieReviews", "rev_1")));

  // Movie preferences & watch history: owner-only isolation (including Max HD)
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "moviePreferences", "settings"), {
      userId: "viewer_1",
      favoriteGenres: ["Drama", "Thriller"],
      preferredQualityMode: "Max HD",
      preferredAudioLanguage: "en",
      newMovieNotifications: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(viewer, "users", "viewer_1", "moviePreferences", "settings"), {
      userId: "viewer_1",
      favoriteGenres: ["Drama"],
      preferredQualityMode: "Invalid16K",
      preferredAudioLanguage: "en",
      newMovieNotifications: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(otherUser, "users", "viewer_1", "moviePreferences", "settings")));

  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "watchHistory", "movie_slot_01"), {
      contentId: "movie_slot_01",
      userId: "viewer_1",
      title: "Lahore Dusk",
      genre: "Drama",
      durationLabel: "2h 06m",
      viewedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(otherUser, "users", "viewer_1", "watchHistory", "movie_slot_01")));
});

test("announcements, extended movie metadata, user accountStatus, and adminSeat roles enforce strict RBAC", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");

  const b1 = writeBatch(admin1);
  b1.set(doc(admin1, "appConfig", "adminPolicy"), {
    maxAdmins: 1,
    adminUids: ["admin_1"],
    storageProvider: "cloudflare_stream_r2_unlimited",
    hlsRequireSignedTokens: true,
    hlsStreamEnabled: true,
    hlsDefaultStreamUrl: "",
    serverStatus: "online",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  b1.set(doc(admin1, "adminSeats", "admin_1"), {
    uid: "admin_1",
    seatNumber: 1,
    displayName: "Admin One",
    email: "ddgo4763@gmail.com",
    adminRole: "super_admin",
    claimedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(b1.commit());

  // Valid adminRole update succeeds; invalid role rejected
  await assertSucceeds(
    updateDoc(doc(admin1, "adminSeats", "admin_1"), {
      adminRole: "movie_manager",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(doc(admin1, "adminSeats", "admin_1"), {
      adminRole: "root_hacker",
      updatedAt: serverTimestamp(),
    })
  );

  // Extended movie metadata & isPublished toggle
  await assertSucceeds(
    setDoc(doc(admin1, "movies", "m_ext"), {
      title: "Hunza Horizon",
      description: "Feature documentary exploring northern cinema.",
      pillar: "Movies",
      genre: "Documentary",
      releaseYear: "2026",
      ageRating: "PG",
      durationLabel: "1h 48m",
      formatLabel: "4K HDR",
      hlsManifestUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      videoAssetId: "zpw_hunza",
      cloudflareUid: "",
      fileSizeLabel: "2.1 GB",
      featured: true,
      downloadable: true,
      isPublished: false,
      language: "Urdu",
      country: "Pakistan",
      director: "Tariq Ali",
      cast: "Amina Khan, Bilal Ahmed",
      trailerUrl: "https://example.com/trailer.m3u8",
      posterUrl: "https://example.com/poster.jpg",
      backdropUrl: "https://example.com/backdrop.jpg",
      subtitlesLabel: "EN, UR",
      audioLanguagesLabel: "UR, EN",
      createdBy: "admin_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(admin1, "movies", "m_ext"), {
      isPublished: true,
      updatedAt: serverTimestamp(),
    })
  );

  // User accountStatus validation
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1"), {
      userId: "viewer_1",
      displayName: "Viewer One",
      email: "v1@zindapakwatch.test",
      authProvider: "google",
      role: "user",
      accountStatus: "active",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(admin1, "users", "viewer_1"), {
      accountStatus: "restricted",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(doc(admin1, "users", "viewer_1"), {
      accountStatus: "banned",
      updatedAt: serverTimestamp(),
    })
  );

  // Platform announcements: admin create/delete, viewer read-only, immutable updates
  await assertFails(
    setDoc(doc(viewer, "platformAnnouncements", "ann_bad"), {
      title: "Fake Alert",
      message: "Should fail",
      category: "announcement",
      severity: "INFO",
      targetAudience: "all",
      createdBy: "viewer_1",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "platformAnnouncements", "ann_1"), {
      title: "Weekend Premiere",
      message: "Hunza Horizon is now streaming.",
      category: "new_movie",
      severity: "INFO",
      targetAudience: "all",
      createdBy: "admin_1",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(viewer, "platformAnnouncements", "ann_1")));
  await assertFails(
    updateDoc(doc(admin1, "platformAnnouncements", "ann_1"), {
      title: "Mutated",
    })
  );
  await assertFails(deleteDoc(doc(viewer, "platformAnnouncements", "ann_1")));
  await assertSucceeds(deleteDoc(doc(admin1, "platformAnnouncements", "ann_1")));
});

test("social graph, unique usernames, private messaging, reports, and Movie Studio enforce zero-trust rules", async () => {
  const admin1 = dbFor("admin_1");
  const userA = dbFor("user_a");
  const userB = dbFor("user_b");
  const intruder = dbFor("user_c");

  // Seed admin_1 with community_manager role test
  const b1 = writeBatch(admin1);
  b1.set(doc(admin1, "appConfig", "adminPolicy"), {
    maxAdmins: 1,
    adminUids: ["admin_1"],
    storageProvider: "cloudflare_stream_r2_unlimited",
    hlsRequireSignedTokens: true,
    hlsStreamEnabled: true,
    hlsDefaultStreamUrl: "",
    serverStatus: "online",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  b1.set(doc(admin1, "adminSeats", "admin_1"), {
    uid: "admin_1",
    seatNumber: 1,
    displayName: "Admin One",
    email: "ddgo4763@gmail.com",
    adminRole: "community_manager",
    claimedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(b1.commit());

  // Unique username claim enforced
  await assertSucceeds(
    setDoc(doc(userA, "usernames", "cinema_fan"), {
      username: "cinema_fan",
      userId: "user_a",
      claimedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(userB, "usernames", "cinema_fan"), {
      username: "cinema_fan",
      userId: "user_b",
      claimedAt: serverTimestamp(),
    })
  );

  // Friends request & mutual friendship
  await assertSucceeds(
    setDoc(doc(userA, "friendRequests", "user_a_user_b"), {
      fromUid: "user_a",
      fromName: "User A",
      toUid: "user_b",
      toName: "User B",
      status: "pending",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(userB, "friendRequests", "user_a_user_b"), {
      status: "accepted",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(userB, "friendships", "user_a_user_b"), {
      participants: ["user_a", "user_b"],
      userAName: "User A",
      userBName: "User B",
      createdAt: serverTimestamp(),
    })
  );

  // Follow & private approval
  await assertSucceeds(
    setDoc(doc(userA, "follows", "user_a_user_b"), {
      followerUid: "user_a",
      followerName: "User A",
      targetUid: "user_b",
      targetName: "User B",
      status: "pending",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(userB, "follows", "user_a_user_b"), {
      status: "approved",
      updatedAt: serverTimestamp(),
    })
  );

  // Private messaging: participants allowed, intruder DENIED
  await assertSucceeds(
    setDoc(doc(userA, "conversations", "user_a_user_b"), {
      participantUids: ["user_a", "user_b"],
      participantNames: { user_a: "User A", user_b: "User B" },
      lastMessagePreview: "",
      lastSenderUid: "",
      unreadCountByUid: { user_a: 0, user_b: 0 },
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(userA, "conversations", "user_a_user_b", "messages", "m1"), {
      conversationId: "user_a_user_b",
      senderUid: "user_a",
      senderName: "User A",
      text: "Salam!",
      deliveryStatus: "sent",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(userB, "conversations", "user_a_user_b", "messages", "m1")));
  await assertFails(getDoc(doc(intruder, "conversations", "user_a_user_b")));
  await assertFails(getDoc(doc(intruder, "conversations", "user_a_user_b", "messages", "m1")));

  // Studio Policy & Movie Upload Jobs are STRICTLY Admin-only
  await assertFails(
    setDoc(doc(userA, "appConfig", "studioPolicy"), {
      autoPublishEnabled: false,
      maxSingleFileGb: 50,
      keepOriginalFile: true,
      requireMetadataCheck: true,
      requirePlaybackValidation: true,
      updatedBy: "user_a",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "studioPolicy"), {
      autoPublishEnabled: true,
      maxSingleFileGb: 50,
      keepOriginalFile: true,
      requireMetadataCheck: true,
      requirePlaybackValidation: true,
      updatedBy: "admin_1",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    setDoc(doc(userA, "movieUploadJobs", "job_bad"), {
      fileName: "movie.mp4",
      uploadedBy: "user_a",
      stage: "queued",
      progressPercent: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "movieUploadJobs", "job_1"), {
      fileName: "karakoram.mp4",
      uploadedBy: "admin_1",
      stage: "queued",
      progressPercent: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Reports: user creates, intruder cannot read, admin updates
  await assertSucceeds(
    setDoc(doc(userA, "reports", "rep_1"), {
      reporterUid: "user_a",
      targetType: "short",
      targetId: "short_1",
      reason: "Spam",
      details: "Test report",
      status: "open",
      reviewedBy: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(intruder, "reports", "rep_1")));
  await assertSucceeds(
    updateDoc(doc(admin1, "reports", "rep_1"), {
      status: "actioned",
      reviewedBy: "admin_1",
      updatedAt: serverTimestamp(),
    })
  );
});

test("central managedFiles, immutable version backups, free-tier quota lock, and aiAgentTasks enforce RBAC", async () => {
  const admin1 = dbFor("admin_1");
  const creator = dbFor("creator_1");
  const intruder = dbFor("user_x");

  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "firebase_free_tier_guard",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Strict free-tier lock: paid overages MUST fail even for Admin
  await assertFails(
    setDoc(doc(admin1, "appConfig", "storageQuotaPolicy"), {
      freeTierOnly: false,
      allowPaidOverages: true,
      firestoreFreeLimitMb: 1024,
      alertThresholdPercent: 75,
      hardStopThresholdPercent: 90,
      maxSingleFileMb: 100,
      externalCdnConfigured: false,
      freeTierNote: "Attempt paid",
      updatedBy: "admin_1",
      updatedAt: serverTimestamp(),
    })
  );
  // Non-admin cannot modify storageQuotaPolicy
  await assertFails(
    setDoc(doc(creator, "appConfig", "storageQuotaPolicy"), {
      freeTierOnly: true,
      allowPaidOverages: false,
      firestoreFreeLimitMb: 1024,
      alertThresholdPercent: 75,
      hardStopThresholdPercent: 90,
      maxSingleFileMb: 100,
      externalCdnConfigured: false,
      freeTierNote: "Spoof",
      updatedBy: "creator_1",
      updatedAt: serverTimestamp(),
    })
  );
  // Admin free-tier-locked policy succeeds
  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "storageQuotaPolicy"), {
      freeTierOnly: true,
      allowPaidOverages: false,
      firestoreFreeLimitMb: 1024,
      alertThresholdPercent: 75,
      hardStopThresholdPercent: 90,
      maxSingleFileMb: 100,
      externalCdnConfigured: false,
      freeTierNote: "Free-tier locked",
      updatedBy: "admin_1",
      updatedAt: serverTimestamp(),
    })
  );

  // Creator CANNOT register movie assets (Admin-only)
  await assertFails(
    setDoc(doc(creator, "managedFiles", "f_movie_bad"), {
      fileName: "unauthorized.mp4",
      category: "movies",
      sizeBytes: 1024,
      publicUrl: "https://example.com/u.m3u8",
      processingStatus: "ready",
      integrityStatus: "verified",
      available: true,
      isPublic: true,
      versionNumber: 1,
      uploadedBy: "creator_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Creator CAN register own Short asset
  await assertSucceeds(
    setDoc(doc(creator, "managedFiles", "f_short_1"), {
      fileName: "sunset_clip.mp4",
      category: "shorts",
      sizeBytes: 2048,
      publicUrl: "https://example.com/s.m3u8",
      processingStatus: "ready",
      integrityStatus: "verified",
      available: true,
      isPublic: false,
      versionNumber: 1,
      uploadedBy: "creator_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  // Intruder CANNOT read private file owned by creator
  await assertFails(getDoc(doc(intruder, "managedFiles", "f_short_1")));

  // Admin registers movie file + immutable backup version
  await assertSucceeds(
    setDoc(doc(admin1, "managedFiles", "f_movie_1"), {
      fileName: "lahore_dusk.m3u8",
      category: "movies",
      sizeBytes: 4096,
      publicUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      processingStatus: "ready",
      integrityStatus: "verified",
      available: true,
      isPublic: true,
      versionNumber: 1,
      uploadedBy: "admin_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "managedFiles", "f_movie_1", "versions", "v1_bak"), {
      fileId: "f_movie_1",
      versionNumber: 1,
      fileName: "lahore_dusk_v1.m3u8",
      sizeBytes: 4096,
      backedUpBy: "admin_1",
      createdAt: serverTimestamp(),
    })
  );
  // Backup versions are IMMUTABLE (no updates) and non-admin cannot delete
  await assertFails(
    updateDoc(doc(admin1, "managedFiles", "f_movie_1", "versions", "v1_bak"), {
      fileName: "tampered.m3u8",
    })
  );
  await assertFails(deleteDoc(doc(intruder, "managedFiles", "f_movie_1", "versions", "v1_bak")));

  // aiAgentTasks: strictly Admin-only
  await assertFails(
    setDoc(doc(creator, "aiAgentTasks", "t_bad"), {
      taskId: "t_bad",
      ownerAgentId: "guardian",
      hopCount: 0,
      confidencePercent: 80,
      actorUid: "creator_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(admin1, "aiAgentTasks", "t_1"), {
      taskId: "t_1",
      ownerAgentId: "guardian",
      hopCount: 0,
      confidencePercent: 92,
      actorUid: "admin_1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(intruder, "aiAgentTasks", "t_1")));
});

test("FCM device tokens under /users/{userId}/devices enforce strict owner-only access", async () => {
  const owner = dbFor("fcm_owner_1");
  const intruder = dbFor("fcm_intruder_1");
  const admin1 = dbFor("fcm_admin_1");

  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["fcm_admin_1"],
      storageProvider: "firebase_free_tier",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Owner can register own Android FCM device token
  await assertSucceeds(
    setDoc(doc(owner, "users", "fcm_owner_1", "devices", "android_abc123"), {
      deviceId: "android_abc123",
      userId: "fcm_owner_1",
      fcmToken: "fake_fcm_token_value_for_emulator_testing_123456",
      platform: "android",
      notificationsEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Intruder cannot read, overwrite, or delete another user's FCM token
  await assertFails(getDoc(doc(intruder, "users", "fcm_owner_1", "devices", "android_abc123")));
  await assertFails(
    setDoc(doc(intruder, "users", "fcm_owner_1", "devices", "android_abc123"), {
      deviceId: "android_abc123",
      userId: "fcm_owner_1",
      fcmToken: "hijacked_token_value_1234567890",
      platform: "android",
      notificationsEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(intruder, "users", "fcm_owner_1", "devices", "android_abc123")));

  // Invalid platform rejected
  await assertFails(
    setDoc(doc(owner, "users", "fcm_owner_1", "devices", "android_bad"), {
      deviceId: "android_bad",
      userId: "fcm_owner_1",
      fcmToken: "valid_length_token_1234567890",
      platform: "unknown_os",
      notificationsEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can read metadata; owner can delete on sign-out
  await assertSucceeds(getDoc(doc(admin1, "users", "fcm_owner_1", "devices", "android_abc123")));
  await assertSucceeds(deleteDoc(doc(owner, "users", "fcm_owner_1", "devices", "android_abc123")));
});

test("official socialPages and AI-published socialAiPosts enforce admin-only writes, HTTPS links, and draft isolation", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");
  const anon = dbFor(null);

  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "firebase_free_tier",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const validPage = {
    label: "ZindaPakWatch YouTube",
    handle: "@zindapakwatch",
    platform: "youtube",
    pageUrl: "https://www.youtube.com/@zindapakwatch",
    description: "Official cinema trailers and announcements.",
    autoPublishEnabled: true,
    requireApprovalBeforePublish: true,
    cadenceHours: 24,
    publishTarget: "both",
    lastPublishedAtMs: 0,
    postsPublishedCount: 0,
    createdBy: "admin_1",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Non-admin cannot create social page
  await assertFails(
    setDoc(doc(viewer, "socialPages", "sp_bad"), { ...validPage, createdBy: "viewer_1" })
  );

  // Admin cannot save insecure http:// link
  await assertFails(
    setDoc(doc(admin1, "socialPages", "sp_http"), {
      ...validPage,
      pageUrl: "http://youtube.com/@zindapakwatch",
    })
  );

  // Admin creates valid HTTPS social page (including Telegram); signed-in viewer can read, anon denied
  await assertSucceeds(setDoc(doc(admin1, "socialPages", "sp_1"), validPage));
  await assertSucceeds(
    setDoc(doc(admin1, "socialPages", "sp_tg"), {
      ...validPage,
      label: "ZindaPakWatch Telegram",
      platform: "telegram",
      pageUrl: "https://t.me/zindapakwatch",
    })
  );
  await assertFails(
    setDoc(doc(admin1, "socialPages", "sp_invalid_platform"), {
      ...validPage,
      platform: "not_a_real_platform",
    })
  );
  await assertSucceeds(getDoc(doc(viewer, "socialPages", "sp_1")));
  await assertSucceeds(getDoc(doc(viewer, "socialPages", "sp_tg")));
  await assertFails(getDoc(doc(anon, "socialPages", "sp_1")));

  // Viewer cannot edit or delete social page
  await assertFails(
    updateDoc(doc(viewer, "socialPages", "sp_1"), {
      autoPublishEnabled: false,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(deleteDoc(doc(viewer, "socialPages", "sp_1")));

  const draftPost = {
    pageId: "sp_1",
    pageLabel: "ZindaPakWatch YouTube",
    platform: "youtube",
    sourcePageUrl: "https://www.youtube.com/@zindapakwatch",
    title: "Tonight's Cinema Spotlight",
    caption: "Explore standalone Pakistani films now streaming on ZindaPakWatch.",
    hashtags: ["#ZindaPakWatch", "#Cinema"],
    callToAction: "Visit Official YouTube",
    relatedMovieTitle: "",
    publishTarget: "both",
    status: "draft",
    aiGenerated: true,
    modelUsed: "gemini-4-hydrogen",
    createdBy: "admin_1",
    publishedAt: null,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Non-admin cannot create AI post
  await assertFails(
    setDoc(doc(viewer, "socialAiPosts", "p_bad"), { ...draftPost, createdBy: "viewer_1" })
  );

  // Admin creates draft post; viewer CANNOT read drafts
  await assertSucceeds(setDoc(doc(admin1, "socialAiPosts", "p_1"), draftPost));
  await assertFails(getDoc(doc(viewer, "socialAiPosts", "p_1")));
  await assertSucceeds(getDoc(doc(admin1, "socialAiPosts", "p_1")));

  // Admin approves & publishes post; viewer CAN now read it, still cannot delete
  await assertSucceeds(
    updateDoc(doc(admin1, "socialAiPosts", "p_1"), {
      status: "published",
      publishedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(viewer, "socialAiPosts", "p_1")));
  await assertFails(deleteDoc(doc(viewer, "socialAiPosts", "p_1")));
  await assertSucceeds(deleteDoc(doc(admin1, "socialAiPosts", "p_1")));
});

test("AI handover policy, platform events, shorts sounds, and group rooms enforce zero-trust rules", async () => {
  const admin1 = dbFor("admin_1");
  const viewer = dbFor("viewer_1");
  const other = dbFor("viewer_2");
  const anon = testEnv.unauthenticatedContext().firestore();

  // Seed locked single admin
  await assertSucceeds(
    setDoc(doc(admin1, "appConfig", "adminPolicy"), {
      maxAdmins: 1,
      adminUids: ["admin_1"],
      storageProvider: "cloudflare_stream_r2_unlimited",
      hlsRequireSignedTokens: true,
      hlsStreamEnabled: true,
      hlsDefaultStreamUrl: "",
      serverStatus: "online",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // 1. aiHandoverPolicy: admin-only write, autoHandoverOnExitDisabled must be true
  const handoverPayload = {
    availabilityMode: "ai_handover_active",
    handoverActive: true,
    handoverMode: "supervised",
    authorizedAgentIds: ["guardian", "stream_ai"],
    adminContactPolicy: "friend_request_required",
    consentConfirmedAtMs: 1735000000000,
    lastStoppedAtMs: 0,
    autoHandoverOnExitDisabled: true,
    updatedBy: "admin_1",
    updatedAt: serverTimestamp(),
  };
  await assertFails(
    setDoc(doc(viewer, "appConfig", "aiHandoverPolicy"), { ...handoverPayload, updatedBy: "viewer_1" })
  );
  await assertFails(
    setDoc(doc(admin1, "appConfig", "aiHandoverPolicy"), { ...handoverPayload, autoHandoverOnExitDisabled: false })
  );
  await assertSucceeds(setDoc(doc(admin1, "appConfig", "aiHandoverPolicy"), handoverPayload));
  await assertSucceeds(getDoc(doc(viewer, "appConfig", "aiHandoverPolicy")));
  await assertFails(getDoc(doc(anon, "appConfig", "aiHandoverPolicy")));
  await assertFails(deleteDoc(doc(admin1, "appConfig", "aiHandoverPolicy")));

  // 2. platformEvents: admin-only write, strict optional HTTPS URL
  const validEvent = {
    title: "Lahore Dusk Premiere",
    description: "Watch party premiere for members.",
    eventType: "premiere",
    startAtMs: 1735000000000,
    endAtMs: 1735005400000,
    relatedMovieId: "movie_slot_01",
    streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
    hostName: "Admin",
    status: "scheduled",
    reminderCount: 0,
    createdBy: "admin_1",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(doc(viewer, "platformEvents", "evt_bad"), { ...validEvent, createdBy: "viewer_1" }));
  await assertFails(setDoc(doc(admin1, "platformEvents", "evt_http"), { ...validEvent, streamUrl: "http://insecure.example/live.m3u8" }));
  await assertSucceeds(setDoc(doc(admin1, "platformEvents", "evt_1"), validEvent));
  await assertSucceeds(getDoc(doc(viewer, "platformEvents", "evt_1")));

  // Event reminders: owner only
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "eventReminders", "evt_1"), {
      eventId: "evt_1",
      userId: "viewer_1",
      eventTitle: "Lahore Dusk Premiere",
      startAtMs: 1735000000000,
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(other, "users", "viewer_1", "eventReminders", "evt_1")));

  // 3. shortsSounds: copyright guard (original_only cannot set allowReuse = true)
  const validSound = {
    title: "Rainy Courtyard Ambience",
    creatorUid: "viewer_1",
    creatorName: "Viewer One",
    audioUrl: "https://cdn.example.com/audio.mp3",
    durationLabel: "0:30",
    category: "Ambience",
    licenseType: "original_only",
    allowReuse: false,
    attributionNote: "Creator original",
    usageCount: 0,
    isActive: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(doc(viewer, "shortsSounds", "snd_bad_reuse"), { ...validSound, allowReuse: true }));
  await assertFails(setDoc(doc(viewer, "shortsSounds", "snd_bad_http"), { ...validSound, audioUrl: "http://bad.example/a.mp3" }));
  await assertSucceeds(setDoc(doc(viewer, "shortsSounds", "snd_1"), validSound));
  await assertSucceeds(getDoc(doc(other, "shortsSounds", "snd_1")));
  await assertFails(deleteDoc(doc(other, "shortsSounds", "snd_1")));

  // Favorite sound: owner only
  await assertSucceeds(
    setDoc(doc(viewer, "users", "viewer_1", "favoriteSounds", "snd_1"), {
      soundId: "snd_1",
      title: "Rainy Courtyard Ambience",
      creatorName: "Viewer One",
      savedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(other, "users", "viewer_1", "favoriteSounds", "snd_1")));

  // 4. groupRooms & messages: public_invite join allowed, non-member cannot read messages
  await assertSucceeds(
    setDoc(doc(viewer, "groupRooms", "grp_1"), {
      name: "Pakistani Cinema Club",
      description: "Discuss films and Shorts.",
      privacy: "public_invite",
      ownerUid: "viewer_1",
      ownerName: "Viewer One",
      memberUids: ["viewer_1"],
      moderatorUids: ["viewer_1"],
      lastMessagePreview: "",
      lastSenderName: "",
      isMutedByDefault: false,
      isActive: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(other, "groupRooms", "grp_1", "messages", "m1")));
  await assertSucceeds(
    updateDoc(doc(other, "groupRooms", "grp_1"), {
      memberUids: ["viewer_1", "viewer_2"],
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(other, "groupRooms", "grp_1", "messages", "m1"), {
      roomId: "grp_1",
      senderUid: "viewer_2",
      senderName: "Viewer Two",
      text: "Hello everyone!",
      replyToId: "",
      sharedLink: "",
      pinned: false,
      reactions: {},
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDoc(doc(viewer, "groupRooms", "grp_1", "messages", "m1")));
});





