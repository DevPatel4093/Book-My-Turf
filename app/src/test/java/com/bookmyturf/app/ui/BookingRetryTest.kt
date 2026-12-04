package com.bookmyturf.app.ui

import com.bookmyturf.app.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookingRetryTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class FailingRepository(var failure: Exception) : BookMyTurfRepository by Empty {
        val transactionIds = mutableListOf<String>()
        override suspend fun createBooking(turf: Turf, date: String, time: String, duration: Int, total: Double, customer: String, transactionId: String): Booking {
            transactionIds += transactionId
            throw failure
        }
    }

    private object Empty : BookMyTurfRepository {
        override val turfs = flowOf(emptyList<Turf>())
        override val bookings = flowOf(emptyList<Booking>())
        override val notifications = flowOf(emptyList<AppNotification>())
        override val operations = flowOf(OperationsState())
        override val tournaments = flowOf(emptyList<Tournament>())
        override val tournamentRegistrations = flowOf(emptyList<TournamentRegistration>())
        override val tournamentSyncUnavailable = flowOf(false)
        override suspend fun upsertTournament(tournament: Tournament) = TODO()
        override suspend fun registerTournament(tournament: Tournament, teamName: String, captainName: String, captainPhone: String, transactionId: String) = TODO()
        override suspend fun setTournamentActive(id: String, active: Boolean) = TODO()
        override suspend fun setTournamentRegistrationStatus(id: String, status: String) = TODO()
        override suspend fun updateOperations(change: (OperationsState) -> OperationsState) = TODO()
        override suspend fun markNotificationsRead() = TODO()
        override suspend fun toggleFavorite(turfId: String) = TODO()
        override suspend fun createBooking(turf: Turf, date: String, time: String, duration: Int, total: Double, customer: String, transactionId: String): Booking = TODO()
        override suspend fun cancelBooking(bookingId: String) = TODO()
        override suspend fun setTurfActive(turfId: String, active: Boolean) = TODO()
        override suspend fun deleteTurf(turfId: String) = TODO()
        override suspend fun upsertTurf(turf: Turf) = TODO()
    }

    private fun draftOn(repository: FailingRepository): AppViewModel {
        val vm = AppViewModel(repository)
        vm.beginBooking(Turf("t", "N", "C", "A", listOf(Sport.FOOTBALL), 800, 4.0, 1.0, "d", emptyList()))
        val slot = TurfSlot("10:00 AM", 800, SlotState.AVAILABLE)
        vm.toggleSlot(slot, listOf(slot))
        return vm
    }

    @Test fun retryAfterLostConnectionReusesTransactionId() = runTest(dispatcher) {
        val repository = FailingRepository(IllegalStateException("No connection."))
        val vm = draftOn(repository)
        repeat(2) { vm.processDemoPayment { }; advanceUntilIdle() }
        assertEquals(2, repository.transactionIds.size)
        assertEquals(repository.transactionIds[0], repository.transactionIds[1])
        assertEquals(1, vm.bookingDraft.value.slots.size)
    }

    @Test fun serverRejectionClearsSelectedSlots() = runTest(dispatcher) {
        val vm = draftOn(FailingRepository(ServerRejected("Sorry, this slot was just booked by another user.")))
        vm.processDemoPayment { }; advanceUntilIdle()
        assertEquals(PaymentState.FAILED, vm.paymentState.value)
        assertEquals(0, vm.bookingDraft.value.slots.size)
    }
}
