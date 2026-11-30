package com.trailpieces.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.trailpieces.app.R

@Composable
fun WelcomeScreen(
    onBegin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pine = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val splashAspect = remember {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.splash_welcome, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width > 0 && height > 0) width.toFloat() / height else 0.52f
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pine),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            TrailPhoto(
                resId = R.drawable.splash_welcome,
                contentDescription = "A forest railway at night, with a train's headlights ahead.",
                alignment = Alignment.BottomCenter,
                contentScale = ContentScale.FillWidth,
                fadeMillis = 520,
                modifier = Modifier.fillMaxSize(),
            )
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val imageHeight = maxWidth / splashAspect
                val visibleHeight = min(imageHeight, maxHeight)
                val fadeHeight = min(imageHeight * 0.2f, visibleHeight / 2)
                val imageTop = (maxHeight - imageHeight).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = imageTop)
                        .fillMaxWidth()
                        .height(fadeHeight)
                        .background(
                            Brush.verticalGradient(
                                0f to pine,
                                0.45f to pine.copy(alpha = 0.55f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(fadeHeight)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to pine.copy(alpha = 0.55f),
                                1f to pine,
                            ),
                        ),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            Text(
                text = "Trail Pieces",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Discover the world, piece by piece.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
            TrailPillButton(
                text = "Begin exploring",
                onClick = onBegin,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
    }
}
