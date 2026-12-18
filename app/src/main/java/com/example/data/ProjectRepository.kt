package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AppProject
import com.example.model.ChatMessage
import com.example.model.GeneratedAppPayload
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProjectRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing projects.")

    private fun sanitizeFeatures(features: List<String>): List<String> =
        features.map { it.trim().take(80) }
            .filter { it.isNotEmpty() }
            .take(12)

    private fun sanitizeSlug(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9\\-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(56)
        return cleaned.ifBlank { "appforge-project" }
    }

    private fun sanitizePackageId(raw: String, slug: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9.]"), "")
            .trim('.')
            .take(96)
        return if (cleaned.count { it == '.' } >= 2 && cleaned.length >= 5) {
            cleaned
        } else {
            "com.appforge.${slug.replace("-", "").take(24).ifBlank { "myapp" }}"
        }
    }

    private fun sanitizeAccentHex(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.matches(Regex("^#[0-9a-fA-F]{6}$"))) trimmed else "#22D3EE"
    }

    fun observeProjects(): Flow<List<AppProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(projectId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProjectWithMessages(
        ideaPrompt: String,
        generated: GeneratedAppPayload
    ): Result<AppProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document()
            docPath = projRef.path

            val slug = sanitizeSlug(generated.slug)
            val appName = generated.appName.trim().take(80).ifBlank { "My App" }
            val packageId = sanitizePackageId(generated.packageId, slug)
            val summary = generated.summary.trim().take(500)
            val category = generated.category.trim().take(40).ifBlank { "Utility" }
            val accentHex = sanitizeAccentHex(generated.accentHex)
            val features = sanitizeFeatures(generated.features)
            val htmlApp = generated.htmlApp.take(120000)
            val cssStyles = generated.cssStyles.take(80000)
            val jsLogic = generated.jsLogic.take(100000)

            val projectPayload = mapOf(
                "userId" to uid,
                "appName" to appName,
                "slug" to slug,
                "packageId" to packageId,
                "summary" to summary,
                "category" to category,
                "version" to "1.0.0",
                "accentHex" to accentHex,
                "features" to features,
                "htmlApp" to htmlApp,
                "cssStyles" to cssStyles,
                "jsLogic" to jsLogic,
                "revision" to 1L,
                "exportedPlatforms" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            projRef.set(projectPayload).await()

            // Save user prompt + assistant reply after parent project exists
            val messagesRef = projRef.collection("messages")
            val userMsgPayload = mapOf(
                "userId" to uid,
                "role" to "user",
                "text" to ideaPrompt.trim().take(4000).ifBlank { "Create my app" },
                "revisionTag" to "v1",
                "createdAt" to FieldValue.serverTimestamp()
            )
            messagesRef.document().set(userMsgPayload).await()

            val assistantMsgPayload = mapOf(
                "userId" to uid,
                "role" to "assistant",
                "text" to generated.assistantReply.trim().take(4000)
                    .ifBlank { "$appName তৈরি হয়ে গেছে! প্রিভিউ ও এক্সপোর্ট ট্যাব থেকে দেখে নিন।" },
                "revisionTag" to "v1",
                "createdAt" to FieldValue.serverTimestamp()
            )
            messagesRef.document().set(assistantMsgPayload).await()

            Result.success(
                AppProject(
                    id = projRef.id,
                    userId = uid,
                    appName = appName,
                    slug = slug,
                    packageId = packageId,
                    summary = summary,
                    category = category,
                    version = "1.0.0",
                    accentHex = accentHex,
                    features = features,
                    htmlApp = htmlApp,
                    cssStyles = cssStyles,
                    jsLogic = jsLogic,
                    revision = 1L,
                    exportedPlatforms = emptyList()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProjectFromRefinement(
        currentProject: AppProject,
        userPrompt: String,
        generated: GeneratedAppPayload
    ): Result<AppProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${currentProject.id}"
        return try {
            val uid = requireUserId()
            require(currentProject.id.isNotBlank()) { "Project ID must not be blank" }
            val projRef = db.collection("users").document(uid)
                .collection("projects").document(currentProject.id)
            docPath = projRef.path

            val nextRevision = (currentProject.revision + 1L).coerceAtMost(10000L)
            val revTag = "v$nextRevision"
            val nextVersion = "1.${(nextRevision - 1L).coerceAtLeast(0L)}.0"

            val slug = sanitizeSlug(generated.slug)
            val appName = generated.appName.trim().take(80).ifBlank { currentProject.appName }
            val packageId = sanitizePackageId(generated.packageId, slug)
            val summary = generated.summary.trim().take(500)
            val category = generated.category.trim().take(40).ifBlank { currentProject.category }
            val accentHex = sanitizeAccentHex(generated.accentHex)
            val features = sanitizeFeatures(generated.features)
            val htmlApp = generated.htmlApp.take(120000)
            val cssStyles = generated.cssStyles.take(80000)
            val jsLogic = generated.jsLogic.take(100000)

            val updatePayload = mapOf(
                "appName" to appName,
                "slug" to slug,
                "packageId" to packageId,
                "summary" to summary,
                "category" to category,
                "version" to nextVersion,
                "accentHex" to accentHex,
                "features" to features,
                "htmlApp" to htmlApp,
                "cssStyles" to cssStyles,
                "jsLogic" to jsLogic,
                "revision" to nextRevision,
                "exportedPlatforms" to currentProject.exportedPlatforms,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            projRef.update(updatePayload).await()

            val messagesRef = projRef.collection("messages")
            val userMsgPayload = mapOf(
                "userId" to uid,
                "role" to "user",
                "text" to userPrompt.trim().take(4000).ifBlank { "Update app" },
                "revisionTag" to revTag,
                "createdAt" to FieldValue.serverTimestamp()
            )
            messagesRef.document().set(userMsgPayload).await()

            val assistantMsgPayload = mapOf(
                "userId" to uid,
                "role" to "assistant",
                "text" to generated.assistantReply.trim().take(4000)
                    .ifBlank { "$appName ($revTag) আপডেট হয়েছে!" },
                "revisionTag" to revTag,
                "createdAt" to FieldValue.serverTimestamp()
            )
            messagesRef.document().set(assistantMsgPayload).await()

            Result.success(
                currentProject.copy(
                    appName = appName,
                    slug = slug,
                    packageId = packageId,
                    summary = summary,
                    category = category,
                    version = nextVersion,
                    accentHex = accentHex,
                    features = features,
                    htmlApp = htmlApp,
                    cssStyles = cssStyles,
                    jsLogic = jsLogic,
                    revision = nextRevision
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markPlatformExported(project: AppProject, platformId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID must not be blank" }
            val updatedList = (project.exportedPlatforms + platformId).distinct().take(10)
            val projRef = db.collection("users").document(uid)
                .collection("projects").document(project.id)
            docPath = projRef.path
            projRef.update(
                mapOf(
                    "exportedPlatforms" to updatedList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            docPath = projRef.path

            // Delete child messages first so no orphaned subcollection documents remain
            val messages = projRef.collection("messages").get().await()
            for (doc in messages.documents) {
                doc.reference.delete().await()
            }
            projRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
