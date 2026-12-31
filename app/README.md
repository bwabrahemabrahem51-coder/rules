# تطبيق القوانين العراقية 1.0.3

هذا المجلد هو جذر مشروع Android Studio. تتوفر [تعليمات البناء والتحقق](../README.md) و[ملاحظات التدقيق](../Iraqi-Laws-1.0.3-Review.md) في المجلد الأعلى.

```sh
./gradlew verifyLaws testDebugUnitTest lintDebug assembleDebug assembleRelease
```

يستخدم Windows ملف `gradlew.bat`. بيانات التطبيق موجودة داخل `src/main/assets/laws`. لتحديثها غيّر ملفات `data` في الجذر ثم شغّل أداة المزامنة كما هو موضح في دليل المشروع.
