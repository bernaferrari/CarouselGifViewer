package com.bernaferrari.carouselgifviewer.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GifRepository @Inject constructor() {
    
    private val gifItems = listOf(
        GifItem("DeliriousBitterIcelandicsheepdog", "Amém"),
        GifItem("AntiquewhiteGentleAnaconda", "Blessed"),
        GifItem("BlackandwhiteUnlinedConey", "Cheers"),
        GifItem("AcceptableKeyAmericanalligator", "Divine"),
        GifItem("ElasticOpulentAiredaleterrier", "Eternal"),
        GifItem("FaithfulQuarterlyAiredale", "Faith"),
        GifItem("GrotesqueDismalBarnacle", "Grace"),
        GifItem("HandyTotalBats", "Hallelujah"),
        GifItem("ImpoliteBlondAnteater", "Inspiration"),
        GifItem("JoyfulAmazingAnteater", "Joy"),
        GifItem("KeyInfamousAntlion", "Kindness"),
        GifItem("LimitedClassicAmberpenshell", "Love"),
        GifItem("MammothLegitimateHackee", "Miracle"),
        GifItem("NaturalBoldAmbushbug", "Noble"),
        GifItem("OptimalThinAnura", "Optimism"),
        GifItem("PlainSpectacularArmyworm", "Peace"),
        GifItem("QuickPracticalArmadillo", "Quiet"),
        GifItem("RegalSandyAmphibian", "Radiance"),
        GifItem("SimpleGlitteringAvocet", "Spirit"),
        GifItem("TightFirmArctichare", "Truth"),
        GifItem("UncommonGrizzledBeetle", "Unity"),
        GifItem("VariableBrokenBonobo", "Victory"),
        GifItem("WelcomeRemorsefulChameleon", "Wisdom"),
        GifItem("ExcellentCommonCobra", "Excellence"),
        GifItem("YouthfulYellowDeer", "Youth"),
        GifItem("ZealousZigzagElephant", "Zeal")
    )
    
    fun getGifItems(): Flow<List<GifItem>> = flowOf(gifItems)
    
    fun searchGifItems(query: String): Flow<List<GifItem>> {
        return if (query.isBlank()) {
            flowOf(gifItems)
        } else {
            flowOf(gifItems.filter { item ->
                item.title.contains(query, ignoreCase = true) ||
                item.gifId.contains(query, ignoreCase = true)
            })
        }
    }
    
    fun getGifById(gifId: String): GifItem? {
        return gifItems.find { it.gifId == gifId }
    }
}
