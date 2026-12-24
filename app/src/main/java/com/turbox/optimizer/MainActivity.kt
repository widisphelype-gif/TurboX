package com.turbox.optimizer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
                    onConnect = { callback -> requestShizukuPermission(callback) },
                    onOpenWirelessDebugging = { openWirelessDebuggingSettings() },
                    onCheckConnection = { checkShizukuConnection() },
                    onReadDisplay = { callback -> executor.execute { callback(readDisplayInfo()) } },
                    onApplyScale = { scale, callback -> executor.execute { callback(applyResolutionScale(scale)) } },
                    onRestore = { callback -> executor.execute { callback(restoreDisplay()) } },
                    onStartCounter = { enableFloatingCounter() }
                )
            }
        }
    }

    private fun enableFloatingCounter() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startService(Intent(this, FloatingCounterService::class.java))
    }

    private fun openWirelessDebuggingSettings() {
        try {
            startActivity(Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS"))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }
    }

    private fun checkShizukuConnection(): String = when {
        !Shizuku.pingBinder() -> "Shizuku ainda não está ativo. Ative a Depuração sem fio, pareie pelo app Shizuku e toque em Iniciar."
        Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED -> "Conectado! Shizuku está ativo e autorizado."
        else -> "Shizuku está ativo. Falta autorizar o TurboX."
    }

    private fun requestShizukuPermission(callback: (String) -> Unit) {
        if (!Shizuku.pingBinder()) {
            callback("Shizuku não está ativo. Abra a Depuração sem fio e inicie o Shizuku primeiro.")
            return
        }
        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            callback("Conectado! Shizuku já autorizou o TurboX.")
            return
        }
        Shizuku.addRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                callback(if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    "Permissão concedida! TurboX conectado pelo Shizuku."
                else "Permissão negada. Autorize o TurboX na solicitação do Shizuku.")
            }
        }
        Shizuku.requestPermission(permissionRequestCode)
        callback("Solicitação enviada. Aceite a permissão do TurboX na tela do Shizuku.")
    }

    private fun runShell(command: String): String {
        check(Shizuku.pingBinder()) { "Shizuku não está conectado." }
        check(Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            "Permissão do Shizuku não concedida."
        }
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        return process.inputStream.bufferedReader().use { it.readText() }.trim()
    }

    private fun readDisplayInfo(): String = try { runShell("wm size; wm density") }
    catch (e: Exception) { "Erro: ${e.message}" }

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
    } catch (e: Exception) { "Não foi possível alterar: ${e.message}" }

    private fun restoreDisplay(): String = try {
        runShell("wm size reset && wm density reset")
        "Resolução e densidade voltaram ao padrão do Android."
    } catch (e: Exception) { "Não foi possível restaurar: ${e.message}" }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun TurboXScreen(
    onConnect: ((String) -> Unit) -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onCheckConnection: () -> String,
    onReadDisplay: ((String) -> Unit) -> Unit,
    onApplyScale: (Int, (String) -> Unit) -> Unit,
    onRestore: ((String) -> Unit) -> Unit,
    onStartCounter: () -> Unit
) {
    var scale by remember { mutableIntStateOf(80) }
    var status by remember { mutableStateOf("Conecte o Shizuku para liberar os ajustes.") }
    var displayInfo by remember { mutableStateOf("Ainda não consultado") }
    var busy by remember { mutableStateOf(false) }
    var selectedProfile by remember { mutableStateOf("Equilibrado") }

    Scaffold { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("TurboX", style = MaterialTheme.typography.headlineLarge)
            Text("Central de ajustes, monitoramento e ferramentas Android.")
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Conexão ADB / Shizuku", style = MaterialTheme.typography.titleLarge)
                    Text("Conexão sem cabo usando a Depuração sem fio do Android. O pareamento é feito pelo Android e o Shizuku libera os comandos ADB para o TurboX.")
                    Button(onClick = onOpenWirelessDebugging, modifier = Modifier.fillMaxWidth()) { Text("1. Abrir Depuração sem fio") }
                    Text("Ative a opção no Android. Depois, no app Shizuku, escolha parear, informe o código exibido pelo Android e toque em Iniciar.")
                    Button(onClick = { onConnect { status = it } }, modifier = Modifier.fillMaxWidth()) { Text("2. Autorizar TurboX no Shizuku") }
                    OutlinedButton(onClick = { status = onCheckConnection() }, modifier = Modifier.fillMaxWidth()) { Text("Verificar conexão") }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Contador flutuante", style = MaterialTheme.typography.titleLarge)
                    Text("Mostra o tempo da sessão e a taxa de atualização da tela em Hz por cima de outros apps.")
                    Button(onClick = onStartCounter, modifier = Modifier.fillMaxWidth()) { Text("Ativar contador na tela") }
                    Text("FPS real de jogos ainda não é medido. Hz indica a atualização máxima/configurada da tela, não os FPS entregues pelo jogo.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Resolução e DPI", style = MaterialTheme.typography.titleLarge)
                    Text("A alteração afeta o Android inteiro, não somente um jogo.")
                    Text("Escala de resolução: ${scale}%")
                    Slider(value = scale.toFloat(), onValueChange = { scale = it.toInt() }, valueRange = 75f..90f, steps = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(90, 80, 75).forEach { value -> OutlinedButton(onClick = { scale = value }) { Text("${value}%") } }
                    }
                    Button(enabled = !busy, onClick = { busy = true; onApplyScale(scale) { status = it; busy = false } }, modifier = Modifier.fillMaxWidth()) { Text("Aplicar resolução") }
                    OutlinedButton(enabled = !busy, onClick = { busy = true; onRestore { status = it; busy = false } }, modifier = Modifier.fillMaxWidth()) { Text("Restaurar resolução e DPI") }
                    OutlinedButton(onClick = { onReadDisplay { displayInfo = it } }, modifier = Modifier.fillMaxWidth()) { Text("Ler resolução atual") }
                    Text(displayInfo)
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Perfis de desempenho", style = MaterialTheme.typography.titleLarge)
                    listOf("Economia", "Equilibrado", "Desempenho").forEach { profile ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(profile)
                            RadioButton(selected = selectedProfile == profile, onClick = { selectedProfile = profile })
                        }
                    }
                    Text("Perfil selecionado: ${selectedProfile}. Nesta versão, os perfis são seletores visuais; não alteram clocks ou limites térmicos.", style = MaterialTheme.typography.bodySmall)
                }
            }
            FeatureCard("Jogos", "Atalhos para perfis por jogo, lista de apps e configurações individuais. Integração automática por jogo ainda será adicionada.")
            FeatureCard("Monitoramento", "Painel de RAM e armazenamento com APIs do Android; uso detalhado de CPU depende das permissões e do fabricante.")
            FeatureCard("Bateria e temperatura", "Consulte nível, estado de carga e temperatura reportada pelo Android. Não força resfriamento nem desativa proteções.")
            FeatureCard("Rede", "Diagnóstico de conexão, tipo de rede e estado do Wi-Fi. Não modifica senhas nem contorna controles da rede.")
            FeatureCard("Sistema", "Ajustes de animação e preferências compatíveis, sempre com opção de voltar ao padrão.")
            FeatureCard("Ferramentas ADB", "Comandos de leitura e ajustes reversíveis via Shizuku, com confirmação antes de executar.")
            FeatureCard("Histórico e restauração", "Registro dos ajustes aplicados e atalhos para desfazer alterações.")
            Text("Compatibilidade varia conforme Android, fabricante e permissões. O TurboX não promete aumentar FPS além do que o aparelho consegue entregar.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            Text("Área planejada para expansão", style = MaterialTheme.typography.labelSmall)
        }
    }
}