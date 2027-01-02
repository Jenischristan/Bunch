import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.secrets)
  alias(libs.plugins.kotlin.serialization)
  jacoco
}

// Firebase pushes require the app's google-services.json; builds without it compile and
// run with local/in-app notifications instead.
if (file("google-services.json").exists()) {
  apply(plugin = "com.google.gms.google-services")
}

android {
  namespace = "com.bunch"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.bunch.messenger"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    manifestPlaceholders["appName"] = "@string/app_name"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Optional second app instance for testing two accounts side by side on one device:
      // ./gradlew assembleDebug -PbunchAppIdSuffix=.alt
      applicationIdSuffix = (findProperty("bunchAppIdSuffix") as String?).orEmpty()
      if (applicationIdSuffix?.isNotEmpty() == true) {
        manifestPlaceholders["appName"] = "Bunch 2"
      }
      signingConfig = signingConfigs.getByName("debugConfig")
      // Writes the JaCoCo .exec file consumed by the jacocoTestReport task below.
      enableUnitTestCoverage = true
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    isCoreLibraryDesugaringEnabled = true
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all { test ->
        // Robolectric calls System::load and its transitive protobuf uses sun.misc.Unsafe on JDK 24+.
        // These flags acknowledge both instead of printing JVM deprecation noise on every test run.
        if (JavaVersion.current() >= JavaVersion.VERSION_24) {
          test.jvmArgs(
            "--enable-native-access=ALL-UNNAMED",
            "--sun-misc-unsafe-memory-access=allow",
          )
        }
        // Robolectric generates classes without location data unless this is set.
        test.extensions.configure<JacocoTaskExtension>("jacoco") {
          isIncludeNoLocationClasses = true
          excludes = listOf("jdk.internal.*")
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Reads SUPABASE_URL and SUPABASE_ANON_KEY from .env at build time.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Code coverage over the unit tests (including Robolectric UI tests):
// ./gradlew jacocoTestReport  ->  app/build/reports/jacoco/jacocoTestReport/
tasks.register<JacocoReport>("jacocoTestReport") {
  dependsOn("testDebugUnitTest")
  reports {
    xml.required = true
    html.required = true
    csv.required = false
  }
  val fileFilter = listOf(
    "**/R.class", "**/R$*.class", "**/R$*.txt", "**/*_Fields.class",
    "**/*Test*.*", "**/android/**/*.*", "**/*\$Lambda*",
    "**/*ComposableSingletons*", "**/di/**",
  )
  val buildDirectory = layout.buildDirectory.get().asFile
  sourceDirectories.setFrom(files("src/main/java"))
  classDirectories.setFrom(
    files(
      // AGP 9 splits class output: Kotlin in built_in_kotlinc, Java in javac.
      fileTree(buildDirectory.resolve("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) { exclude(fileFilter) },
      fileTree(buildDirectory.resolve("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) { exclude(fileFilter) },
    ),
  )
  executionData.setFrom(
    files(
      fileTree(buildDirectory) { include("**/*.exec") },
    ),
  )
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.supabase.bom))
  implementation(platform(libs.firebase.bom))
  // play-services-basement / play-services-base transitively pull in
  // androidx.fragment:fragment:1.1.0, which trips lint's
  // InvalidFragmentVersionForActivityResult on androidx.activity. The app does not use Fragment.
  implementation(libs.firebase.messaging) {
    exclude(group = "androidx.fragment", module = "fragment")
  }
  implementation(libs.supabase.auth)
  implementation(libs.supabase.postgrest)
  implementation(libs.supabase.realtime)
  implementation(libs.supabase.storage)
  implementation(libs.ktor.client.okhttp)
  implementation(libs.kotlinx.serialization.json)
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.coil.compose)
  implementation(libs.coil.gif)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
