package com.example.recordatoriosapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.recordatoriosapp.data.local.GestorPreferencias
import com.example.recordatoriosapp.data.local.RecordatoriosDatabase
import com.example.recordatoriosapp.data.local.TemaApp
import com.example.recordatoriosapp.data.remote.RetrofitClient
import com.example.recordatoriosapp.data.repository.MonitorConectividad
import com.example.recordatoriosapp.data.repository.RepositorioRecordatorios
import com.example.recordatoriosapp.data.repository.RepositorioRecordatoriosLocalFirst
import com.example.recordatoriosapp.ui.theme.RecordatoriosAppTheme

object Rutas {
    const val LISTADO = "listado"
    const val CREACION = "creacion"
    const val DETALLE = "detalle/{recordatorioId}"

    fun detalleConId(id: Int): String = "detalle/$id"
}

class MainActivity : ComponentActivity() {

    private val repositorio: RepositorioRecordatorios by lazy {
        val db = RecordatoriosDatabase.obtenerInstancia(applicationContext)
        RepositorioRecordatoriosLocalFirst(
            dao = db.recordatorioDao(),
            preferencias = GestorPreferencias(applicationContext),
            apiService = RetrofitClient.apiService,
            monitorConectividad = MonitorConectividad(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RecordatoriosAppRoot(repositorio = repositorio)
        }
    }
}

@Composable
fun RecordatoriosAppRoot(repositorio: RepositorioRecordatorios) {
    val viewModel: RecordatoriosViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RecordatoriosViewModel(repositorio) as T
            }
        }
    )

    val preferencias by viewModel.preferenciasState.collectAsStateWithLifecycle()
    val usarTemaOscuro = when (preferencias.tema) {
        TemaApp.CLARO -> false
        TemaApp.OSCURO -> true
        TemaApp.SISTEMA -> isSystemInDarkTheme()
    }

    RecordatoriosAppTheme(darkTheme = usarTemaOscuro) {
        RecordatoriosAppNav(viewModel = viewModel)
    }
}

@Composable
fun RecordatoriosAppNav(viewModel: RecordatoriosViewModel) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Rutas.LISTADO
    ) {
        composable(route = Rutas.LISTADO) {
            val listadoState by viewModel.listadoState.collectAsStateWithLifecycle()
            val preferencias by viewModel.preferenciasState.collectAsStateWithLifecycle()
            val filtroPrioridad by viewModel.filtroPrioridad.collectAsStateWithLifecycle()
            val estaConectado by viewModel.estaConectado.collectAsStateWithLifecycle()
            val syncState by viewModel.syncState.collectAsStateWithLifecycle()

            PantallaListado(
                state = listadoState,
                preferencias = preferencias,
                filtroPrioridad = filtroPrioridad,
                estaConectado = estaConectado,
                syncState = syncState,
                onCrearRecordatorio = {
                    viewModel.resetearFormulario()
                    navController.navigate(Rutas.CREACION)
                },
                onRecordatorioClick = { id ->
                    navController.navigate(Rutas.detalleConId(id))
                },
                onAlternarCompletado = viewModel::alternarCompletado,
                onFiltroPrioridadChange = viewModel::cambiarFiltroPrioridad,
                onSincronizar = { viewModel.sincronizar(descargarRemotos = true) },
                onLimpiarMensajeSync = viewModel::limpiarMensajeSync,
                onActualizarTema = viewModel::actualizarTema,
                onActualizarMostrarCompletados = viewModel::actualizarMostrarCompletados,
                onActualizarOrden = viewModel::actualizarOrden,
                onSimularDatoInvalido = viewModel::simularDatoInvalidoEnPreferencias
            )
        }

        composable(route = Rutas.CREACION) {
            val creacionState by viewModel.creacionState.collectAsStateWithLifecycle()

            PantallaCreacion(
                state = creacionState,
                onTituloChange = viewModel::onTituloChange,
                onDescripcionChange = viewModel::onDescripcionChange,
                onCategoriaSelect = viewModel::onCategoriaSelect,
                onPrioridadSelect = viewModel::onPrioridadSelect,
                onGuardar = viewModel::guardarRecordatorio,
                onCancelar = {
                    viewModel.resetearFormulario()
                    navController.popBackStack()
                },
                onGuardadoExitoso = {
                    viewModel.resetearFormulario()
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Rutas.DETALLE,
            arguments = listOf(
                navArgument("recordatorioId") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val recordatorioId = backStackEntry.arguments?.getInt("recordatorioId") ?: -1
            val detalle by viewModel.detalleState.collectAsStateWithLifecycle()

            LaunchedEffect(recordatorioId) {
                viewModel.cargarDetalle(recordatorioId)
            }

            PantallaDetalle(
                recordatorio = detalle,
                onVolver = { navController.popBackStack() },
                onEditar = { recordatorio ->
                    viewModel.cargarParaEdicion(recordatorio)
                    navController.navigate(Rutas.CREACION)
                },
                onAlternarCompletado = viewModel::alternarCompletado,
                onEliminar = { id ->
                    viewModel.eliminarRecordatorio(id) {
                        navController.popBackStack()
                    }
                }
            )
        }
    }
}