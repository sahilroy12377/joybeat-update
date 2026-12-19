@rem Gradle startup script for Windows (Joybeat, Gradle 8.9+)
@echo off
setlocal

set DIRNAME=%~dp0
if "%DIRNAME%" == "" set DIRNAME=.
set APP_HOME=%DIRNAME%
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if defined JAVA_HOME (
    set JAVA_EXE=%JAVA_HOME%\bin\java.exe
) else (
    set JAVA_EXE=java.exe
)

if exist "%CLASSPATH%" (
    "%JAVA_EXE%" -Dorg.gradle.appname=gradlew -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
) else (
    where gradle >nul 2>nul
    if %errorlevel% equ 0 (
        gradle %*
    ) else (
        echo ERROR: gradle-wrapper.jar not found at %CLASSPATH%.
        echo Run "gradle wrapper --gradle-version 8.9" first.
        exit /b 1
    )
)
endlocal
