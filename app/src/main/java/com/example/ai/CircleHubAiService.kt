package com.example.ai

import androidx.annotation.StringRes
import com.example.R
import com.example.model.PostCategory
import com.example.model.SocialPost
import com.example.util.AppLocaleManager
import com.example.util.PhotoMediaHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import org.json.JSONObject

enum class PostTone(
    val label: String,
    val instruction: String,
    @StringRes val labelRes: Int
) {
    FRIENDLY("Friendly", "warm, conversational, and friendly", R.string.tone_friendly),
    PLAYFUL("Playful", "lighthearted, witty, and upbeat", R.string.tone_playful),
    ANNOUNCEMENT("Announcement", "clear, crisp, and informative", R.string.tone_announcement)
}

data class PostDraftSuggestion(
    val caption: String,
    val category: PostCategory
)

class CircleHubAiService {

    private val generalModel by lazy {
        Firebase.ai.generativeModel(MODEL_NAME)
    }

    private val postDraftSchema = Schema.obj(
        properties = mapOf(
            "caption" to Schema.string(
                description = "Engaging social media post caption ready to share, max 400 characters, no hashtags spam."
            ),
            "category" to Schema.enumeration(
                values = PostCategory.entries.map { it.name },
                description = "Best matching Dalony category for this post."
            )
        )
    )

