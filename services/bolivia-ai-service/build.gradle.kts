plugins { application }

application { mainClass.set("com.zensy.bolivia.service.BoliviaAiHttpBridgeServerKt") }

dependencies {
  api(project(":packages:bolivia-contracts"))
  api(project(":packages:bolivia-ports"))
  api(project(":packages:qr-and-siat-engine"))
  api(project(":packages:p256-dynamic-linking"))
  api(project(":packages:biller-group-and-gremial"))
  api(project(":packages:comparator-cart-and-whatsapp"))
  api(project(":packages:sovereign-gemma4-factory"))
  api(project(":packages:adapters-tesabiz-synthetic"))

  implementation("io.grpc:grpc-netty-shaded:1.69.1")
  implementation("io.grpc:grpc-inprocess:1.69.1")
  implementation("io.grpc:grpc-services:1.69.1")
  implementation("io.insert-koin:koin-core:3.5.6")
  implementation("org.liquibase:liquibase-core:4.25.1")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
  implementation("org.jetbrains.exposed:exposed-core:0.57.0")
  implementation("org.jetbrains.exposed:exposed-jdbc:0.57.0")
  implementation("org.jetbrains.exposed:exposed-java-time:0.57.0")
  implementation("com.zaxxer:HikariCP:5.1.0")
  implementation("org.postgresql:postgresql:42.7.4")
  implementation("com.h2database:h2:2.2.224")

  testImplementation("io.grpc:grpc-inprocess:1.69.1")
  testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.3")
  testImplementation("io.kotest:kotest-assertions-core:5.9.1")
}

tasks.register<JavaExec>("runOracleV2Cli") {
  group = "mlops"
  description = "Runs the deterministic Kotlin Oracle CLI for Gemma 4 v2 corpus labeling and holdout generation."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.zensy.bolivia.service.SovereignOracleV2Cli")
  workingDir = rootProject.projectDir
  val cliArgs = (project.findProperty("oracleArgs") as String?)?.trim()
  if (!cliArgs.isNullOrEmpty()) {
    args(cliArgs.split(Regex("\\s+")))
  }
}
