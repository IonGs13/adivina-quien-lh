package com.jugador.adivinaquien.data

import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.Character
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Revisa los datos de categorías y personajes tal como van en la
// aplicación, para que un error en los JSON se detecte al compilar
// y no jugando en un teléfono.
class CategoriesDataTest {

    private val json = Json { ignoreUnknownKeys = true }

    // Las pruebas unitarias corren desde la carpeta del módulo app,
    // pero se busca también desde la raíz por si cambia el entorno.
    private fun categoriesDir(): File {
        val candidates = listOf(
            File("src/main/assets/categories"),
            File("app/src/main/assets/categories")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("No se encontró la carpeta de categorías")
    }

    private fun loadCategories(dir: File): List<Category> =
        json.decodeFromString(File(dir, "categories.json").readText())

    private fun loadCharacters(dir: File, category: Category): List<Character> =
        json.decodeFromString(
            File(dir, "${category.folder}/characters.json").readText()
        )

    @Test
    fun `cada categoria tiene 20 personajes completos y sin repetir`() {
        val dir = categoriesDir()
        val categories = loadCategories(dir)

        assertTrue("Debe haber al menos una categoría", categories.isNotEmpty())
        assertEquals(
            "Los ids de categoría no se pueden repetir",
            categories.size, categories.map { it.id }.toSet().size
        )
        assertEquals(
            "Las carpetas de categoría no se pueden repetir",
            categories.size, categories.map { it.folder }.toSet().size
        )

        val allIds = mutableListOf<String>()
        categories.forEach { category ->
            val characters = loadCharacters(dir, category)
            // El tablero es una cuadrícula de 4x5.
            assertEquals(
                "La categoría ${category.id} debe tener 20 personajes",
                20, characters.size
            )
            characters.forEach { character ->
                assertTrue(
                    "Personaje sin nombre en ${category.id}",
                    character.name.isNotBlank()
                )
                assertEquals(
                    "La categoría de ${character.id} no coincide",
                    category.id, character.category
                )
                assertEquals(
                    "La ruta de imagen de ${character.id} no coincide",
                    "categories/${category.folder}/${character.id}.webp.b64",
                    character.imagePath
                )
                assertTrue(
                    "El punto focal de ${character.id} debe estar entre 0 y 1",
                    character.focalX in 0f..1f && character.focalY in 0f..1f
                )
                allIds.add(character.id)
            }
        }
        assertEquals(
            "Los ids de personaje no se pueden repetir entre categorías",
            allIds.size, allIds.toSet().size
        )
    }

    @Test
    fun `no quedan carpetas de categorias sin usar`() {
        val dir = categoriesDir()
        val listed = loadCategories(dir).map { it.folder }.toSet()
        val onDisk = dir.listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()
        assertEquals(
            "Toda carpeta en assets/categories debe estar en categories.json",
            listed, onDisk
        )
    }

    @Test
    fun `las 280 imagenes van dentro de la app y son webp validos`() {
        val dir = categoriesDir()
        val assetsDir = dir.parentFile
        val referenciadas = mutableSetOf<String>()
        loadCategories(dir).forEach { category ->
            loadCharacters(dir, category).forEach { character ->
                referenciadas.add(character.imagePath)
                val archivo = File(assetsDir, character.imagePath)
                assertTrue(
                    "Falta la imagen de ${character.id}: ${character.imagePath}",
                    archivo.isFile && archivo.length() > 0
                )
                val bytes = java.util.Base64.getMimeDecoder()
                    .decode(archivo.readText())
                assertTrue(
                    "La imagen de ${character.id} es demasiado chica o grande",
                    bytes.size in 1_000..200_000
                )
                assertEquals(
                    "La imagen de ${character.id} no es WebP (RIFF)",
                    "RIFF", String(bytes, 0, 4, Charsets.US_ASCII)
                )
                assertEquals(
                    "La imagen de ${character.id} no es WebP (WEBP)",
                    "WEBP", String(bytes, 8, 4, Charsets.US_ASCII)
                )
            }
        }
        assertEquals("Deben ser 280 imágenes", 280, referenciadas.size)
        val enDisco = dir.walkTopDown()
            .filter { it.name.endsWith(".webp.b64") }
            .map { "categories/" + it.relativeTo(dir).path.replace("\\", "/") }
            .toSet()
        assertEquals(
            "No deben sobrar ni faltar imágenes en disco",
            referenciadas, enDisco
        )
    }
}
