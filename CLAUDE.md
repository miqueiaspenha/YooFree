# CLAUDE.md

Fork do [YooFree](https://github.com/Wennington123/YooFree), cliente Android para câmeras Yoosee/GW na rede local.

**Objetivo:** ver a câmera com imagem correta e sem travar em um celular fraco, usado por uma pessoa leiga. O app oficial Yoosee congela no play e às vezes reinicia esse celular. A suspeita, não confirmada, é o decodificador de vídeo por hardware.

Responda em português do Brasil. O plano de trabalho está em `PLANO-FORK.md`: faça uma tarefa por vez e atualize o status lá.

## Escopo

- Trabalhe só em `app/` (Android, Kotlin, Compose). Não altere `ios/`, `desktop/` nem `site/`.
- Prefira mudanças pequenas, para ser fácil trazer novidades do projeto original.
- Não adicione dependências sem perguntar.

## Comandos

Requer JDK 17 e Android SDK 34. No Windows use `.\gradlew.bat`; no Linux/macOS, `./gradlew`.

```
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s YooFree-DEC YooFree-RTSP YooFree-AUD
```

`local.properties` precisa de `sdk.dir` (o Android Studio cria). Os scripts em `scripts/` são para Linux.

## Mapa do código

Base: `app/src/main/java/br/yoofree/app/`

| Arquivo | Papel |
|---|---|
| `rtsp/RtspClient.kt` | Conexão RTSP, autenticação, reconexão, leitura dos pacotes |
| `rtsp/*Depacketizer.kt` | Remontam os quadros H.265 e H.264 |
| `media/VideoDecoder.kt` | MediaCodec, fila de quadros, escolha hardware/software |
| `CameraSession.kt` | Junta RTSP, vídeo, áudio, PTZ e gravação |
| `CameraViewModel.kt` | Estado da tela única, preferências, zoom |
| `GridViewModel.kt` | Grade 2x2, uma sessão por célula |
| `ui/AppScreen.kt` | Tela única (`VideoSurface`) e configurações |
| `ui/GridScreen.kt` | Tela da grade (`GridCellSurface`) |
| `net/Update*.kt` | Aviso de versão nova, aponta para o projeto original |

Fluxo do vídeo: `RtspClient` → `CameraSession.onAccessUnit` → `VideoDecoder.feed` → `TextureView`.

## Regras que não podem ser quebradas

- O `MediaCodec` só é criado, usado e liberado pela thread `hevc-decoder`. As outras threads publicam estado sob `lock` e acordam essa thread.
- Estado do Compose só muda na thread principal (`main.post`).
- A sequência RTSP é proposital: `SETUP` direto, sem `DESCRIBE` antes. Algumas câmeras derrubam a conexão se a ordem mudar.
- Não libere a surface em `onSurfaceTextureDestroyed`. O comentário no código explica o motivo.
- `minSdk` é 24: proteja APIs mais novas com `Build.VERSION.SDK_INT`.
- Todo texto de tela vai em `values/strings.xml` **e** `values-pt-rBR/strings.xml`.
- Preferências ficam no SharedPreferences `"yoofree"`.

## Cuidados

- **O app conecta sozinho ao abrir** quando há endereço salvo. Uma opção de decodificador precisa ser lida antes dessa conexão, senão o celular pode travar antes de o usuário mudá-la.
- Nunca coloque senha, IP real, imagem da câmera ou keystore no git, em testes ou em logs.
- Licença GPL-3.0: mantenha `LICENSE` e os créditos ao autor original. Quem receber o APK tem direito ao código-fonte.

## Pronto significa

1. Testes unitários e `assembleDebug` passando.
2. Teste novo quando a lógica puder ser testada sem Android.
3. Roteiro curto do que testar no celular. Compilar não prova que o vídeo funciona: não marque como validado sem o retorno do usuário.
