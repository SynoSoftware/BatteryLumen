import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

extensions.configure<ApplicationExtension> {
    namespace = "com.synosoftware.battery"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.synosoftware.battery"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // GitHub signs each test build with the same key, so a newer build
        // installs over the older one and keeps its data. Elsewhere the debug
        // build keeps the machine's own debug key.
        val keystore = providers.environmentVariable("TEST_KEYSTORE_FILE").orNull
        if (keystore != null) {
            getByName("debug") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("TEST_KEYSTORE_PASSWORD").get()
                keyAlias = "test"
                keyPassword = storePassword
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            keepDebugSymbols += listOf(
                "**/libandroidx.graphics.path.so",
                "**/libdatastore_shared_counter.so",
            )
        }

        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.navigation.runtime.ktx)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(kotlin("test"))

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

abstract class EnforcePoliciesTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val projectRoot: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rasterAssets: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val bitmapDrawables: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringCatalogs: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFiles: ConfigurableFileCollection

    @TaskAction
    fun run() {
        val root = projectRoot.get().asFile

        val raster = rasterAssets.files.sortedBy { it.path }
        check(raster.isEmpty()) {
            "Raster assets are not allowed: ${raster.joinToString { it.relativeTo(root).path }}"
        }

        val bitmaps = bitmapDrawables.files.filter { file ->
            file.readText().contains("<bitmap")
        }.sortedBy { it.path }
        check(bitmaps.isEmpty()) {
            "Bitmap drawable XML is not allowed: ${bitmaps.joinToString { it.relativeTo(root).path }}"
        }

        // A text that one language lacks shows in English, or ends the app when English lacks it.
        val textNames = stringCatalogs.files.sortedBy { it.path }.associate { file ->
            val names = Regex("""<(?:string|plurals) name="(\w+)"""").findAll(file.readText()).map { it.groupValues[1] }
            file.parentFile.name to names.toSet()
        }
        val allNames = textNames.values.flatten().toSet()
        val missing = textNames.flatMap { (language, names) -> (allNames - names).map { "$language: $it" } }
        check(missing.isEmpty()) { "Texts missing in a language: ${missing.joinToString()}" }

        val sources = sourceFiles.files.sortedBy { it.path }
        val forbidden = sources.filter { file ->
            val content = file.readText()
            content.contains("androidx.compose.material.icons") ||
                Regex("""\bIcons\.(Filled|Outlined|Rounded|Sharp|TwoTone|Baseline)\b""").containsMatchIn(content) ||
                content.contains("android.R.drawable.") ||
                Regex("""\bBitmapFactory\b|\bImageBitmap\b|\bandroid\.graphics\.Bitmap\b""").containsMatchIn(content) ||
                content.contains("com.synosoftware.battery.i18n.text") ||
                Regex("""(?<![A-Za-z0-9_])Text\(""").containsMatchIn(content)
        }

        check(forbidden.isEmpty()) {
            "Policy enforcement failed in: ${forbidden.joinToString { it.relativeTo(root).path }}"
        }
    }
}

tasks.register<EnforcePoliciesTask>("enforcePolicies") {
    group = "verification"
    description = "Fails if raster assets, bitmap drawables, or non-Lucide icon sources are added, or a language lacks a text."
    projectRoot.set(layout.projectDirectory)
    rasterAssets.from(fileTree("src/main/res") {
        include("**/*.png", "**/*.jpg", "**/*.jpeg", "**/*.webp", "**/*.gif", "**/*.bmp")
    })
    bitmapDrawables.from(fileTree("src/main/res") {
        include("**/*.xml")
    })
    stringCatalogs.from(fileTree("src/main/res") {
        include("values*/strings.xml")
    })
    sourceFiles.from(fileTree("src/main/java") {
        include("**/*.kt")
    })
}

tasks.named("preBuild") {
    dependsOn("enforcePolicies")
}
