dependencies {
  api(project(":packages:bolivia-ports"))
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
  testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.3")
  testImplementation("io.kotest:kotest-assertions-core:5.9.1")
}
