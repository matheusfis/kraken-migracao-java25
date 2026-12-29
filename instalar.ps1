# Instala o Kraken no GitHub Copilot CLI. Windows PowerShell 5.1 ou PowerShell 7.
#   powershell -ExecutionPolicy Bypass -File instalar.ps1            confere as premissas e instala. Rodar de novo atualiza
#   powershell -ExecutionPolicy Bypass -File instalar.ps1 -Conferir  só confere, sem mudar nada
#   powershell -ExecutionPolicy Bypass -File instalar.ps1 -Remover   tira o Kraken
#   powershell -ExecutionPolicy Bypass -File instalar.ps1 -Forcar    instala mesmo faltando uma premissa
param([switch]$Conferir, [switch]$Remover, [switch]$Forcar)
$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = [Text.Encoding]::UTF8 } catch { }
$aqui = $PSScriptRoot
if (-not (Test-Path "$aqui/agents") -or -not (Test-Path "$aqui/skills")) { Write-Host 'ERRO: rode o script de dentro da pasta do Kraken, com agents/ e skills/ ao lado dele.'; exit 2 }
$destino = if ($env:COPILOT_HOME) { $env:COPILOT_HOME } elseif ($env:USERPROFILE) { Join-Path $env:USERPROFILE '.copilot' } else { Join-Path $HOME '.copilot' }
$lista = Join-Path $destino 'kraken-instalado.txt'
$script:faltas = 0
function Certo($t) { Write-Host "  [ok]    $t" }
function Aviso($t) { Write-Host "  [aviso] $t" }
function Falta($t) { Write-Host "  [FALTA] $t"; $script:faltas++ }
function Tem($n) { [bool](Get-Command $n -ErrorAction SilentlyContinue) }
# Junta a saída normal e a de erro. No PowerShell 5.1, a de erro pararia o script com a preferência Stop.
function Saida($programa, [string[]]$opcoes) {
    $ErrorActionPreference = 'Continue'
    try { return (& $programa @opcoes 2>&1 | ForEach-Object { "$_" }) -join "`n" } catch { return '' }
}

function Premissas {
    Write-Host 'Premissas'
    if (Tem 'copilot') { Certo 'GitHub Copilot CLI' } else { Falta 'GitHub Copilot CLI. Instale e abra uma vez para entrar com a sua conta' }
    $v = 0
    if ((Tem 'java') -and ((Saida 'java' @('-version')) -match 'version "(?:1\.)?(\d+)')) { $v = [int]$Matches[1] }
    if ($v -lt 17) { Falta "JDK 17 ou mais novo no PATH. Sem ele, a trava recusa toda edição dos agentes (o java de agora: $(if ($v) { $v } else { 'nenhum' }))" }
    elseif ((Saida 'java' @('--list-modules')) -notmatch '(?m)^jdk\.compiler') { Falta "JDK completo: o java $v do PATH é só para rodar (JRE), e as ferramentas precisam compilar" }
    else { Certo "JDK $v" }
    if (Tem 'git') { Certo 'Git' } else { Falta 'Git' }
    if (Tem 'mvn') { Certo 'Maven' } else { Aviso 'Maven não está no PATH. Ele compila o serviço novo e consulta as libs da empresa' }
    if ($v -ge 17 -and $v -lt 25) { Aviso 'O serviço novo compila com o JDK 25. Tenha um na máquina' }
}

function DaPasta {
    Get-ChildItem "$aqui/agents" -Filter 'kraken-*.agent.md' | ForEach-Object { "agents/$($_.Name)" }
    Get-ChildItem "$aqui/skills" -Filter 'kraken-*' | ForEach-Object { "skills/$($_.Name)" }
}

# O que o Kraken pôs ou vai pôr no Copilot. A lista antiga serve para tirar o que saiu do pacote.
function Nossos {
    $todos = @(DaPasta)
    if (Test-Path $lista) { $todos += @(Get-Content $lista) }
    $todos | Where-Object { $_ -cmatch '^(agents/kraken-[a-z0-9-]+\.agent\.md|skills/kraken-[a-z0-9-]+)$' } | Sort-Object -Unique
}

function Tirar {
    foreach ($x in Nossos) {
        $c = Join-Path $destino $x
        if (-not (Test-Path -LiteralPath $c)) { continue }
        $i = Get-Item -LiteralPath $c -Force
        # Um atalho sai sem levar junto a pasta para onde ele aponta.
        if ($i.Attributes -band [IO.FileAttributes]::ReparsePoint) { $i.Delete() } else { Remove-Item -LiteralPath $c -Recurse -Force }
    }
    if (Test-Path $lista) { Remove-Item $lista -Force }
}

function Resumo($caminho) {
    $raiz = (Get-Item -LiteralPath $caminho -Force).FullName
    (Get-ChildItem -LiteralPath $caminho -Recurse -File -Force | ForEach-Object { $_.FullName.Substring($raiz.Length) + '=' + (Get-FileHash -LiteralPath $_.FullName).Hash } | Sort-Object) -join ';'
}

function ConferirInstalacao {
    Write-Host "Instalação em $destino"
    $ruins = $false
    foreach ($x in DaPasta) {
        $c = Join-Path $destino $x
        if (-not (Test-Path -LiteralPath $c) -or (Resumo "$aqui/$x") -ne (Resumo $c)) { Falta "$x não está igual ao desta pasta"; $ruins = $true }
    }
    if ($ruins) { return }
    Certo "3 agentes e $(@(DaPasta | Where-Object { $_ -like 'skills/*' }).Count) skills"
    if (-not (Tem 'copilot')) { return }
    $s = Saida 'copilot' @('skill', 'list')
    if ($s -match 'failed to load') { Falta 'o Copilot CLI não carregou alguma skill. Rode: copilot skill list' }
    elseif ($s -match 'kraken-especificacao') { Certo 'O Copilot CLI enxerga as skills' }
    else { Aviso 'Não consegui confirmar pelo Copilot CLI. Rode: copilot skill list' }
    if ((Saida 'copilot' @('plugin', 'list')) -match 'kraken@kraken.*\(enabled\)') { Aviso 'O Kraken também está como plugin. Tire um dos dois: copilot plugin uninstall kraken' }
}

if ($Remover) { Tirar; Write-Host "Kraken removido de $destino. O resto do Copilot não mudou."; exit 0 }
Premissas
if ($Conferir) { ConferirInstalacao; if ($script:faltas) { exit 1 }; exit 0 }
if ($script:faltas -and -not $Forcar) {
    Write-Host ''; Write-Host 'Nada foi instalado. Resolva o que está como FALTA, abra um terminal novo e rode de novo.'; exit 1
}
$script:faltas = 0

$novo = Join-Path $destino '.kraken-novo'
foreach ($p in "$destino/agents", "$destino/skills") { New-Item -ItemType Directory -Force $p | Out-Null }
if (Test-Path $novo) { Remove-Item $novo -Recurse -Force }
New-Item -ItemType Directory -Force $novo | Out-Null
try {
    Copy-Item "$aqui/agents", "$aqui/skills" $novo -Recurse
    Tirar
    foreach ($x in DaPasta) { Move-Item (Join-Path $novo $x) (Join-Path $destino $x); Add-Content $lista $x -Encoding ASCII }
} finally { Remove-Item $novo -Recurse -Force -ErrorAction SilentlyContinue }
ConferirInstalacao
if ($script:faltas) { Write-Host 'A instalação não ficou completa.'; exit 1 }
Write-Host ''
Write-Host 'Pronto. Na pasta do serviço que vai migrar, rode:'
Write-Host '  copilot --agent kraken-especificador'
