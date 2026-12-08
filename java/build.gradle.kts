plugins {
    `java-library`
}

group = "io.github.boyninja1555"
version = "1.0.0"
description = "Java bindings for floorcfg"

java.toolchain {
    languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnlyApi("org.jetbrains:annotations:26.1.0")
}
