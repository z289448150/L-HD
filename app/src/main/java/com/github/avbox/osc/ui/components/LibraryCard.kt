package com.github.avbox.osc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.avbox.osc.bean.Movie

@Composable
internal fun LibraryCard(video: Movie.Video, layout: Int, modifier: Modifier, click: () -> Unit,
                         hold: () -> Unit, rank: Int = 0, percent: Int? = null) {
    val prefs = LocalCardPresentation.current
    val portrait = layout in listOf(0,7,14)
    val inside = layout in listOf(1,2,8,10,11,12)
    val colors = MaterialTheme.colorScheme
    val title = video.name.orEmpty().takeIf { prefs.title && it.isNotBlank() }
    val year = video.year.takeIf { prefs.year && it > 0 }?.toString()
    val note = ratingBadgeText(video.note)
    val shape = RoundedCornerShape(if (portrait || layout == 10) 12.dp else 17.dp)
    PressableCard(onClick = click, onLongClick = hold, modifier = modifier, shape = shape) {
        Column(Modifier.fillMaxWidth().background(if (layout == 6) colors.surfaceContainerHigh else Color.Transparent)) {
            val image = if (layout == 10) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                .aspectRatio(when { portrait -> 2f/3f; layout == 11 -> 2.25f; else -> 16f/9f })
            Box(image.then(Modifier.background(colors.surfaceVariant, shape)).clip(shape)) {
                CardArtwork(video)
                if ((inside && (title != null || year != null)) || layout == 7) {
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        .24f to Color.Transparent, 1f to Color.Black.copy(alpha=.88f))))
                }
                if (layout == 7) Text(rank.toString().padStart(2,'0'), Modifier.align(Alignment.BottomStart).padding(8.dp),
                    color=Color.White,fontSize=34.sp,lineHeight=36.sp,fontWeight=FontWeight.Black)
                if (note != null && layout != 10) Text(note,
                    Modifier.align(Alignment.TopEnd).padding(7.dp).widthIn(max=105.dp)
                        .background(Color.Black.copy(alpha=.72f),RoundedCornerShape(8.dp)).padding(horizontal=7.dp,vertical=2.dp),
                    color=if (isRatingNote(video.note)) Color(0xFFFFDC91) else Color.White,
                    style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                if (inside) Column(Modifier.align(Alignment.BottomStart).padding(if (layout==10) 7.dp else 12.dp)) {
                    if (year != null) Text(year,color=Color.White.copy(alpha=.82f),style=MaterialTheme.typography.labelSmall,maxLines=1)
                    if (title != null) Text(title,color=Color.White,fontWeight=FontWeight.Bold,
                        style=when(layout) {
                            10 -> MaterialTheme.typography.labelLarge
                            11,2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        },maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if (percent != null && percent > 0) Box(Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth().height(4.dp).background(Color.White.copy(alpha=.28f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(percent.coerceAtMost(100)/100f).background(Color(0xFF66E7CB)))
                }
            }
            if (!inside) Column(Modifier.padding(horizontal=if(layout==6) 12.dp else 3.dp,
                vertical=if(layout==6) 10.dp else 5.dp)) {
                if (title != null) Text(title,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,
                    maxLines=1,overflow=TextOverflow.Ellipsis,color=colors.onSurface)
                if (year != null) Text(year,style=MaterialTheme.typography.labelMedium,color=colors.onSurfaceVariant)
                if (layout==6) video.des?.takeIf { it.isNotBlank() }?.let {
                    Text(it.replace(Regex("<[^>]*>"),"").trim(),Modifier.padding(top=4.dp),
                        color=colors.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}
