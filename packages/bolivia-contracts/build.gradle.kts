import com.google.protobuf.gradle.id

plugins { id("com.google.protobuf") }

val grpcVersion = "1.69.1"
val grpcKotlinVersion = "1.4.1"
val protobufVersion = "4.29.0"

dependencies {
  api("io.grpc:grpc-protobuf:$grpcVersion")
  api("io.grpc:grpc-kotlin-stub:$grpcKotlinVersion")
  api("io.grpc:grpc-stub:$grpcVersion")
  api("com.google.protobuf:protobuf-kotlin:$protobufVersion")
  api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")

  testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.3")
}

sourceSets { main { proto { srcDir("proto") } } }

protobuf {
  protoc { artifact = "com.google.protobuf:protoc:$protobufVersion" }
  plugins {
    id("grpc") { artifact = "io.grpc:protoc-gen-grpc-java:$grpcVersion" }
    id("grpckt") { artifact = "io.grpc:protoc-gen-grpc-kotlin:$grpcKotlinVersion:jdk8@jar" }
  }
  generateProtoTasks {
    all().forEach { task ->
      task.plugins {
        id("grpc")
        id("grpckt")
      }
      task.builtins { id("kotlin") }
    }
  }
}
