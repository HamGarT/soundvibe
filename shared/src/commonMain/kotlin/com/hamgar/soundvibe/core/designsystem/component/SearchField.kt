package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The search field a screen shows *while its header glyph is toggled on* — never a permanent
 * fixture. Songs established the pattern and Crates follows it: a field standing on a page that
 * is not being searched costs a row of the shelf it is meant to help you read.
 *
 * Takes focus as it appears: the glyph that opened it was already a tap, so the keyboard should
 * be up by the time the field has finished arriving.
 *
 * Filters as you type. There is no submit — the list *is* the result, and a library on the
 * device is small enough to re-filter on every keystroke without anything to debounce — so the
 * IME's "search" action only puts the keyboard away.
 *
 * CLEAR empties the term but leaves the field open, which is what someone starting a second
 * search wants. Closing it is the header glyph's job, and closing should also clear — see the
 * callers' `onSearchClose`.
 *
 * Padding is the caller's: this is the same field on every screen, but each page owns its own
 * margins.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.06f))
            .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.14f), shape)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(size = 18.dp, color = SoundvibeColors.TextMuted)

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoundvibeColors.TextMuted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = SoundvibeColors.TextPrimary,
                ),
                cursorBrush = SolidColor(SoundvibeColors.Accent),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                // Already filtering, so the action only dismisses the keyboard — there is
                // nothing left for it to submit.
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }

        if (query.isNotEmpty()) {
            Text(
                text = "CLEAR",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                ),
                color = SoundvibeColors.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}
