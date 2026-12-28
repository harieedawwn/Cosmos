@echo off
chcp 65001 >nul
title Cosmos
set "COSMOS_SELF=%~f0"
powershell -NoProfile -Command "$t=[IO.File]::ReadAllText($env:COSMOS_SELF,[Text.Encoding]::UTF8); try { & ([scriptblock]::Create($t.Substring($t.LastIndexOf('#'+'PS#')+4))) } catch { Write-Host ''; Write-Host ('LOI: '+$_.Exception.Message) -ForegroundColor Red; Write-Host 'Chup man hinh nay gui lai cho Claude.' }"
echo.
pause
exit /b
#PS#
$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = [Text.Encoding]::UTF8 } catch {}
$Repo = 'https://github.com/harieedawwn/Cosmos.git'
$Root = if ($env:COSMOS_ROOT) { $env:COSMOS_ROOT } else { 'C:\dev' }
$Dry = [bool]$env:COSMOS_DRY
function Say($t, $c = 'White') { Write-Host $t -ForegroundColor $c }
function Need($cmd) { [bool](Get-Command $cmd -ErrorAction SilentlyContinue) }
function Run($exe, [string[]]$a) {
  if ($Dry) { Say "  (thử) $exe $($a -join ' ')" DarkGray; return }
  & $exe @a; if ($LASTEXITCODE -ne 0) { throw "Lệnh lỗi: $exe $($a -join ' ')" }
}
Say "`n=== Cài đặt Cosmos ===`n" Magenta

# 1. Máy
$ram = if ($env:COSMOS_RAM) { [int]$env:COSMOS_RAM } else { [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB) }
$copies = if ($ram -ge 30) { 3 } elseif ($ram -ge 15) { 2 } else { 1 }
Say "RAM: $ram GB, nên chạy $copies phiên song song"
if (-not (Need git)) { throw 'Chưa có Git. Tải ở https://git-scm.com/download/win rồi chạy lại file này.' }

# 2. JDK 17
$jdkRoot = if ($env:COSMOS_JDK) { $env:COSMOS_JDK } else { 'C:\Program Files\Eclipse Adoptium' }
$jdk = Get-ChildItem $jdkRoot -Directory -Filter 'jdk-17*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
if (-not $jdk) { throw "Không thấy JDK 17 trong $jdkRoot. Tải Temurin 17 ở https://adoptium.net rồi chạy lại." }
$env:JAVA_HOME = $jdk.FullName
Say "JDK: $($jdk.Name)"

# 3. Android SDK
$sdk = @($env:ANDROID_HOME, "$env:USERPROFILE\Android\Sdk", "$env:LOCALAPPDATA\Android\Sdk") | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $sdk) { throw 'Không thấy Android SDK.' }
$sm = Get-ChildItem (Join-Path $sdk 'cmdline-tools') -Recurse -Filter 'sdkmanager.bat' -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $sm) { throw "Không thấy sdkmanager trong $sdk." }
Say "Android SDK: $sdk"
$list = if ($Dry) { @('  platforms;android-36 | 2 | x', '  platforms;android-37.0 | 1 | x') } else { $ErrorActionPreference = 'Continue'; & $sm.FullName --list 2>$null; $ErrorActionPreference = 'Stop' }
$plat = $list | ForEach-Object { if ($_ -match '^\s*(platforms;android-37(\.0)?)\s') { $Matches[1] } } | Select-Object -First 1
if (-not $plat) { $plat = 'platforms;android-37' }
Say "`nTải thư viện Android còn thiếu (vài GB). Nếu hiện điều khoản của Google, đọc rồi gõ y để đồng ý.`n" Yellow
Run $sm.FullName @($plat, 'platform-tools', 'ndk;28.2.13676358', 'cmake;3.22.1', 'build-tools;36.0.0')

# 4. Python cho bảng việc
$py = $false
$ErrorActionPreference = 'Continue'
foreach ($c in 'python', 'python3', 'py') { if (Need $c) { try { if ((& $c --version 2>&1) -match 'Python 3') { $py = $true; break } } catch {} } }
$ErrorActionPreference = 'Stop'
if (-not $py) { Say 'Chưa có Python, đang cài bằng winget...' Yellow; Run 'winget' @('install', '-e', '--id', 'Python.Python.3.13') }

# 5. GitHub: đăng nhập một lần, sau đó git tự đẩy code
if (Need gh) {
  $in = $Dry; if (-not $Dry) { $ErrorActionPreference = 'Continue'; gh auth status *> $null; $in = ($LASTEXITCODE -eq 0); $ErrorActionPreference = 'Stop' }
  if (-not $in) { Say "`nTrình duyệt sẽ mở để cậu đăng nhập GitHub." Yellow; Run 'gh' @('auth', 'login', '--hostname', 'github.com', '--git-protocol', 'https', '--web') }
  Run 'gh' @('auth', 'setup-git')
}

# 6. Mỗi phiên một thư mục riêng để chạy song song không đụng nhau
New-Item -ItemType Directory -Force $Root | Out-Null
$names = @('cosmos-a', 'cosmos-b', 'cosmos-c')[0..($copies - 1)]
foreach ($n in $names) {
  $d = Join-Path $Root $n
  if (Test-Path (Join-Path $d '.git')) { Say "$n đã có, giữ nguyên" } else { Run 'git' @('clone', $Repo, $d) }
  if ($Dry) { New-Item -ItemType Directory -Force $d | Out-Null }
  $utf8 = New-Object Text.UTF8Encoding $false
  [IO.File]::WriteAllText((Join-Path $d 'local.properties'), "sdk.dir=$($sdk -replace '\\', '/')`n", $utf8)
  $c = Join-Path $d '.claude'; New-Item -ItemType Directory -Force $c | Out-Null
  $f = Join-Path $c 'settings.local.json'
  if (-not (Test-Path $f)) { [IO.File]::WriteAllText($f, (@{ env = @{ JAVA_HOME = $jdk.FullName; ANDROID_HOME = $sdk } } | ConvertTo-Json), $utf8) }
}
if (-not $Dry -and -not (git config --global user.email)) {
  $u = if (Need gh) { gh api user --jq .login } else { 'harieedawwn' }
  git config --global user.name $u; git config --global user.email "$u@users.noreply.github.com"
}

# 7. Điện thoại
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (Test-Path $adb) { $dev = & $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S' }; if ($dev) { Say "`nĐiện thoại: $dev" Green } else { Say "`nChưa thấy điện thoại. Cắm cáp và bật Gỡ lỗi USB trước khi chạy phase đầu." Yellow } }
Say "`nXONG. Mở Claude Code ở $Root\cosmos-a, chọn Opus 5.6 low, rồi gõ: chạy`n" Green
