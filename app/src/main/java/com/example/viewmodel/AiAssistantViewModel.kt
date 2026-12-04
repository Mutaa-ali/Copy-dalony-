package com.example.viewmodel

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.CircleHubAiService
import com.example.ai.PostDraftSuggestion
import com.example.ai.PostTone
import com.example.model.PostCategory
import com.example.model.SocialPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface AiStreamUiState {
    data object Idle : AiStreamUiState
    data object Loading : AiStreamUiState
    data class Streaming(val text: String) : AiStreamUiState
    data class Success(val text: String) : AiStreamUiState
    data class Error(
        val message: String,
        @StringRes val fallbackRes: Int? = null
    ) : AiStreamUiState
}

@Composable
fun AiStreamUiState.Error.resolvedMessage(): String =
    message.ifBlank { fallbackRes?.let { stringResource(it) } ?: stringResource(R.string.error_generic) }

sealed interface AiActionUiState<out T> {
    data object Idle : AiActionUiState<Nothing>
    data object Loading : AiActionUiState<Nothing>
    data class Success<T>(val data: T) : AiActionUiState<T>
    data class Error(
        val message: String,
        @StringRes val fallbackRes: Int? = null
    ) : AiActionUiState<Nothing>
}

@Composable
fun AiActionUiState.Error.resolvedMessage(): String =
    message.ifBlank { fallbackRes?.let { stringResource(it) } ?: stringResource(R.string.error_generic) }

class AiAssistantViewModel(
    private val aiService: CircleHubAiService = CircleHubAiService()
) : ViewModel() {

    private val _briefState = MutableStateFlow<AiStreamUiState>(AiStreamUiState.Idle)
    val briefState: StateFlow<AiStreamUiState> = _briefState.asStateFlow()

    private val _postDraftState = MutableStateFlow<AiActionUiState<PostDraftSuggestion>>(AiActionUiState.Idle)
    val postDraftState: StateFlow<AiActionUiState<PostDraftSuggestion>> = _postDraftState.asStateFlow()

    private val _storyLineState = MutableStateFlow<AiActionUiState<String>>(AiActionUiState.Idle)
    val storyLineState: StateFlow<AiActionUiState<String>> = _storyLineState.asStateFlow()

    private val _replySuggestionsState = MutableStateFlow<AiActionUiState<List<String>>>(AiActionUiState.Idle)
    val replySuggestionsState: StateFlow<AiActionUiState<List<String>>> = _replySuggestionsState.asStateFlow()

    private val _groupDescState = MutableStateFlow<AiActionUiState<String>>(AiActionUiState.Idle)
    val groupDescState: StateFlow<AiActionUiState<String>> = _groupDescState.asStateFlow()

    private var summaryJob: Job? = null

    fun generateFeedSummary(scopeLabel: String, posts: List<SocialPost>) {
        summaryJob?.cancel()
        if (posts.isEmpty()) {
            _briefState.value = AiStreamUiState.Error("", R.string.error_ai_no_posts)
            return
        }
        summaryJob = viewModelScope.launch {
            _briefState.value = AiStreamUiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.streamFeedSummary(scopeLabel, posts).collect { chunk ->
                        accumulated.append(chunk)
                        _briefState.value = AiStreamUiState.Streaming(accumulated.toString())
                    }
                }
                if (accumulated.isNotBlank()) {
                    _briefState.value = AiStreamUiState.Success(accumulated.toString())
                } else {
                    _briefState.value = AiStreamUiState.Error("", R.string.error_ai_empty_summary)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Feed summary timed out", e)
                _briefState.value = AiStreamUiState.Error("", R.string.error_ai_summary_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate feed summary", e)
                _briefState.value = AiStreamUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_summary_failed
                )
            }
        }
    }

    fun draftPost(
        existingText: String,
        photoBase64: String,
        groupName: String?,
        tone: PostTone,
        onDraftReady: (PostDraftSuggestion) -> Unit
    ) {
        viewModelScope.launch {
            _postDraftState.value = AiActionUiState.Loading
            try {
                val suggestion = withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.draftPost(existingText, photoBase64, groupName, tone)
                }
                _postDraftState.value = AiActionUiState.Success(suggestion)
                onDraftReady(suggestion)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Post draft timed out", e)
                _postDraftState.value = AiActionUiState.Error("", R.string.error_ai_draft_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to draft post with Gemini", e)
                _postDraftState.value = AiActionUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_draft_failed
                )
            }
        }
    }

    fun draftStoryLine(
        existingText: String,
        photoBase64: String,
        onLineReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _storyLineState.value = AiActionUiState.Loading
            try {
                val line = withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.draftStoryLine(existingText, photoBase64)
                }
                _storyLineState.value = AiActionUiState.Success(line)
                onLineReady(line)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Story line timed out", e)
                _storyLineState.value = AiActionUiState.Error("", R.string.error_ai_story_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to suggest story line", e)
                _storyLineState.value = AiActionUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_story_failed
                )
            }
        }
    }

    fun suggestReplies(post: SocialPost) {
        viewModelScope.launch {
            _replySuggestionsState.value = AiActionUiState.Loading
            try {
                val replies = withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.suggestReplies(post)
                }
                if (replies.isEmpty()) {
                    _replySuggestionsState.value = AiActionUiState.Error("", R.string.error_ai_no_replies)
                } else {
                    _replySuggestionsState.value = AiActionUiState.Success(replies)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Reply suggestions timed out", e)
                _replySuggestionsState.value = AiActionUiState.Error("", R.string.error_ai_replies_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to suggest comment replies", e)
                _replySuggestionsState.value = AiActionUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_replies_failed
                )
            }
        }
    }

    fun draftGroupDescription(
        groupName: String,
        category: PostCategory,
        onDescriptionReady: (String) -> Unit
    ) {
        if (groupName.trim().length < 2) {
            _groupDescState.value = AiActionUiState.Error("", R.string.error_ai_enter_group_name)
            return
        }
        viewModelScope.launch {
            _groupDescState.value = AiActionUiState.Loading
            try {
                val description = withTimeout(AI_TIMEOUT_MILLIS) {
                    aiService.draftGroupDescription(groupName.trim(), category)
                }
                _groupDescState.value = AiActionUiState.Success(description)
                onDescriptionReady(description)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Group description timed out", e)
                _groupDescState.value = AiActionUiState.Error("", R.string.error_ai_group_desc_timeout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to draft group description", e)
                _groupDescState.value = AiActionUiState.Error(
                    e.localizedMessage.orEmpty(),
                    R.string.error_ai_group_desc_failed
                )
            }
        }
    }

    fun resetPostDraftState() {
        _postDraftState.value = AiActionUiState.Idle
    }

    fun resetStoryLineState() {
        _storyLineState.value = AiActionUiState.Idle
    }

    fun resetReplySuggestions() {
        _replySuggestionsState.value = AiActionUiState.Idle
    }

    fun resetGroupDescState() {
        _groupDescState.value = AiActionUiState.Idle
    }

    private companion object {
        const val TAG = "AiAssistantVM"
        const val AI_TIMEOUT_MILLIS = 60_000L
    }
}
