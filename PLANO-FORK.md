# Plano do fork

Baseado na leitura do commit `f470324` (versão 1.2.0). As causas abaixo vêm do código e ainda não foram confirmadas no celular.

Status: `[ ]` a fazer, `[~]` feito, falta testar no celular, `[x]` validado no celular.

## Dados do aparelho (preencher)

- Marca e modelo:
- Versão do Android:
- Reiniciou usando o YooFree? 
- O que parece estranho:
- Linha do relatório de diagnóstico que começa com `codec` (mostra qual decodificador foi usado):

**Validação em 2026-12-28:** itens `[x]` confirmados pelo usuário em um celular modelo 2412DPC0AG, na tela única. Nele, o decodificador foi `c2.android.hevc.decoder` e o Leve veio em 640x360. A troca para HD também funcionou (1920x1080). Falta testar o celular fraco e a grade.

## [x] 0. Compilar sem mudar nada

Rodar os testes, gerar o APK debug e confirmar que o ambiente funciona.

**Feito em 2026-12-28** (não depende do celular): 36 testes passando e APK gerado com JDK 21 e Android SDK 34.

## [x] 1. Identidade própria

**Por quê:** instalar ao lado do original e não receber por cima o APK dele.

- `app/build.gradle.kts`: mudar só o `applicationId`. Manter o `namespace`.
- `AndroidManifest.xml`: o nome "YooFree" está fixo em `android:label`. Escolher outro nome.
- `UpdateChecker.kt` baixa o APK do projeto original. Desativar o aviso e o botão, ou apontar para o fork.

**Aceite:** os dois apps instalados juntos, sem oferta de atualização do original.

**Feito:** `br.yoofree.leve`, nome "YooFree Leve", atualização desligada por `UpdateChecker.ENABLED`. O botão "Enviar relatório de falha" foi removido, porque abria uma issue no projeto original; ficou "Salvar relatório em arquivo".

## [~] 2. Opção "Decodificar por software"

**Por quê:** é o teste direto da suspeita sobre os reinícios. Hoje o software só entra depois de falhas. Além disso, `drainOutputs` zera `decoderAttempt` no primeiro quadro, então a próxima reconfiguração volta ao hardware.

- Preferência salva, com padrão **ligado** neste fork, lida antes da conexão automática.
- Levar a opção até o `VideoDecoder`, na tela única e na grade.
- Manter as variantes de CSD: elas estão ligadas ao número da tentativa, então separar "qual CSD" de "qual decodificador".
- Se o aparelho não tiver decodificador por software, avisar na tela. Não cair para o hardware em silêncio.

**Aceite:** o log mostra `c2.android.*` ou `OMX.google.*` desde a primeira conexão e também após girar a tela e reconectar.

**Feito:** opção em Configurações, ligada por padrão. Com ela ligada, o hardware nunca é usado, nem depois de falhas. A ordem das tentativas está em `DecoderStrategy`.

**Atenção:** software em 1080p pode engasgar em celular fraco. Testar junto com a tarefa 3.

## [~] 3. Botão HD / Leve

**Por quê:** o app usa sempre `onvif1` (principal). Em outras câmeras Yoosee, `onvif2` é a transmissão secundária.

- Preferência salva, com padrão **Leve** neste fork. Trocar refaz a conexão.
- Um caminho digitado no endereço continua tendo prioridade. Não mexer nas portas 10554 e 10555.
- `RtspClient` tenta outros caminhos quando o pedido falha, e a lista inclui `onvif1`. Se `onvif2` não existir, avisar em vez de mostrar "Leve" com vídeo HD.

**Aceite:** a resolução que aparece no log muda entre HD e Leve.

**Feito:** escolha em Configurações, com padrão Leve. O log mostra `resolucao LxA`. Há aviso sobre o vídeo se a câmera entregar outro caminho ou imagem de 720p ou mais no modo Leve.

## [x] 4. Proporção correta da imagem

**Por quê:** a `TextureView` ocupa toda a área com `fillMaxSize()` e estica o vídeo.

