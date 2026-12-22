package com.github.avbox.osc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.avbox.osc.ui.page.CardMetadataViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.bean.Movie
import kotlin.math.abs

@Composable
internal fun ReferenceCardCarousel(videos: List<Movie.Video>, sideInfo: Boolean, onClick: (Movie.Video) -> Unit, onLongClick: (Movie.Video) -> Unit, onActiveVideo: (Movie.Video) -> Unit, edgePadding: Dp) {
    if (videos.isEmpty()) return
    val pager = rememberPagerState(pageCount = { videos.size })
    LaunchedEffect(pager.settledPage, videos) { videos.getOrNull(pager.settledPage)?.let(onActiveVideo) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = (maxWidth - edgePadding * 2).coerceAtLeast(1.dp)
        val cardWidth = if (sideInfo) minOf(available, 260.dp * LocalCardPresentation.current.scale)
        else ((available - 22.dp) * LocalCardPresentation.current.scale).coerceIn(minOf(180.dp, available), available)
        HorizontalPager(pager, pageSize = PageSize.Fixed(cardWidth), flingBehavior = PagerDefaults.flingBehavior(pager, pagerSnapDistance = PagerSnapDistance.atMost(1)), contentPadding = PaddingValues(horizontal = edgePadding), pageSpacing = if (sideInfo) 10.dp else 14.dp, beyondViewportPageCount = 0) { page ->
            val video = videos.getOrNull(page) ?: return@HorizontalPager
            val transform = Modifier.graphicsLayer {
                val distance = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                scaleX = 1f - .025f * distance
                scaleY = 1f - .025f * distance
            }
            if (sideInfo) {
                val metadata: CardMetadataViewModel = viewModel(key = "side-info:${video.sourceKey}:${video.id}:${video.name}:${video.year}")
                val detail by metadata.detail.collectAsState()
                val preview = LocalCardPreviewMode.current
                LaunchedEffect(video.name, video.year, video.en, pager.settledPage == page, preview) {
                    if (!preview && pager.settledPage == page) metadata.ensure(video.name, video.year, video.en, video.des.isNullOrBlank())
                }
                val synopsis = (video.des?.takeIf { it.isNotBlank() } ?: detail?.overview).orEmpty()
                    .replace(Regex("<[^>]*>"), "").trim()
                val year = video.year.takeIf { it > 0 }?.toString() ?: detail?.releaseDate?.take(4).orEmpty()
                PressableCard(onClick = { onClick(video) }, onLongClick = { onLongClick(video) }, modifier = transform.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.width(52.dp * LocalCardPresentation.current.scale).aspectRatio(2f/3f).clip(RoundedCornerShape(10.dp))) {
                            CardArtwork(video)
                        }
                        Column(Modifier.weight(1f).padding(end = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            val prefs = LocalCardPresentation.current
                            if (prefs.title || prefs.year && year.isNotBlank()) Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (prefs.title) Text(video.name.orEmpty(), Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (prefs.year && year.isNotBlank()) Text(year, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            synopsis.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            } else {
                LibraryCard(video, 2, transform.fillMaxWidth(), { onClick(video) }, { onLongClick(video) })
            }
        }
        }
        if (!sideInfo && videos.size > 1) Row(Modifier.align(Alignment.CenterHorizontally).semantics { stateDescription = "${pager.currentPage + 1}/${videos.size}" }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            val first = (pager.currentPage - 3).coerceIn(0, (videos.size - 7).coerceAtLeast(0))
            for (index in first until minOf(first + 7, videos.size)) {
                val selected = index == pager.currentPage
                Box(Modifier.width(if (selected) 16.dp else 5.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (selected) .65f else .15f)))
            }
        }
    }
}
