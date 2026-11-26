import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  kotlin("jvm") version "2.0.0" apply false
  kotlin("plugin.serialization") version "2.0.0" apply false
  id("com.google.protobuf") version "0.9.4" apply false
  id("com.diffplug.spotless") version "6.25.0"
}

allprojects {
  group = "com.zensy.bolivia"
  version = "0.1.0-SNAPSHOT"

  repositories { mavenCentral() }
}

subprojects {
  if (path == ":packages" || path == ":services") return@subprojects

  apply(plugin = "org.jetbrains.kotlin.jvm")
  apply(plugin = "org.jetbrains.kotlin.plugin.serialization")
  apply(plugin = "jacoco")

  extensions.configure<JacocoPluginExtension> { toolVersion = "0.8.12" }

  extensions.configure<JavaPluginExtension> {
    toolchain { languageVersion.set(JavaLanguageVersion.of(17)) }
  }

  tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
      jvmTarget.set(JvmTarget.JVM_17)
      freeCompilerArgs.addAll("-Xjsr305=strict")
    }
  }

  tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging { events("passed", "skipped", "failed") }
    finalizedBy(tasks.named("jacocoTestReport"))
  }

  tasks.named<JacocoReport>("jacocoTestReport") {
    dependsOn(tasks.named("test"))
    classDirectories.setFrom(
        files(
            classDirectories.files.map {
              fileTree(it) { exclude("**/*\$serializer.class", "**/*\$Companion.class") }
            }))
    reports {
      xml.required.set(true)
      html.required.set(true)
    }
  }

  tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn(tasks.named("jacocoTestReport"))
    classDirectories.setFrom(
        files(
            classDirectories.files.map {
              fileTree(it) { exclude("**/*\$serializer.class", "**/*\$Companion.class") }
            }))
    if (project.path != ":packages:bolivia-contracts") {
      violationRules { rule { limit { minimum = "0.85".toBigDecimal() } } }
    }
  }

  tasks.named("check") { dependsOn(tasks.named("jacocoTestCoverageVerification")) }
}

spotless {
  kotlin {
    target("packages/**/*.kt", "services/**/*.kt")
    targetExclude("**/build/**/*.kt")
    ktfmt()
  }
  kotlinGradle {
    target("*.gradle.kts", "packages/**/*.gradle.kts", "services/**/*.gradle.kts")
    ktfmt()
  }
}
