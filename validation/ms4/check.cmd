@echo off
setlocal
set "BASH_EXE=%ProgramFiles%\Git\bin\bash.exe"
if not exist "%BASH_EXE%" set "BASH_EXE=%LocalAppData%\Programs\Git\bin\bash.exe"
if not exist "%BASH_EXE%" for /f "delims=" %%G in ('where git.exe 2^>nul') do if exist "%%~dpG..\bin\bash.exe" set "BASH_EXE=%%~dpG..\bin\bash.exe"
if not exist "%BASH_EXE%" (
 echo Git Bash was not found. Run the .sh file from Git Bash.
 exit /b 1
)
set "HERE=%~dp0"
"%BASH_EXE%" "%HERE:\=/%check.sh" %*
exit /b %ERRORLEVEL%
