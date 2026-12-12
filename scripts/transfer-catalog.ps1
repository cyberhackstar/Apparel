[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$SourceHost,
    [int]$SourcePort = 5432,
    [Parameter(Mandatory = $true)][string]$SourceDatabase,
    [Parameter(Mandatory = $true)][string]$SourceUser,
    [switch]$RestoreToTarget,
    [string]$TargetHost,
    [int]$TargetPort = 5432,
    [string]$TargetDatabase,
    [string]$TargetUser,
    [string]$OutputDirectory = (Join-Path $env:USERPROFILE "FabInn-Catalog-Transfer"),
    [switch]$PreserveRatingAggregates
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Get-PostgresToolPath {
    param([Parameter(Mandatory = $true)][string]$Name)
    $tool = Get-Command $Name -ErrorAction SilentlyContinue
    if ($null -eq $tool) {
        throw "Could not find $Name on PATH. Install PostgreSQL client tools or add their bin directory to PATH."
    }
    return $tool.Source
}

function Convert-SecureStringToPlainText {
    param([Parameter(Mandatory = $true)][Security.SecureString]$Value)
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}

function Invoke-PostgresTool {
    param(
        [Parameter(Mandatory = $true)][string]$Executable,
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [Parameter(Mandatory = $true)][Security.SecureString]$Password,
        [switch]$ReturnOutput
    )

    $plainPassword = Convert-SecureStringToPlainText -Value $Password
    try {
        $env:PGPASSWORD = $plainPassword
        $commandOutput = & $Executable @Arguments 2>&1
        $exitCode = $LASTEXITCODE
    }
    finally {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
        $plainPassword = $null
    }

    if ($exitCode -ne 0) {
        $details = ($commandOutput | Out-String).Trim()
        throw "$([IO.Path]::GetFileName($Executable)) failed with exit code $exitCode. $details"
    }

    if ($ReturnOutput) {
        return ($commandOutput | Out-String).Trim()
    }
}

function Get-ConnectionArguments {
    param(
        [string]$HostName,
        [int]$Port,
        [string]$Database,
        [string]$Username
    )
    return @("--host", $HostName, "--port", "$Port", "--username", $Username, "--dbname", $Database, "--no-password")
}

function Invoke-ScalarQuery {
    param(
        [string]$PsqlPath,
        [string[]]$ConnectionArguments,
        [Security.SecureString]$Password,
        [string]$Sql
    )
    $queryArguments = @("-X", "-q", "-A", "-t", "-v", "ON_ERROR_STOP=1") + $ConnectionArguments + @("-c", $Sql)
    return Invoke-PostgresTool -Executable $PsqlPath -Arguments $queryArguments -Password $Password -ReturnOutput
}

function Get-CatalogCounts {
    param(
        [string]$PsqlPath,
        [string[]]$ConnectionArguments,
        [Security.SecureString]$Password
    )

    $tables = @("categories", "products", "product_variants", "product_images")
    $counts = @{}
    foreach ($table in $tables) {
        $value = Invoke-ScalarQuery -PsqlPath $psql -ConnectionArguments $ConnectionArguments -Password $Password -Sql "SELECT COUNT(*)::text FROM public.$table;"
        $counts[$table] = [long]$value
    }
    return $counts
}

function Format-CatalogCounts {
    param([hashtable]$Counts)
    return "categories=$($Counts.categories), products=$($Counts.products), variants=$($Counts.product_variants), images=$($Counts.product_images)"
}

$pgDump = Get-PostgresToolPath -Name "pg_dump"
$pgRestore = Get-PostgresToolPath -Name "pg_restore"
$psql = Get-PostgresToolPath -Name "psql"

if ($RestoreToTarget) {
    foreach ($required in @("TargetHost", "TargetDatabase", "TargetUser")) {
        $value = (Get-Variable -Name $required).Value
        if ([string]::IsNullOrWhiteSpace($value)) {
            throw "-RestoreToTarget requires -$required."
        }
    }
}

if (-not (Test-Path -LiteralPath $OutputDirectory)) {
    New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
}
$OutputDirectory = (Resolve-Path -LiteralPath $OutputDirectory).Path
$schemaDump = Join-Path $OutputDirectory "fab-inn-schema.dump"
$catalogDump = Join-Path $OutputDirectory "fab-inn-catalog-data.dump"
$manifestPath = Join-Path $OutputDirectory "catalog-transfer-manifest.json"

if ((Test-Path -LiteralPath $schemaDump) -or (Test-Path -LiteralPath $catalogDump)) {
    throw "Transfer output already exists in '$OutputDirectory'. Use a new empty output directory; existing backups are never overwritten."
}

Write-Host "Source PostgreSQL password (input is hidden):"
$sourcePassword = Read-Host -AsSecureString
$sourceConnection = Get-ConnectionArguments -HostName $SourceHost -Port $SourcePort -Database $SourceDatabase -Username $SourceUser

Write-Host "Checking source database and counting catalogue rows..."
$sourceCounts = Get-CatalogCounts -PsqlPath $psql -ConnectionArguments $sourceConnection -Password $sourcePassword
Write-Host ("Source catalogue: " + (Format-CatalogCounts -Counts $sourceCounts))

Write-Host "Creating schema-only backup..."
$schemaArguments = @("--format=custom", "--schema-only", "--no-owner", "--no-privileges", "--file", $schemaDump) + $sourceConnection
Invoke-PostgresTool -Executable $pgDump -Arguments $schemaArguments -Password $sourcePassword

Write-Host "Creating catalogue-only data backup..."
$dataArguments = @(
    "--format=custom", "--data-only", "--no-owner", "--no-privileges",
    "--table=public.categories", "--table=public.products",
    "--table=public.product_variants", "--table=public.product_images",
    "--file", $catalogDump
) + $sourceConnection
Invoke-PostgresTool -Executable $pgDump -Arguments $dataArguments -Password $sourcePassword

$manifest = [ordered]@{
    formatVersion = 1
    exportedAtUtc = [DateTime]::UtcNow.ToString("o")
    source = @{ host = $SourceHost; port = $SourcePort; database = $SourceDatabase }
    includedTables = @("categories", "products", "product_variants", "product_images")
    excludedData = @(
        "users and authentication sessions",
        "addresses, carts and wishlists",
        "orders, payments and returns",
        "coupons, reviews, banners, notifications and audit logs"
    )
    sourceCounts = $sourceCounts
    preserveRatingAggregates = [bool]$PreserveRatingAggregates
    schemaBackup = [IO.Path]::GetFileName($schemaDump)
    catalogBackup = [IO.Path]::GetFileName($catalogDump)
}
$manifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $manifestPath -Encoding UTF8

Write-Host "Backup created:"
Write-Host "  $schemaDump"
Write-Host "  $catalogDump"
Write-Host "  $manifestPath"

if (-not $RestoreToTarget) {
    Write-Host "Export-only mode complete. No target database was changed."
    return
}

if ($SourceHost -eq $TargetHost -and $SourcePort -eq $TargetPort -and $SourceDatabase -eq $TargetDatabase) {
    throw "Source and target point to the same database. Refusing to copy a catalogue into itself."
}

Write-Host "Target PostgreSQL password (input is hidden):"
$targetPassword = Read-Host -AsSecureString
$targetConnection = Get-ConnectionArguments -HostName $TargetHost -Port $TargetPort -Database $TargetDatabase -Username $TargetUser

$targetObjects = Invoke-ScalarQuery -PsqlPath $psql -ConnectionArguments $targetConnection -Password $targetPassword -Sql "SELECT COUNT(*)::text FROM pg_catalog.pg_class c JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relkind IN ('r','p','v','m','S','f');"

if ([long]$targetObjects -ne 0) {
    throw "Target database '$TargetDatabase' is not empty ($targetObjects public objects found). Create a new empty target database; this script never overwrites an existing application database."
}

Write-Host "Target is empty. Restoring table definitions (pre-data section)..."
$restoreConnection = @("--dbname", $TargetDatabase, "--host", $TargetHost, "--port", "$TargetPort", "--username", $TargetUser, "--no-password")
$preDataArguments = @("--clean", "--if-exists", "--no-owner", "--no-privileges", "--section=pre-data", "--exit-on-error", "--single-transaction") + $restoreConnection + @($schemaDump)
Invoke-PostgresTool -Executable $pgRestore -Arguments $preDataArguments -Password $targetPassword

Write-Host "Restoring only catalogue rows..."
$dataRestoreArguments = @("--data-only", "--no-owner", "--no-privileges", "--exit-on-error", "--single-transaction") + $restoreConnection + @($catalogDump)
Invoke-PostgresTool -Executable $pgRestore -Arguments $dataRestoreArguments -Password $targetPassword

if (-not $PreserveRatingAggregates) {
    Write-Host "Resetting star aggregates because review/customer data is intentionally not transferred..."
    Invoke-ScalarQuery -PsqlPath $psql -ConnectionArguments $targetConnection -Password $targetPassword -Sql "UPDATE public.products SET average_rating = 0, rating_count = 0;" | Out-Null
}

Write-Host "Restoring indexes, constraints and foreign keys (post-data section)..."
$postDataArguments = @("--no-owner", "--no-privileges", "--section=post-data", "--exit-on-error", "--single-transaction") + $restoreConnection + @($schemaDump)
Invoke-PostgresTool -Executable $pgRestore -Arguments $postDataArguments -Password $targetPassword

Write-Host "Synchronising generated ID sequences..."
$sequenceSql = @"
SELECT setval(pg_get_serial_sequence('public.categories', 'id'), COALESCE(MAX(id), 1), COUNT(*) > 0) FROM public.categories;
SELECT setval(pg_get_serial_sequence('public.products', 'id'), COALESCE(MAX(id), 1), COUNT(*) > 0) FROM public.products;
SELECT setval(pg_get_serial_sequence('public.product_variants', 'id'), COALESCE(MAX(id), 1), COUNT(*) > 0) FROM public.product_variants;
SELECT setval(pg_get_serial_sequence('public.product_images', 'id'), COALESCE(MAX(id), 1), COUNT(*) > 0) FROM public.product_images;
"@
Invoke-ScalarQuery -PsqlPath $psql -ConnectionArguments $targetConnection -Password $targetPassword -Sql $sequenceSql | Out-Null

Write-Host "Verifying copied row counts..."
$targetCounts = Get-CatalogCounts -PsqlPath $psql -ConnectionArguments $targetConnection -Password $targetPassword
foreach ($table in @("categories", "products", "product_variants", "product_images")) {
    if ($sourceCounts[$table] -ne $targetCounts[$table]) {
        throw "Catalogue verification failed for '$table': source=$($sourceCounts[$table]), target=$($targetCounts[$table]). Keep the target offline and inspect the restore logs."
    }
}

$orphanSql = @"
SELECT
  (SELECT COUNT(*) FROM public.products p LEFT JOIN public.categories c ON c.id = p.category_id WHERE c.id IS NULL) +
  (SELECT COUNT(*) FROM public.product_variants v LEFT JOIN public.products p ON p.id = v.product_id WHERE p.id IS NULL) +
  (SELECT COUNT(*) FROM public.product_images i LEFT JOIN public.products p ON p.id = i.product_id WHERE p.id IS NULL);
"@
$orphanCount = [long](Invoke-ScalarQuery -PsqlPath $psql -ConnectionArguments $targetConnection -Password $targetPassword -Sql $orphanSql)
if ($orphanCount -ne 0) {
    throw "Catalogue verification found $orphanCount orphaned category/product/variant/image references. Keep the target offline and investigate."
}

$manifest.targetCounts = $targetCounts
$manifest.verifiedAtUtc = [DateTime]::UtcNow.ToString("o")
$manifest.ratingAggregatesReset = -not [bool]$PreserveRatingAggregates
$manifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $manifestPath -Encoding UTF8

Write-Host "Catalogue transfer verified successfully."
Write-Host ("Target catalogue: " + (Format-CatalogCounts -Counts $targetCounts))
Write-Host "No users, orders, payments or customer data were copied."
Write-Host "Keep the target application offline until its environment, payment settings, email sender and policies have been reviewed."
