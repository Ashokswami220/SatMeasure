const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { setGlobalOptions } = require("firebase-functions/v2");
const crypto = require("crypto");
const admin = require("firebase-admin");

admin.initializeApp();

// Deployed in Delhi (asia-south2) to match Firestore location for lowest India latency.
setGlobalOptions({ region: "asia-south2" });

const referralFunctions = require("./referral");

const SUPER_ADMIN_EMAILS = new Set(["swamiashok2228@gmail.com"]);
const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

function isSuperAdminAuth(auth) {
  if (!auth?.token?.email || auth.token.email_verified !== true) return false;
  return SUPER_ADMIN_EMAILS.has(String(auth.token.email).toLowerCase());
}

function resolveUserKey(email, uid) {
  const normalized = String(email || "").trim().toLowerCase();
  return normalized || uid;
}

function safeTimingEqual(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

/**
 * Deletes the RevenueCat subscriber record if a secret v1 API key is configured.
 */
async function deleteRevenueCatSubscriberIfConfigured(userKey) {
  const secretKey = process.env.REVENUECAT_SECRET_API_KEY;
  if (!secretKey || !userKey) return;
  try {
    const res = await fetch(
      `https://api.revenuecat.com/v1/subscribers/${encodeURIComponent(userKey)}`,
      {
        method: "DELETE",
        headers: {
          Authorization: `Bearer ${secretKey}`,
        },
      }
    );
    if (!res.ok && res.status !== 404) {
      console.warn(`RevenueCat subscriber delete returned ${res.status} for ${userKey}`);
    }
  } catch (err) {
    console.warn(`RevenueCat subscriber delete error for ${userKey}:`, err);
  }
}

/**
 * Executes the actual data or account deletion using Firebase Admin SDK.
 * Cleans both the readable `users/{email}` doc and any legacy `users/{uid}` doc,
 * deletes the RevenueCat subscriber record (if configured), and revokes refresh
 * tokens before deleting Firebase Auth.
 */
async function executeDeletion(uid, userKey, type) {
  const db = admin.firestore();
  const keysToDelete = Array.from(new Set([userKey, uid].filter(Boolean)));

  if (type === "DATA") {
    for (const key of keysToDelete) {
      await db.recursiveDelete(db.collection("users").doc(key).collection("plots"));
    }
  } else if (type === "ACCOUNT") {
    await referralFunctions.cleanupReferralDataOnAccountDeletion(db, userKey, uid);
    for (const key of keysToDelete) {
      await db.recursiveDelete(db.collection("users").doc(key));
    }
    await deleteRevenueCatSubscriberIfConfigured(userKey);
    try {
      await admin.auth().revokeRefreshTokens(uid);
      await admin.auth().deleteUser(uid);
    } catch (err) {
      if (err.code !== "auth/user-not-found") {
        throw err;
      }
    }
  }
}

/**
 * RevenueCat Webhook -> Firestore server-only entitlement sync (`users/{email}`).
 * Configure this URL in RevenueCat Dashboard -> Integrations -> Webhooks with the
 * Authorization header matching `REVENUECAT_WEBHOOK_AUTH` from `functions/.env`.
 */
exports.revenueCatWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method Not Allowed" });
    return;
  }

  const expectedAuth = process.env.REVENUECAT_WEBHOOK_AUTH;
  const incomingAuth = req.get("authorization") || "";
  if (!expectedAuth || !safeTimingEqual(incomingAuth, expectedAuth)) {
    res.status(401).json({ error: "Unauthorized" });
    return;
  }

  const event = req.body?.event;
  if (!event || !event.type) {
    res.status(400).json({ error: "Missing event payload" });
    return;
  }

  const eventType = String(event.type).toUpperCase();
  if (eventType === "TEST") {
    res.status(200).json({ ok: true, test: true });
    return;
  }

  const emailAttr = event.subscriber_attributes?.$email?.value;
  const rawAppUserId = event.app_user_id || event.original_app_user_id || "";
  const candidateKey = String(emailAttr || rawAppUserId).trim().toLowerCase();

  if (!candidateKey || candidateKey.startsWith("$rcanonymousid:")) {
    console.warn(`Skipping anonymous/empty RevenueCat event ${eventType}: ${rawAppUserId}`);
    res.status(200).json({ ok: true, skipped: "anonymous_user" });
    return;
  }

  const db = admin.firestore();
  const userRef = db.collection("users").doc(candidateKey);
  const productId = String(event.product_id || "");
  const store = String(event.store || "");
  const expirationMs = typeof event.expiration_at_ms === "number" ? event.expiration_at_ms : null;
  const cancelReason = String(event.cancel_reason || "").toUpperCase();
  const isLifetimeProduct =
    productId.toLowerCase().includes("lifetime") ||
    (eventType === "NON_RENEWING_PURCHASE" && expirationMs === null);

  const nowTs = admin.firestore.Timestamp.now();

  try {
    if (
      eventType === "INITIAL_PURCHASE" ||
      eventType === "RENEWAL" ||
      eventType === "UNCANCELLATION" ||
      eventType === "PRODUCT_CHANGE" ||
      eventType === "NON_RENEWING_PURCHASE"
    ) {
      const plan = isLifetimeProduct ? "lifetime" : "pro";
      const proExpiresAt =
        !isLifetimeProduct && expirationMs !== null
          ? admin.firestore.Timestamp.fromMillis(expirationMs)
          : null;

      await userRef.set(
        {
          plan,
          proExpiresAt,
          revenueCatProductId: productId,
          revenueCatStore: store,
          billingUpdatedAt: nowTs,
        },
        { merge: true }
      );
    } else if (
      eventType === "EXPIRATION" ||
      eventType === "REFUND" ||
      eventType === "REVOCATION"
    ) {
      // Never delete saved plots on expiry/refund — only downgrade plan to "free".
      await userRef.set(
        {
          plan: "free",
          proExpiresAt: null,
          revenueCatProductId: productId,
          billingUpdatedAt: nowTs,
        },
        { merge: true }
      );
    } else if (eventType === "CANCELLATION") {
      // Refund / revocation by Google Play or support revokes immediately;
      // normal user auto-renew cancellation keeps Pro until `expirationMs`.
      const isRevoked =
        cancelReason === "CUSTOMER_SUPPORT" ||
        cancelReason === "DEVELOPER_INITIATED" ||
        (expirationMs !== null && expirationMs <= Date.now());

      if (isRevoked) {
        await userRef.set(
          {
            plan: "free",
            proExpiresAt: null,
            billingUpdatedAt: nowTs,
          },
          { merge: true }
        );
      } else if (expirationMs !== null) {
        await userRef.set(
          {
            plan: "pro",
            proExpiresAt: admin.firestore.Timestamp.fromMillis(expirationMs),
            billingUpdatedAt: nowTs,
          },
          { merge: true }
        );
      }
    } else if (eventType === "BILLING_ISSUE") {
      await userRef.set(
        {
          billingIssueDetectedAt: nowTs,
          billingUpdatedAt: nowTs,
        },
        { merge: true }
      );
    }

    res.status(200).json({ ok: true, userKey: candidateKey, eventType });
  } catch (err) {
    console.error(`Failed processing RevenueCat event ${eventType} for ${candidateKey}:`, err);
    res.status(500).json({ error: "Internal Server Error" });
  }
});

