# Inicia o backend sem salvar as senhas em arquivos.
$senhaBancoAnterior = [Environment]::GetEnvironmentVariable('DB_PASSWORD', 'Process')
$emailGerenteAnterior = [Environment]::GetEnvironmentVariable('BOOTSTRAP_MANAGER_EMAIL', 'Process')
$senhaGerenteAnterior = [Environment]::GetEnvironmentVariable('BOOTSTRAP_MANAGER_PASSWORD', 'Process')

try {
    $senhaBanco = Read-Host 'Senha do usuario postgres' -AsSecureString
    $emailGerente = Read-Host 'E-mail do primeiro gerente'
    $senhaGerente = Read-Host 'Senha do primeiro gerente' -AsSecureString

    if ([string]::IsNullOrWhiteSpace($emailGerente)) {
        throw 'Informe o e-mail do primeiro gerente.'
    }
    if ($senhaBanco.Length -eq 0 -or $senhaGerente.Length -eq 0) {
        throw 'As senhas do PostgreSQL e do gerente não podem ficar vazias.'
    }

    $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $senhaBanco).Password
    $env:BOOTSTRAP_MANAGER_EMAIL = $emailGerente
    $env:BOOTSTRAP_MANAGER_PASSWORD = [System.Net.NetworkCredential]::new('', $senhaGerente).Password

    Push-Location $PSScriptRoot
    try {
        & .\mvnw.cmd spring-boot:run
    } finally {
        Pop-Location
    }
} finally {
    [Environment]::SetEnvironmentVariable('DB_PASSWORD', $senhaBancoAnterior, 'Process')
    [Environment]::SetEnvironmentVariable('BOOTSTRAP_MANAGER_EMAIL', $emailGerenteAnterior, 'Process')
    [Environment]::SetEnvironmentVariable('BOOTSTRAP_MANAGER_PASSWORD', $senhaGerenteAnterior, 'Process')
}
