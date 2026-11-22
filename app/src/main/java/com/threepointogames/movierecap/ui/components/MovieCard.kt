package com.threepointogames.movierecap.ui.components

import androidx.compose.ui.res.stringResource
import com.threepointogames.movierecap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.threepointogames.movierecap.util.DownloadManager
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.threepointogames.movierecap.model.Movie

enum class MovieCardSize {
    LANDSCAPE,  // 16:9 landscape (default)
    PORTRAIT    // Portrait size for Top Picks
}

/**
 * Shown in place of artwork whenever a thumbnail is missing OR fails to load.
 *
 * Coil renders nothing by default on error, which previously left a flat coloured
 * rectangle with the duration badge and download icon floating on top — visually
 * indistinguishable from a rendering bug. Every async image in the app routes its
 * `error` slot here so a failed load still reads as "a movie we couldn't draw".
 */
@Composable
fun ThumbnailFallback(
    title: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(1).uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun MovieCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: MovieCardSize = MovieCardSize.LANDSCAPE,
    onDownloadClick: ((Movie) -> Unit)? = null,
    /** Watched fraction 0..1; when set, a thin progress bar is drawn along the thumbnail's bottom. */
    progress: Float? = null
) {
    val cardWidth = when (size) {
        MovieCardSize.LANDSCAPE -> 280.dp
        MovieCardSize.PORTRAIT -> 140.dp  // Half the width
    }
    
    val aspectRatio = when (size) {
        MovieCardSize.LANDSCAPE -> 16f / 9f
        MovieCardSize.PORTRAIT -> 9f / 16f  // Portrait aspect ratio 9:16
    }
    
    Card(
        // Trailing padding used to live here, which worked for LazyRow but left grid
        // cells inset 12dp on the right only (16dp left gutter vs 28dp right). Spacing
        // is now owned by the parent list, where it belongs.
        modifier = modifier
            .width(cardWidth)
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent // Transparent to let image shine
        ),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column {
            // Thumbnail Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                com.threepointogames.movierecap.ui.theme.GomoPrimaryPink,
                                com.threepointogames.movierecap.ui.theme.Purple40
                            )
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                MoviePosterImage(
                    movie = movie,
                    preferFeatured = size == MovieCardSize.PORTRAIT,
                    modifier = Modifier.fillMaxSize()
                )
                
                // Duration Badge inside image
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = movie.duration,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                // Download icon overlay — only shown when caller provides onDownloadClick
                if (onDownloadClick != null) {
                    val isDownloaded = DownloadManager.isDownloaded(movie.id)
                    val progress = DownloadManager.downloadProgress[movie.id]
                    val isDownloading = progress != null

                    // Full-thumbnail downloading overlay
                    if (isDownloading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    progress = (progress ?: 0) / 100f,
                                    color = Color(0xFF4ADE80),
                                    trackColor = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    stringResource(R.string.downloading_ellipsis),
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Small icon button (bottom-left)
                    // Was a bare clickable Box: no Button role for TalkBack, and focusable
                    // even when downloaded/downloading, where the tap did nothing.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(
                                Color.Black.copy(alpha = 0.75f),
                                CircleShape
                            )
                            .size(28.dp)
                            .clickable(
                                enabled = !isDownloaded && !isDownloading,
                                role = androidx.compose.ui.semantics.Role.Button,
                                onClickLabel = stringResource(R.string.download_movie_cd, movie.title)
                            ) { onDownloadClick(movie) },
                        contentAlignment = Alignment.Center
                    ) {
                        val iconTint = when {
                            isDownloaded -> Color(0xFF4ADE80)
                            isDownloading -> Color.Gray
                            else -> Color.White
                        }
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(
                                id = com.threepointogames.movierecap.R.drawable.download_white
                            ),
                            // State-aware so TalkBack doesn't announce "Download" for a
                            // movie that is already downloaded.
                            contentDescription = when {
                                isDownloaded -> stringResource(R.string.downloaded)
                                isDownloading -> stringResource(R.string.downloading_percent_cd, progress ?: 0)
                                else -> stringResource(R.string.download)
                            },
                            modifier = Modifier.size(16.dp),
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(iconTint)
                        )
                    }
                }

                if (progress != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(com.threepointogames.movierecap.ui.theme.GomoPrimaryPink)
                        )
                    }
                }
            }

            // Metadata below image
            Column(
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (size == MovieCardSize.PORTRAIT) 14.sp else 16.sp
                    ),
                    color = Color.White,
                    maxLines = if (size == MovieCardSize.PORTRAIT) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = movie.year.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

/**
 * A movie's artwork, with the fallback chain every card needs: the locally cached thumbnail
 * when downloaded, otherwise [Movie.featuredThumbnail] if [preferFeatured], otherwise
 * [Movie.thumbnail] — and when that load fails, one retry with [Movie.thumbnail] before
 * settling on the letter tile.
 *
 * featuredThumbnail holds scraped IMDb/Amazon poster URLs, and Amazon rotates them; roughly
 * a tenth of ours now 404. Checking presence rather than validity let a dead poster win over
 * a perfectly good Firebase thumbnail, so the retry is what keeps those cards from going blank.
 * Shared by MovieCard and the Top 10 row so the fallback lives in one place.
 */
@Composable
fun MoviePosterImage(
    movie: Movie,
    preferFeatured: Boolean,
    modifier: Modifier = Modifier
) {
    val localThumb = DownloadManager.getLocalThumbnailUri(movie.id)
    val preferred: Any? = when {
        localThumb != null -> localThumb
        preferFeatured && !movie.featuredThumbnail.isNullOrEmpty() -> movie.featuredThumbnail
        else -> movie.thumbnail
    }

    var preferredFailed by remember(movie.id) { mutableStateOf(false) }
    val fallbackModel = movie.thumbnail?.takeIf { it.isNotEmpty() && it != preferred }
    val imageModel: Any? = if (preferredFailed) fallbackModel else preferred

    if (imageModel == null) {
        ThumbnailFallback(title = movie.title)
        return
    }

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(imageModel)
            .crossfade(true)
            .build(),
        contentDescription = movie.title,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shimmerEffect()
            )
        },
        error = {
            if (!preferredFailed && fallbackModel != null) {
                LaunchedEffect(movie.id) { preferredFailed = true }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shimmerEffect()
                )
            } else {
                ThumbnailFallback(title = movie.title)
            }
        }
    )
}
