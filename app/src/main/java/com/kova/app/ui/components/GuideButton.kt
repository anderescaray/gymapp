package com.kova.app.ui.components

import com.kova.app.tr
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.kova.app.ui.theme.KovaTheme

private val topics get() = listOf(
    tr("Plan your week", "Prepara tu semana") to tr("In Routines, create a day and add exercises in your preferred order. Keep extra days out of the rotation so they don’t change your next suggestion in Today.", "En Rutinas, crea un día y añade los ejercicios en el orden que prefieras. Deja fuera de la rotación los días extra para que no cambien la siguiente sugerencia de Hoy."),
    tr("Meet your goal", "Completa tu objetivo") to tr("Mark essential exercises as required. If your goal is five exercises and three are required, finish those three and any two optional exercises. Each exercise needs at least one checked set with one or more reps.", "Marca los ejercicios imprescindibles como obligatorios. Si tu objetivo son cinco y tienes tres obligatorios, completa esos tres y dos opcionales. Cuenta una serie marcada con al menos una repetición por ejercicio."),
    tr("Log a set", "Registra una serie") to tr("Choose a routine in Today and start your workout. Enter weight and reps or tap the copy icon on a previous set. Check the set when you complete it. Return to Today to resume if you leave the screen. Finish your workout to see it in Calendar.", "Elige la rutina en Hoy y empieza. Introduce peso y repeticiones o toca el icono de copia de una serie anterior. Marca la serie cuando la completes. Si sales de la pantalla, vuelve a Hoy para retomar la sesión. Al terminar, finalízala para verla en el calendario."),
    tr("Manage rest", "Controla el descanso") to tr("Tap the timer to pause or adjust it. In Settings, change the duration, automatic start and vibration. Enable the floating timer to see it over other apps.", "Toca el temporizador para ajustar el tiempo o pausarlo. En Ajustes puedes cambiar la duración, el inicio automático y la vibración. Activa el descanso flotante si quieres verlo sobre otras aplicaciones."),
    tr("Track progress", "Lee tu progreso") to tr("Open an exercise from its routine. Choose a metric and tap or drag on the chart to inspect a session. Estimated 1RM uses your sets to predict the most weight you could lift for one rep. Link the same exercise across routines to share its history.", "Abre un ejercicio desde su rutina. Elige una métrica y toca o arrastra sobre la gráfica para consultar una sesión. El 1RM estimado aproxima el peso de una repetición a partir de tus series. Si haces el mismo movimiento en dos rutinas, vincula los ejercicios para compartir su historial."),
    tr("Back up your data", "Guarda una copia") to tr("In Settings, tap Export JSON and save the file off your phone. Keep the app installed when updating. Only use Import to restore a backup, as it replaces your current data.", "En Ajustes, pulsa Exportar JSON y guarda el archivo fuera del móvil. Para actualizar, conserva la app instalada. Usa Importar solo si necesitas restaurar una copia, porque reemplaza los datos actuales.")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideButton() {
    val colors = KovaTheme.colors
    var visible by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { visible = true }) {
        Surface(shape = CircleShape, color = colors.accentSoft) {
            Icon(Icons.AutoMirrored.Rounded.HelpOutline, tr("Kova guide", "Guía de Kova"), Modifier.padding(9.dp), tint = colors.accentText)
        }
    }
    if (!visible) return
    var selected by rememberSaveable { mutableIntStateOf(0) }
    ModalBottomSheet(
        onDismissRequest = { visible = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.canvas
    ) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Kova guide", "Guía de Kova"), Modifier.weight(1f), color = colors.inkPrimary, style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = { visible = false }) {
                Icon(Icons.Rounded.Close, tr("Close guide", "Cerrar guía"), tint = colors.inkPrimary)
            }
        }
        LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(topics) { index, (title, body) ->
                val expanded = selected == index
                Surface(
                    onClick = { selected = if (expanded) -1 else index },
                    modifier = Modifier.semantics { stateDescription = if (expanded) tr("Expanded", "Abierto") else tr("Collapsed", "Cerrado") },
                    color = if (expanded) colors.accentSoft else colors.surface,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.animateContentSize(tween(130)).padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("0${index + 1}", color = colors.accentText, style = MaterialTheme.typography.labelMedium)
                            Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                            Icon(if (expanded) Icons.Rounded.Remove else Icons.Rounded.Add, null, tint = colors.inkSecondary)
                        }
                        if (expanded) Text(body, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary)
                    }
                }
            }
        }
    }
}
