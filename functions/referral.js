const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const crypto = require("crypto");
const admin = require("firebase-admin");

const SUPER_ADMIN_EMAILS = new Set(["swamiashok2228@gmail.com"]);
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const CODE_LENGTH = 8;
const ONE_HOUR_MS = 60 * 60 * 1000;
const ONE_DAY_MS = 24 * ONE_HOUR_MS;
const IST_OFFSET_MS = 5.5 * ONE_HOUR_MS;

const DEFAULT_PRO_CATALOG = [
  { id: "pro_7d", label: "7 Days Pro", days: 7, coins: 100, enabled: true },
  { id: "pro_30d", label: "30 Days Pro", days: 30, coins: 300, enabled: true },
  { id: "pro_365d", label: "1 Year Pro", days: 365, coins: 2500, enabled: true },
];

const DEFAULT_REFERRAL_CONFIG = {
  enabled: true,
  coinsPerRupee: 10,
  referrerReward: 50,
  inviteeReward: 50,
  holdHours: 24,
  monthlyCapPerUser: 20,
  minAccountAgeDays: 7,
  minWithdrawCoins: 1000,
  withdrawalsEnabled: false,
  withdrawalCountries: ["IN"],
  referralCountries: [], // Empty = all countries allowed
  payoutWindowText: "within 3-5 business days",
  proCatalog: DEFAULT_PRO_CATALOG,
};

function isSuperAdminAuth(auth) {
  if (!auth?.token?.email || auth.token.email_verified !== true) return false;
  return SUPER_ADMIN_EMAILS.has(String(auth.token.email).toLowerCase());
}

function resolveUserKey(email, uid) {
  const normalized = String(email || "").trim().toLowerCase();
  return normalized || uid;
}

function normalizeReferralCode(raw) {
  return String(raw || "")
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, "")
    .slice(0, 16);
}

function normalizeCountry(raw) {
  const code = String(raw || "").trim().toUpperCase();
  if (!/^[A-Z]{2}$/.test(code) || code === "ZZ" || code === "XX") return "";
  return code;
}

function detectRequestCountry(rawRequest, fallbackClientCountry = "") {
  const headers = rawRequest?.headers || {};
  const candidates = [
    headers["x-appengine-country"],
    headers["cf-ipcountry"],
    headers["x-vercel-ip-country"],
    headers["x-country-code"],
  ];
  for (const c of candidates) {
    const normalized = normalizeCountry(c);
    if (normalized) return normalized;
  }
  return normalizeCountry(fallbackClientCountry);
}

function generateRandomCode() {
  const bytes = crypto.randomBytes(CODE_LENGTH);
  let out = "PP";
  for (let i = 0; i < CODE_LENGTH - 2; i++) {
    out += CODE_ALPHABET[bytes[i] % CODE_ALPHABET.length];
  }
  return out;
}

function sanitizeProCatalog(raw) {
  if (!Array.isArray(raw) || raw.length === 0) return DEFAULT_PRO_CATALOG;
  const cleaned = raw
    .map((item) => {
      const id = String(item?.id || "").trim().slice(0, 40);
      const label = String(item?.label || "").trim().slice(0, 60);
      const days = Math.max(1, Math.min(3650, Math.round(Number(item?.days || 0))));
      const coins = Math.max(1, Math.round(Number(item?.coins || 0)));
      const enabled = item?.enabled !== false;
      if (!id || !label || !Number.isFinite(days) || !Number.isFinite(coins)) return null;
      return { id, label, days, coins, enabled };
    })
    .filter(Boolean);
  return cleaned.length > 0 ? cleaned : DEFAULT_PRO_CATALOG;
}

async function getReferralConfig(db) {
  const snap = await db.collection("appConfig").doc("referral").get();
  if (!snap.exists) {
    return { ...DEFAULT_REFERRAL_CONFIG };
  }
  const d = snap.data() || {};
  const coinsPerRupee = Math.max(1, Math.round(Number(d.coinsPerRupee ?? DEFAULT_REFERRAL_CONFIG.coinsPerRupee)));
  const referrerReward = Math.max(0, Math.round(Number(d.referrerReward ?? DEFAULT_REFERRAL_CONFIG.referrerReward)));
  const inviteeReward = Math.max(0, Math.round(Number(d.inviteeReward ?? DEFAULT_REFERRAL_CONFIG.inviteeReward)));
  const holdHours = Math.max(0, Math.min(720, Math.round(Number(d.holdHours ?? DEFAULT_REFERRAL_CONFIG.holdHours))));
  const monthlyCapPerUser = Math.max(1, Math.round(Number(d.monthlyCapPerUser ?? DEFAULT_REFERRAL_CONFIG.monthlyCapPerUser)));
  const minAccountAgeDays = Math.max(0, Math.round(Number(d.minAccountAgeDays ?? DEFAULT_REFERRAL_CONFIG.minAccountAgeDays)));
  const minWithdrawCoins = Math.max(coinsPerRupee, Math.round(Number(d.minWithdrawCoins ?? DEFAULT_REFERRAL_CONFIG.minWithdrawCoins)));

  const withdrawalCountries = Array.isArray(d.withdrawalCountries)
    ? d.withdrawalCountries.map(normalizeCountry).filter(Boolean)
    : DEFAULT_REFERRAL_CONFIG.withdrawalCountries;
  const referralCountries = Array.isArray(d.referralCountries)
    ? d.referralCountries.map(normalizeCountry).filter(Boolean)
    : DEFAULT_REFERRAL_CONFIG.referralCountries;

  return {
    enabled: d.enabled !== false,
    coinsPerRupee,
    referrerReward,
    inviteeReward,
    holdHours,
    monthlyCapPerUser,
    minAccountAgeDays,
    minWithdrawCoins,
    withdrawalsEnabled: d.withdrawalsEnabled === true,
    withdrawalCountries: withdrawalCountries.length > 0 ? withdrawalCountries : ["IN"],
    referralCountries,
    payoutWindowText: String(d.payoutWindowText || DEFAULT_REFERRAL_CONFIG.payoutWindowText).trim().slice(0, 120),
    proCatalog: sanitizeProCatalog(d.proCatalog),
  };
}

function defaultWalletSummary() {
  return {
    balance: 0,
    held: 0,
    pendingCoins: 0,
    lifetimeEarned: 0,
    lifetimeRedeemedPro: 0,
    lifetimeWithdrawnCoins: 0,
    lifetimeWithdrawnRupees: 0,
    referralCount: 0,
    pendingReferralCount: 0,
  };
}

function startOfCurrentIstMonthTimestamp(nowMs = Date.now()) {
  const istNow = new Date(nowMs + IST_OFFSET_MS);
  const year = istNow.getUTCFullYear();
  const month = istNow.getUTCMonth();
  const istStartUtcMs = Date.UTC(year, month, 1, 0, 0, 0, 0) - IST_OFFSET_MS;
  return admin.firestore.Timestamp.fromMillis(istStartUtcMs);
}

function timestampToMs(val) {
  if (!val) return null;
  if (typeof val === "number") return val;
  if (typeof val.toMillis === "function") return val.toMillis();
  if (typeof val._seconds === "number") return val._seconds * 1000;
  return null;
}

function serializeReferralDoc(doc) {
  if (!doc) return null;
  const d = doc.data ? doc.data() : doc;
  const steps = d.steps || {};
  return {
    id: doc.id || d.id || "",
    referrerKey: d.referrerKey || "",
    referrerEmail: d.referrerEmail || "",
    referrerName: d.referrerName || "",
    referrerCode: d.referrerCode || "",
    inviteeKey: d.inviteeKey || "",
    inviteeEmail: d.inviteeEmail || "",
    inviteeName: d.inviteeName || "",
    source: d.source || "",
    status: d.status || "",
    rejectionReason: d.rejectionReason || "",
    country: d.country || "",
    deviceHash: d.deviceHash || "",
    playIntegrityStatus: d.playIntegrityStatus || "",
    referrerRewardCoins: Number(d.referrerRewardCoins || 0),
    inviteeRewardCoins: Number(d.inviteeRewardCoins || 0),
    steps: {
      linkOpenedAt: timestampToMs(steps.linkOpenedAt),
      installedAt: timestampToMs(steps.installedAt),
      signedInAt: timestampToMs(steps.signedInAt),
      firstPlotSavedAt: timestampToMs(steps.firstPlotSavedAt),
      holdEndsAt: timestampToMs(steps.holdEndsAt),
      creditedAt: timestampToMs(steps.creditedAt),
      rejectedAt: timestampToMs(steps.rejectedAt),
    },
    createdAt: timestampToMs(d.createdAt),
    updatedAt: timestampToMs(d.updatedAt),
  };
}

/**
 * Best-effort RevenueCat promotional entitlement sync when REVENUECAT_SECRET_API_KEY is set.
 * Firestore `users/{userKey}.plan` + `proExpiresAt` is already updated atomically inside the
 * redemption transaction so Android unlocks Pro immediately even without the secret key.
 */
