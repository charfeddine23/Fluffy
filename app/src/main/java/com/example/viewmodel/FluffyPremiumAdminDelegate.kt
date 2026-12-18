package com.example.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestStatus
import com.example.data.repository.FirebaseSyncRepository
import com.example.ui.theme.translateText
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

internal class FluffyPremiumAdminDelegate(
    private val vm: FluffyViewModel
) {

    fun premiumPrefKeyForUid(uid: String?): String =
        if (uid.isNullOrBlank()) "is_premium_guest" else "is_premium_uid_$uid"

    fun startPremiumRequestSync(uid: String, email: String?) {
        if (uid.isBlank()) return
        vm.premiumSyncJob?.cancel()
        vm.adminDataSyncJob?.cancel()
        vm.premiumSyncJob = vm.viewModelScope.launch {
            launch {
                FirebaseSyncRepository.observeOwnPremiumRequest(vm.getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { req ->
                        vm.ownPremiumRequest.value = req
                        if (!vm.isAdminUser.value) {
                            val nowMs = System.currentTimeMillis()
                            val active = req?.isCurrentlyActive(nowMs) == true
                            if (active && !vm.isPremium.value) {
                                applyAuthoritativePremiumState(
                                    enabled = true,
                                    uid = uid,
                                    syncSettings = true,
                                    statusMessage = if (vm.isArabic.value) {
                                        "تمت الموافقة على طلبك! وضع Premium مفعّل الآن 👑✨"
                                    } else {
                                        "Your Premium request was approved! Premium Mode is now active 👑✨"
                                    }
                                )
                            } else if (!active && vm.isPremium.value) {
                                val msg = when {
                                    req?.isExpired(nowMs) == true -> if (vm.isArabic.value) {
                                        "انتهت مدة اشتراك Premium — يمكنك إرسال طلب تجديد"
                                    } else {
                                        "Your Premium period expired — submit a renewal request"
                                    }
                                    req?.parsedStatus == PremiumRequestStatus.REJECTED -> if (vm.isArabic.value) {
                                        "تم إيقاف وضع Premium من قبل المشرف"
                                    } else {
                                        "Premium access was revoked by Admin"
                                    }
                                    else -> null
                                }
                                applyAuthoritativePremiumState(
                                    enabled = false,
                                    uid = uid,
                                    syncSettings = true,
                                    statusMessage = msg
                                )
                            }
                        }
                    }
            }

            launch {
                FirebaseSyncRepository.observeOwnDriveAccessRequest(vm.getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { req ->
                        vm.ownDriveAccessRequest.value = req
                    }
            }

            launch {
                FirebaseSyncRepository.observeIsEmailAdmin(vm.getApplication(), email)
                    .catch { /* logged inside repository */ }
                    .collect { isListed ->
                        val adminEffective = AdminAccountPolicy.isPrimaryAdminEmail(email) || isListed
                        vm.isAdminUser.value = adminEffective
                        if (adminEffective) {
                            vm.isPremium.value = true
                            vm.remainingFreeAiQuota.value = Int.MAX_VALUE
                            if (vm.adminDataSyncJob?.isActive != true) {
                                vm.adminDataSyncJob = launch {
                                    launch {
                                        FirebaseSyncRepository.observeAllPremiumRequestsForAdmin(
                                            context = vm.getApplication(),
                                            adminEmail = email,
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { items ->
                                                vm.adminPremiumRequests.value = items
                                            }
                                    }
                                    launch {
                                        FirebaseSyncRepository.observeAllDriveAccessRequestsForAdmin(
                                            context = vm.getApplication(),
                                            adminEmail = email,
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { items ->
                                                vm.adminDriveAccessRequests.value = items
                                            }
                                    }
                                    launch {
                                        FirebaseSyncRepository.observeAdminList(
                                            context = vm.getApplication(),
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { admins ->
                                                vm.secondaryAdmins.value = admins
                                                vm.applyPrefs {
                                                    putStringSet(
                                                        "cached_admin_emails",
                                                        admins.map { it.email }.toSet()
                                                    )
                                                }
                                            }
                                    }
                                    launch {
                                        FirebaseSyncRepository.observeAllCrashReportsForAdmin(
                                            context = vm.getApplication(),
                                            adminEmail = email,
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { reports ->
                                                vm.adminCrashReports.value = reports
                                            }
                                    }
                                }
                            }
                        } else {
                            vm.adminDataSyncJob?.cancel()
                            vm.adminDataSyncJob = null
                            vm.adminPremiumRequests.value = emptyList()
                            vm.adminDriveAccessRequests.value = emptyList()
                            vm.adminCrashReports.value = emptyList()
                            vm.secondaryAdmins.value = emptyList()
                            val activeByRequest = vm.ownPremiumRequest.value?.isCurrentlyActive() == true
                            applyAuthoritativePremiumState(
                                enabled = activeByRequest,
                                uid = uid,
                                syncSettings = false
                            )
                        }
                    }
            }
        }
    }

    fun applyAuthoritativePremiumState(
        enabled: Boolean,
        uid: String?,
        syncSettings: Boolean = true,
        statusMessage: String? = null
    ) {
        val changed = vm.isPremium.value != enabled
        vm.isPremium.value = enabled
        vm.remainingFreeAiQuota.value =
            com.example.data.model.AiDailyQuotaTracker.getRemainingToday(vm.prefs, enabled)
        vm.applyPrefs {
            remove("is_premium")
            if (!uid.isNullOrBlank()) {
                putBoolean(premiumPrefKeyForUid(uid), enabled)
            }
        }
        if (syncSettings && changed) {
            vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = true)
        }
        if (!statusMessage.isNullOrBlank()) {
            vm.showSnackbar(statusMessage)
        }
    }

    fun submitPremiumActivationRequest(
        note: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) {
        val user = vm.currentUser.value
        if (user == null || user.uid.isBlank() || user.email.isNullOrBlank()) {
            vm.openAuthDialog()
            vm.showSnackbar(
                if (vm.isArabic.value) "يرجى ربط حساب Google أولاً لإرسال طلب تفعيل Premium"
                else "Please link your Google account first to request Premium activation"
            )
            return
        }
        if (vm.isAdminUser.value) {
            vm.isPremium.value = true
            vm.remainingFreeAiQuota.value = Int.MAX_VALUE
            return
        }
        if (vm.isSubmittingPremiumRequest.value) return
        vm.viewModelScope.launch {
            vm.isSubmittingPremiumRequest.value = true
            val result = FirebaseSyncRepository.submitPremiumActivationRequest(
                context = vm.getApplication(),
                user = user,
                note = note,
                planDuration = planDuration
            )
            vm.isSubmittingPremiumRequest.value = false
            result.onSuccess { item ->
                vm.ownPremiumRequest.value = item
                if (item.isCurrentlyActive()) {
                    applyAuthoritativePremiumState(
                        enabled = true,
                        uid = user.uid,
                        syncSettings = true,
                        statusMessage = if (vm.isArabic.value) {
                            "تمت الموافقة على طلبك! وضع Premium مفعّل الآن 👑✨"
                        } else {
                            "Your Premium request was approved! Premium Mode is now active 👑✨"
                        }
                    )
                } else {
                    vm.showSnackbar(
                        if (vm.isArabic.value) "تم إرسال طلب التفعيل بنجاح — بانتظار موافقة المشرف ✨"
                        else "Activation request sent — awaiting admin approval ✨"
                    )
                }
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر إرسال الطلب: ${err.localizedMessage ?: "تحقق من الاتصال"}"
                    else "Failed to send request: ${err.localizedMessage ?: "Check connection"}"
                )
            }
        }
    }

    fun reviewPremiumRequest(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.reviewingRequestUserId.value != null) return
        vm.viewModelScope.launch {
            vm.reviewingRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.reviewPremiumRequest(
                context = vm.getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                approve = approve,
                rejectionReason = rejectionReason,
                planDuration = planDuration,
                allowAdmin = vm.isAdminUser.value
            )
            vm.reviewingRequestUserId.value = null
            result.onSuccess {
                val now = System.currentTimeMillis()
                val newExpiresAt = if (approve) planDuration.computeExpiresAt(now) else 0L
                val cleanReason = if (approve) "" else rejectionReason.trim().take(300)
                vm.adminPremiumRequests.value = vm.adminPremiumRequests.value.map { item ->
                    if (item.userId == targetUserId) {
                        item.copy(
                            status = if (approve) PremiumRequestStatus.APPROVED.id else PremiumRequestStatus.REJECTED.id,
                            reviewedByEmail = email?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL,
                            rejectionReason = cleanReason,
                            planDuration = planDuration.id,
                            expiresAt = newExpiresAt,
                            updatedAt = now
                        )
                    } else item
                }
                vm.showSnackbar(
                    if (approve) {
                        if (vm.isArabic.value) "تم قبول الطلب وتفعيل وضع Premium للمستخدم ✓"
                        else "Request approved and Premium activated ✓"
                    } else {
                        if (vm.isArabic.value) "تم رفض طلب الانضمام"
                        else "Premium request rejected"
                    }
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر تحديث الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to update request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun deletePremiumRequest(targetUserId: String) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.reviewingRequestUserId.value != null) return
        vm.viewModelScope.launch {
            vm.reviewingRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.deletePremiumRequest(
                context = vm.getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                allowAdmin = vm.isAdminUser.value
            )
            vm.reviewingRequestUserId.value = null
            result.onSuccess {
                vm.adminPremiumRequests.value = vm.adminPremiumRequests.value.filterNot { it.userId == targetUserId }
                vm.showSnackbar(if (vm.isArabic.value) "تم حذف الطلب من القائمة" else "Request deleted")
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر حذف الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to delete request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun submitDriveAccessRequest(note: String = "") {
        val user = vm.currentUser.value
        if (user == null || user.uid.isBlank() || user.email.isNullOrBlank()) {
            vm.openAuthDialog()
            vm.showSnackbar(
                if (vm.isArabic.value) "يرجى ربط حساب Google أولاً لإرسال طلب Google Drive إلى المشرف"
                else "Please link your Google account first to request Google Drive access"
            )
            return
        }
        if (vm.isSubmittingDriveAccessRequest.value) return
        vm.viewModelScope.launch {
            vm.isSubmittingDriveAccessRequest.value = true
            val result = FirebaseSyncRepository.submitDriveAccessRequest(
                context = vm.getApplication(),
                user = user,
                note = note
            )
            vm.isSubmittingDriveAccessRequest.value = false
            result.onSuccess { item ->
                vm.ownDriveAccessRequest.value = item
                vm.showSnackbar(
                    if (item.parsedStatus == PremiumRequestStatus.APPROVED) {
                        if (vm.isArabic.value) "تمت الموافقة على وصولك إلى Google Drive ✓"
                        else "Your Google Drive invite access is already approved ✓"
                    } else {
                        if (vm.isArabic.value) "تم إرسال طلب Google Drive إلى المشرف بنجاح"
                        else "Google Drive access request sent to administrator"
                    }
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر إرسال الطلب: ${err.localizedMessage ?: "تحقق من الاتصال"}"
                    else "Failed to send request: ${err.localizedMessage ?: "Check connection"}"
                )
            }
        }
    }

    fun reviewDriveAccessRequest(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = ""
    ) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.reviewingDriveRequestUserId.value != null) return
        vm.viewModelScope.launch {
            vm.reviewingDriveRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.reviewDriveAccessRequest(
                context = vm.getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                approve = approve,
                rejectionReason = rejectionReason,
                allowAdmin = vm.isAdminUser.value
            )
            vm.reviewingDriveRequestUserId.value = null
            result.onSuccess {
                val now = System.currentTimeMillis()
                val cleanReason = if (approve) "" else rejectionReason.trim().take(300)
                val wasApproved = vm.adminDriveAccessRequests.value
                    .firstOrNull { it.userId == targetUserId }
                    ?.parsedStatus == PremiumRequestStatus.APPROVED
                vm.adminDriveAccessRequests.value = vm.adminDriveAccessRequests.value.map { item ->
                    if (item.userId == targetUserId) {
                        item.copy(
                            status = if (approve) PremiumRequestStatus.APPROVED.id else PremiumRequestStatus.REJECTED.id,
                            reviewedByEmail = email?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL,
                            rejectionReason = cleanReason,
                            updatedAt = now
                        )
                    } else item
                }
                vm.showSnackbar(
                    if (approve) {
                        if (vm.isArabic.value) "تمت الموافقة على دعوة Google Drive للمستخدم ✓"
                        else "Google Drive invite request approved ✓"
                    } else if (wasApproved) {
                        if (vm.isArabic.value) "تم سحب ترخيص Google Drive من الحساب"
                        else "Google Drive access revoked for account"
                    } else {
                        if (vm.isArabic.value) "تم رفض طلب Google Drive"
                        else "Google Drive request declined"
                    }
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر تحديث الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to update request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun deleteDriveAccessRequest(targetUserId: String) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.reviewingDriveRequestUserId.value != null) return
        vm.viewModelScope.launch {
            vm.reviewingDriveRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.deleteDriveAccessRequest(
                context = vm.getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                allowAdmin = vm.isAdminUser.value
            )
            vm.reviewingDriveRequestUserId.value = null
            result.onSuccess {
                vm.adminDriveAccessRequests.value =
                    vm.adminDriveAccessRequests.value.filterNot { it.userId == targetUserId }
                vm.showSnackbar(if (vm.isArabic.value) "تم حذف طلب Google Drive" else "Drive request deleted")
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر حذف الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to delete request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun addSecondaryAdmin(targetEmail: String) {
        val email = vm.currentUser.value?.email
        if (!AdminAccountPolicy.isPrimaryAdminEmail(email) || vm.isManagingAdmins.value) return
        vm.viewModelScope.launch {
            vm.isManagingAdmins.value = true
            val result = FirebaseSyncRepository.addSecondaryAdmin(
                context = vm.getApplication(),
                primaryAdminEmail = email,
                targetEmail = targetEmail
            )
            vm.isManagingAdmins.value = false
            result.onSuccess { entry ->
                if (vm.secondaryAdmins.value.none { it.email.equals(entry.email, ignoreCase = true) }) {
                    vm.secondaryAdmins.value = (vm.secondaryAdmins.value + entry).sortedBy { it.email }
                }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تمت إضافة ${entry.email} كمشرف ✓"
                    else "Added ${entry.email} as Admin ✓"
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر إضافة المشرف: ${err.localizedMessage ?: "بريد غير صالح"}"
                    else "Could not add admin: ${err.localizedMessage ?: "Invalid email"}"
                )
            }
        }
    }

    fun removeSecondaryAdmin(targetEmail: String) {
        val email = vm.currentUser.value?.email
        if (!AdminAccountPolicy.isPrimaryAdminEmail(email) || vm.isManagingAdmins.value) return
        vm.viewModelScope.launch {
            vm.isManagingAdmins.value = true
            val result = FirebaseSyncRepository.removeSecondaryAdmin(
                context = vm.getApplication(),
                primaryAdminEmail = email,
                targetEmail = targetEmail
            )
            vm.isManagingAdmins.value = false
            result.onSuccess {
                vm.secondaryAdmins.value = vm.secondaryAdmins.value.filterNot {
                    it.email.equals(targetEmail.trim(), ignoreCase = true)
                }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم سحب صلاحية المشرف"
                    else "Admin role revoked"
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر إزالة المشرف: ${err.localizedMessage ?: "خطأ"}"
                    else "Could not remove admin: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun toggleCrashReportResolved(reportId: String, resolved: Boolean) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.updatingCrashReportId.value != null) return
        vm.viewModelScope.launch {
            vm.updatingCrashReportId.value = reportId
            val result = FirebaseSyncRepository.updateCrashReportStatus(
                context = vm.getApplication(),
                adminEmail = email,
                reportId = reportId,
                resolved = resolved,
                allowAdmin = vm.isAdminUser.value
            )
            vm.updatingCrashReportId.value = null
            result.onSuccess {
                val now = System.currentTimeMillis()
                val nextStatus = if (resolved) {
                    com.example.data.model.CrashReportStatus.RESOLVED.id
                } else {
                    com.example.data.model.CrashReportStatus.OPEN.id
                }
                vm.adminCrashReports.value = vm.adminCrashReports.value.map { item ->
                    if (item.reportId == reportId) item.copy(status = nextStatus, updatedAt = now) else item
                }
                vm.showSnackbar(
                    if (resolved) {
                        if (vm.isArabic.value) "تم وضع علامة تمت المعالجة على التقرير ✓"
                        else "Crash report marked as resolved ✓"
                    } else {
                        if (vm.isArabic.value) "تمت إعادة فتح تقرير الخطأ"
                        else "Crash report reopened"
                    }
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر تحديث حالة الخطأ: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to update crash report: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun deleteCrashReport(reportId: String) {
        val email = vm.currentUser.value?.email
        if (!vm.isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (vm.updatingCrashReportId.value != null) return
        vm.viewModelScope.launch {
            vm.updatingCrashReportId.value = reportId
            val result = FirebaseSyncRepository.deleteCrashReport(
                context = vm.getApplication(),
                adminEmail = email,
                reportId = reportId,
                allowAdmin = vm.isAdminUser.value
            )
            vm.updatingCrashReportId.value = null
            result.onSuccess {
                vm.adminCrashReports.value =
                    vm.adminCrashReports.value.filterNot { it.reportId == reportId }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم حذف تقرير الخطأ"
                    else "Crash report deleted"
                )
            }.onFailure { err ->
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر حذف التقرير: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to delete crash report: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun consumeAiQuotaIfAllowed(): Boolean {
        val allowed = com.example.data.model.AiDailyQuotaTracker.tryConsumeAiRequest(vm.prefs, vm.isPremium.value)
        vm.remainingFreeAiQuota.value =
            com.example.data.model.AiDailyQuotaTracker.getRemainingToday(vm.prefs, vm.isPremium.value)
        if (!allowed) {
            vm.openPremiumUpgradeDialog()
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "استنفدت رصيد AI المجاني اليوم (${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}/${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}) — فعّل Premium للذكاء بلا حدود 👑",
                    fr = "Quota IA quotidien épuisé — passez à Premium 👑",
                    en = "Daily free AI quota reached — upgrade to Premium for unlimited AI 👑",
                    tzm = "Yekfa AI n wass-a — sermed Premium 👑"
                )
            )
        }
        return allowed
    }
}
