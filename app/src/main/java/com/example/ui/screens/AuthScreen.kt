package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.AdminPolicyDoc
import com.example.ui.components.ZpwLogoLockup
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding

@Composable
fun AuthScreen(
    windowClass: ZpwWindowClass,
    isBusy: Boolean,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    currentUserEmail: String,
    adminPolicy: AdminPolicyDoc,
    canNavigateBack: Boolean,
    onBackClick: () -> Unit,
    onGoogleSignIn: (asAdminAttempt: Boolean) -> Unit,
    onAppleSignIn: () -> Unit,
    onClaimAdminSeat: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalZpwMotion.current
    val hPadding = horizontalContentPadding(windowClass)
    val isWide = windowClass == ZpwWindowClass.Expanded || windowClass == ZpwWindowClass.Medium
    var isAdminTab by rememberSaveable { mutableStateOf(false) }
    var activeLegalDialog by rememberSaveable { mutableStateOf<String?>(null) }

    if (canNavigateBack) {
        BackHandler(onBack = onBackClick)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZpwAuthPalette.Background)
    ) {
        // Atmospheric cinema backdrop + subtle emerald glass lighting
        Image(
            painter = painterResource(id = R.drawable.img_hero_showcase),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.20f
        )
        ZpwAuthAmbientBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x88050706),
                            Color(0xCC050706),
                            Color(0xEE050706)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPadding, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (canNavigateBack) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isWide) 980.dp else 460.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = ZpwAuthPalette.PrimaryText
                        )
                    }
                }
            }

            if (isWide) {
                // Split-screen luxury desktop & tablet layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 980.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        ZpwLogoLockup(markSize = 40.dp, fontSize = 22.sp, compact = false)
                        Text(
                            text = if (isAdminTab) "Administrator Access" else "Your Entertainment.\nYour World.",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 42.sp
                            ),
                            color = ZpwAuthPalette.PrimaryText
                        )
                        Text(
                            text = if (isAdminTab) {
                                "Securely manage and monitor the ZindaPakWatch platform with verified role-based access."
                            } else {
                                "Discover movies, watch Shorts, and connect with creators — all in one place."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZpwAuthPalette.SecondaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ZpwAuthFeatureHighlights()
                    }

                    Column(
                        modifier = Modifier.widthIn(min = 380.dp, max = 440.dp).weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AuthCardBody(
                            isAdminTab = isAdminTab,
                            isBusy = isBusy,
                            isSignedIn = isSignedIn,
                            isAdmin = isAdmin,
                            currentUserEmail = currentUserEmail,
                            adminPolicy = adminPolicy,
                            reducedMotion = !motion.isMotionActive,
                            showHeaderBrand = false,
                            showCompactFeatures = false,
                            onToggleTab = { isAdminTab = it },
                            onGoogleSignIn = onGoogleSignIn,
                            onAppleSignIn = onAppleSignIn,
                            onClaimAdminSeat = onClaimAdminSeat,
                            onOpenAdminConsole = onOpenAdminConsole
                        )
                        AuthCompactFooter(
                            onOpenTerms = { activeLegalDialog = "terms" },
                            onOpenPrivacy = { activeLegalDialog = "privacy" }
                        )
                    }
                }
            } else {
                // Refined mobile-first centered glass card + compact footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    AuthCardBody(
                        isAdminTab = isAdminTab,
                        isBusy = isBusy,
                        isSignedIn = isSignedIn,
                        isAdmin = isAdmin,
                        currentUserEmail = currentUserEmail,
                        adminPolicy = adminPolicy,
                        reducedMotion = !motion.isMotionActive,
                        showHeaderBrand = true,
                        showCompactFeatures = true,
                        onToggleTab = { isAdminTab = it },
                        onGoogleSignIn = onGoogleSignIn,
                        onAppleSignIn = onAppleSignIn,
                        onClaimAdminSeat = onClaimAdminSeat,
                        onOpenAdminConsole = onOpenAdminConsole
                    )
                    AuthCompactFooter(
                        onOpenTerms = { activeLegalDialog = "terms" },
                        onOpenPrivacy = { activeLegalDialog = "privacy" }
                    )
                }
            }
        }
    }

    when (activeLegalDialog) {
        "terms" -> ZpwLegalInfoDialog(
            title = "Terms of Service",
            body = "By signing in to ZindaPakWatch, you agree to stream only authorised content, respect community safety guidelines in Shorts and Group Rooms, and follow copyright permissions for uploaded audio and media. Administrator access is strictly restricted to the verified platform owner.",
            onDismiss = { activeLegalDialog = null }
        )
        "privacy" -> ZpwLegalInfoDialog(
            title = "Privacy Policy",
            body = "ZindaPakWatch requests only essential sign-in identity fields (account identifier, email address, display name, and permitted profile photo). Private keys and OAuth secrets are never stored in the app. Sessions persist securely and can be revoked by signing out at any time.",
            onDismiss = { activeLegalDialog = null }
        )
    }
}

