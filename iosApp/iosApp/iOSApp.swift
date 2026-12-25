import ComposeApp
import SwiftUI

// iOS 应用入口，直接承载 Compose Multiplatform 导出的 Liquid Glass 界面
@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .ignoresSafeArea()
                .onOpenURL { url in
                    MainViewControllerKt.handleIncomingUrl(url: url.absoluteString)
                }
        }
    }
}
