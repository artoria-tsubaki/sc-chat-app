pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://developer.huawei.com/repo/") { content { includeGroupByRegex("com\\.huawei(\\..*)?") } }
    }
}
rootProject.name = "SCChat"
include(":app")
