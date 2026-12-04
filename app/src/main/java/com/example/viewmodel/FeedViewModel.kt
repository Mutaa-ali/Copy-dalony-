package com.example.viewmodel

/**
 * Alias for [SocialViewModel] so feed-scoped components like StatusComposer and FeedScreen
 * integrate directly with the active Firestore-backed feed ViewModel without duplicating listeners.
 */
typealias FeedViewModel = SocialViewModel
