package com.bernaferrari.carouselgifviewer.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernaferrari.carouselgifviewer.data.GifItem
import com.bernaferrari.carouselgifviewer.data.GifRepository
import com.bernaferrari.carouselgifviewer.data.GifState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val gifRepository: GifRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(GifState())
    val uiState: StateFlow<GifState> = _uiState.asStateFlow()
    
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    private val _selectedItemIndex = MutableStateFlow(0)
    val selectedItemIndex: StateFlow<Int> = _selectedItemIndex.asStateFlow()
    
    private val _showSearch = MutableStateFlow(false)
    val showSearch: StateFlow<Boolean> = _showSearch.asStateFlow()
    
    init {
        loadGifItems()
        observeSearchQuery()
    }
    
    private fun loadGifItems() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                gifRepository.getGifItems().collect { items ->
                    _uiState.value = _uiState.value.copy(
                        fullList = items,
                        filteredList = items,
                        isLoading = false,
                        hasError = false
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasError = true
                )
            }
        }
    }
    
    private fun observeSearchQuery() {
        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            _searchQuery
                .debounce(300)
                .distinctUntilChanged()
                .collect { query ->
                    searchGifs(query)
                }
        }
    }
    
    private fun searchGifs(query: String) {
        viewModelScope.launch {
            try {
                gifRepository.searchGifItems(query).collect { filteredItems ->
                    _uiState.value = _uiState.value.copy(
                        filteredList = filteredItems,
                        searchQuery = query
                    )
                    // Reset to first item when search changes
                    if (filteredItems.isNotEmpty()) {
                        _selectedItemIndex.value = 0
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(hasError = true)
            }
        }
    }
    
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }
    
    fun selectItem(index: Int) {
        val maxIndex = _uiState.value.filteredList.size - 1
        _selectedItemIndex.value = index.coerceIn(0, maxIndex)
    }
    
    fun nextItem() {
        val currentIndex = _selectedItemIndex.value
        val maxIndex = _uiState.value.filteredList.size - 1
        if (currentIndex < maxIndex) {
            _selectedItemIndex.value = currentIndex + 1
        }
    }
    
    fun previousItem() {
        val currentIndex = _selectedItemIndex.value
        if (currentIndex > 0) {
            _selectedItemIndex.value = currentIndex - 1
        }
    }
    
    fun toggleSearch() {
        _showSearch.value = !_showSearch.value
    }
    
    fun hideSearch() {
        _showSearch.value = false
    }
    
    fun shareGif(gifItem: GifItem): String {
        return "https://gfycat.com/${gifItem.gifId}"
    }
    
    fun getGifUrl(gifId: String): String {
        // ALWAYS return your example GIF - this overrides everything
        return "https://media4.giphy.com/media/v1.Y2lkPTc5MGI3NjExY2dzMW9jMjF6OWJnazBreHZiamNpM2RxdzFucnZyYTFrYnBmYzNtdyZlcD12MV9pbnRlcm5hbF9naWZfYnlfaWQmY3Q9Zw/sdsuC0s96kM1wQQdQr/giphy.gif"
    }
    
    fun retry() {
        loadGifItems()
    }
}
