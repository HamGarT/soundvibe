package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.component.SongRow
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song

/**
 * "Recently played" on Home: the section's rows, three to a page, swiped between with a dot
 * per page beneath.
 *
 * The rows are the same [SongRow]s the section always drew — the carousel only stages them
 * three at a time, so the list the dozen would have made does not sprawl down the page. A
 * page always holds its full three-slot height even when it is the short final one, so the
 * dots never jump as a track is played and the list re-sorts. One dot per page, the lit dot
 * the page currently shown; [currentSongId] and [isNowPlaying] mark the playing row exactly
 * the one-list layout did.
 */
private const val RowsPerPage = 3

/** One [SongRow]'s slot: the 46dp artwork plus its 22dp of vertical padding. */
private val RowHeight = 68.dp

/** The height every page keeps, whatever row count it holds. */
private val PageHeight = RowHeight * RowsPerPage + 1.dp * (RowsPerPage - 1)

@Composable
fun RecentlyPlayedCarousel(
    songs: List<Song>,
    currentSongId: String?,
    isNowPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = (songs.size + RowsPerPage - 1) / RowsPerPage
    val pagerState = rememberPagerState(initialPage = 0) { pages }
    val activeDot = SoundvibeColors.Accent
    val idleDot = SoundvibeColors.TextSecondary.copy(alpha = 0.4f)

    Column(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(PageHeight),
        ) { page ->
            val from = page * RowsPerPage
            Column(modifier = Modifier.fillMaxWidth()) {
                for (index in from until minOf(from + RowsPerPage, songs.size)) {
                    val song = songs[index]
                    SongRow(
                        song = song,
                        isPlaying = song.id == currentSongId && isNowPlaying,
                        onClick = { onSongClick(song) },
                        // The last row drops its rule so the section does not end on a line
                        // with nothing under it — carried across page boundaries the same way.
                        showDivider = index < songs.lastIndex,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            for (page in 0 until pages) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (page == pagerState.currentPage) activeDot else idleDot),
                )
            }
        }
    }
}