package com.crichub.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.crichub.app.R
import com.crichub.app.core.common.AdministrativeBlock
import com.crichub.app.core.common.AdministrativeDistrict
import com.crichub.app.core.common.AdministrativeState
import com.crichub.app.core.common.AppLocationState
import com.crichub.app.core.common.IndianAdministrativeLocations
import com.crichub.app.ui.theme.CricHubThemeTokens

private enum class ManualLocationStep {
    STATE,
    DISTRICT,
    BLOCK,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationBottomSheet(
    locationState: AppLocationState,
    onUpdateLocation: () -> Unit,
    onRequestPermission: () -> Unit,
    onEnableLocationServices: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSelectManualLocation: (
        state: String,
        district: String,
        block: String,
        latitude: Double?,
        longitude: Double?,
    ) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val lifecycleOwner = LocalLifecycleOwner.current

    var isManualMode by rememberSaveable { mutableStateOf(false) }
    var manualStepName by rememberSaveable { mutableStateOf(ManualLocationStep.DISTRICT.name) }
    var selectedStateName by rememberSaveable { mutableStateOf(IndianAdministrativeLocations.DEFAULT_STATE_NAME) }
    var selectedDistrictName by rememberSaveable { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var attemptedGpsOrPerm by remember { mutableStateOf(false) }
    var autoFallbackBanner by remember { mutableStateOf<String?>(null) }

    val manualStep = ManualLocationStep.entries.firstOrNull { it.name == manualStepName }
        ?: ManualLocationStep.DISTRICT

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Automatically offer manual selection if permission is denied or GPS fails after an attempt.
    LaunchedEffect(locationState.errorMessage, locationState.isDetecting) {
        val err = locationState.errorMessage
        if (attemptedGpsOrPerm && !locationState.isDetecting && !err.isNullOrBlank()) {
            autoFallbackBanner = err
            manualStepName = ManualLocationStep.DISTRICT.name
            searchQuery = ""
            isManualMode = true
            attemptedGpsOrPerm = false
        }
    }

    val primaryLocalityText = when {
        locationState.isDetecting -> stringResource(R.string.location_sheet_detecting)
        locationState.localityName.isNotBlank() -> locationState.localityName
        !locationState.hasPermission -> stringResource(R.string.location_sheet_permission_needed)
        !locationState.isLocationEnabled -> stringResource(R.string.location_sheet_services_off)
        else -> stringResource(R.string.location_sheet_not_set)
    }

    val secondaryDistrictState = if (!locationState.isDetecting) {
        locationState.districtAndState.trim()
    } else {
        ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DismissFocusContainer {
            if (isManualMode) {
                ManualLocationPickerBody(
                    step = manualStep,
                    selectedStateName = selectedStateName,
                    selectedDistrictName = selectedDistrictName,
                    searchQuery = searchQuery,
                    fallbackMessage = autoFallbackBanner,
                    onSearchQueryChange = { searchQuery = it },
                    onBack = {
                        searchQuery = ""
                        when (manualStep) {
                            ManualLocationStep.STATE -> {
                                manualStepName = ManualLocationStep.DISTRICT.name
                            }
                            ManualLocationStep.DISTRICT -> {
                                isManualMode = false
                            }
                            ManualLocationStep.BLOCK -> {
                                manualStepName = ManualLocationStep.DISTRICT.name
                            }
                        }
                    },
                    onSelectStep = { nextStep ->
                        searchQuery = ""
                        manualStepName = nextStep.name
                    },
                    onSelectState = { state ->
                        selectedStateName = state.name
                        selectedDistrictName = ""
                        searchQuery = ""
                        manualStepName = ManualLocationStep.DISTRICT.name
                    },
                    onSelectDistrict = { district ->
                        selectedDistrictName = district.name
                        searchQuery = ""
                        manualStepName = ManualLocationStep.BLOCK.name
                    },
                    onSelectBlock = { state, district, block ->
                        onSelectManualLocation(
                            state.name,
                            district.name,
                            block.name,
                            block.latitude ?: district.latitude,
                            block.longitude ?: district.longitude,
                        )
                        onDismiss()
                    },
                    onDismiss = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CricHubBottomSheetHeader(
                        title = stringResource(R.string.location_sheet_title),
                        onDismiss = onDismiss,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.location_sheet_benefit_line),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Surface(
                        shape = CircleShape,
                        color = semantic.mintTint,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (locationState.isDetecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = CricHubIcons.Pin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = primaryLocalityText,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("location_sheet_locality"),
                        )
                        if (secondaryDistrictState.isNotBlank()) {
                            Text(
                                text = secondaryDistrictState,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("location_sheet_district_state"),
                            )
                        }
                        val errorText = locationState.errorMessage
                        if (!errorText.isNullOrBlank() && !locationState.isDetecting) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.wicketBg,
                                border = BorderStroke(1.dp, semantic.wicketBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .testTag("location_sheet_error"),
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.wicket,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Primary GPS / Permission button
                    when {
                        !locationState.hasPermission -> {
                            Button(
                                onClick = {
                                    attemptedGpsOrPerm = true
                                    onRequestPermission()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("location_sheet_primary_button"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Pin,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.location_sheet_grant_permission),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }

                        !locationState.isLocationEnabled -> {
                            Button(
                                onClick = {
                                    attemptedGpsOrPerm = true
                                    onEnableLocationServices()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("location_sheet_primary_button"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Pin,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.location_sheet_enable_services),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }

                        else -> {
                            Button(
                                onClick = {
                                    attemptedGpsOrPerm = true
                                    onUpdateLocation()
                                },
                                enabled = !locationState.isDetecting,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("location_sheet_primary_button"),
                            ) {
                                if (locationState.isDetecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.location_sheet_detecting),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                } else {
                                    Icon(
                                        imageVector = CricHubIcons.Pin,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.location_sheet_update_gps),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary manual location fallback button
                    OutlinedButton(
                        onClick = {
                            autoFallbackBanner = null
                            searchQuery = ""
                            manualStepName = ManualLocationStep.DISTRICT.name
                            isManualMode = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("location_sheet_manual_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.location_sheet_choose_manually),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualLocationPickerBody(
    step: ManualLocationStep,
    selectedStateName: String,
    selectedDistrictName: String,
    searchQuery: String,
    fallbackMessage: String?,
    onSearchQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onSelectStep: (ManualLocationStep) -> Unit,
    onSelectState: (AdministrativeState) -> Unit,
    onSelectDistrict: (AdministrativeDistrict) -> Unit,
    onSelectBlock: (
        state: AdministrativeState,
        district: AdministrativeDistrict,
        block: AdministrativeBlock,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val selectedState = remember(selectedStateName) {
        IndianAdministrativeLocations.findState(selectedStateName)
    }
    val selectedDistrict = remember(selectedState, selectedDistrictName) {
        selectedState.districts.firstOrNull {
            it.name.equals(selectedDistrictName, ignoreCase = true)
        } ?: selectedState.districts.first()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header with Back button + Title + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("location_manual_back_button"),
            ) {
                Icon(
                    imageVector = CricHubIcons.ChevronLeft,
                    contentDescription = stringResource(R.string.location_sheet_back_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.location_sheet_manual_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sheet_close_button"),
            ) {
                Icon(
                    imageVector = CricHubIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!fallbackMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.warningBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_manual_fallback_banner"),
            ) {
                Text(
                    text = stringResource(R.string.location_sheet_gps_unavailable_hint),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = semantic.warningInk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        // Breadcrumb chips: State > District > Block
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = step == ManualLocationStep.STATE,
                onClick = { onSelectStep(ManualLocationStep.STATE) },
                label = {
                    Text(
                        text = "${stringResource(R.string.location_sheet_state_label)}: ${selectedState.name}",
                        maxLines = 1,
                    )
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("location_chip_state"),
            )
            FilterChip(
                selected = step == ManualLocationStep.DISTRICT,
                onClick = { onSelectStep(ManualLocationStep.DISTRICT) },
                label = {
                    Text(
                        text = if (selectedDistrictName.isNotBlank()) {
                            selectedDistrict.name
                        } else {
                            stringResource(R.string.location_sheet_district_label)
                        },
                        maxLines = 1,
                    )
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("location_chip_district"),
            )
            if (selectedDistrictName.isNotBlank()) {
                FilterChip(
                    selected = step == ManualLocationStep.BLOCK,
                    onClick = { onSelectStep(ManualLocationStep.BLOCK) },
                    label = {
                        Text(
                            text = stringResource(R.string.location_sheet_block_label),
                            maxLines = 1,
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("location_chip_block"),
                )
            }
        }

        val currentStepTitle = when (step) {
            ManualLocationStep.STATE -> stringResource(R.string.location_sheet_state_label)
            ManualLocationStep.DISTRICT -> stringResource(R.string.location_sheet_district_label)
            ManualLocationStep.BLOCK -> stringResource(R.string.location_sheet_block_label)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = currentStepTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (step == ManualLocationStep.DISTRICT) {
                TextButton(
                    onClick = { onSelectStep(ManualLocationStep.STATE) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("location_change_state_button"),
                ) {
                    Text(
                        text = stringResource(R.string.location_sheet_change_state),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        CricHubOutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(stringResource(R.string.location_sheet_search_hint)) },
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = CricHubIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = if (searchQuery.isNotBlank()) {
                {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Close,
                            contentDescription = stringResource(R.string.action_clear_input),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            } else null,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_manual_search_input"),
        )

        val statesFiltered = remember(searchQuery) {
            IndianAdministrativeLocations.filterStates(searchQuery)
        }
        val districtsFiltered = remember(selectedState, searchQuery) {
            IndianAdministrativeLocations.filterDistricts(selectedState, searchQuery)
        }
        val blocksFiltered = remember(selectedDistrict, searchQuery) {
            IndianAdministrativeLocations.filterBlocks(selectedDistrict, searchQuery)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 320.dp)
                .testTag("location_manual_list"),
        ) {
            when (step) {
                ManualLocationStep.STATE -> {
                    if (statesFiltered.isEmpty()) {
                        item { ManualLocationEmptyRow() }
                    } else {
                        items(statesFiltered, key = { it.name }) { state ->
                            ManualLocationListRow(
                                label = state.name,
                                secondary = if (state.name.equals(selectedState.name, ignoreCase = true)) {
                                    "${state.districts.size} districts"
                                } else null,
                                selected = state.name.equals(selectedState.name, ignoreCase = true),
                                onClick = { onSelectState(state) },
                                testTag = "location_state_${state.name}",
                            )
                        }
                    }
                }

                ManualLocationStep.DISTRICT -> {
                    if (districtsFiltered.isEmpty()) {
                        item { ManualLocationEmptyRow() }
                    } else {
                        items(districtsFiltered, key = { it.name }) { district ->
                            ManualLocationListRow(
                                label = district.name,
                                secondary = "${district.blocks.size} blocks",
                                selected = district.name.equals(selectedDistrictName, ignoreCase = true),
                                onClick = { onSelectDistrict(district) },
                                testTag = "location_district_${district.name}",
                            )
                        }
                    }
                }

                ManualLocationStep.BLOCK -> {
                    if (blocksFiltered.isEmpty()) {
                        item { ManualLocationEmptyRow() }
                    } else {
                        items(blocksFiltered, key = { it.name }) { block ->
                            ManualLocationListRow(
                                label = block.name,
                                secondary = "${selectedDistrict.name}, ${selectedState.name}",
                                selected = false,
                                onClick = { onSelectBlock(selectedState, selectedDistrict, block) },
                                testTag = "location_block_${block.name}",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualLocationListRow(
    label: String,
    secondary: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val semantic = CricHubThemeTokens.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 10.dp, vertical = 12.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                if (!secondary.isNullOrBlank()) {
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = if (selected) CricHubIcons.Check else CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
    }
}

@Composable
private fun ManualLocationEmptyRow() {
    Text(
        text = stringResource(R.string.location_sheet_no_results),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
    )
}