/**
 * Called by a signed-in user to submit a DATA or ACCOUNT deletion request.
 * Auto-approval occurs silently after 7 days if super admin takes no action.
 */
exports.submitDeletionRequest = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "You must be signed in to submit a deletion request.");
  }

  const type = String(request.data?.type || "").toUpperCase();
  if (type !== "DATA" && type !== "ACCOUNT") {
    throw new HttpsError("invalid-argument", "type must be DATA or ACCOUNT.");
  }

  const source = String(request.data?.source || "android");
  const db = admin.firestore();
  const userRecord = await admin.auth().getUser(uid);
  const userKey = resolveUserKey(userRecord.email, uid);

  const plotsCountSnap = await db.collection("users").doc(userKey).collection("plots").count().get();
  const plotCount = plotsCountSnap.data().count || 0;

  const nowMs = Date.now();
  const requestId = `${userKey}_${type}`;
  const reqRef = db.collection("deletionRequests").doc(requestId);

  await reqRef.set({
    id: requestId,
    uid,
    userKey,
    userEmail: userRecord.email || "",
    userName: userRecord.displayName || "",
    type,
    status: "PENDING",
    plotCount,
    source,
    requestedAt: admin.firestore.Timestamp.fromMillis(nowMs),
    autoApproveAt: admin.firestore.Timestamp.fromMillis(nowMs + SEVEN_DAYS_MS),
    adminNote: "",
    resolvedAt: null,
    resolvedBy: null,
  });

  return { success: true, requestId };
});