- Obter o tamanho real em `INFO_OUTPUT_FORMAT_CHANGED`, considerando o recorte (`crop-*`), e publicar para a tela.
- Encaixar o vídeo sem deformar, com barras pretas, em `VideoSurface` e `GridCellSurface`.
- Ajustar rotação de 90/270 graus, pinça, arrasto e toque duplo, que hoje usam `viewW` e `viewH`.

**Aceite:** um objeto redondo aparece redondo em pé, deitado e girado. O zoom não mostra áreas erradas.

**Feito:** a conta está em `VideoFit`, aplicada como escala na `TextureView`, sem recriar a surface.

## [x] Extra. Tela preta ao girar

**Por quê:** girar recriava a `TextureView` e o decodificador, e a imagem só voltava no próximo quadro-chave (até 3 s).

**Feito:** `SurfaceKeeper` guarda a área de vídeo no ViewModel e a entrega à tela nova, na tela única e na grade. Testado com 8 giros por adb na tela única, com decodificador por software. Falta testar a grade.

## [x] Extra. Som distorcido em HD

**Por quê:** o `AudioTrack` nascia no primeiro pacote, a 8 kHz, antes de o app descobrir que a câmera envia a 16 kHz. O som tocava na metade da velocidade.

**Feito:** `AudioRateEstimator` mede a taxa por cerca de 1 s antes de criar o tocador. No celular, tocou a 16 kHz. Confirmado pelo usuário.

**Limite da câmera testada:** `onvif2` (Leve) não envia som. Decisão do usuário: manter o Leve sem som por enquanto.

## [ ] 5. Borrões por descarte de quadros

**Por quê:** em `VideoDecoder.feed`, com a fila cheia (`MAX_QUEUE`), o quadro novo é descartado e os seguintes continuam entrando. Eles dependem do que foi perdido, e a imagem fica corrompida.

- Ao estourar, limpar a fila e esperar o próximo quadro-chave.
- Rever `KEYFRAME_TIMEOUT_MS`: após 5 s, o código aceita quadros sem referência e o borrão volta.
- Custo: a imagem congela até o quadro-chave. Medir o intervalo da câmera antes de decidir.
- Extrair a regra da fila para uma classe pura e testá-la.

**Aceite:** sob carga a imagem pode pausar, mas não borra.

## [~] 6. Tela simples

**Por quê:** a usuária final é leiga.

- Abrir direto no vídeo, com botões grandes para girar e ligar o som.
- Esconder endereço, senha e opções técnicas nas configurações.
- Mensagens de erro sem termos técnicos, por exemplo "Conecte no Wi-Fi de casa".

**Feito:** `SimpleScreen`, ligada por padrão, com opção em Configurações para voltar à tela completa. Botões: girar imagem, som (só quando a câmera envia) e setas da câmera. Erros classificados em `ConnectProblem`. Na tela simples, o vídeo para 5 s após sair do app e volta ao abrir. Com zoom, "Ver imagem inteira" entra no lugar de "Girar imagem". A câmera fica sempre em Configurações, separada em grupos (Vídeo, Aparência, Movimento da câmera e conexão). Testado por adb: abertura, saída e volta, zoom e câmera inacessível. Falta testar o aviso de Wi-Fi, o de senha e o uso pela usuária final.

**Setas só quando pedidas:** o botão "Mover câmera" mostra as setas e vira "Pronto". Elas somem após 15 s sem uso, ao sair do app e ao desconectar. A opção "Permitir mover a câmera" (Configurações, ligada por padrão) esconde até o botão. Lógica em `MoveControls`, com testes. Motivo: a câmera não respondeu à consulta de posições salvas, então provavelmente não há como desfazer um movimento.

**Setas não moviam a câmera:** com o celular em português, a velocidade ia como `0,50` em vez de `0.50`. Corrigido em `soapNumber`, com teste. O defeito vem do projeto original; vale avisar lá. O usuário confirmou que a câmera passou a se mover.

**Velocidade das setas, medida pela imagem em 2026-12-29 (firmware 40.01.27):**

