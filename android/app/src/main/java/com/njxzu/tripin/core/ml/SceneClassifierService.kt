package com.njxzu.tripin.core.ml

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await

/**
 * Classifies a photo into the app's scene categories (beach / nature / cultural / outdoor).
 *
 * The iOS SceneClassifier is a Create ML model built on Apple's proprietary
 * VisionFeaturePrint extractor, which can't run on Android. This uses ML Kit's
 * on-device image labeler instead and maps its labels onto the same categories
 * (the iOS model's labels were beach / nature / urban, with urban → cultural).
 */
object SceneClassifierService {
    private val labeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.4f).build())
    }

    suspend fun classify(bitmap: Bitmap): String {
        val labels = labeler.process(InputImage.fromBitmap(bitmap, 0)).await()
        return mapLabels(labels.map { it.text to it.confidence })
    }

    private val beach = listOf(
        "beach", "sea", "ocean", "sand", "surfing", "swimwear", "coast", "lagoon", "wave", "pier", "shore",
        "swimming", "sunbathing", "boat", "watercraft", "island", "reef",
    )
    private val nature = listOf(
        "nature", "mountain", "forest", "tree", "plant", "flower", "lake", "river", "waterfall", "jungle",
        "grass", "field", "hill", "cliff", "canyon", "rock", "garden", "leaf", "park", "sky", "cloud",
        "snow", "glacier", "volcano", "desert", "landscape", "vegetation", "moss", "farm", "animal", "bird",
    )
    private val urban = listOf(
        "building", "skyscraper", "city", "tower", "temple", "church", "mosque", "monument", "statue",
        "castle", "palace", "museum", "architecture", "bridge", "street", "road", "car", "bus", "shrine",
        "ruins", "column", "dome", "fountain", "stadium", "market", "shop", "restaurant", "sculpture", "art",
    )

    /** Sums label confidence per category; the strongest wins (else "outdoor"). */
    fun mapLabels(labels: List<Pair<String, Float>>): String {
        val scores = mutableMapOf("beach" to 0f, "nature" to 0f, "cultural" to 0f)
        for ((text, confidence) in labels) {
            val t = text.lowercase()
            when {
                beach.any { t.contains(it) } -> scores["beach"] = scores.getValue("beach") + confidence
                urban.any { t.contains(it) } -> scores["cultural"] = scores.getValue("cultural") + confidence
                nature.any { t.contains(it) } -> scores["nature"] = scores.getValue("nature") + confidence
            }
        }
        val best = scores.maxBy { it.value }
        return if (best.value > 0f) best.key else "outdoor"
    }
}
