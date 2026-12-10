package com.njxzu.tripin.core.agent

import com.njxzu.tripin.core.network.AppJson
import com.njxzu.tripin.core.UserFacingException
import com.njxzu.tripin.model.SlotType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentParsingTest {
    @Test
    fun extractsJsonFromFencesAndProse() {
        val raw = "Sure! Here you go:\n```json\n{\"a\": {\"b\": \"}\"}, \"c\": 1}\n```\nEnjoy."
        assertEquals("{\"a\": {\"b\": \"}\"}, \"c\": 1}", extractJsonObject(raw))
    }

    @Test
    fun parsesSingleDayItinerary() {
        val raw = """
            ```json
            {"date":"2026-07-15","city":"Bali",
             "weather":{"condition":"Sunny","temperature":31.5,"uvIndex":9,"recommendation":"beach"},
             "slots":[
               {"time":"08:00","endTime":"10:00","type":"attraction","title":"Tanah Lot","description":"Temple","location":"Tabanan","estimatedCost":"IDR 60,000","tip":"Go early","durationMinutes":120},
               {"time":"12:00","endTime":"13:00","type":"meal","title":"Lunch"}
             ],
             "packingList":["sunscreen"],"totalEstimatedCost":"IDR 200,000"}
            ```
        """.trimIndent()
        val day = AgentService.parseItinerary(raw)
        assertEquals("Bali", day.city)
        assertEquals(2, day.slots.size)
        assertEquals(SlotType.MEAL, day.slots[1].type)
        assertEquals(9, day.weather.uvIndex)
        assertNotEquals(day.slots[0].id, day.slots[1].id)
        assertEquals(listOf("sunscreen"), day.packingList)
    }

    @Test
    fun parsesMultiDayTrip() {
        val raw = """{"trip":{"city":"Tokyo","startDate":"2026-04-01","numberOfDays":2,"dailyBudget":15000,"currency":"JPY","totalTripCost":"¥30,000"},
            "days":[{"dayNumber":1,"date":"2026-04-01","slots":[{"time":"09:00","title":"Senso-ji","type":"attraction"}],"dayTotalCost":"¥10,000"},
                    {"dayNumber":2,"date":"2026-04-02","slots":[],"packingList":["umbrella"]}]}"""
        val trip = AgentService.parseTrip(raw)
        assertEquals("Tokyo", trip.city)
        assertEquals(2, trip.days.size)
        assertEquals("JPY", trip.currency)
        assertEquals("Tokyo", trip.days[1].city)
        assertEquals("¥10,000", trip.days[0].totalEstimatedCost)
        assertTrue(trip.isMultiDay)
    }

    @Test(expected = UserFacingException::class)
    fun malformedJsonIsUserFacing() {
        AgentService.parseItinerary("I couldn't plan that, sorry.")
    }

    @Test
    fun packingTipsFollowWeather() {
        val rainy = AppJson.parseToJsonElement(
            AgentService.runPackingTips(buildJsonObject { put("condition", "Rainy"); put("temperature", 30.0) }),
        ).jsonObject
        val list = rainy["packingList"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("umbrella" in list)
        assertTrue("light breathable clothing" in list)
        assertEquals("Plan indoor backups in case of heavy rain.", rainy["tip"]!!.jsonPrimitive.content)

        val cold = AppJson.parseToJsonElement(
            AgentService.runPackingTips(buildJsonObject { put("condition", "Snowy"); put("temperature", 2.0) }),
        ).jsonObject
        assertTrue("thermal layers" in cold["packingList"]!!.jsonArray.map { it.jsonPrimitive.content })
    }
}
