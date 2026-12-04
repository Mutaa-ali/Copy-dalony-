package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.SocialFirestoreRepository
import com.example.model.CommunityGroup
import com.example.model.FeedFilter
import com.example.model.NotificationType
import com.example.model.SocialPost
import com.example.model.SocialStory
import com.example.model.UiState
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.SocialViewModel
import com.example.viewmodel.UserProfileViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class SocialTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Feed(R.string.tab_feed, Icons.Filled.DynamicFeed, Icons.Outlined.DynamicFeed),
    Groups(R.string.tab_groups, Icons.Filled.Groups, Icons.Outlined.Groups),
    Friends(R.string.tab_friends, Icons.Filled.People, Icons.Outlined.PeopleOutline),
    Profile(R.string.tab_profile, Icons.Filled.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircleHubShell(
    currentUser: FirebaseUser,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uid = currentUser.uid
    val viewModel: SocialViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SocialViewModel(
                    repository = SocialFirestoreRepository(db),
                    currentUser = currentUser
                )
            }
        }
    )

    val aiViewModel: AiAssistantViewModel = viewModel()
    val userProfileViewModel: UserProfileViewModel = viewModel(
        key = "user_profile_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                UserProfileViewModel(
                    repository = SocialFirestoreRepository(db),
                    currentUser = currentUser
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentTab by rememberSaveable { mutableStateOf(SocialTab.Feed) }
    var inspectedUserId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }

    var showComposerSheet by remember { mutableStateOf(false) }
    var composerInitialGroup by remember { mutableStateOf<CommunityGroup?>(null) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var activeStoryViewer by remember { mutableStateOf<SocialStory?>(null) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showAiBriefSheet by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var activeCommentsPostId by remember { mutableStateOf<String?>(null) }
    var connectionsSheetMode by remember { mutableStateOf<String?>(null) }

    val currentUserProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val joinedGroupIds by viewModel.joinedGroupIds.collectAsStateWithLifecycle()
    val feedFilter by viewModel.feedFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val peopleSearchQuery by viewModel.peopleSearchQuery.collectAsStateWithLifecycle()
    val groupSearchQuery by viewModel.groupSearchQuery.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val followingEdges by viewModel.followingEdges.collectAsStateWithLifecycle()
    val userReactions by viewModel.userReactions.collectAsStateWithLifecycle()
    val bookmarkedPostIds by viewModel.bookmarkedPostIds.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val inspectedFollowersState by viewModel.inspectedFollowersState.collectAsStateWithLifecycle()
    val groupMembersState by viewModel.groupMembersState.collectAsStateWithLifecycle()
    val isPublishingPost by viewModel.isPublishingPost.collectAsStateWithLifecycle()
    val isPublishingStory by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val isCreatingGroup by viewModel.isCreatingGroup.collectAsStateWithLifecycle()
    val isSendingComment by viewModel.isSendingComment.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val aiBriefState by aiViewModel.briefState.collectAsStateWithLifecycle()
    val aiPostDraftState by aiViewModel.postDraftState.collectAsStateWithLifecycle()
    val aiStoryState by aiViewModel.storyLineState.collectAsStateWithLifecycle()
    val aiRepliesState by aiViewModel.replySuggestionsState.collectAsStateWithLifecycle()
    val aiGroupDescState by aiViewModel.groupDescState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg.resolve(context))
            viewModel.clearActionMessage()
        }
    }

    BackHandler(enabled = inspectedUserId != null || currentTab != SocialTab.Feed) {
        when {
            inspectedUserId != null -> inspectedUserId = null
            currentTab == SocialTab.Groups && selectedGroupId != null -> selectedGroupId = null
            else -> currentTab = SocialTab.Feed
        }
    }

    val openProfile: (String) -> Unit = { targetUid ->
        if (targetUid == uid) {
            inspectedUserId = null
            currentTab = SocialTab.Profile
        } else {
            inspectedUserId = targetUid
        }
    }

    val openGroupDetail: (String) -> Unit = { groupId ->
        inspectedUserId = null
        selectedGroupId = groupId
        currentTab = SocialTab.Groups
    }

    val openComments: (SocialPost) -> Unit = { post ->
        activeCommentsPostId = post.id
        viewModel.openCommentsForPost(post.id)
    }

    val joinedGroups = remember(groupsState, joinedGroupIds) {
        (groupsState as? UiState.Success)?.data?.filter { it.id in joinedGroupIds }.orEmpty()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (inspectedUserId != null) {
                            IconButton(
                                onClick = { inspectedUserId = null },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("back_from_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                        }
                    },
                    title = {
                        if (inspectedUserId != null) {
                            val memberName = (profilesState as? UiState.Success)
                                ?.data?.firstOrNull { it.userId == inspectedUserId }
                                ?.displayName ?: stringResource(R.string.member_profile_title)
                            Text(
                                text = memberName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAiBriefSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gemini_brief_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_catch_up_gemini),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showActivitySheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge {
                                            Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("top_bar_language_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = stringResource(R.string.cd_change_language)
                            )
                        }
                        IconButton(
                            onClick = { showAccountDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = stringResource(R.string.cd_account_sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            floatingActionButton = {
                if (inspectedUserId == null && (currentTab == SocialTab.Feed || currentTab == SocialTab.Groups)) {
                    FloatingActionButton(
                        onClick = {
                            if (currentTab == SocialTab.Groups && selectedGroupId == null) {
                                showCreateGroupSheet = true
                            } else {
                                val currentGroup = selectedGroupId?.let { gid ->
                                    (groupsState as? UiState.Success)?.data?.firstOrNull { it.id == gid }
                                }
                                composerInitialGroup = if (currentTab == SocialTab.Groups) currentGroup else null
                                showComposerSheet = true
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("create_post_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = if (currentTab == SocialTab.Groups && selectedGroupId == null) {
                                stringResource(R.string.cd_create_group)
                            } else {
                                stringResource(R.string.cd_create_post)
                            }
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && inspectedUserId == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets(0)
                    ) {
                        SocialTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab != SocialTab.Groups) selectedGroupId = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && inspectedUserId == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        SocialTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab != SocialTab.Groups) selectedGroupId = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val targetUserId = inspectedUserId
                    if (targetUserId != null) {
                        val targetProfile = (profilesState as? UiState.Success)
                            ?.data?.firstOrNull { it.userId == targetUserId }
                        ProfileScreen(
                            profile = targetProfile,
                            isOwnProfile = false,
                            isFollowing = targetUserId in followingIds,
                            postsState = postsState,
                            userReactions = userReactions,
                            bookmarkedPostIds = bookmarkedPostIds,
                            currentUserId = uid,
                            onEditProfileClick = {},
                            onToggleFollow = {
                                if (targetProfile != null) viewModel.toggleFollow(targetProfile)
                            },
                            onOpenFollowers = {
                                viewModel.openFollowersForUser(targetUserId)
                                connectionsSheetMode = "followers:$targetUserId"
                            },
                            onOpenFollowing = null,
                            onOpenGroupDetail = openGroupDetail,
                            onOpenAuthorProfile = openProfile,
                            onReactToPost = viewModel::reactToPost,
                            onOpenComments = openComments,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onDeletePost = viewModel::deletePost
                        )
                    } else {
                        when (currentTab) {
                            SocialTab.Feed -> {
                                FeedScreen(
                                    feedViewModel = viewModel,
                                    currentUserProfile = currentUserProfile,
                                    currentUserId = uid,
                                    postsState = postsState,
                                    storiesState = storiesState,
                                    feedFilter = feedFilter,
                                    selectedCategory = selectedCategory,
                                    followingIds = followingIds,
                                    userReactions = userReactions,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    onFeedFilterChange = viewModel::setFeedFilter,
                                    onCategorySelected = viewModel::selectCategory,
                                    onOpenComposer = {
                                        composerInitialGroup = null
                                        showComposerSheet = true
                                    },
                                    onOpenStoryComposer = {
                                        aiViewModel.resetStoryLineState()
                                        showStoryComposer = true
                                    },
                                    onOpenStoryViewer = { story -> activeStoryViewer = story },
                                    onOpenAiBrief = { showAiBriefSheet = true },
                                    onOpenGroupsTab = { currentTab = SocialTab.Groups },
                                    onOpenGroupDetail = openGroupDetail,
                                    onOpenAuthorProfile = openProfile,
                                    onReactToPost = viewModel::reactToPost,
                                    onOpenComments = openComments,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onDeletePost = viewModel::deletePost,
                                    onExploreFriends = { currentTab = SocialTab.Friends }
                                )
                            }

                            SocialTab.Groups -> {
                                GroupsScreen(
                                    groupsState = groupsState,
                                    postsState = postsState,
                                    joinedGroupIds = joinedGroupIds,
                                    selectedGroupId = selectedGroupId,
                                    searchQuery = groupSearchQuery,
                                    currentUserId = uid,
                                    userReactions = userReactions,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    onSearchQueryChange = viewModel::updateGroupSearchQuery,
                                    onSelectGroup = { selectedGroupId = it },
                                    onToggleMembership = viewModel::toggleGroupMembership,
                                    onOpenCreateGroup = { showCreateGroupSheet = true },
                                    onOpenGroupComposer = { group ->
                                        composerInitialGroup = group
                                        showComposerSheet = true
                                    },
                                    onOpenGroupMembers = { group ->
                                        viewModel.openGroupMembers(group.id)
                                        connectionsSheetMode = "group:${group.id}:${group.name}"
                                    },
                                    onOpenAuthorProfile = openProfile,
                                    onReactToPost = viewModel::reactToPost,
                                    onOpenComments = openComments,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onDeletePost = viewModel::deletePost
                                )
                            }

                            SocialTab.Friends -> {
                                PeopleScreen(
                                    profilesState = profilesState,
                                    currentUserId = uid,
                                    followingIds = followingIds,
                                    searchQuery = peopleSearchQuery,
                                    onSearchQueryChange = viewModel::updatePeopleSearchQuery,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onOpenProfile = openProfile
                                )
                            }

                            SocialTab.Profile -> {
                                UserProfileScreen(
                                    viewModel = userProfileViewModel,
                                    onOpenGroupDetail = openGroupDetail,
                                    onOpenAuthorProfile = openProfile,
                                    onOpenComments = openComments,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposerSheet) {
        PostComposerSheet(
            isPublishing = isPublishingPost,
            defaultLocation = currentUserProfile?.location.orEmpty(),
            joinedGroups = joinedGroups,
            initialGroup = composerInitialGroup,
            aiDraftState = aiPostDraftState,
            onDraftWithAi = aiViewModel::draftPost,
            onDismiss = {
                aiViewModel.resetPostDraftState()
                showComposerSheet = false
                composerInitialGroup = null
            },
            onPublish = { caption, category, group, locationTag, photoBase64 ->
                viewModel.publishPost(
                    caption = caption,
                    category = category,
                    group = group,
                    locationTag = locationTag,
                    photoBase64 = photoBase64,
                    onPublished = {
                        aiViewModel.resetPostDraftState()
                        showComposerSheet = false
                        composerInitialGroup = null
                    }
                )
            }
        )
    }

    if (showStoryComposer) {
        StoryComposerSheet(
            isPublishing = isPublishingStory,
            aiStoryState = aiStoryState,
            onSuggestStoryLine = aiViewModel::draftStoryLine,
            onDismiss = {
                aiViewModel.resetStoryLineState()
                showStoryComposer = false
            },
            onPublish = { caption, photoBase64, style ->
                viewModel.publishStory(
                    caption = caption,
                    photoBase64 = photoBase64,
                    style = style,
                    onPublished = {
                        aiViewModel.resetStoryLineState()
                        showStoryComposer = false
                    }
                )
            }
        )
    }

    val viewingStory = activeStoryViewer
    if (viewingStory != null) {
        StoryViewerDialog(
            story = viewingStory,
            isOwnStory = viewingStory.authorId == uid,
            onDeleteStory = {
                viewModel.deleteStory(viewingStory) {
                    activeStoryViewer = null
                }
            },
            onAuthorClick = {
                activeStoryViewer = null
                openProfile(viewingStory.authorId)
            },
            onDismiss = { activeStoryViewer = null }
        )
    }

    if (showCreateGroupSheet) {
        CreateGroupSheet(
            isCreating = isCreatingGroup,
            aiGroupDescState = aiGroupDescState,
            onDraftDescription = aiViewModel::draftGroupDescription,
            onDismiss = {
                aiViewModel.resetGroupDescState()
                showCreateGroupSheet = false
            },
            onCreate = { name, description, category ->
                viewModel.createGroup(
                    name = name,
                    description = description,
                    category = category,
                    onCreated = { groupId ->
                        aiViewModel.resetGroupDescState()
                        showCreateGroupSheet = false
                        selectedGroupId = groupId
                        currentTab = SocialTab.Groups
                    }
                )
            }
        )
    }

    if (showAiBriefSheet) {
        val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
        val activeGroup = selectedGroupId?.let { gid ->
            (groupsState as? UiState.Success)?.data?.firstOrNull { it.id == gid }
        }
        val (scopeLabel, scopedPosts) = when {
            currentTab == SocialTab.Groups && activeGroup != null ->
                activeGroup.name to allPosts.filter { it.groupId == activeGroup.id }
            feedFilter == FeedFilter.FRIENDS ->
                stringResource(R.string.scope_friends_feed) to allPosts.filter { it.authorId == uid || it.authorId in followingIds }
            else ->
                stringResource(R.string.scope_community_feed) to allPosts
        }
        FeedBriefingSheet(
            scopeLabel = scopeLabel,
            briefState = aiBriefState,
            onGenerate = { aiViewModel.generateFeedSummary(scopeLabel, scopedPosts) },
            onDismiss = { showAiBriefSheet = false }
        )
    }

    if (showActivitySheet) {
        ActivitySheet(
            notificationsState = notificationsState,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onNotificationClick = { notification ->
                viewModel.markNotificationRead(notification)
                showActivitySheet = false
                when (NotificationType.fromRaw(notification.type)) {
                    NotificationType.FOLLOW -> openProfile(notification.actorId)
                    NotificationType.LIKE, NotificationType.COMMENT -> {
                        if (notification.postId.isNotBlank()) {
                            activeCommentsPostId = notification.postId
                            viewModel.openCommentsForPost(notification.postId)
                        } else {
                            openProfile(notification.actorId)
                        }
                    }
                }
            },
            onDismiss = { showActivitySheet = false }
        )
    }

    val activePost = activeCommentsPostId?.let { targetId ->
        (postsState as? UiState.Success)?.data?.firstOrNull { it.id == targetId }
    }
    if (activePost != null) {
        CommentsSheet(
            post = activePost,
            commentsState = activeCommentsState,
            currentUserId = uid,
            isSending = isSendingComment,
            replySuggestionsState = aiRepliesState,
            onSuggestReplies = { aiViewModel.suggestReplies(activePost) },
            onDismiss = {
                aiViewModel.resetReplySuggestions()
                activeCommentsPostId = null
                viewModel.openCommentsForPost(null)
            },
            onSendComment = { body, onCleared ->
                viewModel.addComment(activePost, body, onCleared)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteComment(activePost, commentId)
            },
            onAuthorClick = { authorId ->
                aiViewModel.resetReplySuggestions()
                activeCommentsPostId = null
                viewModel.openCommentsForPost(null)
                openProfile(authorId)
            }
        )
    }

    val mode = connectionsSheetMode
    if (mode != null) {
        val isFollowingList = mode == "following"
        val isGroupMembers = mode.startsWith("group:")
        val title = when {
            isFollowingList -> stringResource(R.string.connections_following)
            isGroupMembers -> stringResource(R.string.connections_group_members, mode.substringAfterLast(":"))
            else -> stringResource(R.string.connections_followers)
        }
        ConnectionsListSheet(
            title = title,
            followersState = if (!isFollowingList && !isGroupMembers) inspectedFollowersState else null,
            followingEdges = if (isFollowingList) followingEdges else null,
            groupMembersState = if (isGroupMembers) groupMembersState else null,
            onDismiss = {
                connectionsSheetMode = null
                viewModel.openFollowersForUser(null)
                viewModel.openGroupMembers(null)
            },
            onSelectUser = { selectedUid ->
                connectionsSheetMode = null
                viewModel.openFollowersForUser(null)
                viewModel.openGroupMembers(null)
                openProfile(selectedUid)
            }
        )
    }

    if (showAccountDialog) {
        val activeLanguageLabel = currentLanguageDisplayLabel()
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text(stringResource(R.string.account_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = currentUserProfile?.displayName
                            ?: currentUser.displayName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.default_member_name),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!currentUser.email.isNullOrBlank()) {
                        Text(
                            text = currentUser.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(R.string.account_dialog_sync_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.account_dialog_session_active_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.size(4.dp))
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            showLanguageDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("account_language_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${stringResource(R.string.language_label)}: $activeLanguageLabel")
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            signOutUser(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = onSignedOut
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_sign_out))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showAccountDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_done))
                }
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(onDismiss = { showLanguageDialog = false })
    }
}
