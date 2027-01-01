package com.pixxelight.satmeasure.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

object GlobalToastManager {
    private val _toastState = MutableStateFlow(ToastState())
    val toastState: StateFlow<ToastState> = _toastState.asStateFlow()

    private val _topBannerState = MutableStateFlow(TopBannerState())
    val topBannerState: StateFlow<TopBannerState> = _topBannerState.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var toastJob: Job? = null
    private var topBannerJob: Job? = null

    fun showToast(
        message: String,
        icon: ImageVector = Icons.Default.Info,
        durationMillis: Long = 3000L
    ) {
        if (message.isBlank()) return
        _toastState.value = ToastState(
            isVisible = true,
            message = message,
            icon = icon,
            durationMillis = durationMillis
        )
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(durationMillis.milliseconds)
            dismissToast()
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        toastJob = null
        _toastState.value = _toastState.value.copy(isVisible = false)
    }

    /**
     * Shows the expandable top notification pill anchored to the Home screen's Menu button.
     * Pass [durationMillis] = null to keep it visible until the user taps it or presses the close (X) icon.
     */
    fun showTopBanner(
        title: String,
        subtitle: String? = null,
        icon: ImageVector = Icons.Default.Notifications,
        durationMillis: Long? = null,
        isFreeOnlyPromo: Boolean = false,
        onClick: () -> Unit = {}
    ) {
        if (title.isBlank()) return
        _topBannerState.value = TopBannerState(
            isVisible = true,
            title = title,
            subtitle = subtitle,
            icon = icon,
            isFreeOnlyPromo = isFreeOnlyPromo,
            onClick = onClick
        )
        topBannerJob?.cancel()
        if (durationMillis != null) {
            topBannerJob = scope.launch {
                delay(durationMillis.milliseconds)
                dismissTopBanner()
            }
        }
    }

    fun dismissFreeOnlyTopBanner() {
        val current = _topBannerState.value
        if (current.isVisible && current.isFreeOnlyPromo) {
            dismissTopBanner()
        }
    }

    fun dismissTopBanner() {
        topBannerJob?.cancel()
        topBannerJob = null
        _topBannerState.value = _topBannerState.value.copy(isVisible = false)
    }
}

data class ToastState(
    val isVisible: Boolean = false,
    val message: String = "",
    val icon: ImageVector = Icons.Default.Info,
    val durationMillis: Long = 3000L
)

data class TopBannerState(
    val isVisible: Boolean = false,
    val title: String = "",
    val subtitle: String? = null,
    val icon: ImageVector = Icons.Default.Notifications,
    val isFreeOnlyPromo: Boolean = false,
    val onClick: () -> Unit = {}
)
