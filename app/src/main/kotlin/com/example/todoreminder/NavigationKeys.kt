package com.example.todoreminder

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

@Serializable data class ReminderEditor(val reminderId: Int? = null) : NavKey
