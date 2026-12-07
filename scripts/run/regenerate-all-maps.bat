@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0..\.."

echo ===============================================================================
echo                ETHER HISTORICAL CARTOGRAPHIC TENSOR REGENERATOR
echo ===============================================================================
echo.
echo [ATTENTION / WARNING]
echo 1. You MUST have downloaded all empirical raw geospatial datasets beforehand:
echo    - WorldClim v2.1 GeoTIFFs (wc2.1_10m_bio_1.tif, bio_4.tif, bio_12.tif)
echo    - NOAA ETOPO 2022 relief and GEBCO 2023 grids
echo    - HYDE 3.4 historical population grids in data/sources/
echo    - USGS and Global Energy Monitor (GEM) mineral/petroleum datasets
echo.
echo 2. RUNNING THIS SCRIPT WILL OVERWRITE ALL EXISTING CARTOGRAPHIC TENSORS
echo    in data/maps/ether/earth/ across all historical epochs (-100,000 to 2060).
echo.
echo ===============================================================================
echo.

set /p CONFIRM="Are you sure you want to proceed and overwrite all maps? (y/N): "
if /i not "%CONFIRM%"=="y" (
    echo [ABORTED] Operation cancelled by user. No maps were modified.
    exit /b 0
)

echo.
echo [*] Launching Master Cartographic Batch Regeneration Suite via Maven...
echo.

mvn test -Dgroups=generation -DexcludedGroups= -Dtest=BatchRegenerateAllScenarioMapsTest -DfailIfNoSpecifiedTests=false

if %ERRORLEVEL% equ 0 (
    echo.
    echo ===============================================================================
    echo [SUCCESS] All 25 layers, cultural registries, provenance, and READMEs
    echo           have been successfully regenerated across all historical epochs!
    echo ===============================================================================
) else (
    echo.
    echo [ERROR] Map regeneration encountered errors. Please check the logs above.
    exit /b 1
)

endlocal
