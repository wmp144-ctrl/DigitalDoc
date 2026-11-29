# Digital Docs — مدیریت اسناد دیجیتال (اندروید)

اپلیکیشن بومی اندروید برای مدیریت اسناد، کاملاً آفلاین و بدون ارسال هیچ داده‌ای به سرور.
رابط کاربری فارسی/انگلیسی با RTL کامل، تم روشن/تاریک و حالت سیستم.

- **شناسه اپ (Release):** `com.digitaldoc.manager`
- **نسخه:** `1.0.0` (versionCode `1`)
- **حداقل اندروید:** 8.0 — API 26
- **هدف:** Android 15 — API 35
- **نام نمایشی:** Digital Docs / اسناد دیجیتال

## دریافت APK

| فایل | حجم | کاربرد |
|---|---|---|
| [DigitalDocManager-1.0.0-release.apk](dist/DigitalDocManager-1.0.0-release.apk) | ~۵۵ مگابایت | نسخه اصلی، امضاشده با کلید پروژه |
| [DigitalDocManager-1.0.0-debug.apk](dist/DigitalDocManager-1.0.0-debug.apk) | ~۶۰ مگابایت | نسخه دیباگ با شناسه `.debug` (قابل نصب در کنار نسخه اصلی) |

مجموع checksumها در [dist/SHA256SUMS.txt](dist/SHA256SUMS.txt):

```
06529d49d7349fd5788840a217fdd8db9097012719cb0d73e14881fb2616e063  DigitalDocManager-1.0.0-release.apk
9539de210840541c644f0819c02405c0336559a03a1d07168003a1c559f684a7  DigitalDocManager-1.0.0-debug.apk
```

### نصب

1. فایل `DigitalDocManager-1.0.0-release.apk` را روی گوشی کپی کنید.
2. در تنظیمات اندروید، نصب از منبع ناشناس (Install unknown apps) را برای فایل‌منیجر یا مرورگر مجاز کنید.
3. APK را باز کرده و نصب کنید.

حجم زیاد APK به دلیل بسته‌بندی موتور OCR آفلاین (traineddata انگلیسی و فارسی) و کتابخانه‌های بومی چهار معماری (`arm64-v8a`، `armeabi-v7a`، `x86`، `x86_64`) است.

## ویژگی‌ها

- **داشبورد:** تعداد اسناد، دسته‌بندی‌ها، اسناد اخیر، اسناد نزدیک به انقضا، دسترسی سریع به اسکن/پوشه/جست‌وجو.
- **اسناد:** فهرست با بندانگشتی، فیلتر پوشه/دسته/نوع، مرتب‌سازی، ورود فایل از حافظه، حذف، تغییر نام، اشتراک‌گذاری، خروجی و «باز کردن با».
- **پوشه‌ها:** پوشه و زیرپوشه نامحدود، مسیر کامل، جابه‌جایی سند بین پوشه‌ها، مدیریت دسته‌بندی‌ها با رنگ.
- **اسکنر:** دوربین CameraX، عکس چندصفحه‌ای، حذف/بازآرایی صفحه‌ها، ساخت PDF، OCR اختیاری هنگام ذخیره.
- **جست‌وجو:** در نام، متن استخراج‌شده، برچسب‌ها و توضیحات؛ فیلتر پوشه/دسته/نوع.
- **یادآورها:** تاریخ انقضا، یادآوری روزانه با WorkManager، نوتیفیکیشن با باز کردن مستقیم سند.
- **جزئیات سند:** پیش‌نمایش PDF (تا ۲۵ صفحه) و تصویر، متن استخراج‌شده، OCR دستی، برچسب، توضیح، دسته، پوشه، تاریخ انقضا، رمزنگاری، اشتراک‌گذاری، خروجی و حذف.
- **تنظیمات:** زبان فارسی/انگلیسی، تم روشن/تاریک/سیستم، زبان OCR، قفل PIN و اثر انگشت، پشتیبان‌گیری/بازیابی، پاک‌سازی کش، آمار مصرف فضا.
- **پشتیبانی فایل:** PDF، JPG/PNG/WebP/GIF/BMP/HEIC، DOCX، XLSX، DOC، XLS، TXT و فایل‌های عمومی.
- **کاملاً آفلاین:** اپ مجوز `INTERNET` ندارد.

## فناوری

Kotlin · Jetpack Compose (Material 3) · Navigation Compose · Room/SQLite · CameraX · WorkManager · SAF
Tesseract 3 (tess-two 9.1.0) برای OCR آفلاین · PDFBox-Android · Android Keystore (AES-GCM) · EncryptedSharedPreferences · BiometricPrompt · Coil

> OCR با Tesseract انجام می‌شود (نه ML Kit) چون ML Kit از فارسی پشتیبانی نمی‌کند و این روش کاملاً آفلاین است.

## ساخت از سورس

پیش‌نیازها:

