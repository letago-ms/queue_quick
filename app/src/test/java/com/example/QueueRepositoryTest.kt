package com.example.queuequick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueRepositoryTest {

    @Test
    fun entry_defaultsAreSensible() {
        val entry = QueueRepository.Entry()
        assertEquals("WAITING", entry.status)
        assertEquals("STANDARD", entry.priority)
        assertEquals(0L, entry.ticketNumber)
    }

    @Test
    fun entry_canBeCopiedWithNewStatus() {
        val original = QueueRepository.Entry(ticketNumber = 5, status = "WAITING")
        val called = original.copy(status = "CALLED")
        assertEquals(5L, called.ticketNumber)
        assertEquals("CALLED", called.status)
        assertEquals("WAITING", original.status) // original unchanged
    }

    @Test
    fun queueInfo_defaultsToClosed() {
        val q = QueueRepository.QueueInfo()
        assertEquals("CLOSED", q.status)
        assertEquals(1L, q.nextTicketNumber)
    }
}