async function grantRevenueCatPromotionalIfConfigured(userKey, endTimeMs) {
  const secretKey = process.env.REVENUECAT_SECRET_API_KEY;
  if (!secretKey || !userKey) return { synced: false, reason: "no_secret_key" };
  try {
    const res = await fetch(
      `https://api.revenuecat.com/v1/subscribers/${encodeURIComponent(userKey)}/entitlements/pro/promotional`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${secretKey}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          end_time_ms: endTimeMs,
        }),
      }
    );
    if (!res.ok) {
      console.warn(`RevenueCat promo grant returned ${res.status} for ${userKey}`);
      return { synced: false, status: res.status };
    }
    return { synced: true };
  } catch (err) {
    console.warn(`RevenueCat promo grant error for ${userKey}:`, err);
    return { synced: false, reason: "network_error" };
  }
}

async function sendDirectUserPush(db, userKey, title, body, action = "OPEN_REFERRAL") {
  try {
    const userSnap = await db.collection("users").doc(userKey).get();
    const token = String(userSnap.data()?.fcmToken || "").trim();
    if (!token) return false;
    await admin.messaging().send({
      token,
      data: {
        title,
        body,
        action,
      },
      android: {
        priority: "high",
      },
    });
    return true;
  } catch (err) {
    console.warn(`Direct push failed for ${userKey}:`, err.message || err);
    return false;
  }
}

/**
 * Ensures the signed-in user has a unique referral code, initialized wallet summary,
 * and returns server-detected country + whether they already claimed a referral.
 */
exports.getOrCreateReferralProfile = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in required to access Pixxel Coins.");
  }

  const db = admin.firestore();
  const userRecord = await admin.auth().getUser(uid);
  const userKey = resolveUserKey(userRecord.email, uid);
  const deviceHash = String(request.data?.deviceHash || "").trim().slice(0, 128);
  const clientCountry = String(request.data?.clientCountry || "").trim();
  const detectedCountry = detectRequestCountry(request.rawRequest, clientCountry);
  const nowTs = admin.firestore.Timestamp.now();

  const userRef = db.collection("users").doc(userKey);
  const walletRef = userRef.collection("wallet").doc("summary");

  let referralCode = "";
  let referredByCode = "";

  // Attempt up to 6 times in the vanishingly rare case of random code collision
  for (let attempt = 0; attempt < 6; attempt++) {
    const candidateCode = generateRandomCode();
    const codeRef = db.collection("referralCodes").doc(candidateCode);

    const txResult = await db.runTransaction(async (tx) => {
      const userSnap = await tx.get(userRef);
      const walletSnap = await tx.get(walletRef);
      const userData = userSnap.exists ? userSnap.data() || {} : {};

      let existingCode = normalizeReferralCode(userData.referralCode);
      if (!existingCode) {
        const codeSnap = await tx.get(codeRef);
        if (codeSnap.exists) {
          return { retry: true };
        }
        existingCode = candidateCode;
        tx.set(codeRef, {
          code: existingCode,
          ownerKey: userKey,
          ownerUid: uid,
          ownerEmail: userRecord.email || "",
          ownerName: userRecord.displayName || "",
          createdAt: nowTs,
        });
      }

      const authCreatedMs = userRecord.metadata?.creationTime
        ? Date.parse(userRecord.metadata.creationTime)
        : Date.now();
      const userUpdates = {
        uid,
        email: userRecord.email || "",
        displayName: userRecord.displayName || "",
        referralCode: existingCode,
        updatedAt: nowTs,
      };
      if (!userData.createdAt) {
        userUpdates.createdAt = admin.firestore.Timestamp.fromMillis(
          Number.isFinite(authCreatedMs) ? authCreatedMs : Date.now()
        );
      }
      if (deviceHash && !userData.firstDeviceHash) {
        userUpdates.firstDeviceHash = deviceHash;
      }
      if (detectedCountry && !userData.country) {
        userUpdates.country = detectedCountry;
      }

      tx.set(userRef, userUpdates, { merge: true });

      if (!walletSnap.exists) {
        tx.set(walletRef, {
          ...defaultWalletSummary(),
          updatedAt: nowTs,
        });
      }

      return {
        retry: false,
        referralCode: existingCode,
        referredByCode: String(userData.referredByCode || ""),
      };
    });

    if (!txResult.retry) {
      referralCode = txResult.referralCode;
      referredByCode = txResult.referredByCode;
      break;
    }
  }

  if (!referralCode) {
    throw new HttpsError("internal", "Could not allocate referral code. Please retry.");
  }

  // Record device visibility (does NOT mark rewardClaimed; only tracks multi-account presence)
  if (deviceHash) {
    const devRef = db.collection("referralDevices").doc(deviceHash);
    await db.runTransaction(async (tx) => {
      const devSnap = await tx.get(devRef);
      if (!devSnap.exists) {
        tx.set(devRef, {
          deviceHash,
          firstUserKey: userKey,
          firstUid: uid,
          rewardClaimed: false,
          claimedByKey: "",
          accountKeys: [userKey],
          accountCount: 1,
          firstSeenAt: nowTs,
          lastSeenAt: nowTs,
        });
      } else {
        const d = devSnap.data() || {};
        const existingKeys = Array.isArray(d.accountKeys) ? d.accountKeys : [];
        const nextKeys = existingKeys.includes(userKey)
          ? existingKeys
          : [...existingKeys, userKey];
        tx.update(devRef, {
          accountKeys: nextKeys,
          accountCount: nextKeys.length,
          lastSeenAt: nowTs,
        });
      }
    });
  }

  const ownRefSnap = await db.collection("referrals").doc(userKey).get();

  return {
    userKey,
    referralCode,
    shareUrl: `https://pinplot.pixxelight.com/r/${referralCode}`,
    referredByCode,
    hasReferralRecord: ownRefSnap.exists,
    ownReferralStatus: ownRefSnap.exists ? String(ownRefSnap.data()?.status || "") : "",
    country: detectedCountry,
  };
});

/**
 * Claims a referral code (either automatically via Play Install Referrer / Deep Link
 * or manually via the "Have a referral code?" field).
 * Enforces strict one-reward-per-device, anti-self-referral, country allowlist, and monthly cap.
 */
