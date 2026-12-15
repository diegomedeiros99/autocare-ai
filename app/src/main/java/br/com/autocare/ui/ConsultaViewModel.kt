package br.com.autocare.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.autocare.domain.Consulta
import br.com.autocare.domain.Modelo
import br.com.autocare.domain.ResultadoTriagem
import br.com.autocare.domain.Triagem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado da tela (data-model.md "Estado da tela"). */
data class ConsultaUiState(
    val modelo: Modelo = Modelo.OUTRO,
    val usoSevero: Boolean = false,
    val sintoma: String = "",
    val carregando: Boolean = false,
    val resultado: ResultadoTriagem? = null,
    val ajudaAberta: Boolean = false,
) {
    val podeConsultar: Boolean get() = !carregando && sintoma.isNotBlank()
}

class ConsultaViewModel(private val triagem: Triagem) : ViewModel() {

    private val _estado = MutableStateFlow(ConsultaUiState())
    val estado: StateFlow<ConsultaUiState> = _estado.asStateFlow()

    /** Última consulta enviada; "Tentar de novo" repete exatamente ela. */
    private var ultimaConsulta: Consulta? = null

    fun escolherModelo(modelo: Modelo) = _estado.update { it.copy(modelo = modelo) }

    fun alternarUsoSevero(ativo: Boolean) = _estado.update { it.copy(usoSevero = ativo) }

    fun editarSintoma(texto: String) = _estado.update { it.copy(sintoma = texto) }

    fun consultar() {
        val atual = _estado.value
        if (!atual.podeConsultar) return
        executar(Consulta(atual.modelo, atual.usoSevero, atual.sintoma.trim()))
    }

    fun tentarDeNovo() {
        val consulta = ultimaConsulta ?: return
        if (_estado.value.carregando) return
        executar(consulta)
    }

    private fun executar(consulta: Consulta) {
        ultimaConsulta = consulta
        _estado.update { it.copy(carregando = true, resultado = null) }
        viewModelScope.launch {
            val resultado = triagem.consultar(consulta)
            _estado.update { it.copy(carregando = false, resultado = resultado) }
        }
    }
}
