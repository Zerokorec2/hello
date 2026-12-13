# Mera — сборка в Termux

Этот проект собирает новую Android-обёртку обычным Java-компилятором и D8. DEX не генерируется вручную. React-файлы уже лежат в `app/src/main/assets/`.

## 1. Подготовка Termux

Установи доступные пакеты:

```bash
pkg update
pkg install openjdk-21 aapt2 d8 apksigner zip unzip
```

`zipalign` и пакет `android-sdk` в используемом репозитории Termux могут отсутствовать; этот проект от них не зависит.

## 2. Android SDK Platform 35

Нужен официальный файл `android.jar` из Android SDK Platform 35. В этом окружении он установлен сюда:

```text
$HOME/android-sdk/platforms/android-35/android.jar
```

Перед сборкой в текущей сессии Termux выполни:

```bash
export ANDROID_HOME="$HOME/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
test -f "$ANDROID_HOME/platforms/android-35/android.jar" && echo "Android API 35: OK"
```

## 3. Сборка

Перейди в каталог проекта и запусти:

```bash
cd ~/Mera-Termux-Project
bash ./build-termux.sh
```

Готовый APK появится здесь:

```text
build/Mera.apk
```

Скрипт создаёт DEX через `javac` и `d8`, упаковывает APK, подписывает его и запускает проверку подписи через `apksigner`. `zipalign` не требуется.

## 4. Установка

Можно открыть `build/Mera.apk` через файловый менеджер Android. Либо после `termux-setup-storage` скопировать его в загрузки:

```bash
cp build/Mera.apk ~/storage/downloads/Mera.apk
```

## Важно о ключе подписи

В каталоге `android/` лежит debug keystore из исходного проекта Mera. Он используется для подписи этой сборки. Совпадение сертификата с установленным ранее APK отдельно не подтверждено; если Android откажется обновлять приложение из-за несовпадения подписей, потребуется сначала решить вопрос с ключом или удалить старую версию (удаление стирает её данные). Не публикуй `android/debug.keystore` и не отправляй его посторонним. Пароль и alias прописаны в `build-termux.sh` для этого локального debug-ключа.

## Как загружаются веб-файлы

WebView открывает `https://mera.local/index.html`, а `WebViewClient` отдаёт локальные APK assets для этого хоста. Это сохраняет единый HTTPS-origin для ES-модулей React и `localStorage`; удалённый сервер не нужен.
