# Релиз в магазин

## Версия

Источник правды — `app/build.gradle.kts`:

- `versionName` — то, что видит пользователь («Заметки 1.1.6» в Настройках через `BuildConfig.VERSION_NAME`)
- `versionCode` — целое число, **каждый** релиз в market обязан быть строго больше предыдущего

Текущая: **1.1.6 (14)**.

Перед выкладкой подними оба поля. Не переиспользуй старый `versionCode`.

## Подпись (критично для обновлений)

Обновление ставится поверх старой установки только если совпадают:

1. `applicationId` = `com.alekseevich47.notes` (без `.debug`)
2. тот же сертификат подписи
3. больший `versionCode`

Файлы (не в git):

- `app/keystore/upload.keystore`
- `keystore.properties` (пароли и alias)

Шаблон: `keystore.properties.example`.

**Сделай резервную копию keystore + properties сейчас.** Потеря ключа = невозможно обновлять уже установленное приложение тем же package; придётся новый `applicationId` или отдельные миграционные костыли магазина.

Debug/CI по-прежнему на `app/keystore/debug.keystore` и package `…notes.debug`.

## Сборка артефакта

Google Play / большинство сторов — AAB:

```bat
gradlew.bat :app:bundleRelease
```

Файл: `app/build/outputs/bundle/release/app-release.aab`

RuStore / прямая установка — APK:

```bat
gradlew.bat :app:assembleRelease
```

Файл: `app/build/outputs/apk/release/app-release.apk`

## Чеклист обновления

1. Поднять `versionName` / `versionCode`
2. Собрать release AAB или APK
3. Загрузить в консоль магазина как новое release
4. Убедиться, что подпись — upload key (не debug)

## Play App Signing

Если включаешь Play App Signing: в консоль один раз загружаешь upload-ключ (`upload.keystore`). Google переподписывает для устройств своим app signing key. Дальше все обновления подписывай тем же upload-ключом.