exports.claimReferral = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in required to claim a referral code.");
  }

  const code = normalizeReferralCode(request.data?.code);
  if (!code || code.length < 4) {
    throw new HttpsError("invalid-argument", "Please enter a valid referral code.");
  }

  const sourceRaw = String(request.data?.source || "MANUAL_CODE").trim().toUpperCase();
  const source = ["AUTO_INSTALL_REFERRER", "DEEP_LINK", "MANUAL_CODE"].includes(sourceRaw)
    ? sourceRaw
    : "MANUAL_CODE";
  const deviceHash = String(request.data?.deviceHash || "").trim().slice(0, 128);
  const playIntegrityStatus = String(request.data?.playIntegrityStatus || "UNCHECKED").trim().slice(0, 64);
  const linkOpenedAtMs = Number(request.data?.linkOpenedAtMs || 0);
  const installedAtMs = Number(request.data?.installedAtMs || 0);
  const clientCountry = String(request.data?.clientCountry || "").trim();
  const country = detectRequestCountry(request.rawRequest, clientCountry);

  const db = admin.firestore();
  const config = await getReferralConfig(db);
  if (!config.enabled) {
    throw new HttpsError("failed-precondition", "The referral program is currently paused.");
  }

  const userRecord = await admin.auth().getUser(uid);
  const inviteeKey = resolveUserKey(userRecord.email, uid);

  const codeSnap = await db.collection("referralCodes").doc(code).get();
  if (!codeSnap.exists) {
    throw new HttpsError("not-found", "Referral code not found. Please double-check and try again.");
  }
  const codeData = codeSnap.data() || {};
  const referrerKey = String(codeData.ownerKey || "").trim().toLowerCase();
  const referrerUid = String(codeData.ownerUid || "");

  if (!referrerKey) {
    throw new HttpsError("not-found", "Invalid referral code owner.");
  }

  // Check if invitee already saved at least 1 plot before entering code
  const existingPlotsSnap = await db
    .collection("users")
    .doc(inviteeKey)
    .collection("plots")
    .limit(1)
    .get();
  const alreadySavedPlot = !existingPlotsSnap.empty;

  // Check monthly cap for referrer (confirmed + pending_hold this IST month)
  const monthStartTs = startOfCurrentIstMonthTimestamp();
  const [monthlyConfirmedSnap, monthlyPendingSnap] = await Promise.all([
    db
      .collection("referrals")
      .where("referrerKey", "==", referrerKey)
      .where("status", "==", "CONFIRMED")
      .where("createdAt", ">=", monthStartTs)
      .count()
      .get(),
    db
      .collection("referrals")
      .where("referrerKey", "==", referrerKey)
      .where("status", "==", "PENDING_HOLD")
      .where("createdAt", ">=", monthStartTs)
      .count()
      .get(),
  ]);
  const monthlyCount =
    (monthlyConfirmedSnap.data().count || 0) + (monthlyPendingSnap.data().count || 0);

  const nowMs = Date.now();
  const nowTs = admin.firestore.Timestamp.fromMillis(nowMs);
  const holdEndsTs = admin.firestore.Timestamp.fromMillis(nowMs + config.holdHours * ONE_HOUR_MS);

  const referralRef = db.collection("referrals").doc(inviteeKey);
  const inviteeUserRef = db.collection("users").doc(inviteeKey);
  const referrerUserRef = db.collection("users").doc(referrerKey);
  const inviteeWalletRef = inviteeUserRef.collection("wallet").doc("summary");
  const referrerWalletRef = referrerUserRef.collection("wallet").doc("summary");
  const deviceRef = deviceHash ? db.collection("referralDevices").doc(deviceHash) : null;

  const outcome = await db.runTransaction(async (tx) => {
    const existingRefSnap = await tx.get(referralRef);
    if (existingRefSnap.exists) {
      const existing = existingRefSnap.data() || {};
      return {
        alreadyClaimed: true,
        status: existing.status || "ATTRIBUTED",
        rejectionReason: existing.rejectionReason || "",
      };
    }

    const [referrerSnap, inviteeSnap, deviceSnap, referrerWalletSnap, inviteeWalletSnap] =
      await Promise.all([
        tx.get(referrerUserRef),
        tx.get(inviteeUserRef),
        deviceRef ? tx.get(deviceRef) : Promise.resolve(null),
        tx.get(referrerWalletRef),
        tx.get(inviteeWalletRef),
      ]);

    const referrerData = referrerSnap.exists ? referrerSnap.data() || {} : {};
    const deviceData = deviceSnap && deviceSnap.exists ? deviceSnap.data() || {} : null;

    // 1. Track device multi-account footprint regardless of outcome
    if (deviceRef) {
      if (!deviceData) {
        tx.set(deviceRef, {
          deviceHash,
          firstUserKey: inviteeKey,
          firstUid: uid,
          rewardClaimed: false,
          claimedByKey: "",
          accountKeys: [inviteeKey],
          accountCount: 1,
          firstSeenAt: nowTs,
          lastSeenAt: nowTs,
        });
      } else {
        const keys = Array.isArray(deviceData.accountKeys) ? deviceData.accountKeys : [];
        const nextKeys = keys.includes(inviteeKey) ? keys : [...keys, inviteeKey];
        tx.update(deviceRef, {
          accountKeys: nextKeys,
          accountCount: nextKeys.length,
          lastSeenAt: nowTs,
        });
      }
    }

    // 2. Fraud & eligibility evaluation
    let rejectionReason = "";
    const isSelf =
      referrerKey === inviteeKey ||
      (referrerUid && referrerUid === uid) ||
      (deviceHash && referrerData.firstDeviceHash && referrerData.firstDeviceHash === deviceHash);

    if (isSelf) {
      rejectionReason = "SELF_REFERRAL";
    } else if (!deviceHash) {
      rejectionReason = "DEVICE_UNVERIFIED";
    } else if (
      deviceData &&
      (deviceData.rewardClaimed === true ||
        (deviceData.claimedByKey && deviceData.claimedByKey !== inviteeKey))
    ) {
      rejectionReason = "DEVICE_ALREADY_USED";
    } else if (
      config.referralCountries.length > 0 &&
      country &&
      !config.referralCountries.includes(country)
    ) {
      rejectionReason = "COUNTRY_RESTRICTED";
    } else if (monthlyCount >= config.monthlyCapPerUser) {
      rejectionReason = "MONTHLY_CAP_REACHED";
    }

    const linkOpenedTs =
      Number.isFinite(linkOpenedAtMs) && linkOpenedAtMs > 1_600_000_000_000
        ? admin.firestore.Timestamp.fromMillis(linkOpenedAtMs)
        : null;
    const installedTs =
      Number.isFinite(installedAtMs) && installedAtMs > 1_600_000_000_000
        ? admin.firestore.Timestamp.fromMillis(installedAtMs)
        : null;

    if (rejectionReason) {
      tx.set(referralRef, {
        id: inviteeKey,
        referrerKey,
        referrerUid,
        referrerEmail: codeData.ownerEmail || referrerData.email || "",
        referrerName: codeData.ownerName || referrerData.displayName || "",
        referrerCode: code,
        inviteeKey,
        inviteeUid: uid,
        inviteeEmail: userRecord.email || "",
        inviteeName: userRecord.displayName || "",
        source,
        status: "REJECTED",
        rejectionReason,
        deviceHash,
        country,
        playIntegrityStatus,
        referrerRewardCoins: 0,
        inviteeRewardCoins: 0,
        steps: {
          linkOpenedAt: linkOpenedTs,
          installedAt: installedTs,
          signedInAt: nowTs,
          firstPlotSavedAt: alreadySavedPlot ? nowTs : null,
          holdEndsAt: null,
          creditedAt: null,
          rejectedAt: nowTs,
        },
        createdAt: nowTs,
        updatedAt: nowTs,
      });

      return {
        alreadyClaimed: false,
        status: "REJECTED",
        rejectionReason,
      };
    }

    // Valid referral! Lock this device permanently for welcome rewards.
    if (deviceRef) {
      tx.set(
        deviceRef,
        {
          deviceHash,
          rewardClaimed: true,
          claimedByKey: inviteeKey,
          claimedByUid: uid,
          referralId: inviteeKey,
          lastSeenAt: nowTs,
        },
        { merge: true }
      );
    }

    const nextStatus = alreadySavedPlot ? "PENDING_HOLD" : "ATTRIBUTED";
    const referrerRewardCoins = config.referrerReward;
    const inviteeRewardCoins = config.inviteeReward;

    tx.set(referralRef, {
      id: inviteeKey,
      referrerKey,
      referrerUid,
      referrerEmail: codeData.ownerEmail || referrerData.email || "",
      referrerName: codeData.ownerName || referrerData.displayName || "",
      referrerCode: code,
      inviteeKey,
      inviteeUid: uid,
      inviteeEmail: userRecord.email || "",
      inviteeName: userRecord.displayName || "",
      source,
      status: nextStatus,
      rejectionReason: "",
      deviceHash,
      country,
      playIntegrityStatus,
      referrerRewardCoins,
      inviteeRewardCoins,
      steps: {
        linkOpenedAt: linkOpenedTs,
        installedAt: installedTs,
        signedInAt: nowTs,
        firstPlotSavedAt: alreadySavedPlot ? nowTs : null,
        holdEndsAt: alreadySavedPlot ? holdEndsTs : null,
        creditedAt: null,
        rejectedAt: null,
      },
      createdAt: nowTs,
      updatedAt: nowTs,
    });

    tx.set(
      inviteeUserRef,
      {
        referredByKey: referrerKey,
        referredByCode: code,
        updatedAt: nowTs,
      },
      { merge: true }
    );

    // If user already saved a plot, immediately reflect pending hold coins on both wallets
    if (alreadySavedPlot) {
      const refWallet = referrerWalletSnap.exists
        ? { ...defaultWalletSummary(), ...referrerWalletSnap.data() }
        : defaultWalletSummary();
      const invWallet = inviteeWalletSnap.exists
        ? { ...defaultWalletSummary(), ...inviteeWalletSnap.data() }
        : defaultWalletSummary();

      tx.set(
        referrerWalletRef,
        {
          ...refWallet,
          pendingCoins: Number(refWallet.pendingCoins || 0) + referrerRewardCoins,
          pendingReferralCount: Number(refWallet.pendingReferralCount || 0) + 1,
          updatedAt: nowTs,
        },
        { merge: true }
      );
      tx.set(
        inviteeWalletRef,
        {
          ...invWallet,
          pendingCoins: Number(invWallet.pendingCoins || 0) + inviteeRewardCoins,
          updatedAt: nowTs,
        },
        { merge: true }
      );
    }

    return {
      alreadyClaimed: false,
      status: nextStatus,
      rejectionReason: "",
      referrerRewardCoins,
      inviteeRewardCoins,
      holdHours: config.holdHours,
    };
  });

  if (outcome.alreadyClaimed) {
    return {
      success: false,
      alreadyClaimed: true,
      status: outcome.status,
      rejectionReason: outcome.rejectionReason,
      message: "A referral code has already been applied to this account.",
    };
  }

  if (outcome.status === "REJECTED") {
    const friendly = {
      SELF_REFERRAL: "You cannot use your own referral code.",
      DEVICE_ALREADY_USED: "This device has already received a welcome referral reward.",
      MONTHLY_CAP_REACHED: "This referrer has reached their monthly referral limit.",
      COUNTRY_RESTRICTED: "Referral rewards are currently paused in your region.",
      DEVICE_UNVERIFIED: "Could not verify device identity.",
    };
    return {
      success: false,
      status: "REJECTED",
      rejectionReason: outcome.rejectionReason,
      message: friendly[outcome.rejectionReason] || "Referral could not be applied.",
    };
  }

  return {
    success: true,
    status: outcome.status,
    referrerRewardCoins: outcome.referrerRewardCoins,
    inviteeRewardCoins: outcome.inviteeRewardCoins,
    holdHours: outcome.holdHours,
    message:
      outcome.status === "PENDING_HOLD"
        ? `Referral applied! ${outcome.inviteeRewardCoins} Pixxel Coins will be credited after the ${outcome.holdHours}h hold.`
        : `Referral applied! Save your first plot to unlock ${outcome.inviteeRewardCoins} Pixxel Coins.`,
  };
});