/**
 * Allows a signed-in user to cancel their own PENDING deletion request before it is processed.
 */
exports.cancelDeletionRequest = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }

  const type = String(request.data?.type || "").toUpperCase();
  if (type !== "DATA" && type !== "ACCOUNT") {
    throw new HttpsError("invalid-argument", "type must be DATA or ACCOUNT.");
  }

  const db = admin.firestore();
  const userRecord = await admin.auth().getUser(uid);
  const userKey = resolveUserKey(userRecord.email, uid);
  const requestId = `${userKey}_${type}`;
  const reqRef = db.collection("deletionRequests").doc(requestId);
  const snap = await reqRef.get();

  if (!snap.exists || snap.data()?.status !== "PENDING") {
    return { success: true, alreadyResolved: true };
  }

  await reqRef.update({
    status: "CANCELLED",
    resolvedAt: admin.firestore.Timestamp.now(),
    resolvedBy: userKey,
  });

  return { success: true };
});

/**
 * Super Admin endpoint (used by satmeasure.pixxelight.com/adminosuper) to immediately APPROVE or REJECT
 * a pending deletion request.
 */
exports.adminReviewDeletionRequest = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const requestId = String(request.data?.requestId || "").trim();
  const action = String(request.data?.action || "").toUpperCase();
  const adminNote = String(request.data?.adminNote || "").trim().slice(0, 300);

  if (!requestId || (action !== "APPROVE" && action !== "REJECT")) {
    throw new HttpsError("invalid-argument", "Provide requestId and action (APPROVE or REJECT).");
  }

  const db = admin.firestore();
  const reqRef = db.collection("deletionRequests").doc(requestId);
  const snap = await reqRef.get();

  if (!snap.exists) {
    throw new HttpsError("not-found", "Deletion request not found.");
  }

  const data = snap.data();
  if (data.status !== "PENDING") {
    throw new HttpsError("failed-precondition", `Request is already ${data.status}.`);
  }

  const adminEmail = request.auth.token.email;
  const userKey = resolveUserKey(data.userEmail || data.userKey, data.uid);

  if (action === "APPROVE") {
    await executeDeletion(data.uid, userKey, data.type);
    await reqRef.update({
      status: "APPROVED",
      adminNote,
      resolvedAt: admin.firestore.Timestamp.now(),
      resolvedBy: adminEmail,
    });
    return { success: true, status: "APPROVED" };
  } else {
    await reqRef.update({
      status: "REJECTED",
      adminNote,
      resolvedAt: admin.firestore.Timestamp.now(),
      resolvedBy: adminEmail,
    });
    return { success: true, status: "REJECTED" };
  }
});

/**
 * Runs automatically every 6 hours (IST). Any PENDING request whose 7-day window has passed
 * without Super Admin action is automatically approved and executed.
 */
exports.processExpiredDeletionRequests = onSchedule(
  {
    schedule: "every 6 hours",
    timeZone: "Asia/Kolkata",
  },
  async () => {
    const db = admin.firestore();
    const now = admin.firestore.Timestamp.now();

    const expiredSnap = await db
      .collection("deletionRequests")
      .where("status", "==", "PENDING")
      .where("autoApproveAt", "<=", now)
      .limit(100)
      .get();

    for (const doc of expiredSnap.docs) {
      const data = doc.data();
      const userKey = resolveUserKey(data.userEmail || data.userKey, data.uid);
      try {
        await executeDeletion(data.uid, userKey, data.type);
        await doc.ref.update({
          status: "AUTO_APPROVED",
          resolvedAt: admin.firestore.Timestamp.now(),
          resolvedBy: "system_7d_auto",
        });
      } catch (err) {
        console.error(`Failed auto-approving ${doc.id}:`, err);
      }
    }
  }
);

