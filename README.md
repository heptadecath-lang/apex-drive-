# Apex Drive

Вид от первого лица из кабины, покатушки на автомобиле на Android.

- Kotlin, OpenGL ES 3.0, minSdk 26
- Целевое устройство: Redmi Note 12 Pro (Adreno 618, 8 ГБ RAM), цель — от 30 FPS
- APK собирается GitHub Actions при каждом пуше в `main` и публикуется в Releases

## Сборка

```
gradle assembleDebug
```

Артефакт: `app/build/outputs/apk/debug/app-debug.apk`.
