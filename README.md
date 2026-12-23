# واژه‌چرخ — بازی املای فارسی برای اندروید

حرف‌های روی دایره را با کشیدن انگشت به هم وصل کن و کلمه‌ها را بساز.

> **وضعیت:** نسخه‌ی ۰٫۱٫۰. منطق بازی با ۱۷ تست خودکار بررسی شده است. **بخش اندروید (رابط کاربری، Room، دانلود پس‌زمینه) هنوز کامپایل و روی دستگاه اجرا نشده است.** جزئیات در `TODO.md`.

## ساخت APK با GitHub (ساده‌ترین راه، بدون Android Studio)
1. یک مخزن **عمومی** بساز و محتوای این پوشه (همراه `.github`) را در شاخه‌ی `main` قرار بده.
2. در مخزن: Settings → Pages → Source را روی **GitHub Actions** بگذار.
3. تب Actions → «Build APK and audio» → Run workflow.
4. APK در بخش Artifacts (نام `apk`) است. صداها خودکار روی GitHub Pages منتشر می‌شوند و همین APK آن‌ها را دانلود می‌کند.

## ساخت در Android Studio
- نیازمندی: Android Studio تازه، JDK 17، Android SDK 35.
- پوشه را باز کن و Run بزن. خط فرمان: `./gradlew :core:test :app:assembleDebug`
- خروجی: `app/build/outputs/apk/debug/app-debug.apk`

## تنظیمات ضروری
- آدرس صدا: `audioBaseUrl` در `gradle.properties` (باید `https` باشد و به `/` ختم شود). اگر خالی باشد بازی بدون صدای حروف و کلمات اجرا می‌شود.
- حداقل اندروید: ۸ (API 26).
- `app/debug.keystore` فقط کلید آزمایشی است (رمز `android`). برای انتشار، کلید خصوصی خودت را بساز و در مخزن نگذار.

## تست بدون Android SDK
`KOTLINC=/path/to/kotlinc tools/run-core-tests.sh` (به JUnit4 در `/usr/share/java` نیاز دارد).
