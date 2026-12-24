package com.turbox.optimizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val permissionRequestCode = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TurboXScreen(
                    onConnect = { requestShizukuPermission() },
                    onReadDisplay = { callback -> executor.execute { callback(readDisplayInfo()) } },
                    onApplyScale = { scale, callback -> executor.execute { callback(applyResolutionScale(scale)) } },
                    onRestore = { callback -> executor.execute { callback(restoreDisplay()) } }
                )
            }
        }
    }

    private fun requestShizukuPermission() {
        if (!Shizuku.pingBinder()) return
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        Shizuku.addRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode && grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                // Permission granted; user can now read or change display settings.
            }
        }
        Shizuku.requestPermission(permissionRequestCode)
    }

    private fun runShell(command: String): String {
        check(Shizuku.pingBinder()) { "Shizuku não está conectado." }
        check(Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            "Permissão do Shizuku não concedida."
        }
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        return process.inputStream.bufferedReader().use { it.readText() }.trim()
    }

    private fun readDisplayInfo(): String = try {
        runShell("wm size; wm density")
    } catch (e: Exception) {
        "Erro: ${e.message}"
    }

    private fun applyResolutionScale(scale: Int): String = try {
        require(scale in 75..90) { "Escolha um perfil entre 75% e 90%." }
        val output = runShell("wm size")
        val match = Regex("(?:Physical|Override) size: (\\d+)x(\\d+)").find(output)
            ?: error("Não consegui identificar a resolução atual.")
        val width = match.groupValues[1].toInt()
        val height = match.groupValues[2].toInt()
        val newWidth = (width * scale / 100).coerceAtLeast(480)
        val newHeight = (height * scale / 100).coerceAtLeast(800)
        runShell("wm size ${newWidth}x${newHeight}")
        "Resolução aplicada: ${newWidth}x${newHeight} (${scale}%)."
    } catch (e: Exception) {
        "Não foi possível alterar: ${e.message}"
    }

    private fun restoreDisplay(): String = try {
        runShell("wm size reset && wm density reset")
        "Resolução e densidade voltaram ao padrão do Android."
    } catch (e: Exception) {
        "Não foi possível restaurar: ${e.message}"
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun TurboXScreen(
    onConnect: () -> Unit,
    onReadDisplay: ((String) -> Unit) -> Unit,
    onApplyScale: (Int, (String) -> Unit) -> Unit,
    onRestore: ((String) -> Unit) -> Unit
) {
    var scale by remember { mutableIntStateOf(80) }
    var status by remember { mutableStateOf("Conecte o Shizuku para liberar os ajustes.") }
    var displayInfo by remember { mutableStateOf("Ainda não consultado") }
    var busy by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("TurboX", style = MaterialTheme.typography.headlineLarge)
            Text("Otimização Android com ajustes reversíveis.", style = MaterialTheme.typography.bodyMedium)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Conexão ADB", style = MaterialTheme.typography.titleLarge)
                    Text("O TurboX usa Shizuku para executar ajustes autorizados pelo usuário.")
                    Button(onClick = onConnect, modifier = Modifier.fillMaxWidth()) { Text("Conectar ao Shizuku") }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Resolução da tela", style = MaterialTheme.typography.titleLarge)
                    Text("Ajuste temporário da resolução do Android. Nesta primeira versão, a mudança vale para o sistema inteiro, não apenas para um jogo.")
                    Text("Perfil: ${scale}%")
                    Slider(value = scale.toFloat(), onValueChange = { scale = it.toInt() }, valueRange = 75f..90f, steps = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { scale = 90 }) { Text("90%") }
                        OutlinedButton(onClick = { scale = 80 }) { Text("80%") }
                        OutlinedButton(onClick = { scale = 75 }) { Text("75%") }
                    }
                    Button(enabled = !busy, onClick = {
                        busy = true
                        onApplyScale(scale) { status = it; busy = false }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Aplicar resolução") }
                    OutlinedButton(enabled = !busy, onClick = {
                        busy = true
                        onRestore { status = it; busy = false }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Restaurar padrão") }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { onReadDisplay { displayInfo = it } }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ler resolução atual")
                    }
                    Text(displayInfo, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Próximas áreas: perfis por jogo, FPS, monitoramento, temperatura, memória, rede, ferramentas e histórico.")
            Text("A compatibilidade varia conforme o aparelho, Android e versão do Shizuku.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
