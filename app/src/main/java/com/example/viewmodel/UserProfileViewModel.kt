package com.example.viewmodel

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.CircleHubAiService
import com.example.data.SocialFirestoreRepository
import com.example.model.FollowEdge
import com.example.model.FollowerRecord
import com.example.model.PublicProfile
import com.example.model.ReactionType
import com.example.model.SocialPost
import com.example.model.UiState
import com.example.util.UiText
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class UserProfileViewModel(
    private val repository: SocialFirestoreRepository,
    currentUser: FirebaseUser,
    private val aiService: CircleHubAiService = CircleHubAiService()
) : ViewModel() {

    val currentUserId: String = currentUser.uid

    private val _seededProfile = MutableStateFlow<PublicProfile?>(null)
    private val _bootstrapError = MutableStateFlow<String?>(null)

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _bioDraftState = MutableStateFlow<AiActionUiState<String>>(AiActionUiState.Idle)
    val bioDraftState: StateFlow<AiActionUiState<String>> = _bioDraftState.asStateFlow()

    private val _actionMessage = MutableStateFlow<UiText?>(null)
    val actionMessage: StateFlow<UiText?> = _actionMessage.asStateFlow()

    private val _inFlightReactionPostIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            repository.ensureCurrentUserProfile(currentUser)
                .onSuccess { profile -> _seededProfile.value = profile }
                .onFailure { err ->
                    Log.w(TAG, "Profile bootstrap failed", err)
                    _bootstrapError.value = err.localizedMessage.orEmpty()
                }
        }
    }

    val profileState: StateFlow<UiState<PublicProfile>> =
        combine(
            repository.observeUserProfile(currentUserId).asUiState(R.string.error_load_profile),
            _seededProfile,
            _bootstrapError
        ) { remoteState, seeded, bootstrapError ->
            when (remoteState) {
                is UiState.Success -> {
                    val resolved = remoteState.data ?: seeded
                    when {
                        resolved != null -> UiState.Success(resolved)
                        bootstrapError != null -> UiState.Error(bootstrapError, R.string.error_load_profile)
                        else -> UiState.Loading
                    }
                }
                is UiState.Error -> {
                    if (seeded != null) {
                        UiState.Success(seeded)
                    } else {
                        UiState.Error(remoteState.message, remoteState.fallbackRes ?: R.string.error_load_profile)
                    }
                }
                UiState.Loading -> {
                    when {
                        seeded != null -> UiState.Success(seeded)
                        bootstrapError != null -> UiState.Error(bootstrapError, R.string.error_load_profile)
                        else -> UiState.Loading
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val userPostsState: StateFlow<UiState<List<SocialPost>>> =
        repository.observeUserPosts(currentUserId)
            .asUiState(R.string.error_load_user_posts)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val bookmarkedPostIds: StateFlow<Set<String>> =
        repository.observeBookmarkedPostIds(currentUserId)
            .catchFirestore("bookmarkedPostIds", emptySet())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val savedPostsState: StateFlow<UiState<List<SocialPost>>> =
        combine(
            repository.observePublicPosts(),
            bookmarkedPostIds
        ) { posts, savedIds ->
            posts.filter { it.id in savedIds }
        }.asUiState(R.string.error_load_saved_posts)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val userReactions: StateFlow<Map<String, ReactionType>> =
        repository.observeUserReactions(currentUserId)
            .catchFirestore("userReactions", emptyMap())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val followingEdges: StateFlow<List<FollowEdge>> =
        repository.observeFollowingEdges(currentUserId)
            .catchFirestore("followingEdges", emptyList())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val followersState: StateFlow<UiState<List<FollowerRecord>>> =
        repository.observeFollowers(currentUserId)
            .asUiState(R.string.error_load_followers)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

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

    fun draftBioWithGemini(
        displayName: String,
        location: String,
        interests: List<String>,
        existingBio: String,
        onBioReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _bioDraftState.value = AiActionUiState.Loading
            try {
                val bio = withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.draftProfileBio(
                        displayName = displayName,
                        location = location,
                        interests = interests,
                        existingBio = existingBio
                    )
                }
                _bioDraftState.value = AiActionUiState.Success(bio)
                onBioReady(bio)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Profile bio generation timed out", e)
                _bioDraftState.value = AiActionUiState.Error("", R.string.error_ai_bio_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to draft profile bio", e)
                _bioDraftState.value = AiActionUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_bio_failed
                )
            }
        }
    }

    fun resetBioDraftState() {
        _bioDraftState.value = AiActionUiState.Idle
    }

    fun reactToPost(post: SocialPost, selectedReaction: ReactionType) {
        val profile = (profileState.value as? UiState.Success)?.data ?: _seededProfile.value ?: return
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

    fun deletePost(post: SocialPost) {
        val myPostsCount = (profileState.value as? UiState.Success)?.data?.postsCount ?: 0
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
                Log.w(TAG, "Error observing user profile stream", rootError)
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
        const val TAG = "UserProfileVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val AI_TIMEOUT_MILLIS = 60_000L
    }
}
