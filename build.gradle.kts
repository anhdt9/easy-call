buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP bundles an older Kotlin; this keeps the compiler in step with the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
