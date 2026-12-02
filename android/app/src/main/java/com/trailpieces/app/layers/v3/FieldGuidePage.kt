@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.trailpieces.app.layers.v3

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.roundToInt

internal val GuideMove = tween<Rect>(640, easing = FastOutSlowInEasing)

internal val GuideBounds = BoundsTransform { _, _ -> GuideMove }

internal const val HeroKey = "guide-hero"
internal const val TitleKey = "guide-title"
internal const val PlaceKey = "guide-place"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SharedTransitionScope.FieldGuidePage(
    image: ImageBitmap,
    aspect: Float,
    guide: FieldGuide,
    visibility: AnimatedVisibilityScope,
    onClose: () -> Unit,
    onLeave: () -> Unit,
    onContinue: () -> Unit,
    onOpenPhoto: () -> Unit,
    details: List<PhotoDetail> = emptyList(),
    photographerName: String? = null,
    onOpenPhotographer: () -> Unit = {},
    onOpenDetail: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect.coerceAtLeast(0.2f))
                    .sharedElement(
                        rememberSharedContentState(HeroKey),
                        visibility,
                        boundsTransform = GuideBounds,
                    )
                    .clickable(onClick = onOpenPhoto),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawImage(
                        image,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 22.dp)) {
                Text(
                    text = "BEHIND THE PHOTOGRAPH",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                    modifier = Modifier.padding(top = 22.dp),
                )
                Text(
                    text = guide.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .sharedBounds(
                            rememberSharedContentState(TitleKey),
                            visibility,
                            boundsTransform = GuideBounds,
                            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                        ),
                )
                if (guide.location.isNotBlank()) {
                    Row(
                        Modifier
                            .padding(top = 8.dp)
                            .sharedBounds(
                                rememberSharedContentState(PlaceKey),
                                visibility,
                                boundsTransform = GuideBounds,
                                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlacePin(colors.secondary)
                        Text(
                            text = guide.location,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                guide.paragraphs.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onBackground.copy(alpha = 0.92f),
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                if (details.isNotEmpty()) {
                    LookCloserSection(
                        image = image,
                        details = details,
                        onOpenDetail = onOpenDetail,
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
                if (!photographerName.isNullOrBlank()) {
                    PhotographerEntry(
                        name = photographerName,
                        onClick = onOpenPhotographer,
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
                if (guide.total > 0 && guide.trailTitle.isNotBlank()) {
                    TrailProgress(
                        title = guide.trailTitle,
                        discovered = guide.discovered,
                        total = guide.total,
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
                if (guide.nextTitle != null) {
                    NextDiscovery(
                        title = guide.nextTitle,
                        cover = guide.nextCover,
                        onClick = onContinue,
                        modifier = Modifier.padding(top = 22.dp),
                    )
                }
                Spacer(Modifier.height(148.dp))
            }
        }
        Box(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 8.dp, top = 6.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.38f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = colors.onBackground,
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.background)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (guide.nextTitle != null) {
                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                ) {
                    Text("Continue the journey", style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(
                text = "Back to trail",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clickable(onClick = onLeave)
                    .padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun LookCloserSection(
    image: ImageBitmap,
    details: List<PhotoDetail>,
    onOpenDetail: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Text(
            text = "Look closer",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onBackground,
        )
        details.forEachIndexed { index, detail ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenDetail(index) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailThumb(image, detail)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                    )
                    Text(
                        text = "Explore this detail",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailThumb(image: ImageBitmap, detail: PhotoDetail) {
    Canvas(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val zoom = detail.zoom.coerceAtLeast(1.4f)
        val srcW = (image.width / zoom).roundToInt().coerceIn(1, image.width)
        val srcH = (image.height / zoom).roundToInt().coerceIn(1, image.height)
        val left = (detail.anchorX * image.width - srcW / 2f).roundToInt()
            .coerceIn(0, (image.width - srcW).coerceAtLeast(0))
        val top = (detail.anchorY * image.height - srcH / 2f).roundToInt()
            .coerceIn(0, (image.height - srcH).coerceAtLeast(0))
        drawImage(
            image,
            srcOffset = IntOffset(left, top),
            srcSize = IntSize(srcW, srcH),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
    }
}

@Composable
private fun PhotographerEntry(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "BEHIND THE LENS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun TrailProgress(title: String, discovered: Int, total: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val fraction = if (total == 0) 0f else discovered.toFloat() / total.toFloat()
    Column(modifier.fillMaxWidth()) {
        Text(
            text = "${title.uppercase()}  ·  $discovered OF $total DISCOVERED",
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondary,
        )
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.surface),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(3.dp)
                    .background(colors.secondary),
            )
        }
    }
}

@Composable
private fun NextDiscovery(title: String, cover: Any?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cover != null) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(cover).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface),
            )
        } else {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface),
            )
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(
                text = "UP NEXT",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun PlacePin(color: Color) {
    Canvas(Modifier.size(14.dp)) {
        val radius = size.minDimension * 0.22f
        val center = Offset(size.width / 2f, size.height * 0.38f)
        drawCircle(color, radius = radius, center = center)
        drawCircle(color, radius = radius * 0.4f, center = center, style = Stroke(width = 1.2.dp.toPx()))
        drawLine(
            color,
            start = Offset(center.x, center.y + radius),
            end = Offset(center.x, size.height * 0.92f),
            strokeWidth = 1.4.dp.toPx(),
        )
    }
}
