package com.example.midterm

import com.example.midterm.data.local.LandmarkEntity
import com.example.midterm.data.remote.LandmarkDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LandmarkBusinessLogicTest {

    @Test
    fun landmarkDto_safeParsing_handlesNumbersAndStrings() {
        val dto1 = LandmarkDto(
            id = "101",
            title = "National Museum",
            lat = "23.8103",
            lon = 90.4125,
            score = "85.5",
            visitCount = "12",
            avgDistance = 5.4,
            isDeleted = "0"
        )

        assertEquals(101L, dto1.getIdLong())
        assertEquals(23.8103, dto1.getLatDouble(), 0.0001)
        assertEquals(90.4125, dto1.getLonDouble(), 0.0001)
        assertEquals(85.5, dto1.getScoreDouble(), 0.0001)
        assertEquals(12, dto1.getVisitCountInt())
        assertEquals(5.4, dto1.getAvgDistanceDouble(), 0.0001)
        assertFalse(dto1.getIsDeletedBoolean())
    }

    @Test
    fun landmarkList_filterAndSort_worksCorrectly() {
        val list = listOf(
            LandmarkEntity(1, "Low Score", 23.0, 90.0, "", 30.0, 2, 10.0),
            LandmarkEntity(2, "High Score", 23.5, 90.5, "", 90.0, 10, 2.0),
            LandmarkEntity(3, "Medium Score", 23.2, 90.2, "", 60.0, 5, 5.0)
        )

        val filteredAndSorted = list
            .filter { it.score >= 50.0 }
            .sortedByDescending { it.score }

        assertEquals(2, filteredAndSorted.size)
        assertEquals("High Score", filteredAndSorted[0].title)
        assertEquals("Medium Score", filteredAndSorted[1].title)
    }
}
