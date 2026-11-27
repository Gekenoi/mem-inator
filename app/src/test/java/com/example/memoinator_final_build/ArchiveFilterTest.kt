package com.example.memoinator_final_build

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class ArchiveFilterTest {
    @Test fun sevenDayBoundaryAndCombinedSearch() {
        val day = 86400000L
        val now = 20 * day
        val format = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val today = Meme("a", "Кот", now)
        val boundary = Meme("b", "", now - 7 * day, favorite = true)
        val older = Meme("c", "Кот", boundary.created - 1, favorite = true)
        val memes = listOf(today,boundary,older)
        fun result(filter: ArchiveFilter, text: String) = filteredArchive(memes,filter,text,now,format)
        assertEquals(listOf(today,boundary),result(ArchiveFilter.Recent,""))
        assertEquals(listOf(older),result(ArchiveFilter.Favorites,"кОт"))
        assertEquals(listOf(boundary),result(ArchiveFilter.All,"мем №b"))
        assertEquals(listOf(today),result(ArchiveFilter.All,"21.01"))
    }
}
