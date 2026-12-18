package com.babudivana.maya.licensing

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

private const val TAG = "LicenseRepo"
private const val PREFS_NAME = "maya_license_cache"

enum class LicenseOpType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

class LicenseFirestoreRepository(private val appContext: Context) {

    private val auth: FirebaseAuth = Firebase.auth
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    private val cachePrefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) throw IllegalStateException("Please sign in with Google first.")
        return uid
    }

    fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getCurrentDeviceIdHash(): String {
        val androidId = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
            .orEmpty()
            .ifBlank { "${Build.BRAND}-${Build.MODEL}-${Build.DEVICE}" }
        return LicenseCrypto.sha256Hex("maya_dev_${androidId}_${Build.MODEL}")
    }

    fun getCurrentDeviceLabel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    // Structured JSON Firestore error logger (never logs passwords, hashes, or tokens)
    fun handleFirestoreError(exception: Throwable, operationType: LicenseOpType, path: String?): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception
        val currentUser = auth.currentUser
        val providerList = currentUser?.providerData?.map { p ->
            JSONObject().apply {
                put("providerId", p.providerId)
                put("email", p.email)
            }
        } ?: emptyList()
        val authInfo = JSONObject().apply {
            put("userId", currentUser?.uid)
            put("email", currentUser?.email)
            put("emailVerified", currentUser?.isEmailVerified)
            put("providerInfo", JSONArray(providerList))
        }
        val payload = JSONObject().apply {
            put("error", rootError.message ?: rootError.toString())
            put("operationType", operationType.value)
            put("path", path)
            put("authInfo", authInfo)
        }.toString()
        Log.e("FirestoreError", "Firestore Error: $payload")
        return payload
    }

    // --- Offline Grace Cache (stores non-sensitive display metadata only; zero passwords/hashes) ---
    fun saveVerifiedCache(record: UserLicenseRecord) {
        val expMs = record.expiresAt?.toDate()?.time ?: -1L
        cachePrefs.edit()
            .putString("uid", record.userId)
            .putString("username", record.licenseUsername)
            .putString("email", record.email)
            .putString("tier", record.tier)
            .putString("status", record.status)
            .putString("planId", record.planId)
            .putString("planName", record.planName)
            .putInt("maxDevices", record.maxDevices)
            .putString("paymentStatus", record.paymentStatus)
            .putLong("expiresAtMs", expMs)
            .putLong("lastVerifiedMs", System.currentTimeMillis())
            .apply()
    }

    fun readVerifiedCache(forUid: String): Pair<UserLicenseRecord, Long>? {
        val cachedUid = cachePrefs.getString("uid", null) ?: return null
        if (cachedUid != forUid) return null
        val verifiedMs = cachePrefs.getLong("lastVerifiedMs", 0L)
        if (verifiedMs <= 0L) return null
        val expMs = cachePrefs.getLong("expiresAtMs", -1L)
        val record = UserLicenseRecord(
            id = forUid,
            userId = forUid,
            licenseUsername = cachePrefs.getString("username", "").orEmpty(),
            email = cachePrefs.getString("email", "").orEmpty(),
            tier = cachePrefs.getString("tier", "FREE").orEmpty(),
            status = cachePrefs.getString("status", "FREE").orEmpty(),
            planId = cachePrefs.getString("planId", LicenseConstants.FREE_PLAN_ID).orEmpty(),
            planName = cachePrefs.getString("planName", "Free Tier").orEmpty(),
            maxDevices = cachePrefs.getInt("maxDevices", 1),
            expiresAt = if (expMs > 0L) Timestamp(Date(expMs)) else null,
            lastVerifiedAt = Timestamp(Date(verifiedMs)),
            paymentStatus = cachePrefs.getString("paymentStatus", "NONE").orEmpty()
        )
        return record to verifiedMs
    }

    fun clearCache() {
        cachePrefs.edit().clear().apply()
    }

    // --- Real-Time Listeners ---
    fun observeMyLicense(uid: String): Flow<UserLicenseRecord?> = callbackFlow {
        val path = "licenses/$uid"
        val reg: ListenerRegistration = db.document(path)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, LicenseOpType.GET, path)
                    close(err)
                    return@addSnapshotListener
                }
                val rec = snap?.toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (rec != null) saveVerifiedCache(rec)
                trySend(rec)
            }
        awaitClose { reg.remove() }
    }

    fun observePublicConfig(): Flow<LicensePublicConfig?> = callbackFlow {
        val path = "license_config/public"
        val reg = db.document(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.GET, path)
                trySend(LicensePublicConfig())
                return@addSnapshotListener
            }
            val cfg = snap?.toObject(LicensePublicConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: LicensePublicConfig()
            trySend(cfg)
        }
        awaitClose { reg.remove() }
    }

    fun observePlans(): Flow<List<LicensePlan>> = callbackFlow {
        val path = "license_plans"
        val reg = db.collection(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(LicensePlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedBy { it.priceInr }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeMyDevices(uid: String): Flow<List<RegisteredDeviceRecord>> = callbackFlow {
        val path = "registered_devices"
        val reg = db.collection(path)
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, LicenseOpType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(RegisteredDeviceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyHistory(uid: String): Flow<List<ActivationHistoryRecord>> = callbackFlow {
        val path = "activation_history"
        val reg = db.collection(path)
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, LicenseOpType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ActivationHistoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // --- Owner-Only Real-Time Streams ---
    fun observeOwnerPrivate(): Flow<LicenseOwnerPrivate?> = callbackFlow {
        val path = "license_config/owner_private"
        val reg = db.document(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.GET, path)
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(LicenseOwnerPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        }
        awaitClose { reg.remove() }
    }

    fun observeAllLicensesForOwner(): Flow<List<UserLicenseRecord>> = callbackFlow {
        val path = "licenses"
        val reg = db.collection(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeAllCodesForOwner(): Flow<List<ActivationCodeRecord>> = callbackFlow {
        val path = "activation_codes"
        val reg = db.collection(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(ActivationCodeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeAllDevicesForOwner(): Flow<List<RegisteredDeviceRecord>> = callbackFlow {
        val path = "registered_devices"
        val reg = db.collection(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(RegisteredDeviceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeAllPaymentsForOwner(): Flow<List<PaymentInquiryRecord>> = callbackFlow {
        val path = "payment_records"
        val reg = db.collection(path).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, LicenseOpType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(PaymentInquiryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                ?: emptyList()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeAllHistoryForOwner(): Flow<List<ActivationHistoryRecord>> = callbackFlow {
        val path = "activation_history"
        val reg = db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, LicenseOpType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(ActivationHistoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // --- Baseline Account & Device Initialization ---
    suspend fun ensureLicenseDocument(usernameHint: String? = null): Result<UserLicenseRecord> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
            val uid = user.uid
            val email = user.email.orEmpty()
            val isVerifiedOwner = user.isEmailVerified &&
                email.equals(LicenseConstants.VERIFIED_OWNER_EMAIL, ignoreCase = true)

            val docRef = db.document("licenses/$uid")
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    if (isVerifiedOwner && existing.tier != LicenseTier.OWNER.code) {
                        val promote = mapOf(
                            "tier" to LicenseTier.OWNER.code,
                            "status" to LicenseStatus.ACTIVE.code,
                            "planId" to LicenseConstants.OWNER_PLAN_ID,
                            "planName" to "Lifetime Professional Owner",
                            "maxDevices" to 10,
                            "paymentStatus" to PaymentVerificationStatus.NOT_REQUIRED.code,
                            "lastVerifiedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        docRef.set(promote, SetOptions.merge()).await()
                    }
                    val refreshed = docRef.get().await()
                        .toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!
                    saveVerifiedCache(refreshed)
                    return Result.success(refreshed)
                }
            }

            val defaultUsername = (usernameHint?.trim()?.takeIf { it.length >= 3 }
                ?: if (isVerifiedOwner) LicenseConstants.DEFAULT_OWNER_USERNAME
                else email.substringBefore("@").replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "maya_user" })
                .take(40)

            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "licenseUsername" to defaultUsername,
                "email" to email.take(200),
                "tier" to if (isVerifiedOwner) LicenseTier.OWNER.code else LicenseTier.FREE.code,
                "status" to if (isVerifiedOwner) LicenseStatus.ACTIVE.code else LicenseStatus.FREE.code,
                "planId" to if (isVerifiedOwner) LicenseConstants.OWNER_PLAN_ID else LicenseConstants.FREE_PLAN_ID,
                "planName" to if (isVerifiedOwner) "Lifetime Professional Owner" else "Free Tier",
                "maxDevices" to if (isVerifiedOwner) 10 else 1,
                "lastVerifiedAt" to FieldValue.serverTimestamp(),
                "paymentStatus" to if (isVerifiedOwner) PaymentVerificationStatus.NOT_REQUIRED.code else PaymentVerificationStatus.NONE.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (isVerifiedOwner) {
                seedDefaultCatalogIfMissing()
            }
            val created = docRef.get().await()
                .toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!
            saveVerifiedCache(created)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "licenses")
            Result.failure(e)
        }
    }

    suspend fun verifyLicenseNow(): Result<UserLicenseRecord> {
        if (!isNetworkAvailable()) {
            return Result.failure(IllegalStateException("Network unavailable. Showing last verified offline grace state."))
        }
        return try {
            val uid = requireUserId()
            val ref = db.document("licenses/$uid")
            val snap = ref.get().await()
            val rec = snap.toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return ensureLicenseDocument()
            ref.update(
                mapOf(
                    "lastVerifiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            saveVerifiedCache(rec)
            Result.success(rec)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.GET, "licenses")
            Result.failure(e)
        }
    }

    // --- Owner First-Run Credential Setup & Secure Password Change ---
    suspend fun completeOwnerSetup(ownerUsername: String, newPassword: String): Result<Unit> {
        val uErr = LicenseRulesEngine.validateUsername(ownerUsername)
        if (uErr != null) return Result.failure(IllegalArgumentException(uErr))
        val pErr = LicenseRulesEngine.validatePasswordStrength(newPassword)
        if (pErr != null) return Result.failure(IllegalArgumentException(pErr))
        if (!isNetworkAvailable()) {
            return Result.failure(IllegalStateException("Internet connection is required to configure the Owner License."))
        }

        return try {
            val uid = requireUserId()
            val hashed = LicenseCrypto.hashPasscode(newPassword)
            val privatePayload = mapOf(
                "ownerUid" to uid,
                "ownerName" to LicenseConstants.OWNER_DISPLAY_NAME,
                "ownerUsername" to ownerUsername.trim(),
                "passcodeHash" to hashed.hashBase64,
                "passcodeSalt" to hashed.saltBase64,
                "hashAlgorithm" to hashed.algorithm,
                "setupCompleted" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document("license_config/owner_private").set(privatePayload).await()

            val publicPayload = mapOf(
                "ownerBrand" to LicenseConstants.OWNER_DISPLAY_NAME,
                "supportPhone" to LicenseConstants.SUPPORT_PHONE_DISPLAY,
                "lifetimeCustomerEnabled" to true,
                "offlineGraceHours" to LicenseConstants.DEFAULT_OFFLINE_GRACE_HOURS,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document("license_config/public").set(publicPayload, SetOptions.merge()).await()

            seedDefaultCatalogIfMissing()
            logHistory(uid, "OWNER_SETUP", "Owner License configured for ${ownerUsername.trim()} (PBKDF2-HMAC-SHA256).")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "license_config/owner_private")
            Result.failure(e)
        }
    }

    suspend fun verifyOwnerPasscode(username: String, passcode: String): Result<Boolean> {
        return try {
            val snap = db.document("license_config/owner_private").get().await()
            val cfg = snap.toObject(LicenseOwnerPrivate::class.java)
                ?: return Result.failure(IllegalStateException("Owner credential setup has not been completed yet."))
            if (!cfg.ownerUsername.equals(username.trim(), ignoreCase = true)) {
                return Result.success(false)
            }
            Result.success(LicenseCrypto.verifyPasscode(passcode, cfg.passcodeSalt, cfg.passcodeHash))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.GET, "license_config/owner_private")
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCatalogIfMissing(): Result<Unit> {
        return try {
            for (seed in LicenseRulesEngine.DEFAULT_PLANS) {
                val docRef = db.collection("license_plans").document(seed.id)
                if (!docRef.get().await().exists()) {
                    docRef.set(
                        mapOf(
                            "name" to seed.name,
                            "description" to seed.description,
                            "tier" to seed.tier,
                            "durationDays" to seed.durationDays,
                            "priceInr" to seed.priceInr,
                            "maxDevices" to seed.maxDevices,
                            "isActive" to true,
                            "isLifetime" to seed.isLifetime,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "license_plans")
            Result.failure(e)
        }
    }

    // --- Owner: Create/Update Plans ---
    suspend fun savePlan(
        planId: String,
        name: String,
        description: String,
        tier: String,
        durationDays: Int,
        priceInr: Int,
        maxDevices: Int,
        isActive: Boolean,
        isLifetime: Boolean
    ): Result<Unit> {
        if (name.trim().length < 2) return Result.failure(IllegalArgumentException("Plan name must be at least 2 characters."))
        return try {
            val uid = requireUserId()
            val cleanId = planId.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "custom_${System.currentTimeMillis()}" }
            db.collection("license_plans").document(cleanId).set(
                mapOf(
                    "name" to name.trim().take(80),
                    "description" to description.trim().take(400),
                    "tier" to if (isLifetime) "LIFETIME" else tier,
                    "durationDays" to if (isLifetime) 0 else durationDays.coerceIn(1, 3650),
                    "priceInr" to priceInr.coerceIn(0, 500000),
                    "maxDevices" to maxDevices.coerceIn(1, 25),
                    "isActive" to isActive,
                    "isLifetime" to isLifetime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(uid, "PLAN_UPDATED", "Updated plan '$name' (INR $priceInr, $maxDevices devices).")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "license_plans")
            Result.failure(e)
        }
    }

    // --- Owner: Issue Unique Activation Code (stores ONLY SHA-256 hash in Firestore!) ---
    suspend fun generateActivationCode(
        plan: LicensePlan,
        assignedEmail: String,
        codeValidDays: Int = 30
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val rawCode = LicenseCrypto.generateActivationCode()
            val codeHash = LicenseCrypto.sha256Hex(LicenseCrypto.normalizeActivationCode(rawCode))
            val preview = LicenseCrypto.maskActivationCode(rawCode)
            val expiresMs = System.currentTimeMillis() + codeValidDays.coerceIn(1, 365) * 86_400_000L

            val payload = hashMapOf<String, Any>(
                "codeHash" to codeHash,
                "codePreview" to preview,
                "planId" to plan.id,
                "planName" to plan.name,
                "tier" to plan.tier,
                "durationDays" to plan.durationDays,
                "maxDevices" to plan.maxDevices,
                "status" to "UNUSED",
                "assignedEmail" to assignedEmail.trim().lowercase().take(200),
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "codeExpiresAt" to Timestamp(Date(expiresMs))
            )
            db.collection("activation_codes").document(codeHash).set(payload).await()
            logHistory(uid, "CODE_CREATED", "Issued code $preview for ${plan.name}.")
            Result.success(rawCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.CREATE, "activation_codes")
            Result.failure(e)
        }
    }

    suspend fun revokeActivationCode(codeHash: String, preview: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("activation_codes").document(codeHash).update("status", "REVOKED").await()
            logHistory(uid, "CODE_REVOKED", "Revoked activation code $preview.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "activation_codes/$codeHash")
            Result.failure(e)
        }
    }

    // --- Zero-Trust Atomic Customer Activation Code Redemption ---
    suspend fun activateWithCode(
        licenseUsername: String,
        passcode: String,
        rawActivationCode: String,
        emailOverride: String
    ): Result<UserLicenseRecord> {
        if (!isNetworkAvailable()) {
            return Result.failure(IllegalStateException("Internet connection is required to verify and activate a license code."))
        }
        val uErr = LicenseRulesEngine.validateUsername(licenseUsername)
        if (uErr != null) return Result.failure(IllegalArgumentException(uErr))
        val pErr = LicenseRulesEngine.validatePasswordStrength(passcode)
        if (pErr != null) return Result.failure(IllegalArgumentException(pErr))
        val normalizedCode = LicenseCrypto.normalizeActivationCode(rawActivationCode)
        if (normalizedCode.length < 8) {
            return Result.failure(IllegalArgumentException("Please enter a valid activation code (e.g. MAYA-XXXX-XXXX-XXXX)."))
        }

        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
            val uid = user.uid
            val email = emailOverride.trim().ifBlank { user.email.orEmpty() }
            val codeHash = LicenseCrypto.sha256Hex(normalizedCode)
            val hashed = LicenseCrypto.hashPasscode(passcode)

            val codeRef = db.collection("activation_codes").document(codeHash)
            val licenseRef = db.collection("licenses").document(uid)

            db.runTransaction { tx ->
                val codeSnap = tx.get(codeRef)
                if (!codeSnap.exists()) {
                    throw IllegalArgumentException("Activation code not found. Verify the key or contact support.")
                }
                val codeStatus = codeSnap.getString("status").orEmpty()
                if (codeStatus != "UNUSED") {
                    throw IllegalStateException("This activation code is already $codeStatus.")
                }
                val assigned = codeSnap.getString("assignedEmail").orEmpty()
                if (assigned.isNotBlank() && !assigned.equals(user.email.orEmpty(), ignoreCase = true)) {
                    throw SecurityException("This activation code is assigned to a different email address.")
                }
                val codeExpiry = codeSnap.getTimestamp("codeExpiresAt")
                if (codeExpiry != null && codeExpiry.toDate().time <= System.currentTimeMillis()) {
                    throw IllegalStateException("This activation code has expired.")
                }

                val existingLicenseSnap = tx.get(licenseRef)
                if (existingLicenseSnap.exists() && existingLicenseSnap.getString("tier") == LicenseTier.OWNER.code) {
                    throw IllegalStateException("Your account already holds the Lifetime Professional Owner License.")
                }

                val tier = codeSnap.getString("tier") ?: "PREMIUM"
                val planId = codeSnap.getString("planId") ?: "monthly_premium"
                val planName = codeSnap.getString("planName") ?: "Premium"
                val durationDays = (codeSnap.get("durationDays") as? Number)?.toInt() ?: 30
                val maxDevices = (codeSnap.get("maxDevices") as? Number)?.toInt() ?: 2

                val newExpiryMs = if (tier == "LIFETIME" || durationDays <= 0) {
                    null
                } else {
                    val baseMs = maxOf(
                        System.currentTimeMillis(),
                        existingLicenseSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
                    )
                    baseMs + durationDays * 86_400_000L
                }

                tx.update(
                    codeRef,
                    mapOf(
                        "status" to "REDEEMED",
                        "redeemedByUid" to uid,
                        "redeemedByUsername" to licenseUsername.trim().take(60),
                        "redeemedAt" to FieldValue.serverTimestamp()
                    )
                )

                val licenseData = hashMapOf<String, Any>(
                    "userId" to uid,
                    "licenseUsername" to licenseUsername.trim().take(60),
                    "email" to email.take(200),
                    "tier" to tier,
                    "status" to LicenseStatus.ACTIVE.code,
                    "planId" to planId,
                    "planName" to planName,
                    "activationCodeHash" to codeHash,
                    "maxDevices" to maxDevices,
                    "lastVerifiedAt" to FieldValue.serverTimestamp(),
                    "paymentStatus" to PaymentVerificationStatus.VERIFIED.code,
                    "passcodeHash" to hashed.hashBase64,
                    "passcodeSalt" to hashed.saltBase64,
                    "hashAlgorithm" to hashed.algorithm,
                    "createdAt" to (existingLicenseSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (newExpiryMs != null) {
                    licenseData["expiresAt"] = Timestamp(Date(newExpiryMs))
                }
                tx.set(licenseRef, licenseData)
            }.await()

            registerCurrentDevice()
            logHistory(uid, "ACTIVATED", "License activated for username '${licenseUsername.trim()}'.")
            val updated = licenseRef.get().await()
                .toObject(UserLicenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!
            saveVerifiedCache(updated)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "licenses/activate")
            Result.failure(e)
        }
    }

    // --- Owner: Customer License Lifecycle Actions ---
    suspend fun updateCustomerLicenseStatus(targetUserId: String, newStatus: LicenseStatus, note: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("licenses").document(targetUserId)
            val snap = ref.get().await()
            if (snap.getString("tier") == LicenseTier.OWNER.code && newStatus != LicenseStatus.ACTIVE) {
                return Result.failure(IllegalStateException("The Lifetime Professional Owner License cannot be suspended or downgraded."))
            }
            ref.update(
                mapOf(
                    "status" to newStatus.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(targetUserId, newStatus.code, "Owner set status to ${newStatus.label}. $note".trim())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "licenses/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun extendCustomerLicense(targetUserId: String, extraDays: Int): Result<Unit> {
        return try {
            val ref = db.collection("licenses").document(targetUserId)
            val snap = ref.get().await()
            val currentExp = snap.getTimestamp("expiresAt")?.toDate()?.time ?: System.currentTimeMillis()
            val newExp = maxOf(currentExp, System.currentTimeMillis()) + extraDays.coerceIn(1, 3650) * 86_400_000L
            ref.update(
                mapOf(
                    "status" to LicenseStatus.ACTIVE.code,
                    "expiresAt" to Timestamp(Date(newExp)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(targetUserId, "RENEWED", "Owner extended license by $extraDays days.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "licenses/$targetUserId")
            Result.failure(e)
        }
    }

    // --- Device Registration & Management ---
    suspend fun registerCurrentDevice(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val hash = getCurrentDeviceIdHash()
            val docId = "${uid}_${hash.take(16)}"
            val ref = db.collection("registered_devices").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "deviceModel" to getCurrentDeviceLabel(),
                        "androidVersion" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        "appVersion" to BuildConfig.VERSION_NAME,
                        "status" to "ACTIVE",
                        "lastSeenAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "deviceIdHash" to hash,
                        "deviceModel" to getCurrentDeviceLabel(),
                        "androidVersion" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        "appVersion" to BuildConfig.VERSION_NAME,
                        "status" to "ACTIVE",
                        "registeredAt" to FieldValue.serverTimestamp(),
                        "lastSeenAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logHistory(uid, "DEVICE_REGISTERED", "Registered device: ${getCurrentDeviceLabel()}.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.WRITE, "registered_devices")
            Result.failure(e)
        }
    }

    suspend fun removeDevice(deviceDocId: String, targetUserId: String, model: String): Result<Unit> {
        return try {
            db.collection("registered_devices").document(deviceDocId).delete().await()
            logHistory(targetUserId, "DEVICE_REMOVED", "Removed device: $model.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.DELETE, "registered_devices/$deviceDocId")
            Result.failure(e)
        }
    }

    // --- Manual Payment Verification Requests (NEVER auto-activates!) ---
    suspend fun submitPaymentInquiry(plan: LicensePlan, referenceNote: String): Result<Unit> {
        if (referenceNote.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Please enter your transaction reference or inquiry note."))
        }
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
            db.collection("payment_records").add(
                mapOf(
                    "userId" to user.uid,
                    "email" to user.email.orEmpty().take(200),
                    "planId" to plan.id,
                    "planName" to plan.name,
                    "amountInr" to plan.priceInr,
                    "referenceNote" to referenceNote.trim().take(300),
                    "status" to PaymentVerificationStatus.PENDING_VERIFICATION.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(user.uid, "PAYMENT_REQUESTED", "Submitted payment verification request for ${plan.name}.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.CREATE, "payment_records")
            Result.failure(e)
        }
    }

    suspend fun reviewPaymentInquiry(recordId: String, targetUserId: String, newStatus: PaymentVerificationStatus): Result<Unit> {
        return try {
            db.collection("payment_records").document(recordId).update(
                mapOf(
                    "status" to newStatus.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(targetUserId, "PAYMENT_${newStatus.code}", "Owner marked payment inquiry as ${newStatus.label}.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "payment_records/$recordId")
            Result.failure(e)
        }
    }

    suspend fun updateLifetimeCustomerToggle(enabled: Boolean): Result<Unit> {
        return try {
            db.document("license_config/public").set(
                mapOf(
                    "ownerBrand" to LicenseConstants.OWNER_DISPLAY_NAME,
                    "supportPhone" to LicenseConstants.SUPPORT_PHONE_DISPLAY,
                    "lifetimeCustomerEnabled" to enabled,
                    "offlineGraceHours" to LicenseConstants.DEFAULT_OFFLINE_GRACE_HOURS,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "license_config/public")
            Result.failure(e)
        }
    }

    suspend fun changeMyPasscode(newPasscode: String): Result<Unit> {
        val err = LicenseRulesEngine.validatePasswordStrength(newPasscode)
        if (err != null) return Result.failure(IllegalArgumentException(err))
        return try {
            val uid = requireUserId()
            val hashed = LicenseCrypto.hashPasscode(newPasscode)
            db.collection("licenses").document(uid).update(
                mapOf(
                    "passcodeHash" to hashed.hashBase64,
                    "passcodeSalt" to hashed.saltBase64,
                    "hashAlgorithm" to hashed.algorithm,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logHistory(uid, "PASSCODE_CHANGED", "Updated account security passcode (PBKDF2-HMAC-SHA256).")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, LicenseOpType.UPDATE, "licenses")
            Result.failure(e)
        }
    }

    private suspend fun logHistory(userId: String, action: String, detail: String) {
        val actor = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("activation_history").add(
                mapOf(
                    "userId" to userId,
                    "actorUid" to actor,
                    "action" to action.take(60),
                    "detail" to detail.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
