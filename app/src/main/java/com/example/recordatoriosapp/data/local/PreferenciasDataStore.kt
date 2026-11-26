package com.example.recordatoriosapp.data.local



import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// 1. Única instancia de DataStore a nivel de aplicación (delegado Singleton por archivo)
private val Context.preferenciasDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "preferencias_recordatorios"
)

// 2. Opciones tipadas con recuperación segura ante valores desconocidos o ausentes
enum class TemaApp(val etiqueta: String) {
    SISTEMA("Sistema"),
    CLARO("Claro"),
    OSCURO("Oscuro");

    companion object {
        fun desdeValor(valor: String?): TemaApp =
            entries.find { it.name == valor } ?: SISTEMA
    }
}

enum class CriterioOrden(val etiqueta: String) {
    FECHA_RECIENTE("Más recientes"),
    PRIORIDAD_ALTA("Mayor prioridad"),
    TITULO_AZ("Título (A-Z)");

    companion object {
        fun desdeValor(valor: String?): CriterioOrden =
            entries.find { it.name == valor } ?: FECHA_RECIENTE
    }
}

// 3. Modelo propio de preferencias desacoplado de las claves crudas de DataStore
data class PreferenciasApp(
    val tema: TemaApp = TemaApp.SISTEMA,
    val mostrarCompletados: Boolean = true,
    val orden: CriterioOrden = CriterioOrden.FECHA_RECIENTE
)

// 4. Gestor de preferencias con claves tipadas, Flow reactivo y manejo de IOException
class GestorPreferencias(private val context: Context) {

    private object Claves {
        val TEMA = stringPreferencesKey("tema_app")
        val MOSTRAR_COMPLETADOS = booleanPreferencesKey("mostrar_completados")
        val CRITERIO_ORDEN = stringPreferencesKey("criterio_orden")
    }

    val preferenciasFlow: Flow<PreferenciasApp> = context.preferenciasDataStore.data
        .catch { excepcion ->
            // Ante un error de lectura recuperable, emitimos preferencias vacías
            // para aplicar los valores predeterminados sin cerrar la app
            if (excepcion is IOException) {
                emit(emptyPreferences())
            } else {
                throw excepcion
            }
        }
        .map { prefs ->
            PreferenciasApp(
                tema = TemaApp.desdeValor(prefs[Claves.TEMA]),
                mostrarCompletados = prefs[Claves.MOSTRAR_COMPLETADOS] ?: true,
                orden = CriterioOrden.desdeValor(prefs[Claves.CRITERIO_ORDEN])
            )
        }

    suspend fun actualizarTema(tema: TemaApp) {
        context.preferenciasDataStore.edit { prefs ->
            prefs[Claves.TEMA] = tema.name
        }
    }

    suspend fun actualizarMostrarCompletados(mostrar: Boolean) {
        context.preferenciasDataStore.edit { prefs ->
            prefs[Claves.MOSTRAR_COMPLETADOS] = mostrar
        }
    }

    suspend fun actualizarOrden(orden: CriterioOrden) {
        context.preferenciasDataStore.edit { prefs ->
            prefs[Claves.CRITERIO_ORDEN] = orden.name
        }
    }

    // Utilidad para comprobar y documentar cómo responde la app ante un valor inválido guardado
    suspend fun simularDatoInvalidoEnOrden() {
        context.preferenciasDataStore.edit { prefs ->
            prefs[Claves.CRITERIO_ORDEN] = "VALOR_CORRUPTO_NO_VALIDO"
        }
    }
}