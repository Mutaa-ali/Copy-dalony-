package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CommunityGroup
import com.example.model.PostCategory
import com.example.model.ReactionType
import com.example.model.SocialPost
import com.example.model.UiState
import com.example.model.resolvedMessage

@Composable
fun GroupsScreen(
    groupsState: UiState<List<CommunityGroup>>,
    postsState: UiState<List<SocialPost>>,
    joinedGroupIds: Set<String>,
    selectedGroupId: String?,
    searchQuery: String,
    currentUserId: String,
    userReactions: Map<String, ReactionType>,
    bookmarkedPostIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onToggleMembership: (CommunityGroup) -> Unit,
    onOpenCreateGroup: () -> Unit,
    onOpenGroupComposer: (CommunityGroup) -> Unit,
    onOpenGroupMembers: (CommunityGroup) -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onReactToPost: (SocialPost, ReactionType) -> Unit,
    onOpenComments: (SocialPost) -> Unit,
    onToggleBookmark: (SocialPost) -> Unit,
    onDeletePost: (SocialPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val selectedGroup = selectedGroupId?.let { id -> groups.firstOrNull { it.id == id } }

    if (selectedGroup != null) {
        BackHandler {
            onSelectGroup(null)
        }
        GroupDetailView(
            group = selectedGroup,
            isJoined = selectedGroup.id in joinedGroupIds,
            postsState = postsState,
            currentUserId = currentUserId,
            userReactions = userReactions,
            bookmarkedPostIds = bookmarkedPostIds,
            onBack = { onSelectGroup(null) },
            onToggleMembership = { onToggleMembership(selectedGroup) },
            onOpenGroupComposer = { onOpenGroupComposer(selectedGroup) },
            onOpenGroupMembers = { onOpenGroupMembers(selectedGroup) },
            onOpenAuthorProfile = onOpenAuthorProfile,
            onReactToPost = onReactToPost,
            onOpenComments = onOpenComments,
            onToggleBookmark = onToggleBookmark,
            onDeletePost = onDeletePost,
            modifier = modifier
        )
        return
    }

    var showJoinedOnly by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.groups_title),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = stringResource(R.string.groups_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenCreateGroup,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_group_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_new))
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.groups_search_placeholder)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_groups_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showJoinedOnly,
                            onClick = { showJoinedOnly = false },
                            label = { Text(stringResource(R.string.groups_discover_count, groups.size)) },
                            modifier = Modifier.testTag("groups_filter_all")
                        )
                        FilterChip(
                            selected = showJoinedOnly,
                            onClick = { showJoinedOnly = true },
                            label = { Text(stringResource(R.string.groups_mine_count, joinedGroupIds.size)) },
                            modifier = Modifier.testTag("groups_filter_joined")
                        )
                    }
                }
            }

            when (groupsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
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
                                text = groupsState.resolvedMessage(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val cleanQuery = searchQuery.trim().lowercase()
                    val filteredGroups = groupsState.data
                        .filter { !showJoinedOnly || it.id in joinedGroupIds }
                        .filter { group ->
                            cleanQuery.isBlank() ||
                                group.name.lowercase().contains(cleanQuery) ||
                                group.description.lowercase().contains(cleanQuery) ||
                                PostCategory.fromRaw(group.category).label.lowercase().contains(cleanQuery)
                        }

                    if (filteredGroups.isEmpty()) {
                        item {
                            EmptyGroupsCard(
                                showJoinedOnly = showJoinedOnly,
                                hasQuery = cleanQuery.isNotBlank(),
                                onCreateGroup = onOpenCreateGroup,
                                onShowAll = { showJoinedOnly = false }
                            )
                        }
                    } else {
                        items(filteredGroups, key = { it.id }) { group ->
                            val isJoined = group.id in joinedGroupIds
                            GroupDirectoryCard(
                                group = group,
                                isJoined = isJoined,
                                onOpenGroup = { onSelectGroup(group.id) },
                                onToggleMembership = { onToggleMembership(group) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupDirectoryCard(
    group: CommunityGroup,
    isJoined: Boolean,
    onOpenGroup: () -> Unit,
    onToggleMembership: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = remember(group.category) { PostCategory.fromRaw(group.category) }
    val memberLabel = if (group.membersCount == 1) {
        stringResource(R.string.member_count_singular, group.membersCount)
    } else {
        stringResource(R.string.member_count_plural, group.membersCount)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenGroup)
            .testTag("group_card_${group.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = stringResource(category.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = memberLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isJoined) {
                    OutlinedButton(
                        onClick = onToggleMembership,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("join_group_button_${group.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_joined))
                    }
                } else {
                    Button(
                        onClick = onToggleMembership,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("join_group_button_${group.id}")
                    ) {
                        Text(stringResource(R.string.action_join))
                    }
                }
            }

            Text(
                text = group.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GroupDetailView(
    group: CommunityGroup,
    isJoined: Boolean,
    postsState: UiState<List<SocialPost>>,
    currentUserId: String,
    userReactions: Map<String, ReactionType>,
    bookmarkedPostIds: Set<String>,
    onBack: () -> Unit,
    onToggleMembership: () -> Unit,
    onOpenGroupComposer: () -> Unit,
    onOpenGroupMembers: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onReactToPost: (SocialPost, ReactionType) -> Unit,
    onOpenComments: (SocialPost) -> Unit,
    onToggleBookmark: (SocialPost) -> Unit,
    onDeletePost: (SocialPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val category = remember(group.category) { PostCategory.fromRaw(group.category) }
    val memberLabel = if (group.membersCount == 1) {
        stringResource(R.string.member_count_singular, group.membersCount)
    } else {
        stringResource(R.string.member_count_plural, group.membersCount)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                .height(72.dp)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("back_from_group_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back_to_groups),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = stringResource(category.labelRes).uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = group.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable(onClick = onOpenGroupMembers)
                                        .testTag("group_members_pill_${group.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PeopleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = memberLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                Spacer(Modifier.weight(1f))

                                if (isJoined) {
                                    OutlinedButton(
                                        onClick = onToggleMembership,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_joined))
                                    }
                                } else {
                                    Button(
                                        onClick = onToggleMembership,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(stringResource(R.string.action_join_group))
                                    }
                                }
                            }

                            Button(
                                onClick = onOpenGroupComposer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("post_in_group_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EditNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.group_share_post_in, group.name))
                            }
                        }
                    }
                }
            }

            when (postsState) {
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
                                text = postsState.resolvedMessage(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val groupPosts = postsState.data.filter { it.groupId == group.id }
                    if (groupPosts.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.group_empty_posts_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.group_empty_posts_body, group.name),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(groupPosts, key = { it.id }) { post ->
                            SocialPostCard(
                                post = post,
                                isOwnPost = post.authorId == currentUserId,
                                userReaction = userReactions[post.id],
                                isBookmarked = post.id in bookmarkedPostIds,
                                onAuthorClick = { onOpenAuthorProfile(post.authorId) },
                                onGroupClick = null,
                                onReact = { reaction -> onReactToPost(post, reaction) },
                                onCommentClick = { onOpenComments(post) },
                                onBookmarkClick = { onToggleBookmark(post) },
                                onShareClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${post.authorName} (${group.name}): ${post.caption}")
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            shareIntent,
                                            context.getString(R.string.share_post_chooser_title)
                                        )
                                    )
                                },
                                onDeleteClick = { onDeletePost(post) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyGroupsCard(
    showJoinedOnly: Boolean,
    hasQuery: Boolean,
    onCreateGroup: () -> Unit,
    onShowAll: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.circlehub_social_empty_1795967588931),
                contentDescription = stringResource(R.string.cd_groups_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = when {
                    hasQuery -> stringResource(R.string.groups_empty_search_title)
                    showJoinedOnly -> stringResource(R.string.groups_empty_joined_title)
                    else -> stringResource(R.string.groups_empty_default_title)
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = when {
                    hasQuery -> stringResource(R.string.groups_empty_search_body)
                    showJoinedOnly -> stringResource(R.string.groups_empty_joined_body)
                    else -> stringResource(R.string.groups_empty_default_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showJoinedOnly) {
                OutlinedButton(onClick = onShowAll) {
                    Text(stringResource(R.string.action_browse_all_groups))
                }
            } else {
                Button(onClick = onCreateGroup) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_create_group))
                }
            }
        }
    }
}
