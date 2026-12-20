val koin_version = providers.gradleProperty("koin_version").get()
val exposed_version = providers.gradleProperty("exposed_version").get()
val postgres_version = providers.gradleProperty("postgres_version").get()
val hikari_version = providers.gradleProperty("hikari_version").get()
val flyway_version = providers.gradleProperty("flyway_version").get()
val jasypt_version = providers.gradleProperty("jasypt_version").get()
val logback_version = providers.gradleProperty("logback_version").get()
val kotlinx_html_version = providers.gradleProperty("kotlinx_html_version").get()

plugins {
    kotlin("jvm") version "2.5.0"
    id("com.google.cloud.tools.jib") version "3.5.6"
    id("io.ktor.plugin") version "3.6.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
}

group = "ru.pkozlov"
version = "0.0.1"

kotlin { jvmToolchain(25) }

application {
    mainClass.set("io.ktor.server.netty.EngineMain")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

jib {
    to {
        image = "brackets-back"
        tags = setOf("1.0.0")
    }
    from {
        image = "eclipse-temurin:25.0.5.1_2-jre@sha256:daac5882d913911e9e6a8636545b89fa774963a97a2f18f57825d288246ff15a"
        platforms {
            platform {
                architecture = "amd64"
                os = "linux"
            }
            platform {
                architecture = "arm64"
                os = "linux"
            }
        }
    }
    container {
        creationTime.set("USE_CURRENT_TIMESTAMP")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    /** Koin */
    implementation("io.insert-koin:koin-ktor:$koin_version")
    implementation("io.insert-koin:koin-logger-slf4j:$koin_version")

    /** Ktor */
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm")
    implementation("io.ktor:ktor-server-content-negotiation-jvm")
    implementation("io.ktor:ktor-server-status-pages-jvm")
    implementation("io.ktor:ktor-server-netty-jvm")
    implementation("io.ktor:ktor-server-sessions")
    implementation("io.ktor:ktor-server-auth")

    /** JetBrains */
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-hocon:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-html-jvm:$kotlinx_html_version")

    /** Database */
    implementation("org.jetbrains.exposed:exposed-migration-jdbc:$exposed_version")
    implementation("com.zaxxer:HikariCP:$hikari_version")
    implementation("org.postgresql:postgresql:$postgres_version")
    implementation("org.jetbrains.exposed:exposed-core:$exposed_version")
    implementation("org.jetbrains.exposed:exposed-dao:$exposed_version")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposed_version")
    implementation("org.jetbrains.exposed:exposed-java-time:$exposed_version")
    implementation("org.jetbrains.exposed:exposed-json:$exposed_version")
    implementation("org.flywaydb:flyway-database-postgresql:$flyway_version")

    /** Jasypt */
    implementation("org.jasypt:jasypt:$jasypt_version")

    /** Logging */
    implementation("ch.qos.logback:logback-classic:$logback_version")

    /** Tests */
    testImplementation("com.h2database:h2:2.5.252")
    testImplementation("io.ktor:ktor-server-test-host")
    testImplementation("io.ktor:ktor-client-content-negotiation-jvm")
    testImplementation("org.jetbrains.kotlin:kotlin-test")
}
