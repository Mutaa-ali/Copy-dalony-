package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.util.AppLocaleManager
import com.example.util.SupportedLanguage

@Composable
fun currentLanguageDisplayLabel(): String {
    val context = LocalContext.current
    val activeTag by AppLocaleManager.activeLanguageTag.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        AppLocaleManager.getSelectedLanguageTag(context)
    }
    val selected = remember(context, activeTag) { AppLocaleManager.getSelectedLanguage(context) }
    return if (selected.nativeName.isNotBlank()) {
        selected.nativeName
    } else {
        stringResource(selected.labelRes)
    }
}

@Composable
fun LanguagePickerChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentLabel = currentLanguageDisplayLabel()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(99.dp),
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("language_picker_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = stringResource(R.string.cd_change_language),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LanguagePickerDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activeTag by AppLocaleManager.activeLanguageTag.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        AppLocaleManager.getSelectedLanguageTag(context)
    }
    val selectedTag = remember(context, activeTag) { AppLocaleManager.getSelectedLanguageTag(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(text = stringResource(R.string.choose_language))
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .testTag("language_picker_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = AppLocaleManager.supportedLanguages,
                    key = { it.tag.ifBlank { "system" } }
                ) { language ->
                    val isSelected = language.tag.equals(selectedTag, ignoreCase = true)
                    LanguageOptionRow(
                        language = language,
                        isSelected = isSelected,
                        onClick = {
                            onDismiss()
                            AppLocaleManager.setAppLanguage(context, language.tag)
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun LanguageOptionRow(
    language: SupportedLanguage,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val localizedName = stringResource(language.labelRes)
    val primaryTitle = language.nativeName.ifBlank { localizedName }
    val secondarySubtitle = if (language.tag.isBlank()) {
        stringResource(R.string.language_system_default_subtitle)
    } else if (!localizedName.equals(primaryTitle, ignoreCase = true)) {
        localizedName
    } else {
        null
    }

    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("language_option_${language.tag.ifBlank { "system" }}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (secondarySubtitle != null) {
                    Text(
                        text = secondarySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (isSelected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