const PUSH_AUDIENCE_TOPICS = {
  ALL: "all_users",
  FREE_ONLY: "free_users",
  PRO_ONLY: "pro_users",
};

const VALID_PUSH_ACTIONS = new Set([
  "OPEN_HOME",
  "OPEN_PAYWALL",
  "OPEN_SAVED",
  "OPEN_REFERRAL",
  "OPEN_URL",
]);

/**
 * Super Admin FCM Topic Broadcast (100% free via Firebase Cloud Messaging topics).
 * Supports Seasonal / Festival Discount Blasts and Major Feature / State-Unit Launches
 * targeted to All Users (`all_users`), Free Users (`free_users`), or Paid Users (`pro_users`).
 */
exports.adminSendPushNotification = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const title = String(request.data?.title || "").trim().slice(0, 100);
  const body = String(request.data?.body || "").trim().slice(0, 300);
  const audience = String(request.data?.audience || "ALL").trim().toUpperCase();
  const action = String(request.data?.action || "OPEN_HOME").trim().toUpperCase();
  const plan = String(request.data?.plan || "").trim().toUpperCase();
  const externalUrl = String(request.data?.externalUrl || "").trim().slice(0, 500);
  const offeringId = String(request.data?.offeringId || "").trim().slice(0, 100);
  const rawDiscount = Number(request.data?.discountPercent || 0);
  const discountPercent = Number.isFinite(rawDiscount)
    ? Math.max(0, Math.min(95, Math.round(rawDiscount)))
    : 0;

  if (!title || !body) {
    throw new HttpsError("invalid-argument", "Title and message body are required.");
  }

  const topic = PUSH_AUDIENCE_TOPICS[audience];
  if (!topic) {
    throw new HttpsError("invalid-argument", "audience must be ALL, FREE_ONLY, or PRO_ONLY.");
  }

  if (!VALID_PUSH_ACTIONS.has(action)) {
    throw new HttpsError("invalid-argument", "Invalid tap action.");
  }

  if (
    action === "OPEN_URL" &&
    !externalUrl.startsWith("https://") &&
    !externalUrl.startsWith("http://")
  ) {
    throw new HttpsError("invalid-argument", "External URL must start with https:// or http://");
  }

  // High-priority data-only FCM payload ensures PinPlotFirebaseMessagingService.onMessageReceived
  // always runs in BOTH foreground and background so every notification renders the full-color
  // PinPlot app logo (large icon), emerald status-bar silhouette, and exact deep-link tap routing.
  const message = {
    topic,
    data: {
      title,
      body,
      action,
      plan,
      externalUrl,
      discountPercent: String(discountPercent),
      offeringId,
    },
    android: {
      priority: "high",
    },
  };

  const messageId = await admin.messaging().send(message);

  const db = admin.firestore();
  await db.collection("pushNotificationLogs").add({
    title,
    body,
    audience,
    topic,
    action,
    plan,
    externalUrl,
    discountPercent,
    offeringId,
    messageId,
    sentBy: request.auth.token.email || "",
    sentAt: admin.firestore.Timestamp.now(),
  });

  return { success: true, messageId, topic };
});

// Pixxel Coins & Referral Program Cloud Functions
exports.getOrCreateReferralProfile = referralFunctions.getOrCreateReferralProfile;
exports.claimReferral = referralFunctions.claimReferral;
exports.onPlotCreatedForReferral = referralFunctions.onPlotCreatedForReferral;
exports.confirmPendingReferrals = referralFunctions.confirmPendingReferrals;
exports.redeemCoinsForPro = referralFunctions.redeemCoinsForPro;
exports.requestCoinWithdrawal = referralFunctions.requestCoinWithdrawal;
exports.adminReviewPayoutRequest = referralFunctions.adminReviewPayoutRequest;
exports.adminAdjustUserCoins = referralFunctions.adminAdjustUserCoins;
exports.adminRevokeReferral = referralFunctions.adminRevokeReferral;
exports.adminConfirmDueReferrals = referralFunctions.adminConfirmDueReferrals;
exports.adminGetReferralOverview = referralFunctions.adminGetReferralOverview;
exports.adminLookupReferralUser = referralFunctions.adminLookupReferralUser;
