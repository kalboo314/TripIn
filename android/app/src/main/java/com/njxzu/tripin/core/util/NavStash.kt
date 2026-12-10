package com.njxzu.tripin.core.util

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Hands rich objects (Trip, Attraction) between navigation destinations without
 * serializing them into the route. Routes carry only the returned key.
 */
object NavStash {
    private val items = ConcurrentHashMap<String, Any>()

    fun put(value: Any): String = UUID.randomUUID().toString().also { items[it] = value }

    @Suppress("UNCHECKED_CAST")
    fun <T> get(key: String?): T? = key?.let { items[it] as? T }
}
