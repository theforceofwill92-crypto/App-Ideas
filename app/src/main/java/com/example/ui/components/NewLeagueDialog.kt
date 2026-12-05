package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CommissionerArchetype
import com.example.model.CommissionerBackground
import com.example.model.SportType
import com.example.ui.screens.NewGameSetupScreen

@Composable
fun NewLeagueDialog(
    onDismiss: () -> Unit,
    onCreateLeague: (name: String, sport: SportType, background: CommissionerBackground) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NewGameSetupScreen(
            onDismiss = onDismiss,
            onOpenHallOfCommissioners = {},
            onCreateLeague = { config ->
                val bg = when (config.commissionerArchetype) {
                    CommissionerArchetype.MEDIA_MOGUL -> CommissionerBackground.MARKETING_MAVEN
                    CommissionerArchetype.LABOR_DIPLOMAT -> CommissionerBackground.FORMER_LEGEND
                    CommissionerArchetype.INTEGRITY_TRADITIONALIST -> CommissionerBackground.ANTITRUST_ATTORNEY
                }
                onCreateLeague(config.leagueName, config.sportType, bg)
            }
        )
    }
}
