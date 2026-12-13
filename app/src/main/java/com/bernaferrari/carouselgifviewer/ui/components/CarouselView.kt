package com.bernaferrari.carouselgifviewer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.bernaferrari.carouselgifviewer.data.GifItem
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlin.math.min
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CarouselView(
    items: List<GifItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    onNextItem: () -> Unit,
    onPreviousItem: () -> Unit,
    getImageUrl: (String) -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val screenWidth = configuration.screenWidthDp.dp

    // Maximize video size - use most of the screen width
    val videoSize = screenWidth * 0.92f

    val pagerState = rememberPagerState(
        initialPage = selectedIndex.coerceIn(0, items.size - 1),
        pageCount = { items.size }
    )

    val playerPool = remember { VideoPlayerPool.getInstance(context) }

    var isScrolling by remember { mutableStateOf(false) }
    val currentPage = pagerState.currentPage

    // Breathing animation for subtle effects (only for video cards, not position indicator)
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_animation")
    val breathingOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_animation"
    )

    // Sync with external selection changes
    LaunchedEffect(selectedIndex) {
        if (selectedIndex != currentPage && selectedIndex < items.size) {
            pagerState.animateScrollToPage(
                selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    // Handle page changes with haptic feedback
    LaunchedEffect(currentPage) {
        if (currentPage != selectedIndex) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onItemSelected(currentPage)
        }
    }

    // Handle video playback
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .collect { scrolling ->
                isScrolling = scrolling
                if (scrolling) {
                    playerPool.pauseAll()
                } else {
                    delay(200)
                    if (currentPage < items.size) {
                        playerPool.playVideo(items[currentPage].gifId)
                    }
                }
            }
    }

    // Preload videos around current position
    LaunchedEffect(currentPage, items) {
        if (items.isNotEmpty()) {
            val gifIds = items.map { it.gifId }
            playerPool.preloadAround(currentPage, gifIds)
        }
    }

    // Main container with maximized video space
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Main video pager (centered and maximized)
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp), // Minimal horizontal padding
            beyondViewportPageCount = 3, // Increased to ensure pages are rendered while dragging
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        ) { page ->
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val isCurrent = page == currentPage
            val absOffset = pageOffset.absoluteValue
            
            // More visible adjacent pages during drag
            val scale by animateFloatAsState(
                targetValue = lerp(0.85f, 1f, 1f - absOffset.coerceIn(0f, 1f)), // Less scaling difference
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh // Faster response
                ),
                label = "page_scale"
            )
            
            val alpha by animateFloatAsState(
                targetValue = lerp(0.6f, 1f, 1f - absOffset.coerceIn(0f, 1f)), // More visible adjacent pages
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh // Faster response
                ),
                label = "page_alpha"
            )
            
            val blur by animateFloatAsState(
                targetValue = if (absOffset < 0.2f) 0f else 4f, // Less blur, trigger later
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh // Faster response
                ),
                label = "page_blur"
            )
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(scale)
                    .alpha(alpha)
                    .blur(blur.dp)
                    .graphicsLayer {
                        // Reduced parallax effect for smoother transition
                        translationY = pageOffset * 20f
                        
                        // Breathing effect for current video
                        if (isCurrent) {
                            val breathingScale = 1f + (sin(breathingOffset * Math.PI.toFloat()) * 0.008f)
                            scaleX *= breathingScale
                            scaleY *= breathingScale
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                MaximizedSquareVideoCard(
                    gifItem = items[page],
                    isCenter = isCurrent,
                    isScrolling = isScrolling,
                    videoSize = videoSize
                )
            }
        }
        
        // Compact navigation buttons on the right side (minimal space usage)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Previous button
            AnimatedVisibility(
                visible = currentPage > 0,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeOut()
            ) {
                CompactNavigationButton(
                    icon = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Previous video",
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPreviousItem()
                    }
                )
            }
            
            // Next button
            AnimatedVisibility(
                visible = currentPage < items.size - 1,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeOut()
            ) {
                CompactNavigationButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Next video",
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNextItem()
                    }
                )
            }
        }
        
        // Bottom overlay with static position indicator
        CompactBottomOverlay(
            currentItem = if (currentPage < items.size) items[currentPage] else null,
            currentPage = currentPage,
            totalPages = items.size,
            isScrolling = isScrolling,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun CompactNavigationButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(48.dp), // Smaller size
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shadowElevation = 6.dp,
        tonalElevation = 3.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun MaximizedSquareVideoCard(
    gifItem: GifItem,
    isCenter: Boolean,
    isScrolling: Boolean,
    videoSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val cardElevation by animateFloatAsState(
        targetValue = if (isCenter) 24f else 8f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_elevation"
    )
    
    val cornerRadius by animateFloatAsState(
        targetValue = if (isCenter) 28f else 20f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "corner_radius"
    )
    
    Card(
        modifier = modifier
            .size(videoSize), // Perfect square, maximized
        elevation = CardDefaults.cardElevation(
            defaultElevation = cardElevation.dp
        ),
        shape = RoundedCornerShape(cornerRadius.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Simple direct GIF loading - your example GIF should definitely show
            AsyncImage(
                model = "https://media4.giphy.com/media/v1.Y2lkPTc5MGI3NjExY2dzMW9jMjF6OWJnazBreHZiamNpM2RxdzFucnZyYTFrYnBmYzNtdyZlcD12MV9pbnRlcm5hbF9naWZfYnlfaWQmY3Q9Zw/sdsuC0s96kM1wQQdQr/giphy.gif",
                contentDescription = "Dancing cat GIF",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { error ->
                    println("🔥 ERROR loading GIF: ${error.result.throwable?.message}")
                    println("🔥 ERROR URL: https://media4.giphy.com/media/v1.Y2lkPTc5MGI3NjExY2dzMW9jMjF6OWJnazBreHZiamNpM2RxdzFucnZyYTFrYnBmYzNtdyZlcD12MV9pbnRlcm5hbF9naWZfYnlfaWQmY3Q9Zw/sdsuC0s96kM1wQQdQr/giphy.gif")
                },
                onSuccess = { success ->
                    println("✅ SUCCESS: GIF loaded! Size: ${success.result.image}")
                }
            )
            
            // Debug overlay to see if the card is there
            if (isCenter) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Red.copy(alpha = 0.1f)) // Very faint red overlay to debug
                )
            }
        }
    }
}

@Composable
private fun CompactBottomOverlay(
    currentItem: GifItem?,
    currentPage: Int,
    totalPages: Int,
    isScrolling: Boolean,
    modifier: Modifier = Modifier
) {
    val overlayAlpha by animateFloatAsState(
        targetValue = if (isScrolling) 0.7f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "overlay_alpha"
    )
    
    val overlayScale by animateFloatAsState(
        targetValue = if (isScrolling) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "overlay_scale"
    )
    
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.2f),
                        Color.Black.copy(alpha = 0.7f)
                    )
                )
            )
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .navigationBarsPadding()
            .scale(overlayScale)
            .alpha(overlayAlpha)
    ) {
        if (currentItem != null) {
            Text(
                text = currentItem.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Swipe up or down to browse",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
                
                // Static position indicator (no breathing animation)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "${currentPage + 1} of $totalPages",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

