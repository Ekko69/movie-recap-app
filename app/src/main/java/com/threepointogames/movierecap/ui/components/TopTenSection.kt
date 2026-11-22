package com.threepointogames.movierecap.ui.components

import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.threepointogames.movierecap.model.Movie

// Everything below is derived from PosterWidth, so the row can be resized by changing that one
// value: the numeral, the slot it shows in, and the "10" spacing all scale with it. At 118dp
// the posters were visibly smaller than the 140dp Top Picks cards on the same screen.
private val PosterWidth = 150.dp
private val PosterHeight = PosterWidth * 1.5f        // 2:3, the proportion of the scraped posters
// Visible digit height as a fraction of the poster. The row started at 0.9, Netflix's
// proportion; halved to 0.45 on request so the posters lead and the numerals support them.
private const val NumeralScale = 0.45f
private val NumeralHeight = PosterHeight * NumeralScale
// A Roboto Black digit renders at ~0.72 of its font size (measured on device across the
// full glyph height). Keeping NumeralHeight under PosterHeight keeps the digit's top inside
// the row, clear of the title above it.
private const val DigitToFontRatio = 0.72f
// The slots and stroke follow the numeral, not the poster: how much of a digit shows left of
// the poster depends on how wide the digit is. Tied to the poster, halving the numerals would
// have left them adrift in slots sized for digits twice as big.
private val SingleDigitSlot = NumeralHeight * 0.363f // how far the numeral shows left of the poster
// "10" needs far more room than one digit: Roboto's tabular "1" has a wide side-bearing, so
// the "0" starts well past the single-digit slot. Too narrow and the "0" sits wholly behind
// the poster and #10 reads as "1". This slot, with the tighter spacing below, shows the "1"
// and about half the "0".
private val DoubleDigitSlot = NumeralHeight * 1.007f
// Digit spacing in em so it scales with the numeral rather than staying fixed in sp.
private val SingleDigitSpacing = (-0.027).em
private val DoubleDigitSpacing = (-0.081).em
private val PosterShape = RoundedCornerShape(8.dp)

/**
 * Netflix-style Top 10 row: a large outlined numeral behind each portrait poster.
 *
 * The movies and title come from [com.threepointogames.movierecap.util.WeeklyTopTen]; this
 * composable only draws them. [recentlyAddedIds] marks posters that get the badge.
 */
@Composable
fun TopTenSection(
    title: String,
    movies: List<Movie>,
    recentlyAddedIds: Set<String>,
    onMovieClick: (Movie) -> Unit
) {
    if (movies.isEmpty()) return

    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Text(
            text = title,
            // Country names vary in length, so this title often runs to two lines — and greedy
            // wrapping left "Week" orphaned on the second. Heading line-breaking balances the
            // two lines instead.
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineBreak = LineBreak.Heading
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(movies, key = { _, movie -> movie.id }) { index, movie ->
                TopTenItem(
                    rank = index + 1,
                    movie = movie,
                    isRecentlyAdded = movie.id in recentlyAddedIds,
                    onClick = { onMovieClick(movie) }
                )
            }
        }
    }
}

@Composable
private fun TopTenItem(
    rank: Int,
    movie: Movie,
    isRecentlyAdded: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val slot = if (rank >= 10) DoubleDigitSlot else SingleDigitSlot

    // Sized in dp rather than sp: the numeral is artwork, not reading text, and at a large
    // system font scale an sp numeral would swell past the poster and into its neighbour.
    val numeralFontSize = with(density) { (NumeralHeight / DigitToFontRatio).toSp() }
    val strokeWidth = with(density) { (NumeralHeight * 0.0148f).toPx() }  // stays in proportion to the digit

    val itemDescription = if (isRecentlyAdded) {
        stringResource(R.string.top_ten_item_recent_cd, rank, movie.title)
    } else {
        stringResource(R.string.top_ten_item_cd, rank, movie.title)
    }
    Column(
        modifier = Modifier
            .width(slot + PosterWidth)
            // The whole item — numeral, poster and title — is one tap target. clickable comes
            // before clearAndSetSemantics so its click action survives; the clear then replaces
            // what the children would have announced ("1", the poster's own title, the badge,
            // the title again) with one label.
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = itemDescription
                role = Role.Button
                onClick { onClick(); true }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PosterHeight)
        ) {
            // Outline only, so the dark background shows through the strokes; the poster, drawn
            // after it, hides the numeral's right side.
            Text(
                text = rank.toString(),
                style = TextStyle(
                    color = Color.White,
                    fontSize = numeralFontSize,
                    fontWeight = FontWeight.Black,
                    letterSpacing = if (rank >= 10) DoubleDigitSpacing else SingleDigitSpacing,
                    drawStyle = Stroke(width = strokeWidth),
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                // The text box is taller than the item (line height exceeds the digit height), so
                // aligning the box let the Box clamp it and the digits spilled 24dp below the
                // poster into the next section. Measure at natural size and place the baseline —
                // where a digit's bottom sits — exactly on the poster's bottom edge instead.
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints())
                    val baseline = placeable[LastBaseline]
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(x = (-4).dp.roundToPx(), y = constraints.maxHeight - baseline)
                    }
                }
            )

            // Same frame as every other card in the app: a 1dp pink-to-purple gradient border.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .width(PosterWidth)
                    .height(PosterHeight)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                                com.threepointogames.movierecap.ui.theme.Purple40
                            )
                        ),
                        shape = PosterShape
                    )
                    .clip(PosterShape)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                MoviePosterImage(
                    movie = movie,
                    preferFeatured = true,
                    modifier = Modifier.fillMaxSize()
                )

                if (isRecentlyAdded) {
                    Text(
                        text = stringResource(R.string.badge_recently_added),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Title under the poster only, not under the numeral — matching the portrait cards.
        Text(
            text = movie.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.End)
                .width(PosterWidth)
                .padding(top = 8.dp)
        )
    }
}
