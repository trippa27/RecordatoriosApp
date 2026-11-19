package com.example.recordatoriosapp



import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.recordatoriosapp.ui.theme.RecordatoriosAppTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider


object Rutas {
    const val LISTADO = "listado"
    const val CREACION = "creacion"
    const val DETALLE = "detalle/{recordatorioId}"

    fun detalleConId(id: Int): String = "detalle/$id"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RecordatoriosAppTheme {
                RecordatoriosAppNav()
            }
        }
    }
}

@Composable
fun RecordatoriosAppNav() {
    val viewModel: RecordatoriosViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RecordatoriosViewModel(RecordatorioRepositoryEnMemoria()) as T
            }
        }
    )
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Rutas.LISTADO
    ) {
        composable(route = Rutas.LISTADO) {
            val listadoState by viewModel.listadoState.collectAsStateWithLifecycle()

            PantallaListado(
                state = listadoState,
                onCrearRecordatorio = {
                    viewModel.resetearFormulario()
                    navController.navigate(Rutas.CREACION)
                },
                onRecordatorioClick = { id ->
                    navController.navigate(Rutas.detalleConId(id))
                },
                onReintentar = { viewModel.cargarRecordatorios() },
                onSimularVacio = { viewModel.simularEstadoVacio() },
                onSimularError = { viewModel.simularEstadoError() }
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
                onGuardar = { simularError -> viewModel.guardarRecordatorio(simularError) },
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
                onVolver = { navController.popBackStack() }
            )
        }
    }
}