    private val postDraftModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = postDraftSchema
            }
        )
    }

    private val repliesSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(description = "Short natural comment reply under 120 characters."),
                description = "Exactly 3 distinct conversational comment suggestions."
            )
        )
    )

    private val repliesModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = repliesSchema
            }
        )
    }

    fun streamFeedSummary(scopeLabel: String, posts: List<SocialPost>): Flow<String> {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val digestInput = posts.take(15).joinToString("\n") { post ->
            val groupTag = if (post.groupName.isNotBlank()) " [Group: ${post.groupName}]" else ""
            val locTag = if (post.locationTag.isNotBlank()) " (${post.locationTag})" else ""
            val text = post.caption.ifBlank { "[Shared a photo]" }.take(220)
            "- ${post.authorName}$groupTag$locTag: $text (${post.likesCount} reactions, ${post.commentsCount} comments)"
        }

        val prompt = """
            You are writing a friendly, concise catch-up digest for Dalony ($scopeLabel).
            Write your entire response in $targetLanguage.
            Summarize the latest community activity below in 3 to 4 short bullet points using plain language.
            Highlight interesting conversations, active groups, and notable moments. Do not invent facts outside the posts.

            Recent posts:
            $digestInput
        """.trimIndent()

        return generalModel.generateContentStream(prompt).mapNotNull { chunk ->
            chunk.text?.takeIf { it.isNotEmpty() }
        }
    }

    suspend fun draftPost(
        existingText: String,
        photoBase64: String,
        groupName: String?,
        tone: PostTone
    ): PostDraftSuggestion {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val bitmap = PhotoMediaHelper.decodeBase64ToBitmap(photoBase64)
        val contextHint = if (!groupName.isNullOrBlank()) "Posting inside group \"$groupName\"." else "Posting to the main Dalony feed."
        val instruction = buildString {
            appendLine("Help a Dalony user write a social post in a ${tone.instruction} tone.")
            appendLine("Write the caption in $targetLanguage.")
            appendLine(contextHint)
            if (existingText.isNotBlank()) {
                appendLine("Refine or expand their draft notes: \"${existingText.trim()}\"")
            } else if (bitmap != null) {
                appendLine("Describe and write a natural social caption based on the attached photo.")
            } else {
                appendLine("Write an engaging conversation starter or community check-in post.")
            }
            append("Pick the most appropriate category from: ${PostCategory.entries.joinToString { it.name }}.")
        }

        val response = if (bitmap != null) {
            try {
                postDraftModel.generateContent(
                    content {
                        image(bitmap)
                        text(instruction)
                    }
                )
            } finally {
                bitmap.recycle()
            }
        } else {
            postDraftModel.generateContent(instruction)
        }

        val rawJson = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
        val json = JSONObject(rawJson)
        val caption = json.getString("caption").trim().take(1500)
        val category = PostCategory.fromRaw(json.optString("category"))
        if (caption.isBlank()) throw IllegalStateException("Gemini returned an empty caption.")
        return PostDraftSuggestion(caption = caption, category = category)
    }

    suspend fun draftStoryLine(existingText: String, photoBase64: String): String {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val bitmap = PhotoMediaHelper.decodeBase64ToBitmap(photoBase64)
        val instruction = buildString {
            append("Write a single punchy, natural social Story caption in $targetLanguage (under 90 characters, no hashtags). ")
            if (existingText.isNotBlank()) {
                append("Polish this idea: \"${existingText.trim()}\"")
            } else if (bitmap != null) {
                append("Match the mood and subject of the attached photo.")
            } else {
                append("Make it a warm everyday check-in.")
            }
        }
        val response = if (bitmap != null) {
            try {
                generalModel.generateContent(
                    content {
                        image(bitmap)
                        text(instruction)
                    }
                )
            } finally {
                bitmap.recycle()
            }
        } else {
            generalModel.generateContent(instruction)
        }
        return response.text?.trim()?.removeSurrounding("\"")?.take(240)
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini returned an empty story line.")
    }

    suspend fun suggestReplies(post: SocialPost): List<String> {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val contextText = buildString {
            append("Author: ${post.authorName}")
            if (post.groupName.isNotBlank()) append(" in group ${post.groupName}")
            appendLine()
            append("Post: ${post.caption.ifBlank { "[Photo post]" }}")
        }
        val prompt = """
            Suggest 3 short, friendly, natural comment replies in $targetLanguage that a friend could leave on this Dalony post.
            Keep each reply under 100 characters, conversational, and varied.

            $contextText
        """.trimIndent()

        val response = repliesModel.generateContent(prompt)
        val rawJson = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
        val json = JSONObject(rawJson)
        val array = json.getJSONArray("replies")
        return (0 until array.length())
            .map { array.getString(it).trim() }
            .filter { it.isNotBlank() }
            .take(3)
    }

    suspend fun draftGroupDescription(groupName: String, category: PostCategory): String {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val prompt = """
            Write a welcoming 1-to-2 sentence community group description in $targetLanguage (under 220 characters) for a Dalony group named "$groupName" in the "${category.label}" category.
            Keep it friendly, clear, and inviting. Do not use hashtags.
        """.trimIndent()
        val response = generalModel.generateContent(prompt)
        return response.text?.trim()?.removeSurrounding("\"")?.take(280)
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini returned an empty description.")
    }

    suspend fun draftProfileBio(
        displayName: String,
        location: String,
        interests: List<String>,
        existingBio: String
    ): String {
        val targetLanguage = AppLocaleManager.activeAiLanguageName()
        val interestLabels = interests
            .map { PostCategory.fromRaw(it).label }
            .distinct()
            .joinToString(", ")
        val prompt = buildString {
            appendLine("Write a warm, authentic 1-to-2 sentence social profile bio in $targetLanguage for a Dalony member (under 210 characters, no hashtags).")
            appendLine("Name: ${displayName.ifBlank { "Community Member" }}")
            if (location.isNotBlank()) appendLine("Location: $location")
            if (interestLabels.isNotBlank()) appendLine("Interests: $interestLabels")
            if (existingBio.isNotBlank()) appendLine("Current bio to polish: \"$existingBio\"")
        }
        val response = generalModel.generateContent(prompt)
        return response.text?.trim()?.removeSurrounding("\"")?.take(240)
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini returned an empty bio.")
    }

    private companion object {
        const val MODEL_NAME = "gemini-3.8-flash"
    }
}
