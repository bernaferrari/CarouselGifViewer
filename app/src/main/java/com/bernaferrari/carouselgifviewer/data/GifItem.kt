package com.bernaferrari.carouselgifviewer.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class GifItem(
    val gifId: String,
    val title: String
) : Parcelable

data class GifState(
    val fullList: List<GifItem> = emptyList(),
    val filteredList: List<GifItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val selectedGifId: String? = null,
    val searchQuery: String = ""
)
