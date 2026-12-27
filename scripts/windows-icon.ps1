# Puts an icon on the desktop that gets the newest version of the plugin and starts a test RuneLite with it.
# Run it once from the downloaded folder. To undo it, delete the icon.
$ErrorActionPreference = "Stop"
$plugin = Split-Path $PSScriptRoot
$folder = Split-Path $plugin
$start = Join-Path $folder "play.cmd"
Copy-Item (Join-Path $PSScriptRoot "play-windows.cmd") $start -Force

# An .ico is a short header with the picture behind it.
$png = [IO.File]::ReadAllBytes((Join-Path $plugin "icon.png"))
$icon = Join-Path $folder "nasp.ico"
$out = New-Object IO.BinaryWriter ([IO.File]::Create($icon))
$out.Write([UInt16]0); $out.Write([UInt16]1); $out.Write([UInt16]1)
$out.Write([byte]48); $out.Write([byte]48); $out.Write([UInt16]0)
$out.Write([UInt16]1); $out.Write([UInt16]32); $out.Write([UInt32]$png.Length); $out.Write([UInt32]22)
$out.Write($png)
$out.Close()

$link = Join-Path ([Environment]::GetFolderPath("Desktop")) "Skilling Plugin Test.lnk"
$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut($link)
$shortcut.TargetPath = $start
$shortcut.WorkingDirectory = $folder
$shortcut.IconLocation = "$icon,0"
$shortcut.Description = "RuneLite with the newest Not Another Skilling Plugin"
$shortcut.Save()
Write-Host "Done. Double-click 'Skilling Plugin Test' on your desktop to play."
