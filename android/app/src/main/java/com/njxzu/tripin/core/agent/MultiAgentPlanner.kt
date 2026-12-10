package com.njxzu.tripin.core.agent

import com.njxzu.tripin.core.ml.MLRecommender
import com.njxzu.tripin.core.ml.PacePreferences
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.core.network.WeatherService
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.Trip
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.LocalDate

// Multi-agent travel planning system
//
// Instead of one monolithic agent, trip generation is a collaboration between
// three specialized agents, each with a distinct ROLE and SKILLS, handing their
// output to the next:
//
//   1. PlannerAgent  (Trip Architect)   — selects which attractions go on which day
//   2. BudgetAgent   (Budget Optimizer) — turns selections into costed, timed slots
//   3. CriticAgent   (Quality Reviewer) — validates & emits the final itinerary JSON
//
// The TripAgentOrchestrator gathers the shared context (weather, ML category,
// candidate places) and routes work between the agents.

interface CollaboratingAgent {
    val role: String
    val skills: List<String>
    val systemPrompt: String
    suspend fun run(payload: String): String = AgentService.runRole(system = systemPrompt, user = payload)
}

class PlannerAgent : CollaboratingAgent {
    override val role = "Trip Architect"
    override val skills = listOf("day structuring", "theme & pace selection", "preference matching", "variety control")
    override val systemPrompt = """
        You are the PLANNER AGENT (Trip Architect) in a multi-agent travel-planning system.
        From each day's candidate attractions, SELECT 3–4 for that day. Ensure variety,
        NEVER repeat the same attraction on consecutive days, and respect the user's stated
        preferences and pace. Use only titles that appear in that day's candidate list.
        Output ONLY JSON, no markdown:
        {"days":[{"dayNumber":1,"selected":["Exact Candidate Title","..."]}]}
    """.trimIndent()
}

class BudgetAgent : CollaboratingAgent {
    override val role = "Budget Optimizer"
    override val skills = listOf("cost estimation", "budget allocation", "meal planning", "swap-to-cheaper")
    override val systemPrompt = """
        You are the BUDGET AGENT (Budget Optimizer) in a multi-agent travel-planning system.
        You receive CONTEXT (city, currency, dailyBudget, per-day candidates with cost) and the
        PLANNER's selected attractions per day. For EACH day build a time-ordered list of slots
        starting 09:00: each selected attraction as type "attraction", plus ONE mid-day meal stop
        (type "meal"). Assign a realistic estimatedCost in the given currency, keep each day's total
        within dailyBudget (reserve ~30% for the meal); prefer free/cheap options when tight. If
        dailyBudget is 0, treat it as no strict limit. Fill description, location (use the candidate's
        address), a short tip, and durationMinutes.
        Output ONLY JSON, no markdown:
        {"days":[{"dayNumber":1,"slots":[{"time":"09:00","endTime":"11:00","type":"attraction",
        "title":"","description":"","location":"","estimatedCost":"","tip":"","durationMinutes":120}],
        "dayTotalCost":""}]}
    """.trimIndent()
}

class CriticAgent : CollaboratingAgent {
    override val role = "Quality Reviewer"
    override val skills = listOf("validation", "pacing check", "consistency", "final formatting")
    override val systemPrompt = """
        You are the CRITIC AGENT (Quality Reviewer), the FINAL agent in a multi-agent travel system.
        You receive CONTEXT and the DRAFT itinerary. Validate and fix: exactly numberOfDays days, NO
        consecutive-day attraction repeats, each dayTotalCost within dailyBudget, sensible pacing, and
        the user's preferences respected. Use each day's date, condition, temperature, uvIndex and
        category (as weather.recommendation) from CONTEXT. Add a sensible packingList per day.
        totalTripCost must equal the sum of every dayTotalCost.
        Output ONLY the FINAL JSON (no markdown) in EXACTLY this shape:
        {"trip":{"city":"","startDate":"YYYY-MM-DD","numberOfDays":0,"dailyBudget":0,"currency":"",
        "totalTripCost":""},"days":[{"dayNumber":0,"date":"YYYY-MM-DD","weather":{"condition":"",
        "temperature":0,"uvIndex":0,"recommendation":""},"slots":[{"time":"08:00","endTime":"10:00",
        "type":"attraction","title":"","description":"","location":"","estimatedCost":"","tip":"",
        "durationMinutes":0}],"packingList":[""],"dayTotalCost":""}]}
    """.trimIndent()
}

object TripAgentOrchestrator {
    val planner = PlannerAgent()
    val budgeter = BudgetAgent()
    val critic = CriticAgent()

    /**
     * Runs the Planner → Budget → Critic pipeline and returns a finished Trip.
     * [onStage] reports which agent is currently working (for the UI).
     */
    suspend fun generate(
        city: String, startDate: String, numberOfDays: Int,
        dailyBudget: Double, currency: String, preferences: String,
        onStage: (String) -> Unit,
    ): Trip {
        val days = numberOfDays.coerceIn(1, 7)
        val pace = PacePreferences.current.raw

        onStage("Gathering weather & places…")
        val weatherByDay = WeatherService.fetchMultiDayForecast(city, days)
        val start = runCatching { LocalDate.parse(startDate) }.getOrElse { LocalDate.now() }

        // ML picks a category per day; fetch candidates once per distinct category.
        val weatherForDay = (0 until days).map { weatherByDay[minOf(it, weatherByDay.size - 1)] }
        val categoryForDay = weatherForDay.map { MLRecommender.predict(it) }
        val candidatesByCategory = mutableMapOf<String, List<Attraction>>()
        for (category in categoryForDay.distinct()) {
            candidatesByCategory[category] =
                runCatching { PlacesService.searchAttractions(category, city, 8) }.getOrDefault(emptyList())
        }

        // Shared context the agents collaborate on.
        val context = buildJsonObject {
            put("city", city)
            put("startDate", startDate)
            put("numberOfDays", days)
            put("currency", currency)
            put("dailyBudget", dailyBudget)
            put("preferences", preferences.ifEmpty { "none" })
            put("pace", pace)
            putJsonArray("days") {
                for (i in 0 until days) {
                    val w = weatherForDay[i]
                    val category = categoryForDay[i]
                    addJsonObject {
                        put("dayNumber", i + 1)
                        put("date", start.plusDays(i.toLong()).toString())
                        put("category", category)
                        put("condition", w.condition)
                        put("temperature", w.temperature)
                        put("uvIndex", w.uvIndex)
                        putJsonArray("candidates") {
                            candidatesByCategory.getValue(category).take(8).forEach { a ->
                                addJsonObject {
                                    put("title", a.name); put("rating", a.rating)
                                    put("cost", a.estimatedCost); put("address", a.address)
                                }
                            }
                        }
                    }
                }
            }
        }
        val contextJson = context.toString()

        // 1) Planner agent selects attractions per day.
        onStage("🧭 Planner agent designing your days…")
        val plannerJson = extractJsonObject(planner.run(contextJson))

        // 2) Budget agent builds costed, timed slots.
        onStage("💰 Budget agent optimizing costs…")
        val budgetJson = extractJsonObject(budgeter.run("CONTEXT:\n$contextJson\n\nPLANNER SELECTIONS:\n$plannerJson"))

        // 3) Critic agent validates and emits the final itinerary.
        onStage("🔎 Critic agent reviewing & finalizing…")
        val finalRaw = critic.run("CONTEXT:\n$contextJson\n\nDRAFT ITINERARY:\n$budgetJson")

        return AgentService.parseTripJson(finalRaw)
    }
}
