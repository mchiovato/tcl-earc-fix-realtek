# Changelog

## 1.0.0
- Baseado em Alexa-RR/tcl-earc-atmos-fix 1.3 (commit 0dd4a15).
- Porta HDMI do eARC configurável no app (antes fixa em 3).
- Opção "LPCM multicanal": anuncia LPCM como `0F 7F 07` para liberar o PCM 5.1/7.1 sem root.
- targetSdk 35 (o Play Protect bloqueava a versão com targetSdk 33) e serviço em primeiro plano do tipo `specialUse`.
- Opções no app: correção ativa/pausada, porta HDMI, Dolby Atmos (MAT) ligado/desligado, LPCM multicanal ligado/desligado.
- Idioma do app selecionável: Português (Brasil) ou English.
- Removido o servidor local de verificação de internet (fora do escopo deste projeto).
