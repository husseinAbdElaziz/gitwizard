import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.changelog")
    id("org.jetbrains.intellij.platform")
}

dependencies {
    testImplementation(libs.junit)

    intellijPlatform {
        intellijIdea("2026.2.5.1")
        testFramework(TestFrameworkType.Platform)
        bundledPlugin("Git4Idea")
    }
}

kotlin {
    compilerOptions {
        // Without this, we get warnings for old IDE methods that we do not use.
        jvmDefault = JvmDefaultMode.NO_COMPATIBILITY
    }
}
