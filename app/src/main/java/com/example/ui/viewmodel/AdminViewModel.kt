package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.UserOrgRepository
import com.example.domain.model.AuditLog
import com.example.domain.model.KycSubmission
import com.example.domain.model.Organization
import com.example.domain.model.ReportedIssue
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val userOrgRepo: UserOrgRepository,
    currentUserId: String,
    val isAdmin: Boolean
) : ViewModel() {

    val users: StateFlow<UiState<List<UserProfile>>> =
        if (isAdmin) {
            userOrgRepo.observeAllUsersForAdmin()
                .asUiState("AdminVM", "Failed to load platform users")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            flowOf(UiState.Success(emptyList<UserProfile>()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    val organizations: StateFlow<UiState<List<Organization>>> =
        if (isAdmin) {
            userOrgRepo.observeAllOrganizationsForAdmin()
                .asUiState("AdminVM", "Failed to load organizations")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            flowOf(UiState.Success(emptyList<Organization>()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        userOrgRepo.observeAuditLogsForUserOrAdmin(currentUserId, isAdmin)
            .asUiState("AdminVM", "Failed to load audit logs")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reportedIssues: StateFlow<UiState<List<ReportedIssue>>> =
        userOrgRepo.observeReportedIssues(currentUserId, isAdmin)
            .asUiState("AdminVM", "Failed to load reported issues")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val kycSubmissions: StateFlow<UiState<List<KycSubmission>>> =
        if (isAdmin) {
            userOrgRepo.observeAllKycSubmissionsForAdmin()
                .asUiState("AdminVM", "Failed to load KYC submissions")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            flowOf(UiState.Success(emptyList<KycSubmission>()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun toggleUserSuspension(user: UserProfile, actorName: String = "Administrator") {
        viewModelScope.launch {
            val res = userOrgRepo.setUserSuspended(user.userId, !user.suspended, actorName)
            _feedback.value = res.fold(
                onSuccess = { if (!user.suspended) "Account suspended" else "Account reinstated" },
                onFailure = { it.localizedMessage ?: "Action failed" }
            )
        }
    }

    fun toggleOrgSuspension(org: Organization, actorName: String = "Administrator") {
        viewModelScope.launch {
            val res = userOrgRepo.setOrganizationSuspended(org.id, !org.suspended, actorName)
            _feedback.value = res.fold(
                onSuccess = { if (!org.suspended) "Organization suspended" else "Organization reinstated" },
                onFailure = { it.localizedMessage ?: "Action failed" }
            )
        }
    }

    fun toggleOrgVerified(org: Organization, actorName: String = "Administrator") {
        viewModelScope.launch {
            val res = userOrgRepo.setOrganizationVerified(org.id, !org.verified, actorName)
            _feedback.value = res.fold(
                onSuccess = {
                    if (!org.verified) {
                        "${org.name} marked Verified Landlord"
                    } else {
                        "Verification revoked for ${org.name}"
                    }
                },
                onFailure = { it.localizedMessage ?: "Verification action failed" }
            )
        }
    }

    fun updateUserRoles(targetUser: UserProfile, newRoles: List<UserRole>, actorName: String) {
        viewModelScope.launch {
            val res = userOrgRepo.updateUserRolesByAdmin(targetUser, newRoles, actorName)
            _feedback.value = res.fold(
                onSuccess = { "Updated roles for ${targetUser.fullName}" },
                onFailure = { it.localizedMessage ?: "Failed to update roles" }
            )
        }
    }

    fun resolveIssue(issueId: String, status: String, adminNotes: String) {
        viewModelScope.launch {
            val res = userOrgRepo.updateReportedIssueStatus(issueId, status, adminNotes)
            _feedback.value = res.fold(
                onSuccess = { "Issue updated to $status" },
                onFailure = { it.localizedMessage ?: "Failed to update issue" }
            )
        }
    }

    fun reviewKycSubmission(
        submission: KycSubmission,
        approve: Boolean,
        reviewNote: String?,
        actorName: String = "Administrator",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = userOrgRepo.reviewKycSubmission(submission, approve, reviewNote, actorName)
            res.fold(
                onSuccess = {
                    _feedback.value = if (approve) {
                        "${submission.submissionTypeEnum().label} approved for ${submission.applicantName}"
                    } else {
                        "${submission.submissionTypeEnum().label} rejected for ${submission.applicantName}"
                    }
                    onSuccess()
                },
                onFailure = {
                    _feedback.value = it.localizedMessage ?: "Failed to review KYC submission"
                }
            )
        }
    }
}
