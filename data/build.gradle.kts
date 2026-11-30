plugins { id("com.android.library"); kotlin("android") }
android {
    namespace = "org.scamshield.data"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
}
kotlin { jvmToolchain(21) }
dependencies { implementation(project(":core")) }
