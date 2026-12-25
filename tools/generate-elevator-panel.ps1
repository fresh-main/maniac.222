# Regenerates the elevator panel models and textures. Run from the repository root.
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$models = Join-Path (Get-Location) 'src/main/resources/assets/minecraft/models/item'
$textures = Join-Path (Get-Location) 'src/main/resources/assets/minecraft/textures/item'
$utf8 = [System.Text.UTF8Encoding]::new($false)
function Save-Model($name, $model) {
    [System.IO.File]::WriteAllText((Join-Path $models "$name.json"), (ConvertTo-Json -InputObject $model -Depth 20), $utf8)
}
function Faces($uv) {
    $faces = @{}
    foreach ($side in @('north','south','east','west','up','down')) {
        $faces[$side] = @{ texture = '#0'; uv = $uv }
    }
    return $faces
}
function Color($hex) { return [System.Drawing.ColorTranslator]::FromHtml($hex) }
function Brush($hex) { return [System.Drawing.SolidBrush]::new((Color $hex)) }
function Round-Rect($graphics, $brush, [float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    try {
        $d = 2 * $r
        $path.AddArc($x, $y, $d, $d, 180, 90)
        $path.AddArc(($x+$w-$d), $y, $d, $d, 270, 90)
        $path.AddArc(($x+$w-$d), ($y+$h-$d), $d, $d, 0, 90)
        $path.AddArc($x, ($y+$h-$d), $d, $d, 90, 90)
        $path.CloseFigure()
        $graphics.FillPath($brush, $path)
    } finally { $path.Dispose() }
}
function Fill-Round($graphics, $hex, $x, $y, $w, $h, $r) {
    $brush = Brush $hex
    try { Round-Rect $graphics $brush $x $y $w $h $r } finally { $brush.Dispose() }
}
function New-Canvas($width, $height) {
    return [System.Drawing.Bitmap]::new($width, $height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
}
function Graphics($bitmap) {
    $g = [System.Drawing.Graphics]::FromImage($bitmap)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
    return $g
}
$bitmap = New-Canvas 256 256
$g = Graphics $bitmap
try {
    $g.Clear((Color '#444859'))
    Fill-Round $g '#777d96' 3 3 250 250 7
    $gradient = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
        [System.Drawing.Rectangle]::new(8,8,240,240), (Color '#e0e2f2'), (Color '#a1a7be'),
        [System.Drawing.Drawing2D.LinearGradientMode]::Vertical)
    try { Round-Rect $g $gradient 8 8 240 240 5 } finally { $gradient.Dispose() }
    Fill-Round $g '#f0f1fc' 13 10 227 3 1
    Fill-Round $g '#858ba4' 22 17 212 66 5
    Fill-Round $g '#33394d' 25 20 206 60 4
    $screen = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
        [System.Drawing.Rectangle]::new(29,24,198,52), (Color '#29384a'), (Color '#111b2b'),
        [System.Drawing.Drawing2D.LinearGradientMode]::ForwardDiagonal)
    try { Round-Rect $g $screen 29 24 198 52 3 } finally { $screen.Dispose() }
    Fill-Round $g '#647286' 33 26 186 2 1
    foreach ($xy in @(@(16,16),@(240,16),@(16,240),@(240,240))) {
        $b = Brush '#737990'
        try { $g.FillEllipse($b, ($xy[0]-3), ($xy[1]-3), 6, 6) } finally { $b.Dispose() }
    }
} finally { $g.Dispose() }
try { $bitmap.Save((Join-Path $textures 'elevator_panel.png'), [System.Drawing.Imaging.ImageFormat]::Png) }
finally { $bitmap.Dispose() }

$edge = Faces @(0,0,1,1)
$front = Faces @(0,0,16,16)
$panel = @{
    textures = @{ '0' = 'item/elevator_panel'; particle = 'item/elevator_panel' }
    elements = @(
        @{ from = @(0,0,6); to = @(16,16,9); faces = @{
            south = @{ texture = '#0'; uv = @(0,0,16,16) }
            north = @{ texture = '#0'; uv = @(0,0,1,1) }
            east = @{ texture = '#0'; uv = @(0,0,1,1) }
            west = @{ texture = '#0'; uv = @(0,0,1,1) }
            up = @{ texture = '#0'; uv = @(0,0,1,1) }
            down = @{ texture = '#0'; uv = @(0,0,1,1) }
        } }
    )
}
Save-Model 'elevator_panel' $panel

# Five key faces in a shared atlas. The sixth cell is intentionally empty.
$bitmap = New-Canvas 256 384
$g = Graphics $bitmap
$font = [System.Drawing.Font]::new('Arial', 54, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$format = [System.Drawing.StringFormat]::new()
$format.Alignment = [System.Drawing.StringAlignment]::Center
$format.LineAlignment = [System.Drawing.StringAlignment]::Center
try {
    $g.Clear([System.Drawing.Color]::Transparent)
    $symbols = @('0','1','2','?','4')
    for ($i=0; $i -lt 5; $i++) {
        $x = ($i % 2) * 128
        $y = [int][Math]::Floor($i / 2) * 128
        Fill-Round $g '#626980' ($x+3) ($y+3) 122 122 60
        Fill-Round $g '#e2e5f3' ($x+7) ($y+7) 114 114 56
        $b = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
            [System.Drawing.Rectangle]::new(($x+12),($y+12),104,104),
            (Color '#d8dced'), (Color '#9299b2'), [System.Drawing.Drawing2D.LinearGradientMode]::Vertical)
        try { Round-Rect $g $b ($x+12) ($y+12) 104 104 51 } finally { $b.Dispose() }
        $ink = Brush '#30364b'
        try {
            $rect = [System.Drawing.RectangleF]::new([float]$x,[float]$y,128,128)
            $g.DrawString($symbols[$i], $font, $ink, $rect, $format)
        } finally { $ink.Dispose() }
    }
} finally { $format.Dispose(); $font.Dispose(); $g.Dispose() }
try { $bitmap.Save((Join-Path $textures 'elevator_panel_keys.png'), [System.Drawing.Imaging.ImageFormat]::Png) }
finally { $bitmap.Dispose() }

for ($i=0; $i -lt 5; $i++) {
    $u = ($i % 2) * 8
    $v = [int][Math]::Floor($i / 2) * (16.0 / 3)
    $du = 8.0
    $dv = 16.0 / 3
    $elements = @()
    foreach ($strip in @(@(0,2,5),@(2,4,3),@(4,12,0),@(12,14,3),@(14,16,5))) {
        $y0 = $strip[0]; $y1 = $strip[1]; $x0 = $strip[2]; $x1 = 16 - $x0
        $sideUv = @(($u+$du*0.49),($v+$dv*0.035),($u+$du*0.51),($v+$dv*0.045))
        $faces = Faces $sideUv
        $faces['south'] = @{ texture = '#0'; uv = @(
            ($u+$du*$x0/16), ($v+$dv*(16-$y1)/16),
            ($u+$du*$x1/16), ($v+$dv*(16-$y0)/16)) }
        $elements += @{ from = @($x0,$y0,6); to = @($x1,$y1,10); faces = $faces }
    }
    $model = @{
        textures = @{ '0' = 'item/elevator_panel_keys'; particle = 'item/elevator_panel_keys' }
        elements = $elements
    }
    Save-Model "elevator_panel_key_$i" $model
}
