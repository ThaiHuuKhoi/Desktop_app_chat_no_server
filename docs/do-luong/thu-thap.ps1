# thu-thap.ps1
#
# Chay MOT LAN o CUOI moi buoi do, tren CA HAI may, khi VAN CON o mang luc do.
# Script tu thu thap moi thong tin ma log cua app khong co, roi nen tat ca
# thanh mot file zip tren Desktop. Gui dung file zip do, khong can ghi phieu.
#
# Cach dung:
#   powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten huy -TH TH1
#
# -Ten : "huy" hoac "khoi"
# -TH  : ma truong hop vua do: TH1 (cung wifi) / TH2 (khac mang) / TH3 (4G)
#
# Luu y: phai chay TRUOC khi doi mang (vi script do RTT bang ping).

param(
    [Parameter(Mandatory = $true)]
    [string]$Ten,

    [Parameter(Mandatory = $true)]
    [string]$TH
)

$ErrorActionPreference = "Continue"
$logDir = Join-Path $env:USERPROFILE ".chat-p2p-java\logs"
$lines = New-Object System.Collections.ArrayList

function Add-Line {
    param([string]$Text)
    [void]$lines.Add($Text)
    Write-Host $Text
}

Add-Line "=============================================="
Add-Line " THONG TIN MOI TRUONG DO - tu dong thu thap"
Add-Line "=============================================="
Add-Line ("Ten dat cho may nay : " + $Ten)
Add-Line ("Truong hop vua do   : " + $TH)
Add-Line ("Hostname            : " + $env:COMPUTERNAME)
Add-Line ("Thoi diem chay      : " + (Get-Date -Format "yyyy-MM-dd HH:mm:ss K"))
Add-Line ("Mui gio he thong    : " + (Get-TimeZone).Id)
Add-Line ""

# ---------- 1. Phien ban code ----------
Add-Line "--- PHIEN BAN CODE ---"
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Add-Line ("Thu muc repo : " + $repo)
try {
    $commit = & git -C $repo rev-parse --short HEAD
    if ($LASTEXITCODE -eq 0) {
        Add-Line ("Commit       : " + $commit)
        $branch = & git -C $repo rev-parse --abbrev-ref HEAD
        Add-Line ("Branch       : " + $branch)
        $dirty = & git -C $repo status --porcelain
        if ([string]::IsNullOrWhiteSpace($dirty)) {
            Add-Line "Thay doi chua commit: KHONG"
        } else {
            Add-Line ("Thay doi chua commit: CO (" + (($dirty -split "`n").Count) + " file)")
        }
    } else {
        Add-Line "Commit       : khong doc duoc (khong phai git repo?)"
    }
} catch {
    Add-Line ("Commit       : loi khi goi git - " + $_.Exception.Message)
}
Add-Line ""

# ---------- 2. Mang ----------
Add-Line "--- CARD MANG DANG HOAT DONG ---"
$upAdapters = Get-NetAdapter | Where-Object { $_.Status -eq 'Up' }
foreach ($a in $upAdapters) {
    Add-Line ("  " + $a.Name + " | " + $a.InterfaceDescription + " | " + $a.LinkSpeed)
}
Add-Line ""

Add-Line "--- DIA CHI IP NOI BO ---"
Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
    ForEach-Object { Add-Line ("  IPv4 " + $_.IPAddress + "/" + $_.PrefixLength + "  (" + $_.InterfaceAlias + ")") }
Get-NetIPAddress -AddressFamily IPv6 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike 'fe80*' -and $_.IPAddress -ne '::1' -and $_.PrefixOrigin -ne 'WellKnown' } |
    ForEach-Object { Add-Line ("  IPv6 " + $_.IPAddress + "  (" + $_.InterfaceAlias + ")") }
Add-Line ""

Add-Line "--- WIFI / SSID ---"
$wlan = netsh wlan show interfaces
if ($wlan) { $wlan | ForEach-Object { if ($_.Trim()) { Add-Line ("  " + $_.Trim()) } } }
else { Add-Line "  khong co card wifi dang hoat dong (co the dang dung day hoac USB tethering)" }
Add-Line ""

Add-Line "--- TAI MANG NEN (do trong 5 giay, luc nay app nen dang NGHI) ---"
$ad = $upAdapters | Select-Object -First 1
if ($ad) {
    $s1 = Get-NetAdapterStatistics -Name $ad.Name
    Start-Sleep -Seconds 5
    $s2 = Get-NetAdapterStatistics -Name $ad.Name
    $down = [math]::Round(($s2.ReceivedBytes - $s1.ReceivedBytes) / 5 / 1024, 1)
    $up = [math]::Round(($s2.SentBytes - $s1.SentBytes) / 5 / 1024, 1)
    Add-Line ("  Card    : " + $ad.Name)
    Add-Line ("  Tai xuong: " + $down + " KB/s")
    Add-Line ("  Tai len  : " + $up + " KB/s")
    if ($down -gt 50 -or $up -gt 50) {
        Add-Line "  >>> CANH BAO: co luu luong nen dang ke. Co the dang co app khac chiem mang."
    } else {
        Add-Line "  (muc nay thap => khong co app nao chiem mang dang ke)"
    }
} else {
    Add-Line "  khong tim thay card mang dang hoat dong"
}
Add-Line ""

# ---------- 3. Lech dong ho so voi gio chuan ----------
Add-Line "--- LECH DONG HO SO VOI NTP (chi de tham khao) ---"
try {
    $w32 = w32tm /stripchart /computer:time.windows.com /samples:2 /dataonly
    $w32 | ForEach-Object { if ($_.Trim()) { Add-Line ("  " + $_.Trim()) } }
} catch {
    Add-Line "  khong do duoc (bi chan hoac khong co mang)"
}
Add-Line ""

