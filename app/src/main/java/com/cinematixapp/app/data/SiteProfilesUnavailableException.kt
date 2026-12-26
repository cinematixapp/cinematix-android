package com.cinematixapp.app.data

/**
 * قراءة ملفات الموقع **رُفضت** — لا أن الشبكة غابت.
 *
 * التمييز مقصود: انقطاع الشبكة يحدث كل يوم ولا يستحق رسالة، أما رفض القراءة
 * فيعني أن قواعد Firestore لا تسمح للحساب بقراءة وثيقته في `users/{uid}`،
 * وحينها سيرى المستخدم منتقياً فارغاً وهو يملك ملفاً على الموقع. النوع هنا
 * محايد: الطبقة التي تتحدث إلى Firestore هي وحدها التي تعرف سبب الرفض.
 */
class SiteProfilesUnavailableException(
    message: String = "site-profiles-refused"
) : Exception(message)