/**
 * Firestore trigger: when any user saves a plot under `users/{userKey}/plots/{plotId}`,
 * automatically advances their `ATTRIBUTED` referral to `PENDING_HOLD` (starts 24h hold).
 */
exports.onPlotCreatedForReferral = onDocumentCreated(
  "users/{userKey}/plots/{plotId}",
  async (event) => {
    const userKey = String(event.params.userKey || "").trim().toLowerCase();
    if (!userKey) return;

    const db = admin.firestore();
    const referralRef = db.collection("referrals").doc(userKey);
    const initialSnap = await referralRef.get();
    if (!initialSnap.exists) return;
    if (initialSnap.data()?.status !== "ATTRIBUTED") return;

    const config = await getReferralConfig(db);
    const nowMs = Date.now();
    const nowTs = admin.firestore.Timestamp.fromMillis(nowMs);
    const holdEndsTs = admin.firestore.Timestamp.fromMillis(nowMs + config.holdHours * ONE_HOUR_MS);

    await db.runTransaction(async (tx) => {
      const refSnap = await tx.get(referralRef);
      if (!refSnap.exists) return;
      const data = refSnap.data() || {};
      if (data.status !== "ATTRIBUTED") return;

      const referrerKey = String(data.referrerKey || "");
      const referrerRewardCoins = Number(data.referrerRewardCoins || config.referrerReward);
      const inviteeRewardCoins = Number(data.inviteeRewardCoins || config.inviteeReward);

      const referrerWalletRef = db.collection("users").doc(referrerKey).collection("wallet").doc("summary");
      const inviteeWalletRef = db.collection("users").doc(userKey).collection("wallet").doc("summary");

      const [refWalletSnap, invWalletSnap] = await Promise.all([
        tx.get(referrerWalletRef),
        tx.get(inviteeWalletRef),
      ]);

      const refWallet = refWalletSnap.exists
        ? { ...defaultWalletSummary(), ...refWalletSnap.data() }
        : defaultWalletSummary();
      const invWallet = invWalletSnap.exists
        ? { ...defaultWalletSummary(), ...invWalletSnap.data() }
        : defaultWalletSummary();

      tx.update(referralRef, {
        status: "PENDING_HOLD",
        "steps.firstPlotSavedAt": nowTs,
        "steps.holdEndsAt": holdEndsTs,
        updatedAt: nowTs,
      });

      tx.set(
        referrerWalletRef,
        {
          ...refWallet,
          pendingCoins: Number(refWallet.pendingCoins || 0) + referrerRewardCoins,
          pendingReferralCount: Number(refWallet.pendingReferralCount || 0) + 1,
          updatedAt: nowTs,
        },
        { merge: true }
      );

      tx.set(
        inviteeWalletRef,
        {
          ...invWallet,
          pendingCoins: Number(invWallet.pendingCoins || 0) + inviteeRewardCoins,
          updatedAt: nowTs,
        },
        { merge: true }
      );
    });
  }
);

/**
 * Atomically confirms a single PENDING_HOLD referral and credits both referrer and invitee.
 */
async function confirmSingleReferral(db, referralDocRef) {
  const nowTs = admin.firestore.Timestamp.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(referralDocRef);
    if (!snap.exists) return { confirmed: false, reason: "not_found" };
    const data = snap.data() || {};
    if (data.status !== "PENDING_HOLD") return { confirmed: false, reason: "not_pending" };

    const referrerKey = String(data.referrerKey || "");
    const inviteeKey = String(data.inviteeKey || snap.id);
    const referrerReward = Math.max(0, Number(data.referrerRewardCoins || 0));
    const inviteeReward = Math.max(0, Number(data.inviteeRewardCoins || 0));

    const refWalletRef = db.collection("users").doc(referrerKey).collection("wallet").doc("summary");
    const invWalletRef = db.collection("users").doc(inviteeKey).collection("wallet").doc("summary");

    const [refWalletSnap, invWalletSnap] = await Promise.all([
      tx.get(refWalletRef),
      tx.get(invWalletRef),
    ]);

    const refWallet = refWalletSnap.exists
      ? { ...defaultWalletSummary(), ...refWalletSnap.data() }
      : defaultWalletSummary();
    const invWallet = invWalletSnap.exists
      ? { ...defaultWalletSummary(), ...invWalletSnap.data() }
      : defaultWalletSummary();

    const nextRefBalance = Number(refWallet.balance || 0) + referrerReward;
    const nextInvBalance = Number(invWallet.balance || 0) + inviteeReward;

    tx.set(
      refWalletRef,
      {
        ...refWallet,
        balance: nextRefBalance,
        lifetimeEarned: Number(refWallet.lifetimeEarned || 0) + referrerReward,
        referralCount: Number(refWallet.referralCount || 0) + 1,
        pendingReferralCount: Math.max(0, Number(refWallet.pendingReferralCount || 0) - 1),
        pendingCoins: Math.max(0, Number(refWallet.pendingCoins || 0) - referrerReward),
        updatedAt: nowTs,
      },
      { merge: true }
    );

    tx.set(
      invWalletRef,
      {
        ...invWallet,
        balance: nextInvBalance,
        lifetimeEarned: Number(invWallet.lifetimeEarned || 0) + inviteeReward,
        pendingCoins: Math.max(0, Number(invWallet.pendingCoins || 0) - inviteeReward),
        updatedAt: nowTs,
      },
      { merge: true }
    );

    if (referrerReward > 0) {
      const refLedgerRef = db.collection("users").doc(referrerKey).collection("coinLedger").doc();
      tx.set(refLedgerRef, {
        type: "EARN_REFERRER",
        amount: referrerReward,
        balanceAfter: nextRefBalance,
        reason: `Referral confirmed (${data.inviteeName || data.inviteeEmail || inviteeKey})`,
        refId: snap.id,
        createdAt: nowTs,
      });
    }

    if (inviteeReward > 0) {
      const invLedgerRef = db.collection("users").doc(inviteeKey).collection("coinLedger").doc();
      tx.set(invLedgerRef, {
        type: "EARN_WELCOME",
        amount: inviteeReward,
        balanceAfter: nextInvBalance,
        reason: `Welcome bonus (code ${data.referrerCode || ""})`,
        refId: snap.id,
        createdAt: nowTs,
      });
    }

    tx.update(referralDocRef, {
      status: "CONFIRMED",
      "steps.creditedAt": nowTs,
      updatedAt: nowTs,
    });

    return {
      confirmed: true,
      referrerKey,
      inviteeKey,
      referrerReward,
      inviteeReward,
    };
  });
}

/**
 * Scheduled job (hourly IST): confirms every PENDING_HOLD referral whose 24h hold has elapsed.
 */
exports.confirmPendingReferrals = onSchedule(
  {
    schedule: "every 1 hours",
    timeZone: "Asia/Kolkata",
  },
  async () => {
    const db = admin.firestore();
    const now = admin.firestore.Timestamp.now();
    const dueSnap = await db
      .collection("referrals")
      .where("status", "==", "PENDING_HOLD")
      .where("steps.holdEndsAt", "<=", now)
      .limit(100)
      .get();

    for (const doc of dueSnap.docs) {
      try {
        const res = await confirmSingleReferral(db, doc.ref);
        if (res.confirmed) {
          if (res.referrerReward > 0) {
            await sendDirectUserPush(
              db,
              res.referrerKey,
              "Pixxel Coins Credited!",
              `+${res.referrerReward} Pixxel Coins added to your wallet from a confirmed referral.`
            );
          }
          if (res.inviteeReward > 0) {
            await sendDirectUserPush(
              db,
              res.inviteeKey,
              "Welcome Bonus Credited!",
              `+${res.inviteeReward} Pixxel Coins are now in your wallet. Use them for PinPlot Pro!`
            );
          }
        }
      } catch (err) {
        console.error(`Failed confirming referral ${doc.id}:`, err);
      }
    }
  }
);

/**
 * Redeems Pixxel Coins for PinPlot Pro days (available worldwide, fixed coin prices).
 * Updates Firestore `users/{userKey}.plan` + `proExpiresAt` atomically AND calls RevenueCat
 * promotional entitlement API if configured.
 */
