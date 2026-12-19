package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.racing.EventCatalog
import com.example.racing.MissionCategory
import com.example.racing.MissionManager
import com.example.racing.MissionStatus
import com.example.racing.MissionUiItem
import com.example.racing.RaceEventDef
import com.example.racing.RaceMode
import com.example.systems.AppScreen
import com.example.systems.CareerEventsTab
import com.example.systems.GameUiState
import com.example.systems.GameViewModel
import com.example.ui.components.CarbonSurfacePanel
import com.example.ui.components.ForzaPanelShape
import com.example.ui.components.MotorsportSectionBackdrop
import com.example.ui.components.MotorsportSectionHeader
import com.example.ui.components.themedFilterChipBorder
import com.example.ui.components.themedFilterChipColors
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import com.example.vehicles.VehicleCatalog

@Composable
fun CareerEventsScreen(uiState: GameUiState, viewModel: GameViewModel) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }

    val c = rdColors
    val save = uiState.saveData
    var selectedMode by remember { mutableStateOf<RaceMode?>(null) }
    var selectedCategory by remember { mutableStateOf<MissionCategory?>(null) }
    var showCareerMissions by remember { mutableStateOf(true) }

    val missionItems = remember(save) { MissionManager.getMissionItems(save) }
    var inspectedMissionId by remember {
        mutableStateOf(
            save.activeMissionId
                ?: missionItems.firstOrNull { it.status == MissionStatus.COMPLETED || it.status == MissionStatus.AVAILABLE }?.def?.id
                ?: missionItems.first().def.id
        )
    }

    val filteredEvents = EventCatalog.allEvents.filter { ev ->
        (selectedMode == null || ev.mode == selectedMode) &&
            (selectedCategory == null || ev.category == selectedCategory)
    }
    var inspectedEvent by remember(filteredEvents) {
        mutableStateOf(filteredEvents.firstOrNull() ?: EventCatalog.allEvents.first())
    }

    val backdropRes = R.drawable.ic_app_emblem_1797358375999

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 460.dp || maxWidth < 860.dp

        MotorsportSectionBackdrop(
            drawableRes = backdropRes,
            contentDescription = "Motorsport Career & Racing Backdrop",
            accentGlow = c.bgGlow
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = if (isCompact) 6.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            CarbonSurfacePanel(accentColor = c.panelBorder, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (isCompact) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = c.racingRed,
                            shape = ForzaPanelShape,
                            border = BorderStroke(1.dp, c.panelBorder)
                        ) {
                            IconButton(onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        }
                        Icon(
                            imageVector = if (uiState.careerEventsTab == CareerEventsTab.RACING_EVENTS) Icons.Filled.EmojiEvents else Icons.Filled.Flag,
                            contentDescription = null,
                            tint = c.amber,
                            modifier = Modifier.size(if (isCompact) 18.dp else 22.dp)
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "MOTORSPORT EVENTS & CAREER",
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Driver Level ${save.playerLevel} • ${save.completedEventIds.size}/${EventCatalog.allEvents.size} Completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = c.amber, modifier = Modifier.size(16.dp))
                        Text(
                            "${save.coins} DC",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = BarlowCondensedFamily),
                            color = c.amber,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            CarbonSurfacePanel(accentColor = c.panelBorder, alpha = 0.88f) {
                TabRow(
                    selectedTabIndex = uiState.careerEventsTab.ordinal,
                    containerColor = Color.Transparent,
                    contentColor = c.amber
                ) {
                    CareerEventsTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            CareerEventsTab.RACING_EVENTS -> Icons.Filled.EmojiEvents
                            CareerEventsTab.CAREER_TIERS -> Icons.Filled.Flag
                            CareerEventsTab.CHALLENGES -> Icons.Filled.MilitaryTech
                        }
                        if (isCompact) {
                            Tab(
                                selected = uiState.careerEventsTab == tab,
                                onClick = { viewModel.setCareerEventsTab(tab) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Tab(
                                selected = uiState.careerEventsTab == tab,
                                onClick = { viewModel.setCareerEventsTab(tab) },
                                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                            )
                        }
                    }
                }
            }

            when (uiState.careerEventsTab) {
                CareerEventsTab.CHALLENGES -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { MotorsportSectionHeader("Daily Driving Challenges", "Earn instant bonus Drive Coins & XP", c.amber) }
                        items(viewModel.dailyChallenges) { ch ->
                            val claimed = save.claimedDailyChallengeIds.contains(ch.id)
                            CarbonSurfacePanel(accentColor = if (claimed) c.emerald else c.panelBorder) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = if (claimed) c.emerald else c.amber, modifier = Modifier.size(26.dp))
                                        Column {
                                            Text(ch.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                            Text("${ch.description} • +${ch.rewardCoins} DC • +${ch.rewardXp} XP", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.claimDailyChallenge(ch) },
                                        enabled = !claimed,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = c.amber,
                                            contentColor = c.textOnBrightAccent,
                                            disabledContainerColor = c.cardSubsurface,
                                            disabledContentColor = c.textDim
                                        ),
                                        border = BorderStroke(1.dp, if (claimed) c.panelBorder else c.amber),
                                        shape = ForzaPanelShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(
                                            if (claimed) "Claimed" else "Claim",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                CareerEventsTab.CAREER_TIERS, CareerEventsTab.RACING_EVENTS -> {
                    val isCareerMissionMode = uiState.careerEventsTab == CareerEventsTab.CAREER_TIERS && showCareerMissions
                    if (uiState.careerEventsTab == CareerEventsTab.CAREER_TIERS) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = showCareerMissions,
                                    onClick = { showCareerMissions = true },
                                    colors = themedFilterChipColors(),
                                    border = themedFilterChipBorder(showCareerMissions),
                                    label = { Text("Career Missions (${missionItems.count { it.status == MissionStatus.CLAIMED }}/${missionItems.size})") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = !showCareerMissions,
                                    onClick = { showCareerMissions = false },
                                    colors = themedFilterChipColors(),
                                    border = themedFilterChipBorder(!showCareerMissions),
                                    label = { Text("Event Tiers") }
                                )
                            }
                            if (!showCareerMissions) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        colors = themedFilterChipColors(),
                                        border = themedFilterChipBorder(selectedCategory == null),
                                        label = { Text("All Tiers") }
                                    )
                                }
                                items(MissionCategory.entries) { cat ->
                                    val isSel = selectedCategory == cat
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { selectedCategory = cat },
                                        colors = themedFilterChipColors(),
                                        border = themedFilterChipBorder(isSel),
                                        label = { Text(cat.displayName) }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedMode == null,
                                    onClick = { selectedMode = null },
                                    colors = themedFilterChipColors(),
                                    border = themedFilterChipBorder(selectedMode == null),
                                    label = { Text("All Modes") }
                                )
                            }
                            items(RaceMode.entries) { mode ->
                                val isSel = selectedMode == mode
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedMode = mode },
                                    colors = themedFilterChipColors(),
                                    border = themedFilterChipBorder(isSel),
                                    label = { Text(mode.displayName) }
                                )
                            }
                        }
                    }

                    if (isCareerMissionMode) {
                        val selectedMission = missionItems.firstOrNull { it.def.id == inspectedMissionId } ?: missionItems.first()
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier.weight(1.05f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
                            ) {
                                items(missionItems, key = { it.def.id }) { item ->
                                    val selected = item.def.id == selectedMission.def.id
                                    val borderCol = when {
                                        selected -> c.amber
                                        item.status == MissionStatus.COMPLETED || item.status == MissionStatus.CLAIMED -> c.emerald.copy(alpha = 0.7f)
                                        item.status == MissionStatus.ACTIVE -> c.amber.copy(alpha = 0.75f)
                                        else -> c.panelBorder
                                    }
                                    Surface(
                                        color = if (selected) c.surfaceElevated else c.panelBg,
                                        shape = ForzaPanelShape,
                                        border = BorderStroke(1.dp, borderCol),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (item.status == MissionStatus.LOCKED) 0.60f else 1f)
                                            .testTag("mission_card_${item.def.id}")
                                            .clickable {
                                                viewModel.playClickSfx()
                                                inspectedMissionId = item.def.id
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(if (isCompact) 10.dp else 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (item.status == MissionStatus.LOCKED) {
                                                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = c.textDim, modifier = Modifier.size(12.dp))
                                                    }
                                                    Text(
                                                        "MISSION ${item.def.order} • ${item.status.label}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = when (item.status) {
                                                            MissionStatus.COMPLETED, MissionStatus.CLAIMED -> c.emerald
                                                            MissionStatus.ACTIVE, MissionStatus.AVAILABLE -> c.amber
                                                            MissionStatus.LOCKED -> c.textDim
                                                        },
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Text(
                                                    "+${item.def.rewardCoins} DC • +${item.def.rewardXp} XP",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                                                    color = c.amber
                                                )
                                            }
                                            Text(
                                                item.def.title,
                                                style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                                color = c.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(c.track)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(item.progressFraction)
                                                        .fillMaxHeight()
                                                        .background(
                                                            if (item.status == MissionStatus.COMPLETED || item.status == MissionStatus.CLAIMED) c.emerald else c.amber
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MissionDetailPanel(
                                item = selectedMission,
                                ownedVehicleIds = save.ownedVehicles.map { it.vehicleId }.toSet(),
                                isCompact = isCompact,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                onStart = { viewModel.startMission(selectedMission.def.id) },
                                onResume = { viewModel.continueGame() },
                                onAbandon = { viewModel.abandonActiveMission() },
                                onClaim = { viewModel.claimMissionReward(selectedMission.def.id) }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier.weight(1.05f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
                            ) {
                                items(filteredEvents) { ev ->
                                    val selected = inspectedEvent.id == ev.id
                                    val completed = save.completedEventIds.contains(ev.id)
                                    val unlocked = save.playerLevel >= ev.requiredLevel
                                    Surface(
                                        color = if (selected) c.surfaceElevated else c.panelBg,
                                        shape = ForzaPanelShape,
                                        border = BorderStroke(1.dp, when {
                                            selected -> c.amber
                                            completed -> c.emerald.copy(alpha = 0.7f)
                                            else -> c.panelBorder
                                        }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (unlocked) 1f else 0.60f)
                                            .clickable {
                                                viewModel.playClickSfx()
                                                inspectedEvent = ev
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(if (isCompact) 10.dp else 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${ev.mode.displayName} • ${ev.region.displayName}", style = MaterialTheme.typography.labelSmall, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(ev.title, style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${ev.difficulty.label} • +${ev.rewardCoins} DC", style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily), color = c.amber, maxLines = 1)
                                            }
                                            when {
                                                completed -> Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = c.emerald)
                                                !unlocked -> Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = c.textDim)
                                                else -> Icon(Icons.Filled.Flag, contentDescription = "Available", tint = c.amber)
                                            }
                                        }
                                    }
                                }
                            }

                            val ev = inspectedEvent
                            val unlocked = save.playerLevel >= ev.requiredLevel
                            val best = save.personalBestTimesSec[ev.id]
                            CarbonSurfacePanel(
                                accentColor = c.panelBorder,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(if (isCompact) 10.dp else 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
                                    ) {
                                        MotorsportSectionHeader(ev.title, "${ev.category.displayName} • ${ev.mode.displayName}", c.amber)
                                        Text(ev.description, style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = c.textDim)

                                        Surface(
                                            color = c.cardSubsurface,
                                            shape = ForzaPanelShape,
                                            border = BorderStroke(1.dp, c.panelBorder),
                                            modifier = Modifier.fillMaxWidth().height(if (isCompact) 76.dp else 120.dp)
                                        ) {
                                            TrackPreviewCanvas(ev, c.racingRed, c.amber, c.emerald, c.textPrimary, Modifier.fillMaxSize().padding(if (isCompact) 8.dp else 12.dp))
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            EventDetailPill("Difficulty", ev.difficulty.label, c.amber)
                                            EventDetailPill("Opponents", if (ev.opponentCount == 0) "Solo" else "${ev.opponentCount} AI", c.textPrimary)
                                            EventDetailPill("Entry", if (ev.entryFeeCoins == 0) "Free" else "${ev.entryFeeCoins} DC", c.textPrimary)
                                            EventDetailPill("Reward", "+${ev.rewardCoins} DC", c.amber)
                                        }
                                        if (best != null) {
                                            Text("Personal Best: %.2fs".format(best), style = MaterialTheme.typography.labelMedium.copy(fontFamily = BarlowCondensedFamily), color = c.emerald)
                                        }
                                    }

                                    Button(
                                        onClick = { viewModel.startEvent(ev) },
                                        enabled = unlocked,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = c.amber,
                                            contentColor = c.textOnBrightAccent,
                                            disabledContainerColor = c.bgMain,
                                            disabledContentColor = c.textDim
                                        ),
                                        border = BorderStroke(1.dp, if (unlocked) c.amber else c.panelBorder),
                                        shape = ForzaPanelShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (isCompact) 48.dp else 52.dp)
                                            .alpha(if (unlocked) 1f else 0.60f)
                                            .testTag("start_${ev.id}")
                                    ) {
                                        Icon(
                                            if (unlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = if (unlocked) c.textOnBrightAccent else c.textDim
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (unlocked) "START RACE" else "UNLOCKS AT LEVEL ${ev.requiredLevel}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionDetailPanel(
    item: MissionUiItem,
    ownedVehicleIds: Set<String>,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onAbandon: () -> Unit,
    onClaim: () -> Unit
) {
    val c = rdColors
    val def = item.def
    val rewardCarSpec = def.rewardCarId?.let { id -> runCatching { VehicleCatalog.byId(id) }.getOrNull() }
    val carAlreadyOwned = def.rewardCarId != null && ownedVehicleIds.contains(def.rewardCarId)

    CarbonSurfacePanel(accentColor = c.panelBorder, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(if (isCompact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotorsportSectionHeader(
                    "Mission ${def.order}: ${def.title}",
                    "Status: ${item.status.label}",
                    when (item.status) {
                        MissionStatus.COMPLETED, MissionStatus.CLAIMED -> c.emerald
                        MissionStatus.ACTIVE, MissionStatus.AVAILABLE -> c.amber
                        MissionStatus.LOCKED -> c.textDim
                    }
                )
                Text(
                    def.description,
                    style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = c.textDim
                )

                Surface(
                    color = c.cardSubsurface,
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.panelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("PROGRESS", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Text(
                                item.formattedProgress(),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily),
                                color = c.amber
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(c.track)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.progressFraction)
                                    .fillMaxHeight()
                                    .background(
                                        if (item.status == MissionStatus.COMPLETED || item.status == MissionStatus.CLAIMED) c.emerald else c.amber
                                    )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EventDetailPill("Drive Coins", "+${def.rewardCoins} DC", c.amber)
                    EventDetailPill("Driver XP", "+${def.rewardXp} XP", c.textPrimary)
                    if (rewardCarSpec != null) {
                        EventDetailPill(
                            if (carAlreadyOwned) "Owned Car Bonus" else "Bonus Car",
                            if (carAlreadyOwned) "+${def.duplicateCarBonusCoins} DC" else rewardCarSpec.name,
                            c.emerald
                        )
                    }
                }
            }

            when (item.status) {
                MissionStatus.COMPLETED -> {
                    Button(
                        onClick = onClaim,
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompact) 48.dp else 52.dp)
                            .testTag("claim_mission_${def.id}")
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("CLAIM REWARD", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                MissionStatus.ACTIVE -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                            shape = ForzaPanelShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("resume_mission_${def.id}")
                        ) {
                            Text("DRIVE MISSION", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onAbandon,
                            colors = ButtonDefaults.buttonColors(containerColor = c.racingRed, contentColor = Color.White),
                            shape = ForzaPanelShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("PAUSE", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                MissionStatus.AVAILABLE -> {
                    Button(
                        onClick = onStart,
                        colors = ButtonDefaults.buttonColors(containerColor = c.amber, contentColor = c.textOnBrightAccent),
                        shape = ForzaPanelShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompact) 48.dp else 52.dp)
                            .testTag("start_mission_${def.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("START MISSION", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                MissionStatus.CLAIMED -> {
                    Surface(
                        color = c.cardSubsurface,
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, c.emerald),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("REWARD CLAIMED", style = MaterialTheme.typography.titleSmall, color = c.emerald, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                MissionStatus.LOCKED -> {
                    Surface(
                        color = c.bgDeep,
                        shape = ForzaPanelShape,
                        border = BorderStroke(1.dp, c.panelBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).alpha(0.60f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = c.textDim, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("COMPLETE PREVIOUS MISSION", style = MaterialTheme.typography.labelLarge, color = c.textDim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDetailPill(label: String, value: String, color: Color) {
    val c = rdColors
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = BarlowCondensedFamily), color = color)
    }
}

@Composable
private fun TrackPreviewCanvas(
    event: RaceEventDef,
    red: Color,
    cyan: Color,
    emerald: Color,
    gold: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pts = event.checkpoints
        if (pts.size < 2) return@Canvas
        val minX = pts.minOf { it.first }
        val maxX = pts.maxOf { it.first }.coerceAtLeast(minX + 1f)
        val minZ = pts.minOf { it.second }
        val maxZ = pts.maxOf { it.second }.coerceAtLeast(minZ + 1f)
        val spanX = (maxX - minX).coerceAtLeast(10f)
        val spanZ = (maxZ - minZ).coerceAtLeast(10f)

        fun mapPt(p: Pair<Float, Float>): Offset {
            val nx = (p.first - minX) / spanX
            val nz = (p.second - minZ) / spanZ
            return Offset(nx * size.width, size.height - nz * size.height)
        }

        val path = Path().apply {
            pts.forEachIndexed { idx, p ->
                val o = mapPt(p)
                if (idx == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
            }
        }
        drawPath(path, red.copy(alpha = 0.25f), style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, cyan, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(emerald, radius = 7f, center = mapPt(pts.first()))
        drawCircle(gold, radius = 7f, center = mapPt(pts.last()))
    }
}
