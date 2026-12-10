. "$PSScriptRoot/common.ps1"
. "$PSScriptRoot/runtime.ps1"
$state = Read-BlueMoonRuntime
if ($null -eq $state) { Write-Output 'No recorded BlueMoon instance to stop.'; return }
Stop-BlueMoonRuntime $state
Write-Output 'BlueMoon stopped. MySQL data and server were preserved.'
