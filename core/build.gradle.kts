plugins {
    id("java-library")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    api(libs.gdx)
    api(libs.gdx.freetype)
    api(libs.gdx.bullet)
    api(libs.gdx.vfx.core)
    api(libs.gdx.vfx.effects)
    api(libs.gdx.miniaudio)
}
