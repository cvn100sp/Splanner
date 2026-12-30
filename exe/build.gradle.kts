
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose") version "1.13.0"
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}


val cppDir = layout.projectDirectory.dir("src/main/cpp").asFile
val cppBuildDir = File(cppDir, "build")
val windowsHelloDll = File(cppBuildDir, "Release/windowshello.dll")
val windowsSearchProviderDll =
    File(cppBuildDir, "winrtSearchProvider/Release/SplannerSearchProvider.dll")

val isWindows = System.getProperty("os.name")
    .startsWith("Windows", ignoreCase = true)

// Конфигурация CMake
val configureWindowsHello by tasks.registering(Exec::class) {
    onlyIf { isWindows }

    workingDir(cppDir)

    commandLine(
        "cmake",
        "-S", ".",
        "-B", "build",
        "-A", "x64"
    )

    inputs.files(fileTree(cppDir) {
        exclude("build/**")
    })

    outputs.file(File(cppBuildDir, "CMakeCache.txt"))
}

// Компиляция C++
val buildWindowsHello by tasks.registering(Exec::class) {
    onlyIf { isWindows }

    dependsOn(configureWindowsHello)
    workingDir(cppDir)

    commandLine(
        "cmake",
        "--build", "build",
        "--config", "Release",
        "--target", "windowshello", "SplannerSearchProvider"
    )

    inputs.files(fileTree(cppDir) {
        exclude("build/**")
    })

    outputs.file(windowsHelloDll)
    outputs.file(windowsSearchProviderDll)
}

// DLL Resources
val generatedNativeResources =
    layout.buildDirectory.dir("generated/nativeResources")

sourceSets {
    main {
        resources.srcDir(generatedNativeResources)
    }
}

val copyWindowsNativeDlls by tasks.registering(Copy::class) {
    dependsOn(buildWindowsHello)

    from(windowsHelloDll)
    from(windowsSearchProviderDll)

    into(
        generatedNativeResources.map {
            it.dir("windows-x64")
        }
    )
}

// autotests
tasks.named("processResources") {
    if (isWindows) {
        dependsOn(copyWindowsNativeDlls)
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.components.resources)
    implementation(compose.materialIconsExtended)
    implementation(compose.material3)
    implementation("com.materialkolor:material-kolor-material3:6.1.0")
    implementation(compose.animation)
    implementation("io.github.willena:sqlite-jdbc:3.53.4.0")
    implementation("com.github.PreetJagani:Notification4J:v1.0.4")
    implementation("org.jetbrains.androidx.navigation:navigation-compose:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("net.java.dev.jna:jna:5.19.1")
    implementation("io.github.alexzhirkevich:compottie:2.4.0")
}

compose.desktop {
    application {
        mainClass = "com.windows.splanner.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe)

            packageName = "Splanner"
            packageVersion = "2.4.3"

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

tasks.register("runExe") {
    group = "distribution"
    description = "Builds and launches the Windows EXE installer."

    dependsOn("packageExe")

    doLast {
        val binariesDir = layout.buildDirectory
            .dir("compose/binaries")
            .get()
            .asFile

        val installer = binariesDir.walkTopDown()
            .filter {
                val path = it.absolutePath.replace('\\', '/')
                it.isFile &&
                    it.extension.equals("exe", ignoreCase = true) &&
                    !path.contains("/main/app/")
            }
            .maxByOrNull { it.lastModified() }
            ?: error("Windows EXE installer not found in $binariesDir")

        logger.lifecycle("Launching installer: ${installer.absolutePath}")
	
	    ProcessBuilder("winget","uninstall","Splanner").start().waitFor()
        ProcessBuilder(installer.absolutePath)
            .directory(installer.parentFile)
            .start().waitFor()
    }
}
