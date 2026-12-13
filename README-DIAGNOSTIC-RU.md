# Диагностическая сборка Mera

Эта версия проекта показывает поверх пустого экрана ошибки WebView, JavaScript и отсутствующих локальных файлов. Красная панель появится только при ошибке.

Сборка в Termux:

```bash
cd ~/Mera-Termux-Project
export ANDROID_HOME="$HOME/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
bash build-termux.sh
```

Установи `build/Mera.apk`, открой Mera и пришли скриншот красной диагностической панели, если она появится. Если панель не появилась, сообщи об этом отдельно.
