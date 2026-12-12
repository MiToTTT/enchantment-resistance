# 提交并推送当前改动到 GitHub。
# 用法：右键“使用 PowerShell 运行”，或在终端里 `.\push.ps1 "这次改了什么"`
$env:PATH = 'C:\Program Files\Git\cmd;' + $env:PATH

$message = if ($args.Count -gt 0) { $args[0] } else { 'update' }

git add -A
$staged = git status --porcelain
if (-not $staged) {
    Write-Host '没有改动，跳过提交。'
} else {
    git commit -m $message
    git push
    if ($LASTEXITCODE -eq 0) { Write-Host '已推送。' }
}
