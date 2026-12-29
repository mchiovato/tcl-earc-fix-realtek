# Detalhes técnicos

Investigação feita numa TCL 98P8L (Realtek RTD6748, plataforma G15, firmware V8-0016T01-LF1V049, Android 14) com uma
Sonos Arc no HDMI 1 (eARC) e um PS5 Pro no HDMI 2. Todas as evidências foram obtidas sem root, só com `adb`
somente leitura e análise estática de uma cópia da `libthal_audio.so`.

## Bug 1: lista de formatos vazia no eARC

Log com o eARC ligado, sem o app (`logcat`):
```
TclHdmiControlService: updateAudioCapabilities:sadInfo=tcl_audio_avr_arc_port=1;tcl_audio_avr_arc_mode=1;
    tcl_audio_avr_sadbyte=0;tcl_audio_avr_sad_rawdata=[];...
... audioSadRawData1=[9, 127, 7] ... avrCapability=0
```
Isso acontece mesmo com a TV tendo lido corretamente a lista do Sonos pelo canal eARC (`dumpsys hdmi_control`):
```
eARC local device: TX, mEarcStatus: 3
  EARC-HdmiAudioCapabilities:
    [(MAT-(MLP), 0x67 0x7e 0x03), (Dolby-Digital-Plus, 0x57 0x07 0x03), (AC-3, 0x15 0x07 0x50),
     (DTS, 0x3d 0x04 0xc0), (Linear-PCM, 0x0f 0x07 0x07)]
```
Em ARC (eARC desligado), a mesma linha traz `sadbyte=9; sad_rawdata=[21 7 80 61 4 -64 87 7 3]`.

Com o app, o HAL recebe a lista completa a cada ~20 s:
```
D/rtk_audio_hw: adev_set_parameters: input kvpairs: ...tcl_audio_avr_sad_rawdata=[103 126 3 87 7 3 21 7 80 61 4 -64 15 127 7];tcl_audio_avr_sadbyte=15
I/AUDIO: ++ RHAL_AUDIO_EARC_MultiPCMOut
I/AUDIO: [AUDH] RHAL_AUDIO_ARC_SetOutputType 33
```
E o Sonos informa *Entrada de áudio: Dolby Atmos (MAT)*.

## Bug 2: LPCM multicanal só com `0F 7F 07`

Na `libthal_audio.so` (G15/V049, SHA-256 `25c1c417221fda1f276ed87742585d02c14343d75b295914625d0c05fd3e298b`),
desmontada com llvm-objdump 18 e conferida com capstone/lief:

- `0x18886 cmp r4,#0xf` · `0x1888e cmp r5,#0x7f` · `0x18894 cmp r3,#7`: compara o SAD LPCM com `0F 7F 07` exatos.
- Uma varredura desenrolada em `0x18af6`–`0x18be4` desemboca em `0x18bec blx 0x247d0`, a PLT que aponta para a GOT
  `0x35054` = `RHAL_AUDIO_EARC_MultiPCMOut`.

Com `0F 07 07` (Sonos), a função recebe 0 e o PCM sai em estéreo. Anunciando `0F 7F 07`, ela recebe 1 e o Sonos
passa a mostrar *Multichannel PCM 7.1*. O mesmo achado foi documentado de forma independente por
[karmishin](https://karmishin.com/notes/tcl-multichannel-pcm/) na plataforma R75P.

`SetOutputType 33` (`0x21`) corresponde ao modo "bypass MAT" da variante com DTS e sem DTS-HD, que é o esperado
para a lista do Sonos.

## O que ainda não se sabe

- O que acontece com LPCM acima de 48 kHz. `0F 7F 07` anuncia até 192 kHz, e uma soundbar que não aceita isso pode
  ficar muda com essas fontes. Com o PS5 (48 kHz) funcionou.
- Se `tcl_audio_avr_arc_port` tem efeito no driver. A correção funcionou com 3 na TV do projeto original e com 1 na
  98P8L, mas não foi testado com um valor "errado".
- Comportamento em outros firmwares e modelos TCL com Realtek.
