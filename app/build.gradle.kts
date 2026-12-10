plugins { id("com.android.application") }

android {
    namespace = "dev.nexus.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "dev.nexus.app"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // O núcleo JVM (Java puro) é compilado junto com o app, sem módulos Gradle separados.
    sourceSets["main"].java.srcDirs(
        "../nexus-command-model/src/main/java",
        "../nexus-command-lexer/src/main/java",
        "../nexus-command-parser/src/main/java",
        "../nexus-command-compiler/src/main/java",
        "../nexus-audit-log/src/main/java",
        "../nexus-transaction-manager/src/main/java",
        "../nexus-intent-engine/src/main/java",
        "../nexus-execution-runtime/src/main/java"
    )
}
