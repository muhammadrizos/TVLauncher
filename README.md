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
Root Gradle sozlamalari shu papkada bor; GitHub Actions Gradle 8.9 va JDK 17 bilan build qiladi.
GitHub'ga qo'lda yuklaganda papka ichidagi fayllarni repo ildiziga joyla; `pc\tools`, `pc\backups`,
`*.keystore`, `keystore-base64.txt`, `local.properties` va APK fayllarini yuklama.

## 2. TV'ga birinchi o'rnatish
ESKI v2 ni bir marta o'chirish SHART (yangi kalit!): X-plore -> Applications -> TVLauncher -> Uninstall.
Keyin: TV va PC bir Wi-Fi tarmog'ida bo'lsin; X-plore Wi-Fi serverini (1111-port) yoqing va TV IP manzilidagi `http://TV_IP:1111` orqali APK'ni yuboring.
`ANDROID_KEYSTORE_BASE64` sozlanmagan bo'lsa, build vaqtinchalik kalit ishlatadi; har build APK'si yangilash uchun mos kelmaydi va oldingi ilovani o'chirish talab qilinishi mumkin. Doimiy yangilash uchun yuqoridagi imzo kalitini bir marta sozlang.

## 3. Home qilish
HOME tugmasi -> TV Launcher -> "Har doim/Always". Chiqmasa:
TV Sozlamalar -> Ilovalar -> По умолчанию -> Главный экран -> TV Launcher.
Yoki PC yordamchisi: pc\start.bat -> menyu [3].

## 4. AirScreen (iPhone ekrani)
AirScreen APK'ni PC'da yuklab, X-plore orqali o'rnat. Shell'dagi AirScreen kartasi o'zi ochadi.

## 5. PC yordamchisi (ixtiyoriy, ADB)
pc\start.bat -> menyu. ADB yoqish: TV Sozlamalar -> Device Preferences -> About -> Build ustida OK x7 ->
Developer options -> USB/Network debugging. Android 11+ da menyu [7] Pair: Pair device oynasidagi IP:PORT/kodni, keyin asosiy Wireless debugging oynasidagi ulanish IP:PORT'ni kiriting. Boshqa menyu amallarida yordamchi TV IP:PORT'ni so'raydi.
Debloat [5] = reversibel (backup + pm install-existing bilan qaytadi).

## 6. Favqulodda chiqish
BACK + OK birga 5 sek = "Home tanlash" oynasi. Settings'da ham bor. O'zingni hech qachon qamab qo'ymaysan.

## 7. Yangilash
Yangi APK shunchaki ustidan o'rnatiladi (bir xil kalit). Agar "INSTALL_FAILED_UPDATE_INCOMPATIBLE"
chiqsa: eski versiya boshqa kalit bilan imzolangan -> bir marta o'chirib o'rnat.

## 8. Muammolar
- USB flash ko'rinmaydi -> normal bu firmware'da; X-plore (1111) ishlat.
- ADB "unauthorized" -> TV'dagi ruxsat oynasida OK bos.
- TV IP/port o'zgarsa, `pc\start.bat` yordamchisi so'raganda yangi IP:PORT kiriting.
- Launcher qaytib ketti -> Settings'da "Launcher qaytaruvchi xizmat" ni yoq (Accessibility).
- Sekinlik -> Settings -> Fon -> Statik.

## 9. Diagnostika
Shell -> Sozlamalar -> Diagnostika -> Nusxa olish. Fayl: Download/TVLauncher-diagnostika.txt
(PC'dan olish uchun TV IP manzilidagi X-plore Wi-Fi serveridan foydalaning).

## 10. Qat'iy qoidalar
Root YO'Q, firmware/recovery flash YO'Q, telemetry YO'Q, tarmoq chaqiruvlari YO'Q.