# Liga o SGC nesta máquina no modo produção (porta 8080, só para o túnel).
# Uso:  .\iniciar-servidor.ps1            -> usa o último pacote gerado
#       .\iniciar-servidor.ps1 -Atualizar -> baixa a versão mais nova do GitHub, gera o pacote e liga
param([switch]$Atualizar)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jar = Join-Path $PSScriptRoot 'target\sgc-0.0.1-SNAPSHOT.jar'

if ($Atualizar) {
    git -C .. pull --ff-only
    mvn -q -DskipTests package
}
if (-not (Test-Path $jar)) {
    Write-Host 'Gerando o pacote pela primeira vez...'
    mvn -q -DskipTests package
}

Write-Host 'SGC ligando em http://localhost:8080 (Ctrl+C para desligar)'
java -Xms256m -Xmx768m -jar $jar --spring.profiles.active=producao
