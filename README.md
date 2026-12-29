# PhoneOS for Android

Первая Android-версия PhoneOS: встроенный WebView-браузер, загрузка файлов через системный DownloadManager и файловый выбор через Android Storage Access Framework.

## Возможности
- Главный экран PhoneOS.
- Встроенный браузер: адресная строка, поиск, назад/вперёд/обновить/домой.
- Загрузки через системный менеджер Android.
- Выбор файлов через системное окно Android.

## Ограничения первой версии
- Это приложение Android, а не замена Android OS.
- Файловый доступ предоставляется только к выбранным пользователем файлам/папкам.
- APK можно скачать, но установка выполняется Android Installer и может потребовать разрешения «Установка неизвестных приложений».
- Некоторые сайты могут ограничивать работу во встроенном WebView.
- Нет звонков, аккаунтов или синхронизации.

## Сборка APK
1. Установи Android Studio и JDK 17.
2. Открой **корень репозитория PhoneOS** — папку с `settings.gradle`.
3. В Android Studio открой **Tools → SDK Manager** и установи **Android 15.0 (API 35)**.
4. Выбери **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

Для командной строки нужны Gradle 8.9, Android SDK Platform 35 и JDK 17:
`gradle --no-daemon assembleDebug`

## Скачать APK из GitHub Actions
1. Открой репозиторий **PhoneOS** на GitHub.
2. Нажми **Actions** → **Build PhoneOS APK**.
3. Открой успешный запуск сборки.
4. Внизу страницы в разделе **Artifacts** нажми **PhoneOS-debug-apk**.

Workflow запускается автоматически при push в `main`; его также можно запустить вручную через **Actions → Build PhoneOS APK → Run workflow**.
