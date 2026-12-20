// Recompilar tras el límite de descargas de Maven.
import java.net.URI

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
        versionCode = 24
        versionName = "2.4"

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

// Descarga las imágenes de los personajes desde las direcciones
// guardadas en los characters.json, solo las que falten o estén
// vacías (en CI no existe ninguna, así que se descargan todas).
// Cada imagen se baja a un archivo temporal y se convierte a
// .webp de verdad, redimensionada a un máximo de 480x480, con
// ImageMagick (convert) si está instalado o, si no, con cwebp.
// Si no hay ninguna de las dos herramientas, como último recurso
// se guardan los bytes descargados tal cual.
// Así las imágenes van dentro de la aplicación, ligeras y en
// webp real, sin guardar archivos binarios en el repositorio.
val descargarImagenes by tasks.registering {
    doLast {
        val assetsDir = file("src/main/assets")
        val categoriesDir = File(assetsDir, "categories")
        val pathRegex = Regex(""""imagePath"\s*:\s*"([^"]+)"""")
        val urlRegex = Regex(""""imageUrl"\s*:\s*"([^"]+)"""")

        // ¿Está instalada una herramienta externa (convert/cwebp)?
        val herramientaDisponible: (String) -> Boolean = { nombre ->
            return try {
                val proceso = ProcessBuilder("which", nombre)
                    .redirectErrorStream(true)
                    .start()
                proceso.inputStream.readBytes()
                proceso.waitFor() == 0
            } catch (e: Exception) {
                false
            }
        }
        val hayConvert = herramientaDisponible("convert")
        val hayCwebp = herramientaDisponible("cwebp")
        if (!hayConvert && !hayCwebp) {
            println(
                "Aviso: sin ImageMagick ni cwebp; las imágenes se " +
                    "guardarán tal cual se descarguen."
            )
        }

        // Ejecuta un comando y dice si terminó bien y dejó salida.
        val ejecutar: (List<String>, File) -> Boolean = { comando, salida ->
            return try {
                val proceso = ProcessBuilder(comando)
                    .redirectErrorStream(true)
                    .start()
                val texto = proceso.inputStream.readBytes()
                    .toString(Charsets.UTF_8).trim()
                val codigo = proceso.waitFor()
                if (codigo != 0 && texto.isNotEmpty()) {
                    println("  ${comando.first()} dijo: $texto")
                }
                codigo == 0 && salida.exists() && salida.length() > 0L
            } catch (e: Exception) {
                println("  No se pudo ejecutar ${comando.first()}: ${e.message}")
                false
            }
        }

        // Convierte el temporal a webp de máximo 480x480 en destino.
        // Si ninguna herramienta puede, copia los bytes tal cual.
        val convertirAWebp: (File, File) -> Boolean = { temporal, destino ->
            if (hayConvert) {
                // [0] = solo el primer cuadro (gifs, multipágina).
                // El ">" hace que solo se encoja, nunca se agrande.
                val ok = ejecutar(
                    listOf(
                        "convert",
                        "${temporal.absolutePath}[0]",
                        "-resize", "480x480>",
                        "-strip",
                        "-quality", "80",
                        destino.absolutePath
                    ),
                    destino
                )
                if (ok) return true
                destino.delete()
            }
            if (hayCwebp) {
                // cwebp redimensiona a un tamaño exacto: se calcula
                // el tamaño con la misma proporción, máximo 480x480.
                var ancho = 480
                var alto = 0 // 0 = cwebp conserva la proporción.
                try {
                    val imagen = javax.imageio.ImageIO.read(temporal)
                    if (imagen != null && imagen.width > 0 && imagen.height > 0) {
                        val escala = minOf(
                            480.0 / imagen.width,
                            480.0 / imagen.height,
                            1.0
                        )
                        ancho = (imagen.width * escala).toInt().coerceAtLeast(1)
                        alto = (imagen.height * escala).toInt().coerceAtLeast(1)
                    }
                } catch (e: Exception) {
                    // Sin medidas: cwebp ajusta el ancho a 480.
                }
                val ok = ejecutar(
                    listOf(
                        "cwebp", "-quiet",
                        "-resize", ancho.toString(), alto.toString(),
                        "-q", "80",
                        temporal.absolutePath,
                        "-o", destino.absolutePath
                    ),
                    destino
                )
                if (ok) return true
                destino.delete()
            }
            // Último recurso: guardar los bytes tal cual llegaron.
            return try {
                temporal.copyTo(destino, overwrite = true)
                destino.exists() && destino.length() > 0L
            } catch (e: Exception) {
                println("  No se pudo guardar la imagen: ${e.message}")
                false
            }
        }

        categoriesDir.walkTopDown()
            .filter { it.name == "characters.json" }
            .forEach { jsonFile ->
                val text = jsonFile.readText()
                val paths = pathRegex.findAll(text).map { it.groupValues[1] }.toList()
                val urls = urlRegex.findAll(text).map { it.groupValues[1] }.toList()
                paths.zip(urls).forEach { (path, url) ->
                    val target = File(assetsDir, path)
                    // Siempre que el destino no exista o esté vacío
                    // se vuelve a descargar y a convertir.
                    if (!target.exists() || target.length() == 0L) {
                        // Varios intentos con pausa, porque el servidor
                        // de imágenes limita las descargas seguidas.
                        var downloaded = false
                        for (attempt in 1..2) {
                            var temporal: File? = null
                            try {
                                target.parentFile.mkdirs()
                                val tmp = File.createTempFile(
                                    "descarga-", ".tmp", target.parentFile
                                )
                                temporal = tmp
                                val connection = URI(url).toURL().openConnection()
                                connection.setRequestProperty(
                                    "User-Agent",
                                    "AdivinaQuien/0.8 (proyecto personal)"
                                )
                                connection.setConnectTimeout(15000)
                                connection.setReadTimeout(30000)
                                connection.getInputStream().use { input ->
                                    tmp.outputStream().use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                if (tmp.length() == 0L) {
                                    throw IllegalStateException(
                                        "La descarga llegó vacía"
                                    )
                                }
                                downloaded = convertirAWebp(tmp, target)
                                if (downloaded) break
                                println(
                                    "Intento $attempt no dejó imagen en $path"
                                )
                                target.delete()
                                Thread.sleep(3000L * attempt)
                            } catch (e: Exception) {
                                println("Intento $attempt falló para $path: ${e.message}")
                                target.delete()
                                Thread.sleep(3000L * attempt)
                            } finally {
                                temporal?.delete()
                            }
                        }
                        if (downloaded) {
                            println("Imagen descargada y convertida: $path")
                        } else {
                            println("No se pudo descargar: $path")
                        }
                        Thread.sleep(100)
                    }
                }
            }
    }
}

tasks.named("preBuild") {
    dependsOn(descargarImagenes)
}

// Diagnóstico: deja el error exacto como anotación visible
// en GitHub Actions si la compilación o las pruebas fallan.
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = true
        showCauses = true
    }
    afterTest { desc, result ->
        if (result.resultType == org.gradle.api.tasks.testing.TestResult.ResultType.FAILURE) {
            println("::error::Prueba fallida: ${desc.className}.${desc.name} -> ${result.exception}")
        }
    }
}
gradle.buildFinished {
    failure?.let { error ->
        var causa: Throwable? = error
        while (causa != null) {
            println("::error::Fallo de compilación: ${causa.javaClass.simpleName}: ${causa.message}")
            causa = causa.cause
        }
    }
}
