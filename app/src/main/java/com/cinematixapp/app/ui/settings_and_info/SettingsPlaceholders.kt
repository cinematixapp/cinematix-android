package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPlaceholderScreen(titleRes: Int, onBack: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(titleRes), color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(CupIcons.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = CinematixBackground
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.settings_page_soon, stringResource(titleRes)), color = Color.Gray)
            }
        }
    }
}

@Composable
fun DeviceManagementScreen(onBack: () -> Unit) = SettingsPlaceholderScreen(R.string.settings_devices, onBack)

@Composable
fun ContactUsScreen(onBack: () -> Unit) = SettingsPlaceholderScreen(R.string.settings_contact_us, onBack)
