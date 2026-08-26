@echo off
title ExpensiveSRC 4.1.3
set JAVA_HOME=C:\Users\rastt\.jdks\jdk-21.0.12.1+1
cd /d "C:\Users\rastt\OneDrive\Desktop\ExpensiveSRC 4.1.3"
echo Запуск ExpensiveSRC...
call gradlew.bat runClient
pause
