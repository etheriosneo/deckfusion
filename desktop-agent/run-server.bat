@echo off
title DeckFusion Host PC Agent
echo ===================================================
echo             DECKFUSION HOST PC AGENT               
echo ===================================================
echo.

:: 1. Check for Node.js Installation
node -v >nul 2>&1
if not errorlevel 1 goto :NodeInstalled

echo [ERROR] Node.js is not installed on this system.
echo Please download and install Node.js from https://nodejs.org
echo.
pause
exit /b 1

:NodeInstalled

:: 2. Install Dependencies if node_modules doesn't exist
if exist node_modules goto :DepsExist

echo [Setup] Installing network dependencies (ws, bonjour-service)...
call npm install
if not errorlevel 1 goto :InstallSuccess

echo [ERROR] Failed to install dependencies. Check your internet connection.
pause
exit /b 1

:InstallSuccess
echo [Setup] Installation complete.
echo.

:DepsExist

:: 3. Setup Secret Encryption Pairing Token
set "USER_TOKEN="
set /p USER_TOKEN="Enter a 16-character encryption token (or press ENTER to use default): "

if not defined USER_TOKEN goto :UseDefaultToken
set "DECKFUSION_TOKEN=%USER_TOKEN%"
goto :TokenDone

:UseDefaultToken
set "DECKFUSION_TOKEN=DeckFusionSecretKey123!"

:TokenDone
echo.
echo [Config] Token set. Run Android app with matching key parameters.
echo [System] Starting server agent...
echo.

:: 4. Start Server Node process
set "DECKFUSION_TOKEN=%DECKFUSION_TOKEN%"
call npm start

pause