exports.redeemCoinsForPro = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in required to redeem Pixxel Coins.");
  }

  const itemId = String(request.data?.itemId || "").trim();
  if (!itemId) {
    throw new HttpsError("invalid-argument", "Choose a Pro plan to redeem.");
  }

  const db = admin.firestore();
  const config = await getReferralConfig(db);
  if (!config.enabled) {
    throw new HttpsError("failed-precondition", "Pixxel Coins redemptions are currently paused.");
  }

  const item = config.proCatalog.find((entry) => entry.id === itemId && entry.enabled);
  if (!item) {
    throw new HttpsError("not-found", "Selected Pro reward is not available.");
  }

  const userRecord = await admin.auth().getUser(uid);
  const userKey = resolveUserKey(userRecord.email, uid);
  const userRef = db.collection("users").doc(userKey);
  const walletRef = userRef.collection("wallet").doc("summary");
  const ledgerRef = userRef.collection("coinLedger").doc();

  const nowMs = Date.now();
  const nowTs = admin.firestore.Timestamp.fromMillis(nowMs);

  const txResult = await db.runTransaction(async (tx) => {
    const [userSnap, walletSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef)]);
    const userData = userSnap.exists ? userSnap.data() || {} : {};
    const wallet = walletSnap.exists
      ? { ...defaultWalletSummary(), ...walletSnap.data() }
      : defaultWalletSummary();

    if (String(userData.plan || "").toLowerCase() === "lifetime") {
      throw new HttpsError("failed-precondition", "You already have PinPlot Lifetime Pro!");
    }

    const currentBalance = Number(wallet.balance || 0);
    if (currentBalance < item.coins) {
      throw new HttpsError(
        "failed-precondition",
        `Need ${item.coins} Pixxel Coins (you have ${currentBalance}).`
      );
    }

    const nextBalance = currentBalance - item.coins;
    const existingExpiryMs = timestampToMs(userData.proExpiresAt) || 0;
    const baseMs = Math.max(nowMs, existingExpiryMs);
    const newExpiryMs = baseMs + item.days * ONE_DAY_MS;
    const newExpiryTs = admin.firestore.Timestamp.fromMillis(newExpiryMs);

    tx.set(
      walletRef,
      {
        ...wallet,
        balance: nextBalance,
        lifetimeRedeemedPro: Number(wallet.lifetimeRedeemedPro || 0) + item.coins,
        updatedAt: nowTs,
      },
      { merge: true }
    );

    tx.set(ledgerRef, {
      type: "REDEEM_PRO",
      amount: -item.coins,
      balanceAfter: nextBalance,
      reason: `Redeemed ${item.label} (${item.days} days)`,
      refId: item.id,
      createdAt: nowTs,
    });

    tx.set(
      userRef,
      {
        plan: "pro",
        proExpiresAt: newExpiryTs,
        revenueCatProductId: `pixxel_coins_${item.id}`,
        revenueCatStore: "PIXXEL_COINS",
        billingUpdatedAt: nowTs,
        lastCoinProRedemptionAt: nowTs,
      },
      { merge: true }
    );

    return {
      newBalance: nextBalance,
      proExpiresAtMillis: newExpiryMs,
    };
  });

  const rcSync = await grantRevenueCatPromotionalIfConfigured(userKey, txResult.proExpiresAtMillis);

  return {
    success: true,
    itemId: item.id,
    label: item.label,
    daysGranted: item.days,
    coinsSpent: item.coins,
    newBalance: txResult.newBalance,
    proExpiresAtMillis: txResult.proExpiresAtMillis,
    revenueCatSynced: rcSync.synced === true,
  };
});

/**
 * Requests a manual UPI or Indian Bank withdrawal.
 * Strictly gated by `withdrawalsEnabled`, `withdrawalCountries` (India default),
 * minimum coins (`1000` = ₹100), minimum account age (`7 days`), one pending request at a time,
 * and automatic fraud-flagging (shared UPI/bank or shared device).
 */
exports.requestCoinWithdrawal = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in required to withdraw Pixxel Coins.");
  }

  const db = admin.firestore();
  const config = await getReferralConfig(db);
  if (!config.enabled || !config.withdrawalsEnabled) {
    throw new HttpsError(
      "failed-precondition",
      "Cash withdrawals are currently paused. You can redeem your Pixxel Coins for PinPlot Pro anytime!"
    );
  }

  const clientCountry = String(request.data?.clientCountry || "").trim();
  const country = detectRequestCountry(request.rawRequest, clientCountry);
  if (
    config.withdrawalCountries.length > 0 &&
    (!country || !config.withdrawalCountries.includes(country))
  ) {
    throw new HttpsError(
      "permission-denied",
      "Cash-out is available in India only. Use your Pixxel Coins for PinPlot Pro!"
    );
  }

  const coins = Math.round(Number(request.data?.coins || 0));
  if (!Number.isFinite(coins) || coins < config.minWithdrawCoins) {
    throw new HttpsError(
      "invalid-argument",
      `Minimum withdrawal is ${config.minWithdrawCoins} Pixxel Coins (₹${Math.floor(
        config.minWithdrawCoins / config.coinsPerRupee
      )}).`
    );
  }

  const rupees = Math.floor(coins / config.coinsPerRupee);
  const actualCoins = rupees * config.coinsPerRupee;
  if (rupees <= 0 || actualCoins < config.minWithdrawCoins) {
    throw new HttpsError("invalid-argument", "Invalid withdrawal coin amount.");
  }

  const method = String(request.data?.method || "UPI").trim().toUpperCase();
  if (method !== "UPI" && method !== "BANK") {
    throw new HttpsError("invalid-argument", "Payout method must be UPI or BANK.");
  }

  let upiId = "";
  let bankAccountName = "";
  let bankAccountNumber = "";
  let bankIfsc = "";

  if (method === "UPI") {
    upiId = String(request.data?.upiId || "").trim().toLowerCase();
    if (!/^[a-z0-9._-]{2,256}@[a-z]{2,64}$/.test(upiId)) {
      throw new HttpsError("invalid-argument", "Enter a valid UPI ID (e.g. name@upi).");
    }
  } else {
    bankAccountName = String(request.data?.bankAccountName || "").trim().slice(0, 80);
    bankAccountNumber = String(request.data?.bankAccountNumber || "").replace(/\s+/g, "");
    bankIfsc = String(request.data?.bankIfsc || "").trim().toUpperCase();

    if (bankAccountName.length < 2) {
      throw new HttpsError("invalid-argument", "Enter the account holder's full name.");
    }
    if (!/^[0-9]{9,18}$/.test(bankAccountNumber)) {
      throw new HttpsError("invalid-argument", "Enter a valid Indian bank account number (9-18 digits).");
    }
    if (!/^[A-Z]{4}0[A-Z0-9]{6}$/.test(bankIfsc)) {
      throw new HttpsError("invalid-argument", "Enter a valid 11-character IFSC code (e.g. HDFC0001234).");
    }
  }

  const userRecord = await admin.auth().getUser(uid);
  const userKey = resolveUserKey(userRecord.email, uid);
  const deviceHash = String(request.data?.deviceHash || "").trim().slice(0, 128);

  // Account age check (uses earlier of Firebase Auth creationTime and Firestore createdAt)
  const userRef = db.collection("users").doc(userKey);
  const userSnap = await userRef.get();
  const userData = userSnap.exists ? userSnap.data() || {} : {};
  const authCreatedMs = userRecord.metadata?.creationTime
    ? Date.parse(userRecord.metadata.creationTime)
    : Date.now();
  const docCreatedMs = timestampToMs(userData.createdAt) || authCreatedMs;
  const earliestMs = Math.min(
    Number.isFinite(authCreatedMs) ? authCreatedMs : Date.now(),
    Number.isFinite(docCreatedMs) ? docCreatedMs : Date.now()
  );
  const accountAgeDays = Math.floor((Date.now() - earliestMs) / ONE_DAY_MS);
  if (accountAgeDays < config.minAccountAgeDays) {
    const remaining = config.minAccountAgeDays - accountAgeDays;
    throw new HttpsError(
      "failed-precondition",
      `Your account must be at least ${config.minAccountAgeDays} days old before your first withdrawal (${remaining} day${remaining === 1 ? "" : "s"} remaining).`
    );
  }

  // Enforce 1 pending withdrawal at a time
  const existingPendingSnap = await db
    .collection("payoutRequests")
    .where("userKey", "==", userKey)
    .where("status", "==", "REQUESTED")
    .limit(1)
    .get();
  if (!existingPendingSnap.empty) {
    throw new HttpsError(
      "failed-precondition",
      "You already have a pending withdrawal request. Please wait for it to be processed."
    );
  }

  // Compute fraud flags (SHARED_UPI / SHARED_BANK / SHARED_DEVICE)
  const flags = [];
  if (method === "UPI") {
    const dupUpiSnap = await db
      .collection("payoutRequests")
      .where("upiId", "==", upiId)
      .limit(10)
      .get();
    if (dupUpiSnap.docs.some((doc) => doc.data()?.userKey !== userKey)) {
      flags.push("SHARED_UPI");
    }
  } else {
    const dupBankSnap = await db
      .collection("payoutRequests")
      .where("bankAccountNumber", "==", bankAccountNumber)
      .limit(10)
      .get();
    if (dupBankSnap.docs.some((doc) => doc.data()?.userKey !== userKey)) {
      flags.push("SHARED_BANK");
    }
  }

  const effectiveDeviceHash = deviceHash || String(userData.firstDeviceHash || "");
  if (effectiveDeviceHash) {
    const devSnap = await db.collection("referralDevices").doc(effectiveDeviceHash).get();
    if (devSnap.exists && Number(devSnap.data()?.accountCount || 0) > 1) {
      flags.push("SHARED_DEVICE");
    }
  }

  const walletRef = userRef.collection("wallet").doc("summary");
  const payoutRef = db.collection("payoutRequests").doc();
  const ledgerRef = userRef.collection("coinLedger").doc();
  const nowTs = admin.firestore.Timestamp.now();

  const txResult = await db.runTransaction(async (tx) => {
    const walletSnap = await tx.get(walletRef);
    const wallet = walletSnap.exists
      ? { ...defaultWalletSummary(), ...walletSnap.data() }
      : defaultWalletSummary();

    const currentBalance = Number(wallet.balance || 0);
    if (currentBalance < actualCoins) {
      throw new HttpsError(
        "failed-precondition",
        `Insufficient Pixxel Coins balance (${currentBalance} available).`
      );
    }

    const nextBalance = currentBalance - actualCoins;
    const nextHeld = Number(wallet.held || 0) + actualCoins;

    tx.set(
      walletRef,
      {
        ...wallet,
        balance: nextBalance,
        held: nextHeld,
        updatedAt: nowTs,
      },
      { merge: true }
    );

    tx.set(payoutRef, {
      id: payoutRef.id,
      userKey,
      uid,
      userEmail: userRecord.email || "",
      userName: userRecord.displayName || "",
      coins: actualCoins,
      rupees,
      coinsPerRupee: config.coinsPerRupee,
      method,
      upiId,
      bankAccountName,
      bankAccountNumber,
      bankIfsc,
      country,
      accountAgeDays,
      confirmedReferralCount: Number(wallet.referralCount || 0),
      deviceHash: effectiveDeviceHash,
      flags,
      status: "REQUESTED",
      utr: "",
      adminNote: "",
      createdAt: nowTs,
      resolvedAt: null,
      resolvedBy: "",
    });

    tx.set(ledgerRef, {
      type: "WITHDRAW_HOLD",
      amount: -actualCoins,
      balanceAfter: nextBalance,
      reason: `Withdrawal requested (₹${rupees} via ${method})`,
      refId: payoutRef.id,
      createdAt: nowTs,
    });

    return { newBalance: nextBalance, held: nextHeld };
  });

  return {
    success: true,
    requestId: payoutRef.id,
    coins: actualCoins,
    rupees,
    newBalance: txResult.newBalance,
    held: txResult.held,
  };
});