- Cada comando ONVIF anda um passo fixo, menos de 1% da largura da imagem. A velocidade pedida (0,5 ou 1,0) não muda nada.
- A câmera atende um comando por vez, em cerca de 0,7 s quando seguidos. Conexão única, comandos em paralelo e em bloco não aceleraram.
- `RelativeMove` e `Stop` fecham a conexão. `SET_PARAMETER` com `ptzCmd` responde 200 e não move. `USER_CMD_SET` com `ptzCmd` responde 405 (com `AudioCtlCmd`, 200).
- **Conclusão:** o limite é da câmera. Mais rápido, só pelo protocolo próprio da Yoosee.
- **Corrigido no app:** os comandos faziam fila e a câmera seguia andando ao soltar. Agora só espera o mais novo (`LatestCommand`), e o `Stop` deixa de ser enviado após falhar 2 vezes. A seta reage já no toque, com cor e vibração.
- **Folga do motor vertical:** ao trocar entre subir e descer, quase 4 comandos não movem a imagem; depois, cada um anda uns 8% da altura. O app compensa sozinho (`TiltSlack`), só em câmera sem `Stop`, e mantém a seta acesa enquanto a câmera trabalha. Medido no celular: um toque após a troca move um passo inteiro, em 2 a 3,5 s. Ao abrir o app a posição é desconhecida, e os primeiros toques podem não mover.
- **Toque durante um comando** não é mais perdido: fica um em espera.

**Deitada:** a tela simples tem os próprios botões (`SimpleLandscapeHud`), maiores, com as setas no canto do polegar. Eles não se escondem enquanto as setas estão abertas. A tela completa segue com a barra original.

**Corrigido junto, nas duas telas:** se a seta sumia da tela com o dedo nela, o STOP não era enviado e o comando seguia repetindo.

## [ ] 7. Lista de câmeras

**Quando:** depois do teste no celular fraco.

- Em Configurações: lista com nome, endereço e senha. A câmera já cadastrada entra sozinha.
- Na tela principal: botões com os nomes, só com duas câmeras ou mais. Com uma, nada muda.
- Uma por vez: ao trocar, a anterior é desligada na hora. Ao abrir, volta para a última vista.

**Aceite:** alternar entre duas câmeras sem travar e sem duas sessões ativas ao mesmo tempo.

## [~] 8. Enviar voz para a câmera

**Feito, falta testar com fala de verdade:** botão "Segurar para falar" nas telas simples e completa, só com a opção "Permitir falar pela câmera" ligada (vem desligada). O microfone liga depois que a câmera abre o canal e desliga ao soltar, ao girar ou ao sair do app. O som da câmera fica mudo durante a fala e 1 s depois. Código em `VoiceTalk` e `VoiceProtocol`, com testes do formato. Reserva inicial de 200 ms de silêncio.

**Som no modo Leve:** a câmera testada só manda áudio no HD, mas aceita as duas transmissões juntas (20 s de teste, cerca de 1,1 Mbit/s somadas, som sem pausas acima de 0,1 s). O botão de som abre uma segunda conexão no HD e descarta o vídeo sem decodificar (`CameraSession.setSideAudio`). Começa desligado, e a escolha fica guardada. Conferido por adb: a conexão abre e fecha com o botão, taxa de 16000 Hz. Falta ouvir, medir o peso no celular fraco e testar com mais de um celular.

Já verificado em 2026-12-28, na câmera testada:

- ONVIF anuncia `AudioOutputs` 0 e `AudioSources` 1.
- `SETUP` com `Require: www.onvif.org/ver20/backchannel` em `track2` e `track3` responde 400.
- `OPTIONS` não lista `ANNOUNCE` nem `RECORD`, mas lista `USER_CMD_SET`, que não é padrão.
- `DESCRIBE` com senha, pedindo o canal de voz: só anuncia `track1` (vídeo) e `track2` (som da câmera). Não há canal de voz pelo padrão; resta o protocolo próprio.

Pesquisa na internet em 2026-12-29 (lido nos projetos, **nada testado na nossa câmera**):

