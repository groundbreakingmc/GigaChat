plugins {
    java
    alias(libs.plugins.shadow)
}

group = "com.github.groundbreakingmc"
version = "2.0.0-rc.1"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") // Paper
    maven("https://repo.codemc.io/repository/maven-releases/") // PacketEvents
    maven("https://repo.helpch.at/releases") // PlaceholderAPI
    maven("https://jitpack.io") // MyLib, GikyMessage, VaultAPI
}

dependencies {
    // Paper API covers Spigot API; Paper- and Folia-only calls are guarded at runtime.
    compileOnly(libs.paper.api)

    // Optional: encodes each chat packet once instead of once per recipient.
    // Source: https://github.com/retrooper/packetevents
    compileOnly(libs.packetevents.spigot)

    // Netty is provided by the server; packets are written straight into player channels.
    compileOnly(libs.netty.transport)

    // Source: https://github.com/groundbreakingmc/MyLib
    implementation(libs.mylib)

    // Source: https://github.com/groundbreakingmc/GikyMessage
    implementation(libs.gikymessage)

    // Source: https://github.com/PlaceholderAPI/PlaceholderAPI
    compileOnly(libs.placeholderapi)

    // Source: https://github.com/MilkBowl/VaultAPI
    compileOnly(libs.vaultapi) {
        isTransitive = false
    }

    // Source: https://luckperms.net/wiki/Developer-API
    compileOnly(libs.luckperms.api)

    // Source: https://github.com/Bastian/bstats-metrics
    implementation(libs.bstats.bukkit)

    // Tests run without a server: the API is on the classpath, players and plugins are stand-ins.
    testImplementation(libs.paper.api.tests)
    testImplementation(libs.placeholderapi)
    testImplementation(libs.vaultapi) {
        isTransitive = false
    }
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

java.toolchain {
    languageVersion = JavaLanguageVersion.of(21)
}

tasks {
    withType<JavaCompile> {
        options.release = 21
        options.encoding = "UTF-8"
    }

    test {
        useJUnitPlatform()
    }

    processResources {
        val properties = mapOf("version" to project.version)
        inputs.properties(properties)
        filesMatching(listOf("plugin.yml", "paper-plugin.yml")) {
            expand(properties)
        }
    }

    shadowJar {
        archiveClassifier = ""

        relocate("com.github.groundbreakingmc.mylib", "com.github.groundbreakingmc.gigachat.libs.mylib")
        relocate("com.github.groundbreakingmc.gikymessage", "com.github.groundbreakingmc.gigachat.libs.gikymessage")
        relocate("org.bstats", "com.github.groundbreakingmc.gigachat.libs.bstats")

        minimize()
    }

    build {
        dependsOn(shadowJar)
    }
}