/**
 * Super Admin: Mark a payout request as PAID (with UTR) or REJECTED (returns held coins).
 */
exports.adminReviewPayoutRequest = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const requestId = String(request.data?.requestId || "").trim();
  const action = String(request.data?.action || "").trim().toUpperCase();
  const utr = String(request.data?.utr || "").trim().slice(0, 80);
  const adminNote = String(request.data?.adminNote || "").trim().slice(0, 300);

  if (!requestId || (action !== "MARK_PAID" && action !== "REJECT")) {
    throw new HttpsError("invalid-argument", "Provide requestId and action (MARK_PAID or REJECT).");
  }
  if (action === "MARK_PAID" && utr.length < 4) {
    throw new HttpsError("invalid-argument", "Please enter the UPI/IMPS UTR reference number.");
  }

  const db = admin.firestore();
  const payoutRef = db.collection("payoutRequests").doc(requestId);
  const adminEmail = request.auth.token.email || "";
  const nowTs = admin.firestore.Timestamp.now();

  const txResult = await db.runTransaction(async (tx) => {
    const snap = await tx.get(payoutRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Payout request not found.");
    }
    const data = snap.data() || {};
    if (data.status !== "REQUESTED") {
      throw new HttpsError("failed-precondition", `Payout is already ${data.status}.`);
    }

    const userKey = String(data.userKey || "");
    const coins = Number(data.coins || 0);
    const rupees = Number(data.rupees || 0);
    const walletRef = db.collection("users").doc(userKey).collection("wallet").doc("summary");
    const ledgerRef = db.collection("users").doc(userKey).collection("coinLedger").doc();
    const walletSnap = await tx.get(walletRef);
    const wallet = walletSnap.exists
      ? { ...defaultWalletSummary(), ...walletSnap.data() }
      : defaultWalletSummary();

    const nextHeld = Math.max(0, Number(wallet.held || 0) - coins);

    if (action === "MARK_PAID") {
      tx.set(
        walletRef,
        {
          ...wallet,
          held: nextHeld,
          lifetimeWithdrawnCoins: Number(wallet.lifetimeWithdrawnCoins || 0) + coins,
          lifetimeWithdrawnRupees: Number(wallet.lifetimeWithdrawnRupees || 0) + rupees,
          updatedAt: nowTs,
        },
        { merge: true }
      );
      tx.set(ledgerRef, {
        type: "WITHDRAW_PAID",
        amount: 0,
        balanceAfter: Number(wallet.balance || 0),
        reason: `₹${rupees} paid via ${data.method} (UTR: ${utr})`,
        refId: requestId,
        createdAt: nowTs,
      });
      tx.update(payoutRef, {
        status: "PAID",
        utr,
        adminNote,
        resolvedAt: nowTs,
        resolvedBy: adminEmail,
      });
    } else {
      const nextBalance = Number(wallet.balance || 0) + coins;
      tx.set(
        walletRef,
        {
          ...wallet,
          balance: nextBalance,
          held: nextHeld,
          updatedAt: nowTs,
        },
        { merge: true }
      );
      tx.set(ledgerRef, {
        type: "WITHDRAW_RELEASE",
        amount: coins,
        balanceAfter: nextBalance,
        reason: adminNote ? `Withdrawal rejected: ${adminNote}` : "Withdrawal rejected — coins returned",
        refId: requestId,
        createdAt: nowTs,
      });
      tx.update(payoutRef, {
        status: "REJECTED",
        adminNote,
        resolvedAt: nowTs,
        resolvedBy: adminEmail,
      });
    }

    return { userKey, rupees, method: data.method };
  });

  if (action === "MARK_PAID") {
    await sendDirectUserPush(
      db,
      txResult.userKey,
      `₹${txResult.rupees} Sent!`,
      `Your Pixxel Coins payout of ₹${txResult.rupees} has been sent via ${txResult.method} (UTR: ${utr}).`
    );
  } else {
    await sendDirectUserPush(
      db,
      txResult.userKey,
      "Withdrawal Update",
      adminNote
        ? `Your ₹${txResult.rupees} request was returned to your wallet: ${adminNote}`
        : `Your ₹${txResult.rupees} withdrawal request was rejected and your Pixxel Coins were returned.`
    );
  }

  return { success: true, status: action === "MARK_PAID" ? "PAID" : "REJECTED" };
});

/**
 * Super Admin: Manually grant or revoke Pixxel Coins for any user (never allows negative balance).
 */
exports.adminAdjustUserCoins = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const targetUserKey = String(request.data?.targetUserKey || "").trim().toLowerCase();
  const action = String(request.data?.action || "").trim().toUpperCase();
  const amount = Math.round(Number(request.data?.amount || 0));
  const reason = String(request.data?.reason || "").trim().slice(0, 200);

  if (!targetUserKey || (action !== "GRANT" && action !== "REVOKE")) {
    throw new HttpsError("invalid-argument", "Provide targetUserKey and action (GRANT or REVOKE).");
  }
  if (!Number.isFinite(amount) || amount <= 0) {
    throw new HttpsError("invalid-argument", "Amount must be a positive integer.");
  }

  const db = admin.firestore();
  const walletRef = db.collection("users").doc(targetUserKey).collection("wallet").doc("summary");
  const ledgerRef = db.collection("users").doc(targetUserKey).collection("coinLedger").doc();
  const nowTs = admin.firestore.Timestamp.now();

  const res = await db.runTransaction(async (tx) => {
    const snap = await tx.get(walletRef);
    const wallet = snap.exists ? { ...defaultWalletSummary(), ...snap.data() } : defaultWalletSummary();
    const currentBalance = Number(wallet.balance || 0);

    let signedDelta = amount;
    let nextBalance = currentBalance + amount;
    let nextLifetimeEarned = Number(wallet.lifetimeEarned || 0) + amount;

    if (action === "REVOKE") {
      const actualDeduct = Math.min(currentBalance, amount);
      signedDelta = -actualDeduct;
      nextBalance = Math.max(0, currentBalance - actualDeduct);
      nextLifetimeEarned = Number(wallet.lifetimeEarned || 0);
    }

    tx.set(
      walletRef,
      {
        ...wallet,
        balance: nextBalance,
        lifetimeEarned: nextLifetimeEarned,
        updatedAt: nowTs,
      },
      { merge: true }
    );

    tx.set(ledgerRef, {
      type: action === "GRANT" ? "ADMIN_GRANT" : "ADMIN_REVOKE",
      amount: signedDelta,
      balanceAfter: nextBalance,
      reason: reason || (action === "GRANT" ? "Admin bonus grant" : "Admin coin revoke"),
      refId: `admin_${Date.now()}`,
      createdAt: nowTs,
    });

    return { newBalance: nextBalance, appliedDelta: signedDelta };
  });

  return { success: true, ...res };
});

