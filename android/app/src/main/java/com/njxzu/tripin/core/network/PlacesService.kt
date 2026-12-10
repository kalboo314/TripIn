package com.njxzu.tripin.core.network

import com.njxzu.tripin.config.Config
import com.njxzu.tripin.core.PlacesErrors
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.CitySuggestion
import com.njxzu.tripin.model.newId
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

object PlacesService {
    private const val TEXT_SEARCH_URL = "https://maps.googleapis.com/maps/api/place/textsearch/json"
    private const val DETAILS_URL = "https://maps.googleapis.com/maps/api/place/details/json"
    private const val PHOTO_URL = "https://maps.googleapis.com/maps/api/place/photo"
    private const val AUTOCOMPLETE_URL = "https://maps.googleapis.com/maps/api/place/autocomplete/json"

    /**
     * Strategy 2: cache full search results keyed by "category_city" so the
     * same category+city is never fetched twice in a session (any limit reuses it).
     */
    private val searchCache = ConcurrentHashMap<String, List<Attraction>>()

    /** City-autocomplete cache (last 10 queries → suggestions). */
    private val autocompleteCache = object : LinkedHashMap<String, List<CitySuggestion>>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<CitySuggestion>>?) = size > 10
    }

    suspend fun searchAttractions(category: String, city: String, limit: Int): List<Attraction> {
        val cacheKey = "${category.lowercase()}_${city.lowercase()}"
        searchCache[cacheKey]?.let { return it.take(maxOf(0, limit)) }

        val url = TEXT_SEARCH_URL.toHttpUrl().newBuilder()
            .addQueryParameter("query", "$category in $city")
            .addQueryParameter("key", Config.placesKey)
            .build()

        val root = fetchJson(url)
        val results = root.arr("results") ?: throw PlacesErrors.decoding
        if (results.isEmpty()) throw PlacesErrors.noResults

        val all = results.mapNotNull { it.asObject() }.map { attraction(it, fallbackCategory = category) }
        searchCache[cacheKey] = all
        return all.take(maxOf(0, limit))
    }

    suspend fun attractionDetail(placeId: String): Attraction {
        val url = DETAILS_URL.toHttpUrl().newBuilder()
            .addQueryParameter("place_id", placeId)
            .addQueryParameter(
                "fields",
                "place_id,name,formatted_address,opening_hours,price_level,rating,photos,geometry,types",
            )
            .addQueryParameter("key", Config.placesKey)
            .build()

        val root = fetchJson(url)
        val result = root.obj("result") ?: throw PlacesErrors.noResults
        return attraction(result, placeId = placeId)
    }

    /**
     * Google Places Autocomplete restricted to cities. Returns up to 5
     * suggestions; [] for queries under 2 chars. Cached per query (last 10).
     */
    suspend fun fetchCitySuggestions(query: String): List<CitySuggestion> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        val key = trimmed.lowercase()
        synchronized(autocompleteCache) { autocompleteCache[key] }?.let { return it }

        val url = AUTOCOMPLETE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("input", trimmed)
            .addQueryParameter("types", "(cities)")
            .addQueryParameter("key", Config.placesKey)
            .build()

        val root = fetchJson(url)
        val predictions = root.arr("predictions") ?: throw PlacesErrors.decoding
        val suggestions = predictions.mapNotNull { it.asObject() }.take(5).mapNotNull { p ->
            val placeId = p.str("place_id") ?: return@mapNotNull null
            val description = p.str("description") ?: return@mapNotNull null
            val cityName = p.obj("structured_formatting")?.str("main_text")
                ?: description.substringBefore(",")
            CitySuggestion(id = placeId, cityName = cityName, fullName = description)
        }
        synchronized(autocompleteCache) { autocompleteCache[key] = suggestions }
        return suggestions
    }

    // region Networking

    private suspend fun fetchJson(url: HttpUrl): JsonObject {
        val result = try {
            Http.get(url)
        } catch (e: IOException) {
            throw PlacesErrors.network
        }
        if (!result.isSuccess) throw PlacesErrors.network
        return try {
            AppJson.parseToJsonElement(result.body) as JsonObject
        } catch (e: Exception) {
            throw PlacesErrors.decoding
        }
    }

    // endregion

    // region Mapping

    private fun attraction(r: JsonObject, fallbackCategory: String? = null, placeId: String? = null): Attraction {
        val loc = r.obj("geometry")?.obj("location")
        val types = r.arr("types")?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }.orEmpty()
        val typeLabel = types.firstOrNull()?.replace("_", " ")
        return Attraction(
            id = placeId ?: r.str("place_id") ?: newId(),
            name = r.str("name") ?: "Unknown",
            category = fallbackCategory ?: typeLabel ?: "attraction",
            description = types.take(3).joinToString(", ") { it.replace("_", " ") },
            address = r.str("formatted_address").orEmpty(),
            photoUrl = photoUrl(r.arr("photos")?.firstOrNull()?.asObject()?.str("photo_reference")),
            estimatedCost = mapPriceLevel(r.int("price_level")),
            openingHours = openingHoursText(r.obj("opening_hours")),
            rating = r.dbl("rating") ?: 0.0,
            latitude = loc?.dbl("lat") ?: 0.0,
            longitude = loc?.dbl("lng") ?: 0.0,
        )
    }

    private fun photoUrl(ref: String?): String {
        if (ref.isNullOrEmpty()) return ""
        return PHOTO_URL.toHttpUrl().newBuilder()
            .addQueryParameter("maxwidth", "600")
            .addQueryParameter("photo_reference", ref)
            .addQueryParameter("key", Config.placesKey)
            .build().toString()
    }

    private fun openingHoursText(hours: JsonObject?): String {
        val weekday = hours?.arr("weekday_text")?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
        if (!weekday.isNullOrEmpty()) return weekday.joinToString("\n")
        val openNow = hours?.bool("open_now") ?: return ""
        return if (openNow) "Open now" else "Closed"
    }

    private fun mapPriceLevel(level: Int?): String = when (level) {
        0 -> "Free"
        1 -> "$"
        2 -> "$$"
        3 -> "$$$"
        4 -> "$$$$"
        else -> "Varies"
    }

    // endregion
}
