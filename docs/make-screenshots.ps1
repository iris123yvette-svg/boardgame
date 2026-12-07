# 生成运行截图（Edge 无头浏览器 + 已登录会话）
# 用法：powershell -ExecutionPolicy Bypass -File .\docs\make-screenshots.ps1
# 前提：合并工程已在 http://127.0.0.1:8086 运行，数据库已导入 data.sql

param(
    [string]$Base = "http://127.0.0.1:8086",
    [string]$OutDir = "$PSScriptRoot\screenshots",
    [string]$Edge = "C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
)

Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$tmp = Join-Path $env:TEMP ("shot-" + [guid]::NewGuid().ToString('N').Substring(0, 6))
New-Item -ItemType Directory -Force -Path $tmp | Out-Null

# 登录并拿到带 Session Cookie 的会话
function New-Session([string]$user, [string]$tab) {
    $s = $null
    $r = Invoke-WebRequest "$Base/login" -SessionVariable s -UseBasicParsing
    $tok = [regex]::Match($r.Content, 'name="_token" value="([0-9a-f]+)"').Groups[1].Value
    try {
        Invoke-WebRequest "$Base/login" -Method Post -WebSession $s -MaximumRedirection 0 -UseBasicParsing `
            -Body @{ username = $user; password = '123456'; tab = $tab; _token = $tok } | Out-Null
    } catch { }
    return $s
}

# 裁掉底部整片同色空白
function Trim-Bottom([string]$path) {
    $bm = [System.Drawing.Bitmap]::FromFile($path)
    $base = $bm.GetPixel([Math]::Min(420, $bm.Width - 1), $bm.Height - 1)
    $cut = 0
    for ($y = $bm.Height - 1; $y -ge 0; $y--) {
        $diff = $false
        # 只采样侧栏右侧区域，避免白色侧栏把整行判成“非同色”而裁不掉空白
        for ($x = 420; $x -lt $bm.Width; $x += 17) {
            $c = $bm.GetPixel($x, $y)
            if ([Math]::Abs($c.R - $base.R) + [Math]::Abs($c.G - $base.G) + [Math]::Abs($c.B - $base.B) -gt 10) { $diff = $true; break }
        }
        if ($diff) { break }
        $cut = $bm.Height - $y
    }
    $h = [Math]::Max(400, $bm.Height - $cut + 20)
    if ($h -ge $bm.Height) { $bm.Dispose(); return }
    $out = New-Object System.Drawing.Bitmap $bm.Width, $h
    $g = [System.Drawing.Graphics]::FromImage($out)
    $g.DrawImage($bm, 0, 0, (New-Object System.Drawing.Rectangle 0, 0, $bm.Width, $h), 'Pixel')
    $g.Dispose(); $bm.Dispose()
    Remove-Item $path -Force
    $out.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $out.Dispose()
}

# 取页面 -> 绝对化静态资源地址 -> 注入脚本 -> 截图
function Shot([string]$name, $session, [string]$path, [int]$height = 1600, [string]$inject = "") {
    $html = (Invoke-WebRequest "$Base$path" -WebSession $session -UseBasicParsing).Content
    $html = $html.Replace('href="/', "href=`"$Base/").Replace('src="/', "src=`"$Base/").Replace("url('/", "url('$Base/").Replace('url(/', "url($Base/")
    if ($inject -ne "") { $html = $html.Replace('</body>', "<script>$inject</script></body>") }
    $file = Join-Path $tmp "$name.html"
    [System.IO.File]::WriteAllText($file, $html, [System.Text.Encoding]::UTF8)
    $png = Join-Path $OutDir "$name.png"
    $win = "--window-size=1440,$height"
    & $Edge --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 `
        $win "--screenshot=$png" "file:///$($file -replace '\\','/')" 2>$null | Out-Null
    Start-Sleep -Milliseconds 700
    if (Test-Path $png) { Trim-Bottom $png; "  [ok] $name" } else { "  [失败] $name" }
}

$admin = New-Session 'admin' 'staff'
$recep = New-Session 'reception01' 'staff'
$member = New-Session 'member01' 'user'

"生成截图 -> $OutDir"
Shot '01-login' $admin '/login' 1000
Shot '02-portal' $admin '/portal' 1700
Shot '03-portal-rooms' $admin '/portal/rooms' 1700
Shot '04-room-detail' $admin '/portal/rooms/1' 1300
Shot '05-portal-mine' $member '/portal/mine' 1500
Shot '06-admin-index' $admin '/index' 2200
Shot '07-frontdesk' $recep '/frontdesk' 2000
Shot '08-room-list' $admin '/room/list' 1500
Shot '09-booking-list' $admin '/booking/list' 1600
Shot '10-payment-list' $admin '/payment/list' 1250
Shot '11-member-list' $admin '/member/list' 1250
Shot '12-reports' $admin '/reports/stats' 1700

# 修改表单回显：打开“修改房间”模态框并去掉动画
$openRoom = "document.querySelector('button[onclick=""editRoom(this)""]').click();"
$noAnim = "var s=document.createElement('style');s.textContent='.modal-box{animation:none!important}';document.head.appendChild(s);"
Shot '13-room-form' $admin '/room/list' 780 ($openRoom + $noAnim)

# 自定义二次确认弹窗（替代浏览器原生 confirm）
$confirm = "askConfirm('确定删除该房间吗？删除后不可恢复。', function(){}, '操作确认');"
Shot '14-confirm' $admin '/room/list' 780 ($confirm + $noAnim)

# 英文界面
Shot '15-en-index' $admin '/index?lang=en_US' 1950
Shot '16-en-room-list' $admin '/room/list?lang=en_US' 1500

Remove-Item $tmp -Recurse -Force
"完成，共 $((Get-ChildItem $OutDir -Filter *.png).Count) 张"