/**
 * Super Admin: Revoke a referral (clears pending coins or revokes credited coins from both sides).
 */
exports.adminRevokeReferral = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const referralId = String(request.data?.referralId || "").trim().toLowerCase();
  const reason = String(request.data?.reason || "Fraud / policy violation").trim().slice(0, 200);
  if (!referralId) {
    throw new HttpsError("invalid-argument", "referralId is required.");
  }

  const db = admin.firestore();
  const refDoc = db.collection("referrals").doc(referralId);
  const nowTs = admin.firestore.Timestamp.now();

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(refDoc);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Referral record not found.");
    }
    const d = snap.data() || {};
    if (d.status === "REVOKED" || d.status === "REJECTED") {
      throw new HttpsError("failed-precondition", `Referral is already ${d.status}.`);
    }

    const referrerKey = String(d.referrerKey || "");
    const inviteeKey = String(d.inviteeKey || snap.id);
    const refCoins = Number(d.referrerRewardCoins || 0);
    const invCoins = Number(d.inviteeRewardCoins || 0);

    const refWalletRef = db.collection("users").doc(referrerKey).collection("wallet").doc("summary");
    const invWalletRef = db.collection("users").doc(inviteeKey).collection("wallet").doc("summary");
    const [refWalletSnap, invWalletSnap] = await Promise.all([
      tx.get(refWalletRef),
      tx.get(invWalletRef),
    ]);
    const refWallet = refWalletSnap.exists
      ? { ...defaultWalletSummary(), ...refWalletSnap.data() }
      : defaultWalletSummary();
    const invWallet = invWalletSnap.exists
      ? { ...defaultWalletSummary(), ...invWalletSnap.data() }
      : defaultWalletSummary();

    if (d.status === "PENDING_HOLD") {
      tx.set(
        refWalletRef,
        {
          ...refWallet,
          pendingCoins: Math.max(0, Number(refWallet.pendingCoins || 0) - refCoins),
          pendingReferralCount: Math.max(0, Number(refWallet.pendingReferralCount || 0) - 1),
          updatedAt: nowTs,
        },
        { merge: true }
      );
      tx.set(
        invWalletRef,
        {
          ...invWallet,
          pendingCoins: Math.max(0, Number(invWallet.pendingCoins || 0) - invCoins),
          updatedAt: nowTs,
        },
        { merge: true }
      );
    } else if (d.status === "CONFIRMED") {
      const refDeduct = Math.min(Number(refWallet.balance || 0), refCoins);
      const invDeduct = Math.min(Number(invWallet.balance || 0), invCoins);
      const nextRefBal = Math.max(0, Number(refWallet.balance || 0) - refDeduct);
      const nextInvBal = Math.max(0, Number(invWallet.balance || 0) - invDeduct);

      tx.set(
        refWalletRef,
        {
          ...refWallet,
          balance: nextRefBal,
          referralCount: Math.max(0, Number(refWallet.referralCount || 0) - 1),
          updatedAt: nowTs,
        },
        { merge: true }
      );
      tx.set(
        invWalletRef,
        {
          ...invWallet,
          balance: nextInvBal,
          updatedAt: nowTs,
        },
        { merge: true }
      );

      if (refDeduct > 0) {
        tx.set(db.collection("users").doc(referrerKey).collection("coinLedger").doc(), {
          type: "ADMIN_REVOKE",
          amount: -refDeduct,
          balanceAfter: nextRefBal,
          reason: `Referral revoked: ${reason}`,
          refId: referralId,
          createdAt: nowTs,
        });
      }
      if (invDeduct > 0) {
        tx.set(db.collection("users").doc(inviteeKey).collection("coinLedger").doc(), {
          type: "ADMIN_REVOKE",
          amount: -invDeduct,
          balanceAfter: nextInvBal,
          reason: `Welcome reward revoked: ${reason}`,
          refId: referralId,
          createdAt: nowTs,
        });
      }
    }

    tx.update(refDoc, {
      status: "REVOKED",
      rejectionReason: `ADMIN_REVOKED: ${reason}`,
      "steps.rejectedAt": nowTs,
      updatedAt: nowTs,
    });
  });

  return { success: true };
});

/**
 * Super Admin: Manually confirm either a specific PENDING_HOLD referral or all due referrals.
 */
exports.adminConfirmDueReferrals = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const db = admin.firestore();
  const specificId = String(request.data?.referralId || "").trim().toLowerCase();
  let confirmedCount = 0;

  if (specificId) {
    const res = await confirmSingleReferral(db, db.collection("referrals").doc(specificId));
    if (res.confirmed) confirmedCount = 1;
  } else {
    const now = admin.firestore.Timestamp.now();
    const dueSnap = await db
      .collection("referrals")
      .where("status", "==", "PENDING_HOLD")
      .where("steps.holdEndsAt", "<=", now)
      .limit(100)
      .get();
    for (const doc of dueSnap.docs) {
      const res = await confirmSingleReferral(db, doc.ref);
      if (res.confirmed) confirmedCount++;
    }
  }

  return { success: true, confirmedCount };
});

/**
 * Super Admin: Aggregate referral stats + fraud watchlist (multi-account devices & shared UPIs).
 */
exports.adminGetReferralOverview = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const db = admin.firestore();
  const config = await getReferralConfig(db);

  const [referralsSnap, walletsSnap, devicesSnap, payoutsSnap] = await Promise.all([
    db.collection("referrals").orderBy("createdAt", "desc").limit(500).get(),
    db.collectionGroup("wallet").limit(1000).get(),
    db.collection("referralDevices").where("accountCount", ">", 1).limit(50).get(),
    db.collection("payoutRequests").orderBy("createdAt", "desc").limit(300).get(),
  ]);

  let totalReferrals = 0;
  let attributedReferrals = 0;
  let pendingHoldReferrals = 0;
  let confirmedReferrals = 0;
  let rejectedReferrals = 0;
  let revokedReferrals = 0;

  const recentReferrals = [];
  for (const doc of referralsSnap.docs) {
    const d = doc.data() || {};
    totalReferrals++;
    switch (d.status) {
      case "ATTRIBUTED":
        attributedReferrals++;
        break;
      case "PENDING_HOLD":
        pendingHoldReferrals++;
        break;
      case "CONFIRMED":
        confirmedReferrals++;
        break;
      case "REJECTED":
        rejectedReferrals++;
        break;
      case "REVOKED":
        revokedReferrals++;
        break;
      default:
        break;
    }
    if (recentReferrals.length < 50) {
      recentReferrals.push(serializeReferralDoc(doc));
    }
  }

  let totalCoinsIssued = 0;
  let totalCoinsRedeemedPro = 0;
  let totalCoinsWithdrawn = 0;
  let totalRupeesWithdrawn = 0;
  let totalHeldCoins = 0;
  let totalPendingCoins = 0;
  let outstandingBalanceCoins = 0;

  for (const doc of walletsSnap.docs) {
    const w = doc.data() || {};
    totalCoinsIssued += Number(w.lifetimeEarned || 0);
    totalCoinsRedeemedPro += Number(w.lifetimeRedeemedPro || 0);
    totalCoinsWithdrawn += Number(w.lifetimeWithdrawnCoins || 0);
    totalRupeesWithdrawn += Number(w.lifetimeWithdrawnRupees || 0);
    totalHeldCoins += Number(w.held || 0);
    totalPendingCoins += Number(w.pendingCoins || 0);
    outstandingBalanceCoins += Number(w.balance || 0);
  }

  // Detect shared UPI IDs and shared bank accounts across distinct userKeys
  const upiUsersMap = new Map();
  const bankUsersMap = new Map();
  let pendingPayoutCount = 0;
  let pendingPayoutRupees = 0;

  for (const doc of payoutsSnap.docs) {
    const p = doc.data() || {};
    if (p.status === "REQUESTED") {
      pendingPayoutCount++;
      pendingPayoutRupees += Number(p.rupees || 0);
    }
    if (p.upiId) {
      const set = upiUsersMap.get(p.upiId) || new Set();
      set.add(p.userKey);
      upiUsersMap.set(p.upiId, set);
    }
    if (p.bankAccountNumber) {
      const set = bankUsersMap.get(p.bankAccountNumber) || new Set();
      set.add(p.userKey);
      bankUsersMap.set(p.bankAccountNumber, set);
    }
  }

  const sharedUpiAlerts = [];
  for (const [upiId, users] of upiUsersMap.entries()) {
    if (users.size > 1) {
      sharedUpiAlerts.push({ identifier: upiId, method: "UPI", userKeys: Array.from(users) });
    }
  }
  for (const [acct, users] of bankUsersMap.entries()) {
    if (users.size > 1) {
      sharedUpiAlerts.push({
        identifier: `****${acct.slice(-4)}`,
        method: "BANK",
        userKeys: Array.from(users),
      });
    }
  }

  const sharedDeviceAlerts = devicesSnap.docs.map((doc) => {
    const d = doc.data() || {};
    return {
      deviceHash: doc.id,
      accountCount: Number(d.accountCount || 0),
      accountKeys: Array.isArray(d.accountKeys) ? d.accountKeys : [],
      claimedByKey: d.claimedByKey || "",
    };
  });

  return {
    stats: {
      totalReferrals,
      attributedReferrals,
      pendingHoldReferrals,
      confirmedReferrals,
      rejectedReferrals,
      revokedReferrals,
      totalCoinsIssued,
      totalCoinsRedeemedPro,
      totalCoinsWithdrawn,
      totalRupeesWithdrawn,
      totalHeldCoins,
      totalPendingCoins,
      outstandingBalanceCoins,
      estimatedLiabilityRupees: Math.round(
        ((outstandingBalanceCoins + totalHeldCoins) / config.coinsPerRupee) * 100
      ) / 100,
      pendingPayoutCount,
      pendingPayoutRupees,
    },
    recentReferrals,
    sharedDeviceAlerts,
    sharedUpiAlerts,
  };
});

