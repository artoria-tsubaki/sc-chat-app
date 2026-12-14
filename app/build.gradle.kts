import org.jetbrains.kotlin.gradle.dsl.JvmTarget

buildscript {
    if (file("agconnect-services.json").isFile) {
        repositories { google(); mavenCentral(); maven("https://developer.huawei.com/repo/") }
        dependencies { classpath("com.huawei.agconnect:agcp:1.9.1.301") }
    }
}
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val huawei = file("agconnect-services.json").isFile
if (huawei) apply(plugin = "com.huawei.agconnect")

android {
    namespace = "app.scchat.shell"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        applicationId = providers.gradleProperty("scChatApplicationId").getOrElse("app.scchat.shell")
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    sourceSets["main"].apply {
        java.srcDir(if (huawei) "src/huawei/java" else "src/local/java")
    }
    if (huawei) listOf("debug", "release").forEach {
        sourceSets[it].manifest.srcFile("src/huawei/AndroidManifest.xml")
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
dependencies {
    if (huawei) implementation("com.huawei.hms:push:6.13.0.300")
}
