# اپلیکیشن مدیریت مشتریان | Customer Manager

اپلیکیشن اندرویدی مدیریت مشتریان با Kotlin، Jetpack Compose و Room Database.

## امکانات
- فرم ورود آزمایشی
- داشبورد و نمایش تعداد مشتریان
- ثبت مشتری (نام، شماره تماس، ایمیل و آدرس)
- مشاهده فهرست مشتریان
- ویرایش و حذف مشتری با تأیید
- جستجو بر اساس نام و شماره تماس
- ذخیره‌سازی دائمی اطلاعات در پایگاه داده محلی Room
- رابط کاربری فارسی و راست‌چین

## فناوری‌ها
- Kotlin
- Android Native
- Jetpack Compose و Material 3
- Room
- MVVM و ViewModel
- Kotlin Coroutines و Flow

## پیش‌نیازها
- Android Studio نسخه‌ای سازگار با Android Gradle Plugin 8.13.2
- JDK 17
- Android SDK 36

## اجرا
1. پروژه را در Android Studio باز کنید.
2. اجازه دهید Gradle Sync کامل شود.
3. یک Emulator یا گوشی اندرویدی متصل کنید.
4. گزینه Run را بزنید.

## ورود آزمایشی
- نام کاربری: `admin`
- رمز عبور: `123456`

> هشدار: ورود فعلی صرفاً برای نمایش فرم و جریان برنامه است و احراز هویت امن یا اتصال به سرور ندارد. برای استفاده واقعی باید احراز هویت سمت سرور، مدیریت نشست و سیاست امن نگهداری اطلاعات اضافه شود.

## ساختار
```text
CustomerManager/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/ir/mahdi/customermanager/MainActivity.kt
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── README.md
```

## وضعیت
نسخه اولیه (1.0.0). آزمون ساخت در محیط Android Studio هنوز باید اجرا شود.
