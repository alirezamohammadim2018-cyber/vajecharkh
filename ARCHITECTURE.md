# معماری
دو ماژول Gradle:

- `core/` — Kotlin خالص، بدون وابستگی به اندروید: `Words` (بانک)، `Game` (وضعیت، قوانین مسیر)، `Generator` (انتخاب مرحله)، `CircleLayout` (هندسه و ظرفیت)، `Sounds` (شناسه‌ی صدا)، `AudioDownloader` (manifest و دانلود قابل ادامه). بانک کلمات در `core/src/main/resources/words.tsv`.
- `app/` — Jetpack Compose:
  - `ui/` صفحه‌ها، `LetterCircle` (لمس و رسم خط)، `GameViewModel`، `Theme`
  - `data/` Room (مرحله و سابقه‌ی کلمات)، DataStore (تنظیمات)
  - `audio/` `DownloadWorker` (WorkManager + سرویس پیش‌زمینه dataSync)، `AudioPlayer` (SoundPool برای حروف، MediaPlayer برای کلمات)

**جریان داده:** لمس → `GameViewModel` → `GameEngine` (خالص) → وضعیت جدید → UI و `GameRepository`.

**تصمیم‌ها**
- وضعیت مرحله یک رشته‌ی نسخه‌دار در یک ردیف Room است تا یک‌جا و اتمیک نوشته شود؛ ذخیره‌ی خراب باعث کرش نمی‌شود.
- DI و کتابخانه‌ی Navigation استفاده نشده؛ سه صفحه نیازی ندارند.
- دانلود با `HttpURLConnection` و manifest متنی (TSV) تا در JVM تست شود.

**ابزارها:** `tools/wordbank/` (ساخت بانک)، `tools/audio/` (تولید صدا)، `.github/workflows/build.yml`.
