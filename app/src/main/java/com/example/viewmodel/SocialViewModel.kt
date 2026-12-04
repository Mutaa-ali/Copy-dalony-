package com.example.viewmodel

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.SocialFirestoreRepository
import com.example.model.CommunityGroup
import com.example.model.FeedFilter
import com.example.model.FollowEdge
import com.example.model.FollowerRecord
import com.example.model.GroupMember
import com.example.model.PostCategory
import com.example.model.PostComment
import com.example.model.PublicProfile
import com.example.model.ReactionType
import com.example.model.SocialNotification
import com.example.model.SocialPost
import com.example.model.SocialStory
import com.example.model.StoryStyle
import com.example.model.UiState
import com.example.util.UiText
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialFirestoreRepository,
    currentUser: FirebaseUser
) : ViewModel() {

    val currentUserId: String = currentUser.uid

    private val _seededProfile = MutableStateFlow<PublicProfile?>(null)

    private val _feedFilter = MutableStateFlow(FeedFilter.ALL_FEED)
    val feedFilter: StateFlow<FeedFilter> = _feedFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<PostCategory?>(null)
    val selectedCategory: StateFlow<PostCategory?> = _selectedCategory.asStateFlow()

    private val _peopleSearchQuery = MutableStateFlow("")
    val peopleSearchQuery: StateFlow<String> = _peopleSearchQuery.asStateFlow()

    private val _groupSearchQuery = MutableStateFlow("")
    val groupSearchQuery: StateFlow<String> = _groupSearchQuery.asStateFlow()

    private val _isPublishingPost = MutableStateFlow(false)
    val isPublishingPost: StateFlow<Boolean> = _isPublishingPost.asStateFlow()

    private val _isPublishingStory = MutableStateFlow(false)
    val isPublishingStory: StateFlow<Boolean> = _isPublishingStory.asStateFlow()

    private val _isCreatingGroup = MutableStateFlow(false)
    val isCreatingGroup: StateFlow<Boolean> = _isCreatingGroup.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSendingComment = MutableStateFlow(false)
    val isSendingComment: StateFlow<Boolean> = _isSendingComment.asStateFlow()

    private val _inFlightReactionPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val _inFlightFollowUserIds = MutableStateFlow<Set<String>>(emptySet())
    private val _inFlightGroupIds = MutableStateFlow<Set<String>>(emptySet())

    private val _activeCommentsPostId = MutableStateFlow<String?>(null)
    private val _inspectedFollowersUserId = MutableStateFlow<String?>(null)
    private val _inspectedGroupId = MutableStateFlow<String?>(null)

    private val _actionMessage = MutableStateFlow<UiText?>(null)
    val actionMessage: StateFlow<UiText?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureCurrentUserProfile(currentUser)
                .onSuccess { profile -> _seededProfile.value = profile }
                .onFailure { err ->
                    Log.w(TAG, "Profile bootstrap failed", err)
                    _actionMessage.value = errorUiText(err, R.string.error_init_profile)
                }
        }
    }

    val profilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observePublicProfiles()
            .asUiState(R.string.error_load_members)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val postsState: StateFlow<UiState<List<SocialPost>>> =
        repository.observePublicPosts()
            .asUiState(R.string.error_load_feed)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val storiesState: StateFlow<UiState<List<SocialStory>>> =
        repository.observeStories()
            .asUiState(R.string.error_load_stories)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val groupsState: StateFlow<UiState<List<CommunityGroup>>> =
        repository.observeGroups()
            .asUiState(R.string.error_load_groups)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val joinedGroupIds: StateFlow<Set<String>> =
        repository.observeJoinedGroupIds(currentUserId)
            .catchFirestore("joinedGroupIds", emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catchFirestore("followingIds", emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val followingEdges: StateFlow<List<FollowEdge>> =
        repository.observeFollowingEdges(currentUserId)
            .catchFirestore("followingEdges", emptyList())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val userReactions: StateFlow<Map<String, ReactionType>> =
        repository.observeUserReactions(currentUserId)
            .catchFirestore("userReactions", emptyMap())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val bookmarkedPostIds: StateFlow<Set<String>> =
        repository.observeBookmarkedPostIds(currentUserId)
            .catchFirestore("bookmarkedPostIds", emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val notificationsState: StateFlow<UiState<List<SocialNotification>>> =
        repository.observeNotifications(currentUserId)
            .asUiState(R.string.error_load_notifications)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val currentUserProfile: StateFlow<PublicProfile?> =
        combine(profilesState, _seededProfile) { state, seeded ->
            when (state) {
                is UiState.Success -> state.data.firstOrNull { it.userId == currentUserId } ?: seeded
                else -> seeded
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeCommentsState: StateFlow<UiState<List<PostComment>>> =
        _activeCommentsPostId.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(postId).asUiState(R.string.error_load_comments)
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            UiState.Success(emptyList())
        )

    val inspectedFollowersState: StateFlow<UiState<List<FollowerRecord>>> =
        _inspectedFollowersUserId.flatMapLatest { targetUid ->
            if (targetUid.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeFollowers(targetUid).asUiState(R.string.error_load_followers)
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            UiState.Success(emptyList())
        )

    val groupMembersState: StateFlow<UiState<List<GroupMember>>> =
        _inspectedGroupId.flatMapLatest { groupId ->
            if (groupId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeGroupMembers(groupId).asUiState(R.string.error_load_group_members)
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            UiState.Success(emptyList())
        )

    val unreadNotificationsCount: StateFlow<Int> =
        notificationsState.map { state ->
            when (state) {
                is UiState.Success -> state.data.count { !it.read }
                else -> 0
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    fun setFeedFilter(filter: FeedFilter) {
        _feedFilter.value = filter
    }

    fun selectCategory(category: PostCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun updatePeopleSearchQuery(query: String) {
        _peopleSearchQuery.value = query
    }

    fun updateGroupSearchQuery(query: String) {
        _groupSearchQuery.value = query
    }

    fun openCommentsForPost(postId: String?) {
        _activeCommentsPostId.value = postId
    }

    fun openFollowersForUser(userId: String?) {
        _inspectedFollowersUserId.value = userId
    }

    fun openGroupMembers(groupId: String?) {
        _inspectedGroupId.value = groupId
    }

    fun shareStatusPost(
        text: String,
        category: PostCategory = PostCategory.GENERAL,
        onShared: () -> Unit = {}
    ) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            _actionMessage.value = UiText.Resource(R.string.msg_write_status_first)
            return
        }
        publishPost(
            caption = cleanText,
            category = category,
            group = null,
            locationTag = currentUserProfile.value?.location.orEmpty(),
            photoBase64 = "",
            onPublished = onShared
        )
    }

    fun publishPost(
        caption: String,
        category: PostCategory,
        group: CommunityGroup?,
        locationTag: String,
        photoBase64: String,
        onPublished: () -> Unit
    ) {
        val profile = currentUserProfile.value
        if (profile == null) {
            _actionMessage.value = UiText.Resource(R.string.msg_profile_setting_up)
            return
        }
        if (_isPublishingPost.value) return

        viewModelScope.launch {
            _isPublishingPost.value = true
            try {
                repository.publishPost(
                    author = profile,
                    caption = caption,
                    category = category,
                    group = group,
                    locationTag = locationTag,
                    photoBase64 = photoBase64
                ).onSuccess {
                    if (group == null) {
                        _feedFilter.value = FeedFilter.ALL_FEED
                    }
                    _actionMessage.value = if (group != null) {
                        UiText.Resource(R.string.msg_posted_in_group, listOf(group.name))
                    } else {
                        UiText.Resource(R.string.msg_post_shared)
                    }
                    onPublished()
                }.onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_publish_post)
                }
            } finally {
                _isPublishingPost.value = false
            }
        }
    }

    fun deletePost(post: SocialPost) {
        val myPostsCount = currentUserProfile.value?.postsCount ?: 0
        viewModelScope.launch {
            repository.deletePost(post, myPostsCount)
                .onSuccess {
                    _actionMessage.value = UiText.Resource(R.string.msg_post_deleted)
                }
                .onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_delete_post)
                }
        }
    }

    fun publishStory(
        caption: String,
        photoBase64: String,
        style: StoryStyle,
        onPublished: () -> Unit
    ) {
        val profile = currentUserProfile.value
        if (profile == null) {
            _actionMessage.value = UiText.Resource(R.string.msg_profile_setting_up)
            return
        }
        if (_isPublishingStory.value) return

        viewModelScope.launch {
            _isPublishingStory.value = true
            try {
                repository.publishStory(
                    author = profile,
                    caption = caption,
                    photoBase64 = photoBase64,
                    style = style
                ).onSuccess {
                    _actionMessage.value = UiText.Resource(R.string.msg_story_added)
                    onPublished()
                }.onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_publish_story)
                }
            } finally {
                _isPublishingStory.value = false
            }
        }
    }

    fun deleteStory(story: SocialStory, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(story)
                .onSuccess {
                    _actionMessage.value = UiText.Resource(R.string.msg_story_removed)
                    onDeleted()
                }
                .onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_remove_story)
                }
        }
    }

    fun createGroup(
        name: String,
        description: String,
        category: PostCategory,
        onCreated: (String) -> Unit
    ) {
        val profile = currentUserProfile.value
        if (profile == null) {
            _actionMessage.value = UiText.Resource(R.string.msg_profile_setting_up)
            return
        }
        if (_isCreatingGroup.value) return

        viewModelScope.launch {
            _isCreatingGroup.value = true
            try {
                repository.createGroup(
                    creator = profile,
                    name = name,
                    description = description,
                    category = category
                ).onSuccess { groupId ->
                    _actionMessage.value = UiText.Resource(R.string.msg_group_created, listOf(name))
                    onCreated(groupId)
                }.onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_create_group)
                }
            } finally {
                _isCreatingGroup.value = false
            }
        }
    }

    fun toggleGroupMembership(group: CommunityGroup) {
        val profile = currentUserProfile.value ?: return
        if (group.id in _inFlightGroupIds.value) return
        val currentlyJoined = group.id in joinedGroupIds.value

        viewModelScope.launch {
            _inFlightGroupIds.value = _inFlightGroupIds.value + group.id
            try {
                repository.toggleGroupMembership(profile, group, currentlyJoined)
                    .onSuccess {
                        _actionMessage.value = UiText.Resource(
                            if (currentlyJoined) R.string.msg_left_group else R.string.msg_joined_group,
                            listOf(group.name)
                        )
                    }
                    .onFailure { err ->
                        _actionMessage.value = errorUiText(err, R.string.error_update_group)
                    }
            } finally {
                _inFlightGroupIds.value = _inFlightGroupIds.value - group.id
            }
        }
    }

    fun reactToPost(post: SocialPost, selectedReaction: ReactionType) {
        val profile = currentUserProfile.value ?: return
        if (post.id in _inFlightReactionPostIds.value) return
        val existingReaction = userReactions.value[post.id]

        viewModelScope.launch {
            _inFlightReactionPostIds.value = _inFlightReactionPostIds.value + post.id
            try {
                repository.reactToPost(post, profile, existingReaction, selectedReaction)
                    .onFailure { err ->
                        _actionMessage.value = errorUiText(err, R.string.error_update_reaction)
                    }
            } finally {
                _inFlightReactionPostIds.value = _inFlightReactionPostIds.value - post.id
            }
        }
    }

    fun toggleBookmark(post: SocialPost) {
        val currentlyBookmarked = post.id in bookmarkedPostIds.value
        viewModelScope.launch {
            repository.toggleBookmark(post.id, currentlyBookmarked)
                .onSuccess {
                    _actionMessage.value = UiText.Resource(
                        if (currentlyBookmarked) R.string.msg_bookmark_removed else R.string.msg_bookmark_saved
                    )
                }
                .onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_update_bookmark)
                }
        }
    }

    fun addComment(post: SocialPost, body: String, onSent: () -> Unit) {
        val profile = currentUserProfile.value ?: return
        if (_isSendingComment.value) return

        viewModelScope.launch {
            _isSendingComment.value = true
            try {
                repository.addComment(post, profile, body)
                    .onSuccess { onSent() }
                    .onFailure { err ->
                        _actionMessage.value = errorUiText(err, R.string.error_post_comment)
                    }
            } finally {
                _isSendingComment.value = false
            }
        }
    }

    fun deleteComment(post: SocialPost, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(post, commentId)
                .onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_delete_comment)
                }
        }
    }

    fun toggleFollow(target: PublicProfile) {
        val actor = currentUserProfile.value ?: return
        if (target.userId == currentUserId || target.userId in _inFlightFollowUserIds.value) return
        val currentlyFollowing = target.userId in followingIds.value

        viewModelScope.launch {
            _inFlightFollowUserIds.value = _inFlightFollowUserIds.value + target.userId
            try {
                repository.toggleFollow(actor, target, currentlyFollowing)
                    .onSuccess {
                        _actionMessage.value = UiText.Resource(
                            if (currentlyFollowing) R.string.msg_unfollowed_user else R.string.msg_followed_user,
                            listOf(target.displayName)
                        )
                    }
                    .onFailure { err ->
                        _actionMessage.value = errorUiText(err, R.string.error_update_follow)
                    }
            } finally {
                _inFlightFollowUserIds.value = _inFlightFollowUserIds.value - target.userId
            }
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        location: String,
        interests: List<String>,
        onUpdated: () -> Unit
    ) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            try {
                repository.updateProfile(displayName, handle, bio, location, interests)
                    .onSuccess {
                        _actionMessage.value = UiText.Resource(R.string.msg_profile_updated)
                        onUpdated()
                    }
                    .onFailure { err ->
                        _actionMessage.value = errorUiText(err, R.string.error_save_profile)
                    }
            } finally {
                _isSavingProfile.value = false
            }
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = (notificationsState.value as? UiState.Success)
            ?.data
            ?.filter { !it.read }
            ?.map { it.id }
            .orEmpty()
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markNotificationsRead(unreadIds)
                .onFailure { err ->
                    _actionMessage.value = errorUiText(err, R.string.error_mark_notifications)
                }
        }
    }

    fun markNotificationRead(notification: SocialNotification) {
        if (notification.read) return
        viewModelScope.launch {
            repository.markNotificationsRead(listOf(notification.id))
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private fun errorUiText(error: Throwable, @StringRes fallbackRes: Int): UiText {
        val msg = error.localizedMessage?.takeIf { it.isNotBlank() }
        return if (msg != null) UiText.Dynamic(msg) else UiText.Resource(fallbackRes)
    }

    private fun <T> Flow<T>.asUiState(@StringRes fallbackRes: Int): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing Firestore stream", rootError)
                emit(UiState.Error(rootError.localizedMessage.orEmpty(), fallbackRes))
            }

    private fun <T> Flow<T>.catchFirestore(label: String, fallback: T): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", firestoreError ?: error)
            emit(fallback)
        }

    private companion object {
        const val TAG = "SocialVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
