package es.sermas.nominamir

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import es.sermas.nominamir.data.DataStoreStateRepository
import es.sermas.nominamir.data.nominaDataStore
import es.sermas.nominamir.ui.NominaApp
import es.sermas.nominamir.ui.NominaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = DataStoreStateRepository(applicationContext.nominaDataStore)
        val viewModel = ViewModelProvider(
            this,
            NominaViewModel.Factory(repository)
        )[NominaViewModel::class.java]

        setContent {
            NominaApp(
                viewModel = viewModel,
                onDarkThemeResolved = { useDark ->
                    val style = if (useDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
            )
        }
    }
}
