package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PostCategory
import com.example.viewmodel.FeedViewModel

@Composable
fun StatusComposer(
    feedViewModel: FeedViewModel,
    modifier: Modifier = Modifier,
    onOpenFullComposer: (() -> Unit)? = null,
    onOpenStoryComposer: (() -> Unit)? = null,
    onOpenGroups: (() -> Unit)? = null
) {
    val currentUserProfile by feedViewModel.currentUserProfile.collectAsStateWithLifecycle()
    val isPublishing by feedViewModel.isPublishingPost.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    var statusText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(PostCategory.GENERAL) }
    var isFocused by remember { mutableStateOf(false) }

    val fallbackMember = stringResource(R.string.label_member)
    val displayName = currentUserProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackMember
    val firstName = displayName.substringBefore(' ')
    val showTopicRow = isFocused || statusText.isNotEmpty()
    val canShare = statusText.isNotBlank() && !isPublishing

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("status_composer_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemberAvatar(
                    displayName = displayName,
                    size = 40.dp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                OutlinedTextField(
                    value = statusText,
                    onValueChange = { updated ->
                        if (updated.length <= MAX_STATUS_LENGTH) {
                            statusText = updated
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.status_placeholder, firstName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    enabled = !isPublishing,
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState -> isFocused = focusState.isFocused }
                        .testTag("status_composer_input")
                )
            }

            AnimatedVisibility(
                visible = showTopicRow,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PostCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                enabled = !isPublishing,
                                label = { Text(stringResource(category.labelRes)) },
                                modifier = Modifier.testTag("status_topic_${category.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = stringResource(R.string.status_char_counter, statusText.length, MAX_STATUS_LENGTH),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onOpenFullComposer != null) {
                        StatusComposerActionButton(
                            icon = Icons.Outlined.PhotoCamera,
                            label = stringResource(R.string.quick_photo),
                            tint = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenFullComposer,
                            testTag = "quick_action_photo"
                        )
                    }
                    if (onOpenStoryComposer != null) {
                        StatusComposerActionButton(
                            icon = Icons.Outlined.AutoStories,
                            label = stringResource(R.string.quick_story),
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onOpenStoryComposer,
                            testTag = "quick_action_story"
                        )
                    }
                    if (onOpenGroups != null) {
                        StatusComposerActionButton(
                            icon = Icons.Outlined.Groups,
                            label = stringResource(R.string.quick_groups),
                            tint = MaterialTheme.colorScheme.tertiary,
                            onClick = onOpenGroups,
                            testTag = "quick_action_groups"
                        )
                    }
                }

                Button(
                    onClick = {
                        feedViewModel.shareStatusPost(
                            text = statusText,
                            category = selectedCategory,
                            onShared = {
                                statusText = ""
                                selectedCategory = PostCategory.GENERAL
                                focusManager.clearFocus()
                            }
                        )
                    },
                    enabled = canShare,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("status_composer_share_button")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.status_sharing))
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_share_post),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.status_share))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusComposerActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private const val MAX_STATUS_LENGTH = 1500
