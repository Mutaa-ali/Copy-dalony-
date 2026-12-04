package com.example.ui.screens

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PostCategory
import com.example.model.SocialPost
import com.example.model.UiState
import com.example.model.resolvedMessage
import com.example.viewmodel.UserProfileViewModel

private enum class UserProfileTab(@StringRes val labelRes: Int) {
    POSTS(R.string.profile_tab_posts),
    SAVED(R.string.profile_tab_saved)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    viewModel: UserProfileViewModel,
    onOpenGroupDetail: (String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onOpenComments: (SocialPost) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val userPostsState by viewModel.userPostsState.collectAsStateWithLifecycle()
    val savedPostsState by viewModel.savedPostsState.collectAsStateWithLifecycle()
    val userReactions by viewModel.userReactions.collectAsStateWithLifecycle()
    val bookmarkedPostIds by viewModel.bookmarkedPostIds.collectAsStateWithLifecycle()
    val followingEdges by viewModel.followingEdges.collectAsStateWithLifecycle()
    val followersState by viewModel.followersState.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val bioDraftState by viewModel.bioDraftState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(UserProfileTab.POSTS) }
    var showEditProfileSheet by remember { mutableStateOf(false) }
    var connectionsMode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            onShowMessage(msg.resolve(context))
            viewModel.clearActionMessage()
        }
    }

    when (val state = profileState) {
        UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("user_profile_loading"))
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Text(
                        text = state.resolvedMessage(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        }

        is UiState.Success -> {
            val profile = state.data
            val activePostsState = when (selectedTab) {
                UserProfileTab.POSTS -> userPostsState
                UserProfileTab.SAVED -> savedPostsState
            }

            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .testTag("user_profile_screen"),
                    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(88.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = 18.dp)
                                        .padding(bottom = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = (-26).dp)
                                                .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        ) {
                                            MemberAvatar(displayName = profile.displayName, size = 72.dp)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = profile.displayName,
                                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                                modifier = Modifier.testTag("user_profile_name")
                                            )
                                            Text(
                                                text = profile.handle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (profile.location.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.LocationOn,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = profile.location,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = profile.bio.ifBlank { stringResource(R.string.profile_bio_placeholder) },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (profile.bio.isNotBlank()) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("user_profile_bio")
                                        )
                                        IconButton(
                                            onClick = { showEditProfileSheet = true },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("quick_edit_bio_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = stringResource(R.string.cd_edit_name_bio),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (profile.interests.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            profile.interests.forEach { raw ->
                                                val category = PostCategory.fromRaw(raw)
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(99.dp)
                                                ) {
                                                    Text(
                                                        text = stringResource(category.labelRes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        val sharedPostCount = (userPostsState as? UiState.Success)?.data?.size
                                            ?: profile.postsCount
                                        UserProfileStatPill(
                                            count = sharedPostCount,
                                            label = stringResource(R.string.profile_stat_posts),
                                            onClick = null,
                                            testTag = "profile_stat_posts"
                                        )
                                        UserProfileStatPill(
                                            count = profile.followersCount,
                                            label = stringResource(R.string.profile_stat_followers),
                                            onClick = { connectionsMode = "followers" },
                                            testTag = "profile_stat_followers"
                                        )
                                        UserProfileStatPill(
                                            count = profile.followingCount,
                                            label = stringResource(R.string.profile_stat_following),
                                            onClick = { connectionsMode = "following" },
                                            testTag = "profile_stat_following"
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showEditProfileSheet = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("edit_profile_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.action_edit_profile))
                                        }
                                        TextButton(
                                            onClick = { showEditProfileSheet = true },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("open_ai_bio_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.action_ai_bio))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            UserProfileTab.entries.forEachIndexed { index, tab ->
                                SegmentedButton(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = UserProfileTab.entries.size
                                    ),
                                    modifier = Modifier.testTag("profile_tab_${tab.name.lowercase()}")
                                ) {
                                    Text(stringResource(tab.labelRes))
                                }
                            }
                        }
                    }

                    when (activePostsState) {
                        UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is UiState.Error -> {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.large,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = activePostsState.resolvedMessage(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            val displayedPosts = activePostsState.data
                            if (displayedPosts.isEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (selectedTab == UserProfileTab.SAVED) {
                                                stringResource(R.string.profile_empty_saved)
                                            } else {
                                                stringResource(R.string.user_profile_empty_posts)
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                            } else {
                                items(displayedPosts, key = { it.id }) { post ->
                                    SocialPostCard(
                                        post = post,
                                        isOwnPost = post.authorId == viewModel.currentUserId,
                                        userReaction = userReactions[post.id],
                                        isBookmarked = post.id in bookmarkedPostIds,
                                        onAuthorClick = { onOpenAuthorProfile(post.authorId) },
                                        onGroupClick = onOpenGroupDetail,
                                        onReact = { reaction -> viewModel.reactToPost(post, reaction) },
                                        onCommentClick = { onOpenComments(post) },
                                        onBookmarkClick = { viewModel.toggleBookmark(post) },
                                        onShareClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "${post.authorName}: ${post.caption}")
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    shareIntent,
                                                    context.getString(R.string.share_post_chooser_title)
                                                )
                                            )
                                        },
                                        onDeleteClick = { viewModel.deletePost(post) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showEditProfileSheet) {
                EditProfileSheet(
                    profile = profile,
                    isSaving = isSavingProfile,
                    bioDraftState = bioDraftState,
                    onDraftBioWithAi = viewModel::draftBioWithGemini,
                    onDismiss = {
                        viewModel.resetBioDraftState()
                        showEditProfileSheet = false
                    },
                    onSave = { name, handle, bio, location, interests ->
                        viewModel.updateProfile(
                            displayName = name,
                            handle = handle,
                            bio = bio,
                            location = location,
                            interests = interests,
                            onUpdated = {
                                viewModel.resetBioDraftState()
                                showEditProfileSheet = false
                            }
                        )
                    }
                )
            }

            val mode = connectionsMode
            if (mode != null) {
                val isFollowingList = mode == "following"
                ConnectionsListSheet(
                    title = if (isFollowingList) {
                        stringResource(R.string.connections_following)
                    } else {
                        stringResource(R.string.connections_followers)
                    },
                    followersState = if (!isFollowingList) followersState else null,
                    followingEdges = if (isFollowingList) followingEdges else null,
                    onDismiss = { connectionsMode = null },
                    onSelectUser = { selectedUid ->
                        connectionsMode = null
                        onOpenAuthorProfile(selectedUid)
                    }
                )
            }
        }
    }
}

@Composable
private fun UserProfileStatPill(
    count: Int,
    label: String,
    onClick: (() -> Unit)?,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
