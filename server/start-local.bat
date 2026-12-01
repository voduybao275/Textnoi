@echo off
rem Khoi dong API + tunnel cong khai cho app Text Noi.
rem Yeu cau: MySQL cua XAMPP dang chay (Services hoac XAMPP Control Panel).
rem Sau khi chay, copy URL https://....trycloudflare.com trong cua so tunnel,
rem roi dan vao app: https://<tunnel>/api.php  (khong can ?key=)
cd /d "%~dp0"
start "Text Noi API" "D:\xampp\php\php.exe" -S 0.0.0.0:8080 -t "%~dp0"
timeout /t 1 >nul
"%~dp0..\tools\cloudflared.exe" tunnel --url http://localhost:8080 --no-autoupdate
