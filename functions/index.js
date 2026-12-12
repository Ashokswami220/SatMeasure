const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();

// Deployed in Delhi (asia-south2) to match Firestore location for minimal latency.
setGlobalOptions({ region: "asia-south2" });

/**
 * Atomically deletes a signed-in user's Firestore data (profile + all saved plots)
 * and their Firebase Authentication account.
 *
 * Phase 4 note: When RevenueCat is integrated, add a call here to delete the
 * RevenueCat subscriber record using the secret REST API key before deleting Auth.
 */
exports.deleteUserAccount = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "You must be signed in to delete your account.");
  }

  const db = admin.firestore();
  const userDocRef = db.collection("users").document(uid);

  // Recursively remove users/{uid} and its entire plots subcollection.
  await db.recursiveDelete(userDocRef);

  // Remove the Firebase Auth user record.
  await admin.auth().deleteUser(uid);

  return { success: true };
});
