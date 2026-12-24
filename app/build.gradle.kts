import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Datos de la clave privada de Erick, leídos desde los secretos de GitHub.
// Nunca se escriben en el código.
val clavePrivada = rootProject.file("clave-privada.keystore")
val contrasenaArchivo: String? = System.getenv("CLAVE_CONTRASENA_ARCHIVO")
val aliasClave: String? = System.getenv("CLAVE_ALIAS")
val contrasenaLlave: String? = System.getenv("CLAVE_CONTRASENA_LLAVE")

android {
    namespace = "com.jugador.adivinaquien"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jugador.adivinaquien"
        minSdk = 24
        targetSdk = 34
        versionCode = 40
        versionName = "4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Firma con la clave privada de Erick, guardada en los secretos de GitHub.
    // Si la clave no está presente (por ejemplo, en compilaciones locales),
    // se usa la firma temporal de prueba de siempre.
    signingConfigs {
        create("privada") {
            if (clavePrivada.exists() &&
                !contrasenaArchivo.isNullOrEmpty() &&
                !aliasClave.isNullOrEmpty() &&
                !contrasenaLlave.isNullOrEmpty()
            ) {
                storeFile = clavePrivada
                storePassword = contrasenaArchivo
                keyAlias = aliasClave
                keyPassword = contrasenaLlave
            }
        }
    }
    buildTypes {
        debug {
            if (clavePrivada.exists() &&
                !contrasenaArchivo.isNullOrEmpty() &&
                !aliasClave.isNullOrEmpty() &&
                !contrasenaLlave.isNullOrEmpty()
            ) {
                signingConfig = signingConfigs.getByName("privada")
            }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    testImplementation("junit:junit:4.13.2")
}

// Las imágenes de los personajes van guardadas dentro de la
// aplicación como texto base64 (.webp.b64 en assets), igual que
// las fuentes. Al compilar NO se descarga nada: esta tarea solo
// verifica, sin red, que cada imagen referenciada en los
// characters.json existe, decodifica y es un WebP real. Si falta
// alguna o está corrupta, la compilación FALLA aquí, en vez de
// publicar un APK con tarjetas sin imagen. Ver IMAGENES.md.
val verificarImagenesEmbebidas by tasks.registering {
    doLast {
        val assetsDir = file("src/main/assets")
        val categoriesDir = File(assetsDir, "categories")
        val pathRegex = Regex("\"imagePath\"\\s*:\\s*\"([^\"]+)\"")
        val problemas = mutableListOf<String>()
        var total = 0
        categoriesDir.walkTopDown()
            .filter { it.name == "characters.json" }
            .forEach { jsonFile ->
                pathRegex.findAll(jsonFile.readText()).forEach { match ->
                    val path = match.groupValues[1]
                    total++
                    val archivo = File(assetsDir, path)
                    if (!archivo.exists() || archivo.length() == 0L) {
                        problemas.add("Falta la imagen: $path")
                    } else {
                        try {
                            val bytes = Base64.getMimeDecoder()
                                .decode(archivo.readText())
                            val esWebp = bytes.size > 12 &&
                                String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                                String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
                            if (!esWebp) {
                                problemas.add("No es un WebP válido: $path")
                            }
                        } catch (e: Exception) {
                            problemas.add("Base64 corrupto en $path: ${e.message}")
                        }
                    }
                }
            }
        if (problemas.isNotEmpty()) {
            throw IllegalStateException(
                "Imágenes embebidas con problema:\n" +
                    problemas.joinToString("\n")
            )
        }
        println("Imágenes embebidas verificadas: $total")
    }
}

tasks.named("preBuild") {
    dependsOn(verificarImagenesEmbebidas)
}





