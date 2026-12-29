package com.shahaabapps.watchdog.feature.find

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.IconEmpty

private const val MAX_FOUND = 9

/**
 * "Find anything": type a word, or pick from what is often looked for, and go
 * straight to the page. Things about a child open for [childName], the child the
 * Menu was opened for.
 */
@Composable
internal fun FindScreen(childName: String, onBack: () -> Unit, onOpen: (FindTarget) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val items = remember(childName) { findItems(childName) }
    val found = remember(query, items) { hunt(query, items).take(MAX_FOUND) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).imePadding()) {
        GuardianHeader(title = str(R.string.find_anything), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "field") { FindField(query) { query = it } }
            when {
                query.isBlank() -> {
                    item(key = "often-title") { Heading(str(R.string.find_often)) }
                    item(key = "often") { FoundCard(items.filter { it.often }, onOpen) }
                }
                found.isEmpty() -> item(key = "none") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        IconEmpty(OkIcons.Stars, str(R.string.find_nothing), str(R.string.find_try_one_word))
                        OkSoftButton(str(R.string.find_open_the_guide), onClick = { onOpen(FindTarget.Page("guide")) })
                    }
                }
                else -> item(key = "found") { FoundCard(found, onOpen) }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = OkType.label,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = Spacing.xs).semantics { heading() },
    )
}

@Composable
private fun FindField(value: String, onChange: (String) -> Unit) {
    val label = str(R.string.find_anything)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp),
    ) {
        Icon(OkIcons.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(start = 12.dp)) {
            if (value.isEmpty()) {
                Text(str(R.string.find_what_do_you_want), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = OkType.body.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Start),
                cursorBrush = SolidColor(AppTheme.colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}

@Composable
private fun FoundCard(items: List<FindItem>, onOpen: (FindTarget) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.colors.card)) {
        items.forEachIndexed { i, item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpen(item.target) }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(AppTheme.colors.accent.copy(alpha = 0.12f)),
                ) {
                    Icon(item.icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(item.title, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                    Text(item.detail, style = OkType.small, color = AppTheme.colors.secondaryLabel)
                }
                Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
            }
            if (i != items.lastIndex) {
                Box(Modifier.padding(start = 70.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator.copy(alpha = 0.6f)))
            }
        }
    }
}
