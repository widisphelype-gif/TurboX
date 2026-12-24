# TurboX

Aplicativo Android de otimização e diagnóstico, com interface e implementação próprias. O VOID ADB serve como referência de categorias e experiência; este projeto não copia código nem recursos proprietários.

## Estado atual

- [x] Projeto Android nativo com Kotlin e Jetpack Compose
- [x] Integração inicial com Shizuku
- [x] Tela de resolução com perfis de 90%, 80% e 75%
- [x] Leitura da resolução e densidade atuais
- [x] Restauração dos padrões do Android
- [ ] Salvar e restaurar exatamente os valores anteriores
- [ ] Perfis automáticos por jogo
- [ ] Limite de FPS por jogo, quando suportado
- [ ] Monitoramento de temperatura, bateria e memória
- [ ] Diagnóstico de rede
- [ ] Histórico e verificação de cada ajuste
- [ ] Perfis equilibrado, desempenho e bateria
- [ ] Ferramentas adicionais e compatibilidade por fabricante

## Requisitos

- Android 8.0 ou superior
- Android Studio com JDK 17
- Shizuku instalado e iniciado
- Permissão do TurboX concedida dentro do Shizuku

O app não precisa de root quando o Shizuku está iniciado pelo modo ADB. Em aparelhos com root, o Shizuku também pode usar o acesso disponível no aparelho.

## Resolução

A primeira versão altera a resolução global do Android por meio do comando wm size. Isso afeta a interface do sistema e os aplicativos; ainda não é um ajuste isolado por jogo. A restauração atual usa wm size reset e wm density reset.

Antes de usar em partidas, teste os ajustes com cuidado. A compatibilidade varia por aparelho. O projeto vai evoluir para salvar o estado anterior e restaurá-lo automaticamente.

## Compilar

Abra o projeto no Android Studio, sincronize o Gradle e compile o módulo app.

Package: com.turbox.optimizer
