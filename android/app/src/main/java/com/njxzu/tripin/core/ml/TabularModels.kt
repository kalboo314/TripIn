package com.njxzu.tripin.core.ml

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.exp

// Pure-Kotlin evaluators for the two Create ML tabular models shipped with the iOS app.
// The CoreML specs are exported to JSON by android/tools/export_coreml_models.py and the
// math below mirrors CoreML's OneHotEncoder → FeatureVectorizer → TreeEnsemble/GLM pipeline.

private val modelJson = Json { ignoreUnknownKeys = true }

@Serializable
data class OneHotEncoderSpec(val input: String, val categories: List<String>)

@Serializable
data class VectorizerColumn(val column: String, val dims: Int)

/** One-hot encodes string columns (unknown values → all zeros) and concatenates columns in order. */
internal fun vectorize(
    encoders: List<OneHotEncoderSpec>,
    columns: List<VectorizerColumn>,
    inputs: Map<String, Any>,
): DoubleArray {
    val byName = encoders.associateBy { it.input }
    val out = ArrayList<Double>(columns.sumOf { it.dims })
    for (col in columns) {
        val encoder = byName[col.column]
        val value = inputs[col.column] ?: error("missing input ${col.column}")
        if (encoder != null) {
            encoder.categories.forEach { out += if (it == value) 1.0 else 0.0 }
        } else {
            out += (value as Number).toDouble()
        }
    }
    return out.toDoubleArray()
}

@Serializable
data class TreeNode(
    val id: Int,
    val b: String,                       // LTE, LT, GTE, GT, EQ, NEQ, LEAF
    val f: Int = 0,                      // branch feature index
    val t: Double = 0.0,                 // branch threshold
    val yes: Int = 0,
    val no: Int = 0,
    val v: List<List<Double>> = emptyList(),   // leaf: [classIndex, value] pairs
)

@Serializable
data class TreeEnsembleSpec(
    val encoders: List<OneHotEncoderSpec>,
    val vectorizer: List<VectorizerColumn>,
    val classes: List<String>,
    val base: List<Double>,
    val transform: String,
    val trees: List<List<TreeNode>>,
)

/** CoreML TreeEnsembleClassifier with a softmax post-transform. */
class TreeEnsembleClassifier(private val spec: TreeEnsembleSpec) {
    private val trees: List<Pair<TreeNode, Map<Int, TreeNode>>> = spec.trees.map { nodes ->
        val byId = nodes.associateBy { it.id }
        val children = nodes.filter { it.b != "LEAF" }.flatMap { listOf(it.yes, it.no) }.toSet()
        val root = nodes.first { it.id !in children }
        root to byId
    }

    data class Prediction(val label: String, val probabilities: Map<String, Double>)

    fun predict(inputs: Map<String, Any>): Prediction {
        val x = vectorize(spec.encoders, spec.vectorizer, inputs)
        val scores = spec.base.toDoubleArray()
        for ((root, byId) in trees) {
            var node = root
            while (node.b != "LEAF") {
                val v = x[node.f]
                val goYes = when (node.b) {
                    "LTE" -> v <= node.t
                    "LT" -> v < node.t
                    "GTE" -> v >= node.t
                    "GT" -> v > node.t
                    "EQ" -> v == node.t
                    "NEQ" -> v != node.t
                    else -> error("unknown node behavior ${node.b}")
                }
                node = byId.getValue(if (goYes) node.yes else node.no)
            }
            for (pair in node.v) scores[pair[0].toInt()] += pair[1]
        }
        val max = scores.max()
        val exps = scores.map { exp(it - max) }
        val sum = exps.sum()
        val probs = spec.classes.indices.associate { spec.classes[it] to exps[it] / sum }
        return Prediction(label = probs.maxBy { it.value }.key, probabilities = probs)
    }

    companion object {
        fun fromJson(json: String) = TreeEnsembleClassifier(modelJson.decodeFromString(json))
    }
}

@Serializable
data class GlmRegressorSpec(
    val encoders: List<OneHotEncoderSpec>,
    val vectorizer: List<VectorizerColumn>,
    val weights: List<Double>,
    val offset: Double,
)

/** CoreML GLMRegressor: dot(weights, features) + offset. */
class GlmRegressor(private val spec: GlmRegressorSpec) {
    fun predict(inputs: Map<String, Any>): Double {
        val x = vectorize(spec.encoders, spec.vectorizer, inputs)
        require(x.size == spec.weights.size) { "feature size ${x.size} != weights ${spec.weights.size}" }
        return x.indices.sumOf { x[it] * spec.weights[it] } + spec.offset
    }

    companion object {
        fun fromJson(json: String) = GlmRegressor(modelJson.decodeFromString(json))
    }
}
