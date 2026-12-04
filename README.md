# OUTZONE

> **STAY IN. STAY HIDDEN.**

OUTZONE é um jogo Android de perseguição e esconderijo multiplayer local. A partida transforma uma área do mundo real em um campo de jogo usando GPS, Bluetooth e um celular host para coordenar os participantes.

Este documento serve para dois públicos:

- **Jogadores:** instalação, permissões e como participar de uma partida.
- **Contribuidores:** arquitetura, fluxo técnico, debug, build e próximos pontos de desenvolvimento.

## Estado do projeto

Versão atual: **BUILD 1.4**

O projeto está em desenvolvimento ativo. A versão atual já possui o fluxo principal local, comunicação Bluetooth RFCOMM, sincronização de estado, GPS, safe zone, captura e persistência local. Ainda é necessário testar a comunicação em diferentes modelos de celulares e melhorar o mapa geográfico real.

## Como o jogo funciona

Uma partida possui dois tipos de participante:

- **Host:** cria a sala, define as configurações, escolhe o pegador e coordena o estado da partida.
- **Jogadores escondidos:** entram na sala, compartilham sua posição e tentam permanecer ativos até o fim do Jammer de GPS.
- **Pegador:** é escolhido pelo host e pode capturar os jogadores escondidos usando a ação `TAG`.

### Regras atuais

1. A partida possui um pegador e um ou mais jogadores escondidos.
2. O host define o número máximo de jogadores, o tamanho da zona e o tempo inicial para se esconder.
3. O jogo começa na fase de esconderijo.
4. A safe zone é controlada pelo **Jammer de GPS**.
5. Jogadores fora da safe zone são marcados enquanto permanecerem fora dela.
6. Um jogador capturado não pode ser capturado novamente.
7. O pegador vence quando todos os jogadores escondidos são capturados.
8. Os escondidos vencem quando o terceiro olho termina e ainda existe pelo menos um sobrevivente.
9. O resultado da partida é sincronizado pelo host e persistido localmente.

### Fases do Jammer de GPS

| Fase | Comportamento |
| --- | --- |
| Tempo para se esconder | A zona permanece estática e os jogadores procuram esconderijos. |
| Zona estacionária | A zona continua parada por dois minutos. |
| Aviso do olho | A próxima zona é exibida antecipadamente no radar. |
| Fechamento | A zona atual diminui suavemente até o próximo raio. |
| Terceiro olho concluído | O jogo verifica os sobreviventes e define o vencedor. |

## Fluxo para jogadores

### Entrar em uma partida

1. Instale o APK em todos os celulares.
2. Abra o OUTZONE.
3. Toque em **Entrar em partida**.
4. Conceda as permissões solicitadas.
5. Aceite a solicitação do sistema para deixar o Bluetooth detectável.
6. Permaneça nessa tela aguardando o convite do host.
7. Quando o convite aparecer, toque em **Aceitar convite**.

### Criar uma partida

1. Toque em **Criar partida**.
2. Escolha o limite de jogadores.
3. Escolha o tamanho da zona em metros.
4. Abra a sala.
5. Toque em **Procurar jogadores**.
6. Convide os dispositivos encontrados.
7. Defina o tempo para se esconder e o pegador.
8. Inicie a partida depois de convidar pelo menos um jogador.

O jogador precisa permanecer com Bluetooth e localização ativos durante a partida.

## Comunicação local

O projeto usa Bluetooth clássico com RFCOMM e um UUID fixo de serviço:

```text
7e1b0f68-4cc2-4d7c-9a77-6a28b8a4d901
```

O fluxo atual é:

1. O jogador abre um servidor RFCOMM no modo “Entrar em partida”.
2. O host encontra o dispositivo usando descoberta Bluetooth.
3. O host abre uma conexão RFCOMM e envia uma mensagem `INVITE`.
4. O jogador aceita e responde com `ACCEPT`.
5. O host adiciona o jogador à partida.
6. O host transmite mensagens `STATE` com a partida autoritativa.
7. O cliente envia mensagens `POS` com sua posição local.

O host é a fonte de verdade para fases, timers, safe zone, captura e resultado.

## Protocolo atual

As mensagens são linhas de texto UTF-8 separadas por quebra de linha.

### Convite

```text
INVITE|roomId|maxPlayers|zoneMeters
```

### Aceitação

```text
ACCEPT|nomeBase64
```

### Posição

```text
POS|nomeBase64|x|y
```

As coordenadas `x` e `y` são normalizadas entre `0.0` e `1.0` no radar local.

### Estado

