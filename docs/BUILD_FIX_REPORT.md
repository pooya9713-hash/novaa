# گزارش بررسی و اصلاح Build (NOVA V3)

## وضعیت صادقانه
- در محیطی که این گزارش تهیه شد Gradle، Android SDK و اینترنت وجود نداشت؛ پس `assembleDebug` اجرا **نشد** و APK ساخته **نشد**.
- هیچ‌چیز «تأییدشده با Build واقعی» نیست. اولین Build واقعی در GitHub Actions انجام می‌شود.

## آنچه بررسی شد
- سازگاری نسخه‌ها: AGP 8.7.3 ↔ Gradle 8.9 (حداقل لازم) ↔ Kotlin 2.0.21 ↔ KSP 2.0.21-1.0.28 ↔ JDK 17 ↔ compileSdk/targetSdk 35 ↔ Compose BOM 2024.10.01. همه سازگارند و همهٔ وابستگی‌ها نسخه‌های موجود هستند.
- Manifest، منابع (strings/themes/ic_nova)، مجوزها، سرویس میکروفون (foregroundServiceType) و `<queries>`: بدون مشکل.
- تمام ۲۲ فایل Kotlin به‌صورت دستی بازبینی شدند (import، override ها، exhaustive بودن when، APIهای Compose/Room/DataStore): خطای کامپایل قطعی پیدا نشد.
- نتیجهٔ مورد انتظار تست‌های IntentParserTest با پورت معادل در پایتون دوباره محاسبه شد: همه مطابق انتظار.

## مشکل‌های پیدا شده و اصلاح‌ها
1. **Workflow قدیمی (Node 20)**: `checkout@v4`، `setup-java@v4`، `setup-gradle@v4`، `upload-artifact@v4` → به `checkout@v7`، `setup-java@v5`، `setup-gradle@v6`، `upload-artifact@v7` (همگی Node 24) ارتقا یافتند. هشدار Node.js 20 برطرف می‌شود.
2. **ناسازگاری Gradle 8.7 با AGP 8.7.3**: AGP 8.7.x به Gradle 8.9 یا بالاتر نیاز دارد و با 8.7 در مرحلهٔ configuration شکست می‌خورد. workflow و `gradle-wrapper.properties` هر دو روی 8.9 هستند. اگر در مخزن شما workflow قدیمی دیگری (با Gradle 8.7) وجود دارد، باید حذف شود.
3. **ترتیب مراحل**: قبلاً تست‌ها قبل از ساخت APK اجرا می‌شدند و یک تست ناموفق مانع ساخت APK می‌شد. حالا ابتدا `assembleDebug`، سپس بررسی وجود `app-debug.apk`، سپس آپلود Artifact و بعد تست‌ها اجرا می‌شوند.
4. **عیب‌یابی**: `--stacktrace`، چاپ نسخهٔ Java/Gradle، `timeout-minutes`، `permissions: contents: read`، `concurrency`، `if-no-files-found: error`، و آپلود گزارش‌ها (`nova-build-reports`) هنگام شکست.

## تغییر نکرد
هیچ فایل Kotlin، UI، انیمیشن، قابلیت یا معماری تغییر نکرد.

## نکته‌های غیرمرتبط با Build (فقط گزارش)
- اتصال `ws://` به ESP32 و آدرس‌های `http://` محلی برای هوش مصنوعی، به‌طور پیش‌فرض توسط Android (cleartext) مسدود می‌شوند. ربات واقعی به‌صورت پیش‌فرض خاموش است؛ هنگام فعال‌سازی نیاز به network-security-config دارد.
- `gradle/actions@v6` برای کش، شرایط استفاده (Terms of Use) جداگانه‌ای دارد. اگر نمی‌خواهید، در `setup-gradle` مقدار `cache-disabled: true` بگذارید.

## اگر باز هم Build شکست خورد
در صفحهٔ Run، مرحلهٔ قرمز را باز کنید و ۱۰ تا ۲۰ خط اول را که با `e:`، `error:` یا `What went wrong:` شروع می‌شود بفرستید.
