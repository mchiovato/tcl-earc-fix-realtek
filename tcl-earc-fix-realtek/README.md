# TCL eARC Fix: Dolby Atmos (MAT) e LPCM 7.1 no eARC das TVs TCL com Realtek

🇧🇷 Português · [🇺🇸 English](README.en.md)

Um app pequeno para Google TV / Android TV que faz o **eARC funcionar de verdade** em TVs TCL com chip Realtek.
Sem root, sem desbloquear o bootloader e sem mexer no firmware.

| Antes (eARC ligado) | Depois |
|---|---|
| Tudo chega à soundbar como **Stereo PCM** | **Dolby Atmos (MAT)** |
| LPCM do console ou player sai em **2.0** | **Multichannel PCM 7.1** |

> Este projeto junta duas descobertas de outras pessoas, adapta para mais modelos e adiciona a correção do LPCM
> multicanal sem root. Veja os [Créditos](#créditos).

## O problema

Com o **eARC ligado**, a soundbar mostra *Stereo PCM* para qualquer conteúdo: Atmos, Dolby Digital, DTS e LPCM
multicanal, vindo de um PS5, de uma Apple TV ou de apps da própria TV. Com o eARC **desligado** (ARC comum) o
Atmos volta, mas apenas como DD+ reencodado pela TV.

São **dois bugs** no software da TCL/Realtek:

1. **Lista de formatos vazia no eARC.** Quando a soundbar conecta por eARC, o serviço HDMI da TCL envia ao driver
   de áudio uma lista de formatos **vazia** (`tcl_audio_avr_sadbyte=0; tcl_audio_avr_sad_rawdata=[]`). Sem
   formatos, o driver joga tudo para PCM estéreo. Em ARC a lista é enviada corretamente.
   *Descoberta de [Alexa-RR/tcl-earc-atmos-fix](https://github.com/Alexa-RR/tcl-earc-atmos-fix).*
2. **LPCM multicanal só com um valor exato.** A biblioteca `libthal_audio.so` só liga o PCM multicanal
   (`RHAL_AUDIO_EARC_MultiPCMOut`) se a soundbar anunciar LPCM como exatamente `0F 7F 07` (8 canais, até 192 kHz).
   Uma Sonos Arc anuncia `0F 07 07` (8 canais, até 48 kHz), então o LPCM continua em estéreo mesmo com a lista
   corrigida. *Descoberta de [karmishin/tcl-earc-multipcm](https://github.com/karmishin/tcl-earc-multipcm),
   que corrige o problema com patch no binário e root.*

## A correção

O driver aceita essa mesma lista de formatos de **qualquer app**, pela API pública
`AudioManager.setParameters()`, que só exige a permissão comum `MODIFY_AUDIO_SETTINGS`. O app:

- reenvia a lista correta da soundbar (Dolby MAT, DD+, AC-3, DTS e LPCM 8ch);
- opcionalmente anuncia o LPCM como `0F 7F 07`, o que liga o PCM multicanal **sem root** (bug 2);
- reaplica a lista no boot, ao ligar a tela, quando o eARC reconecta e a cada 20 s, **só enquanto a saída eARC
  está ativa**, porque a TV volta a enviar a lista vazia a cada reconexão.

Nada é gravado no firmware. Ao desinstalar o app e reiniciar a TV, tudo volta ao comportamento original.

## Testado em

| TV | Plataforma | Firmware | Soundbar | Fonte | Resultado |
|---|---|---|---|---|---|
| TCL 98P8L (Brasil), Google TV / Android 14 | Realtek RTD6748, G15 | V8-0016T01-LF1V049 | Sonos Arc (1ª geração) | PS5 Pro | **Dolby Atmos (MAT)** e **Multichannel PCM 7.1** |
| TCL 55" 4K Google TV 2024 *(teste do projeto original)* | Realtek G10 | AU02 | Sonos Arc Ultra | Apple TV 4K | Dolby Atmos |

Outros modelos TCL com Realtek provavelmente têm o mesmo bug. Veja abaixo como conferir se a sua TV tem.
Se testar em outro modelo, abra uma *issue* com o resultado para atualizarmos a tabela.

## Minha TV tem esse bug?

Com o eARC ligado e a soundbar conectada:

```sh
adb logcat -d | grep -E "tcl_audio_avr_sadbyte|audioSadRawData1"
```

Se aparecer `tcl_audio_avr_sadbyte=0` e `tcl_audio_avr_sad_rawdata=[]` (ou `audioSadRawData1=[9, 127, 7]`), a sua
TV tem o bug 1 e este app deve funcionar.

## Instalação (passo a passo)

Você precisa de um computador com o **adb** na mesma rede da TV.

**1. Instale o adb**
- macOS/Linux/Windows: baixe o [platform-tools oficial do Google](https://developer.android.com/tools/releases/platform-tools)
  e descompacte. No macOS, sem Homebrew:
  ```sh
  cd ~/Downloads
  curl -O https://dl.google.com/android/repository/platform-tools-latest-darwin.zip
  unzip platform-tools-latest-darwin.zip
  ```
  Nos comandos abaixo, use `./platform-tools/adb` no lugar de `adb`.

**2. Ative a depuração na TV**
Configurações › Sistema › Sobre › clique 7 vezes em *Build do Android TV OS*. Depois, em Configurações › Sistema ›
Opções do desenvolvedor, ligue **Depuração USB** e, se aparecer, **Depuração pela rede**.
Anote o IP da TV (Configurações › Rede).

**3. Conecte** (aceite o aviso que aparece na TV):
```sh
adb connect IP_DA_TV:5555
adb devices
```

**4. Instale** o APK da página de [Releases](../../releases):
```sh
adb install tcl-earc-fix.apk
```
> Se aparecer `INSTALL_FAILED_VERIFICATION_FAILURE`, desligue temporariamente "Verificar apps por USB" nas Opções do
> desenvolvedor (ou o Play Protect na Play Store), instale e ligue de novo.

**5. Libere o app para iniciar sozinho** (obrigatório no Android 14):
```sh
adb shell dumpsys deviceidle whitelist +com.earcfix.realtek.cts
```

**6. Abra o app uma vez** ("TCL eARC Fix" na lista de apps). Com o controle remoto:

| Botão | O que faz | Padrão |
|---|---|---|
| **Correção: ATIVA / PAUSADA** | Liga ou pausa o envio da lista. Depois de pausar, desligue e ligue o eARC para a TV voltar ao comportamento original. | Ativa |
| **Porta HDMI do eARC** | Cada aperto troca a porta (1 → 2 → 3 → 4). Use a porta da sua soundbar: `adb shell dumpsys hdmi_control \| grep "earc: true"` mostra o `port_id`. | HDMI 1 |
| **Dolby Atmos (MAT)** | Anuncia o Dolby MAT. Desligado, o Atmos só chega via DD+ (se a fonte mandar DD+). | Ligado |
| **LPCM multicanal (5.1/7.1)** | Anuncia o LPCM como `0F 7F 07` para liberar 5.1/7.1. Desligue se a soundbar ficar muda com LPCM. | Ligado |
| **Aplicar agora** | Reenvia a lista na hora. | |
| **Idioma / Language** | Alterna entre Português (Brasil) e English. | Idioma da TV |

![Tela do app (simulação)](docs/tela_app.png)

**7. Na TV**: eARC **Ligado** e Saída de áudio digital em **Bypass** (Pass-through).
O status do app deve mostrar `applied (...)`.

### Conferir se funcionou
```sh
adb shell dumpsys hdmi_control | grep mEarcStatus        # 3 = eARC conectado
adb logcat -d | grep -E "sad_rawdata|MultiPCMOut|SetOutputType" | tail
```
- `sad_rawdata=[103 126 3 ...]` mostra que o driver recebeu a lista.
- `RHAL_AUDIO_EARC_MultiPCMOut` logo depois indica LPCM multicanal ativo.
- No app Sonos: Configurações › Sistema › (sua soundbar) › *Entrada de áudio* mostra `Dolby Atmos (MAT)` ou
  `Multichannel PCM 7.1`. No Sonos, `Dolby Atmos` sem "(DD+)" é MAT.

### Desinstalar
```sh
adb uninstall com.earcfix.realtek.cts
```
Depois reinicie a TV, ou desligue e ligue o eARC.

> **Já usa o app original (`com.local.earcfix.cts`)?** Desinstale-o antes. Os dois enviariam listas diferentes.

## Soundbars além da Sonos

A lista enviada é a da **Sonos Arc / Arc Ultra**, que já inclui os formatos da maioria das soundbars Atmos
(MAT, DD+, AC-3, DTS, LPCM 8ch). Para usar a lista exata da sua, veja o que a TV leu:
```sh
adb shell dumpsys hdmi_control | grep -A2 "EARC-HdmiAudioCapabilities"
```
Edite `SAD_BASE` em [`Config.java`](app/src/com/earcfix/realtek/Config.java) (3 bytes por formato, em decimal com
sinal: `0xC0` → `-64`) e recompile. **Não anuncie formatos que a soundbar não suporta**, porque ela pode ficar muda.

## Compilar

Sem Gradle. Precisa de JDK 17+ e do Android SDK com `build-tools;34.0.0` e `platforms;android-34`:
```sh
export ANDROID_HOME=~/Android/Sdk
./build.sh
```
Com JDK 21, o `d8` do build-tools 34 trava. Nesse caso, aponte `D8_JAR` para um `r8.jar` 8.5 ou mais recente
(Maven do Google: `com.android.tools:r8`).

## Detalhes técnicos

Veja [docs/TECNICO.md](docs/TECNICO.md): evidências de log, offsets na `libthal_audio.so` e o que ainda não se sabe.

## Créditos

Este projeto existe graças a:

- **[Alexa-RR/tcl-earc-atmos-fix](https://github.com/Alexa-RR/tcl-earc-atmos-fix)** (MIT). Descobriu a lista de
  formatos vazia no eARC e a correção sem root via `setParameters`, e criou o app que serviu de base para este,
  incluindo o truque do `cts` no nome do pacote para escapar do bloqueador de inicialização da TCL.
  Este repositório é um trabalho derivado e mantém a licença MIT e o aviso de copyright originais.
- **[karmishin/tcl-earc-multipcm](https://github.com/karmishin/tcl-earc-multipcm)** (0BSD), de Mikhail Karmishin.
  Encontrou e documentou ([artigo](https://karmishin.com/notes/tcl-multichannel-pcm/)) a comparação exata com
  `0F 7F 07` na `libthal_audio.so` que bloqueia o LPCM multicanal. A opção "LPCM multicanal" deste app é a forma
  sem root de aproveitar essa descoberta.
- **[hemmachat/earc-audio-fix-for-tcl](https://github.com/hemmachat/earc-audio-fix-for-tcl)**, citado pelo projeto
  original como inspiração. Corrige um bug diferente, em TCLs com MediaTek.

## Aviso

Isto contorna um bug de firmware. Uma atualização da TCL pode corrigir o bug, e aí o app se torna desnecessário,
ou pode mudar os parâmetros usados. O app só envia ao driver uma lista de capacidades de áudio, do mesmo tipo que
a própria TV envia em modo ARC. **Use por sua conta e risco.** Projeto independente, sem relação com TCL,
Realtek, Sonos, Dolby ou Sony.

## Licença

[MIT](LICENSE)
