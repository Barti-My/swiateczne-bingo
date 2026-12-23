@echo off
chcp 65001 >nul
title Swiateczne bingo - serwer
node "%~dp0serwer\serwer.js"
pause
