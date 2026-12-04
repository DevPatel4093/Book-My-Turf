@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.bookmyturf.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.bookmyturf.app.ui.components.TurfImagePresets
import com.bookmyturf.app.ui.components.VenuePhoto
import com.bookmyturf.app.ui.components.cleanImageUrl
import com.bookmyturf.app.R
import com.bookmyturf.app.Routes
import com.bookmyturf.app.data.Sport
import com.bookmyturf.app.data.Turf
import com.bookmyturf.app.ui.AppViewModel
import com.bookmyturf.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun ExploreScreen(vm: AppViewModel, nav: NavController) {
    val turfs by vm.turfs.collectAsStateWithLifecycle()
    val tournaments by vm.tournaments.collectAsStateWithLifecycle()
    val tournamentSyncUnavailable by vm.tournamentSyncUnavailable.collectAsStateWithLifecycle()
    val contentFilter by vm.exploreContent
    val profile by vm.profile
    val myCity = profile.location.substringBefore(',').trim()
    var query by rememberSaveable { mutableStateOf("") }
    var sport by rememberSaveable { mutableStateOf<Sport?>(null) }
    var venue by rememberSaveable { mutableStateOf("All venues") }
    var sort by rememberSaveable { mutableStateOf("Nearest") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    // UserBottomBar occupies 86.dp above the system navigation inset.
    val bottomObstruction = with(density) { 86.dp.roundToPx() } + WindowInsets.navigationBars.getBottom(density)
    val filtered = remember(turfs, query, sport, venue, sort, myCity) {
        val search = query.trim()
        turfs.filter { t ->
            t.active && (search.isBlank() || listOf(t.name, t.city, t.area).any { it.contains(search, true) } ||
                t.sports.any { it.label.contains(search, true) }) &&
                (sport == null || sport in t.sports) &&
                (venue == "All venues" || (venue == "Indoor") == t.isIndoor)
        }.let { results ->
            when (sort) {
                "Price: low to high" -> results.sortedBy { it.pricePerHour }
                "Top rated" -> results.sortedByDescending { it.rating }
                else -> results.sortedBy { it.distanceKm }
            }.sortedBy { !it.city.equals(myCity, ignoreCase = true) } // chosen city first, order kept within
        }
    }
    val filteredTournaments = remember(tournaments, query, sport, myCity) {
        tournaments.filter { tournament ->
            tournament.active && !isPast(tournament.date) && (sport == null || tournament.sport == sport) &&
                (query.isBlank() || listOf(tournament.name, tournament.city, tournament.venue, tournament.sport.label).any { it.contains(query.trim(), true) })
        }.sortedWith(compareBy({ !it.city.equals(myCity, ignoreCase = true) }, { it.date }))
    }
    val resultCount = (if (contentFilter == "Tournaments") 0 else filtered.size) + (if (contentFilter == "Turfs") 0 else filteredTournaments.size)
    val resetFilters = { query = ""; sport = null; venue = "All venues"; sort = "Nearest"; vm.exploreContent.value = "All" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Ink).statusBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "explore-header") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null, Modifier.size(15.dp), tint = PulseLavender)
                        Text(profile.location, Modifier.padding(start = 5.dp), color = TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Find your next game", fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.headlineSmall)
                    Text("Great spaces. Better games.", Modifier.padding(top = 5.dp), color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = { nav.navigate(Routes.FAVORITES) { launchSingleTop = true } }, modifier = Modifier.background(Steel, CircleShape)) {
                    Icon(Icons.Outlined.FavoriteBorder, "Saved turfs", tint = PulseLavender)
                }
            }
        }
        item(key = "explore-search") {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("Search turfs, tournaments or sports") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") }
                },
                shape = RoundedCornerShape(18.dp), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PulseLavender, unfocusedBorderColor = Line,
                    focusedContainerColor = Steel, unfocusedContainerColor = Steel, cursorColor = PulseLavender
                )
            )
        }
        item(key = "explore-types") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Turfs", "Tournaments")) { option ->
                    ExploreChip(option, contentFilter == option) { vm.exploreContent.value = option }
                }
            }
        }
        item(key = "explore-sports") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { ExploreChip("All sports", sport == null) { sport = null } }
                items(Sport.entries, key = { it.name }) { option ->
                    ExploreChip(option.label, sport == option) { sport = if (sport == option) null else option }
                }
            }
        }
        item(key = "explore-results") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (contentFilter == "Tournaments") "Tournaments for you" else sport?.let { "${it.label} picks" } ?: "Curated for you", fontFamily = AppFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text("$resultCount results", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { showFilters = true }, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Line), colors = ButtonDefaults.outlinedButtonColors(contentColor = PulseLavender)) {
                        Icon(Icons.Default.Tune, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Filters" + if (venue != "All venues" || sort != "Nearest") " •" else "")
                    }
                }
                if (contentFilter != "Tournaments" && venue != "All venues") {
                    Spacer(Modifier.height(10.dp))
                    ExploreChip("$venue ×", true) { venue = "All venues" }
                }
            }
        }
        if (resultCount == 0) item(key = "explore-empty") {
            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.SearchOff, null, Modifier.size(44.dp), tint = PulseLavender)
                Text(if (contentFilter == "Tournaments" && tournamentSyncUnavailable) "Tournaments unavailable" else "No matching results", fontFamily = AppFont, fontWeight = FontWeight.Bold)
                Text(if (contentFilter == "Tournaments" && tournamentSyncUnavailable) "Tournament data cannot sync right now. Try again later." else "Try another search, sport or filter.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = resetFilters) { Text("Reset search & filters", color = PulseLavender) }
            }
        }
        // The chosen city's tournaments and turfs come first, then everywhere else.
        listOf(true, false).forEach { inMyCity ->
            if (contentFilter != "Turfs") items(filteredTournaments.filter { it.city.equals(myCity, true) == inMyCity }, key = { "tournament-${it.id}" }) { tournament ->
                TournamentCard(tournament, { nav.navigate(Routes.tournament(tournament.id)) }, Modifier.padding(horizontal = 16.dp))
            }
            if (contentFilter != "Tournaments") items(filtered.filter { it.city.equals(myCity, true) == inMyCity }, key = { it.id }) { turf ->
                ExploreTurfCard(turf, !showFilters, { nav.navigate(Routes.turf(turf.id)) }, { vm.toggleFavorite(turf.id) })
            }
        }
    }
    if (showFilters) ModalBottomSheet(onDismissRequest = { showFilters = false }, containerColor = Charcoal) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Make it your game", fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.headlineSmall)
            Text("Show", color = TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Turfs", "Tournaments").forEach { option -> ExploreChip(option, contentFilter == option) { vm.exploreContent.value = option } }
            }
            if (contentFilter != "Tournaments") Text("Venue type", color = TextMuted)
            if (contentFilter != "Tournaments") Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All venues", "Indoor", "Outdoor").forEach { option -> ExploreChip(option, venue == option) { venue = option } }
            }
            if (contentFilter != "Tournaments") Text("Sort by", color = TextMuted)
            if (contentFilter != "Tournaments") Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Nearest", "Price: low to high", "Top rated").forEach { option -> ExploreChip(option, sort == option) { sort = option } }
            }
            Button(onClick = { showFilters = false }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PulsePurple, contentColor = Color.White)) {
                Text("Show $resultCount results")
            }
            TextButton(onClick = resetFilters, modifier = Modifier.fillMaxWidth()) { Text("Reset search & filters", color = PulseLavender) }
        }
    }
}

