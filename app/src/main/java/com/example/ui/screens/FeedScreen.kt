package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FeedFilter
import com.example.model.PostCategory
import com.example.model.PublicProfile
import com.example.model.ReactionType
import com.example.model.SocialPost
import com.example.model.SocialStory
import com.example.model.StoryStyle
import com.example.model.UiState
import com.example.model.resolvedMessage
import com.example.util.PhotoMediaHelper
import com.example.viewmodel.FeedViewModel

@Composable
fun FeedScreen(
    feedViewModel: FeedViewModel,
    currentUserProfile: PublicProfile?,
    currentUserId: String,
    postsState: UiState<List<SocialPost>>,
    storiesState: UiState<List<SocialStory>>,
    feedFilter: FeedFilter,
    selectedCategory: PostCategory?,
    followingIds: Set<String>,
    userReactions: Map<String, ReactionType>,
    bookmarkedPostIds: Set<String>,
    onFeedFilterChange: (FeedFilter) -> Unit,
    onCategorySelected: (PostCategory?) -> Unit,
    onOpenComposer: () -> Unit,
    onOpenStoryComposer: () -> Unit,
    onOpenStoryViewer: (SocialStory) -> Unit,
    onOpenAiBrief: () -> Unit,
    onOpenGroupsTab: () -> Unit,
    onOpenGroupDetail: (String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onReactToPost: (SocialPost, ReactionType) -> Unit,
    onOpenComments: (SocialPost) -> Unit,
    onToggleBookmark: (SocialPost) -> Unit,
    onDeletePost: (SocialPost) -> Unit,
    onExploreFriends: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
                StoriesRow(
                    currentUserName = currentUserProfile?.displayName ?: stringResource(R.string.label_you),
                    stories = (storiesState as? UiState.Success)?.data.orEmpty(),
                    onAddStoryClick = onOpenStoryComposer,
                    onStoryClick = onOpenStoryViewer
                )
            }

            item {
                StatusComposer(
                    feedViewModel = feedViewModel,
                    onOpenFullComposer = onOpenComposer,
                    onOpenStoryComposer = onOpenStoryComposer,
                    onOpenGroups = onOpenGroupsTab
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_filter_row")
                ) {
                    FeedFilter.entries.forEachIndexed { index, filter ->
                        SegmentedButton(
                            selected = feedFilter == filter,
                            onClick = { onFeedFilterChange(filter) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = FeedFilter.entries.size
                            ),
                            modifier = Modifier.testTag("feed_filter_${filter.name.lowercase()}")
                        ) {
                            Text(stringResource(filter.labelRes))
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        modifier = Modifier.testTag("topic_chip_all")
                    )
                    PostCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { onCategorySelected(category) },
                            label = { Text(stringResource(category.labelRes)) },
                            modifier = Modifier.testTag("topic_chip_${category.name.lowercase()}")
                        )
                    }
                }
            }

            when (postsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = postsState.resolvedMessage(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val filteredPosts = postsState.data.filter { post ->
                        val matchesFollow = when (feedFilter) {
                            FeedFilter.ALL_FEED -> true
                            FeedFilter.FRIENDS -> post.authorId == currentUserId || post.authorId in followingIds
                        }
                        val matchesCategory = selectedCategory == null ||
                            PostCategory.fromRaw(post.topicTag) == selectedCategory
                        matchesFollow && matchesCategory
                    }

                    if (filteredPosts.isNotEmpty()) {
                        item(key = "gemini_brief_banner") {
                            FeedAiBriefBanner(
                                postCount = filteredPosts.size,
                                onCatchUpClick = onOpenAiBrief
                            )
                        }
                    }

                    if (filteredPosts.isEmpty()) {
                        item {
                            EmptyFeedCard(
                                feedFilter = feedFilter,
                                hasCategoryFilter = selectedCategory != null,
                                onOpenComposer = onOpenComposer,
                                onExploreFriends = onExploreFriends,
                                onClearCategory = { onCategorySelected(null) }
                            )
                        }
                    } else {
                        items(filteredPosts, key = { it.id }) { post ->
                            SocialPostCard(
                                post = post,
                                isOwnPost = post.authorId == currentUserId,
                                userReaction = userReactions[post.id],
                                isBookmarked = post.id in bookmarkedPostIds,
                                onAuthorClick = { onOpenAuthorProfile(post.authorId) },
                                onGroupClick = onOpenGroupDetail,
                                onReact = { reaction -> onReactToPost(post, reaction) },
                                onCommentClick = { onOpenComments(post) },
                                onBookmarkClick = { onToggleBookmark(post) },
                                onShareClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_SUBJECT,
                                            context.getString(R.string.share_post_subject, post.authorName)
                                        )
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            buildString {
                                                appendLine("${post.authorName} (${post.authorHandle})")
                                                if (post.groupName.isNotBlank()) {
                                                    appendLine(context.getString(R.string.share_post_group_line, post.groupName))
                                                }
                                                if (post.locationTag.isNotBlank()) {
                                                    appendLine(context.getString(R.string.share_post_location_line, post.locationTag))
                                                }
                                                if (post.caption.isNotBlank()) {
                                                    appendLine()
                                                    append(post.caption)
                                                }
                                            }
                                        )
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
private fun StoriesRow(
    currentUserName: String,
    stories: List<SocialStory>,
    onAddStoryClick: () -> Unit,
    onStoryClick: (SocialStory) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stories_row_card")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.stories_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (stories.isEmpty()) {
                        stringResource(R.string.stories_empty_hint)
                    } else {
                        stringResource(R.string.stories_active_count, stories.size)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "add_story_card") {
                    AddStoryTile(
                        displayName = currentUserName,
                        onClick = onAddStoryClick
                    )
                }

                items(stories, key = { it.id }) { story ->
                    StoryTile(
                        story = story,
                        onClick = { onStoryClick(story) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddStoryTile(
    displayName: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("add_story_tile"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(86.dp, 108.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.cd_create_story),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.add_story_label),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            text = displayName.substringBefore(' '),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StoryTile(
    story: SocialStory,
    onClick: () -> Unit
) {
    val decodedPhoto = remember(story.photoBase64) {
        PhotoMediaHelper.decodeBase64ToImageBitmap(story.photoBase64)
    }
    val style = remember(story.backgroundStyle) { StoryStyle.fromRaw(story.backgroundStyle) }
    val bgBrush = storyStyleBrush(style)

    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("story_tile_${story.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(86.dp, 108.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                .background(bgBrush)
        ) {
            if (decodedPhoto != null) {
                Image(
                    bitmap = decodedPhoto,
                    contentDescription = stringResource(R.string.cd_story_by, story.authorName),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                )
            }
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
            ) {
                MemberAvatar(displayName = story.authorName, size = 28.dp)
            }
            if (story.caption.isNotBlank()) {
                Text(
                    text = story.caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }
        }
        Text(
            text = story.authorName.substringBefore(' '),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun storyStyleBrush(style: StoryStyle): Brush {
    return when (style) {
        StoryStyle.COBALT -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimaryContainer)
        )
        StoryStyle.EMERALD -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondaryContainer)
        )
        StoryStyle.SUNSET -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.error)
        )
        StoryStyle.SLATE -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.onBackground)
        )
    }
}

@Composable
private fun EmptyFeedCard(
    feedFilter: FeedFilter,
    hasCategoryFilter: Boolean,
    onOpenComposer: () -> Unit,
    onExploreFriends: () -> Unit,
    onClearCategory: () -> Unit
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
                contentDescription = stringResource(R.string.cd_feed_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = when {
                    hasCategoryFilter -> stringResource(R.string.empty_feed_category_title)
                    feedFilter == FeedFilter.FRIENDS -> stringResource(R.string.empty_feed_friends_title)
                    else -> stringResource(R.string.empty_feed_welcome_title)
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = when {
                    hasCategoryFilter -> stringResource(R.string.empty_feed_category_body)
                    feedFilter == FeedFilter.FRIENDS -> stringResource(R.string.empty_feed_friends_body)
                    else -> stringResource(R.string.empty_feed_welcome_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasCategoryFilter) {
                    TextButton(onClick = onClearCategory) {
                        Text(stringResource(R.string.action_show_all))
                    }
                } else if (feedFilter == FeedFilter.FRIENDS) {
                    Button(onClick = onExploreFriends) {
                        Icon(Icons.Outlined.PeopleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_find_friends))
                    }
                } else {
                    Button(onClick = onOpenComposer) {
                        Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_write_first_post))
                    }
                }
            }
        }
    }
}
