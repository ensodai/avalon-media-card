plugins {
    kotlin("jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    compileOnly("dev.detekt:detekt-api:2.0.0-alpha.8")
    testImplementation("dev.detekt:detekt-test:2.0.0-alpha.8")
    testImplementation("dev.detekt:detekt-test-assertj:2.0.0-alpha.8")
    testImplementation("dev.detekt:detekt-test-junit:2.0.0-alpha.8")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
