# r70 setup: turns a DOOV R17 / r70 (Android 14, MT6762) into a fast, simple keypad phone.
# Run with install.cmd (double-click) or: powershell -ExecutionPolicy Bypass -File install.ps1
# Everything is reversible with restore.ps1.
# -Yes answers "yes" to every question; -NoReboot skips the final reboot.
param([switch]$Yes, [switch]$NoReboot)

$ErrorActionPreference = 'Continue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$Root = $PSScriptRoot

$TT9_URL    = 'https://github.com/sspanak/tt9/releases/download/v64.0/tt9-v64.0.apk'
$TT9_SHA256 = '4fe191d25a6c8fadab44abc018d44e40c0b21f6b4477e80f5a030dacff6786dd'
$TT9_IME    = 'io.github.sspanak.tt9/.ime.TraditionalT9'
$LAUNCHER   = 'com.r70.launcher'
$MINT       = 'FF5DCAA5'

function Write-Step($text) { Write-Host ''; Write-Host "==> $text" -ForegroundColor Cyan }
function Write-Ok($text)   { Write-Host "    $text" -ForegroundColor Green }
function Write-Warn2($text){ Write-Host "    $text" -ForegroundColor Yellow }

function Read-List($file) {
    Get-Content -Encoding UTF8 $file |
        ForEach-Object { ($_ -replace '#.*$', '').Trim() } |
        Where-Object { $_ }
}

# ---------------------------------------------------------------------------------------------
# adb
# ---------------------------------------------------------------------------------------------
function Find-Adb {
    $candidates = @(
        (Join-Path $Root 'tools\platform-tools\adb.exe'),
        (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe')
    )
    $inPath = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($inPath) { return $inPath.Source }
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }

    Write-Warn2 'ADB не найден. Скачать Android platform-tools с сайта Google (~7 МБ)? [Д/н]'
    $a = if ($Yes) { "" } else { Read-Host }
    if ($a -match '^(н|n)') { throw 'Без ADB продолжить нельзя.' }
    $zip = Join-Path $env:TEMP 'platform-tools.zip'
    Invoke-WebRequest 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip -UseBasicParsing
    Expand-Archive $zip -DestinationPath (Join-Path $Root 'tools') -Force
    return (Join-Path $Root 'tools\platform-tools\adb.exe')
}

$adb = Find-Adb
function Invoke-Adb { & $adb @args 2>&1 | Out-String }
function Invoke-Sh($cmd) { (& $adb shell $cmd 2>&1 | Out-String).Trim() }

# ---------------------------------------------------------------------------------------------
# Device check
# ---------------------------------------------------------------------------------------------
Write-Step 'Ищу телефон'
& $adb start-server | Out-Null
$devices = (& $adb devices) -match "`tdevice$"
if ($devices.Count -eq 0) {
    Write-Warn2 'Телефон не найден. На телефоне:'
    Write-Warn2 '  1. Настройки → Об устройстве → 7 раз нажать на «Build number»'
    Write-Warn2 '  2. Система → Для разработчиков → включить «Отладка по USB»'
    Write-Warn2 '  3. Подключить кабель и нажать «Разрешить» (галочка «Всегда»)'
    throw 'Нет подключённого телефона.'
}
if ($devices.Count -gt 1) { throw 'Подключено несколько устройств, оставь только телефон.' }

$model   = Invoke-Sh 'getprop ro.product.model'
$sdk     = Invoke-Sh 'getprop ro.build.version.sdk'
$build   = Invoke-Sh 'getprop ro.build.display.id'
Write-Ok "Модель: $model, Android SDK $sdk, прошивка $build"
if ($model -ne 'r70') {
    Write-Warn2 "Скрипт делался для r70 (DOOV R17). У тебя «$model». Продолжить на свой страх и риск? [д/Н]"
    if ($Yes -or (Read-Host) -notmatch '^(д|y)') { exit 1 }
}

Write-Host ''
Write-Host 'Будет сделано:' -ForegroundColor White
Write-Host '  - отключены анимации и размытие'
Write-Host '  - отключены лишние приложения из config\disable.txt'
Write-Host '  - системные приложения скомпилированы для скорости'
Write-Host '  - установлен лаунчер (главный экран) и клавиатура TT9 (русский + английский)'
Write-Host '  - системный цвет: мятный'
Write-Host 'Всё обратимо через restore.cmd. Продолжить? [Д/н]'
if (-not $Yes -and (Read-Host) -match '^(н|n)') { exit 0 }

