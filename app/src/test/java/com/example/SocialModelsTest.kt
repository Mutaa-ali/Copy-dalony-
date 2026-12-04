package com.example

import com.example.model.NotificationType
import com.example.model.PostCategory
import com.example.model.ReactionType
import com.example.model.SocialFormatters
import com.example.model.StoryStyle
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class SocialModelsTest {

    @Test
    fun normalizeHandle_cleansCharactersAndPrefixesAtSign() {
        assertEquals("@alice.vance", SocialFormatters.normalizeHandle("  @@Alice.Vance!! "))
        assertEquals("@member", SocialFormatters.normalizeHandle("   ", "member"))
        assertEquals("@mtkalmtka45", SocialFormatters.normalizeHandle("mtkalmtka45"))
    }

    @Test
    fun avatarInitials_extractsTwoLettersGracefully() {
        assertEquals("AV", SocialFormatters.avatarInitials("Alice Vance"))
        assertEquals("AL", SocialFormatters.avatarInitials("Alice"))
        assertEquals("CH", SocialFormatters.avatarInitials("   "))
    }

    @Test
    fun enumParsing_fallsBackSafelyOnUnknownValues() {
        assertEquals(PostCategory.FOOD, PostCategory.fromRaw("food"))
        assertEquals(PostCategory.GENERAL, PostCategory.fromRaw("UNKNOWN_TOPIC"))
        assertEquals(ReactionType.CELEBRATE, ReactionType.fromRaw("celebrate"))
        assertEquals(ReactionType.LIKE, ReactionType.fromRaw("UNKNOWN_REACTION"))
        assertEquals(StoryStyle.EMERALD, StoryStyle.fromRaw("emerald"))
        assertEquals(StoryStyle.COBALT, StoryStyle.fromRaw(null))
        assertEquals(NotificationType.COMMENT, NotificationType.fromRaw("COMMENT"))
        assertEquals(NotificationType.LIKE, NotificationType.fromRaw(null))
    }

    @Test
    fun formatRelativeTime_formatsBucketsAccurately() {
        val now = 1_700_000_000_000L
        assertEquals("Just now", SocialFormatters.formatRelativeTime(null, now))
        assertEquals("Just now", SocialFormatters.formatRelativeTime(Timestamp(Date(now - 30_000L)), now))
        assertEquals("5m", SocialFormatters.formatRelativeTime(Timestamp(Date(now - 300_000L)), now))
        assertEquals("3h", SocialFormatters.formatRelativeTime(Timestamp(Date(now - 10_800_000L)), now))
        assertEquals("2d", SocialFormatters.formatRelativeTime(Timestamp(Date(now - 172_800_000L)), now))
    }
}
