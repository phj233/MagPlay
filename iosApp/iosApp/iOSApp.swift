import ComposeApp
import Network
import SwiftUI

// 监听 iOS 网络路径切换并防抖 1.5s 通知引擎重同步，对齐 Android NetworkCallback 行为
private final class NetworkPathMonitor {
    private let monitor = NWPathMonitor()
    private let queue = DispatchQueue(label: "top.phj233.magplay.network-monitor")
    private var lastNetworkKey: String?
    private var pendingSync: DispatchWorkItem?

    func start() {
        monitor.pathUpdateHandler = { [weak self] path in
            guard let self else { return }
            let transport: String
            if path.status != .satisfied {
                transport = "none"
            } else if path.usesInterfaceType(.wifi) {
                transport = "wifi"
            } else if path.usesInterfaceType(.cellular) {
                transport = "cell"
            } else if path.usesInterfaceType(.wiredEthernet) {
                transport = "eth"
            } else {
                transport = "other"
            }
            let key = "\(path.status):\(transport):\(path.isExpensive):\(path.isConstrained)"
            // 仅在网络连接已满足且相对于上一次状态发生变化时触发重同步
            if let previous = self.lastNetworkKey, previous != key, path.status == .satisfied {
                self.pendingSync?.cancel()
                let work = DispatchWorkItem {
                    MainViewControllerKt.notifyNetworkChanged()
                }
                self.pendingSync = work
                self.queue.asyncAfter(deadline: .now() + 1.5, execute: work)
            }
            self.lastNetworkKey = key
        }
        monitor.start(queue: queue)
    }

    deinit {
        pendingSync?.cancel()
        monitor.cancel()
    }
}

// iOS 应用入口，直接承载 Compose Multiplatform 导出的 Liquid Glass 界面
@main
struct iOSApp: App {
    private let networkMonitor = NetworkPathMonitor()

    init() {
        networkMonitor.start()
    }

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
