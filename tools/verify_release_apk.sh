#!/usr/bin/env bash
# Release package guard.
#
# Fails when the package is missing an asset the app cannot work without.
# These assets are requested by code, and losing one shows up on a device as a
# black screen or a missing image, never in a build log.
#
# The check is deliberately independent of how the build packs the APK:
#   1. every required resource NAME must be in resources.arsc. Names survive
#      path shortening, so this still works when AGP renames files.
#   2. the bytes must actually be in the package: one entry near the splash
#      video's size, and five entries matching the onboarding image sizes.
#
# Usage: tools/verify_release_apk.sh <path-to-apk>
# Exit: 0 good, 1 asset missing, 2 the package cannot be read.

set -u

APK="${1:-}"
if [ -z "$APK" ] || [ ! -f "$APK" ]; then
  echo "usage: $0 <path-to-apk>" >&2
  exit 2
fi

python3 - "$APK" <<'PY'
import sys
import zipfile

apk = sys.argv[1]

# Names the app asks for through R.*, so the shrinker must keep them.
REQUIRED_NAMES = [
    "splash_video",
    "onboarding_1",
    "onboarding_2",
    "onboarding_3",
    "onboarding_4",
    "onboarding_5",
    "ic_notification",
    "cinematix_logo",
]

# Byte sizes in the source tree. WebP and MP4 are copied verbatim into the
# package, so their packed size matches. PNG may be re-encoded by the build, so
# ic_notification is verified by name only.
SPLASH_MP4_SIZE = 318367
ONBOARDING_WEBP_SIZES = [156720, 47970, 161344, 168826, 77378]
TOLERANCE = 0.02  # 2 percent

try:
    zf = zipfile.ZipFile(apk)
except Exception as exc:  # noqa: BLE001
    print(f"cannot read the package: {apk}: {exc}", file=sys.stderr)
    sys.exit(2)

infos = zf.infolist()
sizes = {i.filename: i.file_size for i in infos}

try:
    arsc = zf.read("resources.arsc")
except KeyError:
    print("cannot read resources.arsc: not a packaged Android app", file=sys.stderr)
    sys.exit(2)

problems = []

missing_names = [n for n in REQUIRED_NAMES if arsc.count(n.encode("utf-8")) == 0]
if missing_names:
    problems.append(
        "resource names missing from resources.arsc: " + ", ".join(missing_names)
    )

def near(value, target):
    return abs(value - target) <= target * TOLERANCE

mp4_ok = any(n.endswith(".mp4") and near(s, SPLASH_MP4_SIZE) for n, s in sizes.items())
if not mp4_ok:
    biggest = max((s for n, s in sizes.items() if n.endswith(".mp4")), default=None)
    problems.append(
        "no mp4 entry near %d bytes (the splash video); largest mp4 found: %s"
        % (SPLASH_MP4_SIZE, biggest if biggest is not None else "none")
    )

webp_sizes = sorted(s for n, s in sizes.items() if n.endswith(".webp"))
for target in ONBOARDING_WEBP_SIZES:
    if not any(near(s, target) for s in webp_sizes):
        problems.append("no webp entry near %d bytes (an onboarding image)" % target)

if problems:
    print("", file=sys.stderr)
    print("RELEASE BLOCKED — the package is missing an asset the app needs:", file=sys.stderr)
    for p in problems:
        print("  - " + p, file=sys.stderr)
    print("package: " + apk, file=sys.stderr)
    print("", file=sys.stderr)
    print(
        "Usual cause: the asset is requested by a text name instead of R.*, so the "
        "resource shrinker drops it.",
        file=sys.stderr,
    )
    sys.exit(1)

print(
    "verify_release_apk: ok — %d entries, all %d required resources present in the "
    "resource table, splash video and five onboarding images present in the package"
    % (len(infos), len(REQUIRED_NAMES))
)
PY
