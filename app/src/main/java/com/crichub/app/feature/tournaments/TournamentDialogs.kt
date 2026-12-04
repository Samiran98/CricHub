package com.crichub.app.feature.tournaments

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.common.LocationHelper
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.SelectablePlayingFormats
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

enum class TournamentQuickFilter(val label: String) {
    ALL("All"),
    NEARBY("Nearby"),
    REGISTRATION_OPEN("Registration Open"),
    LIVE("Live"),
    UPCOMING("Upcoming"),
}

enum class TournamentSortOption(val label: String) {
    RECOMMENDED("Recommended"),
    NEAREST("Nearest first"),
    HIGHEST_PRIZE("Highest prize"),
    LOWEST_FEE("Lowest fee"),
}

@Composable
fun TournamentLocationDistanceDialog(
    currentRegion: String,
    selectedRadiusKm: Int?,
    onSelectLocation: (region: String, lat: Double?, lon: Double?) -> Unit,
    onSelectRadiusKm: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    var customCity by remember(currentRegion) { mutableStateOf(currentRegion) }
    var isDetecting by remember { mutableStateOf(false) }
    val isGpsEnabled = remember { LocationHelper.isLocationEnabled(context) }

    val detectGps: () -> Unit = {
        scope.launch {
            isDetecting = true
            val result = LocationHelper.fetchCurrentLocation(context)
            isDetecting = false
            result.fold(
                onSuccess = { info ->
                    customCity = info.regionName
                    onSelectLocation(info.regionName, info.latitude, info.longitude)
                    if (selectedRadiusKm == null) onSelectRadiusKm(50)
                    Toast.makeText(context, "Location updated to ${info.regionName}", Toast.LENGTH_SHORT).show()
                },
                onFailure = { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Unable to fetch GPS location", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) detectGps()
    }

    val presets = listOf(
        "Kolkata, WB",
        "Tamluk, WB",
        "Howrah, WB",
        "Pune, MH",
        "Bengaluru, KA",
        "Jaipur, RJ",
        "Kochi, KL",
    )
    val radiusOptions: List<Pair<Int?, String>> = listOf(
        null to "Any",
        10 to "10 km",
        25 to "25 km",
        50 to "50 km",
        100 to "100 km",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Discovery location & radius",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            DismissFocusContainer {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!isGpsEnabled) {
                        Button(
                            onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(CricHubIcons.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enable GPS in Settings")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (LocationHelper.hasLocationPermission(context)) {
                                    detectGps()
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    )
                                }
                            },
                            enabled = !isDetecting,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isDetecting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(CricHubIcons.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isDetecting) "Detecting GPS..." else "Use current GPS location")
                        }
                    }

                    Text(
                        text = "Distance radius",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        radiusOptions.forEach { (km, label) ->
                            FilterChip(
                                selected = selectedRadiusKm == km,
                                onClick = { onSelectRadiusKm(km) },
                                label = { Text(label) },
                            )
                        }
                    }

                    Text(
                        text = "Popular cricket hubs",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = currentRegion.equals(preset, ignoreCase = true),
                                onClick = {
                                    customCity = preset
                                    onSelectLocation(preset, null, null)
                                    onDismiss()
                                },
                                label = { Text(preset) },
                            )
                        }
                    }

                    CricHubOutlinedTextField(
                        value = customCity,
                        onValueChange = { customCity = it },
                        label = { Text("Custom city or ground area") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = customCity.trim()
                    if (clean.isNotBlank()) {
                        onSelectLocation(clean, null, null)
                    }
                    onDismiss()
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentFilterBottomSheet(
    quickFilter: TournamentQuickFilter,
    filterStatusCompleted: Boolean,
    selectedRadiusKm: Int?,
    sortOption: TournamentSortOption,
    filterPlayingFormat: PlayingFormat?,
    filterBallType: BallType?,
    filterFormat: TournamentFormat?,
    filterCategory: TournamentCategory?,
    filterMaxFeeInput: String,
    onSelectQuickFilter: (TournamentQuickFilter) -> Unit,
    onToggleCompleted: (Boolean) -> Unit,
    onSelectRadiusKm: (Int?) -> Unit,
    onSelectSortOption: (TournamentSortOption) -> Unit,
    onSelectPlayingFormat: (PlayingFormat?) -> Unit,
    onSelectBallType: (BallType?) -> Unit,
    onSelectFormat: (TournamentFormat?) -> Unit,
    onSelectCategory: (TournamentCategory?) -> Unit,
    onMaxFeeInputChange: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = "Filter & sort tournaments",
                    onDismiss = onDismiss,
                )

                Text("Sort by", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = sortOption == option,
                            onClick = { onSelectSortOption(option) },
                            label = { Text(option.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("Status", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentQuickFilter.entries.forEach { chip ->
                        FilterChip(
                            selected = !filterStatusCompleted && quickFilter == chip,
                            onClick = {
                                onToggleCompleted(false)
                                onSelectQuickFilter(chip)
                            },
                            label = { Text(chip.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                    FilterChip(
                        selected = filterStatusCompleted,
                        onClick = { onToggleCompleted(!filterStatusCompleted) },
                        label = { Text("Completed") },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }

                Text("Distance", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(null to "Any", 10 to "Within 10 km", 25 to "Within 25 km", 50 to "Within 50 km", 100 to "Within 100 km")
                        .forEach { (km, label) ->
                            FilterChip(
                                selected = selectedRadiusKm == km,
                                onClick = { onSelectRadiusKm(km) },
                                label = { Text(label) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                }

                Text(stringResource(R.string.playing_format_label), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filterPlayingFormat == null,
                        onClick = { onSelectPlayingFormat(null) },
                        label = { Text(stringResource(R.string.playing_format_all)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("filter_sheet_playing_format_all"),
                    )
                    SelectablePlayingFormats.forEach { pf ->
                        FilterChip(
                            selected = filterPlayingFormat == pf,
                            onClick = { onSelectPlayingFormat(if (filterPlayingFormat == pf) null else pf) },
                            label = { Text(playingFormatDisplayName(context, pf)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_sheet_playing_format_${pf.name.lowercase()}"),
                        )
                    }
                }

                Text("Ball type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BallType.entries.forEach { b ->
                        FilterChip(
                            selected = filterBallType == b,
                            onClick = { onSelectBallType(if (filterBallType == b) null else b) },
                            label = { Text(b.displayName) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("Competition format", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentFormat.entries.forEach { f ->
                        FilterChip(
                            selected = filterFormat == f,
                            onClick = { onSelectFormat(if (filterFormat == f) null else f) },
                            label = { Text(f.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentCategory.entries.forEach { c ->
                        FilterChip(
                            selected = filterCategory == c,
                            onClick = { onSelectCategory(if (filterCategory == c) null else c) },
                            label = { Text(c.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                CricHubOutlinedTextField(
                    value = filterMaxFeeInput,
                    onValueChange = { onMaxFeeInputChange(it.filter { ch -> ch.isDigit() }) },
                    label = { Text("Maximum entry fee (₹)") },
                    placeholder = { Text("Any fee") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onResetAll,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Reset all")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Apply")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
