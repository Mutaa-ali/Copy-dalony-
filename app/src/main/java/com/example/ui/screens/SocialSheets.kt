package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.PostDraftSuggestion
import com.example.ai.PostTone
import com.example.model.CommunityGroup
import com.example.model.FollowEdge
import com.example.model.FollowerRecord
import com.example.model.GroupMember
import com.example.model.PostCategory
import com.example.model.PostComment
import com.example.model.PublicProfile
import com.example.model.SocialFormatters
import com.example.model.SocialPost
import com.example.model.UiState
import com.example.model.resolvedMessage
import com.example.util.PhotoMediaHelper
import com.example.viewmodel.AiActionUiState
import com.example.viewmodel.resolvedMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostComposerSheet(
    isPublishing: Boolean,
    defaultLocation: String,
    joinedGroups: List<CommunityGroup>,
    initialGroup: CommunityGroup?,
    aiDraftState: AiActionUiState<PostDraftSuggestion>,
    onDraftWithAi: (
        existingText: String,
        photoBase64: String,
        groupName: String?,
        tone: PostTone,
        onDraftReady: (PostDraftSuggestion) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    onPublish: (
        caption: String,
        category: PostCategory,
        group: CommunityGroup?,
        locationTag: String,
        photoBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var caption by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PostCategory.GENERAL) }
    var selectedGroup by remember(initialGroup?.id) { mutableStateOf(initialGroup) }
    var selectedTone by remember { mutableStateOf(PostTone.FRIENDLY) }
    var locationTag by remember { mutableStateOf(defaultLocation) }
    var photoBase64 by remember { mutableStateOf("") }
    var photoError by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val decodedPreview = remember(photoBase64) {
        PhotoMediaHelper.decodeBase64ToImageBitmap(photoBase64)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoError = null
        isProcessingPhoto = true
        scope.launch {
            PhotoMediaHelper.encodePickerUriToBase64(context, uri)
                .onSuccess { encoded -> photoBase64 = encoded }
                .onFailure { err ->
                    photoError = err.localizedMessage ?: context.getString(R.string.error_attach_photo)
                }
            isProcessingPhoto = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (selectedGroup != null) {
                    stringResource(R.string.composer_post_in, selectedGroup?.name.orEmpty())
                } else {
                    stringResource(R.string.composer_create_post)
                },
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 1500) caption = it },
                label = { Text(stringResource(R.string.composer_caption_label)) },
                placeholder = { Text(stringResource(R.string.composer_caption_placeholder)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("composer_caption_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.gemini_assistant_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        TextButton(
                            onClick = {
                                onDraftWithAi(
                                    caption,
                                    photoBase64,
                                    selectedGroup?.name,
                                    selectedTone
                                ) { suggestion ->
                                    caption = suggestion.caption
                                    selectedCategory = suggestion.category
                                }
                            },
                            enabled = aiDraftState !is AiActionUiState.Loading && !isPublishing && !isProcessingPhoto,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gemini_draft_post_button")
                        ) {
                            if (aiDraftState is AiActionUiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ai_writing))
                            } else {
                                Text(
                                    when {
                                        photoBase64.isNotBlank() && caption.isBlank() -> stringResource(R.string.ai_caption_photo)
                                        caption.isNotBlank() -> stringResource(R.string.ai_polish_draft)
                                        else -> stringResource(R.string.ai_draft_idea)
                                    }
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PostTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(stringResource(tone.labelRes)) },
                                modifier = Modifier.testTag("tone_chip_${tone.name.lowercase()}")
                            )
                        }
                    }

                    if (aiDraftState is AiActionUiState.Error) {
                        Text(
                            text = aiDraftState.resolvedMessage(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (joinedGroups.isNotEmpty() || initialGroup != null) {
                val options = (listOfNotNull(initialGroup) + joinedGroups).distinctBy { it.id }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_post_to),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null },
                            label = { Text(stringResource(R.string.label_main_feed)) }
                        )
                        options.forEach { group ->
                            FilterChip(
                                selected = selectedGroup?.id == group.id,
                                onClick = { selectedGroup = group },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(group.name) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = locationTag,
                onValueChange = { if (it.length <= 80) locationTag = it },
                label = { Text(stringResource(R.string.composer_location_label)) },
                leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("composer_location_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PostCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(stringResource(category.labelRes)) },
                            modifier = Modifier.testTag("composer_topic_${category.name.lowercase()}")
                        )
                    }
                }
            }

            if (decodedPreview != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = decodedPreview,
                        contentDescription = stringResource(R.string.cd_selected_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        IconButton(
                            onClick = { photoBase64 = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_remove_photo)
                            )
                        }
                    }
                }
            }

            if (photoError != null) {
                Text(
                    text = photoError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isPublishing && !isProcessingPhoto,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_photo_button")
                ) {
                    if (isProcessingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (decodedPreview == null) {
                            stringResource(R.string.action_attach_photo)
                        } else {
                            stringResource(R.string.action_change_photo)
                        }
                    )
                }

                Spacer(Modifier.weight(1f))

                Button(
                    onClick = {
                        onPublish(caption, selectedCategory, selectedGroup, locationTag, photoBase64)
                    },
                    enabled = !isPublishing && !isProcessingPhoto &&
                        (caption.isNotBlank() || photoBase64.isNotBlank()),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("publish_post_button")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.action_post))
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommentsSheet(
    post: SocialPost,
    commentsState: UiState<List<PostComment>>,
    currentUserId: String,
    isSending: Boolean,
    replySuggestionsState: AiActionUiState<List<String>>,
    onSuggestReplies: () -> Unit,
    onDismiss: () -> Unit,
    onSendComment: (String, onCleared: () -> Unit) -> Unit,
    onDeleteComment: (String) -> Unit,
    onAuthorClick: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.comments_title_count, post.commentsCount),
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = onSuggestReplies,
                    enabled = replySuggestionsState !is AiActionUiState.Loading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gemini_suggest_replies_button")
                ) {
                    if (replySuggestionsState is AiActionUiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_suggest_replies))
                }
            }

            when (replySuggestionsState) {
                is AiActionUiState.Success -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        replySuggestionsState.data.forEachIndexed { idx, reply ->
                            AssistChip(
                                onClick = { commentInput = reply },
                                label = { Text(reply) },
                                modifier = Modifier.testTag("suggested_reply_chip_$idx")
                            )
                        }
                    }
                }

                is AiActionUiState.Error -> {
                    Text(
                        text = replySuggestionsState.resolvedMessage(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                else -> Unit
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 360.dp)
            ) {
                when (commentsState) {
                    UiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    is UiState.Error -> {
                        Text(
                            text = commentsState.resolvedMessage(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            Text(
                                text = stringResource(R.string.comments_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 20.dp)
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(commentsState.data, key = { it.id }) { comment ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            MemberAvatar(
                                                displayName = comment.authorName,
                                                size = 34.dp,
                                                modifier = Modifier.clickable { onAuthorClick(comment.authorId) }
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = comment.authorName,
                                                        style = MaterialTheme.typography.titleSmall
                                                    )
                                                    Text(
                                                        text = SocialFormatters.formatRelativeTimeLocalized(comment.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = comment.body,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            if (comment.authorId == currentUserId || post.authorId == currentUserId) {
                                                IconButton(
                                                    onClick = { onDeleteComment(comment.id) },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = stringResource(R.string.cd_delete_comment),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { if (it.length <= 600) commentInput = it },
                    placeholder = { Text(stringResource(R.string.comment_input_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        onSendComment(commentInput) { commentInput = "" }
                    },
                    enabled = !isSending && commentInput.isNotBlank(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("send_comment_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_comment),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    profile: PublicProfile,
    isSaving: Boolean,
    bioDraftState: AiActionUiState<String> = AiActionUiState.Idle,
    onDraftBioWithAi: ((displayName: String, location: String, interests: List<String>, existingBio: String, onReady: (String) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (displayName: String, handle: String, bio: String, location: String, interests: List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(profile.userId) { mutableStateOf(profile.displayName) }
    var handle by remember(profile.userId) { mutableStateOf(profile.handle) }
    var bio by remember(profile.userId) { mutableStateOf(profile.bio) }
    var location by remember(profile.userId) { mutableStateOf(profile.location) }
    var interests by remember(profile.userId) { mutableStateOf(profile.interests.toSet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.edit_profile_title),
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) displayName = it },
                label = { Text(stringResource(R.string.edit_display_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_display_name_input")
            )

            OutlinedTextField(
                value = handle,
                onValueChange = { if (it.length <= 32) handle = it },
                label = { Text(stringResource(R.string.edit_handle_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_handle_input")
            )

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 80) location = it },
                label = { Text(stringResource(R.string.edit_location_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_location_input")
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 240) bio = it },
                label = { Text(stringResource(R.string.edit_bio_label)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_bio_input")
            )

            if (onDraftBioWithAi != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bioDraftState is AiActionUiState.Error) {
                        Text(
                            text = bioDraftState.resolvedMessage(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextButton(
                        onClick = {
                            onDraftBioWithAi(displayName, location, interests.toList(), bio) { generatedBio ->
                                bio = generatedBio
                            }
                        },
                        enabled = bioDraftState !is AiActionUiState.Loading && !isSaving,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gemini_bio_button")
                    ) {
                        if (bioDraftState is AiActionUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (bio.isBlank()) {
                                stringResource(R.string.ai_write_bio)
                            } else {
                                stringResource(R.string.ai_polish_bio)
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_interests),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PostCategory.entries.forEach { category ->
                        val selected = category.name in interests
                        FilterChip(
                            selected = selected,
                            onClick = {
                                interests = if (selected) interests - category.name else interests + category.name
                            },
                            label = { Text(stringResource(category.labelRes)) }
                        )
                    }
                }
            }

            Button(
                onClick = { onSave(displayName, handle, bio, location, interests.toList()) },
                enabled = !isSaving && displayName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_profile_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(R.string.action_save_profile))
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionsListSheet(
    title: String,
    followersState: UiState<List<FollowerRecord>>?,
    followingEdges: List<FollowEdge>?,
    groupMembersState: UiState<List<GroupMember>>? = null,
    onDismiss: () -> Unit,
    onSelectUser: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)

            when {
                followingEdges != null -> {
                    if (followingEdges.isEmpty()) {
                        Text(
                            text = stringResource(R.string.connections_empty_following),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(followingEdges, key = { it.targetUserId }) { edge ->
                                ConnectionRow(
                                    name = edge.targetName,
                                    handle = edge.targetHandle,
                                    onClick = { onSelectUser(edge.targetUserId) }
                                )
                            }
                        }
                    }
                }

                groupMembersState != null -> {
                    when (groupMembersState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Text(
                                text = groupMembersState.resolvedMessage(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(bottom = 24.dp)
                            )
                        }

                        is UiState.Success -> {
                            if (groupMembersState.data.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.connections_empty_members),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 24.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 360.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(groupMembersState.data, key = { it.userId }) { member ->
                                        ConnectionRow(
                                            name = member.memberName,
                                            handle = member.memberHandle,
                                            onClick = { onSelectUser(member.userId) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                followersState is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                followersState is UiState.Error -> {
                    Text(
                        text = followersState.resolvedMessage(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }

                followersState is UiState.Success -> {
                    if (followersState.data.isEmpty()) {
                        Text(
                            text = stringResource(R.string.connections_empty_followers),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(followersState.data, key = { it.followerId }) { record ->
                                ConnectionRow(
                                    name = record.followerName,
                                    handle = record.followerHandle,
                                    onClick = { onSelectUser(record.followerId) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ConnectionRow(
    name: String,
    handle: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MemberAvatar(displayName = name, size = 38.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = handle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
