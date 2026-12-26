# Checkpoint 58: إصلاح `getStringList` — لا شيء آخر تغيّر

كوميت واحد فوق `11d665e` (cp57). الأساس: `4065423`.

## الخطأ

`FirestoreProfilesDataSource.kt:39-40` كانت تنادي `document.getStringList(...)`، وهي دالة غير موجودة في `DocumentSnapshot` على أندرويد (توجد في JavaScript وAdmin SDK). البناء يفشل عند السطرين، وهو نفس الملف في cp56 وcp57.

## الإصلاح

تُقرأ القائمتان كما تُقرأ بقية الحقول المرنة في الملف نفسه:

```kotlin
seriesGenres = (document.get("seriesGenres") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
filmGenres  = (document.get("filmGenres")  as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
```

## إعادة فحص كل نداء على صنف من أندرويد أو Firebase في الملفات المتغيّرة

فحصت يدوياً كل نداء على `DocumentSnapshot` و`DocumentReference` و`QuerySnapshot` و`Query` و`FirebaseFirestore` و`Task` و`Context` في الملفات التي لمستها في cp54–cp58:

| النداء | موجود على أندرويد؟ |
|---|---|
| `firestore.collection(String)` / `.document(String)` | نعم |
| `DocumentReference.get()` / `.set(Map)` | نعم |
| `DocumentSnapshot.get(String)` / `.getString` / `.getBoolean` / `.exists()` | نعم |
| `DocumentSnapshot.toObject(Class)` | نعم |
| `QuerySnapshot.documents` / `.getDocuments` | نعم |
| `SnapshotMetadata.isFromCache` | نعم |
| `FirebaseFirestoreException.code` / `.Code.PERMISSION_DENIED` | نعم |
| `Task.await()` (kotlinx-coroutines-play-services) | نعم، ومستعمل في الملف نفسه |
| `getStringList` | **لا** — وهو ما أُصلح هنا |
| `Context.filesDir` / `getSharedPreferences` / `startActivity` / `getSystemService` | نعم |
| `File.delete/exists/renameTo/copyTo/outputStream/lastModified` | نعم (JDK) |
| `booleanPreferencesKey` (DataStore) | نعم |

لم يبقَ في الملفات المتغيّرة نداء على صنف من أندرويد أو Firebase لا وجود له.

## ما لم أتحقّق منه

لا بناء هنا (لا Android SDK)، فالفحص أعلاه مراجعة يدوية لكل نداء، لا تشغيل مترجم. الفحوص الآلية: توازن الأقواس 0، تحليل الرموز 0 مشكلة حقيقية، الواردات سليمة.
