# Undoes install.ps1 using the newest backup-* folder next to this script.
# Run with restore.cmd (double-click) or: powershell -ExecutionPolicy Bypass -File restore.ps1

$ErrorActionPreference = 'Continue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$Root = $PSScriptRoot

$adb = (Get-Command adb.exe -ErrorAction SilentlyContinue).Source
if (-not $adb) {
    foreach ($c in (Join-Path $Root 'tools\platform-tools\adb.exe'), (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe')) {
        if (Test-Path $c) { $adb = $c; break }
    }
}
if (-not $adb) { Write-Host 'ADB не найден. Сначала запусти install.cmd или поставь platform-tools.' -ForegroundColor Red; exit 1 }
function Invoke-Sh($cmd) { (& $adb shell $cmd 2>&1 | Out-String).Trim() }

$backup = Get-ChildItem $Root -Directory -Filter 'backup-*' | Sort-Object Name -Descending | Select-Object -First 1
if (-not $backup) { Write-Host 'Нет папки backup-*: откатывать нечего.' -ForegroundColor Red; exit 1 }
Write-Host "Откат по бэкапу $($backup.Name). Продолжить? [Д/н]"
if ((Read-Host) -match '^(н|n)') { exit 0 }

$state = Get-Content -Encoding UTF8 (Join-Path $backup.FullName 'state.json') -Raw | ConvertFrom-Json

function Set-Global($key, $value) {
    if ($value -and $value -ne 'null') { Invoke-Sh "settings put global $key $value" | Out-Null }
    else { Invoke-Sh "settings delete global $key" | Out-Null }
}

Write-Host '==> Анимации и размытие' -ForegroundColor Cyan
Set-Global window_animation_scale $state.window_animation
Set-Global transition_animation_scale $state.transition_animation
Set-Global animator_duration_scale $state.animator_duration
Set-Global disable_window_blurs $state.blur

Write-Host '==> Включаю отключённые приложения' -ForegroundColor Cyan
$list = Join-Path $backup.FullName 'disabled_by_installer.txt'
if (Test-Path $list) {
    Get-Content -Encoding UTF8 $list | Where-Object { $_.Trim() } | ForEach-Object {
        Write-Host "    $_"; Invoke-Sh "pm enable $($_.Trim())" | Out-Null
    }
}

Write-Host '==> Клавиатура, цвет, главный экран' -ForegroundColor Cyan
if ($state.default_input_method -and $state.default_input_method -ne 'null') { Invoke-Sh "ime set $($state.default_input_method)" | Out-Null }
if ($state.theme -and $state.theme -ne 'null') {
    Invoke-Sh "settings put secure theme_customization_overlay_packages '$($state.theme -replace '"', '\"')'" | Out-Null
} else {
    Invoke-Sh 'settings delete secure theme_customization_overlay_packages' | Out-Null
}
$prevHome = ($state.home -split "`n" | Where-Object { $_.Trim() } | Select-Object -First 1)
if ($prevHome -and $prevHome -ne 'com.r70.launcher') {
    Invoke-Sh "cmd role add-role-holder android.app.role.HOME $($prevHome.Trim()) 0" | Out-Null
}

Write-Host 'Удалить лаунчер и TT9 с телефона? [д/Н]'
if ((Read-Host) -match '^(д|y)') {
    & $adb uninstall com.r70.launcher | Out-Null
    & $adb uninstall io.github.sspanak.tt9 | Out-Null
}

Write-Host 'Готово. Компиляция приложений остаётся, она безвредна (система сама сбросит её при обновлениях).' -ForegroundColor Green
