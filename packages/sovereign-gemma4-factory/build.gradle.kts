dependencies {
  api(project(":packages:bolivia-ports"))
  implementation(project(":packages:qr-and-siat-engine"))
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
  testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.3")
  testImplementation("io.kotest:kotest-assertions-core:5.9.1")
  testImplementation("io.kotest:kotest-property:5.9.1")
  testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
}

tasks.register<JavaExec>("exportNubefinDataset") {
  group = "mlops"
  description = "Exports the verified 0% PII Apache-2.0 Nubefin Bolivia JSONL dataset bundle."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.zensy.bolivia.mlops.NubefinDatasetExporter")
  args(rootProject.file("mlops/datasets").absolutePath)
}
