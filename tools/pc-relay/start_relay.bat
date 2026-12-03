@echo off
setlocal
set /p PHONE_IP=Enter Phone Wi-Fi IP (shown in SixLink Wireless tab): 
if "%PHONE_IP%"=="" (
    echo Phone IP is required.
    pause
    exit /b 1
)
python "%~dp0sixlink_pc_relay.py" %PHONE_IP%
pause
