Add-Type -AssemblyName System.Drawing
$bmp = [Drawing.Bitmap]::new(480,270)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::None
$g.TextRenderingHint = [Drawing.Text.TextRenderingHint]::SingleBitPerPixelGridFit
function color($hex) { [Drawing.ColorTranslator]::FromHtml("#$hex") }
function box($x,$y,$w,$h,$c) {
    $b=[Drawing.SolidBrush]::new((color $c)); $g.FillRectangle($b,$x,$y,$w,$h); $b.Dispose()
}
function poly($points,$c) {
    $p=[Drawing.Point[]]@($points | ForEach-Object { [Drawing.Point]::new($_[0],$_[1]) })
    $b=[Drawing.SolidBrush]::new((color $c)); $g.FillPolygon($b,$p); $b.Dispose()
}
function label($x,$y,$s,$c,$size=7,$bold=$false) {
    $style=if($bold){[Drawing.FontStyle]::Bold}else{[Drawing.FontStyle]::Regular}
    $f=[Drawing.Font]::new('Consolas',$size,$style,[Drawing.GraphicsUnit]::Pixel)
    $b=[Drawing.SolidBrush]::new((color $c)); $g.DrawString($s,$f,$b,[Drawing.PointF]::new($x,$y)); $b.Dispose(); $f.Dispose()
}
function plate($x,$y,$w,$h) {
    box $x $y $w $h '090A0D'; box ($x+1) ($y+1) ($w-2) ($h-2) '414249'
    box ($x+2) ($y+2) ($w-4) ($h-4) '25262B'
    box ($x+2) ($y+2) ($w-4) 1 '62636A'
    box ($x+3) ($y+$h-4) ($w-6) 1 '17181C'
}
function bar($x,$y,$w,$n,$c) {
    box $x $y $w 4 '101116'; box ($x+1) ($y+1) ([int](($w-2)*$n)) 2 $c
}
try {
    # Dim block-built factory corridor behind the inventory.
    box 0 0 480 270 '333337'
    poly @(@(0,0),@(154,53),@(154,172),@(0,270)) '414146'
    poly @(@(480,0),@(326,53),@(326,172),@(480,270)) '37373B'
    poly @(@(0,270),@(154,172),@(326,172),@(480,270)) '49464A'
    for($y=0;$y -lt 270;$y+=16) {
        box 0 $y 68 1 '303035'; box 412 $y 68 1 '29292D'
        for($x=0;$x -lt 65;$x+=24) { box ($x+(($y/16)%2)*12) $y 1 16 '333338' }
        for($x=414;$x -lt 480;$x+=24) { box ($x+(($y/16)%2)*12) $y 1 16 '29292D' }
    }
    for($y=230;$y -lt 270;$y+=12) { box 0 $y 480 1 '39363A' }
    box 0 0 480 270 '17181C'
    # Screen overlay and steel frame.
    plate 66 20 348 230
    box 71 25 338 1 'A93632'
    label 80 29 'ИНВЕНТАРЬ' 'ECEEF2' 11 $true
    label 370 31 '[ E ]' 'A0A8B6' 7
    box 78 46 324 1 '46474E'
    plate 80 53 130 133
    box 85 58 120 123 '18191E'
    # Subtle grid behind the player.
    for($x=89;$x -lt 205;$x+=12){ box $x 59 1 121 '202127' }
    for($y=62;$y -lt 180;$y+=12){ box 86 $y 118 1 '202127' }
    box 109 173 70 3 '111216'
    # Block character, front and right faces.
    poly @(@(126,72),@(132,67),@(153,67),@(147,72)) 'BA8D68'
    poly @(@(147,72),@(153,67),@(153,92),@(147,97)) '805438'
    box 126 72 22 25 'D2A17A'; box 126 72 22 7 '473226'
    box 126 77 3 6 '593C2A'; box 145 77 3 6 '593C2A'
    box 130 83 4 3 'E7E1D2'; box 132 83 2 3 '35436B'
    box 140 83 4 3 'E7E1D2'; box 140 83 2 3 '35436B'
    box 135 89 4 2 '976747'; box 133 93 8 2 '674331'
    poly @(@(145,99),@(151,95),@(151,132),@(145,137)) '22565C'
    box 127 99 19 38 '26818A'; box 130 100 13 3 '329BA4'
    box 132 104 3 12 '2B9199'; box 128 133 17 4 '20545D'
    poly @(@(115,100),@(126,100),@(126,122),@(115,122)) '267C83'
    poly @(@(115,100),@(121,96),@(132,96),@(126,100)) '379DA4'
    box 115 122 11 13 'C39774'
    poly @(@(147,100),@(157,96),@(166,100),@(156,104)) '379DA4'
    box 147 101 10 21 '267C83'; box 147 122 10 13 'C39774'
    poly @(@(127,137),@(136,137),@(136,167),@(127,167)) '394B83'
    poly @(@(137,137),@(146,137),@(146,167),@(137,167)) '435891'
    poly @(@(146,137),@(152,133),@(152,162),@(146,167)) '29365F'
    box 126 166 10 7 '303139'; box 137 166 11 7 '303139'
    label 91 62 'ПЕРСОНАЖ' '8A93A3' 6
    label 222 55 'PLAYER_01' 'ECEEF2' 11 $true
    label 222 69 'Выживший' '4ADE80' 7
    box 221 82 179 1 '46474E'
    label 222 88 'Баланс' '9BA3B2'; label 343 88 '1 250' 'F5B83D' 9 $true
    label 222 104 'Здоровье' '9BA3B2'; label 350 104 '6 / 6' 'ECEEF2'
    bar 222 115 174 1 'EF4444'
    label 222 122 'Выносливость' '9BA3B2'; label 344 122 '85 / 100' 'ECEEF2'
    bar 222 133 174 0.85 '2DD4BF'
    label 222 140 'Переносимый вес' '9BA3B2'; label 358 140 '4 / 20' 'ECEEF2'
    bar 222 151 174 0.2 '60A5FA'
    label 222 160 'Роль' '9BA3B2'; label 341 160 'Выживший' 'ECEEF2'
    box 79 191 322 1 '46474E'
    label 82 195 'ХОТБАР' 'A0A8B6' 7 $true
    for($i=0;$i -lt 9;$i++){
        $x=108+$i*29
        box $x 207 27 27 '0A0B0D'
        box ($x+1) 208 25 25 $(if($i -eq 0){'F5B83D'}else{'45464D'})
        box ($x+2) 209 23 23 '18181C'
        label ($x+3) 209 ([string]($i+1)) '8A93A3' 6
    }
    # Example item icons.
    poly @(@(118,226),@(129,214),@(131,215),@(120,228)) 'B9BBC1'
    box 148 218 9 10 'D6D8DE'; box 150 220 5 6 'B02C2C'; box 151 221 3 4 'ECEEF2'
    label 81 238 'E / ESC  Закрыть' '8A93A3' 6
    label 295 238 '9 слотов' '8A93A3' 6
    $out=[Drawing.Bitmap]::new(960,540)
    $og=[Drawing.Graphics]::FromImage($out)
    $og.InterpolationMode=[Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $og.PixelOffsetMode=[Drawing.Drawing2D.PixelOffsetMode]::Half
    $og.DrawImage($bmp,0,0,960,540); $og.Dispose()
    $out.Save((Join-Path (Get-Location) 'artifacts/inventory-preview.png'),[Drawing.Imaging.ImageFormat]::Png); $out.Dispose()
} finally { $g.Dispose(); $bmp.Dispose() }
