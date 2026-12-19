@echo off
rem One command to build and test RONE on Windows. Needs a JDK 17 or newer on the PATH
rem (or JAVA_HOME). Maven is fetched by mvnw.cmd if it is not installed.
rem
rem   build            clean build, every test, the self-test, and the gadget zip
rem   build quick      build the gadget zip without running tests
rem   build test       run the tests only
rem   build selftest   run the headless self-test on the built gadget
rem   build run        start RONE from the built gadget folder
setlocal
cd /d "%~dp0"
where mvn >nul 2>nul && (set MVN=mvn -B) || (set MVN=call mvnw.cmd -B)
set GADGET=rone-gadget\target\gadget
set TARGET=%1
if "%TARGET%"=="" set TARGET=all

if "%TARGET%"=="all" (
  %MVN% clean verify || exit /b 1
  call :selftest || exit /b 1
  echo == Gadget: rone-gadget\target\619b7ead-7275-41f3-b130-604bdb743946.zip
  exit /b 0
)
if "%TARGET%"=="quick" ( %MVN% clean package -DskipTests & exit /b %ERRORLEVEL% )
if "%TARGET%"=="test" ( %MVN% verify & exit /b %ERRORLEVEL% )
if "%TARGET%"=="selftest" ( call :selftest & exit /b %ERRORLEVEL% )
if "%TARGET%"=="run" ( pushd %GADGET% & for %%j in (RONE-*.jar) do start javaw -jar "%%j" & popd & exit /b 0 )
echo Unknown target "%TARGET%". Use: all, quick, test, selftest, run
exit /b 2

:selftest
pushd %GADGET%
for %%j in (RONE-*.jar) do java -Djava.awt.headless=true -cp "%%j" rone.app.SelfTest
set RC=%ERRORLEVEL%
popd
exit /b %RC%
