#!/usr/bin/env bash
# حارس أصول حزمة الإصدار.
#
# يفشل إن خرجت الحزمة بلا مورد يحتاجه التطبيق فعلاً ولا يمكن أن يعمل بدونه.
# هذه الموارد تُطلب في الكود، وحذفها لا يظهر في أي سجل بناء: يظهر على الجهاز
# فقط، كشاشة سوداء أو صورة غائبة.
#
# الاستخدام:
#   tools/verify_release_apk.sh app/build/outputs/apk/release/app-release.apk
#
# الخروج: 0 سليم، 1 مورد مفقود، 2 الحزمة غير قابلة للقراءة.
set -u

APK="${1:-}"
if [ -z "$APK" ] || [ ! -f "$APK" ]; then
  echo "الاستخدام: $0 <path-to-apk>" >&2
  exit 2
fi

if command -v unzip >/dev/null 2>&1; then
  ENTRIES="$(unzip -Z1 "$APK" 2>/dev/null)"
else
  ENTRIES="$(jar tf "$APK" 2>/dev/null)"
fi

if [ -z "$ENTRIES" ]; then
  echo "تعذّرت قراءة محتويات الحزمة: $APK" >&2
  exit 2
fi

MISSING=""
for prefix in \
  res/raw/splash_video \
  res/drawable-nodpi/onboarding_1 \
  res/drawable-nodpi/onboarding_2 \
  res/drawable-nodpi/onboarding_3 \
  res/drawable-nodpi/onboarding_4 \
  res/drawable-nodpi/onboarding_5 \
  res/drawable/ic_notification \
  res/mipmap-anydpi-v26/cinematix_logo
do
  if ! printf '%s\n' "$ENTRIES" | grep -q "^${prefix}"; then
    MISSING="$MISSING $prefix"
  fi
done

if [ -n "$MISSING" ]; then
  echo "" >&2
  echo "RELEASE BLOCKED — موارد مفقودة من الحزمة:$MISSING" >&2
  echo "الحزمة: $APK" >&2
  echo "" >&2
  echo "السبب الغالب: المورد مطلوب باسمه النصي داخل الكود بدل R.* فيُحذف" >&2
  echo "مع تصغير الموارد. اربطه بـ R.* أو أضفه إلى قواعد الحفظ." >&2
  exit 1
fi

COUNT="$(printf '%s\n' "$ENTRIES" | wc -l | tr -d ' ')"
echo "verify_release_apk: ok — $COUNT entries، فيديو البداية وأصول الاستعراض موجودة"
