#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="${GITHUB_WORKSPACE:?GITHUB_WORKSPACE no está definido}"
APK="$ROOT/android/app/build/outputs/apk/debug/app-debug.apk"
PACKAGE="tv.redink.rewind2026"
LOGCAT="$ROOT/redink-android-logcat.txt"
CRASH="$ROOT/redink-android-crash.txt"

collect_logs() {
  local status=$?
  if adb get-state >/dev/null 2>&1; then
    adb logcat -d -v threadtime > "$LOGCAT" || true
    adb logcat -d -b crash -v threadtime > "$CRASH" || true
  fi
  if [[ $status -ne 0 ]]; then
    echo "La prueba de arranque falló (código $status)."
    [[ -s "$CRASH" ]] && cat "$CRASH" || true
    [[ -s "$LOGCAT" ]] && tail -n 250 "$LOGCAT" || true
  fi
  return "$status"
}
trap collect_logs EXIT

echo "=== Verificación del APK ==="
echo "Ruta esperada: $APK"
if [[ ! -s "$APK" ]]; then
  echo "No existe un APK válido en la ruta de salida."
  echo "Contenido disponible de android/app/build/outputs:"
  find "$ROOT/android/app/build/outputs" -maxdepth 5 -type f -printf '%p (%s bytes)\\n' 2>/dev/null | head -80 || true
  exit 1
fi
ls -lh "$APK"
file "$APK"

echo "=== Instalación en el emulador ==="
adb wait-for-device
adb get-state
adb install -r "$APK"

echo "=== Inicio de Redink TV ==="
adb logcat -c
adb shell am force-stop "$PACKAGE"
adb shell am start -W -n "$PACKAGE/.MainActivity"
sleep 25

if ! adb shell pidof "$PACKAGE" >/dev/null 2>&1; then
  echo "Redink TV no sigue ejecutándose después de abrirse."
  exit 1
fi

adb logcat -d -b crash -v threadtime > "$CRASH"
if grep -E "FATAL EXCEPTION|Fatal signal|ANR in|Process: tv\\.redink\\.rewind2026" "$CRASH"; then
  echo "Se detectó un fallo durante el arranque."
  exit 1
fi

echo "Redink TV permanece activa en el emulador después de abrirse."
adb shell dumpsys activity activities | grep -E "$PACKAGE/.MainActivity|ResumedActivity" || true
