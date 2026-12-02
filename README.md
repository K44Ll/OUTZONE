# OUTZONE

> **STAY IN. STAY HIDDEN.**

OUTZONE é um jogo multiplayer local de perseguição e esconderijo baseado em GPS. Ruas, praças e espaços abertos viram o campo de jogo, enquanto um celular coordena a partida por Bluetooth.

## Status atual

Versão: **BUILD 1.2.1**

### Implementado

- Tela inicial e salas de host/jogador em Jetpack Compose.
- Permissões de localização, Bluetooth, descoberta, conexão e anúncio.
- Configuração de jogadores, tamanho da zona e tempo para se esconder.
- Partida normal bloqueada sem jogador convidado.
- Simulação com mock players apenas em build `DEBUG`.
- Tela principal mobile-first com mapa em estilo radar.
- Safe zone atual e próxima zona exibidas no mapa.
- Fases do Jammer de GPS: esconder, zona estacionária, avisos e três fechamentos.
- Temporizador e avanço funcional entre as fases.
- Jogadores mockados com posições, host, pegador e marcação fora da zona.
- Lista de jogadores sobre o radar com status em tempo real.
- Botão `TAG` para confirmar que um jogador foi pego.
- Menu de debug pelo botão `DEBUG` ou ao chacoalhar o aparelho.
- Debug com jogadores mockados, host, pegador, timer, fases, marcações e log interno.
- Debug isolado de builds de produção por `BuildConfig.DEBUG`.
- Ícone adaptativo com identidade visual de radar OUTZONE.

O estado da partida e a simulação estão funcionais localmente. A sincronização real entre celulares, convites via canal Bluetooth e GPS compartilhado ainda são etapas futuras.

## Conceito

O host cria uma sala, define as configurações e coordena o estado da partida. Os jogadores entram, aguardam convite e participam usando localização e comunicação local.

O sistema de safe zone se chama **Jammer de GPS**. Jogadores que permanecem fora da zona atual são marcados em tempo real; o botão `TAG` registra a captura de um jogador.

## Tecnologias

- Kotlin
- Jetpack Compose
- Material 3
- Android SDK
- Bluetooth clássico para descoberta local
- Sensor acelerômetro para o gesto de debug
- GPS preparado para integração com a partida

## Identidade visual

| Cor | Hexadecimal |
| --- | --- |
| Fundo | `#0B0D10` |
| Superfície | `#171B22` |
| Slate | `#343C48` |
| Laranja | `#FF6B35` |
| Vermelho | `#EF4444` |
| Texto claro | `#F1F5F9` |
| Texto secundário | `#929BA8` |

## Como executar

Abra o projeto no Android Studio e execute a configuração `app` em um dispositivo Android ou emulador.

```powershell
.\gradlew.bat :app:assembleDebug
```

APK padrão:

```text
app/build/outputs/apk/debug/app-debug.apk
```

APK da entrega:

```text
builds/BUILD 1.2.1.apk
```

## Instalação via ADB

Com o aparelho conectado e a depuração USB ativada:

```powershell
adb devices
adb install -r "builds/BUILD 1.2.apk"
```

Para testar, permita localização e Bluetooth. Em uma build de debug, abra uma partida simulada e use o botão `DEBUG` no topo ou chacoalhe o aparelho.

## Permissões

- `ACCESS_FINE_LOCATION`
- `ACCESS_COARSE_LOCATION`
- `BLUETOOTH_SCAN`
- `BLUETOOTH_CONNECT`
- `BLUETOOTH_ADVERTISE`

As permissões legadas de Bluetooth também são declaradas para versões antigas do Android.

## Organização do código

- `MainActivity.kt`: navegação, permissões, salas e sensores.
- `GameModels.kt`: fases, jogadores e estado da partida.
- `GameSession.kt`: regras locais, timers, safe zone, mock players e eventos.
- `GameScreen.kt`: radar, lista de jogadores, status e painel de debug.
- `ShakeDetector.kt`: detecção do gesto de chacoalhar.

## Próximos passos

1. Implementar comunicação host-jogador por Bluetooth.
2. Enviar e aceitar convites de forma real.
3. Sincronizar estado, timers e fases entre celulares.
4. Integrar localização GPS real e mapa geográfico.
5. Definir regras finais de papéis, vitória e captura.
6. Persistir e sincronizar as zonas seguras.
