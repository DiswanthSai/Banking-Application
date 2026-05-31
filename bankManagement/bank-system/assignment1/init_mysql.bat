@echo off
"C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe" --initialize-insecure
"C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe" --install MySQL84
net start MySQL84
pause
