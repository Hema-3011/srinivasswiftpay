#!/bin/bash

# SwiftPay Load Test Script
# This script runs the K6 load test and captures network traffic (PCAP)

set -e

echo "=========================================="
echo "SwiftPay Load Test - 250 TPS, 1M Transactions"
echo "=========================================="

# Configuration
BASE_URL="${BASE_URL:-http://localhost:8081/api}"
DURATION="${DURATION:-4000s}"
OUTPUT_DIR="./load-test/results"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)

# Create output directory
mkdir -p "$OUTPUT_DIR"

echo "Configuration:"
echo "  Base URL: $BASE_URL"
echo "  Duration: $DURATION"
echo "  Output Directory: $OUTPUT_DIR"
echo "  Timestamp: $TIMESTAMP"
echo ""

# Check if k6 is installed
if ! command -v k6 &> /dev/null; then
    echo "Error: k6 is not installed. Please install it from https://k6.io/docs/getting-started/installation/"
    exit 1
fi

# Check if tcpdump is installed (for PCAP capture)
if command -v tcpdump &> /dev/null; then
    echo "Starting network capture (PCAP)..."
    sudo tcpdump -i any -w "$OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap" -s 0 'tcp port 8081' &
    TCPDUMP_PID=$!
    echo "  PCAP capture started (PID: $TCPDUMP_PID)"
    echo "  PCAP file: $OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap"
    echo ""
else
    echo "Warning: tcpdump not found. PCAP capture will be skipped."
    echo "Install tcpdump to capture network traffic for analysis."
    echo ""
fi

# Run K6 load test
echo "Starting K6 load test..."
echo "=========================================="

k6 run \
    --out json="$OUTPUT_DIR/k6-results-$TIMESTAMP.json" \
    --out influxdb=http://localhost:8086/swiftpay-load-test \
    load-test/k6-load-test.js \
    --summary-export="$OUTPUT_DIR/k6-summary-$TIMESTAMP.json" \
    2>&1 | tee "$OUTPUT_DIR/k6-console-$TIMESTAMP.log"

K6_EXIT_CODE=${?}

echo "=========================================="
echo "Load test completed"
echo "=========================================="

# Stop PCAP capture if it was started
if [ -n "$TCPDUMP_PID" ]; then
    echo "Stopping network capture..."
    sudo kill $TCPDUMP_PID
    echo "  PCAP capture stopped"
    echo "  PCAP file: $OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap"
fi

# Generate summary report
echo ""
echo "Generating summary report..."
cat << EOF > "$OUTPUT_DIR/summary-$TIMESTAMP.md"
# SwiftPay Load Test Summary

## Test Configuration
- **Base URL**: $BASE_URL
- **Duration**: $DURATION
- **Target Rate**: 250 TPS
- **Target Transactions**: 1,000,000
- **Timestamp**: $TIMESTAMP

## Results
- **K6 Console Output**: [k6-console-$TIMESTAMP.log](k6-console-$TIMESTAMP.log)
- **K6 JSON Results**: [k6-results-$TIMESTAMP.json](k6-results-$TIMESTAMP.json)
- **K6 Summary**: [k6-summary-$TIMESTAMP.json](k6-summary-$TIMESTAMP.json)
- **PCAP Capture**: [swiftpay-load-test-$TIMESTAMP.pcap](swiftpay-load-test-$TIMESTAMP.pcap)

## Analysis Instructions

### View K6 Results
\`\`\`bash
# View summary
cat $OUTPUT_DIR/k6-summary-$TIMESTAMP.json | jq .

# Analyze response times
cat $OUTPUT_DIR/k6-results-$TIMESTAMP.json | jq '.data | group_by(.metric) | map({metric: .[0].metric, avg: ((map(.data.value) | add) / length)})'
\`\`\`

### Analyze PCAP
\`\`\`bash
# View packet statistics
tcpdump -r $OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap -nn -q

# Analyze with Wireshark
wireshark $OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap

# Extract HTTP requests
tshark -r $OUTPUT_DIR/swiftpay-load-test-$TIMESTAMP.pcap -Y "http.request.method == POST" -T fields -e http.request.uri -e http.time
\`\`\`

### Performance Metrics
- Target: 250 TPS sustained for 67 minutes
- Success Rate: > 99%
- P95 Latency: < 500ms
- P99 Latency: < 1000ms

EOF

echo "Summary report generated: $OUTPUT_DIR/summary-$TIMESTAMP.md"
echo ""
echo "All results saved to: $OUTPUT_DIR"
echo ""

if [ $K6_EXIT_CODE -eq 0 ]; then
    echo "✓ Load test completed successfully"
else
    echo "✗ Load test failed with exit code: $K6_EXIT_CODE"
fi

exit $K6_EXIT_CODE
