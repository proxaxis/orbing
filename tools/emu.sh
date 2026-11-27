#!/usr/bin/env bash
# TCG エミュレータ操作用ヘルパー
# 使い方:
#   tools/emu.sh shot [出力先.png]   スクリーンショット取得
#   tools/emu.sh tap X Y             タップ
#   tools/emu.sh text "文字列"       テキスト入力 (日本語不可)
#   tools/emu.sh key KEYCODE         キーイベント
#   tools/emu.sh launch              Orbit アプリ起動
#   tools/emu.sh anr                 ANR ダイアログの Wait をタップ
#   tools/emu.sh focus               フォーカス中アプリを表示
ADB=${ADB:-/home/ubuntu/android/platform-tools/adb}
DEV=${DEV:-emulator-5554}

case "$1" in
  shot) $ADB -s "$DEV" exec-out screencap -p > "${2:-/tmp/emu-shot.png}" && echo "${2:-/tmp/emu-shot.png}" ;;
  tap) $ADB -s "$DEV" shell input tap "$2" "$3" ;;
  swipe) $ADB -s "$DEV" shell input swipe "$2" "$3" "$4" "$5" "${6:-500}" ;;
  text) $ADB -s "$DEV" shell input text "$2" ;;
  key) $ADB -s "$DEV" shell input keyevent "$2" ;;
  launch) $ADB -s "$DEV" shell am start -n me.proxaxis.orbit/.MainActivity ;;
  anr) $ADB -s "$DEV" shell input tap 220 868 ;;
  focus) $ADB -s "$DEV" shell "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'" ;;
  *) $ADB -s "$DEV" "$@" ;;
esac
