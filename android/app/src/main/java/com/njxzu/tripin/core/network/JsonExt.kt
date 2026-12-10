package com.njxzu.tripin.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

// Small helpers for walking loosely-typed JSON (API responses, tool arguments).

fun JsonElement?.asObject(): JsonObject? = this as? JsonObject
fun JsonElement?.asArray(): JsonArray? = this as? JsonArray

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

fun JsonObject.dbl(key: String): Double? = (this[key] as? JsonPrimitive)?.let { p ->
    p.doubleOrNull ?: p.contentOrNull?.toDoubleOrNull()
}

fun JsonObject.int(key: String): Int? = dbl(key)?.toInt()

fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

/** Lenient number read used for tool arguments: numbers, numeric strings, else 0. */
fun JsonObject.number(key: String): Double = dbl(key) ?: 0.0
