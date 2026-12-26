package com.veruxen.orbing.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 のバックスタックに積む画面キー */
sealed interface Route : NavKey {
    @Serializable data object Main : Route
    @Serializable data object EventDetail : Route
    @Serializable data class EventForm(val mode: String) : Route
    @Serializable data object Templates : Route
    @Serializable data object Search : Route
    @Serializable data object CalendarDetail : Route
    @Serializable data object SharingConfig : Route
    @Serializable data object ShareManage : Route
    @Serializable data object CalendarCreator : Route
    @Serializable data object CalendarAdder : Route
    @Serializable data object Config : Route
    @Serializable data object SetAlarms : Route
}
