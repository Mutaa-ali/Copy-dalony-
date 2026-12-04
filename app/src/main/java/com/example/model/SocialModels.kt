package com.example.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FeedFilter(val label: String, @StringRes val labelRes: Int) {
    ALL_FEED("All Feed", R.string.feed_filter_all),
    FRIENDS("Friends", R.string.feed_filter_friends)
}

enum class PostCategory(val label: String, @StringRes val labelRes: Int) {
    GENERAL("General", R.string.category_general),
    COMMUNITY("Community", R.string.category_community),
    EVENTS("Events", R.string.category_events),
    HOBBIES("Hobbies", R.string.category_hobbies),
    FOOD("Food", R.string.category_food),
    PHOTOS("Photos", R.string.category_photos);

    companion object {
        fun fromRaw(raw: String?): PostCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL
    }
}

enum class ReactionType(val label: String, val emoji: String, @StringRes val labelRes: Int) {
    LIKE("Like", "\uD83D\uDC4D", R.string.reaction_like),
    LOVE("Love", "\u2764\uFE0F", R.string.reaction_love),
    CELEBRATE("Celebrate", "\uD83C\uDF89", R.string.reaction_celebrate),
    HAHA("Haha", "\uD83D\uDE04", R.string.reaction_haha),
    WOW("Wow", "\uD83D\uDE2E", R.string.reaction_wow);

    companion object {
        fun fromRaw(raw: String?): ReactionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIKE
    }
}

enum class StoryStyle(val label: String, @StringRes val labelRes: Int) {
    COBALT("Cobalt", R.string.story_style_cobalt),
    EMERALD("Emerald", R.string.story_style_emerald),
    SUNSET("Sunset", R.string.story_style_sunset),
    SLATE("Slate", R.string.story_style_slate);

    companion object {
        fun fromRaw(raw: String?): StoryStyle =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: COBALT
    }
}

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIKE
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val location: String = "",
    val interests: List<String> = emptyList(),
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val postsCount: Int = 0,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowerRecord(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val followerId: String = "",
    val followerName: String = "",
    val followerHandle: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorLocation: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val caption: String = "",
    val topicTag: String = PostCategory.GENERAL.name,
    val locationTag: String = "",
    val photoBase64: String = "",
    val likesCount: Int = 0,
    val reactionCounts: Map<String, Int> = emptyMap(),
    val commentsCount: Int = 0,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialStory(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val caption: String = "",
    val photoBase64: String = "",
    val backgroundStyle: String = StoryStyle.COBALT.name,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = PostCategory.COMMUNITY.name,
    val creatorId: String = "",
    val creatorName: String = "",
    val membersCount: Int = 0,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMember(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberHandle: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JoinedGroupEdge(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val groupName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostLikeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val reaction: String = ReactionType.LIKE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val body: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorHandle: String = "",
    val type: String = NotificationType.LIKE.name,
    val postId: String = "",
    val previewText: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(
        val message: String,
        @StringRes val fallbackRes: Int? = null
    ) : UiState<Nothing>
}

@Composable
fun UiState.Error.resolvedMessage(): String =
    message.ifBlank { fallbackRes?.let { stringResource(it) } ?: stringResource(R.string.error_generic) }

object SocialFormatters {
    fun normalizeHandle(raw: String, fallbackSeed: String = "member"): String {
        val cleaned = raw
            .trim()
            .removePrefix("@")
            .lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .take(30)
        val base = if (cleaned.isNotBlank()) cleaned else fallbackSeed.take(12).ifBlank { "member" }
        return "@$base".take(32)
    }

    fun avatarInitials(displayName: String): String {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "CH"
        }
    }

    fun formatRelativeTime(timestamp: Timestamp?, nowMillis: Long = System.currentTimeMillis()): String {
        val millis = timestamp?.toDate()?.time ?: return "Just now"
        val diffSeconds = ((nowMillis - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> "Just now"
            diffSeconds < 3600L -> "${diffSeconds / 60L}m"
            diffSeconds < 86400L -> "${diffSeconds / 3600L}h"
            diffSeconds < 604800L -> "${diffSeconds / 86400L}d"
            else -> "${diffSeconds / 604800L}w"
        }
    }

    @Composable
    fun formatRelativeTimeLocalized(
        timestamp: Timestamp?,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val millis = timestamp?.toDate()?.time ?: return stringResource(R.string.time_just_now)
        val diffSeconds = ((nowMillis - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> stringResource(R.string.time_just_now)
            diffSeconds < 3600L -> stringResource(R.string.time_minutes_ago, (diffSeconds / 60L).toInt())
            diffSeconds < 86400L -> stringResource(R.string.time_hours_ago, (diffSeconds / 3600L).toInt())
            diffSeconds < 604800L -> stringResource(R.string.time_days_ago, (diffSeconds / 86400L).toInt())
            else -> stringResource(R.string.time_weeks_ago, (diffSeconds / 604800L).toInt())
        }
    }
}
