# Configure App Roles for IAM Service Principal
# This script adds group management app roles to the Service Principal

param(
    [string]$AppId = "bca3e3f4-473a-49da-9631-6e7b3aba7b4a",
    [string]$TenantId = "f31dc09f-b3a3-4fe5-92bd-f91499994fc4"
)

Write-Host "=========================================" -ForegroundColor Cyan
Write-Host "Configure Group Management App Roles" -ForegroundColor Cyan
Write-Host "=========================================" -ForegroundColor Cyan
Write-Host ""

# Check if AzureAD module is installed
if (-not (Get-Module -ListAvailable -Name AzureAD)) {
    Write-Host "❌ AzureAD PowerShell module not found" -ForegroundColor Red
    Write-Host ""
    Write-Host "Installing AzureAD module..." -ForegroundColor Yellow
    Install-Module AzureAD -Scope CurrentUser -Force
}

# Connect to Azure AD
Write-Host "Connecting to Azure AD tenant: $TenantId" -ForegroundColor Yellow
try {
    Connect-AzureAD -TenantId $TenantId -ErrorAction Stop | Out-Null
    Write-Host "✅ Connected to Azure AD" -ForegroundColor Green
} catch {
    Write-Host "❌ Failed to connect to Azure AD: $_" -ForegroundColor Red
    exit 1
}

Write-Host ""

# Get the application
Write-Host "Fetching application: $AppId" -ForegroundColor Yellow
try {
    $app = Get-AzureADApplication -Filter "appId eq '$AppId'" -ErrorAction Stop
    
    if ($null -eq $app) {
        Write-Host "❌ Application not found with App ID: $AppId" -ForegroundColor Red
        exit 1
    }
    
    Write-Host "✅ Application found: $($app.DisplayName)" -ForegroundColor Green
    Write-Host "   Object ID: $($app.ObjectId)" -ForegroundColor Gray
} catch {
    Write-Host "❌ Failed to fetch application: $_" -ForegroundColor Red
    exit 1
}

Write-Host ""

# Show existing app roles
Write-Host "Existing app roles:" -ForegroundColor Yellow
if ($app.AppRoles.Count -eq 0) {
    Write-Host "   (none)" -ForegroundColor Gray
} else {
    $app.AppRoles | ForEach-Object {
        Write-Host "   - $($_.Value) ($($_.DisplayName))" -ForegroundColor Gray
    }
}

Write-Host ""

# Define new app roles
$newAppRoles = @(
    [PSCustomObject]@{
        AllowedMemberTypes = @("Application")
        Description = "Allows full administrative access to group management operations including create, read, update, delete groups and assign roles to groups"
        DisplayName = "Group Admin"
        Id = [Guid]::NewGuid().ToString()
        IsEnabled = $true
        Value = "group.admin"
    },
    [PSCustomObject]@{
        AllowedMemberTypes = @("Application")
        Description = "Allows write access to group management operations including create, update, and delete groups"
        DisplayName = "Group Write"
        Id = [Guid]::NewGuid().ToString()
        IsEnabled = $true
        Value = "group.write"
    },
    [PSCustomObject]@{
        AllowedMemberTypes = @("Application")
        Description = "Allows read-only access to group information"
        DisplayName = "Group Read"
        Id = [Guid]::NewGuid().ToString()
        IsEnabled = $true
        Value = "group.read"
    }
)

Write-Host "New app roles to be added:" -ForegroundColor Yellow
$newAppRoles | ForEach-Object {
    Write-Host "   ✨ $($_.Value) - $($_.DisplayName)" -ForegroundColor Cyan
    Write-Host "      ID: $($_.Id)" -ForegroundColor Gray
    Write-Host "      Description: $($_.Description)" -ForegroundColor Gray
}

Write-Host ""

# Merge with existing roles (if any)
$existingRoles = $app.AppRoles | Where-Object { 
    $_.Value -notin @("group.admin", "group.write", "group.read") 
}

$allAppRoles = @()
if ($existingRoles) {
    $allAppRoles += $existingRoles
}
$allAppRoles += $newAppRoles

# Convert to the format required by Set-AzureADApplication
$appRolesFormatted = @()
foreach ($role in $allAppRoles) {
    $appRolesFormatted += @{
        AllowedMemberTypes = $role.AllowedMemberTypes
        Description = $role.Description
        DisplayName = $role.DisplayName
        Id = $role.Id
        IsEnabled = if ($null -eq $role.IsEnabled) { $true } else { $role.IsEnabled }
        Value = $role.Value
    }
}

Write-Host "Updating application with new app roles..." -ForegroundColor Yellow

try {
    Set-AzureADApplication -ObjectId $app.ObjectId -AppRoles $appRolesFormatted -ErrorAction Stop
    Write-Host "✅ App roles configured successfully!" -ForegroundColor Green
} catch {
    Write-Host "❌ Failed to update application: $_" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "=========================================" -ForegroundColor Cyan
Write-Host "✅ Configuration Complete!" -ForegroundColor Green
Write-Host "=========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "The Service Principal now has the following roles:" -ForegroundColor Yellow
Write-Host "  • group.admin - Full group management access" -ForegroundColor Green
Write-Host "  • group.write - Create/update/delete groups" -ForegroundColor Green
Write-Host "  • group.read - Read group information" -ForegroundColor Green
Write-Host ""
Write-Host "These roles will automatically appear in tokens requested with:" -ForegroundColor Gray
Write-Host "  scope=api://$AppId/.default" -ForegroundColor Gray
Write-Host ""
Write-Host "Next step: Request a new token and test the group endpoints!" -ForegroundColor Cyan
Write-Host ""

# Disconnect
Disconnect-AzureAD

