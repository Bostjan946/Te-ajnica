@echo off

call mvn clean package

java -jar target\exchange-rates-1.0-jar-with-dependencies.jar

pause