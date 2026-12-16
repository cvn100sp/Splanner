
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose") version "1.8.0"
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.components.resources)
    implementation(compose.materialIconsExtended)
    implementation(compose.material3)
    implementation(compose.animation)

    implementation("com.github.PreetJagani:Notification4J:v1.0.4")
    implementation("org.jetbrains.androidx.navigation:navigation-compose:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("net.java.dev.jna:jna:5.19.1")
}

compose.desktop {
    application {
        mainClass = "com.windows.splanner.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe)

            packageName = "Splanner"
            packageVersion = "2.0.0"

            includeAllModules = true

            windows {
                menuGroup = "Splanner"
                shortcut = true
                perUserInstall = true
                iconFile.set(project.file("src/main/resources/mipmap/ic_launcher.ico"))
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.windows.resources"
    generateResClass = always
}