/**
 * Super Admin: Full user lookup & referral tree (who invited them + whom they invited with all steps).
 */
exports.adminLookupReferralUser = onCall(async (request) => {
  if (!isSuperAdminAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Super Admin access required.");
  }

  const rawQuery = String(request.data?.query || "").trim();
  if (!rawQuery) {
    throw new HttpsError("invalid-argument", "Enter an email, UID, or referral code.");
  }

  const db = admin.firestore();
  let userKey = "";

  // 1. Check if query is a referral code
  const codeCandidate = normalizeReferralCode(rawQuery);
  if (codeCandidate && !rawQuery.includes("@")) {
    const codeSnap = await db.collection("referralCodes").doc(codeCandidate).get();
    if (codeSnap.exists) {
      userKey = String(codeSnap.data()?.ownerKey || "");
    }
  }

  // 2. Direct userKey lookup (email or uid)
  if (!userKey) {
    const lowered = rawQuery.toLowerCase();
    const directSnap = await db.collection("users").doc(lowered).get();
    if (directSnap.exists) {
      userKey = lowered;
    } else {
      const uidSnap = await db.collection("users").where("uid", "==", rawQuery).limit(1).get();
      if (!uidSnap.empty) {
        userKey = uidSnap.docs[0].id;
      }
    }
  }

  if (!userKey) {
    throw new HttpsError("not-found", `No user found matching "${rawQuery}".`);
  }

  const userRef = db.collection("users").doc(userKey);
  const [userSnap, walletSnap, ledgerSnap, invitedBySnap, invitedUsersSnap, payoutsSnap] =
    await Promise.all([
      userRef.get(),
      userRef.collection("wallet").doc("summary").get(),
      userRef.collection("coinLedger").orderBy("createdAt", "desc").limit(100).get(),
      db.collection("referrals").doc(userKey).get(),
      db.collection("referrals").where("referrerKey", "==", userKey).orderBy("createdAt", "desc").limit(200).get(),
      db.collection("payoutRequests").where("userKey", "==", userKey).orderBy("createdAt", "desc").limit(50).get(),
    ]);

  const u = userSnap.exists ? userSnap.data() || {} : {};
  const wallet = walletSnap.exists ? { ...defaultWalletSummary(), ...walletSnap.data() } : defaultWalletSummary();

  return {
    user: {
      userKey,
      uid: u.uid || "",
      email: u.email || "",
      displayName: u.displayName || "",
      plan: u.plan || "free",
      proExpiresAt: timestampToMs(u.proExpiresAt),
      referralCode: u.referralCode || "",
      referredByKey: u.referredByKey || "",
      referredByCode: u.referredByCode || "",
      country: u.country || "",
      firstDeviceHash: u.firstDeviceHash || "",
      createdAt: timestampToMs(u.createdAt),
    },
    wallet: {
      balance: Number(wallet.balance || 0),
      held: Number(wallet.held || 0),
      pendingCoins: Number(wallet.pendingCoins || 0),
      lifetimeEarned: Number(wallet.lifetimeEarned || 0),
      lifetimeRedeemedPro: Number(wallet.lifetimeRedeemedPro || 0),
      lifetimeWithdrawnCoins: Number(wallet.lifetimeWithdrawnCoins || 0),
      lifetimeWithdrawnRupees: Number(wallet.lifetimeWithdrawnRupees || 0),
      referralCount: Number(wallet.referralCount || 0),
      pendingReferralCount: Number(wallet.pendingReferralCount || 0),
    },
    invitedBy: invitedBySnap.exists ? serializeReferralDoc(invitedBySnap) : null,
    invitedUsers: invitedUsersSnap.docs.map(serializeReferralDoc),
    ledger: ledgerSnap.docs.map((doc) => {
      const l = doc.data() || {};
      return {
        id: doc.id,
        type: l.type || "",
        amount: Number(l.amount || 0),
        balanceAfter: Number(l.balanceAfter || 0),
        reason: l.reason || "",
        refId: l.refId || "",
        createdAt: timestampToMs(l.createdAt),
      };
    }),
    payouts: payoutsSnap.docs.map((doc) => {
      const p = doc.data() || {};
      return {
        id: doc.id,
        coins: Number(p.coins || 0),
        rupees: Number(p.rupees || 0),
        method: p.method || "",
        upiId: p.upiId || "",
        bankAccountName: p.bankAccountName || "",
        bankAccountNumber: p.bankAccountNumber || "",
        bankIfsc: p.bankIfsc || "",
        status: p.status || "",
        utr: p.utr || "",
        adminNote: p.adminNote || "",
        flags: Array.isArray(p.flags) ? p.flags : [],
        createdAt: timestampToMs(p.createdAt),
        resolvedAt: timestampToMs(p.resolvedAt),
      };
    }),
  };
});

/**
 * Privacy / account deletion cleanup helper invoked by `executeDeletion(..., "ACCOUNT")`.
 * Deletes user's referral code and scrubs personal payout/referral PII while keeping hashed
 * anti-fraud device lock intact so deleted accounts cannot re-farm welcome bonuses.
 */
async function cleanupReferralDataOnAccountDeletion(db, userKey, uid) {
  try {
    const userSnap = await db.collection("users").doc(userKey).get();
    const referralCode = normalizeReferralCode(userSnap.data()?.referralCode);
    if (referralCode) {
      await db.collection("referralCodes").doc(referralCode).delete().catch(() => {});
    }

    // Scrub PII on payout requests belonging to this user
    const payoutsSnap = await db.collection("payoutRequests").where("userKey", "==", userKey).get();
    const batch = db.batch();
    payoutsSnap.docs.forEach((doc) => {
      batch.update(doc.ref, {
        userEmail: "[deleted]",
        userName: "[deleted]",
        upiId: "",
        bankAccountName: "",
        bankAccountNumber: "",
        bankIfsc: "",
      });
    });

    // Scrub PII on referral doc where this user was the invitee
    const inviteeRef = db.collection("referrals").doc(userKey);
    const inviteeSnap = await inviteeRef.get();
    if (inviteeSnap.exists) {
      batch.update(inviteeRef, {
        inviteeEmail: "[deleted]",
        inviteeName: "[deleted]",
      });
    }

    // Scrub PII where this user was the referrer
    const asReferrerSnap = await db.collection("referrals").where("referrerKey", "==", userKey).get();
    asReferrerSnap.docs.forEach((doc) => {
      batch.update(doc.ref, {
        referrerEmail: "[deleted]",
        referrerName: "[deleted]",
      });
    });

    await batch.commit();
  } catch (err) {
    console.warn(`Referral PII cleanup warning for ${userKey} (${uid}):`, err);
  }
}

exports.cleanupReferralDataOnAccountDeletion = cleanupReferralDataOnAccountDeletion;
