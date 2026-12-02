package com.example.ui.viewmodel

import com.example.domain.model.UserRole

/**
 * Defines strict per-role listener and ViewModel scoping rules so inactive roles
 * do not maintain live Firestore snapshot listeners or trigger cross-role recompositions.
 */
object RoleScopePolicy {
    fun shouldCollectLandlord(role: UserRole): Boolean =
        role == UserRole.LANDLORD || role == UserRole.PROPERTY_MANAGER

    fun shouldCollectTenant(role: UserRole): Boolean =
        role == UserRole.TENANT

    fun shouldCollectAdmin(role: UserRole): Boolean =
        role == UserRole.ADMIN

    fun shouldCollectDiscovery(role: UserRole, landlordViewingPublicListings: Boolean): Boolean =
        role == UserRole.TENANT || (shouldCollectLandlord(role) && landlordViewingPublicListings)

    fun shouldCollectFinanceChannels(
        role: UserRole,
        showPaymentMethodsOverlay: Boolean,
        showMpesaReconcileOverlay: Boolean,
        currentRoute: String,
        hasPendingSharedSms: Boolean
    ): Boolean {
        if (shouldCollectLandlord(role) || shouldCollectTenant(role)) return true
        if (showPaymentMethodsOverlay || showMpesaReconcileOverlay || hasPendingSharedSms) return true
        return currentRoute == "profile"
    }
}
