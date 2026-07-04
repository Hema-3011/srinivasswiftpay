@echo off
REM SwiftPay Load Test Script for Windows
REM This script runs the K6 load test and captures network traffic (PCAP)

setlocal enabledelayedexpansion

echo ==========================================
echo SwiftPay Load Test - 250 TPS
echo ==========================================

REM Configuration
set BASE_URL=http://localhost:8081/api
set OUTPUT_DIR=load-test\results
set TIMESTAMP=%date:~10,4%%date:~4,2%%date:~7,2%_%time:~0,2%%time:~3,2%%time:~6,2%
set TIMESTAMP=%TIMESTAMP: =0%

REM Create output directory
if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%"

echo Configuration:
echo   Base URL: %BASE_URL%
echo   Output Directory: %OUTPUT_DIR%
echo   Timestamp: %TIMESTAMP%
echo.

REM Check if k6 is installed
where k6 >nul 2>&1
if %errorlevel% neq 0 (
    echo Error: k6 is not installed. Please install it from https://k6.io/docs/getting-started/installation/
    exit /b 1
)

REM Check if Docker is running
docker ps >nul 2>&1
if %errorlevel% neq 0 (
    echo Error: Docker is not running. Please start Docker Desktop.
    exit /b 1
)

REM Check if services are running
echo Checking if SwiftPay services are running...
docker ps --filter "name=transaction-gateway" --format "{{.Status}}" | find "Up" >nul
if %errorlevel% neq 0 (
    echo Error: Transaction Gateway is not running. Please start services with: docker-compose up -d
    exit /b 1
)

echo Services are running. Starting load test...
echo ==========================================

REM Run K6 load test
k6 run ^
    --out json="%OUTPUT_DIR%/k6-results-%TIMESTAMP%.json" ^
    load-test/k6-load-test.js ^
    2>&1 | tee "%OUTPUT_DIR%/k6-console-%TIMESTAMP%.log"

set K6_EXIT_CODE=%errorlevel%

echo ==========================================
echo Load test completed
echo ==========================================

REM Generate summary report
echo Generating summary report...

(
echo # SwiftPay Load Test Summary
echo.
echo ## Test Configuration
echo - **Base URL**: %BASE_URL%
echo - **Duration**: 40 seconds (10,000 transactions at 250 TPS)
echo - **Timestamp**: %TIMESTAMP%
echo.
echo ## Results
echo - **K6 Console Output**: [k6-console-%TIMESTAMP%.log](k6-console-%TIMESTAMP%.log)
echo - **K6 JSON Results**: [k6-results-%TIMESTAMP%.json](k6-results-%TIMESTAMP%.json)
echo.
echo ## PCAP Capture
echo Note: PCAP capture requires Wireshark/tshark to be installed.
echo To capture network traffic on Windows:
echo 1. Install Wireshark from https://www.wireshark.org/download.html
echo 2. Run: tshark -i any -w "%OUTPUT_DIR%/swiftpay-load-test-%TIMESTAMP%.pcap" -f "tcp port 8081 or tcp port 5432 or tcp port 6379 or tcp port 9092"
echo 3. Run the load test in another terminal
echo 4. Stop tshark after test completes
echo.
echo ## Performance Metrics
echo - Target: 250 TPS sustained
echo - Success Rate: ^> 99%%
echo - P95 Latency: ^< 500ms
echo - P99 Latency: ^< 1000ms
) > "%OUTPUT_DIR%/summary-%TIMESTAMP%.md"

echo Summary report generated: %OUTPUT_DIR%/summary-%TIMESTAMP%.md
echo.
echo All results saved to: %OUTPUT_DIR%
echo.

if %K6_EXIT_CODE% equ 0 (
    echo Load test completed successfully
) else (
    echo Load test failed with exit code: %K6_EXIT_CODE%
)

exit /b %K6_EXIT_CODE%