O estado inclui fase, timer, raios da safe zone, etapa atual, configuração, resultado e jogadores. A implementação de serialização está em `GameProtocol.kt`.

## GPS e mapa

O primeiro ponto GPS recebido pela partida vira a origem local do jogador. As atualizações seguintes são convertidas para coordenadas normalizadas usando:

- latitude;
- longitude;
- latitude atual para corrigir a escala longitudinal;
- tamanho da zona configurado pelo host.

A tela atual usa um radar estilizado para visualizar a partida. A integração com tiles de ruas e mapa geográfico ainda pode ser adicionada usando uma solução como Google Maps ou OpenStreetMap.

## Modo de debug

O modo de debug existe apenas em builds `DEBUG` e não deve aparecer em uma build de produção.

### Como abrir

- Toque no botão `DEBUG` no topo da GameScreen; ou
- chacoalhe o aparelho com três movimentos fortes.

O detector possui cooldown para evitar abertura acidental.

### Recursos disponíveis

- Adicionar jogadores mockados.
- Remover jogadores.
- Alterar host.
- Alterar pegador.
- Avançar fases.
- Adicionar ou remover segundos do timer.
- Forçar marcação fora da zona.
- Visualizar o log interno.
- Testar captura e resultado.

Para iniciar uma partida sem outros celulares, use `SIMULAR COM MOCK PLAYERS` na sala do host. Essa opção só aparece em debug.

## Arquitetura do projeto

O código principal está em `app/src/main/java/com/example/outzone`:

| Arquivo | Responsabilidade |
| --- | --- |
| `MainActivity.kt` | Navegação, permissões, Bluetooth inicial e sensores. |
| `GameModels.kt` | Modelos de jogadores, fases, resultado e estado da partida. |
| `GameSession.kt` | Regras da partida, timer, safe zone, captura, GPS e estado local. |
| `GameScreen.kt` | Radar, lista de jogadores, timer, status e debug. |
| `BluetoothTransport.kt` | Servidor, cliente e conexões RFCOMM. |
| `GameProtocol.kt` | Serialização e leitura das mensagens de rede. |
| `GameStateStore.kt` | Persistência do estado em `SharedPreferences`. |
| `ShakeDetector.kt` | Detecção do gesto de chacoalhar. |

### Princípios importantes

- A lógica de jogo deve permanecer fora dos composables.
- O host deve continuar sendo a fonte de verdade da partida.
- O estado sincronizado deve ser serializável e compatível entre os celulares.
- Funcionalidades de debug devem continuar protegidas por `BuildConfig.DEBUG`.
- Mudanças no protocolo devem ser documentadas neste README.
- Evite colocar regras diretamente em `MainActivity` ou em componentes visuais.

## Requisitos para desenvolvimento

- Android Studio atualizado.
- JDK 11 ou compatível com a configuração local do Gradle.
- Android SDK configurado.
- Dispositivo Android com Bluetooth e GPS para testes reais.
- Para testar comunicação, use pelo menos dois celulares.

O projeto usa:

- Kotlin;
- Jetpack Compose;
- Material 3;
- Android SDK 37;
- `minSdk 24`;
- `targetSdk 37`.

## Build

No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

Em sistemas Unix:

```bash
./gradlew :app:assembleDebug
```

APK gerada pelo Gradle:

```text
app/build/outputs/apk/debug/app-debug.apk
```

APK da última entrega:

```text
builds/BUILD 1.4.apk
```

## Relatório da revisão — BUILD 1.4

Foi feita uma revisão do fluxo de partida, estado, Bluetooth, GPS, persistência, permissões e interface.

### Problemas corrigidos

- O estado inicial não cria mais jogadores fictícios em partidas normais; mock players continuam disponíveis somente no debug.
- O host agora precisa selecionar um pegador válido antes de iniciar uma partida real.
- A captura normal valida o papel de quem está realizando o `TAG`; apenas o pegador pode capturar.
- O `TAG` não pode ser aplicado duas vezes no mesmo jogador nem em outro pegador.
- O resultado da partida é mantido no estado sincronizado e exibido na interface.
- A gravação do estado foi separada das atualizações frequentes de GPS, evitando gravar no armazenamento a cada movimento.
- O estado persistido não mantém o painel de debug aberto por acidente.
- A lista de jogadores tem limite de altura para não cobrir todo o radar em telas pequenas.
- O mapa ganhou melhor contraste, fundo radial, HUD de sincronização, status do radar e banner de resultado.
- A tela inicial ganhou composição visual de radar, métricas de modo/link/campo e hierarquia mais clara.
- As telas de sala ganharam cabeçalho de operação e melhor organização visual.
- O protocolo Bluetooth passou a transportar também o pegador selecionado e o resultado da partida.
- A descoberta Bluetooth foi corrigida para receber broadcasts do sistema e também listar dispositivos já pareados.
- Adicionado modo de partida por Wi-Fi local usando descoberta NSD e conexão TCP.
- O host Wi-Fi anuncia a sala na rede local; jogadores Wi-Fi descobrem a sala, conectam e aceitam o convite.
- O transporte Bluetooth e o transporte Wi-Fi agora compartilham a mesma interface de estado, posição e convite.

