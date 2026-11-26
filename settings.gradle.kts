plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0" }

rootProject.name = "zensy-ia-bolivia-lab"

include(
    ":packages:bolivia-contracts",
    ":packages:bolivia-ports",
    ":packages:qr-and-siat-engine",
    ":packages:p256-dynamic-linking",
    ":packages:biller-group-and-gremial",
    ":packages:comparator-cart-and-whatsapp",
    ":packages:sovereign-gemma4-factory",
    ":packages:adapters-tesabiz-synthetic",
    ":services:bolivia-ai-service",
)
