@echo off
setlocal
set ADB=D:\Android\Sdk\platform-tools\adb.exe
set DEV=%1
set SRC=%2
set DST=%3
%ADB% -s %DEV% exec-in run-as com.agentos.vmprobe sh -c "cat > %DST%" < %SRC%
%ADB% -s %DEV% shell "run-as com.agentos.vmprobe sh -c 'chmod 644 %DST%; wc -c %DST%'"
endlocal
