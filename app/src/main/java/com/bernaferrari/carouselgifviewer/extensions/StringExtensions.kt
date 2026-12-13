package com.bernaferrari.carouselgifviewer.extensions

import java.text.Normalizer
import java.util.Locale

fun String.normalizeString() =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .lowercase(Locale.getDefault())
        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")