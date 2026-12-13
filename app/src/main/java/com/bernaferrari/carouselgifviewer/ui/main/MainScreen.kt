package com.bernaferrari.carouselgifviewer.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ShareCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.bernaferrari.carouselgifviewer.ui.components.AboutDialog
import com.bernaferrari.carouselgifviewer.ui.components.CarouselView
import com.bernaferrari.carouselgifviewer.ui.components.SearchOverlay

@Composable
fun MainScreen(
    viewModel: MainViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedItemIndex by viewModel.selectedItemIndex.collectAsState()
    val showSearch by viewModel.showSearch.collectAsState()
    
    
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    var showAboutDialog by remember { mutableStateOf(false) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            uiState.filteredList.isNotEmpty() -> {
                CarouselView(
                    items = uiState.filteredList,
                    selectedIndex = selectedItemIndex,
                    onItemSelected = viewModel::selectItem,
                    onNextItem = viewModel::nextItem,
                    onPreviousItem = viewModel::previousItem,
                    getImageUrl = viewModel::getGifUrl,
                    modifier = Modifier.fillMaxSize()
                )
            }
            uiState.isLoading -> {
                LoadingScreen()
            }
            uiState.hasError -> {
                ErrorScreen(onRetry = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.retry()
                })
            }
            else -> {
                EmptyScreen()
            }
        }
        
        // Simple top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Title
            if (!showSearch) {
                Text(
                    text = "GIF Dictionary",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            
            // Actions
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { 
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        showAboutDialog = true 
                    }
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "About",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                IconButton(
                    onClick = { 
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleSearch() 
                    }
                ) {
                    Icon(
                        if (showSearch) Icons.Default.Clear else Icons.Default.Search,
                        contentDescription = if (showSearch) "Close search" else "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        
        // Search overlay
        AnimatedVisibility(
            visible = showSearch,
            enter = slideInVertically(
                animationSpec = spring(),
                initialOffsetY = { -it }
            ) + fadeIn(tween(300)),
            exit = slideOutVertically(
                animationSpec = spring(),
                targetOffsetY = { -it }
            ) + fadeOut(tween(200))
        ) {
            SearchOverlay(
                uiState = uiState,
                searchQuery = searchQuery,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onGifClick = { index ->
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.selectItem(index)
                    viewModel.hideSearch()
                },
                onShareClick = { gifItem ->
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ShareCompat.IntentBuilder(context)
                        .setType("text/plain")
                        .setText(viewModel.shareGif(gifItem))
                        .startChooser()
                },
                onBack = {
                    viewModel.hideSearch()
                }
            )
        }
    }
    
    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(48.dp)
            )
            
            Text(
                "Loading your GIFs...",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorScreen(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                "Connection needed",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            
            Text(
                "Please check your internet connection and try again",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmptyScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "No GIFs found",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium
            )
            
            Text(
                "Try adjusting your search",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
