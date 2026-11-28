import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
}

kotlin {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }

    applyDefaultHierarchyTemplate()

    android {
        namespace = "com.anto426.uniapp.compose"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        androidResources {
            enable = true
        }

        withHostTest {
            isIncludeAndroidResources = true
        }

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }

        @Suppress("UnstableApiUsage")
        optimization {
            minify = false // The final application performs whole-program R8 optimization.
            keepRules.file("proguard-rules.pro")
            consumerKeepRules.publish = true
            consumerKeepRules.file("consumer-rules.pro")
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
            binaryOption("bundleId", "com.anto426.uniapp.compose")
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.coil.gif)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.camera.core)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.androidx.compose.material3)
            implementation(libs.androidx.core.ktx)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.zxing.core)
        }

        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.jetbrains.navigation3.ui)

            implementation(libs.liquid.monet.sdk)
            implementation(libs.unisdk)
            implementation(libs.secure.storage.sdk)
            implementation(libs.firebase.connector.sdk)
            implementation(libs.doc.engine.sdk)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.qrose)
            implementation(libs.qrose.oned)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.zscanner)
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.robolectric)
            implementation(libs.zxing.core)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

// Metadata describes the exact binary releases consumed by this build.
val sdkManifest = rootProject.file(".sdk-binaries/resolved.properties")
require(sdkManifest.isFile) { "SDK binaries are missing. Run: python3 scripts/sdk/fetch_sdk_binaries.py" }
val sdkProperties = Properties().apply { sdkManifest.inputStream().use(::load) }
fun loadLocalSdkManifest(path: String): Properties? = providers.fileContents(
    rootProject.layout.projectDirectory.file(path),
).asText.orNull?.let { manifest ->
    Properties().apply { manifest.reader().use(::load) }
}
val localSdkManifests = mapOf(
    "liquid-monet" to loadLocalSdkManifest(".sdk-binaries/local-liquid-monet.properties"),
    "uni-sdk" to loadLocalSdkManifest(".sdk-binaries/local-uni-sdk.properties"),
    "doc-engine-sdk" to loadLocalSdkManifest(".sdk-binaries/local-doc-engine-sdk.properties"),
)
val sdkDependencies = mapOf(
    "liquid-monet" to libs.liquid.monet.sdk.get(),
    "uni-sdk" to libs.unisdk.get(),
    "secure-storage-sdk" to libs.secure.storage.sdk.get(),
    "firebase-connector-sdk" to libs.firebase.connector.sdk.get(),
    "doc-engine-sdk" to libs.doc.engine.sdk.get(),
)
val moduleMetadata = sdkDependencies.map { (name, dependency) ->
    val version = dependency.versionConstraint.requiredVersion
    val local = localSdkManifests[name]
    val manifest = local ?: sdkProperties
    require(manifest.getProperty("$name.version") == version &&
        manifest.getProperty("$name.coordinate") == "${dependency.module.group}:${dependency.module.name}") {
        "$name binaries do not match the declared dependency ($version). Run: python3 scripts/sdk/fetch_sdk_binaries.py"
    }
    val revision = manifest.getProperty("$name.revision").orEmpty()
    require(revision.matches(Regex("[a-f0-9]{40}"))) { "Missing source revision for $name. Fetch SDK binaries again." }
    listOf(name, version, revision, (local != null).toString())
}
val sourceRevision = providers.exec {
    commandLine("git", "-C", rootProject.projectDir.absolutePath, "rev-parse", "HEAD")
}.standardOutput.asText.map { it.trim() }
val appStoreUrl = providers.environmentVariable("UNIAPP_APP_STORE_URL").orElse("")
val generateAppBuildMetadata = tasks.register("generateAppBuildMetadata") {
    group = "build"
    description = "Generates AppBuildMetadata.kt with resolved SDK versions and Git revision."
    val output = layout.buildDirectory.dir("generated/appInfo/commonMain")
    inputs.property("modules", moduleMetadata)
    inputs.property("revision", sourceRevision)
    inputs.property("appStoreUrl", appStoreUrl)
    outputs.dir(output)
    doLast {
        fun literal(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").replace("\n", "\\n").replace("\r", "\\r") + "\""
        @Suppress("UNCHECKED_CAST")
        val modules = (inputs.properties["modules"] as List<List<String>>).joinToString(",\n") { values ->
            "AppModuleInfo(${literal(values[0])}, ${literal(values[1])}, ${literal(values[2])}, ${values[3]})"
        }
        val target = output.get().file("com/anto426/uniapp/app/info/AppBuildMetadata.kt").asFile
        target.parentFile.mkdirs()
        target.writeText("""
            package com.anto426.uniapp.app.info
            import com.anto426.unisdk.platform.AppModuleInfo
            internal object AppBuildMetadata {
                const val sourceRevision = ${literal(inputs.properties["revision"].toString())}
                const val appStoreUrl = ${literal(inputs.properties["appStoreUrl"].toString())}
                val modules = listOf($modules)
            }
        """.trimIndent())
    }
}
kotlin.sourceSets.commonMain.configure { kotlin.srcDir(generateAppBuildMetadata) }

// Robolectric API 36 native graphics uses Android's shared file descriptor bridge on JDK 21.
tasks.withType<Test>().configureEach {
    jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED", "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
}