- JDK 17
- Android SDK Platform 35 و Build-Tools 35.0.0
- Gradle Wrapper موجود در پروژه (Gradle 8.9)

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties

./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

خروجی:

```
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk
```

### امضای Release

فایل‌های `keystore/ddm-release.jks` و `keystore.properties` برای امضای نسخه Release استفاده می‌شوند و هر دو در `.gitignore` هستند. **این دو فایل را نگه دارید**؛ بدون کلید یکسان، انتشار به‌روزرسانی برای نسخه نصب‌شده ممکن نیست. رمزها را در هیچ فایل عمومی قرار ندهید.

اگر `keystore.properties` وجود نداشته باشد، Gradle نسخه Release را بدون امضا می‌سازد.

## امنیت و حریم خصوصی

- همه فایل‌ها در حافظه داخلی خصوصی اپ (`filesDir/documents`) ذخیره می‌شوند.
- اسناد حساس با **AES-GCM** و کلید **Android Keystore** رمز می‌شوند؛ بندانگشتی این اسناد ذخیره نمی‌شود.
- قفل اپ با **PIN** (هش PBKDF2 در EncryptedSharedPreferences) و **اثر انگشت**؛ قفل خودکار پس از ۶۰ ثانیه حضور در پس‌زمینه.
- پیش‌نمایش/اشتراک/خروجی/بکاپ سند رمزدار، موقتاً رمزگشایی می‌شود. فایل‌های موقت در کش اپ هستند و در شروع بعدی اپ پاک می‌شوند.
- بکاپ ZIP با `manifest.json` است و می‌تواند با رمز عبور (PBKDF2 + AES-GCM) رمز شود. بازیابی به‌صورت merge با شناسه‌های جدید انجام می‌شود.
- هیچ مجوز اینترنتی وجود ندارد و داده‌ای به بیرون ارسال نمی‌شود. (WorkManager ممکن است مجوز `ACCESS_NETWORK_STATE` را اضافه کند؛ این مجوز فقط وضعیت شبکه را می‌خواند و دسترسی اینترنت نیست.)

## OCR

- زبان‌ها: فارسی + انگلیسی (`fas+eng`) یا فقط انگلیسی؛ انتخاب در تنظیمات.
- داده‌های آموزشی (`fas.traineddata`، `eng.traineddata`) داخل assets هستند و در اولین استفاده به حافظه اپ کپی می‌شوند.
- متن PDF با PDFBox و متن DOCX/XLSX با خواندن XML داخلی استخراج می‌شود.
- OCR روی PDF تا ۲۰ صفحه و روی تصویر کامل انجام می‌شود؛ PDF اسکن‌شده هنگام ورود، در صورت خالی بودن متن، به‌صورت خودکار OCR می‌شود.

## ساختار پروژه

```
app/src/main/java/com/digitaldoc/manager/
├── data/          Room entities/DAO/database + DocumentRepository
├── util/          FileStorage, DocumentCrypto, PdfUtils, TextExtractor,
│                  OcrEngine, BackupManager, SecurityManager, SettingsStore,
│                  NotificationHelper/ReminderWorker, DocumentActions, Formats
├── ui/            theme, Common components, ViewModels, AppNav
│   └── screens/   Dashboard, Documents, DocumentDetail, Folders,
│                  Search, Reminders, Scanner, Settings
├── MainActivity.kt
└── DdmApp.kt
```

## محدودیت‌ها و نکات

- در این محیط ابری، دستگاه اندروید یا امولاتور در دسترس نبود؛ بنابراین اپ **روی دستگاه اجرا نشده** است. صحت ساخت، lint و بسته‌بندی APK بررسی شده، اما دوربین، OCR، اثر انگشت، SAF و نوتیفیکیشن باید روی گوشی واقعی آزمایش شوند.
- دقت OCR به کیفیت تصویر، نور و نوع متن بستگی دارد.
- فایل‌های قدیمی `.doc`/`.xls` وارد و با اپ خارجی باز می‌شوند، اما پیش‌نمایش متنی داخلی ندارند؛ `.docx`/`.xlsx` متن‌شان استخراج می‌شود.
- سقف ورود هر فایل ۱۰۰ مگابایت است.
- بازیابی بکاپ می‌تواند اسناد تکراری ایجاد کند (چون merge است).
- نسخه Release برای توزیع خارج از Play Store و به‌صورت sideload است.

## بررسی‌های انجام‌شده

- `./gradlew :app:assembleDebug` ✅
- `./gradlew :app:assembleRelease` ✅ (شامل `lintVitalRelease`)
- `apksigner verify` برای هر دو APK ✅ (APK Signature Scheme v2)
- بررسی manifest با `aapt2`: بسته‌ها، `minSdk 26`، `targetSdk 35`، نبود مجوز `INTERNET`، و authority صحیح FileProvider
- بررسی محتوای APK: وجود `assets/tessdata/fas.traineddata` و `eng.traineddata` و کتابخانه‌های بومی OCR
