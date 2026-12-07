plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

sourceSets.test {
    resources.srcDir(rootProject.file("docs/fixtures"))
}

dependencies {
    testImplementation(libs.kotlin.test.junit)
}
