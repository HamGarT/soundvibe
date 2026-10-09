package com.hamgar.soundvibe.feature.onlinemusic.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.SectionHeader
import com.hamgar.soundvibe.feature.onlinemusic.OnlinePageMargin

/**
 * A horizontal shelf of cards under a heading, the shape an artist page is built from.
 *
 * [content] is a [LazyListScope], so the caller decides the items while the shelf owns the
 * heading, the gutter and the spacing — every shelf then lines up with the page's song list.
 * [onSeeAll] adds the heading's action when the shelf advertised a fuller list; a shelf whose
 * header carried no door draws the plain label instead of a dead tap.
 */
@Composable
internal fun ArtistShelfRow(
    title: String,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        SectionHeader(
            title = title,
            actionLabel = if (onSeeAll != null) "See all" else null,
            onActionClick = onSeeAll,
            modifier = Modifier.padding(horizontal = OnlinePageMargin),
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            contentPadding = PaddingValues(horizontal = OnlinePageMargin),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}
