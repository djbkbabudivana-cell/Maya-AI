import { test, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} from '@firebase/rules-unit-testing';

const PROJECT_ID = 'demo-no-project';
const DB_ID = 'ai-studio-android-maya-54620ab4-af6a-4938-afbc-c2c3c94c4067';
const OWNER_UID = 'owner-uid-babu';
const OWNER_EMAIL = 'djbkbabudivana@gmail.com';
const USER_UID = 'customer-uid-1';
const OTHER_UID = 'customer-uid-2';
const SAMPLE_HASH = 'a'.repeat(64);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      database: DB_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('Unauthenticated users cannot read or write licenses', async () => {
  const unauth = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(unauth.collection('licenses').doc(USER_UID).get());
  await assertFails(unauth.collection('license_plans').get());
  await assertFails(unauth.collection('license_config').doc('owner_private').get());
});

test('Ordinary user cannot escalate own license to PREMIUM or OWNER', async () => {
  const userDb = testEnv.authenticatedContext(USER_UID, { email: 'user@example.com', email_verified: true }).firestore(DB_ID);
  const now = new Date(Date.now() - 1000);
  await assertFails(
    userDb.collection('licenses').doc(USER_UID).set({
      userId: USER_UID,
      licenseUsername: 'testuser',
      email: 'user@example.com',
      tier: 'OWNER',
      status: 'ACTIVE',
      planId: 'owner_lifetime',
      planName: 'Owner Lifetime',
      maxDevices: 10,
      paymentStatus: 'NOT_REQUIRED',
      createdAt: now,
      updatedAt: now
    })
  );
  await assertFails(
    userDb.collection('activation_codes').get()
  );
});

test('Verified Owner can create plan, issue activation code, and manage owner config', async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore(DB_ID);
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    ownerDb.collection('license_config').doc('owner_private').set({
      ownerUid: OWNER_UID,
      ownerName: 'Babu Divana rtx',
      ownerUsername: 'djbkbabudivana-cell',
      hashAlgorithm: 'PBKDF2-HMAC-SHA256',
      setupCompleted: true,
      updatedAt: now
    })
  );
  await assertSucceeds(
    ownerDb.collection('license_plans').doc('monthly').set({
      name: 'Monthly Premium',
      description: '30-day Maya AI Premium access',
      tier: 'PREMIUM',
      durationDays: 30,
      priceInr: 199,
      maxDevices: 2,
      isActive: true,
      isLifetime: false,
      updatedAt: now
    })
  );
  await assertSucceeds(
    ownerDb.collection('activation_codes').doc(SAMPLE_HASH).set({
      codeHash: SAMPLE_HASH,
      codePreview: 'MAYA-••••-AAAA',
      planId: 'monthly',
      planName: 'Monthly Premium',
      tier: 'PREMIUM',
      durationDays: 30,
      maxDevices: 2,
      status: 'UNUSED',
      createdByUid: OWNER_UID,
      createdAt: now
    })
  );
});

test('Atomic activation code redemption succeeds once and blocks cross-user reads', async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore(DB_ID).collection('activation_codes').doc(SAMPLE_HASH).set({
      codeHash: SAMPLE_HASH,
      codePreview: 'MAYA-••••-AAAA',
      planId: 'monthly',
      planName: 'Monthly Premium',
      tier: 'PREMIUM',
      durationDays: 30,
      maxDevices: 2,
      status: 'UNUSED',
      createdByUid: OWNER_UID,
      createdAt: now
    });
  });

  const userDb = testEnv.authenticatedContext(USER_UID, { email: 'user@example.com', email_verified: true }).firestore(DB_ID);
  const batch = userDb.batch();
  batch.update(userDb.collection('activation_codes').doc(SAMPLE_HASH), {
    status: 'REDEEMED',
    redeemedByUid: USER_UID,
    redeemedByUsername: 'cust_one',
    redeemedAt: now
  });
  batch.set(userDb.collection('licenses').doc(USER_UID), {
    userId: USER_UID,
    licenseUsername: 'cust_one',
    email: 'user@example.com',
    tier: 'PREMIUM',
    status: 'ACTIVE',
    planId: 'monthly',
    planName: 'Monthly Premium',
    activationCodeHash: SAMPLE_HASH,
    maxDevices: 2,
    expiresAt: new Date(Date.now() + 30 * 86400 * 1000),
    lastVerifiedAt: now,
    paymentStatus: 'VERIFIED',
    createdAt: now,
    updatedAt: now
  });
  await assertSucceeds(batch.commit());

  // Cross-user read must fail
  const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: 'other@example.com', email_verified: true }).firestore(DB_ID);
  await assertFails(otherDb.collection('licenses').doc(USER_UID).get());
});