# ---------- 4. Doc log de tim dia chi peer va server TURN ----------
Add-Line "--- MUC TIEU PING (lay tu log cua app) ---"
$targets = New-Object System.Collections.ArrayList
$newest = $null
if (Test-Path $logDir) {
    $newest = Get-ChildItem (Join-Path $logDir "*.log") -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
}
if ($newest) {
    Add-Line ("  Doc log: " + $newest.Name)

    # IP cua may ben kia: nam trong cac dong "ICE remote candidate added"
    $remote = Select-String -Path $newest.FullName -Pattern 'ICE remote candidate added' -ErrorAction SilentlyContinue
    foreach ($m in $remote) {
        foreach ($ip in [regex]::Matches($m.Line, '\b(?:\d{1,3}\.){3}\d{1,3}\b')) {
            $v = $ip.Value
            if ($v -notlike '0.*' -and $v -notlike '127.*' -and -not $targets.Contains($v)) {
                [void]$targets.Add($v)
            }
        }
    }

    # Server TURN
    $turn = Select-String -Path $newest.FullName -Pattern 'tai khoan tam thoi tu server|ICE register STUN server' -ErrorAction SilentlyContinue
    foreach ($m in $turn) {
        foreach ($ip in [regex]::Matches($m.Line, '\b(?:\d{1,3}\.){3}\d{1,3}\b')) {
            $v = $ip.Value
            if (-not $targets.Contains($v)) { [void]$targets.Add($v) }
        }
    }

    if ($targets.Count -eq 0) {
        Add-Line "  Khong tim thay dia chi nao trong log. Co the chua co lan ket noi nao."
    } else {
        foreach ($t in $targets) { Add-Line ("  -> " + $t) }
    }
} else {
    Add-Line "  Khong tim thay file log nao trong $logDir"
}
Add-Line ""

# ---------- 5. Ping ----------
$count = 0
foreach ($t in $targets) {
    if ($count -ge 6) { break }
    $count = $count + 1
    Add-Line ("--- PING " + $t + " (10 goi) ---")
    $r = ping $t -n 10
    $r | ForEach-Object { if ($_.Trim()) { Add-Line ("  " + $_.Trim()) } }
    Add-Line ""
}

# ---------- 6. Kiem tra co bat che do lo bi mat ----------
Add-Line "--- KIEM TRA AN TOAN LOG ---"
$leak = $false
if ($env:CHAT_P2P_LOG_SECRETS -eq "true") { $leak = $true }
if ($env:JAVA_TOOL_OPTIONS -and $env:JAVA_TOOL_OPTIONS -match 'chat\.logSecrets') { $leak = $true }
if ($newest) {
    $banner = Select-String -Path $newest.FullName -Pattern 'logSecrets|CANH BAO.*bi mat' -ErrorAction SilentlyContinue
    if ($banner) { $leak = $true }
}
if ($leak) {
    Add-Line "  >>> NGUY HIEM: che do ghi bi mat DANG BAT. Log co the chua noi dung tin nhan,"
    Add-Line "  >>> mat khau, token. KHONG gui file zip nay. Tat che do do roi do lai."
} else {
    Add-Line "  OK: che do ghi bi mat dang TAT. Log chi chua so ky tu, khong chua noi dung."
}
Add-Line ("JAVA_TOOL_OPTIONS hien tai: " + $env:JAVA_TOOL_OPTIONS)
Add-Line ""

# ---------- 7. Liet ke cac lan do tim thay trong log ----------
Add-Line "--- CAC LAN DO TIM THAY TRONG LOG ---"
if ($newest) {
    $phien = Select-String -Path (Join-Path $logDir "*.log") -Pattern 'Tao phien: toi=' -ErrorAction SilentlyContinue
    if ($phien) {
        Add-Line ("  Tong so lan vao phong: " + $phien.Count)
        foreach ($p in $phien) { Add-Line ("  " + $p.Line.Trim()) }
    } else {
        Add-Line "  >>> CANH BAO: khong thay dong 'Tao phien' nao. Log nay chua co lan do nao!"
    }
    $kichCo = [math]::Round(((Get-ChildItem (Join-Path $logDir "*.log") | Measure-Object Length -Sum).Sum / 1MB), 1)
    Add-Line ("  Tong kich co log: " + $kichCo + " MB (toi da luu duoc 25 MB truoc khi bi ghi de)")
    if ($kichCo -gt 18) {
        Add-Line "  >>> CANH BAO: log gan day. Lan sau nen chay script sau MOI lan do, dung doi het 3 lan."
    }
}
Add-Line ""

# ---------- 8. Ghi file va nen ----------
if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Force $logDir | Out-Null }
$infoPath = Join-Path $logDir ("moi-truong-" + $Ten + "-" + $TH + ".txt")
$lines | Out-File -FilePath $infoPath -Encoding utf8

$desktop = [Environment]::GetFolderPath('Desktop')
$zip = Join-Path $desktop ("log-" + $TH + "-" + $Ten + "-" + (Get-Date -f 'yyyyMMdd-HHmm') + ".zip")
Compress-Archive -Path (Join-Path $logDir "*") -DestinationPath $zip -Force

Write-Host ""
Write-Host "=============================================="
Write-Host " XONG. Gui file nay cho Huy:"
Write-Host " $zip"
Write-Host "=============================================="