- [yoosee-intercom](https://github.com/realldz/yoosee-intercom) (MIT) envia voz pela rede local, na porta 554, sem conta nem nuvem, usando o `USER_CMD_SET`.
- Abrir: `USER_CMD_SET rtsp://<IP>/onvif0 RTSP/1.0`, `CSeq: 8`, `Content-length: strlen(Content-type)` (esse texto mesmo, ao pé da letra) e `Content-type: AudioCtlCmd:OPEN`. Fechar: igual, com `CSeq: 10`, `/onvif1` e `AudioCtlCmd:CLOSE`. O README usa `/onvif1` também para abrir; o código usa `/onvif0`.
- Áudio: PCM 16 bits little-endian, mono, 8000 ou 16000 Hz conforme o modelo. Cada pacote: `$`, canal 2, tamanho 332 em **little-endian** (`24 02 4C 01`), 12 bytes zerados e 320 bytes de som.
- O projeto junta cerca de 1 s antes de enviar e fica até 2 s adiantado. Para conversa, isso é atraso; teria de ser reduzido.
- Contra: ele não informa modelos nem firmwares testados, e [outro projeto](https://github.com/victorbillyph/Yoosee-camera-documentation) relata que a câmera fechou a conexão ao usar o `USER_CMD_SET`, sem dizer com que formato.

Teste em 2026-12-29 na nossa câmera (firmware 40.01.27), **sem enviar som**: o OPEN em `/onvif0` respondeu 200 em cerca de 0,35 s e o CLOSE também respondeu 200. Depois, RTSP e ONVIF seguiam respondendo. Isso mostra que o comando é aceito nesse formato, mas **ainda não prova que o som sai** no alto-falante.

**Som confirmado em 2026-12-29:** dois bipes de 0,4 s, a 8000 Hz e 15% do volume, saíram limpos no alto-falante, segundo quem estava perto da câmera. Formato usado: OPEN em `/onvif0`, pacotes de 320 bytes de PCM 16 bits com até 1 s de adiantamento, e CLOSE em `/onvif1` 2 s depois do fim.

Falta descobrir: o menor adiantamento sem falhas (é o atraso da conversa), se a voz funciona junto com o vídeo do app aberto e se dá eco com o som ligado.

## [ ] 9. Independência do app oficial

**Objetivo do usuário:** não depender do app oficial na maior parte das funções. O app oficial fica só para instalar a câmera ou trocar o Wi-Fi.

Ordem combinada:

1. Teste no celular fraco.
2. Lista de câmeras (tarefa 7).
3. Consultar o que a câmera permite ajustar: **feito**, resultado abaixo.
4. Acesso de fora: Tailscale em um notebook antigo, na rede da câmera. Depois, gravação contínua e aviso de movimento nele (avaliar o Frigate).
5. Pesquisas: voz (tarefa 8), gravações do cartão de memória e configuração do Wi-Fi.

Consulta ONVIF em 2026-12-29, firmware 40.01.27, só leitura, com e sem senha:

- **Respondeu:** `GetCapabilities`, `GetServices`, `GetDeviceInformation`, `GetNetworkInterfaces`, `GetProfiles`, `GetVideoSources`, `GetVideoEncoderConfigurations`.
- **Fechou a conexão sem responder:** `GetImagingSettings`, `GetSystemDateAndTime`, `GetNTP`, `GetUsers`, `GetNetworkProtocols`, `GetDot11Capabilities`, `GetOSDs`, `GetNodes`, `GetPresets`, `GetRelayOutputs`, `GetEventProperties`, `GetAudioOutputs`.
- **Conclusão:** ajustar imagem, hora, senha e Wi-Fi por ONVIF parece inviável neste firmware. A câmera anuncia eventos, mas não respondeu a eles; o aviso de movimento deve vir da análise do vídeo.
- **Não confiar no que o ONVIF anuncia sobre mídia:** diz H.264 e 8 kHz, mas a câmera envia H.265 e 16 kHz (o SDP está certo).
- Não testado, porque altera a câmera: `SystemReboot` e qualquer `Set...`.

Pesquisa na internet em 2026-12-29. Fonte principal: [TianEye](https://github.com/andrewloable/TianEye/tree/HEAD/docs), que analisou o app oficial 6.46.1 e uma câmera de firmware 32.01.37. **Nada disso foi testado na nossa câmera.**

- **Wi-Fi:** o QR code vai do celular direto para a câmera e o formato está descrito: campos em sequência, cada um com número, tamanho em 2 dígitos hexadecimais e valor (0 = rede, 1 = senha, 2 = tipo de segurança, 3 = conta, 4 = idioma, 5 = código da nuvem, só nas câmeras da família IoTVideo). O vínculo com a conta passa pela nuvem. Não se sabe se a câmera aceita só a troca de Wi-Fi com um QR nosso, sem o código. Testar exige reconfigurar a câmera, com risco de ela sair da rede.
- **Ajustes (imagem, visão noturna, LED, volume, fuso):** vão pelo protocolo P2P próprio. No app oficial, a sessão é montada pela nuvem, mesmo no Wi-Fi de casa. A exceção é o modo em que a câmera cria a própria rede (`GW_AP_...`). Não achei implementação local pronta.
- **Cartão pela rede:** também P2P. O [ha-yoosee](https://github.com/bukta-attila/ha-yoosee) (integração do Home Assistant) mostra as gravações, mas pede login da conta Yoosee; voz, setas e movimento ainda estão só planejados.
- **Cartão retirado da câmera:** segundo o [yoosee-local-cloud](https://github.com/joaorura/yoosee-local-cloud/blob/HEAD/docs/protocol-reverse-engineering.md), são arquivos `.av` em pastas por data, conversíveis com `ffmpeg -c copy`. Visto em firmware 45/46, outro que não o nosso.
- **Aviso de movimento:** o da câmera passa sempre pela nuvem. Local, só analisando o vídeo (Frigate), como já previsto.
- **Setas:** há um caminho alternativo por RTSP (`SET_PARAMETER` com `Content-type: ptzCmd: UP`, `DWON`, `LEFT` ou `RIGHT`; `DWON` é erro do próprio firmware). As nossas usam ONVIF; fica como reserva se a correção da vírgula (tarefa 6) não bastar.
- **Cortar a internet da câmera:** o yoosee-local-cloud relata que alguns firmwares travam ou reiniciam sem a nuvem. Testar antes de bloquear.

## Backlog de testes

Celular fraco (previsto para 2026-12-29), com software e Leve ligados:

- [ ] Backup das fotos e instalação do APK debug.
- [ ] Preencher "Dados do aparelho" no início deste plano.
- [ ] Abrir o app 10 vezes e anotar travamentos e reinícios.
- [ ] 10 minutos de vídeo: engasgos, borrões e calor.
- [ ] Girar a tela, sair e voltar, desligar e ligar o Wi-Fi.
- [ ] Salvar o relatório de diagnóstico.

Qualquer celular:

- [ ] Grade 2x2: ampliar uma câmera, voltar e girar.
- [ ] "Mover câmera" em pé e deitado: abrir, "Pronto", sumir em 15 s, sair e voltar.
- [ ] Segurar uma seta e girar o celular: a câmera deve parar.
- [ ] Desligar "Permitir mover a câmera": o botão some.
- [ ] Falar pela câmera: pedido do microfone, clareza, atraso, picotes e eco, em Leve e HD.
- [ ] Botão de falar em pé e deitado; soltar e girar o celular desligam o microfone.

O resultado decide a ordem: se borrar, tarefa 5; se for bem, tarefa 6.

## Teste no celular, a cada versão

1. Fazer backup das fotos antes do primeiro teste.
2. Abrir o app 10 vezes seguidas e anotar travamentos e reinícios.
3. Deixar o vídeo aberto por 10 minutos e observar engasgos e calor.
4. Girar a tela, sair e voltar, desligar e ligar o Wi-Fi.
5. Guardar o relatório de diagnóstico. Remover IP e senha antes de publicar.

Se o celular reiniciar **mesmo com software + Leve**, a suspeita passa para o aparelho. Pare os testes e leve à assistência.
