# Checks real framebuffer captures from gradlew.bat runClient -Psmoke.
param([string]$Screenshots = '../../work/client-smoke/screenshots')
Add-Type -AssemblyName System.Drawing
foreach ($percent in @(100,90,80,70,60)) {
    $bitmap = [Drawing.Bitmap]::FromFile((Join-Path $Screenshots "hud-scale-$percent.png"))
    try {
        # Smoke uses 1280x720 at GUI scale 3, logical anchor (20,20), panel 164x83.
        $background = $bitmap.GetPixel(0,0).ToArgb()
        $xs = @(0..($bitmap.Width-1) | Where-Object { $bitmap.GetPixel($_,61).ToArgb() -ne $background })
        $ys = @(0..($bitmap.Height-1) | Where-Object { $bitmap.GetPixel(61,$_).ToArgb() -ne $background })
        $expectedWidth = 164 * 3 * $percent / 100
        $expectedHeight = 83 * 3 * $percent / 100
        if ($xs[0] -ne 60 -or $ys[0] -ne 60) { throw "Anchor shifted at $percent percent" }
        if ([Math]::Abs($xs.Count - $expectedWidth) -gt 1 -or [Math]::Abs($ys.Count - $expectedHeight) -gt 1) { throw "Nonuniform size at $percent percent" }
        "$percent percent: anchor=(60,60), framebuffer=$($xs.Count)x$($ys.Count), expected=${expectedWidth}x${expectedHeight} (one-pixel raster tolerance)"
    } finally { $bitmap.Dispose() }
}
