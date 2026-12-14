@echo off
cd /d "%~dp0"
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
if exist "D:\Android\jdk21\bin\java.exe" set "JAVA=D:\Android\jdk21\bin\java.exe"
"%JAVA%" -Dfile.encoding=UTF-8 BattleServer.java
if errorlevel 1 pause