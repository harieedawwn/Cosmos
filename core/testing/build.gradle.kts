plugins {
    id("clipra.android.library")
}

android {
    namespace = "tech.idct.clipra.core.testing"
}

dependencies {
    api(libs.robolectric)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui.test.junit4)
}
