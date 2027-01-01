@echo off
setlocal
set "RANDOM="
start "" "%~dp0ChattersVsHorrors.exe" --demo 15 %RANDOM%%RANDOM%%RANDOM% --refill
