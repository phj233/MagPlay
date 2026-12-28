package top.phj233.magplay.di

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.serialization.json.Json
import org.koin.dsl.module
import top.phj233.magplay.data.HistoryRepository
import top.phj233.magplay.data.IpGeoRepository
import top.phj233.magplay.data.PlaybackProgressRepository
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.LibtorrentHttpEngine
import top.phj233.magplay.engine.TorrentEngine

val sharedModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }
    }
    single {
        HttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 60_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 60_000
            }
        }
    }
    single { HistoryRepository(get()) }
    single { IpGeoRepository(get(), get()) }
    single { PlaybackProgressRepository(get()) }
    single { TrackerRepository(get(), get()) }
    single { SettingsRepository(get()) }
    single<TorrentEngine> { LibtorrentHttpEngine(get(), get()) }
}
