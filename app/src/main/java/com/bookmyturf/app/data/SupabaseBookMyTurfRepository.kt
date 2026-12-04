package com.bookmyturf.app.data

import com.bookmyturf.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Supabase auth and data. Row-level security on the server decides what each account can see.
 * ponytail: venues, bookings, tournaments and admin are not moved yet; they stay empty or refuse writes.
 */
class SupabaseBookMyTurfRepository : BookMyTurfRepository {
    private val client = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
        install(Auth)
        install(Postgrest)
    }
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors = _errors.asSharedFlow()
    private val _turfs = MutableStateFlow<List<Turf>>(emptyList())
    private val _bookings = MutableStateFlow<List<Booking>>(emptyList())
    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    private val _operations = MutableStateFlow(emptyOperations())
    private val _tournaments = MutableStateFlow<List<Tournament>>(emptyList())
    private val _registrations = MutableStateFlow<List<TournamentRegistration>>(emptyList())
    private val _tournamentSyncUnavailable = MutableStateFlow(false)
    override val turfs = _turfs.asStateFlow()
    override val bookings = _bookings.asStateFlow()
    override val notifications = _notifications.asStateFlow()
    override val operations = _operations.asStateFlow()
    override val tournaments = _tournaments.asStateFlow()
    override val tournamentRegistrations = _registrations.asStateFlow()
    override val tournamentSyncUnavailable = _tournamentSyncUnavailable.asStateFlow()

    suspend fun signIn(email: String, password: String): CloudSession {
        client.auth.signInWith(Email) { this.email = email.trim(); this.password = password }
        return openSession()
    }

    suspend fun signInWithGoogle(idToken: String): CloudSession {
        client.auth.signInWith(IDToken) { this.idToken = idToken; provider = Google }
        return openSession()
    }

    /** Null when signed out, including when a stored session can no longer be refreshed. */
    suspend fun restoreSession(): CloudSession? {
        client.auth.awaitInitialization()
        if (client.auth.currentUserOrNull() == null) return null
        return openSession()
    }

    suspend fun register(profile: UserProfile, password: String): CloudSession {
        client.auth.signUpWith(Email) {
            email = profile.email.trim()
            this.password = password
            data = buildJsonObject { put("full_name", profile.name); put("phone", profile.phone) }
        }
        check(client.auth.currentUserOrNull() != null) { "Account created. Open the link we emailed you, then sign in." }
        return openSession()
    }

    suspend fun resetPassword(email: String) = client.auth.resetPasswordForEmail(email.trim())

    suspend fun signOut() {
        _operations.value = emptyOperations()
        _turfs.value = emptyList()
        client.auth.signOut()
    }

    suspend fun saveProfile(profile: UserProfile) {
        val uid = userId()
        client.from("profiles").update({
            set("name", profile.name)
            set("phone", profile.phone)
            set("location", profile.location)
        }) { filter { eq("id", uid) } }
        refresh()
    }

    /** Reloads everything the signed-in account can see. */
    suspend fun refresh() {
        if (client.auth.currentUserOrNull() == null) return
        loadProfile()
        loadData()
    }

    private suspend fun loadData() {
        loadTurfs()
    }

    private suspend fun loadTurfs() {
        val uid = userId()
        val favorites = client.from("favorites").select { filter { eq("user_id", uid) } }.decodeList<FavoriteRow>().map { it.turfId }.toSet()
        _turfs.value = client.from("turfs").select { order("visual_seed", Order.ASCENDING) }.decodeList<TurfRow>()
            .map { it.toTurf(it.id in favorites) }
    }

    private suspend fun openSession(): CloudSession {
        val row = loadProfile()
        if (row.disabled) {
            signOut()
            error("This account has been disabled. Contact the administrator.")
        }
        // A load failure must not undo a successful sign-in.
        runCatching { loadData() }.onFailure { _errors.tryEmit("Could not load data. Check your connection.") }
        return CloudSession(row.toProfile(), row.isAdmin)
    }

    private suspend fun loadProfile(): ProfileRow {
        val uid = userId()
        val row = client.from("profiles").select { filter { eq("id", uid) } }.decodeSingle<ProfileRow>()
        _operations.value = _operations.value.copy(profiles = listOf(row.toProfile()))
        return row
    }

    private fun userId() = client.auth.currentUserOrNull()?.id ?: error("Sign in first.")
    private fun notMoved(): Nothing = error("This feature is still being moved to the new server.")

    override suspend fun upsertTournament(tournament: Tournament) = notMoved()
    override suspend fun registerTournament(tournament: Tournament, teamName: String, captainName: String, captainPhone: String, transactionId: String): TournamentRegistration = notMoved()
    override suspend fun setTournamentActive(id: String, active: Boolean) = notMoved()
    override suspend fun setTournamentRegistrationStatus(id: String, status: String) = notMoved()
    override suspend fun updateOperations(change: (OperationsState) -> OperationsState) = notMoved()
    override suspend fun markNotificationsRead() = notMoved()
    override suspend fun toggleFavorite(turfId: String) {
        val uid = userId()
        if (_turfs.value.any { it.id == turfId && it.isFavorite })
            client.from("favorites").delete { filter { eq("user_id", uid); eq("turf_id", turfId) } }
        else client.from("favorites").insert(FavoriteRow(uid, turfId))
        loadTurfs()
    }
    override suspend fun createBooking(turf: Turf, date: String, time: String, duration: Int, total: Double, customer: String, transactionId: String): Booking = notMoved()
    override suspend fun cancelBooking(bookingId: String) = notMoved()
    override suspend fun setTurfActive(turfId: String, active: Boolean) = notMoved()
    override suspend fun deleteTurf(turfId: String) = notMoved()
    override suspend fun upsertTurf(turf: Turf) = notMoved()

    companion object {
        fun emptyOperations() = OperationsState(offers = emptyList(), reviews = emptyList(), profiles = emptyList(), settings = mapOf("acceptBookings" to true))
    }
}
