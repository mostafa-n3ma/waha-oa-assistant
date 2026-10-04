package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class PlannerRemotePaginationTest {
    @Test
    fun downloadsEveryPageWhenHistoryExceedsSupabaseDefaultLimit() = runBlocking {
        val remoteRows = (1..1_005).toList()
        val requestedOffsets = mutableListOf<Int>()

        val result = collectAllPages(pageSize = 1_000) { offset, pageSize ->
            requestedOffsets += offset
            remoteRows.drop(offset).take(pageSize)
        }

        assertEquals(remoteRows, result)
        assertEquals(listOf(0, 1_000), requestedOffsets)
    }

    @Test
    fun requestsOneFinalEmptyPageWhenRowCountEqualsPageLimit() = runBlocking {
        val remoteRows = (1..1_000).toList()
        val requestedOffsets = mutableListOf<Int>()

        val result = collectAllPages(pageSize = 1_000) { offset, pageSize ->
            requestedOffsets += offset
            remoteRows.drop(offset).take(pageSize)
        }

        assertEquals(remoteRows, result)
        assertEquals(listOf(0, 1_000), requestedOffsets)
    }
}
