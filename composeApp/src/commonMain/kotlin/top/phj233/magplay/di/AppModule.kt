package top.phj233.magplay.di

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import top.phj233.magplay.ui.state.DownloadsViewModel
import top.phj233.magplay.ui.state.EngineSessionController
import top.phj233.magplay.ui.state.HistoryViewModel
import top.phj233.magplay.ui.state.MagnetViewModel
import top.phj233.magplay.ui.state.SettingsViewModel

val appModules = listOf(
    sharedModule,
    module {
        single { EngineSessionController(get(), get(), get()) }
        viewModelOf(::MagnetViewModel)
        viewModelOf(::HistoryViewModel)
        viewModelOf(::DownloadsViewModel)
        viewModelOf(::SettingsViewModel)
    },
)
