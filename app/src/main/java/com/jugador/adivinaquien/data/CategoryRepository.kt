package com.jugador.adivinaquien.data

import android.content.Context
import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.Character
import kotlinx.serialization.json.Json

// Lee las categorías y sus personajes desde los archivos
// que van dentro de la aplicación, en assets/categories.
// Todos los teléfonos traen los mismos archivos, así el
// anfitrión solo manda el nombre de la categoría elegida.
class CategoryRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    // Lista de categorías disponibles.
    fun loadCategories(): List<Category> {
        val text = readAsset("categories/categories.json")
        return json.decodeFromString(text)
    }

    // Personajes de una categoría.
    fun loadCharacters(category: Category): List<Character> {
        val text = readAsset("categories/${category.folder}/characters.json")
        return json.decodeFromString(text)
    }

    private fun readAsset(path: String): String {
        return context.assets.open(path).bufferedReader().use { it.readText() }
    }
}
