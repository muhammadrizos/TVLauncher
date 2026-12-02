# ARCHITECTURE (qisqa)

## Qatlamlar
- `AuroraView` - fon (3 radial-gradient blob, shaderlar keshda, <=20fps, screen-off/pause'da to'xtaydi; low-RAM'da statik)
- `MainActivity` - HOME: soat/sana (TextClock, 24h), "Asosiy" qatori (HorizontalScrollView), GridView (barcha ilovalar)
- `AppRepository` - ilovalar bitta background executor'da, ikonlar LruCache(128) + LetterTile placeholder
- `Stores` (pure) - HiddenStore/FeaturedStore: CSV codec + toggle/move (unit test)
- `ProtectedApps`/`Debloat` (pure) - himoyalangan ro'yxat + nomzodlar + ADB buyruqlari (unit test)
- `Prefs` - SharedPreferences (til, fon, guard, escape, hidden, featured)
- `SettingsActivity` - Til/Fon/Yashirilganlar/Debloat/Diagnostika/Wi-Fi/Ekran/Ovoz/Ilovalar/Quvvat/Home/Guard/About
- `ReturnHomeService` - AccessibilityService: faqat TYPE_WINDOW_STATE_CHANGED event (polling YO'Q);
  HOME-kategoriya paketlari ochilsa -> performGlobalAction(GLOBAL_ACTION_HOME)
- `BootReceiver` - BOOT_COMPLETED -> startActivity (Android 10+ bloklasa ham Home roli o'zi ishga tushiradi)
- `Diagnostics` - hisobot + crash.log (TvApp'dagi UncaughtExceptionHandler) + 3 xil yo'lda faylga yozish

## Xotira byudjeti
- Ikonlar: keshlangan Drawable, 128 slot; placeholder LetterTile
- Fon rasmi: RGB_565 + inSampleSize (ekran kengligiga)
- R8 + shrinkResources; hech qanday 3rd-party runtime kutubxona yo'q (junit faqat test)
- main thread'da faqat draw; barcha IO/decode background'da

## Signatsiya pipeline
setup-signing (keytool, parollar Secrets'dan) -> keystore-base64 artifact -> ANDROID_KEYSTORE_BASE64 secret ->
build.yml decode qiladi -> gradle env orqali release signing. Secret bo'lmasa: VAQTINCHA kalit generatsiya
qilinadi + warning (bunday APK ustidan yangilanmaydi!).

## Escape hatches
BACK+OK 5s -> ACTION_HOME_SETTINGS; Settings'da "Home ilovani tanlash"; HomeGuard service (off by default).

## Ataylab YO'Q
INTERNET ruxsati, root, flash, polling loop, analytics, uchinchi tomon libs.