import org.gradle.api.DefaultTask
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
}

abstract class CopyAndroidNativesTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val nativeJars: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fileSystemOperations: FileSystemOperations

    @get:Inject
    abstract val archiveOperations: ArchiveOperations

    @TaskAction
    fun copyNatives() {
        val targetRoot = outputDir.get().asFile
        val abis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        abis.forEach { abi ->
            targetRoot.resolve(abi).mkdirs()
        }
        nativeJars.files.forEach { jar ->
            val targetAbi = abis.firstOrNull { abi -> jar.name.contains("natives-$abi") }
            if (targetAbi != null) {
                fileSystemOperations.copy {
                    from(archiveOperations.zipTree(jar))
                    into(targetRoot.resolve(targetAbi))
                    include("*.so")
                }
            }
        }
    }
}

val natives: Configuration = configurations.create("natives") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

android {
    namespace = "net.mypapit.rempit"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "net.mypapit.rempit"
        minSdk = 29
        targetSdk = 37
        versionCode = 6
        versionName = "1.0.6"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Keep authoring inputs available for regeneration without shipping them.
    androidResources {
        ignoreAssetsPatterns.addAll(listOf(
            "tile.jpg", "tile.png", "tile2.jpg", "tile3.jpg", "tile4.jpg", "tile5.jpg", "tile6.jpg",
            "sea.png", "bike.jpg", "biketex.jpg", "bike.obj", "bike.mtl",
            "building.obj", "building.mtl", "building.png",
            "kapcai_125.png", "sport_250.png", "superbike_1000.png",
            "prop_boat.obj", "prop_flyover.obj", "prop_palm.obj", "prop_sign.obj",
            "prop.mtl", "prop_atlas.png"
        ))
    }

    packaging {
        jniLibs {
            // Compress universal APKs. Android extracts the device ABI at install time.
            useLegacyPackaging = true
        }
    }

    signingConfigs {
        // A public dummy key, for the playtest build only. Never sign a real release with it.
        create("playtest") {
            storeFile = file("playtest.keystore")
            storePassword = "playtest"
            keyAlias = "playtest"
            keyPassword = "playtest"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // The release build for phones that refuse debug APKs. It installs beside the real game.
        create("playtest") {
            initWith(getByName("release"))
            applicationIdSuffix = ".playtest"
            signingConfig = signingConfigs.getByName("playtest")
        }
    }
}

val gdxVersion = libs.versions.gdx.get()
val miniaudioVersion = libs.versions.gdxMiniaudio.get()

dependencies {
    implementation(project(":core"))
    implementation(libs.gdx.backend.android)
    implementation(libs.play.services.nearby)

    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-armeabi-v7a")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-x86_64")

    natives("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-armeabi-v7a")
    natives("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-x86_64")

    natives("com.badlogicgames.gdx:gdx-bullet-platform:$gdxVersion:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-bullet-platform:$gdxVersion:natives-armeabi-v7a")
    natives("com.badlogicgames.gdx:gdx-bullet-platform:$gdxVersion:natives-x86_64")

    natives("games.rednblack.miniaudio:gdx-miniaudio-platform:$miniaudioVersion:natives-arm64-v8a")
    natives("games.rednblack.miniaudio:gdx-miniaudio-platform:$miniaudioVersion:natives-armeabi-v7a")
    natives("games.rednblack.miniaudio:gdx-miniaudio-platform:$miniaudioVersion:natives-x86_64")
}

val copyAndroidNatives = tasks.register<CopyAndroidNativesTask>("copyAndroidNatives") {
    nativeJars.from(natives)
    outputDir.set(layout.buildDirectory.dir("generated/jniLibs"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            copyAndroidNatives,
            CopyAndroidNativesTask::outputDir
        )
    }
}
