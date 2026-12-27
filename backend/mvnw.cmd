@echo off
REM EFSS Maven Wrapper Helper — uses local portable Maven if mvn is not on PATH
setlocal
set "LOCAL_MVN=%~dp0..\.tools\apache-maven-3.9.9\bin\mvn.cmd"
if exist "%LOCAL_MVN%" (
    "%LOCAL_MVN%" %*
    exit /b %ERRORLEVEL%
)
mvn %*
