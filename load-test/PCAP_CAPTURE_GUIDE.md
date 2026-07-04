# PCAP Capture Guide for Windows

This guide explains how to capture network traffic (PCAP) during the SwiftPay load test on Windows.

## Why PCAP is Required

The PCAP file provides network-level evidence that:
- The load test was genuinely executed
- Transactions flowed through all components (API, Kafka, PostgreSQL, Redis)
- Event-driven communication occurred correctly
- The system remained stable under sustained traffic
- No major network failures occurred

## Option 1: Using Wireshark (Recommended)

### Install Wireshark

1. Download Wireshark from: https://www.wireshark.org/download.html
2. Install Wireshark with default settings
3. During installation, install Npcap with default settings

### Capture PCAP Using TShark (Command Line)

1. **Start Docker Desktop**
   - Open Docker Desktop application
   - Wait for it to fully start

2. **Start SwiftPay Services**
   ```bash
   cd C:\Users\LENOVO\CascadeProjects\SwiftPay
   docker-compose up -d
   ```
   Wait for all services to be healthy (30-60 seconds)

3. **Start PCAP Capture**
   Open a new terminal and run:
   ```bash
   tshark -i any -w load-test/results/swiftpay-load-test.pcap -f "tcp port 8081 or tcp port 5432 or tcp port 6379 or tcp port 9092"
   ```
   
   This captures traffic on:
   - Port 8081: Transaction Gateway API
   - Port 5432: PostgreSQL
   - Port 6379: Redis
   - Port 9092: Kafka

4. **Run Load Test** (in another terminal)
   ```bash
   cd C:\Users\LENOVO\CascadeProjects\SwiftPay
   load-test\run-load-test.bat
   ```

5. **Stop PCAP Capture**
   After the load test completes, press `Ctrl+C` in the tshark terminal to stop capture

### Capture PCAP Using Wireshark GUI

1. Open Wireshark
2. Select your network interface (usually "Ethernet" or "Wi-Fi")
3. Click the blue shark fin to start capture
4. Apply display filter: `tcp.port == 8081 || tcp.port == 5432 || tcp.port == 6379 || tcp.port == 9092`
5. Run the load test in another terminal
6. Stop capture after test completes
7. File → Save As → Select "Wireshark/tcpdump/... - libpcap (*.pcap)"
8. Save as `load-test/results/swiftpay-load-test.pcap`

## Option 2: Using RawCap (Simpler Alternative)

### Install RawCap

1. Download RawCap from: https://www.netresec.com/?page=RawCap
2. Extract the zip file

### Capture PCAP Using RawCap

1. **Start Docker Desktop**
2. **Start SwiftPay Services**
   ```bash
   cd C:\Users\LENOVO\CascadeProjects\SwiftPay
   docker-compose up -d
   ```

3. **Start RawCap Capture**
   ```bash
   cd path\to\RawCap
   RawCap.exe
   ```
   - Select the loopback interface (Npcap Loopback Adapter)
   - Enter output file: `..\SwiftPay\load-test\results\swiftpay-load-test.pcap`
   - Press Enter to start capture

4. **Run Load Test** (in another terminal)
   ```bash
   cd C:\Users\LENOVO\CascadeProjects\SwiftPay
   load-test\run-load-test.bat
   ```

5. **Stop RawCap Capture**
   Press `Ctrl+C` in the RawCap terminal to stop capture

## Verify PCAP File

After capture, verify the PCAP file contains traffic:

```bash
# Using tshark
tshark -r load-test/results/swiftpay-load-test.pcap -q -z io,phs

# View packet statistics
tshark -r load-test/results/swiftpay-load-test.pcap -q -z conv,tcp
```

Expected traffic should include:
- HTTP requests to port 8081 (Transaction Gateway)
- PostgreSQL queries on port 5432
- Redis commands on port 6379
- Kafka messages on port 9092

## Upload PCAP to GitHub

After successful capture:

1. **Add PCAP to Git**
   ```bash
   cd C:\Users\LENOVO\CascadeProjects\SwiftPay
   git add load-test/results/swiftpay-load-test.pcap
   git commit -m "Add PCAP file from load test (250 TPS)"
   git push origin main
   ```

2. **Update .gitignore** (to exclude future PCAP files)
   The .gitignore already excludes `*.pcap` files, so only this specific file will be tracked.

## Troubleshooting

### "tshark: command not found"
- Ensure Wireshark is installed
- Add Wireshark to system PATH
- Or use the full path: `C:\Program Files\Wireshark\tshark.exe`

### "Permission denied" when capturing
- Run Command Prompt as Administrator
- Npcap may require admin privileges for loopback capture

### No traffic captured
- Verify Docker services are running
- Check you're capturing on the correct interface
- Ensure the filter matches the ports being used

### PCAP file is empty
- Verify load test actually ran
- Check that services were running during capture
- Ensure you captured on the loopback interface for localhost traffic

## Load Test Configuration

Current configuration:
- **Rate**: 250 TPS (transactions per second)
- **Duration**: 40 seconds (10,000 transactions)
- **Target Ports**: 8081, 5432, 6379, 9092

For full 1M transaction test (67 minutes):
- Edit `load-test/k6-load-test.js`
- Change `duration: '40s'` to `duration: '4000s'`
- Run the test (this will take over 1 hour)
