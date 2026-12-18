package com.babudivana.maya.licensing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class LicenseUiState(
    val isLoading: Boolean = false,
    val myLicense: UserLicenseRecord? = null,
    val entitlements: LicenseEntitlements = LicenseEntitlements(),
    val publicConfig: LicensePublicConfig = LicensePublicConfig(),
    val ownerPrivate: LicenseOwnerPrivate? = null,
    val plans: List<LicensePlan> = emptyList(),
    val myDevices: List<RegisteredDeviceRecord> = emptyList(),
    val myHistory: List<ActivationHistoryRecord> = emptyList(),
    // Owner-only dashboard collections (empty unless verified Owner)
    val allLicenses: List<UserLicenseRecord> = emptyList(),
    val allCodes: List<ActivationCodeRecord> = emptyList(),
    val allDevices: List<RegisteredDeviceRecord> = emptyList(),
    val allPayments: List<PaymentInquiryRecord> = emptyList(),
    val allHistory: List<ActivationHistoryRecord> = emptyList(),
    // Feedback
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastGeneratedCode: String? = null
)

class LicenseViewModel(
    val repository: LicenseFirestoreRepository,
    private val userUid: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(LicenseUiState(isLoading = true))
    val uiState: StateFlow<LicenseUiState> = _uiState.asStateFlow()

    private val listenerJobs = mutableListOf<Job>()

    init {
        if (userUid.isNotBlank()) {
            initializeSession()
        }
    }

    private fun currentUserEmail(): String? = Firebase.auth.currentUser?.email
    private fun currentUserEmailVerified(): Boolean = Firebase.auth.currentUser?.isEmailVerified == true

    private fun recomputeEntitlements(
        record: UserLicenseRecord?,
        offline: Boolean = false,
        lastVerifiedMs: Long = System.currentTimeMillis()
    ): LicenseEntitlements {
        val graceHours = _uiState.value.publicConfig.offlineGraceHours
        return LicenseRulesEngine.resolveEntitlements(
            record = record,
            signedInEmail = currentUserEmail(),
            emailVerified = currentUserEmailVerified(),
            isOffline = offline,
            lastVerifiedMs = lastVerifiedMs,
            offlineGraceHours = graceHours
        )
    }

    private fun initializeSession() {
        // Pre-load verified offline cache immediately so UI shows status safely even with weak signal
        val cached = repository.readVerifiedCache(userUid)
        if (cached != null && !repository.isNetworkAvailable()) {
            val (rec, verifiedMs) = cached
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                myLicense = rec,
                entitlements = recomputeEntitlements(rec, offline = true, lastVerifiedMs = verifiedMs)
            )
        }

        // Ensure baseline license doc exists online
        viewModelScope.launch {
            if (repository.isNetworkAvailable()) {
                repository.ensureLicenseDocument().onSuccess { rec ->
                    val ent = recomputeEntitlements(rec, offline = false)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        myLicense = rec,
                        entitlements = ent
                    )
                    if (ent.hasOwnerAccess) {
                        attachOwnerListeners()
                    }
                }.onFailure { err ->
                    val fallback = repository.readVerifiedCache(userUid)
                    if (fallback != null) {
                        val (rec, verifiedMs) = fallback
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            myLicense = rec,
                            entitlements = recomputeEntitlements(rec, offline = true, lastVerifiedMs = verifiedMs),
                            errorMessage = err.localizedMessage ?: "Unable to reach license server."
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            entitlements = recomputeEntitlements(null, offline = true, lastVerifiedMs = 0L),
                            errorMessage = err.localizedMessage ?: "Unable to reach license server."
                        )
                    }
                }
            }
        }

        // Attach real-time scoped listeners for signed-in user
        listenerJobs += viewModelScope.launch {
            repository.observeMyLicense(userUid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "License verification stream interrupted."
                    )
                }
                .collect { rec ->
                    val ent = recomputeEntitlements(rec, offline = !repository.isNetworkAvailable())
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        myLicense = rec,
                        entitlements = ent
                    )
                    if (ent.hasOwnerAccess) {
                        attachOwnerListeners()
                    }
                }
        }
        listenerJobs += viewModelScope.launch {
            repository.observePublicConfig().collect { cfg ->
                if (cfg != null) {
                    _uiState.value = _uiState.value.copy(publicConfig = cfg)
                }
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observePlans().collect { plans ->
                _uiState.value = _uiState.value.copy(plans = plans)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeMyDevices(userUid).collect { devices ->
                _uiState.value = _uiState.value.copy(myDevices = devices)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeMyHistory(userUid).collect { history ->
                _uiState.value = _uiState.value.copy(myHistory = history)
            }
        }
    }

    private var ownerListenersAttached = false
    private fun attachOwnerListeners() {
        if (ownerListenersAttached) return
        ownerListenersAttached = true

        listenerJobs += viewModelScope.launch {
            repository.observeOwnerPrivate().collect { priv ->
                _uiState.value = _uiState.value.copy(ownerPrivate = priv)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeAllLicensesForOwner().collect { list ->
                _uiState.value = _uiState.value.copy(allLicenses = list)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeAllCodesForOwner().collect { list ->
                _uiState.value = _uiState.value.copy(allCodes = list)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeAllDevicesForOwner().collect { list ->
                _uiState.value = _uiState.value.copy(allDevices = list)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeAllPaymentsForOwner().collect { list ->
                _uiState.value = _uiState.value.copy(allPayments = list)
            }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeAllHistoryForOwner().collect { list ->
                _uiState.value = _uiState.value.copy(allHistory = list)
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
    }

    fun clearGeneratedCode() {
        _uiState.value = _uiState.value.copy(lastGeneratedCode = null)
    }

    fun verifyNow() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, statusMessage = null, errorMessage = null)
            repository.verifyLicenseNow()
                .onSuccess { rec ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        myLicense = rec,
                        entitlements = recomputeEntitlements(rec, offline = false),
                        statusMessage = "License verified against server."
                    )
                }
                .onFailure { err ->
                    val cached = repository.readVerifiedCache(userUid)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        entitlements = cached?.let { recomputeEntitlements(it.first, offline = true, lastVerifiedMs = it.second) }
                            ?: _uiState.value.entitlements,
                        errorMessage = err.localizedMessage ?: "Verification failed."
                    )
                }
        }
    }

    fun activateLicense(username: String, passcode: String, activationCode: String, email: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, statusMessage = null, errorMessage = null)
            repository.activateWithCode(username, passcode, activationCode, email)
                .onSuccess { rec ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        myLicense = rec,
                        entitlements = recomputeEntitlements(rec, offline = false),
                        statusMessage = "License activated successfully (${rec.planName})."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Activation failed."
                    )
                }
        }
    }

    fun registerThisDevice() {
        viewModelScope.launch {
            repository.registerCurrentDevice()
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Device registered securely.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Device registration failed.") }
        }
    }

    fun removeDevice(device: RegisteredDeviceRecord) {
        viewModelScope.launch {
            repository.removeDevice(device.id, device.userId, device.deviceModel)
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Removed ${device.deviceModel}.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Failed to remove device.") }
        }
    }

    fun submitPaymentInquiry(plan: LicensePlan, referenceNote: String) {
        viewModelScope.launch {
            repository.submitPaymentInquiry(plan, referenceNote)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        statusMessage = "Verification request sent for ${plan.name}. Your license activates only after verified payment confirmation."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Could not submit request.")
                }
        }
    }

    fun changePasscode(newPasscode: String) {
        viewModelScope.launch {
            repository.changeMyPasscode(newPasscode)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(statusMessage = "Account security passcode updated (salted PBKDF2-HMAC-SHA256).")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Could not update passcode.")
                }
        }
    }

    // --- Owner Operations ---
    fun completeOwnerSetup(ownerUsername: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, statusMessage = null, errorMessage = null)
            repository.completeOwnerSetup(ownerUsername, newPassword)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        statusMessage = "Owner License security setup saved for Babu Divana rtx."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Owner setup failed."
                    )
                }
        }
    }

    fun seedPlans() {
        viewModelScope.launch {
            repository.seedDefaultCatalogIfMissing()
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Default subscription plans initialized.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun savePlan(
        planId: String,
        name: String,
        description: String,
        durationDays: Int,
        priceInr: Int,
        maxDevices: Int,
        isActive: Boolean,
        isLifetime: Boolean
    ) {
        viewModelScope.launch {
            repository.savePlan(
                planId = planId,
                name = name,
                description = description,
                tier = if (isLifetime) "LIFETIME" else "PREMIUM",
                durationDays = durationDays,
                priceInr = priceInr,
                maxDevices = maxDevices,
                isActive = isActive,
                isLifetime = isLifetime
            ).onSuccess {
                _uiState.value = _uiState.value.copy(statusMessage = "Saved plan '$name'.")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Failed to save plan.")
            }
        }
    }

    fun generateCode(plan: LicensePlan, assignedEmail: String, validDays: Int = 30) {
        viewModelScope.launch {
            repository.generateActivationCode(plan, assignedEmail, validDays)
                .onSuccess { rawCode ->
                    _uiState.value = _uiState.value.copy(
                        lastGeneratedCode = rawCode,
                        statusMessage = "Generated unique activation code for ${plan.name}. Copy it now — only its SHA-256 hash is stored on the server."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage ?: "Failed to generate code.")
                }
        }
    }

    fun revokeCode(code: ActivationCodeRecord) {
        viewModelScope.launch {
            repository.revokeActivationCode(code.codeHash, code.codePreview)
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Revoked ${code.codePreview}.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun setCustomerStatus(targetUid: String, status: LicenseStatus, note: String = "") {
        viewModelScope.launch {
            repository.updateCustomerLicenseStatus(targetUid, status, note)
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Updated license status to ${status.label}.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun extendCustomer(targetUid: String, days: Int) {
        viewModelScope.launch {
            repository.extendCustomerLicense(targetUid, days)
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Extended license by $days days.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun reviewPayment(record: PaymentInquiryRecord, newStatus: PaymentVerificationStatus) {
        viewModelScope.launch {
            repository.reviewPaymentInquiry(record.id, record.userId, newStatus)
                .onSuccess { _uiState.value = _uiState.value.copy(statusMessage = "Payment marked ${newStatus.label}.") }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun toggleLifetimeCustomer(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateLifetimeCustomerToggle(enabled)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        statusMessage = if (enabled) "Lifetime Customer License enabled." else "Lifetime Customer License paused."
                    )
                }
                .onFailure { err -> _uiState.value = _uiState.value.copy(errorMessage = err.localizedMessage) }
        }
    }

    override fun onCleared() {
        listenerJobs.forEach { it.cancel() }
        super.onCleared()
    }

    class Factory(
        private val repository: LicenseFirestoreRepository,
        private val userUid: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LicenseViewModel(repository, userUid) as T
        }
    }
}
