package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.CommunityGroup
import com.example.model.FollowEdge
import com.example.model.FollowerRecord
import com.example.model.GroupMember
import com.example.model.NotificationType
import com.example.model.PostCategory
import com.example.model.PostComment
import com.example.model.PostLikeRecord
import com.example.model.PublicProfile
import com.example.model.ReactionType
import com.example.model.SocialFormatters
import com.example.model.SocialNotification
import com.example.model.SocialPost
import com.example.model.SocialStory
import com.example.model.StoryStyle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialFirestoreRepository(
    private val db: FirebaseFirestore
) {
    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Authentication required. Please sign in with Google.")

    suspend fun ensureCurrentUserProfile(user: FirebaseUser): Result<PublicProfile> {
        val uid = user.uid
        val docRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
        val path = "$PUBLIC_PROFILES_COLLECTION/$uid"
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    PublicProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }

            val displayName = user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?.take(60)
                ?: "Dalony Member"
            val handleSeed = user.email?.substringBefore("@") ?: displayName
            val handle = SocialFormatters.normalizeHandle(handleSeed, uid.take(8))

            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "handle" to handle,
                "bio" to "Connecting with friends & groups on Dalony.",
                "location" to "Community Member",
                "interests" to listOf(PostCategory.GENERAL.name, PostCategory.COMMUNITY.name),
                "followersCount" to 0,
                "followingCount" to 0,
                "postsCount" to 0,
                "visibility" to VISIBILITY_PUBLIC,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = PublicProfile(
                id = uid,
                userId = uid,
                displayName = displayName,
                handle = handle,
                bio = payload["bio"] as String,
                location = payload["location"] as String,
                interests = listOf(PostCategory.GENERAL.name, PostCategory.COMMUNITY.name),
                followersCount = 0,
                followingCount = 0,
                postsCount = 0,
                visibility = VISIBILITY_PUBLIC
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        db.collection(PUBLIC_PROFILES_COLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.followersCount }
            }

    fun observePublicPosts(): Flow<List<SocialPost>> =
        db.collection(POSTS_COLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SocialPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeUserProfile(userId: String): Flow<PublicProfile?> =
        db.collection(PUBLIC_PROFILES_COLLECTION)
            .document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }

    fun observeUserPosts(userId: String): Flow<List<SocialPost>> =
        db.collection(POSTS_COLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .whereEqualTo("authorId", userId)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SocialPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeStories(): Flow<List<SocialStory>> =
        db.collection(STORIES_COLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .limit(60)
            .snapshots()
            .map { snapshot ->
                val cutoffMillis = System.currentTimeMillis() - STORY_TTL_MILLIS
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SocialStory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter { story ->
                    val createdMillis = story.createdAt?.toDate()?.time
                    createdMillis == null || createdMillis >= cutoffMillis
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeGroups(): Flow<List<CommunityGroup>> =
        db.collection(GROUPS_COLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CommunityGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.membersCount }
            }

    fun observeJoinedGroupIds(userId: String): Flow<Set<String>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(JOINED_GROUPS_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { it.id }.toSet()
            }

    fun observeGroupMembers(groupId: String): Flow<List<GroupMember>> =
        db.collection(GROUPS_COLLECTION)
            .document(groupId)
            .collection(MEMBERS_SUBCOLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        GroupMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeFollowingIds(userId: String): Flow<Set<String>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(FOLLOWING_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { it.id }.toSet()
            }

    fun observeFollowingEdges(userId: String): Flow<List<FollowEdge>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(FOLLOWING_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FollowEdge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeFollowers(targetUserId: String): Flow<List<FollowerRecord>> =
        db.collection(PUBLIC_PROFILES_COLLECTION)
            .document(targetUserId)
            .collection(FOLLOWERS_SUBCOLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FollowerRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeUserReactions(userId: String): Flow<Map<String, ReactionType>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(LIKED_POSTS_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.associate { doc ->
                    val record = doc.toObject(PostLikeRecord::class.java)
                    doc.id to ReactionType.fromRaw(record?.reaction)
                }
            }

    fun observeBookmarkedPostIds(userId: String): Flow<Set<String>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(BOOKMARKS_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.map { it.id }.toSet()
            }

    fun observeNotifications(userId: String): Flow<List<SocialNotification>> =
        db.collection(USERS_COLLECTION)
            .document(userId)
            .collection(NOTIFICATIONS_SUBCOLLECTION)
            .limit(60)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SocialNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    fun observeComments(postId: String): Flow<List<PostComment>> =
        db.collection(POSTS_COLLECTION)
            .document(postId)
            .collection(COMMENTS_SUBCOLLECTION)
            .whereEqualTo("visibility", VISIBILITY_PUBLIC)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        location: String,
        interests: List<String>
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = displayName.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        val cleanHandle = SocialFormatters.normalizeHandle(handle, uid.take(8))
        val cleanBio = bio.trim().take(240)
        val cleanLocation = location.trim().take(80)
        val cleanInterests = interests.distinct().take(6)
        val path = "$PUBLIC_PROFILES_COLLECTION/$uid"

        return try {
            db.collection(PUBLIC_PROFILES_COLLECTION)
                .document(uid)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "handle" to cleanHandle,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "interests" to cleanInterests,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishPost(
        author: PublicProfile,
        caption: String,
        category: PostCategory,
        group: CommunityGroup?,
        locationTag: String,
        photoBase64: String
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanCaption = caption.trim().take(1500)
        val cleanPhoto = photoBase64.take(160_000)
        if (cleanCaption.isBlank() && cleanPhoto.isBlank()) {
            return Result.failure(IllegalArgumentException("Add text or a photo before posting."))
        }
        val postDoc = db.collection(POSTS_COLLECTION).document()
        val profileDoc = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
        val path = "$POSTS_COLLECTION/${postDoc.id}"

        return try {
            val batch = db.batch()
            batch.set(
                postDoc,
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Member" }.take(60),
                    "authorHandle" to SocialFormatters.normalizeHandle(author.handle, uid.take(8)),
                    "authorLocation" to author.location.take(80),
                    "groupId" to (group?.id ?: ""),
                    "groupName" to (group?.name?.take(80) ?: ""),
                    "caption" to cleanCaption,
                    "topicTag" to category.name,
                    "locationTag" to locationTag.trim().take(80),
                    "photoBase64" to cleanPhoto,
                    "likesCount" to 0,
                    "reactionCounts" to emptyMap<String, Int>(),
                    "commentsCount" to 0,
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                profileDoc,
                mapOf(
                    "postsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(postDoc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(post: SocialPost, currentPostsCount: Int): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (post.authorId != uid) {
            return Result.failure(IllegalStateException("You can only delete your own posts."))
        }
        val path = "$POSTS_COLLECTION/${post.id}"
        return try {
            val batch = db.batch()
            batch.delete(db.collection(POSTS_COLLECTION).document(post.id))
            if (currentPostsCount > 0) {
                batch.update(
                    db.collection(PUBLIC_PROFILES_COLLECTION).document(uid),
                    mapOf(
                        "postsCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishStory(
        author: PublicProfile,
        caption: String,
        photoBase64: String,
        style: StoryStyle
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanCaption = caption.trim().take(240)
        val cleanPhoto = photoBase64.take(160_000)
        if (cleanCaption.isBlank() && cleanPhoto.isBlank()) {
            return Result.failure(IllegalArgumentException("Add text or a photo for your story."))
        }
        val storyDoc = db.collection(STORIES_COLLECTION).document()
        val path = "$STORIES_COLLECTION/${storyDoc.id}"
        return try {
            storyDoc.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Member" }.take(60),
                    "authorHandle" to SocialFormatters.normalizeHandle(author.handle, uid.take(8)),
                    "caption" to cleanCaption,
                    "photoBase64" to cleanPhoto,
                    "backgroundStyle" to style.name,
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(storyDoc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(story: SocialStory): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (story.authorId != uid) {
            return Result.failure(IllegalStateException("You can only delete your own story."))
        }
        val path = "$STORIES_COLLECTION/${story.id}"
        return try {
            db.collection(STORIES_COLLECTION).document(story.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroup(
        creator: PublicProfile,
        name: String,
        description: String,
        category: PostCategory
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = name.trim().take(60)
        val cleanDesc = description.trim().take(280)
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Group name must be at least 2 characters."))
        }
        if (cleanDesc.isBlank()) {
            return Result.failure(IllegalArgumentException("Add a short description for your group."))
        }

        val groupRef = db.collection(GROUPS_COLLECTION).document()
        val memberRef = groupRef.collection(MEMBERS_SUBCOLLECTION).document(uid)
        val joinedRef = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(JOINED_GROUPS_SUBCOLLECTION)
            .document(groupRef.id)
        val path = "$GROUPS_COLLECTION/${groupRef.id}"

        return try {
            val batch = db.batch()
            batch.set(
                groupRef,
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "category" to category.name,
                    "creatorId" to uid,
                    "creatorName" to creator.displayName.ifBlank { "Member" }.take(60),
                    "membersCount" to 1,
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "groupId" to groupRef.id,
                    "userId" to uid,
                    "memberName" to creator.displayName.ifBlank { "Member" }.take(60),
                    "memberHandle" to SocialFormatters.normalizeHandle(creator.handle, uid.take(8)),
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                joinedRef,
                mapOf(
                    "userId" to uid,
                    "groupId" to groupRef.id,
                    "groupName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(groupRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleGroupMembership(
        actor: PublicProfile,
        group: CommunityGroup,
        isCurrentlyJoined: Boolean
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val groupRef = db.collection(GROUPS_COLLECTION).document(group.id)
        val memberRef = groupRef.collection(MEMBERS_SUBCOLLECTION).document(uid)
        val joinedRef = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(JOINED_GROUPS_SUBCOLLECTION)
            .document(group.id)
        val path = "$GROUPS_COLLECTION/${group.id}/$MEMBERS_SUBCOLLECTION/$uid"

        return try {
            val batch = db.batch()
            if (isCurrentlyJoined) {
                batch.delete(memberRef)
                batch.delete(joinedRef)
                if (group.membersCount > 0) {
                    batch.update(
                        groupRef,
                        mapOf(
                            "membersCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.set(
                    memberRef,
                    mapOf(
                        "groupId" to group.id,
                        "userId" to uid,
                        "memberName" to actor.displayName.ifBlank { "Member" }.take(60),
                        "memberHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                        "visibility" to VISIBILITY_PUBLIC,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    joinedRef,
                    mapOf(
                        "userId" to uid,
                        "groupId" to group.id,
                        "groupName" to group.name.take(60),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    groupRef,
                    mapOf(
                        "membersCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToPost(
        post: SocialPost,
        actor: PublicProfile,
        existingReaction: ReactionType?,
        selectedReaction: ReactionType
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val postRef = db.collection(POSTS_COLLECTION).document(post.id)
        val postLikeRef = postRef.collection(LIKES_SUBCOLLECTION).document(uid)
        val userLikeRef = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(LIKED_POSTS_SUBCOLLECTION)
            .document(post.id)
        val path = "$POSTS_COLLECTION/${post.id}/$LIKES_SUBCOLLECTION/$uid"

        return try {
            val batch = db.batch()
            when {
                existingReaction == selectedReaction -> {
                    batch.delete(postLikeRef)
                    batch.delete(userLikeRef)
                    val postUpdates = mutableMapOf<String, Any>(
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (post.likesCount > 0) {
                        postUpdates["likesCount"] = FieldValue.increment(-1)
                    }
                    if ((post.reactionCounts[selectedReaction.name] ?: 0) > 0) {
                        postUpdates["reactionCounts.${selectedReaction.name}"] = FieldValue.increment(-1)
                    }
                    if (postUpdates.size > 1) {
                        batch.update(postRef, postUpdates)
                    }
                }

                existingReaction != null -> {
                    val switchPayload = mapOf(
                        "reaction" to selectedReaction.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.update(postLikeRef, switchPayload)
                    batch.update(userLikeRef, switchPayload)
                    val postUpdates = mutableMapOf<String, Any>(
                        "reactionCounts.${selectedReaction.name}" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if ((post.reactionCounts[existingReaction.name] ?: 0) > 0) {
                        postUpdates["reactionCounts.${existingReaction.name}"] = FieldValue.increment(-1)
                    }
                    batch.update(postRef, postUpdates)
                }

                else -> {
                    val likePayload = mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "reaction" to selectedReaction.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(postLikeRef, likePayload)
                    batch.set(userLikeRef, likePayload)
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1),
                            "reactionCounts.${selectedReaction.name}" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (post.authorId != uid && post.authorId.isNotBlank()) {
                        val notifId = UUID.randomUUID().toString()
                        val notifRef = db.collection(USERS_COLLECTION)
                            .document(post.authorId)
                            .collection(NOTIFICATIONS_SUBCOLLECTION)
                            .document(notifId)
                        val snippet = post.caption.ifBlank { "your photo post" }.take(100)
                        batch.set(
                            notifRef,
                            mapOf(
                                "recipientId" to post.authorId,
                                "actorId" to uid,
                                "actorName" to actor.displayName.ifBlank { "Member" }.take(60),
                                "actorHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                                "type" to NotificationType.LIKE.name,
                                "postId" to post.id,
                                "previewText" to "${selectedReaction.emoji} $snippet".take(160),
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(postId: String, isCurrentlyBookmarked: Boolean): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val ref = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(BOOKMARKS_SUBCOLLECTION)
            .document(postId)
        val path = "$USERS_COLLECTION/$uid/$BOOKMARKS_SUBCOLLECTION/$postId"
        return try {
            if (isCurrentlyBookmarked) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        post: SocialPost,
        actor: PublicProfile,
        body: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanBody = body.trim().take(600)
        if (cleanBody.isBlank()) {
            return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        }
        val postRef = db.collection(POSTS_COLLECTION).document(post.id)
        val commentRef = postRef.collection(COMMENTS_SUBCOLLECTION).document()
        val path = "$POSTS_COLLECTION/${post.id}/$COMMENTS_SUBCOLLECTION/${commentRef.id}"

        return try {
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to actor.displayName.ifBlank { "Member" }.take(60),
                    "authorHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                    "body" to cleanBody,
                    "visibility" to VISIBILITY_PUBLIC,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (post.authorId != uid && post.authorId.isNotBlank()) {
                val notifId = UUID.randomUUID().toString()
                val notifRef = db.collection(USERS_COLLECTION)
                    .document(post.authorId)
                    .collection(NOTIFICATIONS_SUBCOLLECTION)
                    .document(notifId)
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to post.authorId,
                        "actorId" to uid,
                        "actorName" to actor.displayName.ifBlank { "Member" }.take(60),
                        "actorHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                        "type" to NotificationType.COMMENT.name,
                        "postId" to post.id,
                        "previewText" to cleanBody.take(120),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: SocialPost, commentId: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val postRef = db.collection(POSTS_COLLECTION).document(post.id)
        val commentRef = postRef.collection(COMMENTS_SUBCOLLECTION).document(commentId)
        val path = "$POSTS_COLLECTION/${post.id}/$COMMENTS_SUBCOLLECTION/$commentId"
        return try {
            val batch = db.batch()
            batch.delete(commentRef)
            if (post.commentsCount > 0) {
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        actor: PublicProfile,
        target: PublicProfile,
        isCurrentlyFollowing: Boolean
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val targetUid = target.userId
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Cannot follow your own profile."))
        }

        val myProfileRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(uid)
        val targetProfileRef = db.collection(PUBLIC_PROFILES_COLLECTION).document(targetUid)
        val myFollowingRef = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(FOLLOWING_SUBCOLLECTION)
            .document(targetUid)
        val targetFollowerRef = targetProfileRef
            .collection(FOLLOWERS_SUBCOLLECTION)
            .document(uid)
        val path = "$USERS_COLLECTION/$uid/$FOLLOWING_SUBCOLLECTION/$targetUid"

        return try {
            val batch = db.batch()
            if (isCurrentlyFollowing) {
                batch.delete(myFollowingRef)
                batch.delete(targetFollowerRef)
                if (actor.followingCount > 0) {
                    batch.update(
                        myProfileRef,
                        mapOf(
                            "followingCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (target.followersCount > 0) {
                    batch.update(
                        targetProfileRef,
                        mapOf(
                            "followersCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.set(
                    myFollowingRef,
                    mapOf(
                        "userId" to uid,
                        "targetUserId" to targetUid,
                        "targetName" to target.displayName.ifBlank { "Member" }.take(60),
                        "targetHandle" to SocialFormatters.normalizeHandle(target.handle, targetUid.take(8)),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    targetFollowerRef,
                    mapOf(
                        "targetUserId" to targetUid,
                        "followerId" to uid,
                        "followerName" to actor.displayName.ifBlank { "Member" }.take(60),
                        "followerHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                        "visibility" to VISIBILITY_PUBLIC,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myProfileRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetProfileRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifId = UUID.randomUUID().toString()
                val notifRef = db.collection(USERS_COLLECTION)
                    .document(targetUid)
                    .collection(NOTIFICATIONS_SUBCOLLECTION)
                    .document(notifId)
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to targetUid,
                        "actorId" to uid,
                        "actorName" to actor.displayName.ifBlank { "Member" }.take(60),
                        "actorHandle" to SocialFormatters.normalizeHandle(actor.handle, uid.take(8)),
                        "type" to NotificationType.FOLLOW.name,
                        "postId" to "",
                        "previewText" to "started following you",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationsRead(notificationIds: List<String>): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (notificationIds.isEmpty()) return Result.success(Unit)
        val path = "$USERS_COLLECTION/$uid/$NOTIFICATIONS_SUBCOLLECTION"
        return try {
            val batch = db.batch()
            notificationIds.take(50).forEach { id ->
                val ref = db.collection(USERS_COLLECTION)
                    .document(uid)
                    .collection(NOTIFICATIONS_SUBCOLLECTION)
                    .document(id)
                batch.update(
                    ref,
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private companion object {
        const val PUBLIC_PROFILES_COLLECTION = "publicProfiles"
        const val POSTS_COLLECTION = "posts"
        const val STORIES_COLLECTION = "stories"
        const val GROUPS_COLLECTION = "groups"
        const val USERS_COLLECTION = "users"
        const val FOLLOWING_SUBCOLLECTION = "following"
        const val FOLLOWERS_SUBCOLLECTION = "followers"
        const val JOINED_GROUPS_SUBCOLLECTION = "joinedGroups"
        const val MEMBERS_SUBCOLLECTION = "members"
        const val LIKES_SUBCOLLECTION = "likes"
        const val LIKED_POSTS_SUBCOLLECTION = "likedPosts"
        const val BOOKMARKS_SUBCOLLECTION = "bookmarks"
        const val COMMENTS_SUBCOLLECTION = "comments"
        const val NOTIFICATIONS_SUBCOLLECTION = "notifications"
        const val VISIBILITY_PUBLIC = "PUBLIC"
        const val STORY_TTL_MILLIS = 86_400_000L
    }
}
