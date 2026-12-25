param(
    [Parameter(Mandatory=$true)][string]$SummonFile,
    [Parameter(Mandatory=$true)][string]$SkinDirectory
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = (Get-Location).Path
$source = Get-Content -Raw -LiteralPath $SummonFile
$blocks = [regex]::Matches($source, 'block_state:\{Name:"([^"]+)"(?:,Properties:\{([^}]+)\})?\},transformation:\[([^\]]+)\]')
$heads = [regex]::Matches($source, 'id:"minecraft:item_display",item:.*?value:"([A-Za-z0-9+/=]+)".*?transformation:\[([^\]]+)\]')
if ($blocks.Count -ne [regex]::Matches($source, 'id:"minecraft:block_display"').Count) { throw 'Unmatched block display.' }
if ($heads.Count -ne [regex]::Matches($source, 'id:"minecraft:item_display"').Count) { throw 'Unmatched item display.' }
function Read-Matrix($raw) {
    $values = @($raw.Split(',') | ForEach-Object {
        [double]::Parse(($_ -replace 'f$',''), [Globalization.CultureInfo]::InvariantCulture)
    })
    if ($values.Count -ne 16) { throw 'Expected a 4x4 matrix.' }
    return ,$values
}
$blockParts = @($blocks | ForEach-Object {
    $state = @{ Name = $_.Groups[1].Value }
    if ($_.Groups[2].Success) {
        $props = @{}
        foreach ($p in [regex]::Matches($_.Groups[2].Value, '([a-z0-9_]+):"([^"]+)"')) {
            $props[$p.Groups[1].Value] = $p.Groups[2].Value
        }
        $state.Properties = $props
    }
    @{ state = $state; matrix = (Read-Matrix $_.Groups[3].Value) }
})
$hashes = @{}
$headParts = @($heads | ForEach-Object {
    $profile = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($_.Groups[1].Value)) | ConvertFrom-Json
    if ($profile.textures.SKIN.url -notmatch '^https?://textures\.minecraft\.net/texture/([a-f0-9]{60,64})$') {
        throw 'Unexpected texture URL.'
    }
    $hash = $Matches[1]
    $hashes[$hash] = $true
    @{ hash = $hash; matrix = (Read-Matrix $_.Groups[2].Value) }
})
$ordered = @($hashes.Keys | Sort-Object)
if ($ordered.Count -gt 32) { throw 'Too many skins for the atlas.' }
$indices = @{}
for ($i=0; $i -lt $ordered.Count; $i++) { $indices[$ordered[$i]] = $i }
$result = @{ blocks = $blockParts; heads = @($headParts | ForEach-Object {
    @{ texture = $indices[$_.hash]; matrix = $_.matrix }
}) }
[IO.File]::WriteAllText((Join-Path $root 'src/main/resources/assets/maniac/composite_model_2.json'),
    (ConvertTo-Json -InputObject $result -Depth 10 -Compress), [Text.UTF8Encoding]::new($false))
$atlas = [Drawing.Bitmap]::new(512,256,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$graphics = [Drawing.Graphics]::FromImage($atlas)
try {
    $graphics.CompositingMode = [Drawing.Drawing2D.CompositingMode]::SourceCopy
    for ($i=0; $i -lt $ordered.Count; $i++) {
        $skin = [Drawing.Image]::FromFile((Join-Path $SkinDirectory ($ordered[$i]+'.png')))
        try {
            if ($skin.Width -ne 64 -or $skin.Height -notin @(32,64)) { throw 'Expected a 64x32 or 64x64 skin.' }
            $graphics.DrawImageUnscaled($skin, ($i % 8)*64, [int][Math]::Floor($i/8)*64)
        } finally { $skin.Dispose() }
    }
} finally { $graphics.Dispose() }
try {
    $atlas.Save((Join-Path $root 'src/main/resources/assets/maniac/textures/block/composite_model_2.png'), [Drawing.Imaging.ImageFormat]::Png)
} finally { $atlas.Dispose() }
Write-Output "Imported $($blocks.Count) blocks, $($heads.Count) heads, $($ordered.Count) skins."
