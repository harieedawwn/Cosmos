plugins {
    id("clipra.android.library")
}

android {
    namespace = "tech.idct.clipra.core.testing"
}

dependencies {
    api(libs.robolectric)
}
