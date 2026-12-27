package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    windowClass: ZpwWindowClass,
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    BackHandler(onBack = callbacks.onBackClick)

    if (!data.isAdmin) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.primaryBackground)
                .statusBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color(0xFFFF7A7A), modifier = Modifier.size(40.dp))
                    Text("Admin Access Denied", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    Text("Only the single locked ZindaPakWatch Admin (ddgo4763@gmail.com) can access the Admin Dashboard.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    Button(onClick = callbacks.onBackClick, colors = ButtonDefaults.buttonColors(containerColor = colors.emerald), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Return")
                    }
                }
            }
        }
        return
    }

    var selectedSection by rememberSaveable { mutableStateOf(AdminSection.OVERVIEW) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val isExpanded = windowClass == ZpwWindowClass.Expanded
    val isMedium = windowClass == ZpwWindowClass.Medium

    val contentPane: @Composable (Modifier) -> Unit = { contentMod ->
        Column(
            modifier = contentMod
                .fillMaxSize()
                .background(colors.primaryBackground)
        ) {
            // Top Bar
            Surface(
                color = colors.secondarySurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isExpanded && !isMedium) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("admin_drawer_toggle")
                            ) {
                                Icon(Icons.Outlined.Menu, contentDescription = "Open Admin Menu", tint = colors.primaryText)
                            }
                        }
                        IconButton(onClick = callbacks.onBackClick, modifier = Modifier.testTag("admin_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                        }
                        Column {
                            Text(selectedSection.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text("ZindaPakWatch · ${data.activeRole.displayName}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.emerald.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "${data.adminPolicy.seatsUsed}/1 Admin",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.hairlineBorder)

            // Active Section Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isExpanded) 24.dp else 14.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 1200.dp)) {
                    when (selectedSection) {
                        AdminSection.OVERVIEW -> AdminOverviewSection(
                            data = data,
                            callbacks = callbacks,
                            isWide = isExpanded || isMedium,
                            onJumpToSection = { selectedSection = it }
                        )
                        AdminSection.MOVIE_STUDIO -> AdminMovieStudioSection(data = data, callbacks = callbacks)
                        AdminSection.MOVIES -> AdminMoviesSection(data = data, callbacks = callbacks)
                        AdminSection.SHORTS -> AdminShortsManagementSection(data = data, callbacks = callbacks)
                        AdminSection.CREATORS -> AdminCreatorsManagementSection(data = data)
                        AdminSection.USERS -> AdminUsersSection(data = data, callbacks = callbacks)
                        AdminSection.COMMUNITY -> AdminCommunityOverviewSection(data = data)
                        AdminSection.REPORTS -> AdminReportsModerationSection(data = data, callbacks = callbacks)
                        AdminSection.AI_AGENTS -> AdminAiAgentsSection(data = data, callbacks = callbacks)
                        AdminSection.STREAMING -> AdminStreamingSection(data = data, callbacks = callbacks)
                        AdminSection.DATABASE -> AdminDatabaseHealthSection(data = data, callbacks = callbacks)
                        AdminSection.STORAGE -> AdminStorageManagementSection(data = data, callbacks = callbacks)
                        AdminSection.DOWNLOADS -> AdminDownloadsSection(data = data, callbacks = callbacks)
                        AdminSection.DEVICES -> AdminDevicesSection(data = data)
                        AdminSection.SECURITY -> AdminSecuritySection(data = data)
                        AdminSection.NOTIFICATIONS -> AdminNotificationsSection(data = data, callbacks = callbacks)
                        AdminSection.SOCIAL_PAGES -> AdminSocialPagesSection(data = data, callbacks = callbacks)
                        AdminSection.ANALYTICS -> AdminAnalyticsSection(data = data)
                        AdminSection.ADMIN_ACCOUNTS -> AdminRolesAndLogsSection(data = data, callbacks = callbacks)
                        AdminSection.AUDIT_LOGS -> AdminRolesAndLogsSection(data = data, callbacks = callbacks)
                        AdminSection.SETTINGS -> AdminSettingsSection(data = data, callbacks = callbacks)
                    }
                }
                Spacer(modifier = Modifier.size(32.dp))
            }
        }
    }

    if (isExpanded) {
        // Desktop: Full permanent sidebar
        Row(modifier = modifier.fillMaxSize()) {
            Surface(
                color = colors.secondarySurface,
                modifier = Modifier
                    .width(240.dp)
                    .fillMaxHeight()
                    .statusBarsPadding()
            ) {
                AdminSidebarList(
                    selected = selectedSection,
                    onSelect = { selectedSection = it }
                )
            }
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.hairlineBorder))
            contentPane(Modifier.weight(1f))
        }
    } else if (isMedium) {
        // Tablet: Adaptive rail
        Row(modifier = modifier.fillMaxSize()) {
            NavigationRail(
                containerColor = colors.secondarySurface,
                modifier = Modifier.fillMaxHeight().statusBarsPadding()
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdminSection.entries.forEach { sec ->
                        NavigationRailItem(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = sec },
                            icon = { Icon(sec.icon, contentDescription = sec.title) },
                            label = { Text(sec.shortTitle, maxLines = 1) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.emeraldGlow,
                                selectedTextColor = colors.emeraldGlow,
                                indicatorColor = colors.emerald.copy(alpha = 0.25f)
                            )
                        )
                    }
                }
            }
            contentPane(Modifier.weight(1f))
        }
    } else {
        // Mobile: Collapsible navigation drawer
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = colors.secondarySurface) {
                    Column(modifier = Modifier.statusBarsPadding().verticalScroll(rememberScrollState())) {
                        AdminSidebarList(
                            selected = selectedSection,
                            onSelect = { sec ->
                                selectedSection = sec
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            },
            modifier = modifier
        ) {
            contentPane(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun AdminSidebarList(
    selected: AdminSection,
    onSelect: (AdminSection) -> Unit
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "ZindaPakWatch ADMIN",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.emeraldGlow,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
        HorizontalDivider(color = colors.hairlineBorder)
        AdminSection.entries.forEach { sec ->
            val isSelected = selected == sec
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) colors.emerald.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { onSelect(sec) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("admin_nav_${sec.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = sec.icon,
                    contentDescription = null,
                    tint = if (isSelected) colors.emeraldGlow else colors.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = sec.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                    color = if (isSelected) colors.primaryText else colors.secondaryText,
                    maxLines = 1
                )
            }
        }
    }
}
