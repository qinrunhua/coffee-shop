@echo off
setlocal

rem ============================================================
rem  Coffee Shop - Windows one-click build & run script
rem  Bundles local JDK17 / Maven env, no system config needed
rem ============================================================

set "JDK17=D:\jdk\extract\jdk-17.0.21.1+2"
set "MVN=D:\jdk\extract\apache-maven-3.9.9"

if not exist "%JDK17%\bin\java.exe" goto :nojdk
if not exist "%MVN%\bin\mvn.cmd" goto :nomvn

set "JAVA_HOME=%JDK17%"
set "PATH=%JDK17%\bin;%MVN%\bin;%PATH%"
set "MAVEN_OPTS=-Dmaven.repo.local=D:\jdk\.m2"

echo [ENV] JAVA_HOME=%JAVA_HOME%
echo [ENV] local repo = D:\jdk\.m2
echo.

if /i "%~1"=="test"   goto :test
if /i "%~1"=="package" goto :package
if /i "%~1"=="run"    goto :run
if /i "%~1"=="clean"  goto :clean

echo [INFO] Usage: run.bat [test^|package^|run^|clean]
echo        no args = package (if needed) then start the service
echo.
goto :run

:test
echo === mvn test ===
call mvn test
goto :end

:package
echo === mvn -DskipTests package ===
call mvn -DskipTests package
goto :end

:clean
echo === mvn clean ===
call mvn clean
goto :end

:run
if not exist "target\coffee-shop-1.0.0.jar" goto :buildjar
echo === Starting service at http://localhost:8080 ===
"%JDK17%\bin\java" -jar target\coffee-shop-1.0.0.jar
goto :end

:buildjar
echo [INFO] jar not found, packaging first...
call mvn -DskipTests package
if errorlevel 1 (
    echo [ERROR] packaging failed
    pause
    exit /b 1
)
echo === Starting service at http://localhost:8080 ===
"%JDK17%\bin\java" -jar target\coffee-shop-1.0.0.jar
goto :end

:nojdk
echo [ERROR] JDK17 not found: %JDK17%
echo Please extract the JDK to that path first (see README).
pause
exit /b 1

:nomvn
echo [ERROR] Maven not found: %MVN%
echo Please extract Maven to that path first (see README).
pause
exit /b 1

:end
endlocal
