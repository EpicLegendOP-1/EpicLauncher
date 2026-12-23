; Epic Client was called Epic Launcher until 1.4.0, and its program was "Epic Launcher.exe". The installer renames the
; desktop and Start menu shortcuts by itself. A taskbar pin keeps its old name and would point at a file that is gone,
; so aim it at the new program.
!macro customInstall
  !define OLD_PIN "$APPDATA\Microsoft\Internet Explorer\Quick Launch\User Pinned\TaskBar\Epic Launcher.lnk"
  ${if} ${FileExists} "${OLD_PIN}"
    CreateShortCut "${OLD_PIN}" "$appExe" "" "$appExe" 0 "" "" "${APP_DESCRIPTION}"
    ClearErrors
    WinShell::SetLnkAUMI "${OLD_PIN}" "${APP_ID}"
  ${endIf}
  !undef OLD_PIN
!macroend
