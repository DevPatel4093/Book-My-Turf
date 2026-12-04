package com.bookmyturf.app.data

import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import com.bookmyturf.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.filter
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.Json
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

/** The server refused the request; retrying the same thing will not help. */
class ServerRejected(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

data class CloudSession(val profile: UserProfile, val admin: Boolean)

/**
 * Supabase auth and data. Row-level security on the server decides what each account can see.
 * ponytail: no live sync; data reloads after each write and on app resume. Add Realtime if two phones must update instantly.
 */
class SupabaseBookMyTurfRepository : BookMyTurfRepository {
    private val client = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
        // encodeDefaults: an upsert must send false and 0, not drop them.
        defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true; encodeDefaults = true })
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
        server { client.auth.signInWith(Email) { this.email = email.trim(); this.password = password } }
        return openSession()
    }

    suspend fun signInWithGoogle(idToken: String): CloudSession {
        server { client.auth.signInWith(IDToken) { this.idToken = idToken; provider = Google } }
        return openSession()
    }

    /** Null when signed out, including when a stored session can no longer be refreshed. */
    suspend fun restoreSession(): CloudSession? {
        client.auth.awaitInitialization()
        if (client.auth.currentUserOrNull() == null) return null
        return openSession(loadLists = false)
    }

    suspend fun register(profile: UserProfile, password: String): CloudSession {
        server {
            client.auth.signUpWith(Email) {
                email = profile.email.trim()
                this.password = password
                data = buildJsonObject { put("full_name", profile.name); put("phone", profile.phone) }
            }
        }
        check(client.auth.currentUserOrNull() != null) { "Account created. Open the link we emailed you, then sign in." }
        return openSession()
    }

    suspend fun resetPassword(email: String) = server { client.auth.resetPasswordForEmail(email.trim()) }

    suspend fun signOut() {
        _operations.value = emptyOperations()
        _tournaments.value = emptyList(); _registrations.value = emptyList()
        _turfs.value = emptyList(); _bookings.value = emptyList(); _notifications.value = emptyList()
        client.auth.signOut()
    }

    suspend fun saveProfile(profile: UserProfile) {
        val uid = userId()
        server {
            client.from("profiles").update({
                set("name", profile.name)
                set("phone", profile.phone)
                set("location", profile.location)
            }) { filter { eq("id", uid) } }
        }
        refresh()
    }

    /** Reloads everything the signed-in account can see. */
    suspend fun refresh() {
        if (client.auth.currentUserOrNull() == null) return
        // Row-level security returns empty lists to a disabled account, so check explicitly.
        if (loadProfile().disabled) {
            signOut()
            _errors.tryEmit("This account has been disabled. Contact the administrator.")
            return
        }
        loadData()
    }

    /** Emits when the session is gone: signed out, or the server rejected the refresh token. */
    val sessionEnded = client.auth.sessionStatus.filter { it is SessionStatus.NotAuthenticated }

    private suspend fun loadData(): Unit = coroutineScope {
        launch { loadTurfs() }
        launch { loadBookings() }
        launch { loadSlots() }
        launch { loadNotifications() }
        launch { loadAdminData() }
        // Tournaments have their own error flag in the UI.
        launch { runCatching { loadTournaments() }.also { _tournamentSyncUnavailable.value = it.isFailure } }
    }

    private suspend fun loadTournaments() {
        _tournaments.value = client.from("tournaments").select { order("event_date", Order.ASCENDING) }.decodeList<TournamentRow>().map { it.toTournament() }
        _registrations.value = client.from("tournament_registrations").select().decodeList<RegistrationRow>().map { it.toRegistration() }
    }

    // Row-level security limits profiles to the signed-in user unless they are an admin.
    private suspend fun loadAdminData() {
        val offers = client.from("offers").select().decodeList<OfferRow>().map { VenueOffer(it.id, it.code, it.detail, it.active) }
        val reviews = client.from("reviews").select().decodeList<ReviewRow>().map { VenueReview(it.id, it.turfId, it.author, it.stars, it.text, it.published) }
        val profiles = client.from("profiles").select().decodeList<ProfileRow>()
        _operations.value = _operations.value.copy(
            offers = offers, reviews = reviews, profiles = profiles.map { it.toProfile() },
            disabledEmails = profiles.filter { it.disabled }.map { it.email.lowercase() }.toSet()
        )
    }

    private suspend fun loadBookings() {
        _bookings.value = client.from("bookings").select { order("created_at", Order.DESCENDING) }.decodeList<BookingRow>().map { it.toBooking() }
    }

    private suspend fun loadSlots() {
        val today = java.time.LocalDate.now().toString()
        val overrides = client.from("slot_overrides").select { filter { gte("day", today) } }.decodeList<SlotRow>()
        val reservations = client.from("reservations").select(Columns.list("turf_id", "day", "hour", "price")) { filter { gte("day", today) } }.decodeList<ReservationRow>()
        val settings = client.from("settings").select().decodeSingle<SettingsRow>()
        _operations.value = _operations.value.copy(
            slotOverrides = mergeSlots(overrides, reservations),
            settings = mapOf("acceptBookings" to settings.acceptBookings)
        )
    }

    private suspend fun loadNotifications() {
        val uid = userId()
        _notifications.value = client.from("notifications").select { filter { eq("user_id", uid) }; order("created_at", Order.DESCENDING) }
            .decodeList<NotificationRow>().map { it.toNotification() }
    }

    /** Server messages without the request URL and headers that RestException.message carries. */
    private suspend fun <T> server(block: suspend () -> T): T = try { block() } catch (e: RestException) {
        throw ServerRejected(e.description ?: e.error, e)
    } catch (e: HttpRequestException) {
        // e.message carries the request URL and headers.
        throw IllegalStateException("No connection. Check your internet and try again.", e)
    } catch (e: HttpRequestTimeoutException) {
        throw IllegalStateException("The connection is too slow. Try again.", e)
    }

    private suspend fun loadTurfs() {
        val uid = userId()
        val favorites = client.from("favorites").select { filter { eq("user_id", uid) } }.decodeList<FavoriteRow>().map { it.turfId }.toSet()
        _turfs.value = client.from("turfs").select { order("visual_seed", Order.ASCENDING) }.decodeList<TurfRow>()
            .map { it.toTurf(it.id in favorites) }
    }

    private suspend fun openSession(loadLists: Boolean = true): CloudSession {
        val row = loadProfile()
        if (row.disabled) {
            signOut()
            error("This account has been disabled. Contact the administrator.")
        }
        // A load failure must not undo a successful sign-in.
        if (loadLists) runCatching { loadData() }.onFailure { _errors.tryEmit("Could not load data. Check your connection.") }
        return CloudSession(row.toProfile(), row.isAdmin)
    }

    private suspend fun loadProfile(): ProfileRow {
        val uid = userId()
        val row = server { client.from("profiles").select { filter { eq("id", uid) } }.decodeSingle<ProfileRow>() }
        _operations.value = _operations.value.copy(profiles = listOf(row.toProfile()))
        return row
    }

    private fun userId() = client.auth.currentUserOrNull()?.id ?: error("Sign in first.")

    /** Runs a write, then reloads so the screens show what the server stored. */
    private suspend fun write(block: suspend () -> Unit) {
        server { block(); loadData() }
    }

    override suspend fun upsertTournament(tournament: Tournament) {
        validateTournament(tournament)
        val row = TournamentRow.from(tournament.copy(id = tournament.id.ifBlank { UUID.randomUUID().toString() }))
        write { client.from("tournaments").upsert(row) }
    }

    override suspend fun registerTournament(tournament: Tournament, teamName: String, captainName: String, captainPhone: String, transactionId: String): TournamentRegistration {
        val saved = server {
            client.postgrest.rpc("register_tournament", buildJsonObject {
                put("p_tournament_id", tournament.id)
                put("p_team", teamName)
                put("p_captain", captainName)
                put("p_phone", captainPhone)
                put("p_transaction_id", transactionId)
            }).decodeAs<RegistrationRow>()
        }.toRegistration()
        runCatching { loadData() }
        return saved
    }

    override suspend fun setTournamentActive(id: String, active: Boolean) = write {
        client.from("tournaments").update({ set("active", active) }) { filter { eq("id", id) } }
    }

    override suspend fun setTournamentRegistrationStatus(id: String, status: String) = write {
        client.postgrest.rpc("set_registration_status", buildJsonObject { put("p_id", id); put("p_status", status) })
    }

    override suspend fun updateOperations(change: (OperationsState) -> OperationsState) = write {
        val before = _operations.value
        val after = change(before)
        after.offers.filter { it !in before.offers }.forEach { client.from("offers").upsert(OfferRow(it.id, it.code, it.detail, it.active)) }
        after.reviews.filter { it !in before.reviews }.forEach { client.from("reviews").upsert(ReviewRow(it.id, it.turfId, it.author, it.stars, it.text, it.published)) }
        if (after.settings != before.settings) client.from("settings").update({ set("accept_bookings", after.settings["acceptBookings"] != false) }) { filter { eq("id", true) } }
        (after.disabledEmails + before.disabledEmails).filter { (it in after.disabledEmails) != (it in before.disabledEmails) }.forEach { email ->
            client.postgrest.rpc("set_user_disabled", buildJsonObject { put("p_email", email); put("p_disabled", email in after.disabledEmails) })
        }
        after.slotOverrides.filter { (key, value) -> before.slotOverrides[key] != value }.forEach { (key, slots) ->
            val turfId = key.substringBefore('|')
            val day = bookingDate(key.substringAfter('|')).toString()
            val rows = slots.filter { it.state != SlotState.BOOKED }.map { SlotRow(turfId, day, bookingStart(it.time).hour, it.price, it.state.name) }
            if (rows.isNotEmpty()) client.from("slot_overrides").upsert(rows)
        }
    }

    override suspend fun markNotificationsRead() = server {
        val uid = userId()
        client.from("notifications").update({ set("unread", false) }) { filter { eq("user_id", uid); eq("unread", true) } }
        loadNotifications()
    }
    override suspend fun toggleFavorite(turfId: String) = server {
        val uid = userId()
        if (_turfs.value.any { it.id == turfId && it.isFavorite })
            client.from("favorites").delete { filter { eq("user_id", uid); eq("turf_id", turfId) } }
        else client.from("favorites").insert(FavoriteRow(uid, turfId))
        loadTurfs()
    }
    // The server sets the amount and customer name; the app's values are not trusted.
    override suspend fun createBooking(turf: Turf, date: String, time: String, duration: Int, total: Double, customer: String, transactionId: String): Booking {
        val booking = try { server {
            client.postgrest.rpc("create_booking", buildJsonObject {
                put("p_turf_id", turf.id)
                put("p_day", bookingDate(date).toString())
                put("p_start_hour", bookingStart(time).hour)
                put("p_duration", duration)
                put("p_transaction_id", transactionId)
            }).decodeAs<BookingRow>()
        } } catch (e: Exception) {
            // Show the slot grid as it is now.
            runCatching { loadData() }
            throw e
        }.toBooking()
        // The booking is saved at this point, so a failed reload must not report failure.
        _bookings.value = (listOf(booking) + _bookings.value).distinctBy { it.id }
        runCatching { loadData() }
        return booking
    }
    override suspend fun cancelBooking(bookingId: String) {
        server { client.postgrest.rpc("cancel_booking", buildJsonObject { put("p_booking_id", bookingId) }) }
        loadData()
    }
    override suspend fun setTurfActive(turfId: String, active: Boolean) = write {
        client.from("turfs").update({ set("active", active) }) { filter { eq("id", turfId) } }
    }

    override suspend fun deleteTurf(turfId: String) = write {
        client.from("turfs").delete { filter { eq("id", turfId) } }
    }

    override suspend fun upsertTurf(turf: Turf) = write { client.from("turfs").upsert(TurfRow.from(turf)) }

    companion object {
        fun emptyOperations() = OperationsState(offers = emptyList(), reviews = emptyList(), profiles = emptyList(), settings = mapOf("acceptBookings" to true))
    }
}
