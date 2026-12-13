[CmdletBinding(DefaultParameterSetName = "Smoke")]
param(
    [Parameter(Mandatory, ParameterSetName = "Full")]
    [switch]$Full,

    [Parameter(Mandatory, ParameterSetName = "Selected")]
    [ValidateNotNullOrEmpty()]
    [string[]]$TestClass
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$root = Split-Path -Parent $PSScriptRoot
$gradle = Join-Path $root "gradlew.bat"

if (-not (Test-Path -LiteralPath $gradle -PathType Leaf)) {
    throw "Gradle wrapper is missing: $gradle"
}

$smokeTests = @(
    "pl.dlaflow.mobile.NotificationLaunchIntentTest#ordersNotificationIntentTargetsOrdersTab"
    "pl.dlaflow.mobile.NotificationLaunchIntentTest#customerMessageNotificationIntentTargetsMessagesTab"
    "pl.dlaflow.mobile.feature.dashboard.DashboardFeatureScreenTest#notificationOpenAllIsAccessibleButtonAndEmitsAction"
    "pl.dlaflow.mobile.feature.dashboard.DashboardFeatureScreenTest#noAccessHidesQuickActionsAndRetry"
    "pl.dlaflow.mobile.feature.messages.MessagesFeatureScreenTest#listShowsServerCountsStatusBadgesAndReservedSourceSlots"
    "pl.dlaflow.mobile.feature.messages.MessagesFeatureScreenTest#detailPaginationFailureOffersRetryAction"
    "pl.dlaflow.mobile.feature.orders.OrdersFeatureScreenTest#largeFontUsesTwoColumnThreeFilterLayoutWithoutOverflow"
    "pl.dlaflow.mobile.feature.orders.OrdersFeatureScreenTest#orderRowIsAccessibleButtonAndEmitsOpenOrder"
    "pl.dlaflow.mobile.feature.orders.OrdersFeatureScreenTest#detailLoadingStillShowsCloseAndEmitsCloseDetail"
    "pl.dlaflow.mobile.feature.orders.OrdersFeatureScreenTest#offlineRetainsRowsAndRetryEmitsTypedAction"
    "pl.dlaflow.mobile.feature.orders.OrdersFeatureScreenTest#noAccessHidesLeadContentListAndRetry"
    "pl.dlaflow.mobile.feature.orders.OrdersPackageScannerStripTest#matchedStateOpensNormalizedOrder"
)

$gradleArgs = @(':app:dlaflowQaApi35DebugAndroidTest', '--no-daemon')
if (-not $Full) {
    $selectedTests = if ($TestClass) { $TestClass } else { $smokeTests }
    $gradleArgs += "-Pandroid.testInstrumentationRunnerArguments.class=$($selectedTests -join ',')"
}

& $gradle @gradleArgs 2>&1 |
    Tee-Object -Variable capturedGradleOutput
$gradleExitCode = $LASTEXITCODE

if ($gradleExitCode -ne 0) {
    throw "Managed QA emulator tests failed with exit code $gradleExitCode."
}

if ($capturedGradleOutput -match "unspecified testedAbi") {
    throw "Managed QA emulator ABI is not pinned in the Gradle setup task."
}

Write-Host "Managed QA emulator tests: OK"
