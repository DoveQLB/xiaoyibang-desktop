Option Explicit
Dim shell, fso, root, entry, installCommand, launchCommand
Set shell = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")
entry = WScript.ScriptFullName
root = fso.GetParentFolderName(entry)

' Register or refresh the per-user logon shortcut, then start the private
' MySQL 8 instance and the Java desktop application together.
installCommand = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File """ & root & "\launcher\AutoStart.ps1"" -Action Install"
On Error Resume Next
shell.Run installCommand, 0, True
On Error GoTo 0

launchCommand = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File """ & root & "\launcher\XiaoYiBang.ps1"""
shell.Run launchCommand, 0, False
