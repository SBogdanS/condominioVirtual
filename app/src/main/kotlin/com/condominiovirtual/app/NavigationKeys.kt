package com.condominiovirtual.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object LoginRoute : NavKey

@Serializable data object HomeRoute : NavKey

@Serializable data object AssistantChatRoute : NavKey

@Serializable data object AvisosRoute : NavKey
