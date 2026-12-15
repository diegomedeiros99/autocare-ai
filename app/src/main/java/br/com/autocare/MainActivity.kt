package br.com.autocare

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.autocare.data.BaseTecnicaLoader
import br.com.autocare.data.DecisionsClientHttp
import br.com.autocare.data.EmbeddingClientHttp
import br.com.autocare.data.GeminiClientHttp
import br.com.autocare.data.GeminiHttp
import br.com.autocare.domain.LIMIAR_SIMILARIDADE
import br.com.autocare.domain.Retriever
import br.com.autocare.domain.Triagem
import br.com.autocare.ui.ConsultaScreen
import br.com.autocare.ui.ConsultaViewModel
import br.com.autocare.ui.theme.AutoCareTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Dependências montadas à mão (sem Hilt; research.md R9). Só roda quando o
        // ViewModel ainda não existe (não repete em rotação de tela).
        val fabrica = viewModelFactory {
            initializer {
                val base = assets.open("base_tecnica.json").use(BaseTecnicaLoader::carregar)
                val http = GeminiHttp(BuildConfig.GEMINI_API_KEY)
                ConsultaViewModel(
                    Triagem(
                        decisions = DecisionsClientHttp(http),
                        embedding = EmbeddingClientHttp(http),
                        gemini = GeminiClientHttp(http),
                        retriever = Retriever(base, LIMIAR_SIMILARIDADE),
                        registrar = { if (BuildConfig.DEBUG) Log.d("AutoCare/Decisao", it) },
                    )
                )
            }
        }

        setContent {
            AutoCareTheme {
                ConsultaScreen(viewModel(factory = fabrica))
            }
        }
    }
}
