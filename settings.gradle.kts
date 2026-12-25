pluginManagement {
    repositories {
        // 官方仓库优先（与已缓存元数据一致，避免镜像缺包导致反复超时），国内镜像作为兜底
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.aliyun.com/repository/public")
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 限定 Google 仓库仅解析 Android / Google 相关分组，避免无效网络查询
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        maven("https://maven.aliyun.com/repository/public")
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "MagPlay"
// 共享核心层（模型、工具、librqbit 引擎桥接、持久化仓库）
include(":shared")
// 跨平台 Miuix Liquid Glass 界面层
include(":composeApp")
// Android 薄宿主入口模块
include(":androidApp")