# ---------------------------------------------------------------------------------------------
# Backup
# ---------------------------------------------------------------------------------------------
Write-Step 'Сохраняю текущие настройки'
$backup = Join-Path $Root ('backup-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Force $backup | Out-Null
foreach ($ns in 'global', 'secure', 'system') {
    Invoke-Sh "settings list $ns" | Out-File -Encoding utf8 (Join-Path $backup "settings_$ns.txt")
}
Invoke-Sh 'pm list packages -d' | Out-File -Encoding utf8 (Join-Path $backup 'packages_disabled_before.txt')
@{
    default_input_method = Invoke-Sh 'settings get secure default_input_method'
    theme                = Invoke-Sh 'settings get secure theme_customization_overlay_packages'
    window_animation     = Invoke-Sh 'settings get global window_animation_scale'
    transition_animation = Invoke-Sh 'settings get global transition_animation_scale'
    animator_duration    = Invoke-Sh 'settings get global animator_duration_scale'
    blur                 = Invoke-Sh 'settings get global disable_window_blurs'
    home                 = Invoke-Sh 'cmd role get-role-holders android.app.role.HOME'
} | ConvertTo-Json | Out-File -Encoding utf8 (Join-Path $backup 'state.json')
Write-Ok "Бэкап: $backup"

# ---------------------------------------------------------------------------------------------
# Speed
# ---------------------------------------------------------------------------------------------
Write-Step 'Отключаю анимации и размытие'
Invoke-Sh 'settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0; settings put global disable_window_blurs 1' | Out-Null
Write-Ok 'Готово'

Write-Step 'Отключаю лишние приложения'
$disabledNow = @()
$wasDisabled = Invoke-Sh 'pm list packages -d'
$installed   = Invoke-Sh 'pm list packages'
foreach ($p in Read-List (Join-Path $Root 'config\disable.txt')) {
    if ($installed -notmatch "package:$([regex]::Escape($p))(\r|\n|$)") { continue }
    if ($wasDisabled -match "package:$([regex]::Escape($p))(\r|\n|$)") { continue }
    $r = Invoke-Sh "pm disable-user --user 0 $p"
    if ($r -match 'disabled') { $disabledNow += $p; Write-Ok $p } else { Write-Warn2 "$p : $r" }
}
$disabledNow | Out-File -Encoding utf8 (Join-Path $backup 'disabled_by_installer.txt')

# ---------------------------------------------------------------------------------------------
# Launcher
# ---------------------------------------------------------------------------------------------
Write-Step 'Ставлю лаунчер'
$launcherApk = Join-Path $Root 'launcher\launcher.apk'
if (-not (Test-Path $launcherApk)) { throw "Нет файла $launcherApk (скачай архив из Releases)" }
$r = Invoke-Adb install -r $launcherApk
if ($r -notmatch 'Success') { throw "Лаунчер не установился: $r" }
Invoke-Sh "pm grant $LAUNCHER android.permission.READ_CALL_LOG; pm grant $LAUNCHER android.permission.READ_MEDIA_AUDIO" | Out-Null
Invoke-Sh "cmd role add-role-holder android.app.role.HOME $LAUNCHER 0" | Out-Null
Write-Ok 'Лаунчер установлен и выбран главным экраном'

# ---------------------------------------------------------------------------------------------
# Keyboard
# ---------------------------------------------------------------------------------------------
Write-Step 'Ставлю клавиатуру TT9 (русский и английский T9)'
$tt9 = Join-Path $env:TEMP 'tt9-v64.0.apk'
if (-not (Test-Path $tt9) -or (Get-FileHash $tt9 -Algorithm SHA256).Hash -ne $TT9_SHA256) {
    Invoke-WebRequest $TT9_URL -OutFile $tt9 -UseBasicParsing
}
$hash = (Get-FileHash $tt9 -Algorithm SHA256).Hash.ToLower()
if ($hash -ne $TT9_SHA256) { throw "Контрольная сумма TT9 не совпала ($hash). Установка остановлена." }
$r = Invoke-Adb install -r $tt9
if ($r -notmatch 'Success') { throw "TT9 не установился: $r" }
Invoke-Sh "ime enable $TT9_IME; ime set $TT9_IME" | Out-Null
Write-Ok 'TT9 выбрана клавиатурой по умолчанию'

# ---------------------------------------------------------------------------------------------
# Colour
# ---------------------------------------------------------------------------------------------
Write-Step 'Системный цвет: мятный'
$json = '{\"android.theme.customization.system_palette\":\"' + $MINT + '\",\"android.theme.customization.accent_color\":\"' + $MINT + '\",\"android.theme.customization.theme_style\":\"TONAL_SPOT\",\"android.theme.customization.color_source\":\"preset\",\"android.theme.customization.color_both\":\"1\"}'
Invoke-Sh "settings put secure theme_customization_overlay_packages '$json'" | Out-Null
Invoke-Sh 'cmd uimode night yes' | Out-Null
Write-Ok 'Готово (тёмная тема включена)'

# ---------------------------------------------------------------------------------------------
# Compile
# ---------------------------------------------------------------------------------------------
Write-Step 'Компилирую приложения для скорости (несколько минут)'
foreach ($p in Read-List (Join-Path $Root 'config\compile.txt')) {
    if ($installed -notmatch "package:$([regex]::Escape($p))(\r|\n|$)" -and $p -ne $LAUNCHER -and $p -ne 'io.github.sspanak.tt9') { continue }
    $r = Invoke-Sh "cmd package compile -m speed -f $p"
    if ($r -match 'Success') { Write-Ok $p } else { Write-Warn2 "$p : $r" }
}

Write-Step 'Перезагружаю телефон'
if (-not $NoReboot) { & $adb reboot }

Write-Host ''
Write-Host 'Готово!' -ForegroundColor Green
Write-Host 'Осталось сделать на телефоне один раз:'
Write-Host '  - Открыть любое поле ввода: TT9 сама скачает словарь (нужен интернет).'
Write-Host '  - Настройки TT9 → Языки: включить «Русский» и «English».'
Write-Host 'Клавиши в тексте: # — режим (Абв / абв / 123), долгое # — язык.'
Write-Host 'Лаунчер: левая софт-клавиша — меню, правая — контакты, джойстик вправо — все приложения.'
Write-Host "Отменить всё: restore.cmd (использует бэкап $backup)"
