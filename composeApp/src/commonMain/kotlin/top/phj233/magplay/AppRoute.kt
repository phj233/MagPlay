package top.phj233.magplay

/**
 * 一/二/三级页面导航路由栈。
 */
internal sealed interface AppRoute {
    data object Root : AppRoute
    data class ParseDetail(val magnetLink: String) : AppRoute
    data class DownloadDetail(val infoHash: String) : AppRoute
    data object TrackerManager : AppRoute
    data object EnginePerformance : AppRoute
    data object GlassAppearance : AppRoute
    data object PlayerSettings : AppRoute
    data object AboutEngine : AppRoute
    data class VideoPlayer(val infoHash: String, val fileIndex: Int) : AppRoute
}