@Composable
private fun AuthCardBody(
    isAdminTab: Boolean,
    isBusy: Boolean,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    currentUserEmail: String,
    adminPolicy: AdminPolicyDoc,
    reducedMotion: Boolean,
    showHeaderBrand: Boolean,
    showCompactFeatures: Boolean,
    onToggleTab: (Boolean) -> Unit,
    onGoogleSignIn: (asAdminAttempt: Boolean) -> Unit,
    onAppleSignIn: () -> Unit,
    onClaimAdminSeat: () -> Unit,
    onOpenAdminConsole: () -> Unit
) {
    val cardBorder = if (isAdminTab) {
        ZpwAuthPalette.EmeraldAccent.copy(alpha = 0.45f)
    } else {
        ZpwAuthPalette.GlassBorder
    }

    ZpwAuthGlassCard(
        borderColor = cardBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showHeaderBrand) {
                ZpwLogoLockup(markSize = 34.dp, fontSize = 18.sp, compact = true)
            }

            ZpwAuthSegmentedSwitcher(
                isAdminSelected = isAdminTab,
                reducedMotion = reducedMotion,
                onSelectAdmin = onToggleTab
            )

            AnimatedContent(
                targetState = isAdminTab,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val dir = if (targetState) 1 else -1
                        (fadeIn() + slideInHorizontally { it / 6 * dir }) togetherWith
                            (fadeOut() + slideOutHorizontally { -it / 6 * dir })
                    }
                },
                label = "auth_mode_panel"
            ) { adminMode ->
                if (!adminMode) {
                    ViewerAuthPanel(
                        isBusy = isBusy,
                        showCompactFeatures = showCompactFeatures,
                        onGoogleSignIn = { onGoogleSignIn(false) },
                        onAppleSignIn = onAppleSignIn
                    )
                } else {
                    AdminAuthPanel(
                        isBusy = isBusy,
                        isSignedIn = isSignedIn,
                        isAdmin = isAdmin,
                        currentUserEmail = currentUserEmail,
                        adminPolicy = adminPolicy,
                        onGoogleSignIn = { onGoogleSignIn(true) },
                        onAppleSignIn = onAppleSignIn,
                        onClaimAdminSeat = onClaimAdminSeat,
                        onOpenAdminConsole = onOpenAdminConsole
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerAuthPanel(
    isBusy: Boolean,
    showCompactFeatures: Boolean,
    onGoogleSignIn: () -> Unit,
    onAppleSignIn: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Your Entertainment. Your World.",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ZpwAuthPalette.PrimaryText
            )
            Text(
                text = "Discover movies, watch Shorts, and connect with creators — all in one place.",
                style = MaterialTheme.typography.bodySmall,
                color = ZpwAuthPalette.SecondaryText
            )
        }

        if (isBusy) {
            AuthConnectingBanner()
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ZpwGoogleOAuthButton(
                label = stringResource(R.string.auth_continue_google),
                isBusy = isBusy,
                testTag = "auth_google_button",
                onClick = onGoogleSignIn
            )
            ZpwAppleOAuthButton(
                label = stringResource(R.string.auth_continue_apple),
                isBusy = isBusy,
                testTag = "auth_apple_button",
                onClick = onAppleSignIn
            )
        }

        if (showCompactFeatures) {
            HorizontalDivider(color = ZpwAuthPalette.GlassBorder.copy(alpha = 0.65f))
            ZpwAuthFeatureHighlights()
        }

        Text(
            text = "Sign in once for persistent access across app restarts. Apple Sign-In uses Firebase OAuth when configured.",
            style = MaterialTheme.typography.labelSmall,
            color = ZpwAuthPalette.SecondaryText.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AdminAuthPanel(
    isBusy: Boolean,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    currentUserEmail: String,
    adminPolicy: AdminPolicyDoc,
    onGoogleSignIn: () -> Unit,
    onAppleSignIn: () -> Unit,
    onClaimAdminSeat: () -> Unit,
    onOpenAdminConsole: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_admin_policy_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ZpwAuthPalette.EmeraldPrimary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = ZpwAuthPalette.EmeraldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Administrator Access",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ZpwAuthPalette.PrimaryText
                    )
                    Text(
                        text = "Backend-verified single owner",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZpwAuthPalette.EmeraldAccent
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ZpwAuthPalette.EmeraldPrimary.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, ZpwAuthPalette.EmeraldAccent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = if (isSignedIn) "${adminPolicy.seatsUsed}/1 Seat" else "1/1 Policy",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ZpwAuthPalette.PrimaryText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Text(
            text = "Securely manage and monitor the ZindaPakWatch platform.",
            style = MaterialTheme.typography.bodySmall,
            color = ZpwAuthPalette.SecondaryText
        )

        if (isBusy) {
            AuthConnectingBanner()
        }

        HorizontalDivider(color = ZpwAuthPalette.GlassBorder.copy(alpha = 0.65f))

        when {
            isSignedIn && isAdmin -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = ZpwAuthPalette.EmeraldAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Verified Admin: $currentUserEmail",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ZpwAuthPalette.EmeraldAccent
                    )
                }
                Button(
                    onClick = onOpenAdminConsole,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZpwAuthPalette.EmeraldPrimary,
                        contentColor = ZpwAuthPalette.PrimaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("auth_open_admin_console_button")
                ) {
                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Admin Control Centre", fontWeight = FontWeight.Bold)
                }
            }

            isSignedIn && AdminPolicyDoc.isAllowedAdminEmail(currentUserEmail) -> {
                Text(
                    text = "Signed in as $currentUserEmail. Verify your backend role to lock Admin access (1/1).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZpwAuthPalette.SecondaryText
                )
                Button(
                    onClick = onClaimAdminSeat,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZpwAuthPalette.EmeraldPrimary,
                        contentColor = ZpwAuthPalette.PrimaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("auth_claim_admin_seat_button")
                ) {
                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.auth_admin_claim_seat), fontWeight = FontWeight.Bold)
                }
            }

            isSignedIn -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x334A1D1D),
                    border = BorderStroke(1.dp, ZpwAuthPalette.ErrorTint.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = ZpwAuthPalette.ErrorTint, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Administrator access denied for $currentUserEmail. This workspace is locked to the verified owner (${AdminPolicyDoc.LOCKED_ADMIN_EMAIL}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFB4B4)
                        )
                    }
                }
            }

            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ZpwGoogleOAuthButton(
                        label = stringResource(R.string.auth_admin_google_cta),
                        isBusy = isBusy,
                        testTag = "auth_admin_google_button",
                        onClick = onGoogleSignIn
                    )
                    ZpwAppleOAuthButton(
                        label = stringResource(R.string.auth_continue_apple),
                        isBusy = isBusy,
                        testTag = "auth_admin_apple_button",
                        onClick = onAppleSignIn
                    )
                }
            }
        }

        Text(
            text = "Only backend-verified administrator accounts can enter the Control Centre. Google or Apple sign-in alone never grants Admin privileges.",
            style = MaterialTheme.typography.labelSmall,
            color = ZpwAuthPalette.SecondaryText.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun AuthConnectingBanner() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ZpwAuthPalette.EmeraldPrimary.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, ZpwAuthPalette.EmeraldAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_connecting_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = ZpwAuthPalette.EmeraldAccent,
                strokeWidth = 2.dp
            )
            Text(
                text = "Connecting to ZindaPakWatch...",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ZpwAuthPalette.EmeraldAccent
            )
        }
    }
}

@Composable
private fun AuthCompactFooter(
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
            .testTag("auth_creator_credit"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.brand_creator_credit),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = ZpwAuthPalette.SecondaryText,
            textAlign = TextAlign.Center
        )
        Text(
            text = "© 2026–2027 ZindaPakWatch. All rights reserved.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = ZpwAuthPalette.SecondaryText.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Terms of Service",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ZpwAuthPalette.EmeraldAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenTerms)
                    .padding(horizontal = 8.dp, vertical = 14.dp)
                    .testTag("auth_terms_link")
            )
            Text("·", color = ZpwAuthPalette.SecondaryText)
            Text(
                text = "Privacy Policy",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ZpwAuthPalette.EmeraldAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenPrivacy)
                    .padding(horizontal = 8.dp, vertical = 14.dp)
                    .testTag("auth_privacy_link")
            )
        }
    }
}
