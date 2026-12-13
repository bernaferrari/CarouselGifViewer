package com.bernaferrari.carouselgifviewer.di

import com.bernaferrari.carouselgifviewer.data.GifRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideGifRepository(): GifRepository = GifRepository()
}
