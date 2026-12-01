plugins { id("com.android.library"); kotlin("android"); kotlin("kapt"); kotlin("plugin.serialization") }
android {
    sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")
    namespace = "org.scamshield.data"
    compileSdk = 35
    defaultConfig { minSdk = 26; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
}
kotlin { jvmToolchain(21) }
dependencies { implementation(project(":core")) }

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

dependencies { testImplementation("junit:junit:4.13.2") }


kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }
dependencies {
    implementation("androidx.room:room-runtime:2.7.1")
    kapt("androidx.room:room-compiler:2.7.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    androidTestImplementation("androidx.room:room-testing:2.7.1")
}

dependencies { implementation("com.google.mlkit:text-recognition:16.0.1") }
dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0") }