@Composable
private fun ExploreChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) }, shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Steel, labelColor = TextMuted,
            selectedContainerColor = PulsePurple.copy(.25f), selectedLabelColor = PulseLavender
        ),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Line, selectedBorderColor = PulseLavender.copy(.5f))
    )
}

@Composable
internal fun ExploreTurfCard(turf: Turf, isVisible: Boolean = true, onOpen: () -> Unit, onFavorite: () -> Unit) {
    val context = LocalContext.current
    val defaultUrls = remember(turf.sports) {
        val first = when {
            Sport.CRICKET in turf.sports && Sport.FOOTBALL !in turf.sports -> TurfImagePresets.CRICKET
            Sport.BADMINTON in turf.sports || Sport.TENNIS in turf.sports -> TurfImagePresets.BADMINTON
            else -> TurfImagePresets.FOOTBALL
        }
        (listOf(first) + TurfImagePresets.items.map { it.second }).distinct().take(4)
    }
    val userUrls = remember(turf.photoUris, turf.imageUrls) {
        (turf.photoUris.ifEmpty { turf.imageUrls }).map { cleanImageUrl(it) }.filter { it.isNotBlank() }
    }
    val photos = remember(userUrls, defaultUrls) {
        userUrls.ifEmpty { defaultUrls }
    }
    val pager = rememberPagerState(pageCount = { photos.size })
    val dragging by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager, dragging, photos, isVisible) {
        if (isVisible && !dragging && photos.size > 1) while (isActive) {
            delay(2_000)
            if (!pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % photos.size, animationSpec = tween(450))
            }
        }
    }
    Card(
        onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Charcoal),
        border = BorderStroke(1.dp, Line)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.85f)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val fallbackRes = turf.photoResIds.getOrNull(page) ?: when {
                    Sport.BADMINTON in turf.sports -> R.drawable.venue_badminton
                    Sport.CRICKET in turf.sports && Sport.FOOTBALL !in turf.sports -> R.drawable.venue_cricket
                    turf.visualSeed % 6 == 1 || turf.visualSeed % 6 == 4 -> R.drawable.venue_cricket
                    turf.visualSeed % 6 == 5 -> R.drawable.venue_badminton
                    else -> R.drawable.venue_football
                }
                val request = remember(photos[page]) {
                    ImageRequest.Builder(context)
                        .data(photos[page])
                        .crossfade(300)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = "${turf.name} photo ${page + 1} of ${photos.size}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = { Image(painterResource(fallbackRes), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) },
                    error = { Image(painterResource(fallbackRes), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink.copy(.2f), Color.Transparent, Ink.copy(.75f)))))
            Surface(Modifier.align(Alignment.TopStart).padding(12.dp), color = Ink.copy(.8f), shape = RoundedCornerShape(10.dp)) {
                Text(if (turf.isIndoor) "Indoor arena" else "Outdoor arena", Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Ink.copy(.65f), CircleShape)) {
                Icon(if (turf.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    if (turf.isFavorite) "Remove ${turf.name} from favorites" else "Save ${turf.name}", tint = if (turf.isFavorite) PulseLavender else Color.White)
            }
            if (photos.size > 1) {
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp).semantics { contentDescription = "Photo ${pager.currentPage + 1} of ${photos.size}" }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(photos.size) { index ->
                        val selected = pager.currentPage == index
                        val width by animateDpAsState(if (selected) 20.dp else 6.dp, label = "photo indicator")
                        Box(Modifier.width(width).height(6.dp).background(if (selected) PulseLavender else Color.White.copy(.65f), CircleShape))
                    }
                }
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(turf.name, Modifier.weight(1f), fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Default.Star, null, Modifier.size(16.dp), tint = Orange)
                Text(" ${turf.rating}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
            Text("${turf.area}, ${turf.city} · ${turf.distanceKm} km", color = TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(turf.sports.joinToString(" · ") { it.label }, color = PulseLavender, style = MaterialTheme.typography.labelSmall)
            HorizontalDivider(Modifier.padding(top = 5.dp), color = Line)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("₹${turf.pricePerHour}", fontFamily = AppFont, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text("per hour", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onOpen, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = PulsePurple.copy(.25f), contentColor = PulseLavender)) {
                    Text("View slots")
                }
            }
        }
    }
}
