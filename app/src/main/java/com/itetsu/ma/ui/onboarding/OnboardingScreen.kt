package com.itetsu.ma.ui.onboarding

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itetsu.ma.R
import com.itetsu.ma.core.model.SettingsValidator
import com.itetsu.ma.core.util.openSystemSetting
import com.itetsu.ma.engine.SessionService
import com.itetsu.ma.engine.SetupVerificationStatus
import com.itetsu.ma.engine.setupRequirements
import com.itetsu.ma.engine.hasUsageAccess
import com.itetsu.ma.ma
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.components.MaRing
import com.itetsu.ma.ui.theme.LocalMaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageChoices(locale: String, select: (String) -> Unit) {
    val languageNames = listOf(
        R.string.settings_language_system, R.string.language_en, R.string.language_zh,
        R.string.language_fr, R.string.language_es, R.string.language_ru, R.string.language_ar,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsValidator.locales.zip(languageNames).forEach { (tag, label) ->
            FilterChip(selected = locale == tag, onClick = { select(tag) }, label = { Text(stringResource(label)) })
        }
    }
}

@Composable
fun OnboardingScreen(locale: String, changeLocale: (String) -> Unit, finish: () -> Unit) {
    val pager = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var requirements by remember { mutableStateOf(setupRequirements(context)) }
    var usage by remember { mutableStateOf(hasUsageAccess(context)) }
    val verification by context.ma.setupVerification.collectAsStateWithLifecycle()
    LaunchedEffect(verification) {
        if (verification == SetupVerificationStatus.READY_TO_LEAVE) SessionService.goHomeForSetup(context)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        requirements = setupRequirements(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        requirements = setupRequirements(context)
        usage = hasUsageAccess(context)
        if (!requirements.granted && context.ma.setupVerification.value == SetupVerificationStatus.PASSED) {
            context.ma.setupVerification.value = SetupVerificationStatus.NOT_STARTED
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.End) {
            if (pager.currentPage != 3) TextButton(onClick = { scope.launch { pager.animateScrollToPage(3) } }) {
                Text(stringResource(R.string.onboarding_skip_intro))
            }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            when (page) {
                0 -> MaPage(stringResource(R.string.onboarding_welcome_title)) {
                    MaRing(0.93f, LocalMaColors.current.accent, 120.dp, false) {
                        WelcomeRingLabel()
                    }
                    Text(stringResource(R.string.onboarding_welcome_body))
                }
                1 -> MaPage(stringResource(R.string.onboarding_principles)) {
                    val colors = LocalMaColors.current
                    listOf(R.string.onboarding_point1, R.string.onboarding_point2, R.string.onboarding_point3).forEach {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.padding(top = 9.dp).size(6.dp).background(colors.accent, CircleShape))
                            Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                2 -> MaPage(stringResource(R.string.onboarding_language_title)) {
                    Text(stringResource(R.string.onboarding_language_body))
                    LanguageChoices(locale, changeLocale)
                }
                else -> MaPage(stringResource(R.string.onboarding_permission_title)) {
                    Text(stringResource(R.string.onboarding_permissions_required))
                    PermissionCard(R.string.onboarding_permission_notif, R.string.onboarding_permission_notif_body, requirements.notifications) {
                        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else context.openSystemSetting(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    }
                    if (!requirements.notifications) TextButton(onClick = {
                        context.openSystemSetting(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    }) { Text(stringResource(R.string.settings_notifications)) }
                    PermissionCard(R.string.onboarding_permission_usage, R.string.onboarding_permission_usage_body, usage) {
                        context.openSystemSetting(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                    }
                    PermissionCard(R.string.onboarding_permission_overlay, R.string.onboarding_permission_overlay_body, requirements.overlay) {
                        context.openSystemSetting(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true)
                    }
                    if (Build.VERSION.SDK_INT >= 31) {
                        PermissionCard(R.string.settings_exact_alarm, R.string.onboarding_exact_alarm_body, requirements.exactAlarm) {
                            context.openSystemSetting(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, true)
                        }
                    }
                    MaCard {
                        Text(stringResource(R.string.onboarding_background_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.onboarding_background_battery))
                        TextButton(onClick = { context.openSystemSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true) }) {
                            Text(stringResource(R.string.onboarding_background_settings))
                        }
                        Text(stringResource(when (verification) {
                            SetupVerificationStatus.RUNNING, SetupVerificationStatus.READY_TO_LEAVE ->
                                R.string.onboarding_background_running
                            SetupVerificationStatus.PASSED -> R.string.onboarding_background_passed
                            SetupVerificationStatus.FAILED -> R.string.onboarding_background_failed
                            SetupVerificationStatus.NOT_STARTED -> R.string.onboarding_background_instructions
                        }))
                        if (verification != SetupVerificationStatus.PASSED) {
                            Button(
                                enabled = requirements.granted && !verification.inProgress,
                                onClick = { SessionService.verifySetup(context) },
                            ) { Text(stringResource(R.string.onboarding_background_test)) }
                        }
                    }
                }
            }
        }
        Button(
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 52.dp),
            enabled = pager.currentPage != 3 || requirements.canFinish(verification),
            onClick = {
                if (pager.currentPage == 3) {
                    requirements = setupRequirements(context)
                    if (requirements.canFinish(context.ma.setupVerification.value)) finish()
                } else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
        ) { Text(stringResource(if (pager.currentPage == 3) R.string.onboarding_finish else R.string.common_next)) }
        if (pager.currentPage == 3) Text(
            stringResource(R.string.about_by), Modifier.padding(20.dp), style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun WelcomeRingLabel() {
    val label = stringResource(R.string.app_name)
    val style = MaterialTheme.typography.titleLarge
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val fontSize = remember(label, style, density, measurer) {
        val bounds = with(density) { Constraints(maxWidth = 88.dp.roundToPx(), maxHeight = 42.dp.roundToPx()) }
        var size = 22
        while (size > 8 && measurer.measure(
                label, style.copy(fontSize = size.sp, lineHeight = size.sp),
                softWrap = false, maxLines = 1, constraints = bounds,
            ).hasVisualOverflow
        ) size--
        size.sp
    }
    Text(label, modifier = Modifier.widthIn(max = 88.dp), textAlign = TextAlign.Center,
        style = style.copy(fontSize = fontSize, lineHeight = fontSize), softWrap = false, maxLines = 1)
}

@Composable
fun PermissionCard(title: Int, body: Int, granted: Boolean, request: () -> Unit) {
    MaCard {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(body))
        Text(stringResource(if (granted) R.string.permissions_granted else R.string.permissions_ungranted))
        if (!granted) TextButton(onClick = request) { Text(stringResource(R.string.common_allow)) }
    }
}
