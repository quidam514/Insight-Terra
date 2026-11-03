# Final fix report

Commands (PowerShell, ANDROID_SERIAL=emulator-5560 for connected):
- .\gradlew.bat testDebugUnitTest detekt :app:assembleDebug -> BUILD SUCCESSFUL; unit tests 1362, 0 failures
- .\gradlew.bat :app:connectedDebugAndroidTest (AppNavigationSmokeTest + HomeScreenTest) -> 22 tests, 0 failed, no ComposeNotIdleException

Changes: I1 Home logo 48dp under 480dp height; I2 waitForHomeShortcuts (home_chip_OpenLibrary); I3 storage >80% is PARTIAL with badge "Almost full" and opens Library, shared STORAGE_ALMOST_FULL_RATIO (tests first); M1 mesh ticks 250ms, still in battery saver; M2 assistant button disabled while checking, duplicate "Checking" summary removed; M4 themes comment; M5 test renamed sharedPanelHelperFileExists; ThemeTokensTest AppOnAccent on AppDanger >= 4.5; AppTextField contentDescription only while empty.
Extra: Home logo centred (AppTopBarLogo), fade-in/settle then 8s opacity breathe via Handler (LogoMotion.kt, stops below STARTED, still with animations off or battery saver); onboarding uses insight_terra_logo_wordmark (width constants unchanged).
Screenshots (5560): home-logo-portrait.png, home-logo-landscape.png in this folder; rotation reset to 0 / auto.
