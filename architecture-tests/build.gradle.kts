plugins {
    alias(libs.plugins.kotlinJvm)
}

dependencies {
    testImplementation(kotlin("test"))
    testImplementation(libs.konsist)
}

tasks.test {
    useJUnitPlatform()
}
