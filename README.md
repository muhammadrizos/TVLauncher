# TV Launcher v3 - "Crystal Vision" uchun uy tizimi

Muallif: muhammadrizos. Apple-TV-uslubidagi ORIGINAL dizayn (Apple belgilari yo'q).
Zero-dependency, 1 GB RAM uchun yengil, tarmoqqa ulanmaydi (INTERNET ruxsati yo'q!).

## 0. Bir martalik: imzo kaliti (Secrets)
1. Settings -> Secrets and variables -> Actions -> New repository secret:
   - ANDROID_KEYSTORE_PASSWORD  (o'zing o'yla: harflar+raqamlar, min 12). BOSHQA parol secret KERAK EMAS.
   - ANDROID_KEY_ALIAS = tvlauncher  (ixtiyoriy)
2. Actions -> setup-signing -> Run workflow -> artifact `keystore-base64` yuklab ol.
3. New repository secret: ANDROID_KEYSTORE_BASE64 = keystore-base64.txt matni (Ctrl+A, Ctrl+C).
4. Shu workflow run'ni va artifactni O'CHIR.

## 1. APK olish
Actions -> build -> Run workflow -> Artifacts -> TVLauncher-apk.

## 2. TV'ga birinchi o'rnatish
ESKI v2 ni bir marta o'chirish SHART (yangi kalit!): X-plore -> Applications -> TVLauncher -> Uninstall.
Keyin: PC brauzer http://192.168.0.106:1111 -> Upload APK -> TV'da X-plore -> APK -> Install.

## 3. Home qilish
HOME tugmasi -> TV Launcher -> "Har doim/Always". Chiqmasa:
TV Sozlamalar -> Ilovalar -> По умолчанию -> Главный экран -> TV Launcher.
Yoki PC yordamchisi: pc\start.bat -> menyu [3].

## 4. AirScreen (iPhone ekrani)
AirScreen APK'ni PC'da yuklab, X-plore orqali o'rnat. Shell'dagi AirScreen kartasi o'zi ochadi.

## 5. PC yordamchisi (ixtiyoriy, ADB)
pc\start.bat -> menyu. ADB yoqish: TV Sozlamalar -> Device Preferences -> About -> Build ustida OK x7 ->
Developer options -> USB/Network debugging. Android 11+ da menyu [7] Pair (6 xonali kod).
Debloat [5] = reversibel (backup + pm install-existing bilan qaytadi).

## 6. Favqulodda chiqish
BACK + OK birga 5 sek = "Home tanlash" oynasi. Settings'da ham bor. O'zingni hech qachon qamab qo'ymaysan.

## 7. Yangilash
Yangi APK shunchaki ustidan o'rnatiladi (bir xil kalit). Agar "INSTALL_FAILED_UPDATE_INCOMPATIBLE"
chiqsa: eski versiya boshqa kalit bilan imzolangan -> bir marta o'chirib o'rnat.

## 8. Muammolar
- USB flash ko'rinmaydi -> normal bu firmware'da; X-plore (1111) ishlat.
- ADB "unauthorized" -> TV'dagi ruxsat oynasida OK bos.
- Launcher qaytib ketti -> Settings'da "Launcher qaytaruvchi xizmat" ni yoq (Accessibility).
- Sekinlik -> Settings -> Fon -> Statik.

## 9. Diagnostika
Shell -> Sozlamalar -> Diagnostika -> Nusxa olish. Fayl: Download/TVLauncher-diagnostika.txt
(PC brauzer http://192.168.0.106:1111 orqali o'qib yuborish mumkin).

## 10. Qat'iy qoidalar
Root YO'Q, firmware/recovery flash YO'Q, telemetry YO'Q, tarmoq chaqiruvlari YO'Q.