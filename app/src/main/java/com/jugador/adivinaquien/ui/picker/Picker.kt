package com.jugador.adivinaquien.ui.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jugador.adivinaquien.data.models.Category
import com.jugador.adivinaquien.data.models.Character
import com.jugador.adivinaquien.ui.theme.Temas
import com.jugador.adivinaquien.ui.components.BotonPrincipal
import com.jugador.adivinaquien.ui.components.Dorado
import com.jugador.adivinaquien.ui.components.Esmeralda
import com.jugador.adivinaquien.ui.components.FondoJuego
import com.jugador.adivinaquien.ui.components.Insignia
import com.jugador.adivinaquien.ui.components.Morado
import com.jugador.adivinaquien.ui.components.Tarjeta
import com.jugador.adivinaquien.ui.components.TextoSuave
import com.jugador.adivinaquien.ui.board.CharacterGrid

// Elegir categoría y elegir el personaje secreto de otro jugador.
// Se separaron de GameScreens.kt sin cambiar cómo se ven ni cómo funcionan.

@Composable
internal fun CategoryScreen(
    categories: List<Category>,
    onCategorySelected: (Category) -> Unit,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<Category?>(null) }
    val icons = mapOf(
        "celebrities" to "★",
        "heroes" to "◆",
        "anime" to "✿",
        "movies_series" to "▶",
        "food" to "●",
        "animated" to "☺"
    )
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Volver") }
                Spacer(modifier = Modifier.width(8.dp))
                Insignia("Todos verán la misma categoría", Esmeralda)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Elige una categoría",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(categories) { category ->
                    val isSelected = selected?.id == category.id
                    Card(
                        onClick = { selected = category },
                        colors = CardDefaults.cardColors(containerColor = Tarjeta),
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp),
                        modifier = Modifier.border(
                            if (isSelected) 3.dp else 1.dp,
                            if (isSelected) Dorado else TextoSuave.copy(alpha = 0.55f),
                            RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                icons[category.id] ?: "◆",
                                color = Dorado,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                category.name,
                                fontWeight = FontWeight.Bold,
                                minLines = 2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("20 personajes", color = TextoSuave)
                        }
                    }
                }
                items(listOf("Videojuegos", "Historia")) { name ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Tarjeta.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp),
                        modifier = Modifier.border(
                            1.dp, TextoSuave.copy(alpha = 0.55f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 20.dp)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Insignia("Próximo")
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(name, fontWeight = FontWeight.Bold, color = TextoSuave)
                            Text("En preparación", color = TextoSuave)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            BotonPrincipal(
                texto = selected?.let { "Confirmar categoría: ${it.name}" }
                    ?: "Elige una categoría",
                enabled = selected != null,
                color = Esmeralda
            ) { selected?.let(onCategorySelected) }
        }
    }
}

@Composable
internal fun PickerScreen(
    targetName: String,
    characters: List<Character>,
    message: String = "",
    onCharacterSelected: (Character) -> Unit
) {
    var selected by remember { mutableStateOf<Character?>(null) }
    FondoJuego {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                    .background(Morado.copy(alpha = 0.18f))
                    .border(1.dp, Dorado.copy(alpha = 0.55f), RoundedCornerShape(if (Temas.actual.buttonRadiusDp == 0) 0.dp else 18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    "Eliges para: $targetName",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Toca un personaje y confirma; nadie sabrá qué elegiste.",
                    color = TextoSuave,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSuave
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                CharacterGrid(
                    characters = characters,
                    eliminatedIds = emptySet(),
                    selectedId = selected?.id,
                    onCharacterClick = { selected = it }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            BotonPrincipal(
                texto = if (selected == null) {
                    "Elige un personaje"
                } else {
                    "Confirmar: ${selected?.name}"
                },
                enabled = selected != null,
                color = Esmeralda
            ) { selected?.let(onCharacterSelected) }
        }
    }
}
