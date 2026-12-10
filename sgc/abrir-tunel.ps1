# Publica o SGC (que precisa estar ligado em http://localhost:8080) pelo Cloudflare Tunnel.
# Sem conta e sem domínio: o endereço público aparece no terminal, no formato https://....trycloudflare.com
# Ele muda toda vez que o túnel é aberto de novo.
$ErrorActionPreference = 'Stop'
if (-not (Get-Command cloudflared -ErrorAction SilentlyContinue)) {
    Write-Host 'cloudflared não encontrado. Instale com:  winget install --id Cloudflare.cloudflared'
    exit 1
}
cloudflared tunnel --no-autoupdate --url http://localhost:8080
