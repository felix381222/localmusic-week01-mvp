param([string]$Adb='adb',[string]$Serial,[string]$Apk)
$ErrorActionPreference='Stop'
if(-not $Apk){$Apk=Join-Path $PSScriptRoot '..\app\build\outputs\apk\release\app-release.apk'}
$deviceArgs=@()
if($Serial){$deviceArgs=@('-s',$Serial)}
& $Adb @deviceArgs install -r $Apk
if($LASTEXITCODE -ne 0){throw 'APK安装失败'}
$driverUser=(& $Adb @deviceArgs shell am get-current-user).Trim()
& $Adb @deviceArgs shell am start --user $driverUser -n com.example.automediaplayer/.ui.MainActivity
Write-Output "已为当前用户 $driverUser 打开播放器，请在界面授予音乐访问权限。"
