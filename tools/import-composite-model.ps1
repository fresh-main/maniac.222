param(
    [Parameter(Mandatory=$true)][string]$LootTable,
    [Parameter(Mandatory=$true)][string]$SkinDirectory
)
# Imports the provided display transformations and the corresponding 64x64 skin PNGs.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = (Get-Location).Path
$source = Get-Content -Raw -LiteralPath $LootTable | ConvertFrom-Json
$passengers = $source.pools[0].entries[0].functions |
    Where-Object { $_.function -eq 'minecraft:set_components' } |
    ForEach-Object { $_.components.'minecraft:entity_data'.Passengers }
$parts = @()
$hashes = @{}
foreach ($part in $passengers) {
    if ($part.id -ne 'minecraft:item_display' -or $part.item.id -ne 'minecraft:player_head') {
        throw 'Only player-head item displays are supported by this importer.'
    }
    $encoded = $part.item.components.'minecraft:profile'.properties[0].value
    $profile = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($encoded)) | ConvertFrom-Json
    if ($profile.textures.SKIN.url -notmatch '^https?://textures\.minecraft\.net/texture/([a-f0-9]{60,64})$') {
        throw 'Unexpected skin URL.'
    }
    $hash = $Matches[1]
    if ($part.transformation.Count -ne 16) { throw 'Expected a 4x4 transformation.' }
    $hashes[$hash] = $true
    $parts += @{ hash = $hash; matrix = @($part.transformation) }
}
$ordered = @($hashes.Keys | Sort-Object)
if ($ordered.Count -gt 32) { throw 'The atlas supports at most 32 skins.' }
$indices = @{}
for ($i=0; $i -lt $ordered.Count; $i++) { $indices[$ordered[$i]] = $i }
$result = @{ parts = @($parts | ForEach-Object { @{ texture = $indices[$_.hash]; matrix = $_.matrix } }) }
$utf8 = [Text.UTF8Encoding]::new($false)
[IO.File]::WriteAllText((Join-Path $root 'src/main/resources/assets/maniac/composite_model.json'),
    (ConvertTo-Json -InputObject $result -Depth 8 -Compress), $utf8)
$atlas = [Drawing.Bitmap]::new(512,256,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$graphics = [Drawing.Graphics]::FromImage($atlas)
try {
    $graphics.CompositingMode = [Drawing.Drawing2D.CompositingMode]::SourceCopy
    for ($i=0; $i -lt $ordered.Count; $i++) {
        $skin = [Drawing.Image]::FromFile((Join-Path $SkinDirectory ($ordered[$i]+'.png')))
        try {
            if ($skin.Width -ne 64 -or $skin.Height -ne 64) { throw 'Expected 64x64 skin.' }
            $graphics.DrawImageUnscaled($skin, ($i % 8)*64, [int][Math]::Floor($i/8)*64)
        } finally { $skin.Dispose() }
    }
} finally { $graphics.Dispose() }
try {
    $atlas.Save((Join-Path $root 'src/main/resources/assets/maniac/textures/block/composite_model.png'), [Drawing.Imaging.ImageFormat]::Png)
} finally { $atlas.Dispose() }
Write-Output "Imported $($parts.Count) parts and $($ordered.Count) skins."
