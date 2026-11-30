package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.guardFirestoreReads
import com.example.data.firebase.handleFirestoreError
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationType
import com.example.domain.model.AnnotationVisibility
import com.example.domain.model.DocumentAnnotation
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DocumentAnnotationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before managing lease annotations.")

    fun observeAnnotationsForDocument(
        documentId: String,
        userId: String
    ): Flow<List<DocumentAnnotation>> {
        val cleanDocId = documentId.trim()
        val cleanUid = userId.trim()
        if (cleanDocId.isBlank() || cleanUid.isBlank()) return flowOf(emptyList())

        val ownFlow = db.collection("document_annotations")
            .whereEqualTo("authorUid", cleanUid)
            .whereEqualTo("documentId", cleanDocId)
            .snapshots()
            .map { snap ->
                snap.toObjects(DocumentAnnotation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .guardFirestoreReads(OperationType.LIST, "document_annotations")

        val sharedFlow = db.collection("document_annotations")
            .whereEqualTo("documentId", cleanDocId)
            .whereEqualTo("visibility", AnnotationVisibility.SHARED.name)
            .whereArrayContains("viewerUids", cleanUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DocumentAnnotation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .guardFirestoreReads(OperationType.LIST, "document_annotations")

        return combine(ownFlow, sharedFlow) { ownList, sharedList ->
            (ownList + sharedList)
                .distinctBy { it.id.ifBlank { "${it.authorUid}_${it.pageIndex}_${it.normalizedX}_${it.normalizedY}" } }
                .sortedWith(
                    compareBy<DocumentAnnotation> { it.pageIndex }
                        .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                        .thenBy { it.id }
                )
        }
    }

    suspend fun createAnnotation(annotation: DocumentAnnotation): Result<String> {
        val docRef = db.collection("document_annotations").document()
        return try {
            val uid = requireUserId()
            val cleanDocId = annotation.documentId.trim()
            val cleanSource = annotation.documentSource.trim()
            val cleanOrgId = annotation.orgId.trim()
            val cleanPropertyId = annotation.propertyId.trim()
            val cleanUnitId = annotation.unitId.trim()
            require(cleanDocId.isNotBlank()) { "A valid document ID is required." }
            require(cleanSource in DocumentAnnotation.VALID_SOURCES) {
                "Unsupported document source for annotations."
            }
            require(cleanOrgId.isNotBlank() && cleanPropertyId.isNotBlank()) {
                "Document property metadata is required before saving annotations."
            }
            val isAnnouncement = cleanSource == DocumentAnnotation.SOURCE_ANNOUNCEMENT
            if (!isAnnouncement) {
                require(cleanUnitId.isNotBlank()) {
                    "Document unit metadata is required before saving annotations."
                }
            }
            val type = annotation.typeEnum()
            val cleanNote = annotation.noteText.trim().take(DocumentAnnotation.MAX_NOTE_LENGTH)
            if (type == AnnotationType.STICKY_NOTE) {
                require(cleanNote.isNotBlank()) { "Sticky note text cannot be empty." }
            }
            val cleanRole = annotation.authorRoleEnum()
            val cleanVisibility = annotation.visibilityEnum()
            val withAuthor = annotation.copy(
                id = docRef.id,
                documentId = cleanDocId,
                documentSource = cleanSource,
                leaseId = if (isAnnouncement) {
                    ""
                } else {
                    annotation.leaseId.trim().ifBlank {
                        if (cleanSource == DocumentAnnotation.SOURCE_LEASE) cleanDocId else ""
                    }
                },
                orgId = cleanOrgId,
                propertyId = cleanPropertyId,
                unitId = if (isAnnouncement) "" else cleanUnitId,
                authorUid = uid,
                authorName = annotation.authorName.trim().ifBlank { cleanRole.label }.take(100),
                authorRole = cleanRole.name,
                visibility = cleanVisibility.name,
                type = type.name,
                color = annotation.colorEnum().name,
                pageIndex = annotation.pageIndex.coerceIn(0, DocumentAnnotation.MAX_PAGE_INDEX),
                normalizedX = annotation.normalizedX.coerceIn(0.0, 1.0),
                normalizedY = annotation.normalizedY.coerceIn(0.0, 1.0),
                normalizedWidth = annotation.normalizedWidth.coerceIn(DocumentAnnotation.MIN_BOX_SIZE, 1.0),
                normalizedHeight = annotation.normalizedHeight.coerceIn(DocumentAnnotation.MIN_BOX_SIZE, 1.0),
                noteText = cleanNote,
                highlightedText = annotation.highlightedText?.trim()
                    ?.take(DocumentAnnotation.MAX_HIGHLIGHT_EXCERPT_LENGTH)
                    ?.takeIf { it.isNotBlank() }
            )
            val sanitized = withAuthor.copy(
                viewerUids = withAuthor.resolvedViewerUids(annotation.viewerUids, cleanVisibility)
            )
            docRef.set(sanitized.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAnnotation(
        existing: DocumentAnnotation,
        noteText: String,
        color: AnnotationColor,
        highlightedText: String? = existing.highlightedText,
        visibility: AnnotationVisibility? = null,
        sharedParticipantUids: List<String> = emptyList()
    ): Result<Unit> {
        val cleanId = existing.id.trim()
        val docRef = db.collection("document_annotations").document(cleanId.ifBlank { "invalid" })
        return try {
            val uid = requireUserId()
            require(cleanId.isNotBlank()) { "Annotation ID is required." }
            val cleanNote = noteText.trim().take(DocumentAnnotation.MAX_NOTE_LENGTH)
            if (existing.typeEnum() == AnnotationType.STICKY_NOTE) {
                require(cleanNote.isNotBlank()) { "Sticky note text cannot be empty." }
            }
            val cleanExcerpt = highlightedText?.trim()
                ?.take(DocumentAnnotation.MAX_HIGHLIGHT_EXCERPT_LENGTH)
                ?.takeIf { it.isNotBlank() }
            val updates = mutableMapOf<String, Any>(
                "color" to color.name,
                "noteText" to cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (visibility != null) {
                val resolvedViewers = existing.copy(authorUid = existing.authorUid.ifBlank { uid })
                    .resolvedViewerUids(sharedParticipantUids, visibility)
                updates["visibility"] = visibility.name
                updates["viewerUids"] = resolvedViewers
            }
            if (cleanExcerpt != null) {
                updates["highlightedText"] = cleanExcerpt
            } else if (!existing.highlightedText.isNullOrBlank()) {
                updates["highlightedText"] = FieldValue.delete()
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnotation(annotationId: String): Result<Unit> {
        val cleanId = annotationId.trim()
        val docRef = db.collection("document_annotations").document(cleanId.ifBlank { "invalid" })
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "Annotation ID is required." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun batchMoveAnnotations(moves: List<AnnotationPositionUpdate>): Result<Unit> {
        val validMoves = moves.filter { it.annotation.id.isNotBlank() }
        if (validMoves.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            validMoves.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { move ->
                    val ref = db.collection("document_annotations").document(move.annotation.id.trim())
                    batch.update(
                        ref,
                        mapOf(
                            "normalizedX" to move.normalizedX.coerceIn(0.0, 1.0),
                            "normalizedY" to move.normalizedY.coerceIn(0.0, 1.0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "document_annotations")
            Result.failure(e)
        }
    }

    suspend fun batchUpdateAnnotationColor(
        annotations: List<DocumentAnnotation>,
        color: AnnotationColor
    ): Result<Unit> {
        val validIds = annotations.map { it.id.trim() }.filter { it.isNotBlank() }.distinct()
        if (validIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            validIds.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    val ref = db.collection("document_annotations").document(id)
                    batch.update(
                        ref,
                        mapOf(
                            "color" to color.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "document_annotations")
            Result.failure(e)
        }
    }

    suspend fun batchUpdateAnnotationVisibility(
        annotations: List<DocumentAnnotation>,
        visibility: AnnotationVisibility,
        sharedParticipantUids: List<String>
    ): Result<Unit> {
        val validTargets = annotations.filter { it.id.isNotBlank() }.distinctBy { it.id.trim() }
        if (validTargets.isEmpty()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            validTargets.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ann ->
                    val ref = db.collection("document_annotations").document(ann.id.trim())
                    val resolvedViewers = ann.copy(authorUid = ann.authorUid.ifBlank { uid })
                        .resolvedViewerUids(sharedParticipantUids, visibility)
                    batch.update(
                        ref,
                        mapOf(
                            "visibility" to visibility.name,
                            "viewerUids" to resolvedViewers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "document_annotations")
            Result.failure(e)
        }
    }

    suspend fun batchDeleteAnnotations(annotationIds: List<String>): Result<Unit> {
        val validIds = annotationIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (validIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            validIds.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    val ref = db.collection("document_annotations").document(id)
                    batch.delete(ref)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "document_annotations")
            Result.failure(e)
        }
    }

    companion object {
        private const val MAX_BATCH_OPS = 450
    }
}

data class AnnotationPositionUpdate(
    val annotation: DocumentAnnotation,
    val normalizedX: Double,
    val normalizedY: Double
)
