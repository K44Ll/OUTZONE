# OUTZONE

> **STAY IN. STAY HIDDEN.**

OUTZONE é um jogo multiplayer local de perseguição e esconderijo baseado em localização GPS. O mundo real vira o campo de jogo: os participantes compartilham suas posições, enquanto um dos celulares coordena a partida por Bluetooth.

## Status atual

Versão atual: **BUILD 1.1**

Já disponível:

- Tela inicial com a identidade visual do OUTZONE.
- Fluxo para criar uma partida.
- Fluxo para entrar em uma partida.
- Solicitação de permissões de localização e Bluetooth.
- Ativação do Bluetooth quando necessário.
- Modo de jogador aguardando convite.
- Descoberta de dispositivos Bluetooth próximos pelo host.
- Configuração do número máximo de jogadores.
- Configuração do raio da zona de jogo.
- APK de debug em `builds/BUILD 1.1.apk`.

O convite e a comunicação persistente entre os jogadores ainda serão implementados.

## Conceito

O host cria uma sala, define as configurações e coordena o estado da partida. Os demais jogadores entram na sala, ficam disponíveis para convite e participam usando localização GPS e ações locais.

As regras de papéis, captura, vitória e zonas seguras ainda estão em definição.

## Tecnologias

- Kotlin
- Jetpack Compose
- Material 3
- Android SDK
- Bluetooth clássico para descoberta local
- GPS para localização dos jogadores

## Identidade visual

A interface usa uma paleta escura e de alto contraste:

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

Pelo terminal:

```bash
./gradlew :app:assembleDebug
```

No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK será gerado em:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Instalação via ADB

Com o aparelho conectado e a depuração USB ativada:

```bash
adb devices
adb install -r "builds/BUILD 1.1.apk"
```

O dispositivo precisa permitir localização e Bluetooth para testar os fluxos de sala e descoberta.

## Permissões utilizadas

- `ACCESS_FINE_LOCATION`
- `ACCESS_COARSE_LOCATION`
- `BLUETOOTH_SCAN`
- `BLUETOOTH_CONNECT`
- `BLUETOOTH_ADVERTISE`

Em versões antigas do Android, também são declaradas as permissões legadas de Bluetooth.

## Próximos passos

1. Criar a comunicação host-jogador por Bluetooth.
2. Implementar envio e aceitação de convites.
3. Criar o estado sincronizado da partida.
4. Adicionar localização GPS em tempo real.
5. Implementar mapa e limite geográfico.
6. Definir papéis, captura e condições de vitória.
7. Implementar zonas seguras.
8. Criar a tela principal da partida.

