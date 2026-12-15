const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();

// Deployed in Delhi (asia-south2) to match Firestore location for lowest India latency.
setGlobalOptions({ region: "asia-south2" });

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

/**
 * Executes the actual data or account deletion using Firebase Admin SDK.
 * Cleans both the readable `users/{email}` doc and any legacy `users/{uid}` doc,
 * and revokes refresh tokens before deleting Firebase Auth so active devices are
 * immediately invalidated on reload / token refresh.
 */
async function executeDeletion(uid, userKey, type) {
  const db = admin.firestore();
  const keysToDelete = Array.from(new Set([userKey, uid].filter(Boolean)));

  if (type === "DATA") {
    for (const key of keysToDelete) {
      await db.recursiveDelete(db.collection("users").doc(key).collection("plots"));
    }
  } else if (type === "ACCOUNT") {
    for (const key of keysToDelete) {
      await db.recursiveDelete(db.collection("users").doc(key));
    }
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