### Verificações realizadas

- `assembleDebug` concluído com sucesso.
- `testDebugUnitTest` concluído com sucesso.
- Manifesto, permissões, build config e recursos do launcher verificados.
- Fluxos de host, jogador, convite, GPS, safe zone, captura e debug revisados em código.

### Limitações conhecidas

- O mapa ainda é um radar local normalizado; tiles de ruas exigem uma integração de mapa e uma chave/configuração própria.
- A comunicação Bluetooth foi validada por compilação e protocolo; o teste completo de campo requer dois celulares Android compatíveis.
- O modo Wi-Fi exige que os aparelhos estejam na mesma rede local e com isolamento de clientes desativado no roteador.
- O armazenamento atual usa `SharedPreferences`; uma evolução futura pode migrar para uma camada estruturada.

## Instalação via ADB

Ative a depuração USB ou sem fio no aparelho e confira a conexão:

```powershell
adb devices
```

Instale a APK:

```powershell
adb install -r "builds/BUILD 1.3.apk"
```

Abra o aplicativo:

```powershell
adb shell am start -n "com.example.outzone/.MainActivity"
```

Se o dispositivo não aparecer, verifique o cabo, a autorização da depuração USB, a mesma rede Wi-Fi na depuração sem fio e o comando `adb kill-server` seguido de `adb start-server`.

## Permissões Android

O app declara e solicita conforme a versão do Android:

- `ACCESS_FINE_LOCATION` — GPS preciso.
- `ACCESS_COARSE_LOCATION` — localização aproximada.
- `BLUETOOTH_SCAN` — descoberta de dispositivos modernos.
- `BLUETOOTH_CONNECT` — conexão e leitura de dispositivos.
- `BLUETOOTH_ADVERTISE` — deixar o celular disponível para convites.
- `BLUETOOTH` e `BLUETOOTH_ADMIN` — compatibilidade com versões antigas.

Durante testes externos, jogue apenas em locais apropriados, respeite as regras do espaço e não use o aplicativo para atravessar ruas, entrar em áreas restritas ou se colocar em perigo.

## Como contribuir

### Fluxo recomendado

1. Faça um fork ou crie uma branch a partir de `main`.
2. Escolha uma tarefa pequena e descreva o comportamento esperado.
3. Implemente a mudança mantendo a separação entre regra, transporte e UI.
4. Atualize o README se mudar o fluxo de uso ou o protocolo.
5. Execute o build de debug.
6. Teste em emulador ou, quando envolver Bluetooth/GPS, em pelo menos dois celulares.
7. Revise o diff e abra um pull request com contexto e passos de teste.

### Padrão de commit sugerido

Use mensagens curtas e objetivas:

```text
feat: sincronizar captura pelo host
fix: corrigir atualização de posição GPS
docs: atualizar instruções de contribuição
test: validar transição do Jammer
```

### Checklist antes de enviar uma contribuição

- [ ] O projeto compila com `assembleDebug`.
- [ ] A mudança não expõe debug em produção.
- [ ] O estado sincronizado foi atualizado se necessário.
- [ ] O protocolo foi documentado se uma mensagem mudou.
- [ ] O comportamento offline/local continua funcionando.
- [ ] Permissões e erros de Bluetooth foram tratados.
- [ ] A interface respeita `safeDrawing` e telas pequenas.
- [ ] O README foi atualizado quando necessário.

## Roadmap

- Adicionar mapa geográfico com tiles reais.
- Melhorar reconexão e tratamento de perda de sinal Bluetooth.
- Adicionar confirmação de identidade dos jogadores.
- Persistir salas e partidas finalizadas de forma mais estruturada.
- Criar testes automatizados para regras, protocolo e safe zone.
- Adicionar tela de resultado e histórico de partidas.
- Melhorar acessibilidade, mensagens de erro e estados de permissão.

## Licença

Consulte o arquivo `LICENSE.md` para os termos de uso e contribuição.
